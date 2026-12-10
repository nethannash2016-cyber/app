package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HarnessPresets
import com.example.data.HarnessRepository
import com.example.model.BeamSwitchState
import com.example.model.CdiMode
import com.example.model.ComponentPinCatalog
import com.example.model.ComponentType
import com.example.model.HarnessDocument
import com.example.model.IgnitionKeyState
import com.example.model.PlacedComponent
import com.example.model.SignalSwitchState
import com.example.model.WireColor
import com.example.model.WireConnection
import com.example.sim.MotorcycleCircuitSolver
import com.example.sim.SimulationSnapshot
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class EditorMode(val label: String) {
  WIRE("Wire"),
  MOVE("Move"),
  TEST("Test"),
}

data class WireDragState(
  val fromComponentId: String,
  val fromPinId: String,
  val startWorldX: Float,
  val startWorldY: Float,
  val currentWorldX: Float,
  val currentWorldY: Float,
  val hoveredTarget: Pair<String, String>? = null,
)

class MotoWireViewModel(
  private val repository: HarnessRepository,
) : ViewModel() {

  private val _activeDocument = MutableStateFlow(HarnessPresets.emptyCustomHarness())
  val activeDocument: StateFlow<HarnessDocument> = _activeDocument.asStateFlow()

  private val _editorMode = MutableStateFlow(EditorMode.WIRE)
  val editorMode: StateFlow<EditorMode> = _editorMode.asStateFlow()

  private val _selectedComponentId = MutableStateFlow<String?>(null)
  val selectedComponentId: StateFlow<String?> = _selectedComponentId.asStateFlow()

  private val _selectedWireId = MutableStateFlow<String?>(null)
  val selectedWireId: StateFlow<String?> = _selectedWireId.asStateFlow()

  // null = Auto-select recommended color from pin; non-null = Explicit chosen wire color
  private val _wireColorChoice = MutableStateFlow<WireColor?>(null)
  val wireColorChoice: StateFlow<WireColor?> = _wireColorChoice.asStateFlow()

  private val _throttleRpm = MutableStateFlow(1600f)
  val throttleRpm: StateFlow<Float> = _throttleRpm.asStateFlow()

  private val _engineRunning = MutableStateFlow(false)
  val engineRunning: StateFlow<Boolean> = _engineRunning.asStateFlow()

  private val _eStartHeld = MutableStateFlow(false)
  val eStartHeld: StateFlow<Boolean> = _eStartHeld.asStateFlow()

  private val _simSnapshot = MutableStateFlow(SimulationSnapshot())
  val simSnapshot: StateFlow<SimulationSnapshot> = _simSnapshot.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  val savedHarnesses: StateFlow<List<HarnessDocument>> = repository.savedHarnesses.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000L),
    initialValue = emptyList(),
  )

  private val undoStack = ArrayDeque<HarnessDocument>()
  private var currentRpm = 0f
  private var kickRemainingSec = 0f
  private var simTimeSec = 0f

  init {
    startSimulationLoop()
  }

  private fun startSimulationLoop() {
    viewModelScope.launch {
      val dt = 0.033f
      while (true) {
        simTimeSec += dt
        val doc = _activeDocument.value

        val preSolve = MotorcycleCircuitSolver.solve(
          components = doc.components,
          wires = doc.wires,
          engineRpm = currentRpm,
          isCranking = _eStartHeld.value,
          simTimeSec = simTimeSec,
          selectedWireId = _selectedWireId.value,
          selectedComponentId = _selectedComponentId.value,
        )

        val starterMotorCranking = doc.components.any { c ->
          (c.type == ComponentType.STARTER_MOTOR || c.type == ComponentType.STARTER_SYSTEM) &&
            preSolve.componentStates[c.id]?.isEnergized == true
        }

        if (kickRemainingSec > 0f) {
          kickRemainingSec = (kickRemainingSec - dt).coerceAtLeast(0f)
        }

        val cranking = starterMotorCranking
        val targetCrankRpm = when {
          cranking -> 460f
          kickRemainingSec > 0f -> 520f
          else -> 0f
        }

        if (preSolve.isSparkFiring && (currentRpm > 220f || targetCrankRpm > 220f)) {
          _engineRunning.value = true
        } else if (!preSolve.isSparkFiring) {
          _engineRunning.value = false
        }

        val targetRpm = when {
          _engineRunning.value && preSolve.isSparkFiring -> _throttleRpm.value.coerceAtLeast(1350f)
          targetCrankRpm > 0f -> targetCrankRpm
          else -> 0f
        }

        currentRpm = if (targetRpm > currentRpm) {
          (currentRpm + (targetRpm - currentRpm) * 0.22f).coerceAtMost(targetRpm)
        } else {
          (currentRpm - (currentRpm - targetRpm) * 0.14f).coerceAtLeast(0f)
        }
        if (currentRpm < 15f && targetRpm == 0f) currentRpm = 0f

        val finalSolve = MotorcycleCircuitSolver.solve(
          components = doc.components,
          wires = doc.wires,
          engineRpm = currentRpm,
          isCranking = cranking || kickRemainingSec > 0f,
          simTimeSec = simTimeSec,
          selectedWireId = _selectedWireId.value,
          selectedComponentId = _selectedComponentId.value,
        )

        if (finalSolve.trippedFuseIds.isNotEmpty()) {
          _activeDocument.update { d ->
            d.copy(
              components = d.components.map { c ->
                if (finalSolve.trippedFuseIds.contains(c.id)) c.copy(fuseBlown = true) else c
              }
            )
          }
          _statusBanner.value = "Fuse blew due to overload or short circuit!"
        }

        _simSnapshot.value = finalSolve
        delay(33L)
      }
    }
  }

  private fun pushUndo() {
    if (undoStack.size >= 25) undoStack.removeFirst()
    undoStack.addLast(_activeDocument.value)
  }

  fun canUndo(): Boolean = undoStack.isNotEmpty()

  fun undo() {
    val prev = undoStack.removeLastOrNull() ?: return
    _activeDocument.value = prev
    _selectedComponentId.value = null
    _selectedWireId.value = null
  }

  fun setEditorMode(mode: EditorMode) {
    _editorMode.value = mode
  }

  fun selectComponent(id: String?) {
    _selectedComponentId.value = id
    if (id != null) _selectedWireId.value = null
  }

  fun selectWire(id: String?) {
    _selectedWireId.value = id
    if (id != null) _selectedComponentId.value = null
  }

  fun setWireColorChoice(color: WireColor?) {
    _wireColorChoice.value = color
    val selWire = _selectedWireId.value
    if (selWire != null && color != null) {
      pushUndo()
      _activeDocument.update { doc ->
        doc.copy(
          wires = doc.wires.map { w -> if (w.id == selWire) w.copy(wireColor = color) else w }
        )
      }
    }
  }

  fun addComponent(type: ComponentType, worldX: Float, worldY: Float) {
    pushUndo()
    val snappedX = (worldX / 20f).roundToInt() * 20f
    val snappedY = (worldY / 20f).roundToInt() * 20f
    val count = _activeDocument.value.components.count { it.type == type } + 1
    val label = if (count == 1) type.displayName else "${type.shortTag} #$count"
    val comp = PlacedComponent(
      id = "comp_${UUID.randomUUID().toString().take(8)}",
      type = type,
      label = label,
      x = snappedX,
      y = snappedY,
    )
    _activeDocument.update { it.copy(components = it.components + comp) }
    _selectedComponentId.value = comp.id
    _selectedWireId.value = null
  }

  fun moveComponent(id: String, deltaX: Float, deltaY: Float, snap: Boolean = false) {
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == id) {
            val nx = c.x + deltaX
            val ny = c.y + deltaY
            if (snap) {
              c.copy(
                x = (nx / 20f).roundToInt() * 20f,
                y = (ny / 20f).roundToInt() * 20f,
              )
            } else {
              c.copy(x = nx, y = ny)
            }
          } else c
        }
      )
    }
  }

  fun addWire(
    fromCompId: String,
    fromPinId: String,
    toCompId: String,
    toPinId: String,
  ) {
    if (fromCompId == toCompId && fromPinId == toPinId) return
    val existing = _activeDocument.value.wires.any { w ->
      (w.fromComponentId == fromCompId && w.fromPinId == fromPinId &&
        w.toComponentId == toCompId && w.toPinId == toPinId) ||
        (w.fromComponentId == toCompId && w.fromPinId == toPinId &&
          w.toComponentId == fromCompId && w.toPinId == fromPinId)
    }
    if (existing) {
      _statusBanner.value = "Pins already connected"
      return
    }
    pushUndo()
    val fromComp = _activeDocument.value.components.firstOrNull { it.id == fromCompId }
    val recColor = fromComp?.let { comp ->
      ComponentPinCatalog.pinsFor(comp.type).firstOrNull { it.id == fromPinId }?.recommendedColor
    } ?: WireColor.RED

    val finalColor = _wireColorChoice.value ?: recColor

    val wire = WireConnection(
      id = "w_${UUID.randomUUID().toString().take(8)}",
      fromComponentId = fromCompId,
      fromPinId = fromPinId,
      toComponentId = toCompId,
      toPinId = toPinId,
      wireColor = finalColor,
    )
    _activeDocument.update { it.copy(wires = it.wires + wire) }
    _selectedWireId.value = wire.id
    _selectedComponentId.value = null
  }

  fun deleteSelected() {
    val selWire = _selectedWireId.value
    val selComp = _selectedComponentId.value
    if (selWire == null && selComp == null) return
    pushUndo()
    if (selWire != null) {
      _activeDocument.update { doc ->
        doc.copy(wires = doc.wires.filterNot { it.id == selWire })
      }
      _selectedWireId.value = null
    } else if (selComp != null) {
      _activeDocument.update { doc ->
        doc.copy(
          components = doc.components.filterNot { it.id == selComp },
          wires = doc.wires.filterNot { it.fromComponentId == selComp || it.toComponentId == selComp },
        )
      }
      _selectedComponentId.value = null
    }
  }

  fun toggleComponentAction(componentId: String) {
    val target = _activeDocument.value.components.firstOrNull { it.id == componentId } ?: return
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id != componentId) c else when (c.type) {
            ComponentType.IGNITION_SWITCH -> c.copy(
              keyState = if (c.keyState == IgnitionKeyState.ON) IgnitionKeyState.OFF else IgnitionKeyState.ON
            )
            ComponentType.KILL_SWITCH -> c.copy(killSwitchRun = !c.killSwitchRun)
            ComponentType.SIGNAL_SWITCH -> c.copy(
              signalSwitchState = when (c.signalSwitchState) {
                SignalSwitchState.OFF -> SignalSwitchState.LEFT
                SignalSwitchState.LEFT -> SignalSwitchState.RIGHT
                SignalSwitchState.RIGHT -> SignalSwitchState.OFF
              }
            )
            ComponentType.HEADLIGHT_SWITCH -> c.copy(
              beamSwitchState = when (c.beamSwitchState) {
                BeamSwitchState.OFF -> BeamSwitchState.LOW
                BeamSwitchState.LOW -> BeamSwitchState.HIGH
                BeamSwitchState.HIGH -> BeamSwitchState.OFF
              }
            )
            ComponentType.BRAKE_SWITCH -> c.copy(brakePressed = !c.brakePressed)
            ComponentType.PUSH_BUTTON -> c.copy(buttonPressed = !c.buttonPressed)
            ComponentType.TOGGLE_SWITCH -> c.copy(switchClosed = !c.switchClosed)
            ComponentType.HAZARD_SWITCH -> c.copy(hazardOn = !c.hazardOn)
            ComponentType.MAIN_FUSE -> c.copy(fuseBlown = false)
            ComponentType.CDI_UNIT -> c.copy(
              cdiMode = if (c.cdiMode == CdiMode.AC_CDI) CdiMode.DC_CDI else CdiMode.AC_CDI
            )
            ComponentType.STARTER_SYSTEM -> {
              kickstart()
              c
            }
            else -> c
          }
        }
      )
    }
    if (target.type == ComponentType.MAIN_FUSE && target.fuseBlown) {
      _statusBanner.value = "${target.fuseRatingAmps}A Fuse replaced"
    }
  }

  fun setPushButtonPressed(componentId: String, pressed: Boolean) {
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId && c.type == ComponentType.PUSH_BUTTON) {
            if (c.buttonLatching) {
              if (pressed) c.copy(buttonPressed = !c.buttonPressed) else c
            } else {
              c.copy(buttonPressed = pressed)
            }
          } else c
        }
      )
    }
  }

  fun togglePushButtonLatchMode(componentId: String) {
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId && c.type == ComponentType.PUSH_BUTTON) {
            c.copy(buttonLatching = !c.buttonLatching, buttonPressed = false)
          } else c
        }
      )
    }
  }

  fun setFuseRating(componentId: String, ratingAmps: Int) {
    pushUndo()
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId && c.type == ComponentType.MAIN_FUSE) {
            c.copy(
              fuseRatingAmps = ratingAmps,
              fuseBlown = false,
              label = "${ratingAmps}A Fuse",
            )
          } else c
        }
      )
    }
  }

  fun renameComponent(componentId: String, newName: String) {
    val trimmed = newName.trim()
    if (trimmed.isEmpty()) return
    pushUndo()
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId) c.copy(label = trimmed) else c
        }
      )
    }
  }

  // Global & Dynamic Rider Controls
  fun kickstart() {
    kickRemainingSec = 1.6f
    _statusBanner.value = "Kickstarting engine..."
  }

  fun setEStartHeld(held: Boolean) {
    _eStartHeld.value = held
  }

  fun setThrottleRpm(rpm: Float) {
    _throttleRpm.value = rpm.coerceIn(1200f, 10000f)
  }

  fun toggleAllKeys() {
    val anyOn = _activeDocument.value.components.any {
      it.type == ComponentType.IGNITION_SWITCH && it.keyState == IgnitionKeyState.ON
    }
    val next = if (anyOn) IgnitionKeyState.OFF else IgnitionKeyState.ON
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.type == ComponentType.IGNITION_SWITCH) c.copy(keyState = next) else c
        }
      )
    }
  }

  fun toggleAllKillSwitches() {
    val anyRun = _activeDocument.value.components.any {
      it.type == ComponentType.KILL_SWITCH && it.killSwitchRun
    }
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.type == ComponentType.KILL_SWITCH) c.copy(killSwitchRun = !anyRun) else c
        }
      )
    }
  }

  fun cycleAllSignalSwitches() {
    val current = _activeDocument.value.components.firstOrNull { it.type == ComponentType.SIGNAL_SWITCH }
      ?.signalSwitchState ?: SignalSwitchState.OFF
    val next = when (current) {
      SignalSwitchState.OFF -> SignalSwitchState.LEFT
      SignalSwitchState.LEFT -> SignalSwitchState.RIGHT
      SignalSwitchState.RIGHT -> SignalSwitchState.OFF
    }
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.type == ComponentType.SIGNAL_SWITCH) c.copy(signalSwitchState = next) else c
        }
      )
    }
  }

  fun toggleHazardSwitches() {
    val anyOn = _activeDocument.value.components.any {
      it.type == ComponentType.HAZARD_SWITCH && it.hazardOn
    }
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.type == ComponentType.HAZARD_SWITCH) c.copy(hazardOn = !anyOn) else c
        }
      )
    }
  }

  fun cycleAllBeamSwitches() {
    val current = _activeDocument.value.components.firstOrNull { it.type == ComponentType.HEADLIGHT_SWITCH }
      ?.beamSwitchState ?: BeamSwitchState.OFF
    val next = when (current) {
      BeamSwitchState.OFF -> BeamSwitchState.LOW
      BeamSwitchState.LOW -> BeamSwitchState.HIGH
      BeamSwitchState.HIGH -> BeamSwitchState.OFF
    }
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.type == ComponentType.HEADLIGHT_SWITCH) c.copy(beamSwitchState = next) else c
        }
      )
    }
  }

  fun toggleBrakeSwitches() {
    val anyOn = _activeDocument.value.components.any {
      it.type == ComponentType.BRAKE_SWITCH && it.brakePressed
    }
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.type == ComponentType.BRAKE_SWITCH) c.copy(brakePressed = !anyOn) else c
        }
      )
    }
  }

  fun newBlankHarness() {
    pushUndo()
    _activeDocument.value = HarnessPresets.emptyCustomHarness()
    _selectedComponentId.value = null
    _selectedWireId.value = null
    currentRpm = 0f
    kickRemainingSec = 0f
    _engineRunning.value = false
    _statusBanner.value = "Started blank custom wiring workbench"
  }

  fun loadHarness(doc: HarnessDocument) {
    undoStack.clear()
    _activeDocument.value = doc
    _selectedComponentId.value = null
    _selectedWireId.value = null
    currentRpm = 0f
    kickRemainingSec = 0f
    _engineRunning.value = false
    _statusBanner.value = "Loaded ${doc.name}"
  }

  fun saveCurrentHarness(name: String, description: String) {
    viewModelScope.launch {
      val cur = _activeDocument.value
      val id = if (cur.id.startsWith("preset_") || cur.id == "custom_new_harness") {
        "custom_${UUID.randomUUID().toString().take(8)}"
      } else cur.id
      val saved = cur.copy(
        id = id,
        name = name.trim().ifEmpty { "Custom Harness" },
        description = description.trim().ifEmpty { "Custom carbureted motorcycle schematic" },
      )
      repository.saveHarness(saved)
      _activeDocument.value = saved
      _statusBanner.value = "Saved \"${saved.name}\" locally"
    }
  }

  fun deleteSavedHarness(id: String) {
    viewModelScope.launch {
      repository.deleteHarness(id)
      _statusBanner.value = "Deleted saved harness"
    }
  }

  fun clearBanner() {
    _statusBanner.value = null
  }
}
