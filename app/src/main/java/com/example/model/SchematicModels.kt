package com.example.model

import com.squareup.moshi.JsonClass

enum class ComponentCategory(val title: String) {
  POWER_CHARGING("Power & Fuses"),
  IGNITION("Ignition & Starting"),
  SWITCHES_CONTROLS("Relays, Buttons & Switches"),
  LIGHTING_LOADS("Lights & Loads"),
  WIRING_BUS("Ground & Splices"),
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
  STATOR_COIL("Stator & Pickup", "STATOR", ComponentCategory.POWER_CHARGING, 164f, 128f),
  REGULATOR_RECTIFIER("Regulator / Rectifier", "REG/REC", ComponentCategory.POWER_CHARGING, 156f, 112f),

  CDI_UNIT("CDI Ignition Box", "CDI", ComponentCategory.IGNITION, 164f, 136f),
  IGNITION_COIL("HT Coil & Spark Plug", "HT COIL", ComponentCategory.IGNITION, 156f, 106f),
  STARTER_MOTOR("Starter Motor", "MTR", ComponentCategory.IGNITION, 144f, 96f),
  STARTER_SYSTEM("Starter + Solenoid", "STARTER", ComponentCategory.IGNITION, 156f, 110f),

  RELAY_4PIN("12V 4-Pin Relay", "RELAY 4P", ComponentCategory.SWITCHES_CONTROLS, 154f, 118f),
  RELAY_5PIN("12V 5-Pin SPDT Relay", "RELAY 5P", ComponentCategory.SWITCHES_CONTROLS, 158f, 126f),
  PUSH_BUTTON("Push Button Switch", "BTN", ComponentCategory.SWITCHES_CONTROLS, 136f, 86f),
  TOGGLE_SWITCH("SPST Toggle Switch", "SW", ComponentCategory.SWITCHES_CONTROLS, 136f, 86f),
  IGNITION_SWITCH("Key Ignition Switch", "KEY SW", ComponentCategory.SWITCHES_CONTROLS, 156f, 114f),
  KILL_SWITCH("Engine Kill Switch", "KILL SW", ComponentCategory.SWITCHES_CONTROLS, 140f, 88f),
  FLASHER_RELAY("Flasher Relay", "FLASHER", ComponentCategory.SWITCHES_CONTROLS, 146f, 98f),
  SIGNAL_SWITCH("Turn Signal Switch", "SIG SW", ComponentCategory.SWITCHES_CONTROLS, 148f, 102f),
  HAZARD_SWITCH("Hazard 4-Way Switch", "HAZARD", ComponentCategory.SWITCHES_CONTROLS, 148f, 102f),
  HEADLIGHT_SWITCH("Headlight Hi/Lo Sw", "BEAM SW", ComponentCategory.SWITCHES_CONTROLS, 148f, 102f),
  BRAKE_SWITCH("Brake Light Switch", "BRAKE SW", ComponentCategory.SWITCHES_CONTROLS, 140f, 86f),

  HEADLIGHT("Headlight 35W", "HEADLIGHT", ComponentCategory.LIGHTING_LOADS, 152f, 108f),
  AUX_LIGHT("Aux Lights (Hi/Lo)", "AUX HI/LO", ComponentCategory.LIGHTING_LOADS, 156f, 110f),
  TAILLIGHT("Tail / Brake Light", "TAILLIGHT", ComponentCategory.LIGHTING_LOADS, 150f, 106f),
  TURN_SIGNAL_L("Left Turn Signal", "SIG L", ComponentCategory.LIGHTING_LOADS, 136f, 88f),
  TURN_SIGNAL_R("Right Turn Signal", "SIG R", ComponentCategory.LIGHTING_LOADS, 136f, 88f),
  HORN("12V Horn", "HORN", ComponentCategory.LIGHTING_LOADS, 138f, 92f),

  GROUND_BUS("Chassis Ground", "GND 0V", ComponentCategory.WIRING_BUS, 112f, 76f),
  JUNCTION_NODE("4-Way Splice Bus", "SPLICE", ComponentCategory.WIRING_BUS, 118f, 90f),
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
}

data class PinDefinition(
  val id: String,
  val label: String,
  val side: PinSide,
  val offsetFraction: Float,
  val recommendedColor: WireColor,
)

enum class CdiMode(val label: String) {
  AC_CDI("AC-CDI"),
  DC_CDI("DC-CDI"),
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
  val fuseRatingAmps: Int = 15,
  val fuseBlown: Boolean = false,
  val batteryChargePct: Float = 92f,
)

@JsonClass(generateAdapter = true)
data class WireConnection(
  val id: String,
  val fromComponentId: String,
  val fromPinId: String,
  val toComponentId: String,
  val toPinId: String,
  val wireColor: WireColor = WireColor.RED,
)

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
  fun pinsFor(type: ComponentType): List<PinDefinition> = when (type) {
    ComponentType.STATOR_COIL -> listOf(
      PinDefinition("AC_OUT", "AC", PinSide.RIGHT, 0.22f, WireColor.YELLOW),
      PinDefinition("EXCITER", "EXC", PinSide.RIGHT, 0.48f, WireColor.BLACK_RED),
      PinDefinition("PICKUP", "PU", PinSide.RIGHT, 0.74f, WireColor.BLUE_YELLOW),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
    )
    ComponentType.REGULATOR_RECTIFIER -> listOf(
      PinDefinition("AC_IN", "AC", PinSide.LEFT, 0.30f, WireColor.YELLOW),
      PinDefinition("SENSE", "SNS", PinSide.LEFT, 0.70f, WireColor.WHITE),
      PinDefinition("DC_OUT", "+14V", PinSide.RIGHT, 0.35f, WireColor.RED),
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
      PinDefinition("B_IN", "B+", PinSide.LEFT, 0.42f, WireColor.BLACK),
      PinDefinition("L_OUT", "L", PinSide.RIGHT, 0.42f, WireColor.GREY),
      PinDefinition("GND", "GND", PinSide.BOTTOM, 0.50f, WireColor.GREEN),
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
    ComponentType.GROUND_BUS -> listOf(
      PinDefinition("GND", "GND", PinSide.TOP, 0.50f, WireColor.GREEN),
      PinDefinition("GND_L", "GND", PinSide.LEFT, 0.50f, WireColor.GREEN),
      PinDefinition("GND_R", "GND", PinSide.RIGHT, 0.50f, WireColor.GREEN),
    )
    ComponentType.JUNCTION_NODE -> listOf(
      PinDefinition("A", "A", PinSide.LEFT, 0.50f, WireColor.RED),
      PinDefinition("B", "B", PinSide.TOP, 0.50f, WireColor.RED),
      PinDefinition("C", "C", PinSide.RIGHT, 0.50f, WireColor.RED),
      PinDefinition("D", "D", PinSide.BOTTOM, 0.50f, WireColor.RED),
    )
  }

  fun pinOffset(component: PlacedComponent, pinId: String): Pair<Float, Float> {
    val pin = pinsFor(component.type).firstOrNull { it.id == pinId }
      ?: return component.x to component.y
    val w = component.type.widthDp
    val h = component.type.heightDp
    return when (pin.side) {
      PinSide.LEFT -> component.x to (component.y + h * pin.offsetFraction)
      PinSide.RIGHT -> (component.x + w) to (component.y + h * pin.offsetFraction)
      PinSide.TOP -> (component.x + w * pin.offsetFraction) to component.y
      PinSide.BOTTOM -> (component.x + w * pin.offsetFraction) to (component.y + h)
    }
  }
}
