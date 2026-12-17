package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HarnessPresets
import com.example.data.HarnessRepository
import com.example.data.PrebuildAssembly
import com.example.model.BeamSwitchState
import com.example.model.CdiMode
import com.example.model.ComponentPinCatalog
import com.example.model.ComponentType
import com.example.model.FlasherType
import com.example.model.GearShiftPress
import com.example.model.GearboxMaxMode
import com.example.model.HarnessDocument
import com.example.model.IgnitionKeyState
import com.example.model.LightTechnology
import com.example.model.LightWattageSlot
import com.example.model.MultimeterMode
import com.example.model.PlacedComponent
import com.example.model.RegulatorType
import com.example.model.SignalSwitchState
import com.example.model.StatorType
import com.example.model.WireColor
import com.example.model.WireConnection
import com.example.model.WireGauge
import com.example.model.WirePoint
import com.example.model.resolveDocumentWirePolylines
import com.example.model.simplifyOrthogonalPoints
import com.example.sim.FuseBlownEvent
import com.example.sim.MotorcycleCircuitSolver
import com.example.sim.SimulationSnapshot
import com.example.sim.TimerTrackState
import java.util.UUID
import kotlin.math.abs
import kotlin.math.exp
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
  GROUP("Group"),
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

  private val _groupSelectionIds = MutableStateFlow<Set<String>>(emptySet())
  val groupSelectionIds: StateFlow<Set<String>> = _groupSelectionIds.asStateFlow()

  // null = Auto-select recommended color from pin; non-null = Explicit chosen wire color
  private val _wireColorChoice = MutableStateFlow<WireColor?>(null)
  val wireColorChoice: StateFlow<WireColor?> = _wireColorChoice.asStateFlow()

  // null = Auto-select recommended gauge from component pins; non-null = Explicit wire AWG size
  private val _wireGaugeChoice = MutableStateFlow<WireGauge?>(null)
  val wireGaugeChoice: StateFlow<WireGauge?> = _wireGaugeChoice.asStateFlow()

  private val _throttleRpm = MutableStateFlow(1600f)
  val throttleRpm: StateFlow<Float> = _throttleRpm.asStateFlow()

  private val _engineRunning = MutableStateFlow(false)
  val engineRunning: StateFlow<Boolean> = _engineRunning.asStateFlow()

  private val _eStartHeld = MutableStateFlow(false)
  val eStartHeld: StateFlow<Boolean> = _eStartHeld.asStateFlow()

  private val _simSnapshot = MutableStateFlow(SimulationSnapshot())
  val simSnapshot: StateFlow<SimulationSnapshot> = _simSnapshot.asStateFlow()

  private val _displayRefreshHz = MutableStateFlow(60f)
  val displayRefreshHz: StateFlow<Float> = _displayRefreshHz.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  private val _fuseBlownLog = MutableStateFlow<List<FuseBlownEvent>>(emptyList())
  val fuseBlownLog: StateFlow<List<FuseBlownEvent>> = _fuseBlownLog.asStateFlow()

  val savedHarnesses: StateFlow<List<HarnessDocument>> = repository.savedHarnesses.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000L),
    initialValue = emptyList(),
  )

  private val undoStack = ArrayDeque<HarnessDocument>()
  private var currentRpm = 0f
  private var kickRemainingSec = 0f
  private var simTimeSec = 0f
  private var solveAccumSec = 0f
  private var lastSolvedRpm = -1f
  private var lastStarterMotorCranking = false
  private var lastSolvedDoc: HarnessDocument? = null
  private var lastSolvedCompId: String? = null
  private var lastSolvedWireId: String? = null
  private var lastSolvedEStart: Boolean = false
  private var lastSolvedThrottle: Float = -1f
  private var timerTrackers: Map<String, TimerTrackState> = emptyMap()

  init {
    onVsyncFrame(dtSec = 1f / 60f, measuredHz = 60f)
  }

  /**
   * Advances simulation physics & circuit solver in lockstep with the device's Choreographer VSYNC
   * across 30Hz–120Hz displays. Returns the updated continuous animation clock (seconds) for
   * DrawScope-only animations without triggering Compose recomposition every frame.
   */
  fun onVsyncFrame(dtSec: Float, measuredHz: Float): Float {
    val dt = dtSec.coerceIn(1f / 144f, 0.05f)
    simTimeSec += dt

    val clampedHz = measuredHz.coerceIn(30f, 120f)
    if (abs(clampedHz - _displayRefreshHz.value) >= 2f) {
      _displayRefreshHz.value = clampedHz.roundToInt().toFloat()
    }

    if (kickRemainingSec > 0f) {
      kickRemainingSec = (kickRemainingSec - dt).coerceAtLeast(0f)
    }

    val doc = _activeDocument.value
    val selComp = _selectedComponentId.value
    val selWire = _selectedWireId.value
    val eStart = _eStartHeld.value
    val throttle = _throttleRpm.value

    val docChanged = doc !== lastSolvedDoc
    val electricalDocChanged = docChanged && (lastSolvedDoc == null || !isElectricallyEquivalent(doc, lastSolvedDoc!!))
    if (docChanged && !electricalDocChanged) {
      lastSolvedDoc = doc
    }

    val inputsChanged = electricalDocChanged ||
      selComp != lastSolvedCompId ||
      selWire != lastSolvedWireId ||
      eStart != lastSolvedEStart ||
      throttle != lastSolvedThrottle

    val targetCrankRpm = when {
      lastStarterMotorCranking -> 460f
      kickRemainingSec > 0f -> 520f
      else -> 0f
    }
    val targetRpm = when {
      _engineRunning.value -> throttle.coerceAtLeast(800f)
      targetCrankRpm > 0f -> targetCrankRpm
      else -> 0f
    }
    currentRpm = stepRpm(currentRpm, targetRpm, dt)

    val hasDynamicTiming = currentRpm > 0f ||
      kickRemainingSec > 0f ||
      doc.components.any {
        it.type == ComponentType.FLASHER_RELAY ||
          it.type == ComponentType.HAZARD_SWITCH ||
          it.type == ComponentType.NE555_DELAY_ON ||
          it.type == ComponentType.NE555_DELAY_OFF ||
          it.type == ComponentType.MONOSTABLE_TIMER
      }

    solveAccumSec += dt
    val solverInterval = (1f / clampedHz).coerceAtLeast(1f / 60f)
    val shouldSolve = inputsChanged ||
      abs(currentRpm - lastSolvedRpm) >= 4f ||
      (hasDynamicTiming && solveAccumSec >= solverInterval) ||
      solveAccumSec >= 0.12f

    if (shouldSolve) {
      solveAccumSec = 0f
      lastSolvedDoc = doc
      lastSolvedCompId = selComp
      lastSolvedWireId = selWire
      lastSolvedEStart = eStart
      lastSolvedThrottle = throttle
      lastSolvedRpm = currentRpm

      var solve = MotorcycleCircuitSolver.solve(
        components = doc.components,
        wires = doc.wires,
        engineRpm = currentRpm,
        isCranking = lastStarterMotorCranking || kickRemainingSec > 0f,
        simTimeSec = simTimeSec,
        selectedWireId = selWire,
        selectedComponentId = selComp,
        timerTrackers = timerTrackers,
      )

      val starterMotorCranking = doc.components.any { c ->
        (c.type == ComponentType.STARTER_MOTOR || c.type == ComponentType.STARTER_SYSTEM) &&
          solve.componentStates[c.id]?.isEnergized == true
      }

      val prevEngineRunning = _engineRunning.value
      val nextEngineRunning = when {
        solve.isSparkFiring && (currentRpm > 220f || starterMotorCranking || kickRemainingSec > 0f) -> true
        !solve.isSparkFiring -> false
        else -> prevEngineRunning
      }
      if (nextEngineRunning != prevEngineRunning) {
        _engineRunning.value = nextEngineRunning
      }

      if (starterMotorCranking != lastStarterMotorCranking) {
        lastStarterMotorCranking = starterMotorCranking
        solve = MotorcycleCircuitSolver.solve(
          components = doc.components,
          wires = doc.wires,
          engineRpm = currentRpm,
          isCranking = starterMotorCranking || kickRemainingSec > 0f,
          simTimeSec = simTimeSec,
          selectedWireId = selWire,
          selectedComponentId = selComp,
          timerTrackers = timerTrackers,
        )
      }

      timerTrackers = solve.nextTimerTrackers

      if (solve.trippedFuseIds.isNotEmpty()) {
        _activeDocument.update { d ->
          d.copy(
            components = d.components.map { c ->
              if (solve.trippedFuseIds.contains(c.id)) c.copy(fuseBlown = true) else c
            }
          )
        }
        val newEvents = solve.trippedFuseIds.mapNotNull { id -> solve.fuseTripDetails[id] }
        if (newEvents.isNotEmpty()) {
          _fuseBlownLog.update { existing ->
            (newEvents + existing).take(25)
          }
          _statusBanner.value = newEvents.first().causeTitle
        } else {
          _statusBanner.value = "Fuse blew due to overload or short circuit!"
        }
      }

      if (inputsChanged || shouldEmitSnapshot(_simSnapshot.value, solve)) {
        _simSnapshot.value = solve
      }
    }

    return simTimeSec
  }

  private fun shouldEmitSnapshot(prev: SimulationSnapshot, next: SimulationSnapshot): Boolean {
    if (prev.engineRpm.toInt() != next.engineRpm.toInt()) return true
    if (prev.isCranking != next.isCranking) return true
    if (prev.isSparkFiring != next.isSparkFiring) return true
    if (prev.flasherPhaseOn != next.flasherPhaseOn) return true
    if (abs(prev.batteryVoltage - next.batteryVoltage) >= 0.05f) return true
    if (abs(prev.systemBusVoltage - next.systemBusVoltage) >= 0.05f) return true
    if (abs(prev.totalLoadAmps - next.totalLoadAmps) >= 0.05f) return true
    if (abs(prev.statorAcVoltage - next.statorAcVoltage) >= 0.1f) return true
    if (prev.waveformLabel != next.waveformLabel) return true
    if (prev.diagnostics != next.diagnostics) return true
    if (prev.trippedFuseIds != next.trippedFuseIds) return true
    if (prev.componentStates != next.componentStates) return true
    if (prev.wireStates != next.wireStates) return true
    if (prev.wireAnalyses != next.wireAnalyses) return true
    return false
  }

  companion object {
    /**
     * Frame-rate-independent exponential RPM smoothing so 30Hz, 60Hz, 90Hz, and 120Hz phones
     * accelerate and decelerate at the exact same real-world rate.
     */
    fun stepRpm(current: Float, target: Float, dtSec: Float): Float {
      val dt = dtSec.coerceIn(1f / 144f, 0.05f)
      val next = if (target > current) {
        val alpha = 1f - exp(-7.5f * dt)
        (current + (target - current) * alpha).coerceAtMost(target)
      } else {
        val alpha = 1f - exp(-4.5f * dt)
        (current - (current - target) * alpha).coerceAtLeast(0f)
      }
      return if (next < 15f && target == 0f) 0f else next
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
    _groupSelectionIds.value = emptySet()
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

  fun toggleGroupSelection(componentId: String) {
    _selectedWireId.value = null
    val cur = _groupSelectionIds.value
    val next = if (componentId in cur) cur - componentId else cur + componentId
    _groupSelectionIds.value = next
    _selectedComponentId.value = if (componentId in next) componentId else next.lastOrNull()
  }

  fun selectGroupById(groupId: String) {
    val members = _activeDocument.value.components.filter { it.groupId == groupId }.map { it.id }.toSet()
    if (members.isEmpty()) return
    _groupSelectionIds.value = members
    _selectedComponentId.value = members.firstOrNull()
    _selectedWireId.value = null
  }

  fun clearGroupSelection() {
    _groupSelectionIds.value = emptySet()
  }

  fun groupSelectedComponents(groupName: String) {
    val ids = _groupSelectionIds.value
    if (ids.size < 2) {
      _statusBanner.value = "Select 2 or more components to form a group"
      return
    }
    pushUndo()
    val existingGroupCount = _activeDocument.value.components.mapNotNull { it.groupId }.distinct().size
    val cleanName = groupName.trim().ifEmpty { "Group #${existingGroupCount + 1}" }
    val newGroupId = "grp_${UUID.randomUUID().toString().take(8)}"
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id in ids) c.copy(groupId = newGroupId, groupName = cleanName) else c
        }
      )
    }
    _statusBanner.value = "Grouped ${ids.size} parts as \"$cleanName\""
  }

  fun ungroupSelected() {
    val doc = _activeDocument.value
    val targetIds: Set<String> = when {
      _groupSelectionIds.value.isNotEmpty() -> _groupSelectionIds.value
      _selectedComponentId.value != null -> {
        val sel = doc.components.firstOrNull { it.id == _selectedComponentId.value }
        val gid = sel?.groupId
        if (gid != null) doc.components.filter { it.groupId == gid }.map { it.id }.toSet()
        else emptySet()
      }
      else -> emptySet()
    }
    if (targetIds.isEmpty()) return
    pushUndo()
    _activeDocument.update { d ->
      d.copy(
        components = d.components.map { c ->
          if (c.id in targetIds) c.copy(groupId = null, groupName = null) else c
        }
      )
    }
    _statusBanner.value = "Ungrouped ${targetIds.size} parts"
  }

  fun alignGroupSelection(alignRow: Boolean) {
    val ids = _groupSelectionIds.value
    if (ids.size < 2) return
    val selected = _activeDocument.value.components.filter { it.id in ids }
    if (selected.size < 2) return
    pushUndo()
    val anchor = if (alignRow) {
      ((selected.map { it.y }.average().toFloat()) / 20f).roundToInt() * 20f
    } else {
      ((selected.map { it.x }.average().toFloat()) / 20f).roundToInt() * 20f
    }
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id in ids) {
            if (alignRow) c.copy(y = anchor) else c.copy(x = anchor)
          } else c
        }
      )
    }
    _statusBanner.value = if (alignRow) "Aligned ${selected.size} parts horizontally" else "Aligned ${selected.size} parts vertically"
  }

  fun duplicateGroupSelection() {
    val doc = _activeDocument.value
    val ids = _groupSelectionIds.value.ifEmpty {
      val sel = doc.components.firstOrNull { it.id == _selectedComponentId.value }
      val gid = sel?.groupId
      if (gid != null) doc.components.filter { it.groupId == gid }.map { it.id }.toSet()
      else sel?.let { setOf(it.id) } ?: emptySet()
    }
    if (ids.isEmpty()) return
    pushUndo()
    val sourceComps = doc.components.filter { it.id in ids }
    val idMap = sourceComps.associate { it.id to "comp_${UUID.randomUUID().toString().take(8)}" }
    val groupIdMap = sourceComps.mapNotNull { it.groupId }.distinct()
      .associateWith { "grp_${UUID.randomUUID().toString().take(8)}" }
    val clonedComps = sourceComps.map { c ->
      val newId = idMap.getValue(c.id)
      val newGid = c.groupId?.let { groupIdMap[it] }
      c.copy(
        id = newId,
        label = "${c.label} Copy",
        x = ((c.x + 60f) / 20f).roundToInt() * 20f,
        y = ((c.y + 60f) / 20f).roundToInt() * 20f,
        groupId = newGid,
      )
    }
    val clonedWires = doc.wires.filter { w ->
      w.fromComponentId in ids && w.toComponentId in ids
    }.map { w ->
      w.copy(
        id = "w_${UUID.randomUUID().toString().take(8)}",
        fromComponentId = idMap.getValue(w.fromComponentId),
        toComponentId = idMap.getValue(w.toComponentId),
        waypoints = w.waypoints.map { wp -> wp.copy(x = wp.x + 60f, y = wp.y + 60f) },
      )
    }
    _activeDocument.update { d ->
      d.copy(
        components = d.components + clonedComps,
        wires = d.wires + clonedWires,
      )
    }
    _groupSelectionIds.value = clonedComps.map { it.id }.toSet()
    _selectedComponentId.value = clonedComps.firstOrNull()?.id
    _statusBanner.value = "Duplicated ${clonedComps.size} parts & ${clonedWires.size} internal wires"
  }

  fun deleteGroupSelection() {
    val ids = _groupSelectionIds.value
    if (ids.isEmpty()) return
    pushUndo()
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.filterNot { it.id in ids },
        wires = doc.wires.filterNot { it.fromComponentId in ids || it.toComponentId in ids },
      )
    }
    _groupSelectionIds.value = emptySet()
    _selectedComponentId.value = null
    _selectedWireId.value = null
    _statusBanner.value = "Deleted ${ids.size} grouped parts"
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

  fun setWireGaugeChoice(gauge: WireGauge?) {
    _wireGaugeChoice.value = gauge
    val selWire = _selectedWireId.value
    if (selWire != null && gauge != null) {
      setWireGauge(selWire, gauge)
    }
  }

  fun setWireGauge(wireId: String, gauge: WireGauge) {
    val existing = _activeDocument.value.wires.firstOrNull { it.id == wireId } ?: return
    if (existing.gauge == gauge) return
    pushUndo()
    _activeDocument.update { doc ->
      doc.copy(
        wires = doc.wires.map { w -> if (w.id == wireId) w.copy(gauge = gauge) else w }
      )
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

  fun beginTransformUndo() {
    pushUndo()
  }

  fun setComponentScale(componentId: String, scale: Float, recordUndo: Boolean = false) {
    val clamped = ((scale.coerceIn(0.6f, 2.0f)) * 100f).roundToInt() / 100f
    if (recordUndo) pushUndo()
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId) c.copy(iconScale = clamped) else c
        }
      )
    }
  }

  fun setComponentRotatedVertical(componentId: String, vertical: Boolean) {
    val current = _activeDocument.value.components.firstOrNull { it.id == componentId } ?: return
    if (current.rotatedVertical == vertical) return
    pushUndo()
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId) c.copy(rotatedVertical = vertical) else c
        }
      )
    }
  }

  fun setTerminalCount(componentId: String, count: Int) {
    val clamped = count.coerceIn(1, 10)
    val current = _activeDocument.value.components.firstOrNull {
      it.id == componentId && it.type == ComponentType.TERMINAL_BLOCK
    } ?: return
    if (current.effectiveTerminalCount() == clamped) return
    pushUndo()
    _activeDocument.update { doc ->
      val updatedComp = current.copy(terminalCount = clamped)
      val validPins = ComponentPinCatalog.pinsFor(updatedComp).map { it.id }.toSet()
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId && c.type == ComponentType.TERMINAL_BLOCK) updatedComp else c
        },
        wires = doc.wires.filter { w ->
          val fromValid = w.fromComponentId != componentId || w.fromPinId in validPins
          val toValid = w.toComponentId != componentId || w.toPinId in validPins
          fromValid && toValid
        },
      )
    }
  }

  fun moveComponent(id: String, deltaX: Float, deltaY: Float, snap: Boolean = false) {
    _activeDocument.update { doc ->
      val idsToMove: Set<String> = when {
        _editorMode.value == EditorMode.GROUP -> {
          val sel = _groupSelectionIds.value
          if (id in sel) sel else sel + id
        }
        else -> {
          val gid = doc.components.firstOrNull { it.id == id }?.groupId
          if (gid != null) doc.components.filter { it.groupId == gid }.map { it.id }.toSet()
          else setOf(id)
        }
      }
      doc.copy(
        components = doc.components.map { c ->
          if (c.id in idsToMove) {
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
        },
        wires = doc.wires.map { w ->
          if (w.waypoints.isNotEmpty() && w.fromComponentId in idsToMove && w.toComponentId in idsToMove) {
            w.copy(
              waypoints = w.waypoints.map { wp ->
                wp.copy(x = wp.x + deltaX, y = wp.y + deltaY)
              }
            )
          } else w
        },
      )
    }
  }

  private fun isElectricallyEquivalent(a: HarnessDocument, b: HarnessDocument): Boolean {
    if (a.wires.size != b.wires.size || a.components.size != b.components.size) return false
    for (i in a.wires.indices) {
      val wa = a.wires[i]
      val wb = b.wires[i]
      if (wa === wb) continue
      if (wa.copy(waypoints = emptyList()) != wb.copy(waypoints = emptyList())) return false
    }
    for (i in a.components.indices) {
      val ca = a.components[i]
      val cb = b.components[i]
      if (ca === cb) continue
      if (ca.copy(x = 0f, y = 0f, iconScale = 1f, rotatedVertical = false, label = "", customMarking = "") !=
        cb.copy(x = 0f, y = 0f, iconScale = 1f, rotatedVertical = false, label = "", customMarking = "")
      ) {
        return false
      }
    }
    return true
  }

  fun addWire(
    fromCompId: String,
    fromPinId: String,
    toCompId: String,
    toPinId: String,
    waypoints: List<WirePoint> = emptyList(),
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
    val toComp = _activeDocument.value.components.firstOrNull { it.id == toCompId }
    val recColor = fromComp?.let { comp ->
      ComponentPinCatalog.pinsFor(comp).firstOrNull { it.id == fromPinId }?.recommendedColor
    } ?: WireColor.RED

    val finalColor = _wireColorChoice.value ?: recColor
    val finalGauge = _wireGaugeChoice.value ?: recommendedWireGaugeForPins(
      fromComp?.type,
      fromPinId,
      toComp?.type,
      toPinId,
    )

    val wire = WireConnection(
      id = "w_${UUID.randomUUID().toString().take(8)}",
      fromComponentId = fromCompId,
      fromPinId = fromPinId,
      toComponentId = toCompId,
      toPinId = toPinId,
      wireColor = finalColor,
      gauge = finalGauge,
      waypoints = waypoints,
    )
    _activeDocument.update { it.copy(wires = it.wires + wire) }
    _selectedWireId.value = wire.id
    _selectedComponentId.value = null
  }

  fun setWireWaypoints(wireId: String, waypoints: List<WirePoint>, recordUndo: Boolean = true) {
    val existing = _activeDocument.value.wires.firstOrNull { it.id == wireId } ?: return
    if (existing.waypoints == waypoints) return
    if (recordUndo) pushUndo()
    _activeDocument.update { doc ->
      doc.copy(
        wires = doc.wires.map { w ->
          if (w.id == wireId) w.copy(waypoints = waypoints) else w
        }
      )
    }
  }

  fun addWireBend(wireId: String) {
    val doc = _activeDocument.value
    val wire = doc.wires.firstOrNull { it.id == wireId } ?: return
    val fc = doc.components.firstOrNull { it.id == wire.fromComponentId } ?: return
    val tc = doc.components.firstOrNull { it.id == wire.toComponentId } ?: return
    val compMap = doc.components.associateBy { it.id }
    val pts = resolveDocumentWirePolylines(doc.wires, compMap)[wireId] ?: wire.polylinePoints(fc, tc)
    if (pts.size < 2) return

    var bestSeg = 0
    var bestLen = -1f
    for (i in 0 until pts.size - 1) {
      val dx = pts[i + 1].x - pts[i].x
      val dy = pts[i + 1].y - pts[i].y
      val len = dx * dx + dy * dy
      if (len > bestLen) {
        bestLen = len
        bestSeg = i
      }
    }
    val a = pts[bestSeg]
    val b = pts[bestSeg + 1]
    val jogPts = if (kotlin.math.abs(a.y - b.y) <= 0.5f) {
      val xA = a.x + (b.x - a.x) * 0.35f
      val xB = a.x + (b.x - a.x) * 0.65f
      val jogY = a.y - 28f
      listOf(
        WirePoint(xA, a.y),
        WirePoint(xA, jogY),
        WirePoint(xB, jogY),
        WirePoint(xB, a.y),
      )
    } else {
      val yA = a.y + (b.y - a.y) * 0.35f
      val yB = a.y + (b.y - a.y) * 0.65f
      val jogX = a.x + 28f
      listOf(
        WirePoint(a.x, yA),
        WirePoint(jogX, yA),
        WirePoint(jogX, yB),
        WirePoint(a.x, yB),
      )
    }
    val updatedFull = pts.toMutableList().apply { addAll(bestSeg + 1, jogPts) }
    val nextWaypoints = simplifyOrthogonalPoints(updatedFull).let {
      if (it.size > 2) it.subList(1, it.size - 1) else emptyList()
    }
    setWireWaypoints(wireId, nextWaypoints, recordUndo = true)
  }

  fun removeWireBend(wireId: String, waypointIndex: Int? = null) {
    val wire = _activeDocument.value.wires.firstOrNull { it.id == wireId } ?: return
    if (wire.waypoints.isEmpty()) return
    val idx = (waypointIndex ?: (wire.waypoints.size - 1)).coerceIn(0, wire.waypoints.size - 1)
    val next = wire.waypoints.toMutableList().apply { removeAt(idx) }
    setWireWaypoints(wireId, next, recordUndo = true)
  }

  fun resetWireToAutoPath(wireId: String) {
    setWireWaypoints(wireId, emptyList(), recordUndo = true)
  }

  private fun recommendedWireGaugeForPins(
    fromType: ComponentType?,
    fromPinId: String,
    toType: ComponentType?,
    toPinId: String,
  ): WireGauge {
    fun isStarterHighAmp(type: ComponentType?, pinId: String): Boolean =
      (type == ComponentType.STARTER_MOTOR && (pinId == "POS" || pinId == "GND")) ||
        (type == ComponentType.STARTER_RELAY && (pinId == "BAT_30" || pinId == "MTR_87")) ||
        (type == ComponentType.STARTER_SYSTEM && (pinId == "BAT_IN" || pinId == "GND")) ||
        (type == ComponentType.BATTERY_12V && pinId == "NEG")

    fun isMainBusOrCharging(type: ComponentType?, pinId: String): Boolean =
      type == ComponentType.BATTERY_12V ||
        type == ComponentType.MAIN_FUSE ||
        (type == ComponentType.REGULATOR_RECTIFIER && pinId != "IGN_SENSE") ||
        (type == ComponentType.STATOR_COIL && (pinId == "AC_OUT" || pinId == "AC_2" || pinId == "CHARGE"))

    fun isSignalOrSensor(type: ComponentType?, pinId: String): Boolean =
      pinId in setOf("PICKUP", "EXCITER", "KILL", "CDI_KILL", "COIL_OUT", "SIG", "TRIG", "IGN_SENSE") ||
        type in setOf(
          ComponentType.NE555_DELAY_ON,
          ComponentType.NE555_DELAY_OFF,
          ComponentType.MONOSTABLE_TIMER,
          ComponentType.GEAR_INDICATOR,
          ComponentType.MULTIMETER,
          ComponentType.VOLTMETER,
        )

    fun isLoadCircuit(type: ComponentType?): Boolean =
      type in setOf(
        ComponentType.HEADLIGHT,
        ComponentType.AUX_LIGHT,
        ComponentType.TAILLIGHT,
        ComponentType.HORN,
        ComponentType.DUAL_HORN,
        ComponentType.RELAY_4PIN,
        ComponentType.RELAY_5PIN,
        ComponentType.IGNITION_SWITCH,
      )

    return when {
      isStarterHighAmp(fromType, fromPinId) || isStarterHighAmp(toType, toPinId) -> WireGauge.AWG_8
      isMainBusOrCharging(fromType, fromPinId) || isMainBusOrCharging(toType, toPinId) -> WireGauge.AWG_14
      isLoadCircuit(fromType) || isLoadCircuit(toType) -> WireGauge.AWG_16
      isSignalOrSensor(fromType, fromPinId) || isSignalOrSensor(toType, toPinId) -> WireGauge.AWG_20
      else -> WireGauge.AWG_18
    }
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
            ComponentType.CDI_UNIT -> {
              val modes = CdiMode.entries
              val nextMode = modes[(modes.indexOf(c.cdiMode) + 1) % modes.size]
              c.copy(cdiMode = nextMode)
            }
            ComponentType.MULTIMETER -> {
              val modes = MultimeterMode.entries
              val nextMode = modes[(modes.indexOf(c.multimeterMode) + 1) % modes.size]
              c.copy(multimeterMode = nextMode)
            }
            ComponentType.STARTER_SYSTEM -> {
              kickstart()
              c
            }
            else -> c
          }
        }
      )
    }
    if (target.type == ComponentType.CDI_UNIT) {
      val updatedComp = _activeDocument.value.components.firstOrNull { it.id == componentId }
      if (updatedComp != null) {
        val validPins = ComponentPinCatalog.pinsFor(updatedComp).map { it.id }.toSet()
        _activeDocument.update { doc ->
          doc.copy(
            wires = doc.wires.filter { w ->
              (w.fromComponentId != componentId || w.fromPinId in validPins) &&
                (w.toComponentId != componentId || w.toPinId in validPins)
            }
          )
        }
      }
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
              label = if (c.customMarking.isNotBlank()) c.customMarking else "${ratingAmps}A Fuse",
            )
          } else c
        }
      )
    }
  }

  fun setCdiMode(componentId: String, mode: CdiMode) {
    pushUndo()
    _activeDocument.update { doc ->
      val updatedComp = doc.components.firstOrNull { it.id == componentId && it.type == ComponentType.CDI_UNIT }
        ?.copy(cdiMode = mode)
      val validPins = updatedComp?.let { comp ->
        ComponentPinCatalog.pinsFor(comp).map { it.id }.toSet()
      } ?: emptySet()
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId && c.type == ComponentType.CDI_UNIT) {
            c.copy(cdiMode = mode)
          } else c
        },
        wires = if (updatedComp == null) doc.wires else doc.wires.filter { w ->
          val fromValid = w.fromComponentId != componentId || w.fromPinId in validPins
          val toValid = w.toComponentId != componentId || w.toPinId in validPins
          fromValid && toValid
        },
      )
    }
  }

  fun setStatorType(componentId: String, statorType: StatorType) {
    pushUndo()
    _activeDocument.update { doc ->
      val updatedComp = doc.components.firstOrNull { it.id == componentId && it.type == ComponentType.STATOR_COIL }
        ?.copy(statorType = statorType)
      val validPins = updatedComp?.let { comp ->
        ComponentPinCatalog.pinsFor(comp).map { it.id }.toSet()
      } ?: emptySet()
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId && c.type == ComponentType.STATOR_COIL) c.copy(statorType = statorType) else c
        },
        wires = if (updatedComp == null) doc.wires else doc.wires.filter { w ->
          val fromValid = w.fromComponentId != componentId || w.fromPinId in validPins
          val toValid = w.toComponentId != componentId || w.toPinId in validPins
          fromValid && toValid
        },
      )
    }
  }

  fun setRegulatorType(componentId: String, regType: RegulatorType) {
    pushUndo()
    _activeDocument.update { doc ->
      val updatedComp = doc.components.firstOrNull { it.id == componentId && it.type == ComponentType.REGULATOR_RECTIFIER }
        ?.copy(regulatorType = regType)
      val validPins = updatedComp?.let { comp ->
        ComponentPinCatalog.pinsFor(comp).map { it.id }.toSet()
      } ?: emptySet()
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId && c.type == ComponentType.REGULATOR_RECTIFIER) {
            c.copy(regulatorType = regType)
          } else c
        },
        wires = if (updatedComp == null) doc.wires else doc.wires.filter { w ->
          val fromValid = w.fromComponentId != componentId || w.fromPinId in validPins
          val toValid = w.toComponentId != componentId || w.toPinId in validPins
          fromValid && toValid
        },
      )
    }
  }

  fun setLightTechnology(componentId: String, tech: LightTechnology) {
    pushUndo()
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId) {
            c.copy(
              lightTech = tech,
              customWattage = null,
              customLowWattage = null,
              customHighWattage = null,
              customTailWattage = null,
              customBrakeWattage = null,
            )
          } else c
        }
      )
    }
  }

  fun setLightWattage(componentId: String, watts: Int) {
    val clamped = watts.coerceIn(1, 200)
    pushUndo()
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId) c.copy(customWattage = clamped) else c
        }
      )
    }
  }

  fun setLightChannelWattage(componentId: String, slot: LightWattageSlot, watts: Int) {
    val clamped = watts.coerceIn(1, 200)
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id != componentId) c else when (slot) {
            LightWattageSlot.SINGLE -> c.copy(customWattage = clamped)
            LightWattageSlot.LOW_BEAM -> c.copy(customLowWattage = clamped)
            LightWattageSlot.HIGH_BEAM -> c.copy(customHighWattage = clamped)
            LightWattageSlot.TAIL -> c.copy(customTailWattage = clamped)
            LightWattageSlot.BRAKE -> c.copy(customBrakeWattage = clamped)
          }
        }
      )
    }
  }

  fun setFlasherType(componentId: String, flasherType: FlasherType) {
    pushUndo()
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId && c.type == ComponentType.FLASHER_RELAY) {
            c.copy(flasherType = flasherType)
          } else c
        }
      )
    }
  }

  fun setTimerDelay(componentId: String, delaySec: Float) {
    pushUndo()
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId && (
              c.type == ComponentType.NE555_DELAY_ON ||
                c.type == ComponentType.NE555_DELAY_OFF ||
                c.type == ComponentType.MONOSTABLE_TIMER
              )
          ) {
            c.copy(timerDelaySec = delaySec.coerceIn(0.5f, 30f))
          } else c
        }
      )
    }
  }

  fun setMultimeterMode(componentId: String, mode: MultimeterMode) {
    pushUndo()
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId && c.type == ComponentType.MULTIMETER) {
            c.copy(multimeterMode = mode)
          } else c
        }
      )
    }
  }

  fun setGearboxMaxMode(componentId: String, mode: GearboxMaxMode) {
    pushUndo()
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId && (c.type == ComponentType.TRANSMISSION_GEARBOX || c.type == ComponentType.GEAR_INDICATOR)) {
            c.copy(
              gearboxMaxMode = mode,
              currentGear = c.currentGear.coerceIn(0, mode.maxGear),
            )
          } else c
        }
      )
    }
  }

  fun shiftGearboxManual(componentId: String, delta: Int) {
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId && c.type == ComponentType.TRANSMISSION_GEARBOX) {
            c.copy(currentGear = (c.currentGear + delta).coerceIn(0, c.gearboxMaxMode.maxGear))
          } else c
        }
      )
    }
  }

  fun triggerGearUpDownSwitch(switchId: String, direction: GearShiftPress) {
    if (direction == GearShiftPress.NONE) return
    viewModelScope.launch {
      // Momentarily close UP or DOWN contact so solver evaluates wired +12V to Gearbox UP_IN / DN_IN
      _activeDocument.update { doc ->
        doc.copy(
          components = doc.components.map { c ->
            if (c.id == switchId && c.type == ComponentType.GEAR_UP_DOWN_SWITCH) {
              c.copy(gearShiftPress = direction)
            } else c
          }
        )
      }

      val curDoc = _activeDocument.value
      val pulseSolve = MotorcycleCircuitSolver.solve(
        components = curDoc.components,
        wires = curDoc.wires,
        engineRpm = currentRpm,
        isCranking = false,
        simTimeSec = simTimeSec,
        timerTrackers = timerTrackers,
      )

      val targetPin = if (direction == GearShiftPress.UP) "UP_IN" else "DN_IN"
      val delta = if (direction == GearShiftPress.UP) 1 else -1
      var shiftedAny = false

      val updatedComps = curDoc.components.map { c ->
        if (c.type == ComponentType.TRANSMISSION_GEARBOX) {
          val pinVoltage = pulseSolve.pinStates["${c.id}:$targetPin"]?.voltage ?: 0f
          if (pinVoltage >= 8.0f) {
            shiftedAny = true
            c.copy(currentGear = (c.currentGear + delta).coerceIn(0, c.gearboxMaxMode.maxGear))
          } else c
        } else c
      }
      _activeDocument.update { it.copy(components = updatedComps) }

      if (!shiftedAny && curDoc.components.any { it.type == ComponentType.TRANSMISSION_GEARBOX }) {
        _statusBanner.value = "Wire +12V -> Switch -> Gearbox ${if (direction == GearShiftPress.UP) "UP+" else "DN+"} to shift!"
      }

      delay(200L)
      _activeDocument.update { doc ->
        doc.copy(
          components = doc.components.map { c ->
            if (c.id == switchId && c.type == ComponentType.GEAR_UP_DOWN_SWITCH) {
              c.copy(gearShiftPress = GearShiftPress.NONE)
            } else c
          }
        )
      }
    }
  }

  fun setComponentCustomMarking(componentId: String, marking: String) {
    val trimmed = marking.trim()
    pushUndo()
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components.map { c ->
          if (c.id == componentId) {
            c.copy(
              customMarking = trimmed,
              label = trimmed.ifEmpty { c.type.displayName },
            )
          } else c
        }
      )
    }
  }

  fun renameComponent(componentId: String, newName: String) {
    setComponentCustomMarking(componentId, newName)
  }

  // Global & Dynamic Rider Controls
  fun kickstart() {
    kickRemainingSec = 1.6f
    val hasStator = _activeDocument.value.components.any { it.type == ComponentType.STATOR_COIL }
    _statusBanner.value = if (hasStator) {
      "Kickstarting engine..."
    } else {
      "Cranking! Add Stator + CDI + HT Coil to fire spark & run"
    }
  }

  fun setEStartHeld(held: Boolean) {
    _eStartHeld.value = held
  }

  fun setThrottleRpm(rpm: Float) {
    _throttleRpm.value = rpm.coerceIn(800f, 12000f)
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
    _groupSelectionIds.value = emptySet()
    _fuseBlownLog.value = emptyList()
    timerTrackers = emptyMap()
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
    _groupSelectionIds.value = emptySet()
    _fuseBlownLog.value = emptyList()
    timerTrackers = emptyMap()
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

  fun saveSelectionAsCustomPrebuild(name: String, description: String) {
    val doc = _activeDocument.value
    val selIds = _groupSelectionIds.value
    val targetComps = if (selIds.isNotEmpty()) doc.components.filter { it.id in selIds } else doc.components
    if (targetComps.isEmpty()) {
      _statusBanner.value = "Add or select components before saving a custom build"
      return
    }
    val compIdSet = targetComps.map { it.id }.toSet()
    val targetWires = doc.wires.filter { it.fromComponentId in compIdSet && it.toComponentId in compIdSet }
    val minX = targetComps.minOf { it.x }
    val minY = targetComps.minOf { it.y }
    val normalizedComps = targetComps.map { c ->
      c.copy(
        x = ((c.x - minX + 60f) / 20f).roundToInt() * 20f,
        y = ((c.y - minY + 60f) / 20f).roundToInt() * 20f,
      )
    }
    val buildName = name.trim().ifEmpty { "Custom Prebuild" }
    val prebuildDoc = HarnessDocument(
      id = "prebuild_${UUID.randomUUID().toString().take(8)}",
      name = buildName,
      description = description.trim().ifEmpty { "Saved ${normalizedComps.size}-part custom prebuild" },
      bikeStyle = "Custom Prebuild",
      components = normalizedComps,
      wires = targetWires,
    )
    viewModelScope.launch {
      repository.saveHarness(prebuildDoc)
      _statusBanner.value = "Saved custom build \"$buildName\" (${normalizedComps.size} parts)"
    }
  }

  fun insertPrebuildAssembly(
    prebuild: PrebuildAssembly,
    targetWorldX: Float = 240f,
    targetWorldY: Float = 180f,
  ) {
    if (prebuild.components.isEmpty()) return
    pushUndo()
    val minX = prebuild.components.minOf { it.x }
    val minY = prebuild.components.minOf { it.y }
    val baseX = (targetWorldX / 20f).roundToInt() * 20f
    val baseY = (targetWorldY / 20f).roundToInt() * 20f
    val newGroupId = "grp_${UUID.randomUUID().toString().take(8)}"
    val idMap = prebuild.components.associate { it.id to "comp_${UUID.randomUUID().toString().take(8)}" }
    val newComps = prebuild.components.map { old ->
      old.copy(
        id = idMap.getValue(old.id),
        x = baseX + (old.x - minX),
        y = baseY + (old.y - minY),
        groupId = newGroupId,
        groupName = prebuild.name,
      )
    }
    val shiftX = baseX - minX
    val shiftY = baseY - minY
    val newWires = prebuild.wires.mapNotNull { w ->
      val fId = idMap[w.fromComponentId] ?: return@mapNotNull null
      val tId = idMap[w.toComponentId] ?: return@mapNotNull null
      w.copy(
        id = "w_${UUID.randomUUID().toString().take(8)}",
        fromComponentId = fId,
        toComponentId = tId,
        waypoints = w.waypoints.map { wp -> wp.copy(x = wp.x + shiftX, y = wp.y + shiftY) },
      )
    }
    _activeDocument.update { doc ->
      doc.copy(
        components = doc.components + newComps,
        wires = doc.wires + newWires,
      )
    }
    _groupSelectionIds.value = idMap.values.toSet()
    _selectedComponentId.value = null
    _selectedWireId.value = null
    _statusBanner.value = "Inserted \"${prebuild.name}\" (${newComps.size} parts grouped)"
  }

  fun exportHarnessJson(doc: HarnessDocument = _activeDocument.value): String {
    return repository.exportHarnessToJson(doc)
  }

  fun importHarnessJson(rawJson: String, loadImmediately: Boolean = true): Boolean {
    val result = repository.importHarnessFromJson(rawJson)
    return result.fold(
      onSuccess = { parsed ->
        val imported = parsed.copy(
          id = "import_${UUID.randomUUID().toString().take(8)}",
        )
        viewModelScope.launch {
          repository.saveHarness(imported)
        }
        if (loadImmediately) {
          loadHarness(imported)
        }
        _statusBanner.value = "Imported \"${imported.name}\" (${imported.components.size} parts)"
        true
      },
      onFailure = { err ->
        _statusBanner.value = "Import failed: ${err.message ?: "Invalid JSON wiring file"}"
        false
      },
    )
  }

  fun deleteSavedHarness(id: String) {
    viewModelScope.launch {
      repository.deleteHarness(id)
      _statusBanner.value = "Deleted saved harness"
    }
  }

  fun clearFuseBlownLog() {
    _fuseBlownLog.value = emptyList()
  }

  fun notifyBanner(message: String) {
    _statusBanner.value = message
  }

  fun clearBanner() {
    _statusBanner.value = null
  }
}
