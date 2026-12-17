package com.example.sim

import com.example.model.BeamSwitchState
import com.example.model.CdiMode
import com.example.model.ComponentPinCatalog
import com.example.model.ComponentType
import com.example.model.FlasherType
import com.example.model.GearShiftPress
import com.example.model.IgnitionKeyState
import com.example.model.LightTechnology
import com.example.model.MultimeterMode
import com.example.model.PlacedComponent
import com.example.model.RegulatorType
import com.example.model.SignalSwitchState
import com.example.model.StatorType
import com.example.model.WireConnection
import com.example.model.WireGauge
import java.util.PriorityQueue
import kotlin.math.PI
import kotlin.math.abs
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
    timerTrackers: Map<String, TimerTrackState> = emptyMap(),
  ): SimulationSnapshot {
    val compById = components.associateBy { it.id }

    // Iterative Union-Find so chained relays and NE555 outputs energize cleanly (up to 4 passes)
    var energizedRelayIds = emptySet<String>()
    var activeTimerOutIds = emptySet<String>()
    var nextTimerTrackers = HashMap<String, TimerTrackState>()
    lateinit var parent: HashMap<String, String>
    lateinit var groundRoots: HashSet<String>
    lateinit var statorAcRoots: HashSet<String>
    lateinit var statorExciterRoots: HashSet<String>
    lateinit var statorPickupRoots: HashSet<String>
    lateinit var statorFullWaveLegsByComp: HashMap<String, Pair<String, String>>
    lateinit var statorFloatingShortIds: HashSet<String>
    lateinit var statorSingleLegWarnIds: HashSet<String>
    lateinit var dcNetVoltages: HashMap<String, Float>
    lateinit var batterySourceRoots: HashMap<String, Float>
    lateinit var regSourceRoots: HashMap<String, Float>
    lateinit var shortRoots: HashSet<String>
    lateinit var regOvervoltageIds: HashSet<String>
    lateinit var regSenseOpenIds: HashSet<String>
    lateinit var regSenseShortIds: HashSet<String>
    lateinit var halfWaveRegOnFullWaveStatorIds: HashSet<String>
    lateinit var acLimitedRoots: HashSet<String>
    var maxRegChargeEfficiency = 1.0f

    val statorAcVoltage = if (engineRpm > 50f) min(42f, 4.5f + engineRpm * 0.0052f) else 0f
    val statorExciterVoltage = if (engineRpm > 80f) min(210f, 32f + engineRpm * 0.032f) else 0f

    fun buildAndResolveNets(activeRelays: Set<String>, activeTimers: Set<String>) {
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
        for (p in ComponentPinCatalog.pinsFor(c)) {
          ensure(pinKey(c.id, p.id))
        }
      }

      for (c in components) {
        when (c.type) {
          ComponentType.GROUND_BUS -> Unit
          ComponentType.JUNCTION_NODE -> {
            union(pinKey(c.id, "A"), pinKey(c.id, "B"))
            union(pinKey(c.id, "A"), pinKey(c.id, "C"))
            union(pinKey(c.id, "A"), pinKey(c.id, "D"))
          }
          ComponentType.TERMINAL_BLOCK -> {
            val n = c.effectiveTerminalCount()
            for (i in 1..n) {
              union(pinKey(c.id, "T${i}_TOP"), pinKey(c.id, "T${i}_BOT"))
            }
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
          ComponentType.STARTER_RELAY -> {
            if (activeRelays.contains(c.id)) {
              union(pinKey(c.id, "BAT_30"), pinKey(c.id, "MTR_87"))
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
          ComponentType.NE555_DELAY_OFF,
          ComponentType.NE555_DELAY_ON,
          ComponentType.MONOSTABLE_TIMER -> {
            if (activeTimers.contains(c.id)) {
              union(pinKey(c.id, "VCC"), pinKey(c.id, "OUT"))
            }
          }
          ComponentType.GEAR_UP_DOWN_SWITCH -> {
            when (c.gearShiftPress) {
              GearShiftPress.UP -> union(pinKey(c.id, "IN"), pinKey(c.id, "UP"))
              GearShiftPress.DOWN -> union(pinKey(c.id, "IN"), pinKey(c.id, "DN"))
              GearShiftPress.NONE -> Unit
            }
          }
          ComponentType.TRANSMISSION_GEARBOX -> {
            val gear = c.currentGear.coerceIn(0, c.gearboxMaxMode.maxGear)
            val gearPin = when (gear) {
              0 -> "G_N"
              1 -> "G_1"
              2 -> "G_2"
              3 -> "G_3"
              4 -> "G_4"
              5 -> "G_5"
              6 -> "G_6"
              else -> null
            }
            if (gearPin != null) {
              union(pinKey(c.id, gearPin), pinKey(c.id, "GND"))
            }
          }
          ComponentType.VOLT_AMMETER -> {
            union(pinKey(c.id, "SHUNT_IN"), pinKey(c.id, "SHUNT_OUT"))
          }
          ComponentType.MULTIMETER -> {
            if (c.multimeterMode == MultimeterMode.DC_AMPS) {
              union(pinKey(c.id, "POS"), pinKey(c.id, "COM"))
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
      statorFullWaveLegsByComp = HashMap()
      statorFloatingShortIds = HashSet()
      statorSingleLegWarnIds = HashSet()

      for (c in components) {
        if (c.type != ComponentType.STATOR_COIL || engineRpm <= 50f) continue
        val gndOk = groundRoots.contains(find(pinKey(c.id, "GND")))
        when (c.statorType) {
          StatorType.FOUR_WIRE_HALF_WAVE -> {
            if (gndOk) {
              statorAcRoots.add(find(pinKey(c.id, "AC_OUT")))
              statorExciterRoots.add(find(pinKey(c.id, "EXCITER")))
              statorPickupRoots.add(find(pinKey(c.id, "PICKUP")))
            }
          }
          StatorType.FIVE_WIRE_HALF_WAVE -> {
            if (gndOk) {
              statorAcRoots.add(find(pinKey(c.id, "AC_OUT")))
              statorAcRoots.add(find(pinKey(c.id, "CHARGE")))
              statorExciterRoots.add(find(pinKey(c.id, "EXCITER")))
              statorPickupRoots.add(find(pinKey(c.id, "PICKUP")))
            }
          }
          StatorType.FOUR_WIRE_FULL_WAVE, StatorType.FIVE_WIRE_FULL_WAVE -> {
            val ac1 = find(pinKey(c.id, "AC_OUT"))
            val ac2 = find(pinKey(c.id, "AC_2"))
            val ac1Gnd = groundRoots.contains(ac1)
            val ac2Gnd = groundRoots.contains(ac2)
            if (ac1Gnd && ac2Gnd) {
              statorFloatingShortIds.add(c.id)
            } else {
              if (ac1Gnd || ac2Gnd) statorSingleLegWarnIds.add(c.id)
              if (!ac1Gnd) statorAcRoots.add(ac1)
              if (!ac2Gnd) statorAcRoots.add(ac2)
              if (!ac1Gnd && !ac2Gnd && ac1 != ac2) {
                statorFullWaveLegsByComp[c.id] = ac1 to ac2
              }
            }
            if (gndOk) {
              statorPickupRoots.add(find(pinKey(c.id, "PICKUP")))
              if (c.statorType == StatorType.FIVE_WIRE_FULL_WAVE) {
                statorExciterRoots.add(find(pinKey(c.id, "EXCITER")))
              }
            }
          }
        }
      }

      batterySourceRoots = HashMap()
      regSourceRoots = HashMap()
      shortRoots = HashSet()
      regOvervoltageIds = HashSet()
      regSenseOpenIds = HashSet()
      regSenseShortIds = HashSet()
      halfWaveRegOnFullWaveStatorIds = HashSet()
      acLimitedRoots = HashSet()
      maxRegChargeEfficiency = 1.0f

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
          val acRoot = find(pinKey(c.id, "AC_IN"))
          val senseRoot = find(pinKey(c.id, "SENSE"))
          val acConnected = statorAcRoots.contains(acRoot) || statorAcRoots.contains(senseRoot)
          val isFullWaveStatorFed = statorFullWaveLegsByComp.values.any { (a1, a2) ->
            (acRoot == a1 && senseRoot == a2) || (acRoot == a2 && senseRoot == a1)
          }
          val regGrounded = groundRoots.contains(find(pinKey(c.id, "GND")))
          val dcRoot = find(pinKey(c.id, "DC_OUT"))
          val isFivePin = c.regulatorType.pinCount == 5
          val ignSenseRoot = if (isFivePin) find(pinKey(c.id, "IGN_SENSE")) else ""
          val senseShorted = isFivePin && groundRoots.contains(ignSenseRoot)
          if (senseShorted) {
            regSenseShortIds.add(c.id)
            shortRoots.add(ignSenseRoot)
          }
          val senseLive = isFivePin && !senseShorted && (
            batterySourceRoots.containsKey(ignSenseRoot) ||
              regSourceRoots.containsKey(ignSenseRoot) ||
              ignSenseRoot == dcRoot
            )
          if (acConnected && engineRpm > 50f) {
            if (regGrounded) {
              acLimitedRoots.add(acRoot)
              acLimitedRoots.add(senseRoot)
              if (isFivePin && !senseLive && !senseShorted) {
                regSenseOpenIds.add(c.id)
              }
              when (c.regulatorType) {
                RegulatorType.AC_ONLY_LIMITER -> {
                  // AC shunt limiter only caps AC lighting rail; no DC battery charge output
                }
                RegulatorType.HALF_WAVE_AC -> {
                  val regV = min(13.8f, 11.7f + (engineRpm / 2800f) * 2.1f).coerceAtLeast(12.0f)
                  maxRegChargeEfficiency = max(maxRegChargeEfficiency, if (isFullWaveStatorFed) 0.70f else 0.55f)
                  if (isFullWaveStatorFed) halfWaveRegOnFullWaveStatorIds.add(c.id)
                  if (groundRoots.contains(dcRoot)) shortRoots.add(dcRoot)
                  else regSourceRoots[dcRoot] = max(regSourceRoots[dcRoot] ?: 0f, regV)
                }
                RegulatorType.HALF_WAVE_5PIN -> {
                  val regV = if (senseLive) {
                    min(14.15f, 12.0f + (engineRpm / 2350f) * 2.15f).coerceAtLeast(12.2f)
                  } else {
                    min(14.95f, 12.3f + (engineRpm / 2100f) * 2.65f).coerceAtLeast(12.4f)
                  }
                  maxRegChargeEfficiency = max(maxRegChargeEfficiency, if (isFullWaveStatorFed) 0.78f else 0.62f)
                  if (isFullWaveStatorFed) halfWaveRegOnFullWaveStatorIds.add(c.id)
                  if (groundRoots.contains(dcRoot)) shortRoots.add(dcRoot)
                  else regSourceRoots[dcRoot] = max(regSourceRoots[dcRoot] ?: 0f, regV)
                }
                RegulatorType.FULL_WAVE_SHUNT -> {
                  val regV = if (isFullWaveStatorFed) {
                    min(14.35f, 12.1f + (engineRpm / 1900f) * 2.25f).coerceAtLeast(12.4f)
                  } else {
                    min(14.15f, 11.75f + (engineRpm / 2250f) * 2.4f).coerceAtLeast(12.15f)
                  }
                  maxRegChargeEfficiency = max(maxRegChargeEfficiency, if (isFullWaveStatorFed) 1.30f else 1.0f)
                  if (groundRoots.contains(dcRoot)) shortRoots.add(dcRoot)
                  else regSourceRoots[dcRoot] = max(regSourceRoots[dcRoot] ?: 0f, regV)
                }
                RegulatorType.FULL_WAVE_5PIN -> {
                  val regV = if (senseLive) {
                    if (isFullWaveStatorFed) {
                      min(14.40f, 12.3f + (engineRpm / 1700f) * 2.10f).coerceAtLeast(12.5f)
                    } else {
                      min(14.20f, 12.0f + (engineRpm / 2050f) * 2.20f).coerceAtLeast(12.25f)
                    }
                  } else {
                    min(15.10f, 12.5f + (engineRpm / 1600f) * 2.60f).coerceAtLeast(12.6f)
                  }
                  maxRegChargeEfficiency = max(maxRegChargeEfficiency, if (isFullWaveStatorFed) 1.38f else 1.05f)
                  if (groundRoots.contains(dcRoot)) shortRoots.add(dcRoot)
                  else regSourceRoots[dcRoot] = max(regSourceRoots[dcRoot] ?: 0f, regV)
                }
                RegulatorType.MOSFET_SERIES -> {
                  val regV = if (isFullWaveStatorFed) {
                    min(14.45f, 12.8f + (engineRpm / 1450f) * 1.65f).coerceAtLeast(12.8f)
                  } else {
                    min(14.35f, 12.5f + (engineRpm / 1650f) * 1.85f).coerceAtLeast(12.5f)
                  }
                  maxRegChargeEfficiency = max(maxRegChargeEfficiency, if (isFullWaveStatorFed) 1.50f else 1.25f)
                  if (groundRoots.contains(dcRoot)) shortRoots.add(dcRoot)
                  else regSourceRoots[dcRoot] = max(regSourceRoots[dcRoot] ?: 0f, regV)
                }
              }
            } else {
              regOvervoltageIds.add(c.id)
              if (c.regulatorType != RegulatorType.AC_ONLY_LIMITER) {
                regSourceRoots[dcRoot] = max(regSourceRoots[dcRoot] ?: 0f, min(22f, statorAcVoltage * 0.9f))
              }
            }
          }
        }
      }

      dcNetVoltages = HashMap()
      for ((r, v) in batterySourceRoots) dcNetVoltages[r] = max(dcNetVoltages[r] ?: 0f, v)
      for ((r, v) in regSourceRoots) dcNetVoltages[r] = max(dcNetVoltages[r] ?: 0f, v)

      // Directional Diode conduction passes (ANODE -> CATHODE with 0.7V drop, blocks reverse backfeed)
      for (pass in 0 until 3) {
        var changed = false
        for (c in components) {
          if (c.type != ComponentType.DIODE) continue
          val aRoot = find(pinKey(c.id, "ANODE"))
          val kRoot = find(pinKey(c.id, "CATHODE"))
          val vA = dcNetVoltages[aRoot] ?: 0f
          val vK = dcNetVoltages[kRoot] ?: 0f
          val acA = statorAcRoots.contains(aRoot)
          val kGrounded = groundRoots.contains(kRoot)

          if (vA >= 1.2f) {
            if (kGrounded) {
              if (shortRoots.add(aRoot)) changed = true
            } else {
              val fwdV = (vA - 0.7f).coerceAtLeast(0.5f)
              if (fwdV > vK + 0.01f) {
                dcNetVoltages[kRoot] = fwdV
                changed = true
              }
            }
          } else if (acA) {
            if (kGrounded) {
              if (shortRoots.add(aRoot)) changed = true
            } else {
              val rectV = (min(14.5f, statorAcVoltage * 0.72f) - 0.7f).coerceAtLeast(0f)
              if (rectV >= 1.0f && rectV > vK + 0.01f) {
                dcNetVoltages[kRoot] = rectV
                changed = true
              }
            }
          } else if (kGrounded && !groundRoots.contains(aRoot)) {
            // Low-side / ground-sinking safety diode (Anode -> Cathode -> GND)
            groundRoots.add(aRoot)
            changed = true
          }
        }
        if (!changed) break
      }
    }

    fun findRoot(key: String): String {
      var cur = parent[key] ?: return key
      while (parent[cur] != cur) {
        cur = parent[cur] ?: cur
      }
      return cur
    }

    // Run up to 4 relay & NE555 timer resolution passes
    for (pass in 0 until 4) {
      buildAndResolveNets(energizedRelayIds, activeTimerOutIds)
      val nextRelays = HashSet<String>()
      val nextTimers = HashSet<String>()
      val computedTrackers = HashMap<String, TimerTrackState>()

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
        } else if (c.type == ComponentType.STARTER_RELAY) {
          val r85 = findRoot(pinKey(c.id, "SW_85"))
          val r86 = findRoot(pinKey(c.id, "GND_86"))
          val v85 = dcNetVoltages[r85] ?: 0f
          val v86 = dcNetVoltages[r86] ?: 0f
          val g85 = groundRoots.contains(r85)
          val g86 = groundRoots.contains(r86)
          val energized = (v85 >= 8.0f && g86) || (v86 >= 8.0f && g85)
          if (energized) nextRelays.add(c.id)
        } else if (c.type == ComponentType.NE555_DELAY_ON ||
          c.type == ComponentType.NE555_DELAY_OFF ||
          c.type == ComponentType.MONOSTABLE_TIMER
        ) {
          val vccV = dcNetVoltages[findRoot(pinKey(c.id, "VCC"))] ?: 0f
          val gndOk = groundRoots.contains(findRoot(pinKey(c.id, "GND")))
          val trigV = dcNetVoltages[findRoot(pinKey(c.id, "TRIG"))] ?: 0f
          val vccOk = vccV >= 8.5f && gndOk
          val trigHigh = vccOk && trigV >= 6.0f
          val prev = timerTrackers[c.id] ?: TimerTrackState()

          when (c.type) {
            ComponentType.NE555_DELAY_ON -> {
              if (!vccOk || !trigHigh) {
                computedTrackers[c.id] = TimerTrackState(prevTrigHigh = false, edgeTimeSec = simTimeSec, hasTriggered = false)
              } else {
                val startSec = if (!prev.prevTrigHigh) simTimeSec else prev.edgeTimeSec
                val elapsed = (simTimeSec - startSec).coerceAtLeast(0f)
                val outOn = elapsed >= c.timerDelaySec
                if (outOn) nextTimers.add(c.id)
                computedTrackers[c.id] = TimerTrackState(prevTrigHigh = true, edgeTimeSec = startSec, hasTriggered = outOn)
              }
            }
            ComponentType.NE555_DELAY_OFF -> {
              if (!vccOk) {
                computedTrackers[c.id] = TimerTrackState(prevTrigHigh = false, edgeTimeSec = -1000f, hasTriggered = false)
              } else if (trigHigh) {
                nextTimers.add(c.id)
                computedTrackers[c.id] = TimerTrackState(prevTrigHigh = true, edgeTimeSec = simTimeSec, hasTriggered = true)
              } else {
                val edgeSec = if (prev.prevTrigHigh) simTimeSec else prev.edgeTimeSec
                val hadTrig = if (prev.prevTrigHigh) true else prev.hasTriggered
                val elapsed = (simTimeSec - edgeSec).coerceAtLeast(0f)
                val outOn = hadTrig && elapsed < c.timerDelaySec
                if (outOn) nextTimers.add(c.id)
                computedTrackers[c.id] = TimerTrackState(prevTrigHigh = false, edgeTimeSec = edgeSec, hasTriggered = outOn)
              }
            }
            ComponentType.MONOSTABLE_TIMER -> {
              if (!vccOk) {
                computedTrackers[c.id] = TimerTrackState(prevTrigHigh = false, edgeTimeSec = -1000f, hasTriggered = false)
              } else if (prev.hasTriggered) {
                val elapsed = (simTimeSec - prev.edgeTimeSec).coerceAtLeast(0f)
                val pulseOn = elapsed < c.timerDelaySec
                if (pulseOn) nextTimers.add(c.id)
                computedTrackers[c.id] = TimerTrackState(
                  prevTrigHigh = trigHigh,
                  edgeTimeSec = prev.edgeTimeSec,
                  hasTriggered = pulseOn,
                )
              } else if (trigHigh && !prev.prevTrigHigh) {
                nextTimers.add(c.id)
                computedTrackers[c.id] = TimerTrackState(
                  prevTrigHigh = true,
                  edgeTimeSec = simTimeSec,
                  hasTriggered = true,
                )
              } else {
                computedTrackers[c.id] = TimerTrackState(
                  prevTrigHigh = trigHigh,
                  edgeTimeSec = -1000f,
                  hasTriggered = false,
                )
              }
            }
            else -> Unit
          }
        }
      }
      nextTimerTrackers = computedTrackers
      if (nextRelays == energizedRelayIds && nextTimers == activeTimerOutIds) break
      energizedRelayIds = nextRelays
      activeTimerOutIds = nextTimers
    }
    // Final net resolve with settled relays & timers
    buildAndResolveNets(energizedRelayIds, activeTimerOutIds)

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
      if (regSenseShortIds.contains(c.id)) {
        diagnostics.add(
          DiagnosticMessage(
            DiagnosticSeverity.FAULT,
            "5-Pin Reg Sense Shorted",
            "${c.label} SNS+ (Black) is shorted to Chassis Ground!"
          )
        )
      } else if (regSenseOpenIds.contains(c.id)) {
        diagnostics.add(
          DiagnosticMessage(
            DiagnosticSeverity.WARNING,
            "5-Pin IGN_SENSE Open",
            "Connect ${c.label} SNS+ (Black) to Key ACC +12V for stable 14.2-14.4V clamping."
          )
        )
      }
      if (statorFloatingShortIds.contains(c.id)) {
        diagnostics.add(
          DiagnosticMessage(
            DiagnosticSeverity.FAULT,
            "Floating Stator Shorted to GND",
            "${c.label} is a floating full-wave stator — do not connect AC1 & AC2 to Chassis Ground!"
          )
        )
      } else if (statorSingleLegWarnIds.contains(c.id)) {
        diagnostics.add(
          DiagnosticMessage(
            DiagnosticSeverity.INFO,
            "Floating AC Leg Grounded",
            "${c.label} has one full-wave AC leg grounded; disconnect it from Chassis Ground for true full-wave DC."
          )
        )
      }
      if (halfWaveRegOnFullWaveStatorIds.contains(c.id)) {
        diagnostics.add(
          DiagnosticMessage(
            DiagnosticSeverity.INFO,
            "Half-Wave Reg on Full-Wave Stator",
            "Switch ${c.label} to Full-Wave or MOSFET reg to utilize both floating stator legs."
          )
        )
      }
    }

    // Flasher Relay oscillation (2-pin series flasher: B_IN -> L_OUT, supports Thermal vs Electronic LED)
    val signalLights = components.filter {
      it.type == ComponentType.TURN_SIGNAL_L || it.type == ComponentType.TURN_SIGNAL_R
    }
    val lowWattSignals = signalLights.isNotEmpty() && signalLights.all { it.effectiveWattage() < 8 }

    val flasherPulsedRoots = HashMap<String, Float>()
    val flasherActiveMap = HashMap<String, Boolean>()
    val flasherPhaseMap = HashMap<String, Boolean>()
    var anyFlasherPhaseOn = (simTimeSec % 0.72f) < 0.42f

    for (c in components) {
      if (c.type == ComponentType.FLASHER_RELAY) {
        val bRoot = findRoot(pinKey(c.id, "B_IN"))
        val inV = dcNetVoltages[bRoot] ?: 0f
        val powered = inV >= 9.0f
        flasherActiveMap[c.id] = powered
        val hyperflash = c.flasherType == FlasherType.THERMAL_2PIN && lowWattSignals
        val phaseOn = if (hyperflash) (simTimeSec % 0.34f) < 0.19f else (simTimeSec % 0.72f) < 0.42f
        flasherPhaseMap[c.id] = phaseOn
        if (powered) {
          anyFlasherPhaseOn = phaseOn
          if (hyperflash) {
            diagnostics.add(
              DiagnosticMessage(
                DiagnosticSeverity.INFO,
                "LED Hyperflash Detected",
                "${c.label} is a Thermal flasher driving <8W signals — switch to Electronic (LED) flasher or higher wattage."
              )
            )
          }
          val lRoot = findRoot(pinKey(c.id, "L_OUT"))
          if (phaseOn) {
            flasherPulsedRoots[lRoot] = max(flasherPulsedRoots[lRoot] ?: 0f, inV)
            dcNetVoltages[lRoot] = max(dcNetVoltages[lRoot] ?: 0f, inV)
          } else {
            flasherPulsedRoots[lRoot] = 0f
          }
        }
      }
    }
    // Forward flasher pulses across blocking diodes (supports single-bulb dual-diode dash turn indicator)
    for (pass in 0 until 2) {
      for (c in components) {
        if (c.type != ComponentType.DIODE) continue
        val aRoot = findRoot(pinKey(c.id, "ANODE"))
        val kRoot = findRoot(pinKey(c.id, "CATHODE"))
        val pulseA = flasherPulsedRoots[aRoot]
        if (pulseA != null) {
          val fwd = if (pulseA >= 1.2f) (pulseA - 0.7f).coerceAtLeast(0f) else 0f
          val prevK = flasherPulsedRoots[kRoot] ?: -1f
          if (fwd > prevK) {
            flasherPulsedRoots[kRoot] = fwd
          }
          if (fwd >= 1.0f) {
            dcNetVoltages[kRoot] = max(dcNetVoltages[kRoot] ?: 0f, fwd)
          }
        }
      }
    }

    // Solve Load Currents & Branch Power
    val netLoadAmps = HashMap<String, Float>()
    val pinLoadAmps = HashMap<String, Float>()
    val compRuntime = HashMap<String, ComponentRuntimeState>()

    fun addNetLoad(root: String, amps: Float) {
      netLoadAmps[root] = (netLoadAmps[root] ?: 0f) + amps
    }

    fun addPinLoad(compId: String, pinId: String, amps: Float) {
      val pk = pinKey(compId, pinId)
      pinLoadAmps[pk] = (pinLoadAmps[pk] ?: 0f) + amps
      addNetLoad(findRoot(pk), amps)
    }

    var totalDcLoadAmps = 0f
    var sparkFiringAnywhere = false

    fun pinDcVoltage(compId: String, pinId: String): Float =
      dcNetVoltages[findRoot(pinKey(compId, pinId))] ?: 0f

    fun pinAcVoltage(compId: String, pinId: String): Float {
      val r = findRoot(pinKey(compId, pinId))
      return if (statorAcRoots.contains(r)) {
        if (acLimitedRoots.contains(r)) min(12.8f, statorAcVoltage) else statorAcVoltage
      } else 0f
    }

    // Relay coil draw (~0.18A standard relay, ~0.85A starter solenoid)
    for (relayId in energizedRelayIds) {
      val relayComp = compById[relayId]
      val isStarter = relayComp?.type == ComponentType.STARTER_RELAY
      val pinA = if (isStarter) "SW_85" else "COIL_85"
      val pinB = if (isStarter) "GND_86" else "COIL_86"
      val rA = findRoot(pinKey(relayId, pinA))
      val rB = findRoot(pinKey(relayId, pinB))
      val coilPin = if ((dcNetVoltages[rA] ?: 0f) >= 8.0f) pinA else pinB
      val coilAmps = if (isStarter) 0.85f else 0.18f
      addPinLoad(relayId, coilPin, coilAmps)
      totalDcLoadAmps += coilAmps
    }

    for (c in components) {
      when (c.type) {
        ComponentType.REGULATOR_RECTIFIER -> {
          if (c.regulatorType.pinCount == 5 && isGrounded(c.id, "GND")) {
            val snsV = pinDcVoltage(c.id, "IGN_SENSE")
            if (snsV >= 5.0f) {
              addPinLoad(c.id, "IGN_SENSE", 0.06f)
              totalDcLoadAmps += 0.06f
            }
          }
        }
        ComponentType.HEADLIGHT -> {
          val grounded = isGrounded(c.id, "GND")
          val loDc = pinDcVoltage(c.id, "LO")
          val hiDc = pinDcVoltage(c.id, "HI")
          val loAc = pinAcVoltage(c.id, "LO")
          val hiAc = pinAcVoltage(c.id, "HI")
          val loV = max(loDc, loAc)
          val hiV = max(hiDc, hiAc)
          val isLed = c.lightTech == LightTechnology.LED
          val loW = c.effectiveLowWattage().toFloat()
          val hiW = c.effectiveHighWattage().toFloat()
          val minV = if (isLed) 5.0f else 6.0f
          val isHigh = grounded && hiV >= minV
          val isLow = grounded && !isHigh && loV >= minV
          val activeV = if (isHigh) hiV else if (isLow) loV else 0f
          val beamW = if (isHigh) hiW else if (isLow) loW else 0f
          val amps = if (activeV > 0f) {
            if (isLed) beamW / activeV else (beamW * activeV) / 144f
          } else 0f
          if (isHigh && hiDc > 0f) {
            addPinLoad(c.id, "HI", amps)
            totalDcLoadAmps += amps
          } else if (isLow && loDc > 0f) {
            addPinLoad(c.id, "LO", amps)
            totalDcLoadAmps += amps
          }
          val intensity = if (activeV > 0f) {
            if (isLed) 0.95f else (activeV / 12.6f).coerceIn(0.25f, 1.0f)
          } else 0f
          val techTag = c.lightTech.label.uppercase()
          val status = when {
            !grounded && (loV > 0f || hiV > 0f) -> "NO GND"
            isHigh -> "${hiW.toInt()}W $techTag HI ${"%.1f".format(amps)}A"
            isLow -> "${loW.toInt()}W $techTag LO ${"%.1f".format(amps)}A"
            else -> "${loW.toInt()}/${hiW.toInt()}W $techTag OFF"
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
          val isLed = c.lightTech == LightTechnology.LED
          val loW = c.effectiveLowWattage().toFloat()
          val hiW = c.effectiveHighWattage().toFloat()
          val minV = if (isLed) 5.0f else 6.0f
          val isLow = grounded && loV >= minV
          val isHigh = grounded && hiV >= minV
          var amps = 0f
          if (isLow) {
            val loAmps = if (isLed) loW / loV else (loW * loV) / 144f
            amps += loAmps
            if (loDc > 0f) {
              addPinLoad(c.id, "LO", loAmps)
              totalDcLoadAmps += loAmps
            }
          }
          if (isHigh) {
            val hiAmps = if (isLed) hiW / hiV else (hiW * hiV) / 144f
            amps += hiAmps
            if (hiDc > 0f) {
              addPinLoad(c.id, "HI", hiAmps)
              totalDcLoadAmps += hiAmps
            }
          }
          val activeV = max(if (isHigh) hiV else 0f, if (isLow) loV else 0f)
          val intensity = when {
            isHigh && isLow -> 1.0f
            isHigh -> if (isLed) 0.96f else (hiV / 12.6f).coerceIn(0.45f, 1.0f)
            isLow -> if (isLed) 0.78f else (loV / 12.6f).coerceIn(0.30f, 0.78f)
            else -> 0f
          }
          val techTag = c.lightTech.label.uppercase()
          val status = when {
            !grounded && (loV > 0f || hiV > 0f) -> "NO GND"
            isHigh && isLow -> "${loW.toInt()}+${hiW.toInt()}W HI+LO"
            isHigh -> "${hiW.toInt()}W $techTag HI ${"%.1f".format(amps)}A"
            isLow -> "${loW.toInt()}W $techTag LO ${"%.1f".format(amps)}A"
            else -> "${loW.toInt()}/${hiW.toInt()}W $techTag OFF"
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
          val isLed = c.lightTech == LightTechnology.LED
          val tailW = c.effectiveTailWattage().toFloat()
          val brakeW = c.effectiveBrakeWattage().toFloat()
          val minV = if (isLed) 5.0f else 6.0f
          val tailOn = grounded && tailV >= minV
          val brakeOn = grounded && brakeV >= minV
          var amps = 0f
          if (tailOn) {
            val a = if (isLed) tailW / tailV else (tailW * tailV) / 144f
            amps += a
            if (pinDcVoltage(c.id, "TAIL") > 0f) {
              addPinLoad(c.id, "TAIL", a)
              totalDcLoadAmps += a
            }
          }
          if (brakeOn) {
            val a = if (isLed) brakeW / brakeV else (brakeW * brakeV) / 144f
            amps += a
            addPinLoad(c.id, "BRAKE", a)
            totalDcLoadAmps += a
          }
          val maxV = max(if (brakeOn) brakeV else 0f, if (tailOn) tailV else 0f)
          val intensity = when {
            brakeOn -> 1.0f
            tailOn -> if (isLed) 0.55f else 0.45f
            else -> 0f
          }
          val techTag = c.lightTech.label.uppercase()
          val status = when {
            !grounded && (tailV > 0f || brakeV > 0f) -> "NO GND"
            brakeOn -> "${brakeW.toInt()}W BRK ${"%.1f".format(amps)}A"
            tailOn -> "${tailW.toInt()}W TAIL ${"%.1f".format(amps)}A"
            else -> "${tailW.toInt()}/${brakeW.toInt()}W $techTag OFF"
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
          val isLed = c.lightTech == LightTechnology.LED
          val ratedW = c.effectiveWattage().toFloat()
          val minV = if (isLed) 5.0f else 6.0f
          val active = grounded && v >= minV
          val amps = if (active) {
            if (isLed) ratedW / v else (ratedW * v) / 144f
          } else 0f
          if (active) {
            addPinLoad(c.id, "POS", amps)
            totalDcLoadAmps += amps
          }
          val prefix = "${ratedW.toInt()}W ${c.lightTech.label.uppercase()}"
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              !grounded && v > 0f -> "NO GND"
              active -> "$prefix ${"%.1f".format(amps)}A"
              else -> "$prefix OFF"
            },
            isEnergized = active,
            voltage = v,
            currentAmps = amps,
            powerWatts = v * amps,
            lightIntensity = if (active) (if (isLed) 0.96f else (v / 12.6f).coerceIn(0.35f, 1.0f)) else 0f,
            flasherOn = active,
          )
        }
        ComponentType.SIGNAL_INDICATOR_L, ComponentType.SIGNAL_INDICATOR_R -> {
          val grounded = isGrounded(c.id, "GND")
          val v = pinDcVoltage(c.id, "POS")
          val isLed = c.lightTech == LightTechnology.LED
          val ratedW = c.effectiveWattage().toFloat()
          val minV = if (isLed) 5.0f else 6.0f
          val active = grounded && v >= minV
          val amps = if (active) {
            if (isLed) ratedW / v else (ratedW * v) / 144f
          } else 0f
          if (active) {
            addPinLoad(c.id, "POS", amps)
            totalDcLoadAmps += amps
          }
          val arrow = if (c.type == ComponentType.SIGNAL_INDICATOR_L) "◀" else "▶"
          val prefix = "${ratedW.toInt()}W ${c.lightTech.label.uppercase()}"
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              !grounded && v > 0f -> "NO GND"
              active -> "$arrow ${"%.2f".format(amps)}A"
              else -> "$arrow $prefix OFF"
            },
            isEnergized = active,
            voltage = v,
            currentAmps = amps,
            powerWatts = v * amps,
            lightIntensity = if (active) (if (isLed) 0.96f else (v / 12.6f).coerceIn(0.35f, 1.0f)) else 0f,
            flasherOn = active,
          )
        }
        ComponentType.SIGNAL_INDICATOR -> {
          val grounded = isGrounded(c.id, "GND")
          val lV = pinDcVoltage(c.id, "L_IN")
          val rV = pinDcVoltage(c.id, "R_IN")
          val isLed = c.lightTech == LightTechnology.LED
          val ratedW = c.effectiveWattage().toFloat()
          val minV = if (isLed) 5.0f else 6.0f
          val leftOn = grounded && lV >= minV
          val rightOn = grounded && rV >= minV
          var amps = 0f
          if (leftOn) {
            val a = if (isLed) ratedW / lV else (ratedW * lV) / 144f
            amps += a
            addPinLoad(c.id, "L_IN", a)
            totalDcLoadAmps += a
          }
          if (rightOn) {
            val a = if (isLed) ratedW / rV else (ratedW * rV) / 144f
            amps += a
            addPinLoad(c.id, "R_IN", a)
            totalDcLoadAmps += a
          }
          val activeV = max(if (leftOn) lV else 0f, if (rightOn) rV else 0f)
          val active = leftOn || rightOn
          val intensity = if (active) {
            if (isLed) 0.96f else (activeV / 12.6f).coerceIn(0.35f, 1.0f)
          } else 0f
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              !grounded && (lV > 0f || rV > 0f) -> "NO GND"
              leftOn && rightOn -> "◀ HAZ ▶ ${"%.1f".format(amps)}A"
              leftOn -> "◀ LEFT ${"%.1f".format(amps)}A"
              rightOn -> "RIGHT ▶ ${"%.1f".format(amps)}A"
              else -> "${ratedW.toInt()}W IND OFF"
            },
            isEnergized = active,
            voltage = activeV,
            currentAmps = amps,
            powerWatts = activeV * amps,
            lightIntensity = intensity,
            lowBeamActive = leftOn,
            highBeamActive = rightOn,
            flasherOn = active,
          )
        }
        ComponentType.DASHBOARD_LIGHT -> {
          val grounded = isGrounded(c.id, "GND")
          val dcV = pinDcVoltage(c.id, "PWR")
          val acV = pinAcVoltage(c.id, "PWR")
          val activeV = max(dcV, acV)
          val isLed = c.lightTech == LightTechnology.LED
          val ratedW = c.effectiveWattage().toFloat()
          val minV = if (isLed) 5.0f else 6.0f
          val active = grounded && activeV >= minV
          val amps = if (active) {
            if (isLed) ratedW / activeV else (ratedW * activeV) / 144f
          } else 0f
          if (active && dcV > 0f) {
            addPinLoad(c.id, "PWR", amps)
            totalDcLoadAmps += amps
          }
          val intensity = if (active) {
            if (isLed) 0.92f else (activeV / 12.6f).coerceIn(0.30f, 1.0f)
          } else 0f
          val prefix = "${ratedW.toInt()}W ${c.lightTech.label.uppercase()}"
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              !grounded && activeV > 0f -> "NO GND"
              active -> "DASH LIT ${"%.2f".format(amps)}A"
              else -> "$prefix OFF"
            },
            isEnergized = active,
            voltage = activeV,
            currentAmps = amps,
            powerWatts = activeV * amps,
            lightIntensity = intensity,
          )
        }
        ComponentType.HIGH_BEAM_INDICATOR -> {
          val grounded = isGrounded(c.id, "GND")
          val dcV = pinDcVoltage(c.id, "IN")
          val acV = pinAcVoltage(c.id, "IN")
          val activeV = max(dcV, acV)
          val isLed = c.lightTech == LightTechnology.LED
          val ratedW = c.effectiveWattage().toFloat()
          val minV = if (isLed) 5.0f else 6.0f
          val active = grounded && activeV >= minV
          val amps = if (active) {
            if (isLed) ratedW / activeV else (ratedW * activeV) / 144f
          } else 0f
          if (active && dcV > 0f) {
            addPinLoad(c.id, "IN", amps)
            totalDcLoadAmps += amps
          }
          val intensity = if (active) {
            if (isLed) 0.96f else (activeV / 12.6f).coerceIn(0.35f, 1.0f)
          } else 0f
          val prefix = "${ratedW.toInt()}W ${c.lightTech.label.uppercase()}"
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              !grounded && activeV > 0f -> "NO GND"
              active -> "HI BEAM ON ${"%.2f".format(amps)}A"
              else -> "$prefix OFF"
            },
            isEnergized = active,
            voltage = activeV,
            currentAmps = amps,
            powerWatts = activeV * amps,
            lightIntensity = intensity,
            highBeamActive = active,
          )
        }
        ComponentType.HORN -> {
          val grounded = isGrounded(c.id, "GND")
          val v = pinDcVoltage(c.id, "IN")
          val active = grounded && v >= 8.0f
          val amps = if (active) v / 4.0f else 0f
          if (active) {
            addPinLoad(c.id, "IN", amps)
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
        ComponentType.DUAL_HORN -> {
          val grounded = isGrounded(c.id, "GND")
          val vHi = pinDcVoltage(c.id, "IN_HI")
          val vLo = pinDcVoltage(c.id, "IN_LO")
          val hiOn = grounded && vHi >= 8.0f
          val loOn = grounded && vLo >= 8.0f
          var amps = 0f
          if (hiOn) {
            val a = vHi / 3.8f
            amps += a
            addPinLoad(c.id, "IN_HI", a)
            totalDcLoadAmps += a
          }
          if (loOn) {
            val a = vLo / 3.8f
            amps += a
            addPinLoad(c.id, "IN_LO", a)
            totalDcLoadAmps += a
          }
          val activeV = max(if (hiOn) vHi else 0f, if (loOn) vLo else 0f)
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              !grounded && (vHi >= 8.0f || vLo >= 8.0f) -> "NO GND"
              hiOn && loOn -> "DUAL HONK! ${"%.1f".format(amps)}A"
              hiOn -> "HI TONE ${"%.1f".format(amps)}A"
              loOn -> "LO TONE ${"%.1f".format(amps)}A"
              else -> "SILENT"
            },
            isEnergized = hiOn || loOn,
            voltage = activeV,
            currentAmps = amps,
            powerWatts = activeV * amps,
          )
        }
        ComponentType.STARTER_MOTOR -> {
          val grounded = isGrounded(c.id, "GND")
          val v = pinDcVoltage(c.id, "POS")
          val cranking = grounded && v >= 8.5f
          val amps = if (cranking) 42.0f else 0f
          if (cranking) {
            addPinLoad(c.id, "POS", amps)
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
          val cranking = grounded && batV >= 8.5f && btnV >= 8.0f
          val amps = if (cranking) 42.0f else 0f
          if (grounded && btnV >= 8.0f) {
            addPinLoad(c.id, "BTN_IN", 0.85f)
            totalDcLoadAmps += 0.85f
          }
          if (cranking) {
            addPinLoad(c.id, "BAT_IN", amps)
            totalDcLoadAmps += amps
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              !grounded && (batV >= 8.5f || btnV >= 8.0f) -> "NO GND"
              cranking -> "CRANKING 42A"
              batV >= 8.5f -> "READY"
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

    // Solve CDI / TCI & Ignition Coil Spark
    val cdiFiringRoots = HashSet<String>()
    val cdiSparkKvByRoot = HashMap<String, Float>()
    for (c in components) {
      if (c.type == ComponentType.CDI_UNIT) {
        val isSixPin = c.cdiMode == CdiMode.SIX_PIN_AC || c.cdiMode == CdiMode.DC_CDI
        val hasKillPin = c.cdiMode != CdiMode.FOUR_PIN_LIFAN && c.cdiMode != CdiMode.FOUR_PIN_XRM
        val isAcMode = c.cdiMode == CdiMode.FOUR_PIN_LIFAN ||
          c.cdiMode == CdiMode.AC_CDI ||
          c.cdiMode == CdiMode.SIX_PIN_AC ||
          c.cdiMode == CdiMode.RACING_AC_CDI

        val grounded = isGrounded(c.id, "GND") || (isSixPin && isGrounded(c.id, "GND_2"))
        val killGrounded = hasKillPin && isGrounded(c.id, "KILL")
        val pickupSignal = statorPickupRoots.contains(findRoot(pinKey(c.id, "PICKUP")))
        val pwrRoot = findRoot(pinKey(c.id, "AC_PWR"))
        val pwrDcV = dcNetVoltages[pwrRoot] ?: 0f
        val exciterShortedToGnd = isAcMode && groundRoots.contains(pwrRoot)
        val hasPower = when (c.cdiMode) {
          CdiMode.FOUR_PIN_LIFAN, CdiMode.AC_CDI, CdiMode.SIX_PIN_AC, CdiMode.RACING_AC_CDI ->
            !exciterShortedToGnd && (statorExciterRoots.contains(pwrRoot) || statorAcRoots.contains(pwrRoot))
          CdiMode.FOUR_PIN_XRM, CdiMode.DC_CDI -> pwrDcV >= 8.5f
          CdiMode.TCI_IGNITION -> pwrDcV >= 9.0f
        }
        val dcDraw = when (c.cdiMode) {
          CdiMode.FOUR_PIN_XRM, CdiMode.DC_CDI -> if (pwrDcV >= 8.5f && grounded) 1.4f else 0f
          CdiMode.TCI_IGNITION -> if (pwrDcV >= 9.0f && grounded) 2.8f else 0f
          CdiMode.FOUR_PIN_LIFAN, CdiMode.AC_CDI, CdiMode.SIX_PIN_AC, CdiMode.RACING_AC_CDI -> 0f
        }
        if (dcDraw > 0f) {
          addPinLoad(c.id, "AC_PWR", dcDraw)
          totalDcLoadAmps += dcDraw
        }
        val minRpm = when (c.cdiMode) {
          CdiMode.FOUR_PIN_LIFAN -> 110f
          CdiMode.AC_CDI -> 120f
          CdiMode.SIX_PIN_AC -> 115f
          CdiMode.RACING_AC_CDI -> 100f
          CdiMode.FOUR_PIN_XRM, CdiMode.DC_CDI, CdiMode.TCI_IGNITION -> 90f
        }
        val sparkKv = when (c.cdiMode) {
          CdiMode.FOUR_PIN_LIFAN -> 24f
          CdiMode.FOUR_PIN_XRM -> 25f
          CdiMode.AC_CDI -> 22f
          CdiMode.SIX_PIN_AC -> 23f
          CdiMode.DC_CDI -> 24f
          CdiMode.RACING_AC_CDI -> 28f
          CdiMode.TCI_IGNITION -> 26f
        }
        val firing = grounded && hasPower && pickupSignal && !killGrounded && engineRpm > minRpm
        if (firing) {
          val outRoot = findRoot(pinKey(c.id, "COIL_OUT"))
          cdiFiringRoots.add(outRoot)
          cdiSparkKvByRoot[outRoot] = max(cdiSparkKvByRoot[outRoot] ?: 0f, sparkKv)
        }
        val status = when {
          !grounded -> "NO GND"
          killGrounded -> "KILLED (GND)"
          exciterShortedToGnd -> "EXC KILLED"
          !hasPower -> if (isAcMode) "NO EXCITER" else "NO +12V"
          engineRpm <= minRpm -> "ARMED (${c.cdiMode.shortLabel})"
          !pickupSignal -> "NO PICKUP"
          else -> "${c.cdiMode.shortLabel} ${(engineRpm / 60f).toInt()}Hz"
        }
        compRuntime[c.id] = ComponentRuntimeState(
          componentId = c.id,
          statusText = status,
          isEnergized = firing || hasPower,
          voltage = if (isAcMode) statorExciterVoltage else pwrDcV,
          currentAmps = if (firing) (if (dcDraw > 0f) dcDraw else 0.45f) else dcDraw,
          sparkActive = firing,
        )
      }
    }

    for (c in components) {
      if (c.type == ComponentType.IGNITION_COIL) {
        val grounded = isGrounded(c.id, "GND")
        val primRoot = findRoot(pinKey(c.id, "PRIMARY"))
        val primaryPulse = cdiFiringRoots.contains(primRoot)
        val spark = grounded && primaryPulse
        val kv = cdiSparkKvByRoot[primRoot] ?: 22f
        if (spark) sparkFiringAnywhere = true
        compRuntime[c.id] = ComponentRuntimeState(
          componentId = c.id,
          statusText = when {
            !grounded && primaryPulse -> "NO PLUG GND"
            spark -> "SPARK ${kv.toInt()} kV!"
            else -> "NO SPARK"
          },
          isEnergized = spark,
          voltage = if (spark) kv * 1000f else 0f,
          sparkActive = spark,
        )
      }
    }

    // Reflect downstream loads back across forward-biased Diodes so upstream fuses/wires see the current
    for (pass in 0 until 3) {
      for (c in components) {
        if (c.type != ComponentType.DIODE) continue
        val aRoot = findRoot(pinKey(c.id, "ANODE"))
        val kRoot = findRoot(pinKey(c.id, "CATHODE"))
        val vA = dcNetVoltages[aRoot] ?: 0f
        val vK = dcNetVoltages[kRoot] ?: 0f
        val forward = vA >= 1.2f && !groundRoots.contains(kRoot) && (vA - 0.7f >= vK - 0.15f)
        if (forward) {
          val kAmps = netLoadAmps[kRoot] ?: 0f
          val aAmps = netLoadAmps[aRoot] ?: 0f
          if (kAmps > aAmps + 0.01f) {
            netLoadAmps[aRoot] = aAmps + kAmps
          }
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
        netChargingAmps = ((regMax - vOpen) * 2.4f * maxRegChargeEfficiency - totalDcLoadAmps * 0.15f).coerceIn(0f, 10.5f)
        val regClampMax = if (regSenseOpenIds.isNotEmpty()) 15.2f else 14.4f
        netBatteryVoltage = (regMax - totalDcLoadAmps * 0.015f).coerceIn(11.0f, regClampMax)
      } else {
        netChargingAmps = -totalDcLoadAmps
        netBatteryVoltage = (vOpen - vSag).coerceAtLeast(8.8f)
      }
      systemBusVoltage = netBatteryVoltage
    } else if (hasRegCharging) {
      systemBusVoltage = regSourceRoots.values.maxOrNull() ?: 0f
    }

    // Check Fuse Tripping using isolated per-fuse series BFS so parallel high-current cables (e.g. Starter Motor) don't trip Main Fuse
    fun evaluateFuseBranch(fuse: PlacedComponent): Pair<Float, FuseBlownEvent?> {
      val adj = HashMap<String, MutableList<String>>()
      fun link(a: String, b: String) {
        adj.getOrPut(a) { ArrayList() }.add(b)
        adj.getOrPut(b) { ArrayList() }.add(a)
      }
      for (w in wires) {
        if (compById.containsKey(w.fromComponentId) && compById.containsKey(w.toComponentId)) {
          link(pinKey(w.fromComponentId, w.fromPinId), pinKey(w.toComponentId, w.toPinId))
        }
      }
      for (other in components) {
        when (other.type) {
          ComponentType.GROUND_BUS -> Unit
          ComponentType.JUNCTION_NODE -> {
            link(pinKey(other.id, "A"), pinKey(other.id, "B"))
            link(pinKey(other.id, "A"), pinKey(other.id, "C"))
            link(pinKey(other.id, "A"), pinKey(other.id, "D"))
          }
          ComponentType.TERMINAL_BLOCK -> {
            val n = other.effectiveTerminalCount()
            for (i in 1..n) {
              link(pinKey(other.id, "T${i}_TOP"), pinKey(other.id, "T${i}_BOT"))
            }
          }
          ComponentType.MAIN_FUSE -> if (other.id != fuse.id && !other.fuseBlown) {
            link(pinKey(other.id, "IN"), pinKey(other.id, "OUT"))
          }
          ComponentType.RELAY_4PIN -> if (energizedRelayIds.contains(other.id)) {
            link(pinKey(other.id, "COM_30"), pinKey(other.id, "NO_87"))
          }
          ComponentType.RELAY_5PIN -> link(
            pinKey(other.id, "COM_30"),
            pinKey(other.id, if (energizedRelayIds.contains(other.id)) "NO_87" else "NC_87A"),
          )
          ComponentType.STARTER_RELAY -> if (energizedRelayIds.contains(other.id)) {
            link(pinKey(other.id, "BAT_30"), pinKey(other.id, "MTR_87"))
          }
          ComponentType.FLASHER_RELAY -> if (flasherActiveMap[other.id] == true && flasherPhaseMap[other.id] == true) {
            link(pinKey(other.id, "B_IN"), pinKey(other.id, "L_OUT"))
          }
          ComponentType.PUSH_BUTTON -> if (other.buttonPressed) link(pinKey(other.id, "IN"), pinKey(other.id, "OUT"))
          ComponentType.TOGGLE_SWITCH -> if (other.switchClosed) link(pinKey(other.id, "IN"), pinKey(other.id, "OUT"))
          ComponentType.IGNITION_SWITCH -> if (other.keyState == IgnitionKeyState.ON) {
            link(pinKey(other.id, "BAT"), pinKey(other.id, "ACC"))
          } else {
            link(pinKey(other.id, "KILL"), pinKey(other.id, "GND"))
          }
          ComponentType.KILL_SWITCH -> if (!other.killSwitchRun) {
            link(pinKey(other.id, "CDI_KILL"), pinKey(other.id, "GND"))
          }
          ComponentType.HEADLIGHT_SWITCH -> when (other.beamSwitchState) {
            BeamSwitchState.LOW -> link(pinKey(other.id, "IN"), pinKey(other.id, "LO"))
            BeamSwitchState.HIGH -> link(pinKey(other.id, "IN"), pinKey(other.id, "HI"))
            BeamSwitchState.OFF -> Unit
          }
          ComponentType.SIGNAL_SWITCH -> when (other.signalSwitchState) {
            SignalSwitchState.LEFT -> link(pinKey(other.id, "IN"), pinKey(other.id, "LEFT"))
            SignalSwitchState.RIGHT -> link(pinKey(other.id, "IN"), pinKey(other.id, "RIGHT"))
            SignalSwitchState.OFF -> Unit
          }
          ComponentType.HAZARD_SWITCH -> if (other.hazardOn) {
            link(pinKey(other.id, "IN"), pinKey(other.id, "LEFT"))
            link(pinKey(other.id, "IN"), pinKey(other.id, "RIGHT"))
          }
          ComponentType.BRAKE_SWITCH -> if (other.brakePressed) link(pinKey(other.id, "IN"), pinKey(other.id, "OUT"))
          ComponentType.NE555_DELAY_ON,
          ComponentType.NE555_DELAY_OFF,
          ComponentType.MONOSTABLE_TIMER -> if (activeTimerOutIds.contains(other.id)) {
            link(pinKey(other.id, "VCC"), pinKey(other.id, "OUT"))
          }
          ComponentType.GEAR_UP_DOWN_SWITCH -> when (other.gearShiftPress) {
            GearShiftPress.UP -> link(pinKey(other.id, "IN"), pinKey(other.id, "UP"))
            GearShiftPress.DOWN -> link(pinKey(other.id, "IN"), pinKey(other.id, "DN"))
            GearShiftPress.NONE -> Unit
          }
          ComponentType.TRANSMISSION_GEARBOX -> {
            val gear = other.currentGear.coerceIn(0, other.gearboxMaxMode.maxGear)
            val gearPin = if (gear == 0) "G_N" else "G_$gear"
            link(pinKey(other.id, gearPin), pinKey(other.id, "GND"))
          }
          ComponentType.VOLT_AMMETER -> link(pinKey(other.id, "SHUNT_IN"), pinKey(other.id, "SHUNT_OUT"))
          ComponentType.MULTIMETER -> if (other.multimeterMode == MultimeterMode.DC_AMPS) {
            link(pinKey(other.id, "POS"), pinKey(other.id, "COM"))
          }
          ComponentType.DIODE -> {
            val aR = findRoot(pinKey(other.id, "ANODE"))
            val kR = findRoot(pinKey(other.id, "CATHODE"))
            val vA = dcNetVoltages[aR] ?: 0f
            val vK = dcNetVoltages[kR] ?: 0f
            if (vA >= 1.2f && (groundRoots.contains(kR) || vA - 0.7f >= vK - 0.15f)) {
              link(pinKey(other.id, "ANODE"), pinKey(other.id, "CATHODE"))
            }
          }
          else -> Unit
        }
      }

      fun reachableWithParents(start: String): Pair<HashSet<String>, HashMap<String, String>> {
        val vis = HashSet<String>()
        val parent = HashMap<String, String>()
        val q = ArrayDeque<String>()
        vis.add(start)
        q.addLast(start)
        while (q.isNotEmpty()) {
          val cur = q.removeFirst()
          adj[cur]?.forEach { nxt ->
            if (vis.add(nxt)) {
              parent[nxt] = cur
              q.addLast(nxt)
            }
          }
        }
        return vis to parent
      }

      val inStart = pinKey(fuse.id, "IN")
      val outStart = pinKey(fuse.id, "OUT")
      val (inSet, inParents) = reachableWithParents(inStart)
      if (inSet.contains(outStart)) {
        return 0f to null
      }
      val (outSet, outParents) = reachableWithParents(outStart)

      fun hasDcSource(pins: Set<String>): Boolean = components.any { other ->
        when (other.type) {
          ComponentType.BATTERY_12V -> isGrounded(other.id, "NEG") && pins.contains(pinKey(other.id, "POS"))
          ComponentType.REGULATOR_RECTIFIER -> isGrounded(other.id, "GND") && engineRpm > 50f &&
            other.regulatorType != RegulatorType.AC_ONLY_LIMITER && pins.contains(pinKey(other.id, "DC_OUT"))
          else -> false
        }
      }

      val gndPins = components.filter { it.type == ComponentType.GROUND_BUS }.map { pinKey(it.id, "GND") }
      val inHasSrc = hasDcSource(inSet)
      val outHasSrc = hasDcSource(outSet)
      val inHasGnd = gndPins.any { it in inSet }
      val outHasGnd = gndPins.any { it in outSet }

      val deadShortThrough = (inHasSrc && outHasGnd) || (outHasSrc && inHasGnd)
      val outHasReg = components.any { it.type == ComponentType.REGULATOR_RECTIFIER && outSet.contains(pinKey(it.id, "DC_OUT")) }
      val inHasReg = components.any { it.type == ComponentType.REGULATOR_RECTIFIER && inSet.contains(pinKey(it.id, "DC_OUT")) }
      val outLoads = outSet.sumOf { (pinLoadAmps[it] ?: 0f).toDouble() }.toFloat()
      val inLoads = inSet.sumOf { (pinLoadAmps[it] ?: 0f).toDouble() }.toFloat()
      val chargingContribution = when {
        inHasSrc && outHasSrc && (inHasReg xor outHasReg) -> netChargingAmps.coerceAtLeast(0f)
        else -> 0f
      }
      val loadSidePins = when {
        inHasSrc && !outHasSrc -> outSet
        outHasSrc && !inHasSrc -> inSet
        inHasSrc && outHasSrc && outHasReg && !inHasReg -> inSet
        else -> outSet
      }
      val throughAmps = when {
        inHasSrc && !outHasSrc -> outLoads
        outHasSrc && !inHasSrc -> inLoads
        inHasSrc && outHasSrc -> when {
          inHasReg && !outHasReg -> outLoads + chargingContribution
          outHasReg && !inHasReg -> inLoads + chargingContribution
          else -> outLoads
        }
        else -> 0f
      }

      val thresholdAmps = fuse.fuseRatingAmps * 1.25f
      if (!deadShortThrough && throughAmps <= thresholdAmps) return throughAmps to null

      // Build human-readable diagnostic cause for why the fuse blew
      val fuseName = fuse.customMarking.ifBlank { "${fuse.fuseRatingAmps}A Fuse" }
      val loadByComp = LinkedHashMap<String, Float>()
      for (pk in loadSidePins) {
        val amp = pinLoadAmps[pk] ?: 0f
        if (amp <= 0.01f) continue
        val cid = pk.substringBefore(':')
        if (cid == fuse.id) continue
        val comp = compById[cid] ?: continue
        val compName = comp.customMarking.ifBlank { comp.type.displayName }
        loadByComp[compName] = (loadByComp[compName] ?: 0f) + amp
      }
      if (chargingContribution > 0.1f) {
        loadByComp["Regulator Charge"] = (loadByComp["Regulator Charge"] ?: 0f) + chargingContribution
      }
      val sortedLoads = loadByComp.entries
        .sortedByDescending { it.value }
        .map { "${it.key} (${"%.1f".format(it.value)}A)" }

      val branchWires = wires.filter { w ->
        val fk = pinKey(w.fromComponentId, w.fromPinId)
        val tk = pinKey(w.toComponentId, w.toPinId)
        fk in loadSidePins || tk in loadSidePins
      }.take(4).map { w ->
        val fcName = compById[w.fromComponentId]?.let { it.customMarking.ifBlank { it.type.displayName } } ?: w.fromComponentId
        val tcName = compById[w.toComponentId]?.let { it.customMarking.ifBlank { it.type.displayName } } ?: w.toComponentId
        "$fcName:${w.fromPinId} -> $tcName:${w.toPinId} (${w.wireColor.shortCode})"
      }

      val event = if (deadShortThrough) {
        val shortSet = if (outHasGnd && inHasSrc) outSet else inSet
        val shortParents = if (outHasGnd && inHasSrc) outParents else inParents
        val startKey = if (outHasGnd && inHasSrc) outStart else inStart
        val targetGnd = gndPins.firstOrNull { it in shortSet }
        val pathNodes = ArrayList<String>()
        if (targetGnd != null) {
          var cur: String? = targetGnd
          var guard = 0
          while (cur != null && guard < 24) {
            guard++
            val cid = cur.substringBefore(':')
            val pid = cur.substringAfter(':', "")
            val cLabel = compById[cid]?.let { it.customMarking.ifBlank { it.type.displayName } } ?: cid
            pathNodes.add("$cLabel:$pid")
            if (cur == startKey) break
            cur = shortParents[cur]
          }
          pathNodes.reverse()
        }
        val pathText = if (pathNodes.isNotEmpty()) {
          pathNodes.joinToString(" -> ")
        } else {
          "$fuseName shorted directly to Chassis Ground"
        }
        FuseBlownEvent(
          id = "fuse_${fuse.id}_${(simTimeSec * 100f).toInt()}",
          fuseComponentId = fuse.id,
          fuseLabel = fuseName,
          ratingAmps = fuse.fuseRatingAmps,
          reason = FuseTripReason.DEAD_SHORT,
          peakAmps = maxOf(throughAmps, 120f),
          thresholdAmps = thresholdAmps,
          timestampSec = simTimeSec,
          causeTitle = "$fuseName blew: Dead Short to Ground",
          causeDetail = "Zero-resistance +12V-to-Ground fault path: $pathText. Disconnect or add a proper load before replacing fuse.",
          culpritComponents = if (pathNodes.isNotEmpty()) pathNodes else listOf("Chassis Ground"),
          activeBranchWireSummary = branchWires,
        )
      } else {
        val topText = if (sortedLoads.isNotEmpty()) {
          sortedLoads.take(4).joinToString(", ")
        } else {
          "Downstream branch loads"
        }
        FuseBlownEvent(
          id = "fuse_${fuse.id}_${(simTimeSec * 100f).toInt()}",
          fuseComponentId = fuse.id,
          fuseLabel = fuseName,
          ratingAmps = fuse.fuseRatingAmps,
          reason = FuseTripReason.OVERLOAD,
          peakAmps = throughAmps,
          thresholdAmps = thresholdAmps,
          timestampSec = simTimeSec,
          causeTitle = "$fuseName blew: ${"%.1f".format(throughAmps)}A Overload (> ${"%.1f".format(thresholdAmps)}A trip)",
          causeDetail = "Branch draw (${"%.1f".format(throughAmps)}A) exceeded ${fuse.fuseRatingAmps}A fuse trip threshold (${"%.1f".format(thresholdAmps)}A). Top loads: $topText.",
          culpritComponents = sortedLoads.take(5),
          activeBranchWireSummary = branchWires,
        )
      }
      return throughAmps to event
    }

    val trippedFuseIds = HashSet<String>()
    val fuseThroughAmps = HashMap<String, Float>()
    val fuseTripDetails = HashMap<String, FuseBlownEvent>()
    for (c in components) {
      if (c.type == ComponentType.MAIN_FUSE) {
        if (c.fuseBlown) {
          fuseThroughAmps[c.id] = 0f
        } else {
          val (ampsThroughFuse, tripEvent) = evaluateFuseBranch(c)
          fuseThroughAmps[c.id] = ampsThroughFuse
          if (tripEvent != null) {
            trippedFuseIds.add(c.id)
            fuseTripDetails[c.id] = tripEvent
            diagnostics.add(
              DiagnosticMessage(
                DiagnosticSeverity.FAULT,
                tripEvent.causeTitle,
                tripEvent.causeDetail,
              )
            )
          }
        }
      }
    }

    for (c in components) {
      if (compRuntime.containsKey(c.id)) continue
      when (c.type) {
        ComponentType.STATOR_COIL -> {
          val isFullWave = c.statorType == StatorType.FOUR_WIRE_FULL_WAVE || c.statorType == StatorType.FIVE_WIRE_FULL_WAVE
          val grounded = isGrounded(c.id, "GND")
          val floatingShort = statorFloatingShortIds.contains(c.id)
          val active = engineRpm > 50f && !floatingShort && (grounded || isFullWave)
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              floatingShort -> "FLOAT GND SHORT!"
              !isFullWave && !grounded -> "${c.statorType.shortLabel} NO GND"
              active -> "${c.statorType.shortLabel} • ${"%.1f".format(statorAcVoltage)}V~"
              else -> "${c.statorType.shortLabel} 0 RPM"
            },
            isEnergized = active,
            voltage = if (active) statorAcVoltage else 0f,
            isFaulted = floatingShort,
          )
        }
        ComponentType.REGULATOR_RECTIFIER -> {
          val grounded = isGrounded(c.id, "GND")
          val acIn = statorAcRoots.contains(findRoot(pinKey(c.id, "AC_IN"))) ||
            statorAcRoots.contains(findRoot(pinKey(c.id, "SENSE")))
          val outV = pinDcVoltage(c.id, "DC_OUT")
          val faulted = regOvervoltageIds.contains(c.id) || regSenseShortIds.contains(c.id)
          val senseOpen = regSenseOpenIds.contains(c.id)
          val senseShort = regSenseShortIds.contains(c.id)
          val isAcLimiter = c.regulatorType == RegulatorType.AC_ONLY_LIMITER
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              senseShort -> "SNS SHORT!"
              regOvervoltageIds.contains(c.id) -> "NO GND SPIKE!"
              !acIn -> "${c.regulatorType.shortLabel} NO AC"
              engineRpm <= 50f -> "${c.regulatorType.shortLabel} STBY"
              isAcLimiter -> "AC CLAMP 12.8V"
              senseOpen -> "OPEN SNS ${"%.1f".format(outV)}V"
              else -> "${c.regulatorType.shortLabel} ${"%.1f".format(outV)}V"
            },
            isEnergized = acIn && engineRpm > 50f && grounded && !senseShort,
            voltage = if (isAcLimiter && acIn && engineRpm > 50f) min(12.8f, statorAcVoltage) else outV,
            currentAmps = if (!isAcLimiter && grounded && outV > 12.8f) netChargingAmps.coerceAtLeast(0f) else 0f,
            isFaulted = faulted,
            faultMessage = when {
              senseShort -> "Disconnect SNS+ from Chassis Ground"
              regOvervoltageIds.contains(c.id) -> "Connect GND to clamp voltage"
              senseOpen -> "Wire SNS+ to Key ACC +12V"
              else -> null
            },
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
          val netAmps = fuseThroughAmps[c.id] ?: 0f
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
        ComponentType.STARTER_RELAY -> {
          val energized = energizedRelayIds.contains(c.id)
          val outV = pinDcVoltage(c.id, "MTR_87")
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (energized) "ENGAGED (${"%.1f".format(outV)}V)" else "SOLENOID OFF",
            isEnergized = energized,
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
          val phaseOn = flasherPhaseMap[c.id] == true
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (active) (if (phaseOn) "${c.flasherType.shortLabel} ON" else "${c.flasherType.shortLabel} WAIT") else "${c.flasherType.shortLabel} OFF",
            isEnergized = active && phaseOn,
            flasherOn = active && phaseOn,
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
            flasherOn = c.hazardOn && v > 0f && anyFlasherPhaseOn,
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
            statusText = if (v > 0f) "${"%.1f".format(v)}V BUS" else if (isGrounded(c.id, "A")) "0V GND BUS" else "0.0V BUS",
            isEnergized = v > 0f || isGrounded(c.id, "A"),
            voltage = v,
          )
        }
        ComponentType.TERMINAL_BLOCK -> {
          val n = c.effectiveTerminalCount()
          var maxV = 0f
          var anyGnd = false
          var activeChannels = 0
          for (i in 1..n) {
            val chV = pinDcVoltage(c.id, "T${i}_TOP")
            val chGnd = isGrounded(c.id, "T${i}_TOP")
            if (chV > maxV) maxV = chV
            if (chGnd) anyGnd = true
            if (chV > 0f || chGnd) activeChannels++
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when {
              maxV > 0f -> "${"%.1f".format(maxV)}V (${activeChannels}/${n} CH)"
              anyGnd -> "0V GND (${activeChannels}/${n} CH)"
              else -> "${n}x2 DUAL (0V)"
            },
            isEnergized = maxV > 0f || anyGnd,
            voltage = maxV,
          )
        }
        ComponentType.NE555_DELAY_ON,
        ComponentType.NE555_DELAY_OFF,
        ComponentType.MONOSTABLE_TIMER -> {
          val vccV = pinDcVoltage(c.id, "VCC")
          val gndOk = isGrounded(c.id, "GND")
          val trigV = pinDcVoltage(c.id, "TRIG")
          val vccOk = vccV >= 8.5f && gndOk
          val trigHigh = vccOk && trigV >= 6.0f
          val outOn = activeTimerOutIds.contains(c.id)
          val tracker = nextTimerTrackers[c.id]
          if (vccOk) {
            addPinLoad(c.id, "VCC", 0.02f)
            totalDcLoadAmps += 0.02f
          }
          val status = when {
            !gndOk && vccV >= 8.5f -> "NO GND"
            !vccOk -> "NO +12V"
            c.type == ComponentType.NE555_DELAY_ON -> when {
              outOn -> "OUT ON ${"%.1f".format(vccV)}V"
              trigHigh -> {
                val rem = (c.timerDelaySec - (simTimeSec - (tracker?.edgeTimeSec ?: simTimeSec))).coerceAtLeast(0f)
                "WAIT ${"%.1f".format(rem)}s"
              }
              else -> "IDLE (${c.timerDelaySec.toInt()}s)"
            }
            c.type == ComponentType.MONOSTABLE_TIMER -> when {
              outOn -> {
                val rem = (c.timerDelaySec - (simTimeSec - (tracker?.edgeTimeSec ?: simTimeSec))).coerceAtLeast(0f)
                "PULSE ${"%.1f".format(rem)}s"
              }
              trigHigh -> "DONE (REL TRIG)"
              else -> "ARMED (${c.timerDelaySec.toInt()}s)"
            }
            else -> when {
              trigHigh -> "TRIG ON (${c.timerDelaySec.toInt()}s)"
              outOn -> {
                val rem = (c.timerDelaySec - (simTimeSec - (tracker?.edgeTimeSec ?: simTimeSec))).coerceAtLeast(0f)
                "HOLD ${"%.1f".format(rem)}s"
              }
              else -> "OFF (${c.timerDelaySec.toInt()}s)"
            }
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = status,
            isEnergized = outOn,
            voltage = if (outOn) vccV else 0f,
            currentAmps = if (vccOk) 0.02f else 0f,
            relayEnergized = outOn,
          )
        }
        ComponentType.TRANSMISSION_GEARBOX -> {
          val gndOk = isGrounded(c.id, "GND")
          val gear = c.currentGear.coerceIn(0, c.gearboxMaxMode.maxGear)
          val gearText = if (gear == 0) "N" else "$gear"
          val upV = pinDcVoltage(c.id, "UP_IN")
          val dnV = pinDcVoltage(c.id, "DN_IN")
          if (upV >= 8.0f) {
            addPinLoad(c.id, "UP_IN", 0.6f)
            totalDcLoadAmps += 0.6f
          }
          if (dnV >= 8.0f) {
            addPinLoad(c.id, "DN_IN", 0.6f)
            totalDcLoadAmps += 0.6f
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (!gndOk) "NO GND • $gearText" else "${c.gearboxMaxMode.shortLabel} • GEAR $gearText",
            isEnergized = gndOk,
            voltage = max(upV, dnV),
            indicatedGearText = gearText,
          )
        }
        ComponentType.GEAR_INDICATOR -> {
          val gndOk = isGrounded(c.id, "GND")
          val vccV = pinDcVoltage(c.id, "VCC")
          val powered = gndOk && vccV >= 8.0f
          val maxG = c.gearboxMaxMode.maxGear
          val gearPins = buildList {
            add("G_N" to "N")
            for (g in 1..maxG) {
              add("G_$g" to "$g")
            }
          }
          val activeGears = if (powered) {
            gearPins.filter { (pinId, _) -> isGrounded(c.id, pinId) }.map { it.second }
          } else emptyList()
          val displayChar = when {
            !powered -> null
            activeGears.isEmpty() -> "-"
            else -> activeGears.last()
          }
          if (powered) {
            val draw = if (activeGears.isNotEmpty()) 0.15f else 0.03f
            addPinLoad(c.id, "VCC", draw)
            totalDcLoadAmps += draw
          }
          val status = when {
            !gndOk && vccV >= 8.0f -> "NO GND"
            !powered -> "NO +12V"
            activeGears.isEmpty() -> "${c.gearboxMaxMode.shortLabel} • WAIT"
            else -> "${c.gearboxMaxMode.shortLabel} • GEAR $displayChar"
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = status,
            isEnergized = powered && activeGears.isNotEmpty(),
            voltage = if (powered) vccV else 0f,
            currentAmps = if (powered && activeGears.isNotEmpty()) 0.15f else 0f,
            indicatedGearText = displayChar,
          )
        }
        ComponentType.GEAR_UP_DOWN_SWITCH -> {
          val inV = pinDcVoltage(c.id, "IN")
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = when (c.gearShiftPress) {
              GearShiftPress.UP -> "SHIFT UP!"
              GearShiftPress.DOWN -> "SHIFT DN!"
              GearShiftPress.NONE -> "UP / DN READY"
            },
            isEnergized = c.gearShiftPress != GearShiftPress.NONE && inV >= 8.0f,
            voltage = inV,
          )
        }
        ComponentType.DIODE -> {
          val aRoot = findRoot(pinKey(c.id, "ANODE"))
          val kRoot = findRoot(pinKey(c.id, "CATHODE"))
          val vA = dcNetVoltages[aRoot] ?: 0f
          val vK = dcNetVoltages[kRoot] ?: 0f
          val acA = statorAcRoots.contains(aRoot)
          val kGnd = groundRoots.contains(kRoot)
          val forwardDc = vA >= 1.2f && !kGnd && (vA - 0.7f >= vK - 0.15f)
          val forwardAc = acA && !kGnd
          val lowSideGnd = kGnd && vA < 0.5f && !acA && groundRoots.contains(aRoot)
          val shorted = (vA >= 1.2f || acA) && kGnd
          val reverseBlocked = vK >= 1.2f && vA < 0.8f && !acA
          val loadAmps = if (forwardDc || forwardAc) (netLoadAmps[kRoot] ?: 0f) else 0f
          val status = when {
            shorted -> "SHORT TO GND!"
            forwardAc -> "RECT AC->${"%.1f".format(vK)}V"
            forwardDc && loadAmps > 0.05f -> "FWD ${"%.1f".format(loadAmps)}A (-0.7V)"
            forwardDc -> "FWD ${"%.1f".format(vK)}V (-0.7V)"
            reverseBlocked -> "BLOCKED (REV)"
            lowSideGnd -> "FWD GND SINK"
            else -> "DIODE 0.7V"
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = status,
            isEnergized = forwardDc || forwardAc || lowSideGnd,
            voltage = if (forwardDc || forwardAc) vK else vA,
            currentAmps = loadAmps,
            isFaulted = shorted,
            meterPrimaryText = when {
              shorted -> "SHORT!"
              reverseBlocked -> "BLOCKED"
              forwardAc -> "${"%.1f".format(vK)}V DC~"
              forwardDc -> "${"%.1f".format(vK)}V"
              lowSideGnd -> "0V SINK"
              else -> "0.70 V"
            },
            meterSecondaryText = when {
              shorted -> "FAULT"
              reverseBlocked -> "REV BIAS"
              forwardDc || forwardAc || lowSideGnd -> "ANODE -> K"
              else -> "3A SILICON"
            },
          )
        }
        ComponentType.TACHOMETER -> {
          val gndOk = isGrounded(c.id, "GND")
          val pwrV = pinDcVoltage(c.id, "PWR")
          val sigRoot = findRoot(pinKey(c.id, "SIG"))
          val powered = gndOk && pwrV >= 8.0f
          val hasPulse = engineRpm > 50f && (
            cdiFiringRoots.contains(sigRoot) ||
              statorPickupRoots.contains(sigRoot) ||
              statorExciterRoots.contains(sigRoot) ||
              statorAcRoots.contains(sigRoot)
          )
          if (powered) {
            addPinLoad(c.id, "PWR", 0.08f)
            totalDcLoadAmps += 0.08f
          }
          val rpmShown = if (powered && hasPulse) engineRpm else 0f
          val hz = if (!hasPulse) 0f else if (statorAcRoots.contains(sigRoot) && !cdiFiringRoots.contains(sigRoot)) {
            (engineRpm / 60f) * 2f
          } else {
            engineRpm / 60f
          }
          val redline = rpmShown >= 8000f
          val status = when {
            !gndOk && pwrV >= 8.0f -> "NO GND"
            !powered -> "NO +12V"
            !hasPulse && engineRpm > 50f -> "NO PULSE SIG"
            hasPulse -> "${rpmShown.toInt()} RPM (${"%.0f".format(hz)}Hz)"
            else -> "0 RPM READY"
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = status,
            isEnergized = powered,
            voltage = if (powered) pwrV else 0f,
            currentAmps = if (powered) 0.08f else 0f,
            tachRpm = rpmShown,
            meterPrimaryText = if (powered) "${rpmShown.toInt()}" else "---",
            meterSecondaryText = when {
              !powered -> "OFF"
              redline -> "REDLINE!"
              hasPulse -> "${"%.0f".format(hz)} Hz SIG"
              else -> "0 Hz"
            },
            isFaulted = redline,
          )
        }
        else -> Unit
      }
    }

    // Solve Voltmeters, Volt+Ammeters, and Full-Function Multimeters
    fun dcPotential(pk: String): Float? {
      val root = findRoot(pk)
      return when {
        dcNetVoltages.containsKey(root) -> dcNetVoltages[root]
        groundRoots.contains(root) -> 0f
        else -> null
      }
    }

    fun diffDcVoltage(posKey: String, negKey: String): Float? {
      val pv = dcPotential(posKey) ?: return null
      val nv = dcPotential(negKey) ?: return null
      return pv - nv
    }

    fun acPairVoltage(posKey: String, negKey: String): Float {
      val pr = findRoot(posKey)
      val nr = findRoot(negKey)
      val pAc = statorAcRoots.contains(pr)
      val nAc = statorAcRoots.contains(nr)
      val pGnd = groundRoots.contains(pr)
      val nGnd = groundRoots.contains(nr)
      val isFloatingPair = statorFullWaveLegsByComp.values.any { (a1, a2) ->
        (pr == a1 && nr == a2) || (pr == a2 && nr == a1)
      }
      return when {
        isFloatingPair -> if (acLimitedRoots.contains(pr) || acLimitedRoots.contains(nr)) min(12.8f, statorAcVoltage) else statorAcVoltage
        pAc && nGnd -> if (acLimitedRoots.contains(pr)) min(12.8f, statorAcVoltage) else statorAcVoltage
        nAc && pGnd -> if (acLimitedRoots.contains(nr)) min(12.8f, statorAcVoltage) else statorAcVoltage
        else -> 0f
      }
    }

    fun measureSeriesCurrent(meterId: String, pinIn: String, pinOut: String): Float {
      val adj = HashMap<String, MutableList<String>>()
      fun link(a: String, b: String) {
        adj.getOrPut(a) { ArrayList() }.add(b)
        adj.getOrPut(b) { ArrayList() }.add(a)
      }
      for (w in wires) {
        if (compById.containsKey(w.fromComponentId) && compById.containsKey(w.toComponentId)) {
          link(pinKey(w.fromComponentId, w.fromPinId), pinKey(w.toComponentId, w.toPinId))
        }
      }
      for (other in components) {
        when (other.type) {
          ComponentType.GROUND_BUS -> Unit
          ComponentType.JUNCTION_NODE -> {
            link(pinKey(other.id, "A"), pinKey(other.id, "B"))
            link(pinKey(other.id, "A"), pinKey(other.id, "C"))
            link(pinKey(other.id, "A"), pinKey(other.id, "D"))
          }
          ComponentType.TERMINAL_BLOCK -> {
            val n = other.effectiveTerminalCount()
            for (i in 1..n) {
              link(pinKey(other.id, "T${i}_TOP"), pinKey(other.id, "T${i}_BOT"))
            }
          }
          ComponentType.MAIN_FUSE -> if (!other.fuseBlown) link(pinKey(other.id, "IN"), pinKey(other.id, "OUT"))
          ComponentType.RELAY_4PIN -> if (energizedRelayIds.contains(other.id)) link(pinKey(other.id, "COM_30"), pinKey(other.id, "NO_87"))
          ComponentType.RELAY_5PIN -> link(
            pinKey(other.id, "COM_30"),
            pinKey(other.id, if (energizedRelayIds.contains(other.id)) "NO_87" else "NC_87A"),
          )
          ComponentType.STARTER_RELAY -> if (energizedRelayIds.contains(other.id)) link(pinKey(other.id, "BAT_30"), pinKey(other.id, "MTR_87"))
          ComponentType.FLASHER_RELAY -> if (flasherActiveMap[other.id] == true && flasherPhaseMap[other.id] == true) {
            link(pinKey(other.id, "B_IN"), pinKey(other.id, "L_OUT"))
          }
          ComponentType.PUSH_BUTTON -> if (other.buttonPressed) link(pinKey(other.id, "IN"), pinKey(other.id, "OUT"))
          ComponentType.TOGGLE_SWITCH -> if (other.switchClosed) link(pinKey(other.id, "IN"), pinKey(other.id, "OUT"))
          ComponentType.IGNITION_SWITCH -> if (other.keyState == IgnitionKeyState.ON) link(pinKey(other.id, "BAT"), pinKey(other.id, "ACC"))
          ComponentType.HEADLIGHT_SWITCH -> when (other.beamSwitchState) {
            BeamSwitchState.LOW -> link(pinKey(other.id, "IN"), pinKey(other.id, "LO"))
            BeamSwitchState.HIGH -> link(pinKey(other.id, "IN"), pinKey(other.id, "HI"))
            BeamSwitchState.OFF -> Unit
          }
          ComponentType.SIGNAL_SWITCH -> when (other.signalSwitchState) {
            SignalSwitchState.LEFT -> link(pinKey(other.id, "IN"), pinKey(other.id, "LEFT"))
            SignalSwitchState.RIGHT -> link(pinKey(other.id, "IN"), pinKey(other.id, "RIGHT"))
            SignalSwitchState.OFF -> Unit
          }
          ComponentType.HAZARD_SWITCH -> if (other.hazardOn) {
            link(pinKey(other.id, "IN"), pinKey(other.id, "LEFT"))
            link(pinKey(other.id, "IN"), pinKey(other.id, "RIGHT"))
          }
          ComponentType.BRAKE_SWITCH -> if (other.brakePressed) link(pinKey(other.id, "IN"), pinKey(other.id, "OUT"))
          ComponentType.NE555_DELAY_ON,
          ComponentType.NE555_DELAY_OFF,
          ComponentType.MONOSTABLE_TIMER -> if (activeTimerOutIds.contains(other.id)) {
            link(pinKey(other.id, "VCC"), pinKey(other.id, "OUT"))
          }
          ComponentType.VOLT_AMMETER -> if (other.id != meterId) link(pinKey(other.id, "SHUNT_IN"), pinKey(other.id, "SHUNT_OUT"))
          ComponentType.MULTIMETER -> if (other.id != meterId && other.multimeterMode == MultimeterMode.DC_AMPS) {
            link(pinKey(other.id, "POS"), pinKey(other.id, "COM"))
          }
          ComponentType.DIODE -> {
            val aR = findRoot(pinKey(other.id, "ANODE"))
            val kR = findRoot(pinKey(other.id, "CATHODE"))
            val vA = dcNetVoltages[aR] ?: 0f
            val vK = dcNetVoltages[kR] ?: 0f
            if (vA >= 1.2f && !groundRoots.contains(kR) && (vA - 0.7f >= vK - 0.15f)) {
              link(pinKey(other.id, "ANODE"), pinKey(other.id, "CATHODE"))
            }
          }
          else -> Unit
        }
      }

      fun reachable(start: String): HashSet<String> {
        val vis = HashSet<String>()
        val q = ArrayDeque<String>()
        vis.add(start)
        q.addLast(start)
        while (q.isNotEmpty()) {
          val cur = q.removeFirst()
          adj[cur]?.forEach { nxt ->
            if (vis.add(nxt)) q.addLast(nxt)
          }
        }
        return vis
      }

      val inStart = pinKey(meterId, pinIn)
      val outStart = pinKey(meterId, pinOut)
      val inSet = reachable(inStart)
      if (inSet.contains(outStart)) {
        // Bypassed / shorted around meter
        return 0f
      }
      val outSet = reachable(outStart)

      fun hasDcSource(pins: Set<String>): Boolean = components.any { c ->
        when (c.type) {
          ComponentType.BATTERY_12V -> isGrounded(c.id, "NEG") && pins.contains(pinKey(c.id, "POS"))
          ComponentType.REGULATOR_RECTIFIER -> isGrounded(c.id, "GND") && engineRpm > 50f &&
            c.regulatorType != RegulatorType.AC_ONLY_LIMITER && pins.contains(pinKey(c.id, "DC_OUT"))
          else -> false
        }
      }

      val inHasSrc = hasDcSource(inSet)
      val outHasSrc = hasDcSource(outSet)
      return when {
        inHasSrc && !outHasSrc -> outSet.sumOf { (pinLoadAmps[it] ?: 0f).toDouble() }.toFloat()
        outHasSrc && !inHasSrc -> -inSet.sumOf { (pinLoadAmps[it] ?: 0f).toDouble() }.toFloat()
        inHasSrc && outHasSrc -> {
          // Regulator on one side charging Battery on the other
          val outHasReg = components.any { it.type == ComponentType.REGULATOR_RECTIFIER && outSet.contains(pinKey(it.id, "DC_OUT")) }
          val inHasReg = components.any { it.type == ComponentType.REGULATOR_RECTIFIER && inSet.contains(pinKey(it.id, "DC_OUT")) }
          val outLoads = outSet.sumOf { (pinLoadAmps[it] ?: 0f).toDouble() }.toFloat()
          val inLoads = inSet.sumOf { (pinLoadAmps[it] ?: 0f).toDouble() }.toFloat()
          when {
            inHasReg && !outHasReg -> outLoads + netChargingAmps.coerceAtLeast(0f)
            outHasReg && !inHasReg -> -(inLoads + netChargingAmps.coerceAtLeast(0f))
            else -> outLoads
          }
        }
        else -> 0f
      }
    }

    fun measureResistanceOhms(posKey: String, comKey: String): Float? {
      val adj = HashMap<String, MutableList<Pair<String, Float>>>()
      fun edge(a: String, b: String, r: Float) {
        adj.getOrPut(a) { ArrayList() }.add(b to r)
        adj.getOrPut(b) { ArrayList() }.add(a to r)
      }
      for (w in wires) {
        if (compById.containsKey(w.fromComponentId) && compById.containsKey(w.toComponentId)) {
          edge(pinKey(w.fromComponentId, w.fromPinId), pinKey(w.toComponentId, w.toPinId), 0.05f)
        }
      }
      for (c in components) {
        when (c.type) {
          ComponentType.GROUND_BUS -> Unit
          ComponentType.JUNCTION_NODE -> {
            edge(pinKey(c.id, "A"), pinKey(c.id, "B"), 0.02f)
            edge(pinKey(c.id, "A"), pinKey(c.id, "C"), 0.02f)
            edge(pinKey(c.id, "A"), pinKey(c.id, "D"), 0.02f)
          }
          ComponentType.TERMINAL_BLOCK -> {
            val n = c.effectiveTerminalCount()
            for (i in 1..n) {
              edge(pinKey(c.id, "T${i}_TOP"), pinKey(c.id, "T${i}_BOT"), 0.01f)
            }
          }
          ComponentType.MAIN_FUSE -> if (!c.fuseBlown) edge(pinKey(c.id, "IN"), pinKey(c.id, "OUT"), 0.05f)
          ComponentType.RELAY_4PIN -> {
            edge(pinKey(c.id, "COIL_85"), pinKey(c.id, "COIL_86"), 68.0f)
            if (energizedRelayIds.contains(c.id)) edge(pinKey(c.id, "COM_30"), pinKey(c.id, "NO_87"), 0.08f)
          }
          ComponentType.RELAY_5PIN -> {
            edge(pinKey(c.id, "COIL_85"), pinKey(c.id, "COIL_86"), 68.0f)
            edge(
              pinKey(c.id, "COM_30"),
              pinKey(c.id, if (energizedRelayIds.contains(c.id)) "NO_87" else "NC_87A"),
              0.08f,
            )
          }
          ComponentType.STARTER_RELAY -> {
            edge(pinKey(c.id, "SW_85"), pinKey(c.id, "GND_86"), 14.0f)
            if (energizedRelayIds.contains(c.id)) edge(pinKey(c.id, "BAT_30"), pinKey(c.id, "MTR_87"), 0.04f)
          }
          ComponentType.VOLT_AMMETER -> edge(pinKey(c.id, "SHUNT_IN"), pinKey(c.id, "SHUNT_OUT"), 0.02f)
          ComponentType.PUSH_BUTTON -> if (c.buttonPressed) edge(pinKey(c.id, "IN"), pinKey(c.id, "OUT"), 0.06f)
          ComponentType.TOGGLE_SWITCH -> if (c.switchClosed) edge(pinKey(c.id, "IN"), pinKey(c.id, "OUT"), 0.06f)
          ComponentType.IGNITION_SWITCH -> if (c.keyState == IgnitionKeyState.ON) edge(pinKey(c.id, "BAT"), pinKey(c.id, "ACC"), 0.06f)
          else edge(pinKey(c.id, "KILL"), pinKey(c.id, "GND"), 0.06f)
          ComponentType.KILL_SWITCH -> if (!c.killSwitchRun) edge(pinKey(c.id, "CDI_KILL"), pinKey(c.id, "GND"), 0.06f)
          ComponentType.HEADLIGHT_SWITCH -> when (c.beamSwitchState) {
            BeamSwitchState.LOW -> edge(pinKey(c.id, "IN"), pinKey(c.id, "LO"), 0.06f)
            BeamSwitchState.HIGH -> edge(pinKey(c.id, "IN"), pinKey(c.id, "HI"), 0.06f)
            BeamSwitchState.OFF -> Unit
          }
          ComponentType.SIGNAL_SWITCH -> when (c.signalSwitchState) {
            SignalSwitchState.LEFT -> edge(pinKey(c.id, "IN"), pinKey(c.id, "LEFT"), 0.06f)
            SignalSwitchState.RIGHT -> edge(pinKey(c.id, "IN"), pinKey(c.id, "RIGHT"), 0.06f)
            SignalSwitchState.OFF -> Unit
          }
          ComponentType.HAZARD_SWITCH -> if (c.hazardOn) {
            edge(pinKey(c.id, "IN"), pinKey(c.id, "LEFT"), 0.06f)
            edge(pinKey(c.id, "IN"), pinKey(c.id, "RIGHT"), 0.06f)
          }
          ComponentType.BRAKE_SWITCH -> if (c.brakePressed) edge(pinKey(c.id, "IN"), pinKey(c.id, "OUT"), 0.06f)
          ComponentType.GEAR_UP_DOWN_SWITCH -> when (c.gearShiftPress) {
            GearShiftPress.UP -> edge(pinKey(c.id, "IN"), pinKey(c.id, "UP"), 0.06f)
            GearShiftPress.DOWN -> edge(pinKey(c.id, "IN"), pinKey(c.id, "DN"), 0.06f)
            GearShiftPress.NONE -> Unit
          }
          ComponentType.TRANSMISSION_GEARBOX -> {
            val gear = c.currentGear.coerceIn(0, c.gearboxMaxMode.maxGear)
            val gearPin = if (gear == 0) "G_N" else "G_$gear"
            edge(pinKey(c.id, gearPin), pinKey(c.id, "GND"), 0.15f)
          }
          ComponentType.HEADLIGHT, ComponentType.AUX_LIGHT -> {
            val loW = c.effectiveLowWattage().toFloat().coerceAtLeast(1f)
            val hiW = c.effectiveHighWattage().toFloat().coerceAtLeast(1f)
            if (c.lightTech == LightTechnology.BULB) {
              edge(pinKey(c.id, "LO"), pinKey(c.id, "GND"), 144f / loW)
              edge(pinKey(c.id, "HI"), pinKey(c.id, "GND"), 144f / hiW)
            }
          }
          ComponentType.TAILLIGHT -> {
            val tailW = c.effectiveTailWattage().toFloat().coerceAtLeast(1f)
            val brakeW = c.effectiveBrakeWattage().toFloat().coerceAtLeast(1f)
            if (c.lightTech == LightTechnology.BULB) {
              edge(pinKey(c.id, "TAIL"), pinKey(c.id, "GND"), 144f / tailW)
              edge(pinKey(c.id, "BRAKE"), pinKey(c.id, "GND"), 144f / brakeW)
            }
          }
          ComponentType.TURN_SIGNAL_L,
          ComponentType.TURN_SIGNAL_R,
          ComponentType.SIGNAL_INDICATOR_L,
          ComponentType.SIGNAL_INDICATOR_R -> {
            val w = c.effectiveWattage().toFloat().coerceAtLeast(1f)
            if (c.lightTech == LightTechnology.BULB) {
              edge(pinKey(c.id, "POS"), pinKey(c.id, "GND"), 144f / w)
            }
          }
          ComponentType.SIGNAL_INDICATOR -> {
            val w = c.effectiveWattage().toFloat().coerceAtLeast(1f)
            if (c.lightTech == LightTechnology.BULB) {
              edge(pinKey(c.id, "L_IN"), pinKey(c.id, "GND"), 144f / w)
              edge(pinKey(c.id, "R_IN"), pinKey(c.id, "GND"), 144f / w)
            }
          }
          ComponentType.DASHBOARD_LIGHT -> {
            val w = c.effectiveWattage().toFloat().coerceAtLeast(1f)
            if (c.lightTech == LightTechnology.BULB) {
              edge(pinKey(c.id, "PWR"), pinKey(c.id, "GND"), 144f / w)
            }
          }
          ComponentType.HIGH_BEAM_INDICATOR -> {
            val w = c.effectiveWattage().toFloat().coerceAtLeast(1f)
            if (c.lightTech == LightTechnology.BULB) {
              edge(pinKey(c.id, "IN"), pinKey(c.id, "GND"), 144f / w)
            }
          }
          ComponentType.HORN -> edge(pinKey(c.id, "IN"), pinKey(c.id, "GND"), 4.0f)
          ComponentType.DUAL_HORN -> {
            edge(pinKey(c.id, "IN_HI"), pinKey(c.id, "GND"), 3.8f)
            edge(pinKey(c.id, "IN_LO"), pinKey(c.id, "GND"), 3.8f)
          }
          ComponentType.STARTER_MOTOR -> edge(pinKey(c.id, "POS"), pinKey(c.id, "GND"), 0.3f)
          ComponentType.IGNITION_COIL -> edge(pinKey(c.id, "PRIMARY"), pinKey(c.id, "GND"), 1.8f)
          ComponentType.STATOR_COIL -> when (c.statorType) {
            StatorType.FOUR_WIRE_HALF_WAVE -> {
              edge(pinKey(c.id, "AC_OUT"), pinKey(c.id, "GND"), 0.9f)
              edge(pinKey(c.id, "EXCITER"), pinKey(c.id, "GND"), 240.0f)
              edge(pinKey(c.id, "PICKUP"), pinKey(c.id, "GND"), 140.0f)
            }
            StatorType.FIVE_WIRE_HALF_WAVE -> {
              edge(pinKey(c.id, "AC_OUT"), pinKey(c.id, "GND"), 0.7f)
              edge(pinKey(c.id, "CHARGE"), pinKey(c.id, "GND"), 1.1f)
              edge(pinKey(c.id, "AC_OUT"), pinKey(c.id, "CHARGE"), 0.4f)
              edge(pinKey(c.id, "EXCITER"), pinKey(c.id, "GND"), 240.0f)
              edge(pinKey(c.id, "PICKUP"), pinKey(c.id, "GND"), 140.0f)
            }
            StatorType.FOUR_WIRE_FULL_WAVE -> {
              edge(pinKey(c.id, "AC_OUT"), pinKey(c.id, "AC_2"), 1.2f)
              edge(pinKey(c.id, "PICKUP"), pinKey(c.id, "GND"), 140.0f)
            }
            StatorType.FIVE_WIRE_FULL_WAVE -> {
              edge(pinKey(c.id, "AC_OUT"), pinKey(c.id, "AC_2"), 1.2f)
              edge(pinKey(c.id, "EXCITER"), pinKey(c.id, "GND"), 240.0f)
              edge(pinKey(c.id, "PICKUP"), pinKey(c.id, "GND"), 140.0f)
            }
          }
          ComponentType.DIODE -> {
            // Directional forward silicon diode resistance (does not trigger <50 ohm continuity beep; blocks reverse)
            val aPin = pinKey(c.id, "ANODE")
            val kPin = pinKey(c.id, "CATHODE")
            adj.getOrPut(aPin) { ArrayList() }.add(kPin to 480.0f)
          }
          else -> Unit
        }
      }

      val dist = HashMap<String, Float>()
      val pq = PriorityQueue<Pair<String, Float>>(compareBy { it.second })
      dist[posKey] = 0f
      pq.add(posKey to 0f)
      while (pq.isNotEmpty()) {
        val (u, d) = pq.poll() ?: break
        if (u == comKey) return d.coerceAtLeast(0.1f)
        if (d > (dist[u] ?: Float.MAX_VALUE)) continue
        adj[u]?.forEach { (v, w) ->
          val nd = d + w
          if (nd < (dist[v] ?: Float.MAX_VALUE)) {
            dist[v] = nd
            pq.add(v to nd)
          }
        }
      }
      return null
    }

    fun measureDiodeDrop(posKey: String, comKey: String): Float? {
      val posRoot = findRoot(posKey)
      val comRoot = findRoot(comKey)
      if (posRoot == comRoot) return 0.00f
      for (c in components) {
        when (c.type) {
          ComponentType.HEADLIGHT, ComponentType.AUX_LIGHT -> {
            if (c.lightTech == LightTechnology.LED) {
              val gndR = findRoot(pinKey(c.id, "GND"))
              val loR = findRoot(pinKey(c.id, "LO"))
              val hiR = findRoot(pinKey(c.id, "HI"))
              if ((posRoot == loR || posRoot == hiR) && comRoot == gndR) return 2.85f
            }
          }
          ComponentType.TAILLIGHT -> {
            if (c.lightTech == LightTechnology.LED) {
              val gndR = findRoot(pinKey(c.id, "GND"))
              val tailR = findRoot(pinKey(c.id, "TAIL"))
              val brkR = findRoot(pinKey(c.id, "BRAKE"))
              if ((posRoot == tailR || posRoot == brkR) && comRoot == gndR) return 2.05f
            }
          }
          ComponentType.TURN_SIGNAL_L,
          ComponentType.TURN_SIGNAL_R,
          ComponentType.SIGNAL_INDICATOR_L,
          ComponentType.SIGNAL_INDICATOR_R -> {
            if (c.lightTech == LightTechnology.LED) {
              val gndR = findRoot(pinKey(c.id, "GND"))
              val pR = findRoot(pinKey(c.id, "POS"))
              if (posRoot == pR && comRoot == gndR) return 2.25f
            }
          }
          ComponentType.SIGNAL_INDICATOR -> {
            if (c.lightTech == LightTechnology.LED) {
              val gndR = findRoot(pinKey(c.id, "GND"))
              val lR = findRoot(pinKey(c.id, "L_IN"))
              val rR = findRoot(pinKey(c.id, "R_IN"))
              if ((posRoot == lR || posRoot == rR) && comRoot == gndR) return 2.15f
            }
          }
          ComponentType.DASHBOARD_LIGHT -> {
            if (c.lightTech == LightTechnology.LED) {
              val gndR = findRoot(pinKey(c.id, "GND"))
              val pR = findRoot(pinKey(c.id, "PWR"))
              if (posRoot == pR && comRoot == gndR) return 2.40f
            }
          }
          ComponentType.HIGH_BEAM_INDICATOR -> {
            if (c.lightTech == LightTechnology.LED) {
              val gndR = findRoot(pinKey(c.id, "GND"))
              val pR = findRoot(pinKey(c.id, "IN"))
              if (posRoot == pR && comRoot == gndR) return 2.85f
            }
          }
          ComponentType.REGULATOR_RECTIFIER -> {
            val acR = findRoot(pinKey(c.id, "AC_IN"))
            val dcR = findRoot(pinKey(c.id, "DC_OUT"))
            val gndR = findRoot(pinKey(c.id, "GND"))
            if (posRoot == acR && comRoot == dcR) return 0.62f
            if (posRoot == gndR && comRoot == acR) return 0.58f
          }
          ComponentType.DIODE -> {
            val aR = findRoot(pinKey(c.id, "ANODE"))
            val kR = findRoot(pinKey(c.id, "CATHODE"))
            if (posRoot == aR && comRoot == kR) return 0.70f
          }
          else -> Unit
        }
      }
      return null
    }

    fun measureFrequencyHz(posKey: String): Float {
      val pr = findRoot(posKey)
      return when {
        statorAcRoots.contains(pr) && engineRpm > 50f -> (engineRpm / 60f) * 2f
        (statorExciterRoots.contains(pr) || statorPickupRoots.contains(pr) || cdiFiringRoots.contains(pr)) && engineRpm > 50f -> engineRpm / 60f
        flasherPulsedRoots.containsKey(pr) -> {
          val anyThermalHyper = components.any { it.type == ComponentType.FLASHER_RELAY && it.flasherType == FlasherType.THERMAL_2PIN && lowWattSignals }
          if (anyThermalHyper) 2.94f else 1.39f
        }
        else -> 0f
      }
    }

    for (c in components) {
      when (c.type) {
        ComponentType.VOLTMETER -> {
          val posK = pinKey(c.id, "POS")
          val negK = pinKey(c.id, "NEG")
          val dcDiff = diffDcVoltage(posK, negK)
          val acV = acPairVoltage(posK, negK)
          val primary: String
          val secondary: String
          val isHigh: Boolean
          val isFault: Boolean
          if (acV > 0.5f && dcDiff == null) {
            primary = "${"%.1f".format(acV)} V"
            secondary = "AC STATOR"
            isHigh = true
            isFault = false
          } else if (dcDiff != null) {
            primary = "${"%.1f".format(dcDiff)} V"
            secondary = if (dcDiff < -0.2f) "REV POLARITY" else "DC VOLTS"
            isHigh = abs(dcDiff) >= 0.5f
            isFault = dcDiff > 15.2f || dcDiff < -0.2f
          } else {
            primary = "0.0 V"
            secondary = "OPEN"
            isHigh = false
            isFault = false
          }
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = "$primary ($secondary)",
            isEnergized = isHigh,
            voltage = dcDiff ?: acV,
            meterPrimaryText = primary,
            meterSecondaryText = secondary,
            isFaulted = isFault,
          )
        }
        ComponentType.VOLT_AMMETER -> {
          val vPosK = pinKey(c.id, "V_POS")
          val gndK = pinKey(c.id, "GND")
          val gndOk = isGrounded(c.id, "GND")
          val dcDiff = diffDcVoltage(vPosK, gndK)
          val acV = acPairVoltage(vPosK, gndK)
          val amps = measureSeriesCurrent(c.id, "SHUNT_IN", "SHUNT_OUT")
          val vVal = dcDiff ?: acV
          val vText = "${"%.1f".format(vVal)} V"
          val aText = "${"%.2f".format(amps)} A"
          val energized = abs(vVal) >= 0.5f || abs(amps) >= 0.02f
          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = if (!gndOk && dcDiff == null && abs(amps) < 0.02f) "NO GND" else "$vText • $aText",
            isEnergized = energized,
            voltage = vVal,
            currentAmps = amps,
            powerWatts = abs(vVal * amps),
            meterPrimaryText = vText,
            meterSecondaryText = aText,
            isFaulted = vVal > 15.2f,
          )
        }
        ComponentType.MULTIMETER -> {
          val posK = pinKey(c.id, "POS")
          val comK = pinKey(c.id, "COM")
          val mode = c.multimeterMode
          var primary = "0.0"
          var secondary = mode.shortLabel
          var measuredV = 0f
          var measuredA = 0f
          var beep = false
          var energized = false
          var faulted = false

          when (mode) {
            MultimeterMode.DC_VOLTS -> {
              val dv = diffDcVoltage(posK, comK)
              if (dv != null) {
                measuredV = dv
                primary = "${"%.2f".format(dv)} V"
                secondary = if (dv < -0.1f) "DC V (REV)" else "DC VOLTS"
                energized = abs(dv) >= 0.2f
                faulted = dv > 15.2f || dv < -0.2f
              } else {
                primary = "0.00 V"
                secondary = "DC V • OPEN"
              }
            }
            MultimeterMode.AC_VOLTS -> {
              val av = acPairVoltage(posK, comK)
              measuredV = av
              primary = "${"%.1f".format(av)} V~"
              secondary = "AC VOLTS"
              energized = av >= 0.5f
            }
            MultimeterMode.DC_AMPS -> {
              val a = measureSeriesCurrent(c.id, "POS", "COM")
              measuredA = a
              measuredV = pinDcVoltage(c.id, "POS")
              primary = "${"%.2f".format(a)} A"
              secondary = "DC 10A SHUNT"
              energized = abs(a) >= 0.02f
              faulted = abs(a) > 10.5f
            }
            MultimeterMode.RESISTANCE -> {
              val ohms = measureResistanceOhms(posK, comK)
              if (ohms == null) {
                primary = "OL"
                secondary = "OPEN Ω"
              } else if (ohms >= 1000f) {
                primary = "${"%.2f".format(ohms / 1000f)} kΩ"
                secondary = "RESISTANCE"
                energized = true
              } else {
                primary = "${"%.1f".format(ohms)} Ω"
                secondary = "RESISTANCE"
                energized = true
              }
            }
            MultimeterMode.CONTINUITY -> {
              val ohms = measureResistanceOhms(posK, comK)
              if (ohms != null && ohms < 50f) {
                beep = true
                energized = true
                primary = "${"%.1f".format(ohms)} Ω"
                secondary = "BEEP! CONT"
              } else {
                primary = "OL"
                secondary = "NO BEEP"
              }
            }
            MultimeterMode.DIODE -> {
              val vf = measureDiodeDrop(posK, comK)
              if (vf != null) {
                measuredV = vf
                energized = true
                primary = "${"%.2f".format(vf)} V"
                secondary = if (vf < 0.05f) "SHORT (0V)" else "DIODE VF"
              } else {
                primary = "OL"
                secondary = "DIODE OPEN"
              }
            }
            MultimeterMode.FREQUENCY -> {
              val hz = measureFrequencyHz(posK)
              primary = "${"%.1f".format(hz)} Hz"
              secondary = if (engineRpm > 50f) "${engineRpm.toInt()} RPM" else "FREQ"
              energized = hz > 0.1f
            }
          }

          compRuntime[c.id] = ComponentRuntimeState(
            componentId = c.id,
            statusText = "$secondary: $primary",
            isEnergized = energized,
            voltage = measuredV,
            currentAmps = measuredA,
            meterPrimaryText = primary,
            meterSecondaryText = secondary,
            continuityBeep = beep,
            isFaulted = faulted,
          )
        }
        else -> Unit
      }
    }

    // Resolve Pin & Wire Runtime States
    val pinStates = HashMap<String, PinRuntimeState>()
    for (c in components) {
      for (p in ComponentPinCatalog.pinsFor(c)) {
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

    // Isolated per-wire conductive graph helper for branch current, ground return, AC branch load, and dead-short path tracing
    fun buildWireGraph(excludeWireId: String? = null): HashMap<String, MutableList<String>> {
      val adj = HashMap<String, MutableList<String>>()
      fun link(a: String, b: String) {
        adj.getOrPut(a) { ArrayList() }.add(b)
        adj.getOrPut(b) { ArrayList() }.add(a)
      }
      for (w in wires) {
        if (w.id != excludeWireId && compById.containsKey(w.fromComponentId) && compById.containsKey(w.toComponentId)) {
          link(pinKey(w.fromComponentId, w.fromPinId), pinKey(w.toComponentId, w.toPinId))
        }
      }
      for (other in components) {
        when (other.type) {
          ComponentType.GROUND_BUS -> Unit
          ComponentType.JUNCTION_NODE -> {
            link(pinKey(other.id, "A"), pinKey(other.id, "B"))
            link(pinKey(other.id, "A"), pinKey(other.id, "C"))
            link(pinKey(other.id, "A"), pinKey(other.id, "D"))
          }
          ComponentType.TERMINAL_BLOCK -> {
            val n = other.effectiveTerminalCount()
            for (i in 1..n) {
              link(pinKey(other.id, "T${i}_TOP"), pinKey(other.id, "T${i}_BOT"))
            }
          }
          ComponentType.MAIN_FUSE -> if (!other.fuseBlown && !trippedFuseIds.contains(other.id)) {
            link(pinKey(other.id, "IN"), pinKey(other.id, "OUT"))
          }
          ComponentType.RELAY_4PIN -> if (energizedRelayIds.contains(other.id)) {
            link(pinKey(other.id, "COM_30"), pinKey(other.id, "NO_87"))
          }
          ComponentType.RELAY_5PIN -> link(
            pinKey(other.id, "COM_30"),
            pinKey(other.id, if (energizedRelayIds.contains(other.id)) "NO_87" else "NC_87A"),
          )
          ComponentType.STARTER_RELAY -> if (energizedRelayIds.contains(other.id)) {
            link(pinKey(other.id, "BAT_30"), pinKey(other.id, "MTR_87"))
          }
          ComponentType.FLASHER_RELAY -> if (flasherActiveMap[other.id] == true && flasherPhaseMap[other.id] == true) {
            link(pinKey(other.id, "B_IN"), pinKey(other.id, "L_OUT"))
          }
          ComponentType.PUSH_BUTTON -> if (other.buttonPressed) link(pinKey(other.id, "IN"), pinKey(other.id, "OUT"))
          ComponentType.TOGGLE_SWITCH -> if (other.switchClosed) link(pinKey(other.id, "IN"), pinKey(other.id, "OUT"))
          ComponentType.IGNITION_SWITCH -> if (other.keyState == IgnitionKeyState.ON) {
            link(pinKey(other.id, "BAT"), pinKey(other.id, "ACC"))
          } else {
            link(pinKey(other.id, "KILL"), pinKey(other.id, "GND"))
          }
          ComponentType.KILL_SWITCH -> if (!other.killSwitchRun) {
            link(pinKey(other.id, "CDI_KILL"), pinKey(other.id, "GND"))
          }
          ComponentType.HEADLIGHT_SWITCH -> when (other.beamSwitchState) {
            BeamSwitchState.LOW -> link(pinKey(other.id, "IN"), pinKey(other.id, "LO"))
            BeamSwitchState.HIGH -> link(pinKey(other.id, "IN"), pinKey(other.id, "HI"))
            BeamSwitchState.OFF -> Unit
          }
          ComponentType.SIGNAL_SWITCH -> when (other.signalSwitchState) {
            SignalSwitchState.LEFT -> link(pinKey(other.id, "IN"), pinKey(other.id, "LEFT"))
            SignalSwitchState.RIGHT -> link(pinKey(other.id, "IN"), pinKey(other.id, "RIGHT"))
            SignalSwitchState.OFF -> Unit
          }
          ComponentType.HAZARD_SWITCH -> if (other.hazardOn) {
            link(pinKey(other.id, "IN"), pinKey(other.id, "LEFT"))
            link(pinKey(other.id, "IN"), pinKey(other.id, "RIGHT"))
          }
          ComponentType.BRAKE_SWITCH -> if (other.brakePressed) link(pinKey(other.id, "IN"), pinKey(other.id, "OUT"))
          ComponentType.NE555_DELAY_ON,
          ComponentType.NE555_DELAY_OFF,
          ComponentType.MONOSTABLE_TIMER -> if (activeTimerOutIds.contains(other.id)) {
            link(pinKey(other.id, "VCC"), pinKey(other.id, "OUT"))
          }
          ComponentType.GEAR_UP_DOWN_SWITCH -> when (other.gearShiftPress) {
            GearShiftPress.UP -> link(pinKey(other.id, "IN"), pinKey(other.id, "UP"))
            GearShiftPress.DOWN -> link(pinKey(other.id, "IN"), pinKey(other.id, "DN"))
            GearShiftPress.NONE -> Unit
          }
          ComponentType.TRANSMISSION_GEARBOX -> {
            val gear = other.currentGear.coerceIn(0, other.gearboxMaxMode.maxGear)
            val gearPin = if (gear == 0) "G_N" else "G_$gear"
            link(pinKey(other.id, gearPin), pinKey(other.id, "GND"))
          }
          ComponentType.VOLT_AMMETER -> link(pinKey(other.id, "SHUNT_IN"), pinKey(other.id, "SHUNT_OUT"))
          ComponentType.MULTIMETER -> if (other.multimeterMode == MultimeterMode.DC_AMPS) {
            link(pinKey(other.id, "POS"), pinKey(other.id, "COM"))
          }
          ComponentType.DIODE -> {
            val aR = findRoot(pinKey(other.id, "ANODE"))
            val kR = findRoot(pinKey(other.id, "CATHODE"))
            val vA = dcNetVoltages[aR] ?: 0f
            val vK = dcNetVoltages[kR] ?: 0f
            if ((vA >= 1.2f && (groundRoots.contains(kR) || vA - 0.7f >= vK - 0.15f)) ||
              (groundRoots.contains(kR) && !groundRoots.contains(aR) && vA < 0.5f)
            ) {
              link(pinKey(other.id, "ANODE"), pinKey(other.id, "CATHODE"))
            }
          }
          else -> Unit
        }
      }
      return adj
    }

    fun reachableInGraph(adj: Map<String, List<String>>, start: String): HashSet<String> {
      val vis = HashSet<String>()
      val q = ArrayDeque<String>()
      vis.add(start)
      q.addLast(start)
      while (q.isNotEmpty()) {
        val cur = q.removeFirst()
        adj[cur]?.forEach { nxt ->
          if (vis.add(nxt)) q.addLast(nxt)
        }
      }
      return vis
    }

    // Per-component active return current on its GND pin(s)
    val groundReturnAmpsByPin = HashMap<String, Float>()
    for (c in components) {
      when (c.type) {
        ComponentType.RELAY_4PIN, ComponentType.RELAY_5PIN -> {
          if (energizedRelayIds.contains(c.id)) {
            val r85 = findRoot(pinKey(c.id, "COIL_85"))
            val gndPin = if (groundRoots.contains(r85)) "COIL_85" else "COIL_86"
            groundReturnAmpsByPin[pinKey(c.id, gndPin)] = 0.18f
          }
        }
        ComponentType.STARTER_RELAY -> {
          if (energizedRelayIds.contains(c.id)) {
            val r85 = findRoot(pinKey(c.id, "SW_85"))
            val gndPin = if (groundRoots.contains(r85)) "SW_85" else "GND_86"
            groundReturnAmpsByPin[pinKey(c.id, gndPin)] = 0.85f
          }
        }
        ComponentType.BATTERY_12V, ComponentType.GROUND_BUS, ComponentType.REGULATOR_RECTIFIER -> Unit
        else -> {
          val amps = compRuntime[c.id]?.currentAmps ?: 0f
          if (amps > 0f && isGrounded(c.id, "GND")) {
            groundReturnAmpsByPin[pinKey(c.id, "GND")] = amps
          }
        }
      }
    }

    // Active AC load current drawn directly from stator AC (AC headlights/aux/tail + DC charging reflected on AC)
    val acLoadAmpsByPin = HashMap<String, Float>()
    for (c in components) {
      when (c.type) {
        ComponentType.HEADLIGHT, ComponentType.AUX_LIGHT -> {
          val cs = compRuntime[c.id]
          if (cs != null && cs.isEnergized) {
            val pin = if (cs.highBeamActive) "HI" else "LO"
            if (pinAcVoltage(c.id, pin) > 0f && pinDcVoltage(c.id, pin) <= 0f) {
              acLoadAmpsByPin[pinKey(c.id, pin)] = cs.currentAmps
            }
          }
        }
        ComponentType.TAILLIGHT -> {
          val cs = compRuntime[c.id]
          if (cs != null && cs.isEnergized && pinAcVoltage(c.id, "TAIL") > 0f && pinDcVoltage(c.id, "TAIL") <= 0f) {
            acLoadAmpsByPin[pinKey(c.id, "TAIL")] = cs.currentAmps
          }
        }
        ComponentType.DASHBOARD_LIGHT -> {
          val cs = compRuntime[c.id]
          if (cs != null && cs.isEnergized && pinAcVoltage(c.id, "PWR") > 0f && pinDcVoltage(c.id, "PWR") <= 0f) {
            acLoadAmpsByPin[pinKey(c.id, "PWR")] = cs.currentAmps
          }
        }
        ComponentType.HIGH_BEAM_INDICATOR -> {
          val cs = compRuntime[c.id]
          if (cs != null && cs.isEnergized && pinAcVoltage(c.id, "IN") > 0f && pinDcVoltage(c.id, "IN") <= 0f) {
            acLoadAmpsByPin[pinKey(c.id, "IN")] = cs.currentAmps
          }
        }
        ComponentType.REGULATOR_RECTIFIER -> {
          if (engineRpm > 50f && isGrounded(c.id, "GND")) {
            val acCurrent = if (c.regulatorType == RegulatorType.AC_ONLY_LIMITER) 1.2f
            else (netChargingAmps.coerceAtLeast(0f) * 1.15f + totalDcLoadAmps * 0.25f).coerceAtLeast(0.5f)
            if (statorAcRoots.contains(findRoot(pinKey(c.id, "AC_IN")))) {
              acLoadAmpsByPin[pinKey(c.id, "AC_IN")] = acCurrent
            }
            if (statorAcRoots.contains(findRoot(pinKey(c.id, "SENSE")))) {
              acLoadAmpsByPin[pinKey(c.id, "SENSE")] = acCurrent
            }
          }
        }
        else -> Unit
      }
    }

    val dcOnlyTargets = setOf(
      ComponentType.BATTERY_12V,
      ComponentType.HORN,
      ComponentType.DUAL_HORN,
      ComponentType.FLASHER_RELAY,
      ComponentType.TURN_SIGNAL_L,
      ComponentType.TURN_SIGNAL_R,
      ComponentType.SIGNAL_INDICATOR_L,
      ComponentType.SIGNAL_INDICATOR_R,
      ComponentType.SIGNAL_INDICATOR,
      ComponentType.STARTER_MOTOR,
      ComponentType.STARTER_SYSTEM,
      ComponentType.NE555_DELAY_ON,
      ComponentType.NE555_DELAY_OFF,
      ComponentType.MONOSTABLE_TIMER,
      ComponentType.GEAR_INDICATOR,
      ComponentType.TACHOMETER,
    )

    val gndBusPins = components.filter { it.type == ComponentType.GROUND_BUS }.map { pinKey(it.id, "GND") }.toSet()
    val batteryNegPins = components.filter { it.type == ComponentType.BATTERY_12V }.map { pinKey(it.id, "NEG") }.toSet()

    fun hasDcSourceInSet(pins: Set<String>): Boolean = components.any { other ->
      when (other.type) {
        ComponentType.BATTERY_12V -> isGrounded(other.id, "NEG") && pins.contains(pinKey(other.id, "POS"))
        ComponentType.REGULATOR_RECTIFIER -> isGrounded(other.id, "GND") && engineRpm > 50f &&
          other.regulatorType != RegulatorType.AC_ONLY_LIMITER && pins.contains(pinKey(other.id, "DC_OUT"))
        else -> false
      }
    }

    val wireStates = HashMap<String, WireRuntimeState>()
    val wireAnalyses = ArrayList<WireAnalysisEntry>(wires.size)

    for (w in wires) {
      val fromComp = compById[w.fromComponentId]
      val toComp = compById[w.toComponentId]
      val fromKey = pinKey(w.fromComponentId, w.fromPinId)
      val toKey = pinKey(w.toComponentId, w.toPinId)
      val root = findRoot(fromKey)
      val ps = pinStates[fromKey] ?: PinRuntimeState(fromKey, 0f, SignalKind.NONE)
      val fromType = fromComp?.type
      val toType = toComp?.type

      val adjWithout = buildWireGraph(excludeWireId = w.id)
      val sideA = reachableInGraph(adjWithout, fromKey)
      val sideB = if (sideA.contains(toKey)) emptySet() else reachableInGraph(adjWithout, toKey)

      val aHasSrc = hasDcSourceInSet(sideA)
      val bHasSrc = hasDcSourceInSet(sideB)
      val aHasGnd = gndBusPins.any { it in sideA }
      val bHasGnd = gndBusPins.any { it in sideB }
      val isWireDeadShort = (aHasSrc && bHasGnd) || (bHasSrc && aHasGnd)

      val isGroundWire = ps.signalKind == SignalKind.GROUND
      val flowReversed = when {
        isGroundWire -> toType != ComponentType.GROUND_BUS && fromType == ComponentType.GROUND_BUS
        fromType in setOf(
          ComponentType.HEADLIGHT,
          ComponentType.AUX_LIGHT,
          ComponentType.TAILLIGHT,
          ComponentType.TURN_SIGNAL_L,
          ComponentType.TURN_SIGNAL_R,
          ComponentType.SIGNAL_INDICATOR_L,
          ComponentType.SIGNAL_INDICATOR_R,
          ComponentType.SIGNAL_INDICATOR,
          ComponentType.DASHBOARD_LIGHT,
          ComponentType.HIGH_BEAM_INDICATOR,
          ComponentType.HORN,
          ComponentType.DUAL_HORN,
          ComponentType.STARTER_MOTOR,
          ComponentType.STARTER_SYSTEM,
          ComponentType.IGNITION_COIL,
          ComponentType.GEAR_INDICATOR,
        ) -> true
        toType in setOf(ComponentType.BATTERY_12V, ComponentType.STATOR_COIL) -> true
        else -> false
      }

      val branchAmps = when {
        isWireDeadShort -> max(65.0f, w.gauge.maxAmps * 2.2f)
        ps.signalKind == SignalKind.GROUND -> {
          val aHasBatNeg = batteryNegPins.any { it in sideA }
          val bHasBatNeg = batteryNegPins.any { it in sideB }
          fun sumGndSide(pins: Set<String>): Float {
            val compRet = pins.sumOf { (groundReturnAmpsByPin[it] ?: 0f).toDouble() }.toFloat()
            val regRet = if (components.any {
                it.type == ComponentType.REGULATOR_RECTIFIER &&
                  it.regulatorType != RegulatorType.AC_ONLY_LIMITER &&
                  pins.contains(pinKey(it.id, "GND"))
              }
            ) netChargingAmps.coerceAtLeast(0f) else 0f
            return compRet + regRet
          }
          when {
            sideB.isEmpty() -> 0f
            aHasBatNeg && !bHasBatNeg -> sumGndSide(sideB)
            bHasBatNeg && !aHasBatNeg -> sumGndSide(sideA)
            else -> {
              val aHasHub = gndBusPins.any { it in sideA }
              val bHasHub = gndBusPins.any { it in sideB }
              when {
                aHasHub && !bHasHub -> sumGndSide(sideB)
                bHasHub && !aHasHub -> sumGndSide(sideA)
                else -> 0f
              }
            }
          }
        }
        ps.signalKind == SignalKind.DC_POWER || ps.signalKind == SignalKind.PULSED_FLASHER -> {
          if (sideB.isEmpty()) {
            0f
          } else {
            val aLoads = sideA.sumOf { (pinLoadAmps[it] ?: 0f).toDouble() }.toFloat()
            val bLoads = sideB.sumOf { (pinLoadAmps[it] ?: 0f).toDouble() }.toFloat()
            when {
              aHasSrc && !bHasSrc -> bLoads
              bHasSrc && !aHasSrc -> aLoads
              aHasSrc && bHasSrc -> {
                val aHasReg = components.any {
                  it.type == ComponentType.REGULATOR_RECTIFIER && sideA.contains(pinKey(it.id, "DC_OUT"))
                }
                val bHasReg = components.any {
                  it.type == ComponentType.REGULATOR_RECTIFIER && sideB.contains(pinKey(it.id, "DC_OUT"))
                }
                when {
                  aHasReg && !bHasReg -> bLoads + netChargingAmps.coerceAtLeast(0f)
                  bHasReg && !aHasReg -> aLoads + netChargingAmps.coerceAtLeast(0f)
                  else -> 0f
                }
              }
              else -> 0f
            }
          }
        }
        ps.signalKind == SignalKind.AC_STATOR -> {
          if (engineRpm <= 50f || sideB.isEmpty()) 0f
          else {
            val aHasStator = components.any {
              it.type == ComponentType.STATOR_COIL && (
                sideA.contains(pinKey(it.id, "AC_OUT")) ||
                  sideA.contains(pinKey(it.id, "AC_2")) ||
                  sideA.contains(pinKey(it.id, "CHARGE"))
                )
            }
            val bHasStator = components.any {
              it.type == ComponentType.STATOR_COIL && (
                sideB.contains(pinKey(it.id, "AC_OUT")) ||
                  sideB.contains(pinKey(it.id, "AC_2")) ||
                  sideB.contains(pinKey(it.id, "CHARGE"))
                )
            }
            when {
              aHasStator && !bHasStator -> sideB.sumOf { (acLoadAmpsByPin[it] ?: 0f).toDouble() }.toFloat()
              bHasStator && !aHasStator -> sideA.sumOf { (acLoadAmpsByPin[it] ?: 0f).toDouble() }.toFloat()
              else -> 0f
            }
          }
        }
        ps.signalKind == SignalKind.HV_CDI_PULSE -> {
          if (engineRpm <= 100f) 0f
          else if (statorPickupRoots.contains(root)) 0.05f
          else if (statorExciterRoots.contains(root)) 0.35f
          else if (cdiFiringRoots.contains(root)) 0.85f
          else 0f
        }
        ps.signalKind == SignalKind.FAULT_SHORT -> 0f
        else -> 0f
      }

      val isEnergized = (ps.signalKind != SignalKind.NONE && (!isGroundWire || branchAmps > 0.01f)) || isWireDeadShort
      val ampacityRatio = (branchAmps / w.gauge.maxAmps).coerceAtLeast(0f)
      val estimatedTempC = 28f + (ampacityRatio * ampacityRatio) * 52f
      val voltageDropV = branchAmps * w.gauge.ohmsPerMeter * 1.2f

      // Detect wire-level structural / polarity / safety faults
      val missingGndComp = listOfNotNull(fromComp, toComp).firstOrNull { comp ->
        val st = compRuntime[comp.id]?.statusText ?: ""
        st.contains("NO GND") || st.contains("NEG OPEN") || st.contains("NO PLUG GND") || regOvervoltageIds.contains(comp.id)
      }
      val blownFuseComp = listOfNotNull(fromComp, toComp).firstOrNull { comp ->
        comp.type == ComponentType.MAIN_FUSE && (comp.fuseBlown || trippedFuseIds.contains(comp.id))
      }
      val floatingStatorShort = listOfNotNull(fromComp, toComp).any { comp ->
        comp.type == ComponentType.STATOR_COIL &&
          (statorFloatingShortIds.contains(comp.id) || statorSingleLegWarnIds.contains(comp.id))
      } && groundRoots.contains(root)

      val isStatorAcLegWire = (fromComp?.type == ComponentType.STATOR_COIL && w.fromPinId in setOf("AC_OUT", "AC_2", "CHARGE")) ||
        (toComp?.type == ComponentType.STATOR_COIL && w.toPinId in setOf("AC_OUT", "AC_2", "CHARGE"))
      val rawAcToDcFault = statorAcRoots.contains(root) && (
        (isStatorAcLegWire && (dcNetVoltages.containsKey(root) || fromType in dcOnlyTargets || toType in dcOnlyTargets)) ||
          (!dcNetVoltages.containsKey(root) && (
            fromType in dcOnlyTargets ||
              toType in dcOnlyTargets ||
              (fromComp?.type == ComponentType.CDI_UNIT && fromComp.cdiMode in setOf(CdiMode.FOUR_PIN_XRM, CdiMode.DC_CDI, CdiMode.TCI_IGNITION)) ||
              (toComp?.type == ComponentType.CDI_UNIT && toComp.cdiMode in setOf(CdiMode.FOUR_PIN_XRM, CdiMode.DC_CDI, CdiMode.TCI_IGNITION))
            ))
        )

      val revMeterFault = listOfNotNull(fromComp, toComp).firstOrNull { comp ->
        (comp.type == ComponentType.VOLTMETER || comp.type == ComponentType.MULTIMETER) &&
          (compRuntime[comp.id]?.meterSecondaryText?.contains("REV") == true)
      }

      val diodeBlockingIssue = listOfNotNull(fromComp, toComp).firstOrNull { comp ->
        comp.type == ComponentType.DIODE && compRuntime[comp.id]?.meterPrimaryText == "BLOCKED"
      }

      val fromTag = "${fromComp?.label ?: w.fromComponentId}:${w.fromPinId}"
      val toTag = "${toComp?.label ?: w.toComponentId}:${w.toPinId}"

      val status: WireHealthStatus
      val recGauge: WireGauge?
      val analysisTitle: String
      val analysisDetail: String

      when {
        isWireDeadShort -> {
          status = WireHealthStatus.SHORT_CIRCUIT
          recGauge = null
          analysisTitle = "DEAD SHORT TO GROUND"
          analysisDetail = "$fromTag <-> $toTag forms a direct +12V-to-ground short (${"%.0f".format(branchAmps)}A). Disconnect the ground short or add a protective load/fuse."
        }
        ps.signalKind == SignalKind.FAULT_SHORT -> {
          status = WireHealthStatus.WIRING_ISSUE
          recGauge = null
          analysisTitle = "Rail Collapsed by Short Circuit"
          analysisDetail = "Another wire connected to this power bus is shorted directly to Chassis Ground, pulling voltage to 0V."
        }
        floatingStatorShort -> {
          status = WireHealthStatus.WIRING_ISSUE
          recGauge = null
          analysisTitle = "Floating Stator Shorted to GND"
          analysisDetail = "Full-wave AC stator legs (AC1 / AC2) must never touch Chassis Ground. Route both legs straight to Regulator AC_IN & SENSE."
        }
        rawAcToDcFault -> {
          status = WireHealthStatus.WIRING_ISSUE
          recGauge = null
          analysisTitle = "Raw Stator AC on DC Part"
          analysisDetail = "Unrectified AC from Stator is feeding a DC component ($fromTag -> $toTag). Route stator AC through a Regulator/Rectifier first."
        }
        blownFuseComp != null -> {
          status = WireHealthStatus.WIRING_ISSUE
          recGauge = null
          analysisTitle = "Open Circuit — ${blownFuseComp.label} Blown"
          analysisDetail = "${blownFuseComp.label} (${blownFuseComp.fuseRatingAmps}A) tripped due to overload or short. Fix the downstream fault and tap Replace."
        }
        missingGndComp != null -> {
          status = WireHealthStatus.WIRING_ISSUE
          recGauge = null
          analysisTitle = "Missing Ground on ${missingGndComp.label}"
          analysisDetail = "${missingGndComp.label} has no Chassis Ground return path, leaving this branch open or causing regulator overvoltage."
        }
        revMeterFault != null -> {
          status = WireHealthStatus.WIRING_ISSUE
          recGauge = null
          analysisTitle = "Reverse Meter Polarity"
          analysisDetail = "${revMeterFault.label} reads negative voltage because + and - leads are swapped."
        }
        ampacityRatio > 1.20f -> {
          val rec = WireGauge.recommendedForAmps(branchAmps)
          status = WireHealthStatus.OVERLOAD_CRITICAL
          recGauge = rec
          analysisTitle = "OVERLOADED ${"%.1f".format(branchAmps)}A on ${w.gauge.shortLabel}"
          analysisDetail = "Carrying ${(ampacityRatio * 100).toInt()}% of ${w.gauge.maxAmps.toInt()}A limit (~${estimatedTempC.toInt()}°C, -${"%.2f".format(voltageDropV)}V drop). Risk of melted insulation! Upgrade to ${rec.displayName}."
        }
        ampacityRatio >= 0.85f -> {
          val rec = WireGauge.recommendedForAmps(branchAmps * 1.15f)
          status = WireHealthStatus.RUNNING_HOT
          recGauge = if (rec != w.gauge) rec else null
          analysisTitle = "RUNNING HOT (~${estimatedTempC.toInt()}°C)"
          analysisDetail = "Drawing ${"%.1f".format(branchAmps)}A on ${w.gauge.shortLabel} (${(ampacityRatio * 100).toInt()}% of ${w.gauge.maxAmps.toInt()}A rated). Consider upgrading to ${rec.displayName} for cooler margin."
        }
        voltageDropV > 0.65f && branchAmps > 1.0f -> {
          val rec = WireGauge.recommendedForAmps(branchAmps * 1.35f)
          status = WireHealthStatus.WIRING_ISSUE
          recGauge = if (rec != w.gauge) rec else null
          analysisTitle = "High Voltage Drop (-${"%.2f".format(voltageDropV)}V)"
          analysisDetail = "${w.gauge.shortLabel} resistance drops ${"%.2f".format(voltageDropV)}V at ${"%.1f".format(branchAmps)}A. Upsize to ${rec.displayName} for brighter lights or stronger cranking."
        }
        diodeBlockingIssue != null && branchAmps < 0.01f -> {
          status = WireHealthStatus.WARM
          recGauge = null
          analysisTitle = "Reverse-Blocked by ${diodeBlockingIssue.label}"
          analysisDetail = "${diodeBlockingIssue.label} is reverse-biased, blocking backfeed across this path (normal if isolating turn indicator feeds)."
        }
        ampacityRatio >= 0.55f -> {
          status = WireHealthStatus.WARM
          recGauge = null
          analysisTitle = "Warm Load (${"%.1f".format(branchAmps)}A • ${estimatedTempC.toInt()}°C)"
          analysisDetail = "${w.gauge.shortLabel} (${w.gauge.maxAmps.toInt()}A max) is operating safely at ${(ampacityRatio * 100).toInt()}% capacity with -${"%.2f".format(voltageDropV)}V drop."
        }
        isEnergized -> {
          status = WireHealthStatus.OK
          recGauge = null
          analysisTitle = "Healthy (${"%.1f".format(branchAmps)}A • ${estimatedTempC.toInt()}°C)"
          analysisDetail = "${w.gauge.shortLabel} (${w.gauge.mm2}mm²) running cool with -${"%.2f".format(voltageDropV)}V drop."
        }
        else -> {
          status = WireHealthStatus.IDLE
          recGauge = null
          analysisTitle = "Standby (0.0A)"
          analysisDetail = "${w.gauge.shortLabel} (${w.gauge.maxAmps.toInt()}A max) — no active current right now."
        }
      }

      val runtime = WireRuntimeState(
        wireId = w.id,
        energized = isEnergized,
        currentAmps = branchAmps,
        voltage = ps.voltage,
        signalKind = ps.signalKind,
        flowReversed = flowReversed,
        isFaultShort = isWireDeadShort || ps.signalKind == SignalKind.FAULT_SHORT,
        gauge = w.gauge,
        maxAmpacityAmps = w.gauge.maxAmps,
        ampacityRatio = ampacityRatio,
        estimatedTempC = estimatedTempC,
        voltageDropV = voltageDropV,
        healthStatus = status,
        recommendedGauge = recGauge,
        analysisTitle = analysisTitle,
        analysisDetail = analysisDetail,
      )
      wireStates[w.id] = runtime
      wireAnalyses.add(
        WireAnalysisEntry(
          wire = w,
          fromLabel = fromTag,
          toLabel = toTag,
          runtime = runtime,
        )
      )
    }

    val hotCount = wireAnalyses.count {
      it.runtime.healthStatus == WireHealthStatus.OVERLOAD_CRITICAL ||
        it.runtime.healthStatus == WireHealthStatus.RUNNING_HOT
    }
    if (hotCount > 0) {
      val worst = wireAnalyses.maxByOrNull { it.runtime.ampacityRatio }
      if (worst != null) {
        diagnostics.add(
          DiagnosticMessage(
            severity = if (worst.runtime.healthStatus == WireHealthStatus.OVERLOAD_CRITICAL) {
              DiagnosticSeverity.FAULT
            } else {
              DiagnosticSeverity.WARNING
            },
            title = if (hotCount == 1) "Hot Wire: ${worst.wire.gauge.shortLabel}" else "$hotCount Wires Running Hot",
            detail = "${worst.fromLabel} -> ${worst.toLabel} carrying ${"%.1f".format(worst.runtime.currentAmps)}A (${"%.0f".format(worst.runtime.estimatedTempC)}°C). Tap Analysis to upsize.",
          )
        )
      }
    }

    val sortedWireAnalyses = wireAnalyses.sortedWith(
      compareBy<WireAnalysisEntry>(
        {
          when (it.runtime.healthStatus) {
            WireHealthStatus.SHORT_CIRCUIT -> 0
            WireHealthStatus.OVERLOAD_CRITICAL -> 1
            WireHealthStatus.WIRING_ISSUE -> 2
            WireHealthStatus.RUNNING_HOT -> 3
            WireHealthStatus.WARM -> 4
            WireHealthStatus.OK -> 5
            WireHealthStatus.IDLE -> 6
          }
        },
        { -it.runtime.ampacityRatio },
        { -it.runtime.currentAmps },
      )
    )

    val (waveLabel, samples) = buildOscilloscopeWaveform(
      selectedWireId = selectedWireId,
      selectedComponentId = selectedComponentId,
      wires = wires,
      wireStates = wireStates,
      compById = compById,
      compRuntime = compRuntime,
      engineRpm = engineRpm,
      simTimeSec = simTimeSec,
      flasherPhaseOn = anyFlasherPhaseOn,
      statorAcVoltage = statorAcVoltage,
      systemBusVoltage = systemBusVoltage,
    )

    return SimulationSnapshot(
      simTimeSec = simTimeSec,
      engineRpm = engineRpm,
      isCranking = isCranking,
      isSparkFiring = sparkFiringAnywhere,
      flasherPhaseOn = anyFlasherPhaseOn,
      batteryVoltage = netBatteryVoltage,
      systemBusVoltage = systemBusVoltage,
      totalLoadAmps = totalDcLoadAmps,
      chargingAmps = netChargingAmps,
      statorAcVoltage = statorAcVoltage,
      pinStates = pinStates,
      wireStates = wireStates,
      wireAnalyses = sortedWireAnalyses,
      componentStates = compRuntime,
      diagnostics = diagnostics,
      trippedFuseIds = trippedFuseIds,
      fuseTripDetails = fuseTripDetails,
      nextTimerTrackers = nextTimerTrackers,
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
      val label = "${wire.wireColor.shortCode} ${wire.gauge.shortLabel} • ${"%.1f".format(wireState.voltage)}V • ${"%.1f".format(wireState.currentAmps)}A • ${"%.0f".format(wireState.estimatedTempC)}°C"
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
          ComponentType.TACHOMETER -> {
            if (cs.tachRpm > 50f) {
              val period = (60f / cs.tachRpm.coerceAtLeast(300f)).coerceIn(0.05f, 0.4f)
              val phase = (t % period) / period
              if (phase < 0.15f) 0.92f else 0.0f
            } else 0f
          }
          ComponentType.FLASHER_RELAY,
          ComponentType.TURN_SIGNAL_L,
          ComponentType.TURN_SIGNAL_R,
          ComponentType.SIGNAL_INDICATOR_L,
          ComponentType.SIGNAL_INDICATOR_R,
          ComponentType.SIGNAL_INDICATOR -> {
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
