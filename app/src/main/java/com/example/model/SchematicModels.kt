package com.example.model

import com.squareup.moshi.JsonClass

enum class ComponentCategory(val title: String) {
  POWER_CHARGING("Power & Fuses"),
  IGNITION("Ignition & Starting"),
  SWITCHES_CONTROLS("Relays, Buttons & Switches"),
  LIGHTING_LOADS("Lights & Loads"),
  WIRING_BUS("Ground & Splices"),
  METERS_TEST("Meters & Instruments"),
  MISC("Misc (Timers, Diode & Gearbox)"),
}

enum class ComponentType(
  val displayName: String,
  val shortTag: String,
  val category: ComponentCategory,
  val widthDp: Float = 148f,
  val heightDp: Float = 104f,
) {
  BATTERY_12V("12V Battery", "12V BATT", ComponentCategory.POWER_CHARGING, 142f, 98f),
  MAIN_FUSE("Blade Fuse", "FUSE", ComponentCategory.POWER_CHARGING, 136f, 82f),
  STATOR_COIL("Stator & Pickup", "STATOR", ComponentCategory.POWER_CHARGING, 168f, 146f),
  REGULATOR_RECTIFIER("Regulator / Rectifier", "REG/REC", ComponentCategory.POWER_CHARGING, 156f, 112f),

  CDI_UNIT("CDI Ignition Box", "CDI", ComponentCategory.IGNITION, 168f, 140f),
  IGNITION_COIL("HT Coil & Spark Plug", "HT COIL", ComponentCategory.IGNITION, 156f, 106f),
  STARTER_MOTOR("Starter Motor", "MTR", ComponentCategory.IGNITION, 144f, 96f),
  STARTER_SYSTEM("Starter + Solenoid", "STARTER", ComponentCategory.IGNITION, 156f, 110f),

  RELAY_4PIN("12V 4-Pin Relay", "RELAY 4P", ComponentCategory.SWITCHES_CONTROLS, 154f, 118f),
  RELAY_5PIN("12V 5-Pin SPDT Relay", "RELAY 5P", ComponentCategory.SWITCHES_CONTROLS, 158f, 126f),
  STARTER_RELAY("Starter Relay / Solenoid", "START RLY", ComponentCategory.SWITCHES_CONTROLS, 156f, 118f),
  PUSH_BUTTON("Push Button Switch", "BTN", ComponentCategory.SWITCHES_CONTROLS, 136f, 86f),
  TOGGLE_SWITCH("SPST Toggle Switch", "SW", ComponentCategory.SWITCHES_CONTROLS, 136f, 86f),
  IGNITION_SWITCH("Key Ignition Switch", "KEY SW", ComponentCategory.SWITCHES_CONTROLS, 156f, 114f),
  KILL_SWITCH("Engine Kill Switch", "KILL SW", ComponentCategory.SWITCHES_CONTROLS, 140f, 88f),
  FLASHER_RELAY("2-Pin Flasher Relay", "FLASHER 2P", ComponentCategory.SWITCHES_CONTROLS, 146f, 92f),
  SIGNAL_SWITCH("Turn Signal Switch", "SIG SW", ComponentCategory.SWITCHES_CONTROLS, 148f, 102f),
  HAZARD_SWITCH("Hazard 4-Way Switch", "HAZARD", ComponentCategory.SWITCHES_CONTROLS, 148f, 102f),
  HEADLIGHT_SWITCH("Headlight Hi/Lo Sw", "BEAM SW", ComponentCategory.SWITCHES_CONTROLS, 148f, 102f),
  BRAKE_SWITCH("Brake Light Switch", "BRAKE SW", ComponentCategory.SWITCHES_CONTROLS, 140f, 86f),

  HEADLIGHT("Headlight 35W", "HEADLIGHT", ComponentCategory.LIGHTING_LOADS, 152f, 108f),
  AUX_LIGHT("Aux Lights (Hi/Lo)", "AUX HI/LO", ComponentCategory.LIGHTING_LOADS, 156f, 110f),
  TAILLIGHT("Tail / Brake Light", "TAILLIGHT", ComponentCategory.LIGHTING_LOADS, 150f, 106f),
  TURN_SIGNAL_L("Left Turn Signal", "SIG L", ComponentCategory.LIGHTING_LOADS, 136f, 88f),
  TURN_SIGNAL_R("Right Turn Signal", "SIG R", ComponentCategory.LIGHTING_LOADS, 136f, 88f),
  SIGNAL_INDICATOR_L("Left Signal Indicator", "IND L", ComponentCategory.LIGHTING_LOADS, 140f, 92f),
  SIGNAL_INDICATOR_R("Right Signal Indicator", "IND R", ComponentCategory.LIGHTING_LOADS, 140f, 92f),
  SIGNAL_INDICATOR("Dual Signal Indicator", "SIG IND", ComponentCategory.LIGHTING_LOADS, 148f, 96f),
  DASHBOARD_LIGHT("Dashboard Light", "DASH LT", ComponentCategory.LIGHTING_LOADS, 148f, 98f),
  HIGH_BEAM_INDICATOR("Hi Beam Indicator", "HI IND", ComponentCategory.LIGHTING_LOADS, 148f, 94f),
  HORN("12V Horn", "HORN", ComponentCategory.LIGHTING_LOADS, 138f, 92f),
  DUAL_HORN("Dual Horn (Hi/Lo)", "DUAL HORN", ComponentCategory.LIGHTING_LOADS, 152f, 108f),

  GROUND_BUS("Chassis Ground", "GND 0V", ComponentCategory.WIRING_BUS, 112f, 76f),
  JUNCTION_NODE("4-Way Splice Bus", "SPLICE", ComponentCategory.WIRING_BUS, 118f, 90f),
  TERMINAL_BLOCK("Terminal Block (1–10)", "TERM 1-10", ComponentCategory.WIRING_BUS, 124f, 48f),

  VOLTMETER("Digital Voltmeter", "VOLTMETER", ComponentCategory.METERS_TEST, 154f, 108f),
  VOLT_AMMETER("Voltmeter + Ammeter", "V/A METER", ComponentCategory.METERS_TEST, 172f, 124f),
  MULTIMETER("Digital Multimeter", "MULTIMETER", ComponentCategory.METERS_TEST, 182f, 146f),
  TACHOMETER("Tachometer (RPM)", "TACH", ComponentCategory.METERS_TEST, 166f, 132f),

  DIODE("Blocking Diode (3A)", "DIODE", ComponentCategory.MISC, 144f, 86f),
  NE555_DELAY_OFF("NE555 Delay-Off Timer", "555 OFF", ComponentCategory.MISC, 158f, 114f),
  NE555_DELAY_ON("NE555 Delay-On Timer", "555 ON", ComponentCategory.MISC, 158f, 114f),
  MONOSTABLE_TIMER("Monostable Timer Delay", "MONO 555", ComponentCategory.MISC, 162f, 114f),
  TRANSMISSION_GEARBOX("Transmission Gearbox", "GEARBOX", ComponentCategory.MISC, 184f, 176f),
  GEAR_INDICATOR("Gear Indicator Display", "GEAR IND", ComponentCategory.MISC, 180f, 176f),
  GEAR_UP_DOWN_SWITCH("Gear Up / Down Switch", "UP/DN SW", ComponentCategory.MISC, 152f, 108f),
}

enum class PinSide {
  LEFT,
  RIGHT,
  TOP,
  BOTTOM,
}

enum class WireColor(
  val displayName: String,
  val shortCode: String,
  val hex: Long,
  val stripeHex: Long? = null,
) {
  RED("Red (+12V)", "RED", 0xFFEF4444),
  BLACK("Black (Switched)", "BLK", 0xFF64748B),
  GREEN("Green (Ground)", "GRN", 0xFF10B981),
  YELLOW("Yellow (AC/Start)", "YEL", 0xFFFACC15),
  WHITE("White (Lo Beam)", "WHT", 0xFFE2E8F0),
  BLACK_RED("Blk/Red (Exciter)", "B/R", 0xFFDC2626, 0xFF334155),
  BLUE_YELLOW("Blu/Yel (Pickup)", "BL/Y", 0xFF38BDF8, 0xFFFACC15),
  BLACK_WHITE("Blk/Wht (Kill)", "B/W", 0xFF94A3B8, 0xFFF8FAFC),
  BLACK_YELLOW("Blk/Yel (Coil)", "B/Y", 0xFFEAB308, 0xFF1E293B),
  ORANGE("Orange (Left Sig)", "ORG", 0xFFF97316),
  LIGHT_BLUE("Lt Blue (Right Sig)", "LBL", 0xFF22D3EE),
  BLUE("Blue (High Beam)", "BLU", 0xFF3B82F6),
  BROWN("Brown (Tail/Acc)", "BRN", 0xFFB45309),
  GREEN_YELLOW("Grn/Yel (Brake)", "G/Y", 0xFF84CC16, 0xFFFACC15),
  GREY("Grey (Flasher)", "GRY", 0xFF9CA3AF),
  PINK("Pink (Stator/Horn)", "PNK", 0xFFF472B6),
  PURPLE("Purple (Aux/Tach)", "PRP", 0xFFA855F7),
  RED_WHITE("Red/Wht (Main Sw)", "R/W", 0xFFEF4444, 0xFFF8FAFC),
  YELLOW_RED("Yel/Red (Start)", "Y/R", 0xFFFACC15, 0xFFEF4444),
  WHITE_BLUE("Wht/Blu (Charge)", "W/BL", 0xFFE2E8F0, 0xFF3B82F6),
  ORANGE_WHITE("Org/Wht (Sig/Ign)", "O/W", 0xFFF97316, 0xFFF8FAFC),
}

enum class WireGauge(
  val displayName: String,
  val shortLabel: String,
  val mm2: Float,
  val maxAmps: Float,
  val ohmsPerMeter: Float,
  val strokeScale: Float,
) {
  AWG_20("20 AWG (0.5mm²)", "20 AWG", 0.50f, 5.0f, 0.0360f, 0.78f),
  AWG_18("18 AWG (0.85mm²)", "18 AWG", 0.85f, 9.0f, 0.0220f, 1.00f),
  AWG_16("16 AWG (1.25mm²)", "16 AWG", 1.25f, 15.0f, 0.0150f, 1.18f),
  AWG_14("14 AWG (2.0mm²)", "14 AWG", 2.00f, 22.0f, 0.0095f, 1.38f),
  AWG_12("12 AWG (3.5mm²)", "12 AWG", 3.50f, 32.0f, 0.0058f, 1.60f),
  AWG_8("8 AWG (8.0mm²)", "8 AWG", 8.00f, 65.0f, 0.0022f, 1.95f);

  companion object {
    fun recommendedForAmps(amps: Float): WireGauge = when {
      amps <= 4.0f -> AWG_20
      amps <= 7.5f -> AWG_18
      amps <= 12.5f -> AWG_16
      amps <= 18.5f -> AWG_14
      amps <= 28.0f -> AWG_12
      else -> AWG_8
    }
  }
}

