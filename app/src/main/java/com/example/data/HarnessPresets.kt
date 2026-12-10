package com.example.data

import com.example.model.BeamSwitchState
import com.example.model.CdiMode
import com.example.model.ComponentType
import com.example.model.HarnessDocument
import com.example.model.IgnitionKeyState
import com.example.model.LightTechnology
import com.example.model.PlacedComponent
import com.example.model.SignalSwitchState
import com.example.model.WireColor
import com.example.model.WireConnection

object HarnessPresets {

  fun emptyCustomHarness(): HarnessDocument = HarnessDocument(
    id = "custom_new_harness",
    name = "My Custom Wiring",
    description = "Blank custom motorcycle wiring workbench — add parts, pick wire colors, and wire everything yourself.",
    bikeStyle = "Custom Build",
    components = emptyList(),
    wires = emptyList(),
  )

  fun allPresets(): List<HarnessDocument> = listOf(
    classicAcCdiCommuter(),
    dcCdiCafeRacer(),
    kickstartScrambler(),
    blankWithBattery(),
  )

  fun classicAcCdiCommuter(): HarnessDocument {
    val components = listOf(
      PlacedComponent("stator", ComponentType.STATOR_COIL, "Stator & Pickup", 40f, 60f),
      PlacedComponent("reg", ComponentType.REGULATOR_RECTIFIER, "Regulator / Rectifier", 280f, 40f),
      PlacedComponent("batt", ComponentType.BATTERY_12V, "12V AGM Battery", 510f, 40f),
      PlacedComponent("fuse", ComponentType.MAIN_FUSE, "15A Main Fuse", 710f, 52f, fuseRatingAmps = 15),
      PlacedComponent("key", ComponentType.IGNITION_SWITCH, "Key Switch", 520f, 210f, keyState = IgnitionKeyState.ON),
      PlacedComponent("kill", ComponentType.KILL_SWITCH, "Kill Switch", 290f, 210f, killSwitchRun = true),
      PlacedComponent("cdi", ComponentType.CDI_UNIT, "AC-CDI Unit", 40f, 260f, cdiMode = CdiMode.AC_CDI),
      PlacedComponent("coil", ComponentType.IGNITION_COIL, "HT Coil & Plug", 280f, 360f),
      PlacedComponent("start_btn", ComponentType.PUSH_BUTTON, "Start Button", 710f, 165f),
      PlacedComponent("start_relay", ComponentType.RELAY_4PIN, "Starter Relay", 900f, 40f),
      PlacedComponent("starter", ComponentType.STARTER_MOTOR, "Starter Motor", 1100f, 40f),
      PlacedComponent("acc_bus", ComponentType.JUNCTION_NODE, "+12V ACC Bus", 720f, 330f),
      PlacedComponent("flasher", ComponentType.FLASHER_RELAY, "Flasher Relay", 920f, 180f),
      PlacedComponent("sig_sw", ComponentType.SIGNAL_SWITCH, "Turn Signal Sw", 1120f, 180f, signalSwitchState = SignalSwitchState.LEFT),
      PlacedComponent("sig_l", ComponentType.TURN_SIGNAL_L, "Left Signal", 1340f, 110f),
      PlacedComponent("sig_r", ComponentType.TURN_SIGNAL_R, "Right Signal", 1340f, 240f),
      PlacedComponent("beam_sw", ComponentType.HEADLIGHT_SWITCH, "Headlight Switch", 920f, 340f, beamSwitchState = BeamSwitchState.LOW),
      PlacedComponent("headlight", ComponentType.HEADLIGHT, "Headlight 35W", 1160f, 350f),
      PlacedComponent("brake_sw", ComponentType.BRAKE_SWITCH, "Brake Switch", 920f, 500f, brakePressed = false),
      PlacedComponent("taillight", ComponentType.TAILLIGHT, "Tail / Brake", 1160f, 500f),
      PlacedComponent("horn_btn", ComponentType.PUSH_BUTTON, "Horn Button", 560f, 510f),
      PlacedComponent("horn", ComponentType.HORN, "12V Horn", 740f, 510f),
      PlacedComponent("gnd_left", ComponentType.GROUND_BUS, "Engine Ground", 180f, 520f),
      PlacedComponent("gnd_right", ComponentType.GROUND_BUS, "Frame Ground", 1040f, 670f),
      PlacedComponent("gnd_mid", ComponentType.GROUND_BUS, "Subframe Ground", 420f, 640f),
    )

    val wires = listOf(
      WireConnection("w1", "stator", "AC_OUT", "reg", "AC_IN", WireColor.YELLOW),
      WireConnection("w2", "stator", "AC_OUT", "reg", "SENSE", WireColor.WHITE),
      WireConnection("w3", "stator", "EXCITER", "cdi", "AC_PWR", WireColor.BLACK_RED),
      WireConnection("w4", "stator", "PICKUP", "cdi", "PICKUP", WireColor.BLUE_YELLOW),
      WireConnection("w5", "stator", "GND", "gnd_left", "GND", WireColor.GREEN),

      WireConnection("w6", "reg", "DC_OUT", "batt", "POS", WireColor.RED),
      WireConnection("w7", "reg", "GND", "gnd_left", "GND", WireColor.GREEN),
      WireConnection("w8", "batt", "POS", "fuse", "IN", WireColor.RED),
      WireConnection("w9", "batt", "POS", "start_relay", "COM_30", WireColor.RED),
      WireConnection("w10", "batt", "NEG", "gnd_mid", "GND", WireColor.GREEN),
      WireConnection("w11", "fuse", "OUT", "key", "BAT", WireColor.RED),

      WireConnection("w12", "key", "KILL", "cdi", "KILL", WireColor.BLACK_WHITE),
      WireConnection("w13", "kill", "CDI_KILL", "cdi", "KILL", WireColor.BLACK_WHITE),
      WireConnection("w14", "key", "GND", "gnd_mid", "GND", WireColor.GREEN),
      WireConnection("w15", "kill", "GND", "gnd_left", "GND", WireColor.GREEN),
      WireConnection("w16", "cdi", "COIL_OUT", "coil", "PRIMARY", WireColor.BLACK_YELLOW),
      WireConnection("w17", "cdi", "GND", "gnd_left", "GND", WireColor.GREEN),
      WireConnection("w18", "coil", "GND", "gnd_left", "GND", WireColor.GREEN),

      WireConnection("w19", "key", "ACC", "acc_bus", "A", WireColor.BLACK),
      WireConnection("w20", "acc_bus", "B", "start_btn", "IN", WireColor.BLACK),
      WireConnection("w21", "start_btn", "OUT", "start_relay", "COIL_85", WireColor.YELLOW),
      WireConnection("w21b", "start_relay", "COIL_86", "gnd_mid", "GND", WireColor.GREEN),
      WireConnection("w21c", "start_relay", "NO_87", "starter", "POS", WireColor.RED),
      WireConnection("w21d", "starter", "GND", "gnd_right", "GND", WireColor.GREEN),

      WireConnection("w22", "acc_bus", "C", "flasher", "B_IN", WireColor.BLACK),
      WireConnection("w23", "flasher", "L_OUT", "sig_sw", "IN", WireColor.GREY),
      WireConnection("w24", "flasher", "GND", "gnd_right", "GND", WireColor.GREEN),
      WireConnection("w25", "sig_sw", "LEFT", "sig_l", "POS", WireColor.ORANGE),
      WireConnection("w26", "sig_sw", "RIGHT", "sig_r", "POS", WireColor.LIGHT_BLUE),
      WireConnection("w27", "sig_l", "GND", "gnd_right", "GND", WireColor.GREEN),
      WireConnection("w28", "sig_r", "GND", "gnd_right", "GND", WireColor.GREEN),

      WireConnection("w29", "acc_bus", "C", "beam_sw", "IN", WireColor.BLACK),
      WireConnection("w30", "beam_sw", "LO", "headlight", "LO", WireColor.WHITE),
      WireConnection("w31", "beam_sw", "HI", "headlight", "HI", WireColor.BLUE),
      WireConnection("w32", "headlight", "GND", "gnd_right", "GND", WireColor.GREEN),

      WireConnection("w33", "acc_bus", "D", "brake_sw", "IN", WireColor.BLACK),
      WireConnection("w34", "acc_bus", "D", "taillight", "TAIL", WireColor.BROWN),
      WireConnection("w35", "brake_sw", "OUT", "taillight", "BRAKE", WireColor.GREEN_YELLOW),
      WireConnection("w36", "taillight", "GND", "gnd_right", "GND", WireColor.GREEN),

      WireConnection("w37", "acc_bus", "D", "horn_btn", "IN", WireColor.BLACK),
      WireConnection("w37b", "horn_btn", "OUT", "horn", "IN", WireColor.BLACK),
      WireConnection("w38", "horn", "GND", "gnd_mid", "GND", WireColor.GREEN),
    )

    return HarnessDocument(
      id = "preset_classic_ac_cdi",
      name = "Classic AC-CDI Commuter",
      description = "Full reference harness: AC-CDI, stator charging, 4-pin starter relay + push button, flasher signals, hi/lo beam, brake & horn.",
      bikeStyle = "AC-CDI 125–250cc",
      components = components,
      wires = wires,
    )
  }

