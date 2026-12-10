package com.example.sim

import com.example.model.BeamSwitchState
import com.example.model.CdiMode
import com.example.model.ComponentPinCatalog
import com.example.model.ComponentType
import com.example.model.IgnitionKeyState
import com.example.model.PlacedComponent
import com.example.model.SignalSwitchState
import com.example.model.WireConnection
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object MotorcycleCircuitSolver {

  fun pinKey(componentId: String, pinId: String): String = "$componentId:$pinId"

  fun solve(
    components: List<PlacedComponent>,
    wires: List<WireConnection>,
    engineRpm: Float,
    isCranking: Boolean,
    simTimeSec: Float,
    selectedWireId: String? = null,
    selectedComponentId: String? = null,
  ): SimulationSnapshot {
    val compById = components.associateBy { it.id }

    // Iterative Union-Find so chained 4-pin relays energize cleanly (up to 3 passes)
    var energizedRelayIds = emptySet<String>()
    lateinit var parent: HashMap<String, String>
    lateinit var groundRoots: HashSet<String>
    lateinit var statorAcRoots: HashSet<String>
    lateinit var statorExciterRoots: HashSet<String>
    lateinit var statorPickupRoots: HashSet<String>
    lateinit var dcNetVoltages: HashMap<String, Float>
    lateinit var batterySourceRoots: HashMap<String, Float>
    lateinit var regSourceRoots: HashMap<String, Float>
    lateinit var shortRoots: HashSet<String>
    lateinit var regOvervoltageIds: HashSet<String>

    val statorAcVoltage = if (engineRpm > 50f) min(42f, 4.5f + engineRpm * 0.0052f) else 0f
    val statorExciterVoltage = if (engineRpm > 80f) min(210f, 32f + engineRpm * 0.032f) else 0f

    fun buildAndResolveNets(activeRelays: Set<String>) {
      parent = HashMap()
      fun ensure(key: String): String = parent.getOrPut(key) { key }
      fun find(x: String): String {
        var cur = ensure(x)
        while (parent[cur] != cur) {
          parent[cur] = parent[parent[cur]!!]!!
          cur = parent[cur]!!
        }
        return cur
      }
      fun union(a: String, b: String) {
        val ra = find(a)
        val rb = find(b)
        if (ra != rb) parent[ra] = rb
      }

      for (c in components) {
        for (p in ComponentPinCatalog.pinsFor(c.type)) {
          ensure(pinKey(c.id, p.id))
        }
      }

      for (c in components) {
        when (c.type) {
          ComponentType.GROUND_BUS -> {
            union(pinKey(c.id, "GND"), pinKey(c.id, "GND_L"))
            union(pinKey(c.id, "GND"), pinKey(c.id, "GND_R"))
          }
          ComponentType.JUNCTION_NODE -> {
            union(pinKey(c.id, "A"), pinKey(c.id, "B"))
            union(pinKey(c.id, "A"), pinKey(c.id, "C"))
            union(pinKey(c.id, "A"), pinKey(c.id, "D"))
          }
          ComponentType.MAIN_FUSE -> {
            if (!c.fuseBlown) {
              union(pinKey(c.id, "IN"), pinKey(c.id, "OUT"))
            }
          }
          ComponentType.RELAY_4PIN -> {
            if (activeRelays.contains(c.id)) {
              union(pinKey(c.id, "COM_30"), pinKey(c.id, "NO_87"))
            }
          }
          ComponentType.RELAY_5PIN -> {
            if (activeRelays.contains(c.id)) {
              union(pinKey(c.id, "COM_30"), pinKey(c.id, "NO_87"))
            } else {
              union(pinKey(c.id, "COM_30"), pinKey(c.id, "NC_87A"))
            }
          }
          ComponentType.PUSH_BUTTON -> {
            if (c.buttonPressed) {
              union(pinKey(c.id, "IN"), pinKey(c.id, "OUT"))
            }
          }
          ComponentType.TOGGLE_SWITCH -> {
            if (c.switchClosed) {
              union(pinKey(c.id, "IN"), pinKey(c.id, "OUT"))
            }
          }
          ComponentType.IGNITION_SWITCH -> {
            if (c.keyState == IgnitionKeyState.ON) {
              union(pinKey(c.id, "BAT"), pinKey(c.id, "ACC"))
            } else {
              union(pinKey(c.id, "KILL"), pinKey(c.id, "GND"))
            }
          }
          ComponentType.KILL_SWITCH -> {
            if (!c.killSwitchRun) {
              union(pinKey(c.id, "CDI_KILL"), pinKey(c.id, "GND"))
            }
          }
          ComponentType.HEADLIGHT_SWITCH -> {
            when (c.beamSwitchState) {
              BeamSwitchState.LOW -> union(pinKey(c.id, "IN"), pinKey(c.id, "LO"))
              BeamSwitchState.HIGH -> union(pinKey(c.id, "IN"), pinKey(c.id, "HI"))
              BeamSwitchState.OFF -> Unit
            }
          }
          ComponentType.SIGNAL_SWITCH -> {
            when (c.signalSwitchState) {
              SignalSwitchState.LEFT -> union(pinKey(c.id, "IN"), pinKey(c.id, "LEFT"))
              SignalSwitchState.RIGHT -> union(pinKey(c.id, "IN"), pinKey(c.id, "RIGHT"))
              SignalSwitchState.OFF -> Unit
            }
          }
          ComponentType.HAZARD_SWITCH -> {
            if (c.hazardOn) {
              union(pinKey(c.id, "IN"), pinKey(c.id, "LEFT"))
              union(pinKey(c.id, "IN"), pinKey(c.id, "RIGHT"))
            }
          }
          ComponentType.BRAKE_SWITCH -> {
            if (c.brakePressed) {
              union(pinKey(c.id, "IN"), pinKey(c.id, "OUT"))
            }
          }
          else -> Unit
        }
      }

      for (w in wires) {
        if (compById.containsKey(w.fromComponentId) && compById.containsKey(w.toComponentId)) {
          union(pinKey(w.fromComponentId, w.fromPinId), pinKey(w.toComponentId, w.toPinId))
        }
      }

      groundRoots = HashSet()
      for (c in components) {
        if (c.type == ComponentType.GROUND_BUS) {
          groundRoots.add(find(pinKey(c.id, "GND")))
        }
      }

      statorAcRoots = HashSet()
      statorExciterRoots = HashSet()
      statorPickupRoots = HashSet()
      for (c in components) {
        if (c.type == ComponentType.STATOR_COIL && engineRpm > 50f && groundRoots.contains(find(pinKey(c.id, "GND")))) {
          statorAcRoots.add(find(pinKey(c.id, "AC_OUT")))
          statorExciterRoots.add(find(pinKey(c.id, "EXCITER")))
          statorPickupRoots.add(find(pinKey(c.id, "PICKUP")))
        }
      }

      batterySourceRoots = HashMap()
      regSourceRoots = HashMap()
      shortRoots = HashSet()
      regOvervoltageIds = HashSet()

      for (c in components) {
        if (c.type == ComponentType.BATTERY_12V) {
          val posRoot = find(pinKey(c.id, "POS"))
          val negGrounded = groundRoots.contains(find(pinKey(c.id, "NEG")))
          val vOpen = 11.4f + (c.batteryChargePct.coerceIn(0f, 100f) / 100f) * 1.4f
          if (negGrounded) {
            if (groundRoots.contains(posRoot)) {
              shortRoots.add(posRoot)
            } else {
              batterySourceRoots[posRoot] = max(batterySourceRoots[posRoot] ?: 0f, vOpen)
            }
          }
        }
      }

      for (c in components) {
        if (c.type == ComponentType.REGULATOR_RECTIFIER) {
          val acConnected = statorAcRoots.contains(find(pinKey(c.id, "AC_IN"))) ||
            statorAcRoots.contains(find(pinKey(c.id, "SENSE")))
          val regGrounded = groundRoots.contains(find(pinKey(c.id, "GND")))
          val dcRoot = find(pinKey(c.id, "DC_OUT"))
          if (acConnected && engineRpm > 50f) {
            if (regGrounded) {
              val regV = min(14.3f, 11.8f + (engineRpm / 2200f) * 2.5f).coerceAtLeast(12.2f)
              if (groundRoots.contains(dcRoot)) {
                shortRoots.add(dcRoot)
              } else {
                regSourceRoots[dcRoot] = max(regSourceRoots[dcRoot] ?: 0f, regV)
              }
            } else {
              regOvervoltageIds.add(c.id)
              regSourceRoots[dcRoot] = max(regSourceRoots[dcRoot] ?: 0f, min(22f, statorAcVoltage * 0.9f))
            }
          }
        }
      }

      dcNetVoltages = HashMap()
      for ((r, v) in batterySourceRoots) dcNetVoltages[r] = max(dcNetVoltages[r] ?: 0f, v)
      for ((r, v) in regSourceRoots) dcNetVoltages[r] = max(dcNetVoltages[r] ?: 0f, v)
    }

    fun findRoot(key: String): String {
      var cur = parent[key] ?: return key
      while (parent[cur] != cur) {
        cur = parent[cur] ?: cur
      }
      return cur
    }

    // Run up to 3 relay resolution passes
    for (pass in 0 until 3) {
      buildAndResolveNets(energizedRelayIds)
      val nextRelays = HashSet<String>()
      for (c in components) {
        if (c.type == ComponentType.RELAY_4PIN || c.type == ComponentType.RELAY_5PIN) {
          val r85 = findRoot(pinKey(c.id, "COIL_85"))
          val r86 = findRoot(pinKey(c.id, "COIL_86"))
          val v85 = dcNetVoltages[r85] ?: 0f
          val v86 = dcNetVoltages[r86] ?: 0f
          val g85 = groundRoots.contains(r85)
          val g86 = groundRoots.contains(r86)
          val energized = (v85 >= 8.0f && g86) || (v86 >= 8.0f && g85)
          if (energized) nextRelays.add(c.id)
        }
      }
      if (nextRelays == energizedRelayIds) break
      energizedRelayIds = nextRelays
    }
    // Final net resolve with settled relays
    buildAndResolveNets(energizedRelayIds)

    fun isGrounded(componentId: String, pinId: String): Boolean =
      groundRoots.contains(findRoot(pinKey(componentId, pinId)))

    val diagnostics = ArrayList<DiagnosticMessage>()
    for (c in components) {
      if (c.type == ComponentType.BATTERY_12V) {
        val posRoot = findRoot(pinKey(c.id, "POS"))
        val negGrounded = isGrounded(c.id, "NEG")
        if (!negGrounded) {
          diagnostics.add(
            DiagnosticMessage(
              DiagnosticSeverity.WARNING,
              "Open Battery Ground",
              "${c.label} NEG terminal must connect to Chassis Ground."
            )
          )
        } else if (groundRoots.contains(posRoot)) {
          diagnostics.add(
            DiagnosticMessage(
              DiagnosticSeverity.FAULT,
              "Dead Short on ${c.label}",
              "Battery +12V is shorted directly to Chassis Ground!"
            )
          )
        }
      }
      if (regOvervoltageIds.contains(c.id)) {
        diagnostics.add(
          DiagnosticMessage(
            DiagnosticSeverity.FAULT,
            "Regulator Ground Missing",
            "${c.label} GND is open — unregulated voltage spike!"
          )
        )
      }
    }

    // Flasher Relay oscillation
    val cyclePos = simTimeSec % 0.72f
    val flasherPhaseOn = cyclePos < 0.42f
    val flasherPulsedRoots = HashMap<String, Float>()
    val flasherActiveMap = HashMap<String, Boolean>()

    for (c in components) {
      if (c.type == ComponentType.FLASHER_RELAY) {
        val bRoot = findRoot(pinKey(c.id, "B_IN"))
        val inV = dcNetVoltages[bRoot] ?: 0f
        val grounded = isGrounded(c.id, "GND")
        val powered = inV >= 9.0f && grounded
        flasherActiveMap[c.id] = powered
        if (powered) {
          val lRoot = findRoot(pinKey(c.id, "L_OUT"))
          if (flasherPhaseOn) {
            flasherPulsedRoots[lRoot] = max(flasherPulsedRoots[lRoot] ?: 0f, inV)
            dcNetVoltages[lRoot] = max(dcNetVoltages[lRoot] ?: 0f, inV)
          } else {
            flasherPulsedRoots[lRoot] = 0f
          }
        }
      }
    }

    // Solve Load Currents & Branch Power
    val netLoadAmps = HashMap<String, Float>()
    val compRuntime = HashMap<String, ComponentRuntimeState>()

    fun addNetLoad(root: String, amps: Float) {
      netLoadAmps[root] = (netLoadAmps[root] ?: 0f) + amps
    }

    var totalDcLoadAmps = 0f
    var sparkFiringAnywhere = false

    fun pinDcVoltage(compId: String, pinId: String): Float =
      dcNetVoltages[findRoot(pinKey(compId, pinId))] ?: 0f

    fun pinAcVoltage(compId: String, pinId: String): Float {
      val r = findRoot(pinKey(compId, pinId))
      return if (statorAcRoots.contains(r)) statorAcVoltage else 0f
    }

    // Relay coil draw (~0.18A each when energized)
    for (relayId in energizedRelayIds) {
      val r85 = findRoot(pinKey(relayId, "COIL_85"))
      val r86 = findRoot(pinKey(relayId, "COIL_86"))
      val coilRoot = if ((dcNetVoltages[r85] ?: 0f) >= 8.0f) r85 else r86
      addNetLoad(coilRoot, 0.18f)
      totalDcLoadAmps += 0.18f
    }

    for (c in components) {
      when (c.type) {
        ComponentType.HEADLIGHT -> {
          val grounded = isGrounded(c.id, "GND")
          val loDc = pinDcVoltage(c.id, "LO")
          val hiDc = pinDcVoltage(c.id, "HI")
          val loAc = pinAcVoltage(c.id, "LO")
          val hiAc = pinAcVoltage(c.id, "HI")
          val loV = max(loDc, loAc)
          val hiV = max(hiDc, hiAc)
          val isHigh = grounded && hiV >= 6.0f
          val isLow = grounded && !isHigh && loV >= 6.0f
          val activeV = if (isHigh) hiV else if (isLow) loV else 0f
          val amps = if (isHigh) (activeV / 3.8f) else if (isLow) (activeV / 4.2f) else 0f
          if (isHigh && hiDc > 0f) {
            addNetLoad(findRoot(pinKey(c.id, "HI")), amps)
            totalDcLoadAmps += amps
          } else if (isLow && loDc > 0f) {
            addNetLoad(findRoot(pinKey(c.id, "LO")), amps)
            totalDcLoadAmps += amps
          }
          val intensity = if (activeV > 0f) (activeV / 12.6f).coerceIn(0.25f, 1.0f) else 0f
          val status = when {
            !grounded && (loV > 0f || hiV > 0f) -> "NO GND"
            isHigh -> "HI BEAM ${"%.1f".format(activeV)}V"
            isLow -> "LO BEAM ${"%.1f".format(activeV)}V"
            else -> "OFF"
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = status,
            isEnergized = isHigh || isLow,
            voltage = activeV,
            currentAmps = amps,
            powerWatts = activeV * amps,
            lightIntensity = intensity,
            highBeamActive = isHigh,
            lowBeamActive = isLow,
          )
        }
        ComponentType.AUX_LIGHT -> {
          val grounded = isGrounded(c.id, "GND")
          val loDc = pinDcVoltage(c.id, "LO")
          val hiDc = pinDcVoltage(c.id, "HI")
          val loAc = pinAcVoltage(c.id, "LO")
          val hiAc = pinAcVoltage(c.id, "HI")
          val loV = max(loDc, loAc)
          val hiV = max(hiDc, hiAc)
          val isLow = grounded && loV >= 6.0f
          val isHigh = grounded && hiV >= 6.0f
          var amps = 0f
          if (isLow) {
            val loAmps = loV / 6.0f
            amps += loAmps
            if (loDc > 0f) {
              addNetLoad(findRoot(pinKey(c.id, "LO")), loAmps)
              totalDcLoadAmps += loAmps
            }
          }
          if (isHigh) {
            val hiAmps = hiV / 3.5f
            amps += hiAmps
            if (hiDc > 0f) {
              addNetLoad(findRoot(pinKey(c.id, "HI")), hiAmps)
              totalDcLoadAmps += hiAmps
            }
          }
          val activeV = max(if (isHigh) hiV else 0f, if (isLow) loV else 0f)
          val intensity = when {
            isHigh && isLow -> 1.0f
            isHigh -> (hiV / 12.6f).coerceIn(0.45f, 1.0f)
            isLow -> (loV / 12.6f).coerceIn(0.30f, 0.78f)
            else -> 0f
          }
          val status = when {
            !grounded && (loV > 0f || hiV > 0f) -> "NO GND"
            isHigh && isLow -> "HI+LO ${"%.1f".format(activeV)}V"
            isHigh -> "HI SPOT ${"%.1f".format(hiV)}V"
            isLow -> "LO FLOOD ${"%.1f".format(loV)}V"
            else -> "OFF"
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = status,
            isEnergized = isHigh || isLow,
            voltage = activeV,
            currentAmps = amps,
            powerWatts = activeV * amps,
            lightIntensity = intensity,
            highBeamActive = isHigh,
            lowBeamActive = isLow,
          )
        }
        ComponentType.TAILLIGHT -> {
          val grounded = isGrounded(c.id, "GND")
          val tailV = max(pinDcVoltage(c.id, "TAIL"), pinAcVoltage(c.id, "TAIL"))
          val brakeV = pinDcVoltage(c.id, "BRAKE")
          val tailOn = grounded && tailV >= 6.0f
          val brakeOn = grounded && brakeV >= 6.0f
          var amps = 0f
          if (tailOn) {
            val a = tailV / 28f
            amps += a
            if (pinDcVoltage(c.id, "TAIL") > 0f) {
              addNetLoad(findRoot(pinKey(c.id, "TAIL")), a)
              totalDcLoadAmps += a
            }
          }
          if (brakeOn) {
            val a = brakeV / 6.8f
            amps += a
            addNetLoad(findRoot(pinKey(c.id, "BRAKE")), a)
            totalDcLoadAmps += a
          }
          val maxV = max(if (brakeOn) brakeV else 0f, if (tailOn) tailV else 0f)
          val intensity = when {
            brakeOn -> 1.0f
            tailOn -> 0.45f
            else -> 0f
          }
          val status = when {
            !grounded && (tailV > 0f || brakeV > 0f) -> "NO GND"
            brakeOn -> "BRAKE ${"%.1f".format(brakeV)}V"
            tailOn -> "TAIL ${"%.1f".format(tailV)}V"
            else -> "OFF"
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = status,
            isEnergized = tailOn || brakeOn,
            voltage = maxV,
            currentAmps = amps,
            powerWatts = maxV * amps,
            lightIntensity = intensity,
            brakeActive = brakeOn,
          )
        }
        ComponentType.TURN_SIGNAL_L, ComponentType.TURN_SIGNAL_R -> {
          val grounded = isGrounded(c.id, "GND")
          val v = pinDcVoltage(c.id, "POS")
          val active = grounded && v >= 6.0f
          val amps = if (active) v / 12.0f else 0f
          if (active) {
            addNetLoad(findRoot(pinKey(c.id, "POS")), amps)
            totalDcLoadAmps += amps
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              !grounded && v > 0f -> "NO GND"
              active -> "BLINK ${"%.1f".format(v)}V"
              else -> "OFF"
            },
            isEnergized = active,
            voltage = v,
            currentAmps = amps,
            powerWatts = v * amps,
            lightIntensity = if (active) (v / 12.6f).coerceIn(0.35f, 1.0f) else 0f,
            flasherOn = active,
          )
        }
        ComponentType.HORN -> {
          val grounded = isGrounded(c.id, "GND")
          val v = pinDcVoltage(c.id, "IN")
          val active = grounded && v >= 8.0f
          val amps = if (active) v / 4.0f else 0f
          if (active) {
            addNetLoad(findRoot(pinKey(c.id, "IN")), amps)
            totalDcLoadAmps += amps
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              !grounded && v >= 8.0f -> "NO GND"
              active -> "HONK! ${"%.1f".format(amps)}A"
              else -> "SILENT"
            },
            isEnergized = active,
            voltage = v,
            currentAmps = amps,
            powerWatts = v * amps,
          )
        }
        ComponentType.STARTER_MOTOR -> {
          val grounded = isGrounded(c.id, "GND")
          val v = pinDcVoltage(c.id, "POS")
          val cranking = grounded && v >= 8.5f
          val amps = if (cranking) 42.0f else 0f
          if (cranking) {
            addNetLoad(findRoot(pinKey(c.id, "POS")), amps)
            totalDcLoadAmps += amps
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              !grounded && v >= 8.5f -> "NO GND"
              cranking -> "CRANKING 42A"
              else -> "STANDBY"
            },
            isEnergized = cranking,
            voltage = v,
            currentAmps = amps,
            powerWatts = v * amps,
          )
        }
        ComponentType.STARTER_SYSTEM -> {
          val grounded = isGrounded(c.id, "GND")
          val batV = pinDcVoltage(c.id, "BAT_IN")
          val btnV = pinDcVoltage(c.id, "BTN_IN")
          val cranking = grounded && batV >= 8.5f && btnV >= 8.0f && (c.starterPressed || isCranking)
          val amps = if (cranking) 42.0f else 0f
          if (cranking) {
            addNetLoad(findRoot(pinKey(c.id, "BAT_IN")), amps)
            totalDcLoadAmps += amps
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              cranking -> "CRANKING 42A"
              batV >= 9f && btnV >= 8f -> "READY"
              else -> "STANDBY"
            },
            isEnergized = cranking,
            voltage = batV,
            currentAmps = amps,
            powerWatts = batV * amps,
          )
        }
        else -> Unit
      }
    }

    // Solve CDI & Ignition Coil Spark
    val cdiFiringRoots = HashSet<String>()
    for (c in components) {
      if (c.type == ComponentType.CDI_UNIT) {
        val grounded = isGrounded(c.id, "GND")
        val killGrounded = isGrounded(c.id, "KILL")
        val pickupSignal = statorPickupRoots.contains(findRoot(pinKey(c.id, "PICKUP")))
        val pwrRoot = findRoot(pinKey(c.id, "AC_PWR"))
        val hasPower = when (c.cdiMode) {
          CdiMode.AC_CDI -> statorExciterRoots.contains(pwrRoot) || statorAcRoots.contains(pwrRoot)
          CdiMode.DC_CDI -> (dcNetVoltages[pwrRoot] ?: 0f) >= 8.5f
        }
        if (c.cdiMode == CdiMode.DC_CDI && (dcNetVoltages[pwrRoot] ?: 0f) >= 8.5f && grounded) {
          val amps = 1.4f
          addNetLoad(pwrRoot, amps)
          totalDcLoadAmps += amps
        }
        val firing = grounded && hasPower && pickupSignal && !killGrounded && engineRpm > 120f
        if (firing) {
          cdiFiringRoots.add(findRoot(pinKey(c.id, "COIL_OUT")))
        }
        val status = when {
          !grounded -> "NO GND"
          killGrounded -> "KILLED (GND)"
          !hasPower -> if (c.cdiMode == CdiMode.AC_CDI) "NO EXCITER" else "NO +12V"
          engineRpm <= 120f -> "ARMED (${c.cdiMode.label})"
          !pickupSignal -> "NO PICKUP"
          else -> "FIRING ${(engineRpm / 60f).toInt()} Hz"
        }
        compRuntime[c.id] = ComponentRuntimeState(
          componentId = c.id,
          statusText = status,
          isEnergized = firing || hasPower,
          voltage = if (c.cdiMode == CdiMode.AC_CDI) statorExciterVoltage else (dcNetVoltages[pwrRoot] ?: 0f),
          currentAmps = if (firing && c.cdiMode == CdiMode.DC_CDI) 1.4f else if (firing) 0.4f else 0f,
          sparkActive = firing,
        )
      }
    }

    for (c in components) {
      if (c.type == ComponentType.IGNITION_COIL) {
        val grounded = isGrounded(c.id, "GND")
        val primaryPulse = cdiFiringRoots.contains(findRoot(pinKey(c.id, "PRIMARY")))
        val spark = grounded && primaryPulse
        if (spark) sparkFiringAnywhere = true
        compRuntime[c.id] = ComponentRuntimeState(
          componentId = c.id,
          statusText = when {
            !grounded && primaryPulse -> "NO PLUG GND"
            spark -> "SPARK 22 kV!"
            else -> "NO SPARK"
          },
          isEnergized = spark,
          voltage = if (spark) 22000f else 0f,
          sparkActive = spark,
        )
      }
    }

    // Check Fuse Tripping (dead short OR overcurrent > fuseRatingAmps * 1.25f)
    val trippedFuseIds = HashSet<String>()
    for (c in components) {
      if (c.type == ComponentType.MAIN_FUSE && !c.fuseBlown) {
        val r = findRoot(pinKey(c.id, "IN"))
        val ampsOnNet = netLoadAmps[r] ?: 0f
        if (shortRoots.contains(r) || ampsOnNet > c.fuseRatingAmps * 1.25f) {
          trippedFuseIds.add(c.id)
          diagnostics.add(
            DiagnosticMessage(
              DiagnosticSeverity.FAULT,
              "${c.fuseRatingAmps}A Fuse Blown",
              "${c.label} tripped (${if (shortRoots.contains(r)) "Dead Short" else "${"%.1f".format(ampsOnNet)}A overload"})."
            )
          )
        }
      }
    }

    // Battery & Regulator Power Balance
    var netBatteryVoltage = 12.6f
    var netChargingAmps = 0f
    var systemBusVoltage = 0f

    val hasRegCharging = regSourceRoots.values.any { it >= 13.0f }
    val primaryBattery = components.firstOrNull { it.type == ComponentType.BATTERY_12V }
    if (primaryBattery != null && isGrounded(primaryBattery.id, "NEG")) {
      val vOpen = 11.4f + (primaryBattery.batteryChargePct.coerceIn(0f, 100f) / 100f) * 1.4f
      val vSag = (totalDcLoadAmps * 0.045f).coerceAtMost(2.8f)
      val regMax = regSourceRoots.values.maxOrNull() ?: 0f
      if (regMax > vOpen && regOvervoltageIds.isEmpty()) {
        netChargingAmps = ((regMax - vOpen) * 2.4f - totalDcLoadAmps * 0.15f).coerceIn(0f, 8.5f)
        netBatteryVoltage = (regMax - totalDcLoadAmps * 0.015f).coerceIn(11.0f, 14.4f)
      } else {
        netChargingAmps = -totalDcLoadAmps
        netBatteryVoltage = (vOpen - vSag).coerceAtLeast(8.8f)
      }
      systemBusVoltage = netBatteryVoltage
    } else if (hasRegCharging) {
      systemBusVoltage = regSourceRoots.values.maxOrNull() ?: 0f
    }

    for (c in components) {
      if (compRuntime.containsKey(c.id)) continue
      when (c.type) {
        ComponentType.STATOR_COIL -> {
          val grounded = isGrounded(c.id, "GND")
          val active = grounded && engineRpm > 50f
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              !grounded -> "NO GND"
              active -> "${engineRpm.toInt()} RPM • ${"%.1f".format(statorAcVoltage)}V AC"
              else -> "0 RPM"
            },
            isEnergized = active,
            voltage = if (active) statorAcVoltage else 0f,
          )
        }
        ComponentType.REGULATOR_RECTIFIER -> {
          val grounded = isGrounded(c.id, "GND")
          val acIn = statorAcRoots.contains(findRoot(pinKey(c.id, "AC_IN")))
          val outV = pinDcVoltage(c.id, "DC_OUT")
          val faulted = regOvervoltageIds.contains(c.id)
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              faulted -> "NO GND SPIKE!"
              !acIn -> "NO AC IN"
              engineRpm <= 50f -> "STANDBY"
              else -> "REG ${"%.1f".format(outV)}V DC"
            },
            isEnergized = acIn && engineRpm > 50f && grounded,
            voltage = outV,
            currentAmps = if (grounded && outV > 12.8f) netChargingAmps.coerceAtLeast(0f) else 0f,
            isFaulted = faulted,
            faultMessage = if (faulted) "Connect GND to clamp voltage" else null,
          )
        }
        ComponentType.BATTERY_12V -> {
          val grounded = isGrounded(c.id, "NEG")
          val shorted = shortRoots.contains(findRoot(pinKey(c.id, "POS")))
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              shorted -> "SHORT CIRCUIT!"
              !grounded -> "NEG OPEN"
              netChargingAmps > 0.2f -> "${"%.1f".format(netBatteryVoltage)}V (+${"%.1f".format(netChargingAmps)}A)"
              totalDcLoadAmps > 0.1f -> "${"%.1f".format(netBatteryVoltage)}V (-${"%.1f".format(totalDcLoadAmps)}A)"
              else -> "${"%.1f".format(netBatteryVoltage)}V READY"
            },
            isEnergized = grounded && !shorted,
            voltage = if (grounded) netBatteryVoltage else 0f,
            currentAmps = netChargingAmps,
            isFaulted = shorted || !grounded,
          )
        }
        ComponentType.MAIN_FUSE -> {
          val blown = c.fuseBlown || trippedFuseIds.contains(c.id)
          val r = findRoot(pinKey(c.id, "IN"))
          val netAmps = netLoadAmps[r] ?: 0f
          val v = if (blown) pinDcVoltage(c.id, "IN") else pinDcVoltage(c.id, "OUT")
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (blown) "BLOWN ${c.fuseRatingAmps}A" else if (v > 0f) "${c.fuseRatingAmps}A • ${"%.1f".format(netAmps)}A" else "OK ${c.fuseRatingAmps}A",
            isEnergized = !blown && v > 0f,
            voltage = v,
            currentAmps = if (!blown && v > 0f) netAmps else 0f,
            isFaulted = blown,
          )
        }
        ComponentType.RELAY_4PIN -> {
          val energized = energizedRelayIds.contains(c.id)
          val outV = pinDcVoltage(c.id, "NO_87")
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (energized) "CLOSED (30->87)" else "OPEN (COIL OFF)",
            isEnergized = energized,
            voltage = outV,
            relayEnergized = energized,
          )
        }
        ComponentType.RELAY_5PIN -> {
          val energized = energizedRelayIds.contains(c.id)
          val outV = if (energized) pinDcVoltage(c.id, "NO_87") else pinDcVoltage(c.id, "NC_87A")
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (energized) "ON: 30->87 (${"%.1f".format(outV)}V)" else "NC: 30->87a (${"%.1f".format(outV)}V)",
            isEnergized = energized || outV > 0.5f,
            voltage = outV,
            relayEnergized = energized,
          )
        }
        ComponentType.PUSH_BUTTON -> {
          val outV = pinDcVoltage(c.id, "OUT")
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (c.buttonPressed) "PRESSED (${"%.1f".format(outV)}V)" else if (c.buttonLatching) "LATCH OFF" else "PUSH NO",
            isEnergized = c.buttonPressed,
            voltage = outV,
          )
        }
        ComponentType.TOGGLE_SWITCH -> {
          val outV = pinDcVoltage(c.id, "OUT")
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (c.switchClosed) "ON (${"%.1f".format(outV)}V)" else "OFF",
            isEnergized = c.switchClosed,
            voltage = outV,
          )
        }
        ComponentType.IGNITION_SWITCH -> {
          val accV = pinDcVoltage(c.id, "ACC")
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (c.keyState == IgnitionKeyState.ON) "KEY ON (${"%.1f".format(accV)}V)" else "KEY OFF (KILL)",
            isEnergized = c.keyState == IgnitionKeyState.ON && accV > 0f,
            voltage = accV,
          )
        }
        ComponentType.KILL_SWITCH -> {
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (c.killSwitchRun) "RUN" else "KILL (GND)",
            isEnergized = c.killSwitchRun,
            isFaulted = !c.killSwitchRun,
          )
        }
        ComponentType.FLASHER_RELAY -> {
          val active = flasherActiveMap[c.id] == true
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (active) (if (flasherPhaseOn) "FLASH ON" else "FLASH WAIT") else "OFF",
            isEnergized = active && flasherPhaseOn,
            flasherOn = active && flasherPhaseOn,
          )
        }
        ComponentType.SIGNAL_SWITCH -> {
          val v = pinDcVoltage(c.id, "IN")
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = "DIR: ${c.signalSwitchState.label}",
            isEnergized = c.signalSwitchState != SignalSwitchState.OFF && v > 0f,
            voltage = v,
          )
        }
        ComponentType.HAZARD_SWITCH -> {
          val v = pinDcVoltage(c.id, "IN")
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (c.hazardOn) "HAZARD ON (L+R)" else "OFF",
            isEnergized = c.hazardOn && v > 0f,
            voltage = v,
            flasherOn = c.hazardOn && v > 0f && flasherPhaseOn,
          )
        }
        ComponentType.HEADLIGHT_SWITCH -> {
          val v = pinDcVoltage(c.id, "IN")
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = "BEAM: ${c.beamSwitchState.label}",
            isEnergized = c.beamSwitchState != BeamSwitchState.OFF && (v > 0f || pinAcVoltage(c.id, "IN") > 0f),
            voltage = max(v, pinAcVoltage(c.id, "IN")),
          )
        }
        ComponentType.BRAKE_SWITCH -> {
          val v = pinDcVoltage(c.id, "OUT")
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (c.brakePressed) "BRAKE ON" else "RELEASED",
            isEnergized = c.brakePressed && v > 0f,
            voltage = v,
          )
        }
        ComponentType.GROUND_BUS -> {
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = "0.0V CHASSIS",
            isEnergized = true,
            voltage = 0f,
          )
        }
        ComponentType.JUNCTION_NODE -> {
          val v = pinDcVoltage(c.id, "A")
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (v > 0f) "${"%.1f".format(v)}V BUS" else if (isGrounded(c.id, "A")) "0V GND BUS" else "SPLICE",
            isEnergized = v > 0f || isGrounded(c.id, "A"),
            voltage = v,
          )
        }
        else -> Unit
      }
    }

    // Resolve Pin & Wire Runtime States
    val pinStates = HashMap<String, PinRuntimeState>()
    for (c in components) {
      for (p in ComponentPinCatalog.pinsFor(c.type)) {
        val key = pinKey(c.id, p.id)
        val root = findRoot(key)
        val kind: SignalKind
        val volts: Float
        when {
          shortRoots.contains(root) -> {
            kind = SignalKind.FAULT_SHORT
            volts = 0f
          }
          cdiFiringRoots.contains(root) -> {
            kind = SignalKind.HV_CDI_PULSE
            volts = 220f
          }
          statorExciterRoots.contains(root) -> {
            kind = SignalKind.HV_CDI_PULSE
            volts = statorExciterVoltage
          }
          statorPickupRoots.contains(root) -> {
            kind = SignalKind.HV_CDI_PULSE
            volts = 4.5f
          }
          flasherPulsedRoots.containsKey(root) -> {
            val pv = flasherPulsedRoots[root] ?: 0f
            kind = if (pv > 0f) SignalKind.PULSED_FLASHER else SignalKind.NONE
            volts = pv
          }
          (dcNetVoltages[root] ?: 0f) > 0.5f -> {
            kind = SignalKind.DC_POWER
            volts = dcNetVoltages[root] ?: 0f
          }
          statorAcRoots.contains(root) -> {
            kind = SignalKind.AC_STATOR
            volts = statorAcVoltage
          }
          groundRoots.contains(root) -> {
            kind = SignalKind.GROUND
            volts = 0f
          }
          else -> {
            kind = SignalKind.NONE
            volts = 0f
          }
        }
        pinStates[key] = PinRuntimeState(key, volts, kind, netLoadAmps[root] ?: 0f)
      }
    }

    val wireStates = HashMap<String, WireRuntimeState>()
    for (w in wires) {
      val fromKey = pinKey(w.fromComponentId, w.fromPinId)
      val root = findRoot(fromKey)
      val ps = pinStates[fromKey] ?: PinRuntimeState(fromKey, 0f, SignalKind.NONE)
      val fromType = compById[w.fromComponentId]?.type
      val toType = compById[w.toComponentId]?.type

      val isGroundWire = ps.signalKind == SignalKind.GROUND
      val flowReversed = when {
        isGroundWire -> toType != ComponentType.GROUND_BUS && fromType == ComponentType.GROUND_BUS
        fromType in setOf(
          ComponentType.HEADLIGHT,
          ComponentType.AUX_LIGHT,
          ComponentType.TAILLIGHT,
          ComponentType.TURN_SIGNAL_L,
          ComponentType.TURN_SIGNAL_R,
          ComponentType.HORN,
          ComponentType.STARTER_MOTOR,
          ComponentType.IGNITION_COIL,
        ) -> true
        toType in setOf(ComponentType.BATTERY_12V, ComponentType.STATOR_COIL) -> true
        else -> false
      }

      val branchAmps = when (ps.signalKind) {
        SignalKind.FAULT_SHORT -> 48f
        SignalKind.GROUND -> if (totalDcLoadAmps > 0f) totalDcLoadAmps.coerceAtMost(8f) else 0f
        SignalKind.DC_POWER, SignalKind.PULSED_FLASHER -> {
          val loadOnNet = netLoadAmps[root] ?: 0f
          if (loadOnNet > 0f) loadOnNet
          else if (fromType == ComponentType.BATTERY_12V || toType == ComponentType.BATTERY_12V ||
            fromType == ComponentType.MAIN_FUSE || toType == ComponentType.MAIN_FUSE ||
            fromType == ComponentType.RELAY_4PIN || toType == ComponentType.RELAY_4PIN ||
            fromType == ComponentType.RELAY_5PIN || toType == ComponentType.RELAY_5PIN ||
            fromType == ComponentType.HAZARD_SWITCH || toType == ComponentType.HAZARD_SWITCH ||
            fromType == ComponentType.IGNITION_SWITCH || toType == ComponentType.IGNITION_SWITCH
          ) totalDcLoadAmps else 0f
        }
        SignalKind.AC_STATOR -> if (engineRpm > 50f) 2.5f else 0f
        SignalKind.HV_CDI_PULSE -> if (engineRpm > 120f) 1.2f else 0f
        SignalKind.NONE -> 0f
      }

      wireStates[w.id] = WireRuntimeState(
        wireId = w.id,
        energized = ps.signalKind != SignalKind.NONE && (ps.signalKind != SignalKind.GROUND || totalDcLoadAmps > 0f || sparkFiringAnywhere),
        currentAmps = branchAmps,
        voltage = ps.voltage,
        signalKind = ps.signalKind,
        flowReversed = flowReversed,
        isFaultShort = ps.signalKind == SignalKind.FAULT_SHORT,
      )
    }

    val (waveLabel, samples) = buildOscilloscopeWaveform(
      selectedWireId = selectedWireId,
      selectedComponentId = selectedComponentId,
      wires = wires,
      wireStates = wireStates,
      compById = compById,
      compRuntime = compRuntime,
      engineRpm = engineRpm,
      simTimeSec = simTimeSec,
      flasherPhaseOn = flasherPhaseOn,
      statorAcVoltage = statorAcVoltage,
      systemBusVoltage = systemBusVoltage,
    )

    return SimulationSnapshot(
      simTimeSec = simTimeSec,
      engineRpm = engineRpm,
      isCranking = isCranking,
      isSparkFiring = sparkFiringAnywhere,
      flasherPhaseOn = flasherPhaseOn,
      batteryVoltage = netBatteryVoltage,
      systemBusVoltage = systemBusVoltage,
      totalLoadAmps = totalDcLoadAmps,
      chargingAmps = netChargingAmps,
      statorAcVoltage = statorAcVoltage,
      pinStates = pinStates,
      wireStates = wireStates,
      componentStates = compRuntime,
      diagnostics = diagnostics,
      trippedFuseIds = trippedFuseIds,
      waveformSamples = samples,
      waveformLabel = waveLabel,
    )
  }

  private fun buildOscilloscopeWaveform(
    selectedWireId: String?,
    selectedComponentId: String?,
    wires: List<WireConnection>,
    wireStates: Map<String, WireRuntimeState>,
    compById: Map<String, PlacedComponent>,
    compRuntime: Map<String, ComponentRuntimeState>,
    engineRpm: Float,
    simTimeSec: Float,
    flasherPhaseOn: Boolean,
    statorAcVoltage: Float,
    systemBusVoltage: Float,
  ): Pair<String, List<Float>> {
    val samplesCount = 48
    val wire = wires.firstOrNull { it.id == selectedWireId }
    val wireState = wire?.let { wireStates[it.id] }
    if (wire != null && wireState != null) {
      val label = "${wire.wireColor.displayName} • ${"%.1f".format(wireState.voltage)}V • ${"%.1f".format(wireState.currentAmps)}A"
      val samples = List(samplesCount) { i ->
        val t = simTimeSec + i * 0.015f
        when (wireState.signalKind) {
          SignalKind.AC_STATOR -> {
            val freq = (engineRpm / 60f).coerceAtLeast(1f) * 0.35f
            (sin(2.0 * PI * freq * t) * (statorAcVoltage / 42f).coerceIn(0.15f, 1f)).toFloat()
          }
          SignalKind.HV_CDI_PULSE -> {
            val period = (60f / engineRpm.coerceAtLeast(300f)).coerceIn(0.05f, 0.4f)
            val phase = (t % period) / period
            if (phase < 0.12f) 0.95f else if (phase < 0.22f) -0.45f else 0f
          }
          SignalKind.PULSED_FLASHER -> if (flasherPhaseOn) 0.85f else 0.0f
          SignalKind.DC_POWER -> (wireState.voltage / 15f).coerceIn(0.1f, 0.95f)
          SignalKind.FAULT_SHORT -> ((i % 2) * 2 - 1) * 0.95f
          SignalKind.GROUND, SignalKind.NONE -> 0f
        }
      }
      return label to samples
    }

    val comp = compById[selectedComponentId]
    val cs = comp?.let { compRuntime[it.id] }
    if (comp != null && cs != null) {
      val label = "${comp.label} • ${cs.statusText}"
      val samples = List(samplesCount) { i ->
        val t = simTimeSec + i * 0.015f
        when (comp.type) {
          ComponentType.STATOR_COIL -> {
            if (cs.isEnergized) {
              val freq = (engineRpm / 60f).coerceAtLeast(1f) * 0.35f
              (sin(2.0 * PI * freq * t) * (statorAcVoltage / 42f).coerceIn(0.15f, 1f)).toFloat()
            } else 0f
          }
          ComponentType.CDI_UNIT, ComponentType.IGNITION_COIL -> {
            if (cs.sparkActive) {
              val period = (60f / engineRpm.coerceAtLeast(300f)).coerceIn(0.05f, 0.4f)
              val phase = (t % period) / period
              if (phase < 0.12f) 0.98f else if (phase < 0.20f) -0.40f else 0f
            } else 0f
          }
          ComponentType.FLASHER_RELAY, ComponentType.TURN_SIGNAL_L, ComponentType.TURN_SIGNAL_R -> {
            if (cs.flasherOn) 0.85f else 0f
          }
          else -> if (cs.isEnergized) (cs.voltage / 15f).coerceIn(0.15f, 0.92f) else 0f
        }
      }
      return label to samples
    }

    val label = if (engineRpm > 100f || systemBusVoltage > 1f) {
      "Bus ${"%.1f".format(systemBusVoltage)}V • ${engineRpm.toInt()} RPM"
    } else {
      "Custom Workbench • Tap + to add parts & wire"
    }
    val samples = List(samplesCount) { i ->
      val t = simTimeSec + i * 0.015f
      if (engineRpm > 80f) {
        val ripple = sin(2.0 * PI * 4.0 * t).toFloat() * 0.04f
        ((systemBusVoltage / 15f) + ripple).coerceIn(0f, 1f)
      } else {
        (systemBusVoltage / 15f).coerceIn(0f, 1f)
      }
    }
    return label to samples
  }
}