data class PinDefinition(
  val id: String,
  val label: String,
  val side: PinSide,
  val offsetFraction: Float,
  val recommendedColor: WireColor,
)

enum class CdiMode(val label: String, val shortLabel: String) {
  FOUR_PIN_LIFAN("4-Pin Lifan CDI (AC)", "4P LIFAN"),
  FOUR_PIN_XRM("4-Pin XRM CDI (DC)", "4P XRM"),
  AC_CDI("5-Pin CDI (AC)", "5P CDI"),
  SIX_PIN_AC("6-Pin AC CDI", "6P AC"),
  DC_CDI("6-Pin DC CDI", "6P DC"),
  RACING_AC_CDI("Racing AC-CDI", "RACE AC"),
  TCI_IGNITION("TCI Inductive", "TCI 12V"),
}

enum class StatorType(val label: String, val shortLabel: String) {
  FOUR_WIRE_HALF_WAVE("4-Wire Half-Wave (AC-CDI)", "4W HALF"),
  FIVE_WIRE_HALF_WAVE("5-Wire Half-Wave (Yel+Wht+CDI)", "5W HALF"),
  FOUR_WIRE_FULL_WAVE("4-Wire Full-Wave (Floating DC)", "4W FULL"),
  FIVE_WIRE_FULL_WAVE("5-Wire Full-Wave (Floating+CDI)", "5W FULL"),
}

enum class RegulatorType(
  val label: String,
  val shortLabel: String,
  val pinCount: Int = 4,
  val isFullWave: Boolean = false,
) {
  HALF_WAVE_AC("4-Pin Half-Wave", "4P HALF", pinCount = 4, isFullWave = false),
  FULL_WAVE_SHUNT("4-Pin Full-Wave", "4P FULL", pinCount = 4, isFullWave = true),
  HALF_WAVE_5PIN("5-Pin Half-Wave", "5P HALF", pinCount = 5, isFullWave = false),
  FULL_WAVE_5PIN("5-Pin Full-Wave", "5P FULL", pinCount = 5, isFullWave = true),
  MOSFET_SERIES("MOSFET Series", "MOSFET", pinCount = 4, isFullWave = true),
  AC_ONLY_LIMITER("AC Limiter (No DC)", "AC-LIM", pinCount = 4, isFullWave = false),
}

enum class LightTechnology(val label: String) {
  BULB("Bulb"),
  LED("LED"),
}

enum class FlasherType(val label: String, val shortLabel: String) {
  THERMAL_2PIN("Thermal (Bulb)", "THERMAL"),
  LED_ELECTRONIC("Electronic (LED)", "LED RLY"),
}

enum class IgnitionKeyState(val label: String) {
  OFF("OFF"),
  ON("ON"),
}

enum class SignalSwitchState(val label: String) {
  OFF("OFF"),
  LEFT("L"),
  RIGHT("R"),
}

enum class BeamSwitchState(val label: String) {
  OFF("OFF"),
  LOW("LO"),
  HIGH("HI"),
}

enum class GearboxMaxMode(val label: String, val shortLabel: String, val maxGear: Int) {
  FOUR_SPEED("4th Gear On (N–4)", "4th Gear", 4),
  FIVE_SPEED("5th Gear Only (N–5)", "5th Gear", 5),
  SIX_SPEED("6th Gear (N–6)", "6th Gear", 6),
}

enum class GearShiftPress {
  NONE,
  UP,
  DOWN,
}

enum class MultimeterMode(val shortLabel: String, val unitLabel: String, val displayName: String) {
  DC_VOLTS("DC V", "V⎓", "DC Voltage"),
  AC_VOLTS("AC V", "V~", "AC Voltage"),
  DC_AMPS("DC A", "A⎓", "DC Amps"),
  RESISTANCE("Ω", "Ω", "Resistance"),
  CONTINUITY("CONT", "BEEP", "Continuity"),
  DIODE("DIODE", "VF", "Diode Drop"),
  FREQUENCY("Hz", "Hz", "Frequency / RPM"),
}

enum class LightWattageSlot {
  SINGLE,
  LOW_BEAM,
  HIGH_BEAM,
  TAIL,
  BRAKE,
}

@JsonClass(generateAdapter = true)
data class PlacedComponent(
  val id: String,
  val type: ComponentType,
  val label: String = type.displayName,
  val x: Float,
  val y: Float,
  val keyState: IgnitionKeyState = IgnitionKeyState.ON,
  val killSwitchRun: Boolean = true,
  val signalSwitchState: SignalSwitchState = SignalSwitchState.OFF,
  val beamSwitchState: BeamSwitchState = BeamSwitchState.LOW,
  val brakePressed: Boolean = false,
  val hornPressed: Boolean = false,
  val starterPressed: Boolean = false,
  val buttonPressed: Boolean = false,
  val buttonLatching: Boolean = false,
  val switchClosed: Boolean = false,
  val hazardOn: Boolean = false,
  val cdiMode: CdiMode = CdiMode.AC_CDI,
  val statorType: StatorType = StatorType.FOUR_WIRE_HALF_WAVE,
  val regulatorType: RegulatorType = RegulatorType.FULL_WAVE_SHUNT,
  val lightTech: LightTechnology = LightTechnology.BULB,
  val customWattage: Int? = null,
  val customLowWattage: Int? = null,
  val customHighWattage: Int? = null,
  val customTailWattage: Int? = null,
  val customBrakeWattage: Int? = null,
  val flasherType: FlasherType = FlasherType.LED_ELECTRONIC,
  val timerDelaySec: Float = 3.0f,
  val currentGear: Int = 0,
  val gearboxMaxMode: GearboxMaxMode = GearboxMaxMode.FIVE_SPEED,
  val gearShiftPress: GearShiftPress = GearShiftPress.NONE,
  val multimeterMode: MultimeterMode = MultimeterMode.DC_VOLTS,
  val fuseRatingAmps: Int = 15,
  val fuseBlown: Boolean = false,
  val batteryChargePct: Float = 92f,
  val groupId: String? = null,
  val groupName: String? = null,
  val iconScale: Float = 1.0f,
  val terminalCount: Int = 4,
  val rotatedVertical: Boolean = false,
  val customMarking: String = "",
) {
  fun effectiveTerminalCount(): Int = terminalCount.coerceIn(1, 10)

  fun effectiveScale(): Float = iconScale.coerceIn(0.6f, 2.0f)

  private fun baseWidthDp(): Float = if (type == ComponentType.TERMINAL_BLOCK) {
    (48f + effectiveTerminalCount() * 19f).coerceAtLeast(76f)
  } else {
    type.widthDp
  }

  private fun baseHeightDp(): Float = if (type == ComponentType.TERMINAL_BLOCK) {
    48f
  } else {
    type.heightDp
  }

  fun scaledWidthDp(): Float = (if (rotatedVertical) baseHeightDp() else baseWidthDp()) * effectiveScale()

  fun scaledHeightDp(): Float = (if (rotatedVertical) baseWidthDp() else baseHeightDp()) * effectiveScale()

  fun effectiveWattage(): Int = customWattage ?: LightWattageCatalog.defaultWattage(type, lightTech)

  fun effectiveLowWattage(): Int =
    customLowWattage
      ?: customWattage?.let {
        val ratio = if (type == ComponentType.AUX_LIGHT) 0.6f else 0.85f
        kotlin.math.round(it * ratio).toInt().coerceAtLeast(1)
      }
      ?: LightWattageCatalog.defaultLowWattage(type, lightTech)

  fun effectiveHighWattage(): Int =
    customHighWattage ?: customWattage ?: LightWattageCatalog.defaultHighWattage(type, lightTech)

  fun effectiveTailWattage(): Int =
    customTailWattage
      ?: customWattage?.let { kotlin.math.round(it * 0.25f).toInt().coerceAtLeast(1) }
      ?: LightWattageCatalog.defaultTailWattage(lightTech)

  fun effectiveBrakeWattage(): Int =
    customBrakeWattage ?: customWattage ?: LightWattageCatalog.defaultBrakeWattage(lightTech)
}

object LightWattageCatalog {
  fun defaultWattage(type: ComponentType, tech: LightTechnology): Int = when (type) {
    ComponentType.HEADLIGHT -> if (tech == LightTechnology.LED) 25 else 35
    ComponentType.AUX_LIGHT -> if (tech == LightTechnology.LED) 25 else 45
    ComponentType.TAILLIGHT -> if (tech == LightTechnology.LED) 5 else 21
    ComponentType.TURN_SIGNAL_L, ComponentType.TURN_SIGNAL_R -> if (tech == LightTechnology.LED) 2 else 10
    ComponentType.SIGNAL_INDICATOR_L,
    ComponentType.SIGNAL_INDICATOR_R,
    ComponentType.SIGNAL_INDICATOR,
    ComponentType.DASHBOARD_LIGHT,
    ComponentType.HIGH_BEAM_INDICATOR -> if (tech == LightTechnology.LED) 2 else 3
    else -> 12
  }

  fun defaultLowWattage(type: ComponentType, tech: LightTechnology): Int = when (type) {
    ComponentType.HEADLIGHT -> if (tech == LightTechnology.LED) 18 else 35
    ComponentType.AUX_LIGHT -> if (tech == LightTechnology.LED) 15 else 27
    else -> defaultWattage(type, tech)
  }

  fun defaultHighWattage(type: ComponentType, tech: LightTechnology): Int = when (type) {
    ComponentType.HEADLIGHT -> if (tech == LightTechnology.LED) 25 else 35
    ComponentType.AUX_LIGHT -> if (tech == LightTechnology.LED) 25 else 45
    else -> defaultWattage(type, tech)
  }

  fun defaultTailWattage(tech: LightTechnology): Int = if (tech == LightTechnology.LED) 2 else 5

  fun defaultBrakeWattage(tech: LightTechnology): Int = if (tech == LightTechnology.LED) 5 else 21
}

@JsonClass(generateAdapter = true)
data class WirePoint(
  val x: Float,
  val y: Float,
)