  fun dcCdiCafeRacer(): HarnessDocument {
    val components = listOf(
      PlacedComponent("stator", ComponentType.STATOR_COIL, "Stator & Pickup", 40f, 80f),
      PlacedComponent("reg", ComponentType.REGULATOR_RECTIFIER, "Regulator / Rectifier", 270f, 60f),
      PlacedComponent("batt", ComponentType.BATTERY_12V, "12V Lithium Pack", 490f, 60f),
      PlacedComponent("fuse", ComponentType.MAIN_FUSE, "15A Main Fuse", 680f, 70f, fuseRatingAmps = 15),
      PlacedComponent("key", ComponentType.IGNITION_SWITCH, "Toggle Key Sw", 500f, 230f, keyState = IgnitionKeyState.ON),
      PlacedComponent("acc_bus", ComponentType.JUNCTION_NODE, "Switched +12V", 700f, 240f),
      PlacedComponent("cdi", ComponentType.CDI_UNIT, "DC-CDI Unit", 270f, 260f, cdiMode = CdiMode.DC_CDI),
      PlacedComponent("kill", ComponentType.KILL_SWITCH, "Bar Kill Sw", 60f, 270f, killSwitchRun = true),
      PlacedComponent("coil", ComponentType.IGNITION_COIL, "HT Coil & Plug", 490f, 400f),
      PlacedComponent("beam_sw", ComponentType.HEADLIGHT_SWITCH, "Beam Switch", 880f, 120f, beamSwitchState = BeamSwitchState.HIGH),
      PlacedComponent("headlight", ComponentType.HEADLIGHT, "Round Halo Headlight", 1100f, 120f),
      PlacedComponent("brake_sw", ComponentType.BRAKE_SWITCH, "Brake Switch", 880f, 300f),
      PlacedComponent("taillight", ComponentType.TAILLIGHT, "LED Strip Tail", 1100f, 300f, lightTech = LightTechnology.LED),
      PlacedComponent("gnd_a", ComponentType.GROUND_BUS, "Engine GND", 260f, 490f),
      PlacedComponent("gnd_b", ComponentType.GROUND_BUS, "Chassis GND", 960f, 490f),
    )

    val wires = listOf(
      WireConnection("dc1", "stator", "AC_OUT", "reg", "AC_IN", WireColor.YELLOW),
      WireConnection("dc2", "stator", "PICKUP", "cdi", "PICKUP", WireColor.BLUE_YELLOW),
      WireConnection("dc3", "stator", "GND", "gnd_a", "GND", WireColor.GREEN),
      WireConnection("dc4", "reg", "DC_OUT", "batt", "POS", WireColor.RED),
      WireConnection("dc5", "reg", "GND", "gnd_a", "GND", WireColor.GREEN),
      WireConnection("dc6", "batt", "POS", "fuse", "IN", WireColor.RED),
      WireConnection("dc7", "batt", "NEG", "gnd_a", "GND", WireColor.GREEN),
      WireConnection("dc8", "fuse", "OUT", "key", "BAT", WireColor.RED),
      WireConnection("dc9", "key", "ACC", "acc_bus", "A", WireColor.BLACK),
      WireConnection("dc10", "acc_bus", "D", "cdi", "AC_PWR", WireColor.RED),
      WireConnection("dc11", "kill", "CDI_KILL", "cdi", "KILL", WireColor.BLACK_WHITE),
      WireConnection("dc12", "kill", "GND", "gnd_a", "GND", WireColor.GREEN),
      WireConnection("dc13", "cdi", "COIL_OUT", "coil", "PRIMARY", WireColor.BLACK_YELLOW),
      WireConnection("dc14", "cdi", "GND", "gnd_a", "GND", WireColor.GREEN),
      WireConnection("dc15", "coil", "GND", "gnd_a", "GND", WireColor.GREEN),
      WireConnection("dc16", "acc_bus", "C", "beam_sw", "IN", WireColor.BLACK),
      WireConnection("dc17", "beam_sw", "LO", "headlight", "LO", WireColor.WHITE),
      WireConnection("dc18", "beam_sw", "HI", "headlight", "HI", WireColor.BLUE),
      WireConnection("dc19", "headlight", "GND", "gnd_b", "GND", WireColor.GREEN),
      WireConnection("dc20", "acc_bus", "C", "brake_sw", "IN", WireColor.BLACK),
      WireConnection("dc21", "acc_bus", "C", "taillight", "TAIL", WireColor.BROWN),
      WireConnection("dc22", "brake_sw", "OUT", "taillight", "BRAKE", WireColor.GREEN_YELLOW),
      WireConnection("dc23", "taillight", "GND", "gnd_b", "GND", WireColor.GREEN),
    )

    return HarnessDocument(
      id = "preset_dc_cdi_cafe",
      name = "DC-CDI Cafe Racer",
      description = "Battery-powered DC-CDI ignition with high-beam headlamp and minimal custom cafe racer harness.",
      bikeStyle = "DC-CDI Custom",
      components = components,
      wires = wires,
    )
  }