fun simplifyOrthogonalPoints(pts: List<WirePoint>): List<WirePoint> {
  if (pts.size <= 2) return pts
  val deduped = mutableListOf(pts.first())
  for (i in 1 until pts.size - 1) {
    val prev = deduped.last()
    val cur = pts[i]
    if (kotlin.math.abs(cur.x - prev.x) > 0.05f || kotlin.math.abs(cur.y - prev.y) > 0.05f) {
      deduped.add(cur)
    }
  }
  val lastPt = pts.last()
  if (deduped.size == 1 ||
    kotlin.math.abs(lastPt.x - deduped.last().x) > 0.05f ||
    kotlin.math.abs(lastPt.y - deduped.last().y) > 0.05f
  ) {
    deduped.add(lastPt)
  } else if (deduped.size >= 2) {
    deduped[deduped.lastIndex] = lastPt
  }
  if (deduped.size <= 2) return deduped

  val cleaned = deduped.toMutableList()
  var changed = true
  while (changed && cleaned.size >= 3) {
    changed = false
    var i = 1
    while (i < cleaned.size - 1) {
      val p = cleaned[i - 1]
      val c = cleaned[i]
      val n = cleaned[i + 1]
      val sameX = kotlin.math.abs(p.x - c.x) <= 0.05f && kotlin.math.abs(c.x - n.x) <= 0.05f
      val sameY = kotlin.math.abs(p.y - c.y) <= 0.05f && kotlin.math.abs(c.y - n.y) <= 0.05f
      if (sameX || sameY) {
        cleaned.removeAt(i)
        changed = true
      } else {
        i++
      }
    }
  }
  return cleaned
}

fun orthogonalizeAnchors(anchors: List<WirePoint>, startHorizontal: Boolean = true): List<WirePoint> {
  if (anchors.size < 2) return anchors
  val out = mutableListOf(anchors.first())
  var nextH = startHorizontal
  for (i in 1 until anchors.size) {
    val a = out.last()
    val b = anchors[i]
    val dx = kotlin.math.abs(b.x - a.x)
    val dy = kotlin.math.abs(b.y - a.y)
    val isLast = i == anchors.lastIndex
    when {
      dx <= 0.5f && dy <= 0.5f -> {
        if (isLast && out.size >= 2) {
          out[out.lastIndex] = b
        }
      }
      dx <= 0.5f -> {
        if (isLast) {
          if (dx > 0.02f) out.add(WirePoint(a.x, b.y))
          out.add(b)
        } else {
          out.add(WirePoint(a.x, b.y))
        }
        nextH = true
      }
      dy <= 0.5f -> {
        if (isLast) {
          if (dy > 0.02f) out.add(WirePoint(b.x, a.y))
          out.add(b)
        } else {
          out.add(WirePoint(b.x, a.y))
        }
        nextH = false
      }
      nextH -> {
        out.add(WirePoint(b.x, a.y))
        out.add(b)
        nextH = true
      }
      else -> {
        out.add(WirePoint(a.x, b.y))
        out.add(b)
        nextH = false
      }
    }
  }
  return simplifyOrthogonalPoints(out)
}

fun computeHorizontalWireCrossings(
  wireIndex: Int,
  allPolylines: List<List<WirePoint>>,
): Map<Int, List<Float>> {
  val pts = allPolylines.getOrNull(wireIndex) ?: return emptyMap()
  if (pts.size < 2) return emptyMap()
  val result = mutableMapOf<Int, List<Float>>()
  val endpointMargin = 9f
  for (segIdx in 0 until pts.size - 1) {
    val a = pts[segIdx]
    val b = pts[segIdx + 1]
    if (kotlin.math.abs(a.y - b.y) > 0.5f) continue
    val minX = kotlin.math.min(a.x, b.x)
    val maxX = kotlin.math.max(a.x, b.x)
    if (maxX - minX < endpointMargin * 2f) continue
    val hy = (a.y + b.y) * 0.5f
    val crossings = mutableListOf<Float>()
    for (otherIdx in allPolylines.indices) {
      if (otherIdx == wireIndex) continue
      val opts = allPolylines[otherIdx]
      for (j in 0 until opts.size - 1) {
        val va = opts[j]
        val vb = opts[j + 1]
        if (kotlin.math.abs(va.x - vb.x) > 0.5f) continue
        val vx = (va.x + vb.x) * 0.5f
        val minY = kotlin.math.min(va.y, vb.y)
        val maxY = kotlin.math.max(va.y, vb.y)
        if (vx > minX + endpointMargin &&
          vx < maxX - endpointMargin &&
          hy > minY + endpointMargin &&
          hy < maxY - endpointMargin
        ) {
          crossings.add(vx)
        }
      }
    }
    if (crossings.isNotEmpty()) {
      val deduped = mutableListOf<Float>()
      for (cx in crossings.sorted()) {
        if (deduped.isEmpty() || kotlin.math.abs(cx - deduped.last()) > 2f) {
          deduped.add(cx)
        }
      }
      result[segIdx] = deduped
    }
  }
  return result
}

private data class PlacedOrthoSegment(
  val isHorizontal: Boolean,
  val perp: Float,
  val minAlong: Float,
  val maxAlong: Float,
)

private data class ComponentObstacleBox(
  val id: String,
  val left: Float,
  val top: Float,
  val right: Float,
  val bottom: Float,
)

private fun buildObstacleBoxes(compMap: Map<String, PlacedComponent>): List<ComponentObstacleBox> =
  compMap.values.map { c ->
    ComponentObstacleBox(
      id = c.id,
      left = c.x,
      top = c.y,
      right = c.x + c.scaledWidthDp(),
      bottom = c.y + c.scaledHeightDp(),
    )
  }

private fun segmentHitsBox(
  isHorizontal: Boolean,
  perp: Float,
  alongA: Float,
  alongB: Float,
  box: ComponentObstacleBox,
  pad: Float = 1.5f,
): Boolean {
  val minA = kotlin.math.min(alongA, alongB)
  val maxA = kotlin.math.max(alongA, alongB)
  if (maxA - minA <= 0.5f) return false
  return if (isHorizontal) {
    perp > box.top + pad &&
      perp < box.bottom - pad &&
      maxA > box.left + pad &&
      minA < box.right - pad
  } else {
    perp > box.left + pad &&
      perp < box.right - pad &&
      maxA > box.top + pad &&
      minA < box.bottom - pad
  }
}

private fun segmentHitsAnyBox(
  isHorizontal: Boolean,
  perp: Float,
  alongA: Float,
  alongB: Float,
  obstacles: List<ComponentObstacleBox>,
  pad: Float = 1.5f,
): Boolean {
  for (box in obstacles) {
    if (segmentHitsBox(isHorizontal, perp, alongA, alongB, box, pad)) return true
  }
  return false
}

private fun findFirstBlockingBox(
  isHorizontal: Boolean,
  perp: Float,
  alongA: Float,
  alongB: Float,
  obstacles: List<ComponentObstacleBox>,
): ComponentObstacleBox? {
  var best: ComponentObstacleBox? = null
  var bestDist = Float.MAX_VALUE
  for (box in obstacles) {
    if (!segmentHitsBox(isHorizontal, perp, alongA, alongB, box)) continue
    val centerAlong = if (isHorizontal) (box.left + box.right) * 0.5f else (box.top + box.bottom) * 0.5f
    val d = kotlin.math.abs(centerAlong - alongA)
    if (d < bestDist) {
      bestDist = d
      best = box
    }
  }
  return best
}

private fun pickClearBypassCoord(
  isHorizontal: Boolean,
  lowEdge: Float,
  highEdge: Float,
  alongA: Float,
  alongB: Float,
  obstacles: List<ComponentObstacleBox>,
): Float {
  val midPerp = (lowEdge + highEdge) * 0.5f
  val clearanceSteps = floatArrayOf(14f, 26f, 40f, 56f, 76f)
  val candidates = ArrayList<Float>(clearanceSteps.size * 2)
  for (c in clearanceSteps) {
    candidates.add(lowEdge - c)
    candidates.add(highEdge + c)
  }
  val ordered = candidates.sortedBy { kotlin.math.abs(it - midPerp) }
  for (cand in ordered) {
    if (!segmentHitsAnyBox(isHorizontal, cand, alongA, alongB, obstacles)) {
      return cand
    }
  }
  return ordered.first()
}

private fun isPointInsideBox(
  p: WirePoint,
  box: ComponentObstacleBox,
  pad: Float = 1.5f,
): Boolean =
  p.x > box.left + pad &&
    p.x < box.right - pad &&
    p.y > box.top + pad &&
    p.y < box.bottom - pad

private fun avoidComponentObstacles(
  rawPts: List<WirePoint>,
  obstacles: List<ComponentObstacleBox>,
): List<WirePoint> {
  if (rawPts.size < 2 || obstacles.isEmpty()) return rawPts
  val pts = simplifyOrthogonalPoints(rawPts).toMutableList()
  var segIdx = 0
  var guard = 0
  val maxGuard = (rawPts.size + obstacles.size) * 8 + 48
  val visitedKeys = HashSet<String>()

  while (segIdx < pts.size - 1 && guard < maxGuard) {
    guard++
    val a = pts[segIdx]
    val b = pts[segIdx + 1]
    val isH = kotlin.math.abs(a.y - b.y) <= 0.5f
    val isV = kotlin.math.abs(a.x - b.x) <= 0.5f
    if (!isH && !isV) {
      segIdx++
      continue
    }
    val perp = if (isH) (a.y + b.y) * 0.5f else (a.x + b.x) * 0.5f
    val alongA = if (isH) a.x else a.y
    val alongB = if (isH) b.x else b.y
    val box = findFirstBlockingBox(isH, perp, alongA, alongB, obstacles)
    if (box == null) {
      segIdx++
      continue
    }

    // If intermediate bend vertices lie inside `box` (e.g. Z-route midX/midY landed inside a part),
    // span across all consecutive interior points to the first vertex outside `box` and route around it.
    if (!isPointInsideBox(a, box) && isPointInsideBox(b, box)) {
      var endIdx = segIdx + 1
      while (endIdx < pts.lastIndex && isPointInsideBox(pts[endIdx], box)) {
        endIdx++
      }
      val endPt = pts[endIdx]
      if (!isPointInsideBox(endPt, box)) {
        val spanKey = "span:${box.id}:${a.x.toInt()},${a.y.toInt()}->${endPt.x.toInt()},${endPt.y.toInt()}"
        if (!visitedKeys.add(spanKey)) {
          segIdx++
          continue
        }
        val m = 14f
        val oL = box.left - m
        val oR = box.right + m
        val oT = box.top - m
        val oB = box.bottom + m
        val aLeft = a.x <= box.left + 1.5f
        val aRight = a.x >= box.right - 1.5f
        val aTop = a.y <= box.top + 1.5f
        val aBottom = a.y >= box.bottom - 1.5f
        val bLeft = endPt.x <= box.left + 1.5f
        val bRight = endPt.x >= box.right - 1.5f
        val bTop = endPt.y <= box.top + 1.5f
        val bBottom = endPt.y >= box.bottom - 1.5f

        val spanDetour: List<WirePoint> = when {
          (aLeft && bRight) || (aRight && bLeft) -> {
            val effSx = if (aLeft && a.x < oL - 28f && !segmentHitsAnyBox(false, oL, kotlin.math.min(a.y, oT), kotlin.math.max(a.y, oB), obstacles)) oL else if (aLeft) kotlin.math.min(a.x, oL) else if (a.x > oR + 28f && !segmentHitsAnyBox(false, oR, kotlin.math.min(a.y, oT), kotlin.math.max(a.y, oB), obstacles)) oR else kotlin.math.max(a.x, oR)
            val effEx = if (bLeft && endPt.x < oL - 28f && !segmentHitsAnyBox(false, oL, kotlin.math.min(endPt.y, oT), kotlin.math.max(endPt.y, oB), obstacles)) oL else if (bLeft) kotlin.math.min(endPt.x, oL) else if (endPt.x > oR + 28f && !segmentHitsAnyBox(false, oR, kotlin.math.min(endPt.y, oT), kotlin.math.max(endPt.y, oB), obstacles)) oR else kotlin.math.max(endPt.x, oR)
            val yBypass = pickClearBypassCoord(
              isHorizontal = true,
              lowEdge = box.top,
              highEdge = box.bottom,
              alongA = kotlin.math.min(effSx, effEx),
              alongB = kotlin.math.max(effSx, effEx),
              obstacles = obstacles,
            )
            listOf(
              a,
              WirePoint(effSx, a.y),
              WirePoint(effSx, yBypass),
              WirePoint(effEx, yBypass),
              WirePoint(effEx, endPt.y),
              endPt,
            )
          }
          (aTop && bBottom) || (aBottom && bTop) -> {
            val effSy = if (aTop && a.y < oT - 28f && !segmentHitsAnyBox(true, oT, kotlin.math.min(a.x, oL), kotlin.math.max(a.x, oR), obstacles)) oT else if (aTop) kotlin.math.min(a.y, oT) else if (a.y > oB + 28f && !segmentHitsAnyBox(true, oB, kotlin.math.min(a.x, oL), kotlin.math.max(a.x, oR), obstacles)) oB else kotlin.math.max(a.y, oB)
            val effEy = if (bTop && endPt.y < oT - 28f && !segmentHitsAnyBox(true, oT, kotlin.math.min(endPt.x, oL), kotlin.math.max(endPt.x, oR), obstacles)) oT else if (bTop) kotlin.math.min(endPt.y, oT) else if (endPt.y > oB + 28f && !segmentHitsAnyBox(true, oB, kotlin.math.min(endPt.x, oL), kotlin.math.max(endPt.x, oR), obstacles)) oB else kotlin.math.max(endPt.y, oB)
            val xBypass = pickClearBypassCoord(
              isHorizontal = false,
              lowEdge = box.left,
              highEdge = box.right,
              alongA = kotlin.math.min(effSy, effEy),
              alongB = kotlin.math.max(effSy, effEy),
              obstacles = obstacles,
            )
            listOf(
              a,
              WirePoint(a.x, effSy),
              WirePoint(xBypass, effSy),
              WirePoint(xBypass, effEy),
              WirePoint(endPt.x, effEy),
              endPt,
            )
          }
          (aLeft || aRight) && (bTop || bBottom) -> {
            val sx = if (aLeft) kotlin.math.min(a.x, oL) else kotlin.math.max(a.x, oR)
            val ey = if (bTop) kotlin.math.min(endPt.y, oT) else kotlin.math.max(endPt.y, oB)
            listOf(
              a,
              WirePoint(sx, a.y),
              WirePoint(sx, ey),
              WirePoint(endPt.x, ey),
              endPt,
            )
          }
          (aTop || aBottom) && (bLeft || bRight) -> {
            val sy = if (aTop) kotlin.math.min(a.y, oT) else kotlin.math.max(a.y, oB)
            val ex = if (bLeft) kotlin.math.min(endPt.x, oL) else kotlin.math.max(endPt.x, oR)
            listOf(
              a,
              WirePoint(a.x, sy),
              WirePoint(ex, sy),
              WirePoint(ex, endPt.y),
              endPt,
            )
          }
          aLeft && bLeft -> listOf(a, WirePoint(kotlin.math.min(kotlin.math.min(a.x, endPt.x), oL), a.y), WirePoint(kotlin.math.min(kotlin.math.min(a.x, endPt.x), oL), endPt.y), endPt)
          aRight && bRight -> listOf(a, WirePoint(kotlin.math.max(kotlin.math.max(a.x, endPt.x), oR), a.y), WirePoint(kotlin.math.max(kotlin.math.max(a.x, endPt.x), oR), endPt.y), endPt)
          aTop && bTop -> listOf(a, WirePoint(a.x, kotlin.math.min(kotlin.math.min(a.y, endPt.y), oT)), WirePoint(endPt.x, kotlin.math.min(kotlin.math.min(a.y, endPt.y), oT)), endPt)
          else -> listOf(a, WirePoint(a.x, kotlin.math.max(kotlin.math.max(a.y, endPt.y), oB)), WirePoint(endPt.x, kotlin.math.max(kotlin.math.max(a.y, endPt.y), oB)), endPt)
        }

        val cleanedSpan = simplifyOrthogonalPoints(spanDetour)
        for (removeIdx in endIdx downTo segIdx) {
          pts.removeAt(removeIdx)
        }
        pts.addAll(segIdx, cleanedSpan)
        continue
      }
    }

    val visitKey = "${box.id}:$isH:${perp.toInt()}:${alongA.toInt()}:${alongB.toInt()}"
    if (!visitedKeys.add(visitKey)) {
      segIdx++
      continue
    }

    val detour: List<WirePoint> = if (isH) {
      val dir = if (b.x >= a.x) 1f else -1f
      val aExitsRight = kotlin.math.abs(a.x - box.right) <= 2f && b.x < a.x - 1f
      val aExitsLeft = kotlin.math.abs(a.x - box.left) <= 2f && b.x > a.x + 1f
      val bEntersRight = kotlin.math.abs(b.x - box.right) <= 2f && a.x < b.x - 1f
      val bEntersLeft = kotlin.math.abs(b.x - box.left) <= 2f && a.x > b.x + 1f
      val enterX: Float? = if (dir > 0f) {
        when {
          aExitsLeft -> box.left - 14f
          a.x <= box.left + 1.5f -> kotlin.math.max(a.x, box.left - 14f)
          else -> null
        }
      } else {
        when {
          aExitsRight -> box.right + 14f
          a.x >= box.right - 1.5f -> kotlin.math.min(a.x, box.right + 14f)
          else -> null
        }
      }
      val exitX: Float? = if (dir > 0f) {
        when {
          bEntersRight -> box.right + 14f
          b.x >= box.right - 1.5f -> kotlin.math.min(b.x, box.right + 14f)
          else -> null
        }
      } else {
        when {
          bEntersLeft -> box.left - 14f
          b.x <= box.left + 1.5f -> kotlin.math.max(b.x, box.left - 14f)
          else -> null
        }
      }
      val spanMinX = kotlin.math.min(enterX ?: a.x, exitX ?: b.x)
      val spanMaxX = kotlin.math.max(enterX ?: a.x, exitX ?: b.x)
      val yBypass = pickClearBypassCoord(
        isHorizontal = true,
        lowEdge = box.top,
        highEdge = box.bottom,
        alongA = spanMinX,
        alongB = spanMaxX,
        obstacles = obstacles,
      )
      when {
        enterX != null && exitX != null -> listOf(
          a,
          WirePoint(enterX, a.y),
          WirePoint(enterX, yBypass),
          WirePoint(exitX, yBypass),
          WirePoint(exitX, b.y),
          b,
        )
        enterX != null -> listOf(
          a,
          WirePoint(enterX, a.y),
          WirePoint(enterX, yBypass),
          WirePoint(b.x, yBypass),
          b,
        )
        exitX != null -> listOf(
          a,
          WirePoint(a.x, yBypass),
          WirePoint(exitX, yBypass),
          WirePoint(exitX, b.y),
          b,
        )
        else -> listOf(
          a,
          WirePoint(a.x, yBypass),
          WirePoint(b.x, yBypass),
          b,
        )
      }
    } else {
      val dir = if (b.y >= a.y) 1f else -1f
      val aExitsTop = kotlin.math.abs(a.y - box.top) <= 2f && b.y > a.y + 1f
      val aExitsBottom = kotlin.math.abs(a.y - box.bottom) <= 2f && b.y < a.y - 1f
      val bEntersTop = kotlin.math.abs(b.y - box.top) <= 2f && a.y > b.y + 1f
      val bEntersBottom = kotlin.math.abs(b.y - box.bottom) <= 2f && a.y < b.y - 1f
      val enterY: Float? = if (dir > 0f) {
        when {
          aExitsTop -> box.top - 14f
          a.y <= box.top + 1.5f -> kotlin.math.max(a.y, box.top - 14f)
          else -> null
        }
      } else {
        when {
          aExitsBottom -> box.bottom + 14f
          a.y >= box.bottom - 1.5f -> kotlin.math.min(a.y, box.bottom + 14f)
          else -> null
        }
      }
      val exitY: Float? = if (dir > 0f) {
        when {
          bEntersBottom -> box.bottom + 14f
          b.y >= box.bottom - 1.5f -> kotlin.math.min(b.y, box.bottom + 14f)
          else -> null
        }
      } else {
        when {
          bEntersTop -> box.top - 14f
          b.y <= box.top + 1.5f -> kotlin.math.max(b.y, box.top - 14f)
          else -> null
        }
      }
      val spanMinY = kotlin.math.min(enterY ?: a.y, exitY ?: b.y)
      val spanMaxY = kotlin.math.max(enterY ?: a.y, exitY ?: b.y)
      val xBypass = pickClearBypassCoord(
        isHorizontal = false,
        lowEdge = box.left,
        highEdge = box.right,
        alongA = spanMinY,
        alongB = spanMaxY,
        obstacles = obstacles,
      )
      when {
        enterY != null && exitY != null -> listOf(
          a,
          WirePoint(a.x, enterY),
          WirePoint(xBypass, enterY),
          WirePoint(xBypass, exitY),
          WirePoint(b.x, exitY),
          b,
        )
        enterY != null -> listOf(
          a,
          WirePoint(a.x, enterY),
          WirePoint(xBypass, enterY),
          WirePoint(xBypass, b.y),
          b,
        )
        exitY != null -> listOf(
          a,
          WirePoint(xBypass, a.y),
          WirePoint(xBypass, exitY),
          WirePoint(b.x, exitY),
          b,
        )
        else -> listOf(
          a,
          WirePoint(xBypass, a.y),
          WirePoint(xBypass, b.y),
          b,
        )
      }
    }

    val cleanedDetour = simplifyOrthogonalPoints(detour)
    pts.removeAt(segIdx + 1)
    pts.removeAt(segIdx)
    pts.addAll(segIdx, cleanedDetour)
  }
  return simplifyOrthogonalPoints(pts)
}