  fun kickstartScrambler(): HarnessDocument {
    val components = listOf(
      PlacedComponent("stator", ComponentType.STATOR_COIL, "Magneto Stator", 60f, 140f),
      PlacedComponent("cdi", ComponentType.CDI_UNIT, "AC-CDI Box", 310f, 160f, cdiMode = CdiMode.AC_CDI),
      PlacedComponent("kill", ComponentType.KILL_SWITCH, "Kill Button", 310f, 340f, killSwitchRun = true),
      PlacedComponent("coil", ComponentType.IGNITION_COIL, "HT Coil & Plug", 550f, 170f),
      PlacedComponent("beam_sw", ComponentType.HEADLIGHT_SWITCH, "AC Light Sw", 310f, 20f, beamSwitchState = BeamSwitchState.LOW),
      PlacedComponent("headlight", ComponentType.HEADLIGHT, "AC Headlight", 560f, 20f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "Frame Ground", 320f, 480f),
    )

    val wires = listOf(
      WireConnection("ks1", "stator", "EXCITER", "cdi", "AC_PWR", WireColor.BLACK_RED),
      WireConnection("ks2", "stator", "PICKUP", "cdi", "PICKUP", WireColor.BLUE_YELLOW),
      WireConnection("ks3", "stator", "AC_OUT", "beam_sw", "IN", WireColor.YELLOW),
      WireConnection("ks4", "beam_sw", "LO", "headlight", "LO", WireColor.WHITE),
      WireConnection("ks5", "beam_sw", "HI", "headlight", "HI", WireColor.BLUE),
      WireConnection("ks6", "headlight", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("ks7", "kill", "CDI_KILL", "cdi", "KILL", WireColor.BLACK_WHITE),
      WireConnection("ks8", "kill", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("ks9", "cdi", "COIL_OUT", "coil", "PRIMARY", WireColor.BLACK_YELLOW),
      WireConnection("ks10", "cdi", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("ks11", "coil", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("ks12", "stator", "GND", "gnd", "GND", WireColor.GREEN),
    )

    return HarnessDocument(
      id = "preset_kickstart_scrambler",
      name = "Kickstart Scrambler (No Battery)",
      description = "Pure magneto AC-CDI dirt/scrambler setup with AC headlight and kill switch — kick to fire!",
      bikeStyle = "Magneto Kickstart",
      components = components,
      wires = wires,
    )
  }

  fun blankWithBattery(): HarnessDocument = HarnessDocument(
    id = "preset_blank_battery",
    name = "Starter Kit (Battery + Fuse + Ground)",
    description = "Battery, 15A Fuse, and Chassis Ground placed so you can wire relays, push buttons, and lights right away.",
    bikeStyle = "Starter Kit",
    components = listOf(
      PlacedComponent("batt_1", ComponentType.BATTERY_12V, "12V Battery", 80f, 120f),
      PlacedComponent("fuse_1", ComponentType.MAIN_FUSE, "15A Main Fuse", 280f, 130f, fuseRatingAmps = 15),
      PlacedComponent("gnd_1", ComponentType.GROUND_BUS, "Chassis Ground", 95f, 310f),
    ),
    wires = emptyList(),
  )
}