private fun hasCollinearOverlap(
  isHorizontal: Boolean,
  perp: Float,
  alongA: Float,
  alongB: Float,
  placed: List<PlacedOrthoSegment>,
  tol: Float = 6.0f,
  minOverlap: Float = 4f,
  trimStart: Float = 0f,
  trimEnd: Float = 0f,
): Boolean {
  val totalLen = kotlin.math.abs(alongB - alongA)
  if (totalLen <= trimStart + trimEnd + minOverlap) return false
  val dir = if (alongB >= alongA) 1f else -1f
  val effA = alongA + dir * trimStart
  val effB = alongB - dir * trimEnd
  val testMin = kotlin.math.min(effA, effB)
  val testMax = kotlin.math.max(effA, effB)
  for (seg in placed) {
    if (seg.isHorizontal != isHorizontal) continue
    if (kotlin.math.abs(seg.perp - perp) >= tol) continue
    val ov = kotlin.math.min(testMax, seg.maxAlong) - kotlin.math.max(testMin, seg.minAlong)
    if (ov >= minOverlap) return true
  }
  return false
}

private val ORTHO_LANE_DELTAS = floatArrayOf(
  10f, -10f, 20f, -20f, 30f, -30f, 40f, -40f,
  50f, -50f, 60f, -60f, 70f, -70f, 80f, -80f,
  90f, -90f, 100f, -100f, 110f, -110f, 120f, -120f,
  130f, -130f, 140f, -140f, 150f, -150f, 160f, -160f,
  180f, -180f, 200f, -200f,
)

private fun separateWireAgainstPlaced(
  rawPts: List<WirePoint>,
  placed: List<PlacedOrthoSegment>,
  obstacles: List<ComponentObstacleBox> = emptyList(),
): List<WirePoint> {
  if (rawPts.size < 2 || placed.isEmpty()) return rawPts
  val pts = rawPts.toMutableList()
  var segIdx = 0
  var guard = 0
  val maxSteps = rawPts.size * 5 + 32
  while (segIdx < pts.size - 1 && guard < maxSteps) {
    guard++
    val a = pts[segIdx]
    val b = pts[segIdx + 1]
    val isH = kotlin.math.abs(a.y - b.y) <= 0.5f
    val isV = kotlin.math.abs(a.x - b.x) <= 0.5f
    if (!isH && !isV) {
      segIdx++
      continue
    }
    val perp = if (isH) (a.y + b.y) * 0.5f else (a.x + b.x) * 0.5f
    val alongA = if (isH) a.x else a.y
    val alongB = if (isH) b.x else b.y
    val segLen = kotlin.math.abs(alongB - alongA)
    val touchesStartPin = segIdx == 0
    val touchesEndPin = segIdx == pts.size - 2

    // Allow pins themselves to share exact pin coordinates (~7dp exit zone), but detect any overlap right outside the pin
    val trimS = if (touchesStartPin) kotlin.math.min(7f, segLen * 0.22f) else 0f
    val trimE = if (touchesEndPin) kotlin.math.min(7f, segLen * 0.22f) else 0f

    if (!hasCollinearOverlap(isH, perp, alongA, alongB, placed, trimStart = trimS, trimEnd = trimE)) {
      segIdx++
      continue
    }

    if (!touchesStartPin && !touchesEndPin) {
      // Interior segment: shift perpendicular along neighboring vertical/horizontal legs without hitting parts or placed wires
      val prev = pts[segIdx - 1]
      val next = pts[segIdx + 2]
      val prevAlong = if (isH) prev.y else prev.x
      val nextAlong = if (isH) next.y else next.x
      val leg1Perp = if (isH) a.x else a.y
      val leg2Perp = if (isH) b.x else b.y
      var chosenDelta: Float? = null
      // Pass 1: avoid overlap on shifted lane AND avoid overlap on the two neighbor legs, keep >= 8dp stubs, avoid parts
      for (d in ORTHO_LANE_DELTAS) {
        val candPerp = perp + d
        if (!hasCollinearOverlap(isH, candPerp, alongA, alongB, placed) &&
          !hasCollinearOverlap(!isH, leg1Perp, prevAlong, candPerp, placed) &&
          !hasCollinearOverlap(!isH, leg2Perp, candPerp, nextAlong, placed) &&
          !segmentHitsAnyBox(isH, candPerp, alongA, alongB, obstacles) &&
          !segmentHitsAnyBox(!isH, leg1Perp, prevAlong, candPerp, obstacles) &&
          !segmentHitsAnyBox(!isH, leg2Perp, candPerp, nextAlong, obstacles) &&
          kotlin.math.abs(candPerp - prevAlong) >= 8f &&
          kotlin.math.abs(candPerp - nextAlong) >= 8f
        ) {
          chosenDelta = d
          break
        }
      }
      // Pass 2: avoid overlap on shifted lane & avoid parts even if near neighbor coord or crossing tight leg
      if (chosenDelta == null) {
        for (d in ORTHO_LANE_DELTAS) {
          val candPerp = perp + d
          if (!hasCollinearOverlap(isH, candPerp, alongA, alongB, placed) &&
            !segmentHitsAnyBox(isH, candPerp, alongA, alongB, obstacles)
          ) {
            chosenDelta = d
            break
          }
        }
      }
      // Pass 3: fallback free parallel lane
      if (chosenDelta == null) {
        for (d in ORTHO_LANE_DELTAS) {
          val candPerp = perp + d
          if (!hasCollinearOverlap(isH, candPerp, alongA, alongB, placed)) {
            chosenDelta = d
            break
          }
        }
      }
      if (chosenDelta != null) {
        if (isH) {
          pts[segIdx] = a.copy(y = perp + chosenDelta)
          pts[segIdx + 1] = b.copy(y = perp + chosenDelta)
        } else {
          pts[segIdx] = a.copy(x = perp + chosenDelta)
          pts[segIdx + 1] = b.copy(x = perp + chosenDelta)
        }
      }
      segIdx++
    } else if (segLen >= 16f) {
      val dir = if (alongB >= alongA) 1f else -1f
      var chosenDelta: Float? = null
      var chosenStub = 9f
      // Pass 1: find lane where BOTH the main parallel span AND the perpendicular jog leg(s) are free of overlaps & parts
      for (d in ORTHO_LANE_DELTAS) {
        val tier = (kotlin.math.abs(d) / 10f - 1f).coerceAtLeast(0f)
        val stub = (8f + tier * 5f).coerceIn(6f, segLen * 0.34f)
        val testA = if (touchesStartPin) alongA + dir * stub else alongA
        val testB = if (touchesEndPin) alongB - dir * stub else alongB
        val candPerp = perp + d
        if (kotlin.math.abs(testB - testA) < 5f) continue
        val leg1Free = !touchesStartPin || (
          !hasCollinearOverlap(!isH, testA, perp, candPerp, placed) &&
            !segmentHitsAnyBox(!isH, testA, perp, candPerp, obstacles)
          )
        val leg2Free = !touchesEndPin || (
          !hasCollinearOverlap(!isH, testB, candPerp, perp, placed) &&
            !segmentHitsAnyBox(!isH, testB, candPerp, perp, obstacles)
          )
        if (leg1Free && leg2Free &&
          !hasCollinearOverlap(isH, candPerp, testA, testB, placed) &&
          !segmentHitsAnyBox(isH, candPerp, testA, testB, obstacles)
        ) {
          chosenDelta = d
          chosenStub = stub
          break
        }
      }
      // Pass 2: relax obstacle check on leg if cramped, still require no parallel wire overlap
      if (chosenDelta == null) {
        for (d in ORTHO_LANE_DELTAS) {
          val tier = (kotlin.math.abs(d) / 10f - 1f).coerceAtLeast(0f)
          val stub = (8f + tier * 5f).coerceIn(6f, segLen * 0.34f)
          val testA = if (touchesStartPin) alongA + dir * stub else alongA
          val testB = if (touchesEndPin) alongB - dir * stub else alongB
          val candPerp = perp + d
          if (kotlin.math.abs(testB - testA) >= 5f &&
            !hasCollinearOverlap(isH, candPerp, testA, testB, placed) &&
            !segmentHitsAnyBox(isH, candPerp, testA, testB, obstacles)
          ) {
            chosenDelta = d
            chosenStub = stub
            break
          }
        }
      }
      if (chosenDelta != null) {
        val targetPerp = perp + chosenDelta
        val replacement = buildList {
          if (touchesStartPin && touchesEndPin) {
            if (isH) {
              val s1 = a.x + dir * chosenStub
              val s2 = b.x - dir * chosenStub
              add(a)
              add(WirePoint(s1, a.y))
              add(WirePoint(s1, targetPerp))
              add(WirePoint(s2, targetPerp))
              add(WirePoint(s2, b.y))
              add(b)
            } else {
              val s1 = a.y + dir * chosenStub
              val s2 = b.y - dir * chosenStub
              add(a)
              add(WirePoint(a.x, s1))
              add(WirePoint(targetPerp, s1))
              add(WirePoint(targetPerp, s2))
              add(WirePoint(b.x, s2))
              add(b)
            }
          } else if (touchesStartPin) {
            if (isH) {
              val s1 = a.x + dir * chosenStub
              add(a)
              add(WirePoint(s1, a.y))
              add(WirePoint(s1, targetPerp))
              add(WirePoint(b.x, targetPerp))
            } else {
              val s1 = a.y + dir * chosenStub
              add(a)
              add(WirePoint(a.x, s1))
              add(WirePoint(targetPerp, s1))
              add(WirePoint(targetPerp, b.y))
            }
          } else {
            // touchesEndPin only
            if (isH) {
              val s2 = b.x - dir * chosenStub
              add(WirePoint(a.x, targetPerp))
              add(WirePoint(s2, targetPerp))
              add(WirePoint(s2, b.y))
              add(b)
            } else {
              val s2 = b.y - dir * chosenStub
              add(WirePoint(targetPerp, a.y))
              add(WirePoint(targetPerp, s2))
              add(WirePoint(b.x, s2))
              add(b)
            }
          }
        }
        pts.removeAt(segIdx + 1)
        pts.removeAt(segIdx)
        pts.addAll(segIdx, replacement)
        segIdx += replacement.size - 1
      } else {
        segIdx++
      }
    } else {
      segIdx++
    }
  }
  return simplifyOrthogonalPoints(pts)
}

fun resolveDocumentWirePolylines(
  wires: List<WireConnection>,
  compMap: Map<String, PlacedComponent>,
  activeDrafts: Map<String, List<WirePoint>> = emptyMap(),
  skipDeconflictWireId: String? = null,
): Map<String, List<WirePoint>> {
  if (wires.isEmpty()) return emptyMap()
  val result = LinkedHashMap<String, List<WirePoint>>(wires.size)
  val placed = mutableListOf<PlacedOrthoSegment>()
  val obstacles = buildObstacleBoxes(compMap)
  for (w in wires) {
    val fc = compMap[w.fromComponentId] ?: continue
    val tc = compMap[w.toComponentId] ?: continue
    val draft = activeDrafts[w.id]
    val effective = if (draft != null) w.copy(waypoints = draft) else w
    val basePts = effective.polylinePoints(fc, tc)
    if (basePts.size < 2) continue
    val finalPts = if (w.id == skipDeconflictWireId) {
      basePts
    } else {
      val clearPts = avoidComponentObstacles(basePts, obstacles)
      val deconflicted1 = separateWireAgainstPlaced(clearPts, placed, obstacles)
      val clearAfterSep = avoidComponentObstacles(deconflicted1, obstacles)
      separateWireAgainstPlaced(clearAfterSep, placed, obstacles)
    }
    result[w.id] = finalPts
    for (i in 0 until finalPts.size - 1) {
      val a = finalPts[i]
      val b = finalPts[i + 1]
      val isH = kotlin.math.abs(a.y - b.y) <= 0.5f
      val isV = kotlin.math.abs(a.x - b.x) <= 0.5f
      if (!isH && !isV) continue
      val perp = if (isH) (a.y + b.y) * 0.5f else (a.x + b.x) * 0.5f
      val minAlong = if (isH) kotlin.math.min(a.x, b.x) else kotlin.math.min(a.y, b.y)
      val maxAlong = if (isH) kotlin.math.max(a.x, b.x) else kotlin.math.max(a.y, b.y)
      if (maxAlong - minAlong > 1f) {
        placed.add(PlacedOrthoSegment(isH, perp, minAlong, maxAlong))
      }
    }
  }
  return result
}

fun resolveWirePolylinesDuringDrag(
  wires: List<WireConnection>,
  compMap: Map<String, PlacedComponent>,
  baseResolved: Map<String, List<WirePoint>>,
  movingIds: Set<String>,
  deltaXDp: Float,
  deltaYDp: Float,
): Map<String, List<WirePoint>> {
  if (wires.isEmpty()) return emptyMap()
  if (movingIds.isEmpty() || (deltaXDp == 0f && deltaYDp == 0f)) return baseResolved
  val result = LinkedHashMap<String, List<WirePoint>>(wires.size)
  var shiftedObstacles: List<ComponentObstacleBox>? = null
  for (w in wires) {
    val fc = compMap[w.fromComponentId] ?: continue
    val tc = compMap[w.toComponentId] ?: continue
    val fromMoved = fc.id in movingIds
    val toMoved = tc.id in movingIds
    val pts = when {
      !fromMoved && !toMoved -> baseResolved[w.id] ?: w.polylinePoints(fc, tc)
      fromMoved && toMoved -> {
        val base = baseResolved[w.id] ?: w.polylinePoints(fc, tc)
        base.map { pt -> WirePoint(pt.x + deltaXDp, pt.y + deltaYDp) }
      }
      else -> {
        val obs = shiftedObstacles ?: compMap.values.map { c ->
          val sx = if (c.id in movingIds) c.x + deltaXDp else c.x
          val sy = if (c.id in movingIds) c.y + deltaYDp else c.y
          ComponentObstacleBox(
            id = c.id,
            left = sx,
            top = sy,
            right = sx + c.scaledWidthDp(),
            bottom = sy + c.scaledHeightDp(),
          )
        }.also { shiftedObstacles = it }
        val fcEff = if (fromMoved) fc.copy(x = fc.x + deltaXDp, y = fc.y + deltaYDp) else fc
        val tcEff = if (toMoved) tc.copy(x = tc.x + deltaXDp, y = tc.y + deltaYDp) else tc
        avoidComponentObstacles(w.polylinePoints(fcEff, tcEff), obs)
      }
    }
    if (pts.size >= 2) {
      result[w.id] = pts
    }
  }
  return result
}

@JsonClass(generateAdapter = true)
data class WireConnection(
  val id: String,
  val fromComponentId: String,
  val fromPinId: String,
  val toComponentId: String,
  val toPinId: String,
  val wireColor: WireColor = WireColor.RED,
  val gauge: WireGauge = WireGauge.AWG_18,
  val waypoints: List<WirePoint> = emptyList(),
) {
  fun polylinePoints(fromComp: PlacedComponent, toComp: PlacedComponent): List<WirePoint> {
    val (x1, y1) = ComponentPinCatalog.pinOffset(fromComp, fromPinId)
    val (x2, y2) = ComponentPinCatalog.pinOffset(toComp, toPinId)
    val fromSide = ComponentPinCatalog.pinSide(fromComp, fromPinId)
    val toSide = ComponentPinCatalog.pinSide(toComp, toPinId)
    val startHorizontal = fromSide == PinSide.LEFT || fromSide == PinSide.RIGHT
    if (waypoints.isNotEmpty()) {
      return orthogonalizeAnchors(
        anchors = buildList(waypoints.size + 2) {
          add(WirePoint(x1, y1))
          addAll(waypoints)
          add(WirePoint(x2, y2))
        },
        startHorizontal = startHorizontal,
      )
    }
    val toVertical = toSide == PinSide.TOP || toSide == PinSide.BOTTOM
    val bends = when {
      !startHorizontal && toVertical -> {
        val midY = (y1 + y2) / 2f
        listOf(WirePoint(x1, midY), WirePoint(x2, midY))
      }
      startHorizontal && toVertical -> {
        listOf(WirePoint(x2, y1))
      }
      !startHorizontal && !toVertical -> {
        listOf(WirePoint(x1, y2))
      }
      else -> {
        val midX = (x1 + x2) / 2f
        listOf(WirePoint(midX, y1), WirePoint(midX, y2))
      }
    }
    return simplifyOrthogonalPoints(
      buildList(bends.size + 2) {
        add(WirePoint(x1, y1))
        addAll(bends)
        add(WirePoint(x2, y2))
      }
    )
  }
}

@JsonClass(generateAdapter = true)
data class HarnessDocument(
  val id: String,
  val name: String,
  val description: String,
  val bikeStyle: String,
  val components: List<PlacedComponent>,
  val wires: List<WireConnection>,
)

object ComponentPinCatalog {
  fun terminalPinsForCount(count: Int): List<PinDefinition> {
    val n = count.coerceIn(1, 10)
    val palette = listOf(
      WireColor.RED,
      WireColor.BLACK,
      WireColor.YELLOW,
      WireColor.BLUE,
      WireColor.WHITE,
      WireColor.GREEN,
      WireColor.ORANGE,
      WireColor.GREY,
      WireColor.BROWN,
      WireColor.PURPLE,
    )
    return (0 until n).flatMap { i ->
      val num = i + 1
      val frac = if (n == 1) 0.50f else 0.12f + (i.toFloat() + 0.5f) * (0.76f / n.toFloat())
      val col = palette[i % palette.size]
      listOf(
        PinDefinition(
          id = "T${num}_TOP",
          label = "$num",
          side = PinSide.TOP,
          offsetFraction = frac,
          recommendedColor = col,
        ),
        PinDefinition(
          id = "T${num}_BOT",
          label = "$num",
          side = PinSide.BOTTOM,
          offsetFraction = frac,
          recommendedColor = col,
        ),
      )
    }
  }

  fun pinsFor(component: PlacedComponent): List<PinDefinition> {
    val basePins = when (component.type) {
      ComponentType.TERMINAL_BLOCK -> terminalPinsForCount(component.effectiveTerminalCount())
      ComponentType.STATOR_COIL -> when (component.statorType) {
        StatorType.FOUR_WIRE_HALF_WAVE -> listOf(
          PinDefinition("AC_OUT", "AC", PinSide.RIGHT, 0.22f, WireColor.YELLOW),
          PinDefinition("EXCITER", "EXC", PinSide.RIGHT, 0.48f, WireColor.BLACK_RED),
          PinDefinition("PICKUP", "PU", PinSide.RIGHT, 0.74f, WireColor.BLUE_YELLOW),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
        )
        StatorType.FIVE_WIRE_HALF_WAVE -> listOf(
          PinDefinition("AC_OUT", "YEL", PinSide.RIGHT, 0.18f, WireColor.YELLOW),
          PinDefinition("CHARGE", "WHT", PinSide.RIGHT, 0.39f, WireColor.WHITE),
          PinDefinition("EXCITER", "EXC", PinSide.RIGHT, 0.60f, WireColor.BLACK_RED),
          PinDefinition("PICKUP", "PU", PinSide.RIGHT, 0.82f, WireColor.BLUE_YELLOW),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
        )
        StatorType.FOUR_WIRE_FULL_WAVE -> listOf(
          PinDefinition("AC_OUT", "AC1", PinSide.RIGHT, 0.22f, WireColor.YELLOW),
          PinDefinition("AC_2", "AC2", PinSide.RIGHT, 0.48f, WireColor.WHITE),
          PinDefinition("PICKUP", "PU", PinSide.RIGHT, 0.74f, WireColor.BLUE_YELLOW),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
        )
        StatorType.FIVE_WIRE_FULL_WAVE -> listOf(
          PinDefinition("AC_OUT", "AC1", PinSide.RIGHT, 0.18f, WireColor.YELLOW),
          PinDefinition("AC_2", "AC2", PinSide.RIGHT, 0.39f, WireColor.WHITE),
          PinDefinition("EXCITER", "EXC", PinSide.RIGHT, 0.60f, WireColor.BLACK_RED),
          PinDefinition("PICKUP", "PU", PinSide.RIGHT, 0.82f, WireColor.BLUE_YELLOW),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
        )
      }
      ComponentType.CDI_UNIT -> when (component.cdiMode) {
        CdiMode.FOUR_PIN_LIFAN -> listOf(
          PinDefinition("AC_PWR", "EXC", PinSide.LEFT, 0.28f, WireColor.BLACK_RED),
          PinDefinition("PICKUP", "PU", PinSide.LEFT, 0.72f, WireColor.BLUE_YELLOW),
          PinDefinition("COIL_OUT", "COIL", PinSide.RIGHT, 0.38f, WireColor.BLACK_YELLOW),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
        )
        CdiMode.FOUR_PIN_XRM -> listOf(
          PinDefinition("AC_PWR", "+12V", PinSide.LEFT, 0.28f, WireColor.RED),
          PinDefinition("PICKUP", "PU", PinSide.LEFT, 0.72f, WireColor.BLUE_YELLOW),
          PinDefinition("COIL_OUT", "COIL", PinSide.RIGHT, 0.38f, WireColor.BLACK_YELLOW),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
        )
        CdiMode.AC_CDI, CdiMode.RACING_AC_CDI -> listOf(
          PinDefinition("AC_PWR", "EXC", PinSide.LEFT, 0.24f, WireColor.BLACK_RED),
          PinDefinition("PICKUP", "PU", PinSide.LEFT, 0.52f, WireColor.BLUE_YELLOW),
          PinDefinition("KILL", "KILL", PinSide.LEFT, 0.80f, WireColor.BLACK_WHITE),
          PinDefinition("COIL_OUT", "COIL", PinSide.RIGHT, 0.35f, WireColor.BLACK_YELLOW),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
        )
        CdiMode.TCI_IGNITION -> listOf(
          PinDefinition("AC_PWR", "+12V", PinSide.LEFT, 0.24f, WireColor.RED),
          PinDefinition("PICKUP", "PU", PinSide.LEFT, 0.52f, WireColor.BLUE_YELLOW),
          PinDefinition("KILL", "KILL", PinSide.LEFT, 0.80f, WireColor.BLACK_WHITE),
          PinDefinition("COIL_OUT", "COIL", PinSide.RIGHT, 0.35f, WireColor.BLACK_YELLOW),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
        )
        CdiMode.SIX_PIN_AC -> listOf(
          PinDefinition("AC_PWR", "EXC", PinSide.LEFT, 0.20f, WireColor.BLACK_RED),
          PinDefinition("PICKUP", "PU", PinSide.LEFT, 0.48f, WireColor.BLUE_YELLOW),
          PinDefinition("KILL", "KILL", PinSide.LEFT, 0.76f, WireColor.BLACK_WHITE),
          PinDefinition("COIL_OUT", "COIL", PinSide.RIGHT, 0.35f, WireColor.BLACK_YELLOW),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.30f, WireColor.GREEN),
          PinDefinition("GND_2", "GND2", PinSide.BOTTOM, 0.70f, WireColor.GREEN),
        )
        CdiMode.DC_CDI -> listOf(
          PinDefinition("AC_PWR", "+12V", PinSide.LEFT, 0.20f, WireColor.RED),
          PinDefinition("PICKUP", "PU", PinSide.LEFT, 0.48f, WireColor.BLUE_YELLOW),
          PinDefinition("KILL", "KILL", PinSide.LEFT, 0.76f, WireColor.BLACK_WHITE),
          PinDefinition("COIL_OUT", "COIL", PinSide.RIGHT, 0.35f, WireColor.BLACK_YELLOW),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.30f, WireColor.GREEN),
          PinDefinition("GND_2", "GND2", PinSide.BOTTOM, 0.70f, WireColor.GREEN),
        )
      }
      ComponentType.REGULATOR_RECTIFIER -> when (component.regulatorType) {
        RegulatorType.HALF_WAVE_AC -> listOf(
          PinDefinition("AC_IN", "YEL", PinSide.LEFT, 0.28f, WireColor.YELLOW),
          PinDefinition("SENSE", "WHT", PinSide.LEFT, 0.72f, WireColor.WHITE),
          PinDefinition("DC_OUT", "+14V", PinSide.RIGHT, 0.45f, WireColor.RED),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
        )
        RegulatorType.FULL_WAVE_SHUNT,
        RegulatorType.MOSFET_SERIES -> listOf(
          PinDefinition("AC_IN", "AC1", PinSide.LEFT, 0.28f, WireColor.YELLOW),
          PinDefinition("SENSE", "AC2", PinSide.LEFT, 0.72f, WireColor.PINK),
          PinDefinition("DC_OUT", "+14V", PinSide.RIGHT, 0.45f, WireColor.RED),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
        )
        RegulatorType.HALF_WAVE_5PIN -> listOf(
          PinDefinition("AC_IN", "YEL", PinSide.LEFT, 0.28f, WireColor.YELLOW),
          PinDefinition("SENSE", "WHT", PinSide.LEFT, 0.72f, WireColor.WHITE),
          PinDefinition("DC_OUT", "+14V", PinSide.RIGHT, 0.28f, WireColor.RED),
          PinDefinition("IGN_SENSE", "SNS+", PinSide.RIGHT, 0.72f, WireColor.BLACK),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
        )
        RegulatorType.FULL_WAVE_5PIN -> listOf(
          PinDefinition("AC_IN", "AC1", PinSide.LEFT, 0.28f, WireColor.YELLOW),
          PinDefinition("SENSE", "AC2", PinSide.LEFT, 0.72f, WireColor.PINK),
          PinDefinition("DC_OUT", "+14V", PinSide.RIGHT, 0.28f, WireColor.RED),
          PinDefinition("IGN_SENSE", "SNS+", PinSide.RIGHT, 0.72f, WireColor.BLACK),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
        )
        RegulatorType.AC_ONLY_LIMITER -> listOf(
          PinDefinition("AC_IN", "AC", PinSide.LEFT, 0.30f, WireColor.YELLOW),
          PinDefinition("SENSE", "SNS", PinSide.LEFT, 0.70f, WireColor.WHITE),
          PinDefinition("DC_OUT", "N/C", PinSide.RIGHT, 0.45f, WireColor.RED),
          PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
        )
      }
      else -> pinsFor(component.type)
    }
    return if (component.rotatedVertical) {
      basePins.map { p ->
        when (p.side) {
          PinSide.LEFT -> p.copy(side = PinSide.TOP, offsetFraction = 1f - p.offsetFraction)
          PinSide.TOP -> p.copy(side = PinSide.RIGHT, offsetFraction = p.offsetFraction)
          PinSide.RIGHT -> p.copy(side = PinSide.BOTTOM, offsetFraction = 1f - p.offsetFraction)
          PinSide.BOTTOM -> p.copy(side = PinSide.LEFT, offsetFraction = p.offsetFraction)
        }
      }
    } else {
      basePins
    }
  }

  fun pinsFor(type: ComponentType): List<PinDefinition> = when (type) {
    ComponentType.STATOR_COIL -> listOf(
      PinDefinition("AC_OUT", "AC", PinSide.RIGHT, 0.22f, WireColor.YELLOW),
      PinDefinition("EXCITER", "EXC", PinSide.RIGHT, 0.48f, WireColor.BLACK_RED),
      PinDefinition("PICKUP", "PU", PinSide.RIGHT, 0.74f, WireColor.BLUE_YELLOW),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.REGULATOR_RECTIFIER -> listOf(
      PinDefinition("AC_IN", "AC1", PinSide.LEFT, 0.28f, WireColor.YELLOW),
      PinDefinition("SENSE", "AC2", PinSide.LEFT, 0.72f, WireColor.PINK),
      PinDefinition("DC_OUT", "+14V", PinSide.RIGHT, 0.45f, WireColor.RED),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.BATTERY_12V -> listOf(
      PinDefinition("POS", "+12V", PinSide.RIGHT, 0.32f, WireColor.RED),
      PinDefinition("NEG", "NEG", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.MAIN_FUSE -> listOf(
      PinDefinition("IN", "IN", PinSide.LEFT, 0.50f, WireColor.RED),
      PinDefinition("OUT", "OUT", PinSide.RIGHT, 0.50f, WireColor.RED),
    )
    ComponentType.RELAY_4PIN -> listOf(
      PinDefinition("COIL_85", "85", PinSide.LEFT, 0.28f, WireColor.YELLOW),
      PinDefinition("COIL_86", "86", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
      PinDefinition("COM_30", "30", PinSide.LEFT, 0.72f, WireColor.RED),
      PinDefinition("NO_87", "87", PinSide.RIGHT, 0.50f, WireColor.RED),
    )
    ComponentType.RELAY_5PIN -> listOf(
      PinDefinition("COIL_85", "85", PinSide.LEFT, 0.25f, WireColor.YELLOW),
      PinDefinition("COIL_86", "86", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
      PinDefinition("COM_30", "30", PinSide.LEFT, 0.75f, WireColor.RED),
      PinDefinition("NC_87A", "87a", PinSide.RIGHT, 0.30f, WireColor.WHITE),
      PinDefinition("NO_87", "87", PinSide.RIGHT, 0.72f, WireColor.BLUE),
    )
    ComponentType.STARTER_RELAY -> listOf(
      PinDefinition("SW_85", "SW+", PinSide.LEFT, 0.28f, WireColor.YELLOW_RED),
      PinDefinition("GND_86", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
      PinDefinition("BAT_30", "BAT+", PinSide.LEFT, 0.72f, WireColor.RED),
      PinDefinition("MTR_87", "MTR", PinSide.RIGHT, 0.50f, WireColor.RED),
    )
    ComponentType.PUSH_BUTTON -> listOf(
      PinDefinition("IN", "IN", PinSide.LEFT, 0.50f, WireColor.BLACK),
      PinDefinition("OUT", "OUT", PinSide.RIGHT, 0.50f, WireColor.YELLOW),
    )
    ComponentType.TOGGLE_SWITCH -> listOf(
      PinDefinition("IN", "IN", PinSide.LEFT, 0.50f, WireColor.RED),
      PinDefinition("OUT", "OUT", PinSide.RIGHT, 0.50f, WireColor.BLACK),
    )
    ComponentType.IGNITION_SWITCH -> listOf(
      PinDefinition("BAT", "BAT", PinSide.LEFT, 0.30f, WireColor.RED),
      PinDefinition("ACC", "ACC", PinSide.RIGHT, 0.30f, WireColor.BLACK),
      PinDefinition("KILL", "KILL", PinSide.RIGHT, 0.72f, WireColor.BLACK_WHITE),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.KILL_SWITCH -> listOf(
      PinDefinition("CDI_KILL", "KILL", PinSide.LEFT, 0.50f, WireColor.BLACK_WHITE),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.CDI_UNIT -> listOf(
      PinDefinition("AC_PWR", "PWR", PinSide.LEFT, 0.24f, WireColor.BLACK_RED),
      PinDefinition("PICKUP", "PU", PinSide.LEFT, 0.52f, WireColor.BLUE_YELLOW),
      PinDefinition("KILL", "KILL", PinSide.LEFT, 0.80f, WireColor.BLACK_WHITE),
      PinDefinition("COIL_OUT", "COIL", PinSide.RIGHT, 0.35f, WireColor.BLACK_YELLOW),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.IGNITION_COIL -> listOf(
      PinDefinition("PRIMARY", "IN", PinSide.LEFT, 0.45f, WireColor.BLACK_YELLOW),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.STARTER_MOTOR -> listOf(
      PinDefinition("POS", "+12V", PinSide.LEFT, 0.45f, WireColor.RED),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.STARTER_SYSTEM -> listOf(
      PinDefinition("BAT_IN", "BAT+", PinSide.LEFT, 0.30f, WireColor.RED),
      PinDefinition("BTN_IN", "SW+", PinSide.LEFT, 0.70f, WireColor.YELLOW),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.FLASHER_RELAY -> listOf(
      PinDefinition("B_IN", "B+", PinSide.LEFT, 0.50f, WireColor.BLACK),
      PinDefinition("L_OUT", "L", PinSide.RIGHT, 0.50f, WireColor.GREY),
    )
    ComponentType.SIGNAL_SWITCH -> listOf(
      PinDefinition("IN", "IN", PinSide.LEFT, 0.50f, WireColor.GREY),
      PinDefinition("LEFT", "L", PinSide.RIGHT, 0.30f, WireColor.ORANGE),
      PinDefinition("RIGHT", "R", PinSide.RIGHT, 0.72f, WireColor.LIGHT_BLUE),
    )
    ComponentType.HAZARD_SWITCH -> listOf(
      PinDefinition("IN", "IN", PinSide.LEFT, 0.50f, WireColor.GREY),
      PinDefinition("LEFT", "L", PinSide.RIGHT, 0.30f, WireColor.ORANGE),
      PinDefinition("RIGHT", "R", PinSide.RIGHT, 0.72f, WireColor.LIGHT_BLUE),
    )
    ComponentType.TURN_SIGNAL_L -> listOf(
      PinDefinition("POS", "L+", PinSide.LEFT, 0.45f, WireColor.ORANGE),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.TURN_SIGNAL_R -> listOf(
      PinDefinition("POS", "R+", PinSide.LEFT, 0.45f, WireColor.LIGHT_BLUE),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.SIGNAL_INDICATOR_L -> listOf(
      PinDefinition("POS", "L+", PinSide.LEFT, 0.45f, WireColor.ORANGE),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.SIGNAL_INDICATOR_R -> listOf(
      PinDefinition("POS", "R+", PinSide.LEFT, 0.45f, WireColor.LIGHT_BLUE),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.SIGNAL_INDICATOR -> listOf(
      PinDefinition("L_IN", "L+", PinSide.LEFT, 0.30f, WireColor.ORANGE),
      PinDefinition("R_IN", "R+", PinSide.LEFT, 0.70f, WireColor.LIGHT_BLUE),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.DASHBOARD_LIGHT -> listOf(
      PinDefinition("PWR", "ILLUM", PinSide.LEFT, 0.45f, WireColor.BROWN),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.HIGH_BEAM_INDICATOR -> listOf(
      PinDefinition("IN", "HI+", PinSide.LEFT, 0.45f, WireColor.BLUE),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.HEADLIGHT_SWITCH -> listOf(
      PinDefinition("IN", "IN", PinSide.LEFT, 0.50f, WireColor.BLACK),
      PinDefinition("LO", "LO", PinSide.RIGHT, 0.30f, WireColor.WHITE),
      PinDefinition("HI", "HI", PinSide.RIGHT, 0.72f, WireColor.BLUE),
    )
    ComponentType.HEADLIGHT -> listOf(
      PinDefinition("LO", "LO", PinSide.LEFT, 0.30f, WireColor.WHITE),
      PinDefinition("HI", "HI", PinSide.LEFT, 0.70f, WireColor.BLUE),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.AUX_LIGHT -> listOf(
      PinDefinition("LO", "LO", PinSide.LEFT, 0.30f, WireColor.WHITE),
      PinDefinition("HI", "HI", PinSide.LEFT, 0.70f, WireColor.BLUE),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.BRAKE_SWITCH -> listOf(
      PinDefinition("IN", "IN", PinSide.LEFT, 0.50f, WireColor.BLACK),
      PinDefinition("OUT", "OUT", PinSide.RIGHT, 0.50f, WireColor.GREEN_YELLOW),
    )
    ComponentType.TAILLIGHT -> listOf(
      PinDefinition("TAIL", "TAIL", PinSide.LEFT, 0.30f, WireColor.BROWN),
      PinDefinition("BRAKE", "BRK", PinSide.LEFT, 0.70f, WireColor.GREEN_YELLOW),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.HORN -> listOf(
      PinDefinition("IN", "+12V", PinSide.LEFT, 0.45f, WireColor.BLACK),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.DUAL_HORN -> listOf(
      PinDefinition("IN_HI", "HI+", PinSide.LEFT, 0.30f, WireColor.BLACK),
      PinDefinition("IN_LO", "LO+", PinSide.LEFT, 0.70f, WireColor.PINK),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.GROUND_BUS -> listOf(
      PinDefinition("GND", "GND", PinSide.TOP, 0.50f, WireColor.GREEN),
    )
    ComponentType.JUNCTION_NODE -> listOf(
      PinDefinition("A", "A", PinSide.LEFT, 0.50f, WireColor.RED),
      PinDefinition("B", "B", PinSide.TOP, 0.50f, WireColor.RED),
      PinDefinition("C", "C", PinSide.RIGHT, 0.50f, WireColor.RED),
      PinDefinition("D", "D", PinSide.BOTTOM, 0.50f, WireColor.RED),
    )
    ComponentType.TERMINAL_BLOCK -> terminalPinsForCount(4)
    ComponentType.NE555_DELAY_OFF,
    ComponentType.NE555_DELAY_ON,
    ComponentType.MONOSTABLE_TIMER -> listOf(
      PinDefinition("VCC", "+12V", PinSide.LEFT, 0.28f, WireColor.RED),
      PinDefinition("TRIG", "TRG", PinSide.LEFT, 0.72f, WireColor.YELLOW),
      PinDefinition("OUT", "OUT", PinSide.RIGHT, 0.50f, WireColor.BLUE),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.TRANSMISSION_GEARBOX -> listOf(
      PinDefinition("UP_IN", "UP+", PinSide.LEFT, 0.32f, WireColor.YELLOW_RED),
      PinDefinition("DN_IN", "DN+", PinSide.LEFT, 0.68f, WireColor.WHITE_BLUE),
      PinDefinition("G_N", "N", PinSide.RIGHT, 0.14f, WireColor.GREEN_YELLOW),
      PinDefinition("G_1", "1", PinSide.RIGHT, 0.26f, WireColor.PINK),
      PinDefinition("G_2", "2", PinSide.RIGHT, 0.38f, WireColor.BLUE_YELLOW),
      PinDefinition("G_3", "3", PinSide.RIGHT, 0.50f, WireColor.BROWN),
      PinDefinition("G_4", "4", PinSide.RIGHT, 0.62f, WireColor.ORANGE),
      PinDefinition("G_5", "5", PinSide.RIGHT, 0.74f, WireColor.LIGHT_BLUE),
      PinDefinition("G_6", "6", PinSide.RIGHT, 0.86f, WireColor.PURPLE),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.GEAR_INDICATOR -> listOf(
      PinDefinition("G_N", "N", PinSide.LEFT, 0.14f, WireColor.GREEN_YELLOW),
      PinDefinition("G_1", "1", PinSide.LEFT, 0.26f, WireColor.PINK),
      PinDefinition("G_2", "2", PinSide.LEFT, 0.38f, WireColor.BLUE_YELLOW),
      PinDefinition("G_3", "3", PinSide.LEFT, 0.50f, WireColor.BROWN),
      PinDefinition("G_4", "4", PinSide.LEFT, 0.62f, WireColor.ORANGE),
      PinDefinition("G_5", "5", PinSide.LEFT, 0.74f, WireColor.LIGHT_BLUE),
      PinDefinition("G_6", "6", PinSide.LEFT, 0.86f, WireColor.PURPLE),
      PinDefinition("VCC", "+12V", PinSide.RIGHT, 0.42f, WireColor.RED),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.GEAR_UP_DOWN_SWITCH -> listOf(
      PinDefinition("IN", "+12V", PinSide.LEFT, 0.50f, WireColor.BLACK),
      PinDefinition("UP", "UP", PinSide.RIGHT, 0.30f, WireColor.YELLOW_RED),
      PinDefinition("DN", "DN", PinSide.RIGHT, 0.72f, WireColor.WHITE_BLUE),
    )
    ComponentType.VOLTMETER -> listOf(
      PinDefinition("POS", "V+", PinSide.LEFT, 0.42f, WireColor.RED),
      PinDefinition("NEG", "V-", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.VOLT_AMMETER -> listOf(
      PinDefinition("V_POS", "V+", PinSide.LEFT, 0.28f, WireColor.RED),
      PinDefinition("SHUNT_IN", "A IN", PinSide.LEFT, 0.72f, WireColor.YELLOW),
      PinDefinition("SHUNT_OUT", "A OUT", PinSide.RIGHT, 0.50f, WireColor.RED),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.MULTIMETER -> listOf(
      PinDefinition("POS", "RED+", PinSide.LEFT, 0.48f, WireColor.RED),
      PinDefinition("COM", "COM-", PinSide.RIGHT, 0.48f, WireColor.BLACK),
    )
    ComponentType.TACHOMETER -> listOf(
      PinDefinition("PWR", "+12V", PinSide.LEFT, 0.30f, WireColor.RED),
      PinDefinition("SIG", "SIG", PinSide.LEFT, 0.72f, WireColor.PURPLE),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.DIODE -> listOf(
      PinDefinition("ANODE", "A+", PinSide.LEFT, 0.50f, WireColor.RED),
      PinDefinition("CATHODE", "K-", PinSide.RIGHT, 0.50f, WireColor.BLACK),
    )
  }

  fun pinSide(component: PlacedComponent, pinId: String): PinSide =
    pinsFor(component).firstOrNull { it.id == pinId }?.side ?: PinSide.RIGHT

  fun pinOffset(component: PlacedComponent, pinId: String): Pair<Float, Float> {
    val pin = pinsFor(component).firstOrNull { it.id == pinId }
      ?: return component.x to component.y
    val w = component.scaledWidthDp()
    val h = component.scaledHeightDp()
    return when (pin.side) {
      PinSide.LEFT -> component.x to (component.y + h * pin.offsetFraction)
      PinSide.RIGHT -> (component.x + w) to (component.y + h * pin.offsetFraction)
      PinSide.TOP -> (component.x + w * pin.offsetFraction) to component.y
      PinSide.BOTTOM -> (component.x + w * pin.offsetFraction) to (component.y + h)
    }
  }
}
