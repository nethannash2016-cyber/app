package com.example.data

import com.example.model.BeamSwitchState
import com.example.model.CdiMode
import com.example.model.ComponentType
import com.example.model.HarnessDocument
import com.example.model.IgnitionKeyState
import com.example.model.LightTechnology
import com.example.model.PlacedComponent
import com.example.model.SignalSwitchState
import com.example.model.StatorType
import com.example.model.WireColor
import com.example.model.WireConnection
import com.example.model.WireGauge

data class PrebuildAssembly(
  val id: String,
  val name: String,
  val category: String,
  val description: String,
  val components: List<PlacedComponent>,
  val wires: List<WireConnection>,
)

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
    customStreetTrackerPrebuild(),
    classicAcCdiCommuter(),
    dcCdiCafeRacer(),
    kickstartScrambler(),
    blankWithBattery(),
  )

  fun allCustomPrebuildHarnesses(): List<HarnessDocument> = listOf(
    customStreetTrackerPrebuild(),
    customAdventureAuxPrebuild(),
  )

  fun allPrebuildAssemblies(): List<PrebuildAssembly> = listOf(
    PrebuildAssembly(
      id = "pb_ac_ignition",
      name = "AC-CDI Ignition Pack",
      category = "Ignition",
      description = "5-Wire Stator + 5P AC-CDI + HT Spark Coil + Kill Switch + GND, pre-wired and ready to spark.",
      components = listOf(
        PlacedComponent("pb_stator", ComponentType.STATOR_COIL, "5W Stator", 0f, 0f, statorType = StatorType.FIVE_WIRE_HALF_WAVE),
        PlacedComponent("pb_cdi", ComponentType.CDI_UNIT, "5P AC-CDI", 230f, 30f, cdiMode = CdiMode.AC_CDI),
        PlacedComponent("pb_kill", ComponentType.KILL_SWITCH, "Kill Switch", 230f, 200f, killSwitchRun = true),
        PlacedComponent("pb_coil", ComponentType.IGNITION_COIL, "HT Coil", 450f, 30f),
        PlacedComponent("pb_gnd", ComponentType.GROUND_BUS, "Ign GND", 240f, 330f),
      ),
      wires = listOf(
        WireConnection("pw1", "pb_stator", "EXCITER", "pb_cdi", "AC_PWR", WireColor.BLACK_RED, WireGauge.AWG_20),
        WireConnection("pw2", "pb_stator", "PICKUP", "pb_cdi", "PICKUP", WireColor.BLUE_YELLOW, WireGauge.AWG_20),
        WireConnection("pw3", "pb_kill", "CDI_KILL", "pb_cdi", "KILL", WireColor.BLACK_WHITE, WireGauge.AWG_20),
        WireConnection("pw4", "pb_cdi", "COIL_OUT", "pb_coil", "PRIMARY", WireColor.BLACK_YELLOW, WireGauge.AWG_18),
        WireConnection("pw5", "pb_stator", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_14),
        WireConnection("pw6", "pb_cdi", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_18),
        WireConnection("pw7", "pb_kill", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_20),
        WireConnection("pw8", "pb_coil", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_16),
      ),
    ),
    PrebuildAssembly(
      id = "pb_charging_bus",
      name = "12V Charging & Key Bus",
      category = "Power & Charge",
      description = "Full-Wave Regulator + 12V Battery + 15A Fuse + Ignition Key + +12V ACC Bus + GND.",
      components = listOf(
        PlacedComponent("pb_reg", ComponentType.REGULATOR_RECTIFIER, "Reg/Rec", 0f, 0f),
        PlacedComponent("pb_bat", ComponentType.BATTERY_12V, "12V Battery", 210f, 0f),
        PlacedComponent("pb_fuse", ComponentType.MAIN_FUSE, "15A Fuse", 410f, 10f, fuseRatingAmps = 15),
        PlacedComponent("pb_key", ComponentType.IGNITION_SWITCH, "Key Switch", 410f, 150f, keyState = IgnitionKeyState.ON),
        PlacedComponent("pb_acc", ComponentType.JUNCTION_NODE, "+12V ACC", 620f, 160f),
        PlacedComponent("pb_gnd", ComponentType.GROUND_BUS, "Power GND", 110f, 200f),
      ),
      wires = listOf(
        WireConnection("pw1", "pb_reg", "DC_OUT", "pb_bat", "POS", WireColor.RED, WireGauge.AWG_14),
        WireConnection("pw2", "pb_bat", "POS", "pb_fuse", "IN", WireColor.RED, WireGauge.AWG_14),
        WireConnection("pw3", "pb_fuse", "OUT", "pb_key", "BAT", WireColor.RED, WireGauge.AWG_14),
        WireConnection("pw4", "pb_key", "ACC", "pb_acc", "A", WireColor.BLACK, WireGauge.AWG_14),
        WireConnection("pw5", "pb_reg", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_14),
        WireConnection("pw6", "pb_bat", "NEG", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_8),
        WireConnection("pw7", "pb_key", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_18),
      ),
    ),
    PrebuildAssembly(
      id = "pb_starter_pack",
      name = "Starter Solenoid Pack",
      category = "Cranking",
      description = "High-amp Starter Solenoid Relay + E-Start Button + Starter Motor with 8 AWG cables.",
      components = listOf(
        PlacedComponent("pb_btn", ComponentType.PUSH_BUTTON, "E-Start Btn", 0f, 0f),
        PlacedComponent("pb_rly", ComponentType.STARTER_RELAY, "Starter Solenoid", 200f, 0f),
        PlacedComponent("pb_mtr", ComponentType.STARTER_MOTOR, "Starter Motor", 420f, 0f),
        PlacedComponent("pb_gnd", ComponentType.GROUND_BUS, "Starter GND", 310f, 160f),
      ),
      wires = listOf(
        WireConnection("pw1", "pb_btn", "OUT", "pb_rly", "SW_85", WireColor.YELLOW_RED, WireGauge.AWG_18),
        WireConnection("pw2", "pb_rly", "MTR_87", "pb_mtr", "POS", WireColor.RED, WireGauge.AWG_8),
        WireConnection("pw3", "pb_rly", "GND_86", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_18),
        WireConnection("pw4", "pb_mtr", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_8),
      ),
    ),
    PrebuildAssembly(
      id = "pb_signal_cluster",
      name = "Signals + Flasher + Dash Indicator",
      category = "Lights & Loads",
      description = "2-Wire Electronic Flasher + L/R Signal Switch + Front/Rear Blinkers + Signal Light Indicator.",
      components = listOf(
        PlacedComponent("pb_fl", ComponentType.FLASHER_RELAY, "2P Flasher", 0f, 60f),
        PlacedComponent("pb_sw", ComponentType.SIGNAL_SWITCH, "Signal Sw", 190f, 60f, signalSwitchState = SignalSwitchState.LEFT),
        PlacedComponent("pb_sl", ComponentType.TURN_SIGNAL_L, "Left Signal", 390f, 0f, lightTech = LightTechnology.LED),
        PlacedComponent("pb_sr", ComponentType.TURN_SIGNAL_R, "Right Signal", 390f, 130f, lightTech = LightTechnology.LED),
        PlacedComponent("pb_ind_l", ComponentType.SIGNAL_INDICATOR_L, "Left Sig Ind", 580f, 0f, lightTech = LightTechnology.LED),
        PlacedComponent("pb_ind_r", ComponentType.SIGNAL_INDICATOR_R, "Right Sig Ind", 580f, 130f, lightTech = LightTechnology.LED),
        PlacedComponent("pb_gnd", ComponentType.GROUND_BUS, "Signal GND", 200f, 300f),
      ),
      wires = listOf(
        WireConnection("pw1", "pb_fl", "L_OUT", "pb_sw", "IN", WireColor.GREY, WireGauge.AWG_18),
        WireConnection("pw2", "pb_sw", "LEFT", "pb_sl", "POS", WireColor.ORANGE, WireGauge.AWG_18),
        WireConnection("pw3", "pb_sw", "RIGHT", "pb_sr", "POS", WireColor.LIGHT_BLUE, WireGauge.AWG_18),
        WireConnection("pw4", "pb_sw", "LEFT", "pb_ind_l", "POS", WireColor.ORANGE, WireGauge.AWG_20),
        WireConnection("pw5", "pb_sw", "RIGHT", "pb_ind_r", "POS", WireColor.LIGHT_BLUE, WireGauge.AWG_20),
        WireConnection("pw6", "pb_sl", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_18),
        WireConnection("pw7", "pb_sr", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_18),
        WireConnection("pw8", "pb_ind_l", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_20),
        WireConnection("pw9", "pb_ind_r", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_20),
      ),
    ),
    PrebuildAssembly(
      id = "pb_headlight_dash",
      name = "Headlight + Hi-Beam & Dash Light",
      category = "Lights & Loads",
      description = "Hi/Lo Beam Switch + 35W Headlight + Blue Hi Beam Indicator + Backlit Dashboard Light.",
      components = listOf(
        PlacedComponent("pb_bsw", ComponentType.HEADLIGHT_SWITCH, "Beam Switch", 0f, 60f, beamSwitchState = BeamSwitchState.HIGH),
        PlacedComponent("pb_hl", ComponentType.HEADLIGHT, "Headlight 35W", 220f, 0f),
        PlacedComponent("pb_hi", ComponentType.HIGH_BEAM_INDICATOR, "Hi Beam Ind", 220f, 140f, lightTech = LightTechnology.LED),
        PlacedComponent("pb_dash", ComponentType.DASHBOARD_LIGHT, "Dash Light", 0f, 210f, lightTech = LightTechnology.LED),
        PlacedComponent("pb_gnd", ComponentType.GROUND_BUS, "Front GND", 230f, 280f),
      ),
      wires = listOf(
        WireConnection("pw1", "pb_bsw", "LO", "pb_hl", "LO", WireColor.WHITE, WireGauge.AWG_16),
        WireConnection("pw2", "pb_bsw", "HI", "pb_hl", "HI", WireColor.BLUE, WireGauge.AWG_16),
        WireConnection("pw3", "pb_bsw", "HI", "pb_hi", "IN", WireColor.BLUE, WireGauge.AWG_20),
        WireConnection("pw4", "pb_hl", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_16),
        WireConnection("pw5", "pb_hi", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_20),
        WireConnection("pw6", "pb_dash", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_20),
      ),
    ),
    PrebuildAssembly(
      id = "pb_meter_pod",
      name = "Cockpit Meter & Tach Pod",
      category = "Meters",
      description = "Voltmeter + Tachometer + Dashboard Illumination Light wired to shared GND.",
      components = listOf(
        PlacedComponent("pb_vm", ComponentType.VOLTMETER, "Voltmeter", 0f, 0f),
        PlacedComponent("pb_tach", ComponentType.TACHOMETER, "Tachometer", 200f, 0f),
        PlacedComponent("pb_dash", ComponentType.DASHBOARD_LIGHT, "Dash Light", 400f, 10f, lightTech = LightTechnology.LED),
        PlacedComponent("pb_gnd", ComponentType.GROUND_BUS, "Cockpit GND", 210f, 160f),
      ),
      wires = listOf(
        WireConnection("pw1", "pb_vm", "NEG", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_20),
        WireConnection("pw2", "pb_tach", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_20),
        WireConnection("pw3", "pb_dash", "GND", "pb_gnd", "GND", WireColor.GREEN, WireGauge.AWG_20),
      ),
    ),
  )

  fun customStreetTrackerPrebuild(): HarnessDocument {
    val components = listOf(
      PlacedComponent("stator", ComponentType.STATOR_COIL, "5W Stator", 40f, 60f, statorType = StatorType.FIVE_WIRE_HALF_WAVE, groupId = "grp_ign", groupName = "Ignition"),
      PlacedComponent("cdi", ComponentType.CDI_UNIT, "5P AC-CDI", 260f, 160f, cdiMode = CdiMode.AC_CDI, groupId = "grp_ign", groupName = "Ignition"),
      PlacedComponent("kill", ComponentType.KILL_SWITCH, "Kill Switch", 40f, 250f, killSwitchRun = true, groupId = "grp_ign", groupName = "Ignition"),
      PlacedComponent("coil", ComponentType.IGNITION_COIL, "HT Coil", 470f, 220f, groupId = "grp_ign", groupName = "Ignition"),

      PlacedComponent("reg", ComponentType.REGULATOR_RECTIFIER, "Reg/Rec", 270f, 20f, groupId = "grp_pwr", groupName = "Power Bus"),
      PlacedComponent("batt", ComponentType.BATTERY_12V, "12V Battery", 480f, 20f, groupId = "grp_pwr", groupName = "Power Bus"),
      PlacedComponent("fuse", ComponentType.MAIN_FUSE, "15A Fuse", 670f, 32f, fuseRatingAmps = 15, groupId = "grp_pwr", groupName = "Power Bus"),
      PlacedComponent("key", ComponentType.IGNITION_SWITCH, "Key Switch", 670f, 150f, keyState = IgnitionKeyState.ON, groupId = "grp_pwr", groupName = "Power Bus"),
      PlacedComponent("acc_bus", ComponentType.JUNCTION_NODE, "+12V ACC Bus", 860f, 160f, groupId = "grp_pwr", groupName = "Power Bus"),

      PlacedComponent("start_btn", ComponentType.PUSH_BUTTON, "E-Start", 860f, 30f, groupId = "grp_start", groupName = "Starter"),
      PlacedComponent("start_rly", ComponentType.STARTER_RELAY, "Solenoid", 1040f, 20f, groupId = "grp_start", groupName = "Starter"),
      PlacedComponent("starter", ComponentType.STARTER_MOTOR, "Starter Motor", 1230f, 20f, groupId = "grp_start", groupName = "Starter"),

      PlacedComponent("flasher", ComponentType.FLASHER_RELAY, "2P Flasher", 1040f, 170f, groupId = "grp_sig", groupName = "Signals"),
      PlacedComponent("sig_sw", ComponentType.SIGNAL_SWITCH, "Turn Switch", 1230f, 170f, signalSwitchState = SignalSwitchState.LEFT, groupId = "grp_sig", groupName = "Signals"),
      PlacedComponent("sig_l", ComponentType.TURN_SIGNAL_L, "Left Signal", 1440f, 90f, lightTech = LightTechnology.LED, groupId = "grp_sig", groupName = "Signals"),
      PlacedComponent("sig_r", ComponentType.TURN_SIGNAL_R, "Right Signal", 1440f, 210f, lightTech = LightTechnology.LED, groupId = "grp_sig", groupName = "Signals"),
      PlacedComponent("sig_ind_l", ComponentType.SIGNAL_INDICATOR_L, "Left Sig Ind", 1440f, 325f, lightTech = LightTechnology.LED, groupId = "grp_dash", groupName = "Cockpit"),
      PlacedComponent("sig_ind_r", ComponentType.SIGNAL_INDICATOR_R, "Right Sig Ind", 1600f, 325f, lightTech = LightTechnology.LED, groupId = "grp_dash", groupName = "Cockpit"),

      PlacedComponent("beam_sw", ComponentType.HEADLIGHT_SWITCH, "Beam Switch", 1040f, 330f, beamSwitchState = BeamSwitchState.HIGH, groupId = "grp_light", groupName = "Lighting"),
      PlacedComponent("headlight", ComponentType.HEADLIGHT, "Headlight 35W", 1240f, 330f, groupId = "grp_light", groupName = "Lighting"),
      PlacedComponent("hi_ind", ComponentType.HIGH_BEAM_INDICATOR, "Hi Beam Ind", 1440f, 460f, lightTech = LightTechnology.LED, groupId = "grp_dash", groupName = "Cockpit"),
      PlacedComponent("dash_lt", ComponentType.DASHBOARD_LIGHT, "Dashboard Light", 1240f, 470f, lightTech = LightTechnology.LED, groupId = "grp_dash", groupName = "Cockpit"),
      PlacedComponent("tach", ComponentType.TACHOMETER, "Tachometer", 670f, 320f, groupId = "grp_dash", groupName = "Cockpit"),

      PlacedComponent("gnd_1", ComponentType.GROUND_BUS, "Engine GND", 260f, 400f),
      PlacedComponent("gnd_2", ComponentType.GROUND_BUS, "Cockpit GND", 1120f, 600f),
    )

    val wires = listOf(
      WireConnection("st1", "stator", "AC_OUT", "reg", "AC_IN", WireColor.YELLOW, WireGauge.AWG_14),
      WireConnection("st2", "stator", "CHARGE", "reg", "SENSE", WireColor.WHITE, WireGauge.AWG_14),
      WireConnection("st3", "stator", "EXCITER", "cdi", "AC_PWR", WireColor.BLACK_RED, WireGauge.AWG_20),
      WireConnection("st4", "stator", "PICKUP", "cdi", "PICKUP", WireColor.BLUE_YELLOW, WireGauge.AWG_20),
      WireConnection("st5", "stator", "GND", "gnd_1", "GND", WireColor.GREEN, WireGauge.AWG_14),

      WireConnection("st6", "reg", "DC_OUT", "batt", "POS", WireColor.RED, WireGauge.AWG_14),
      WireConnection("st7", "reg", "GND", "gnd_1", "GND", WireColor.GREEN, WireGauge.AWG_14),
      WireConnection("st8", "batt", "POS", "fuse", "IN", WireColor.RED, WireGauge.AWG_14),
      WireConnection("st9", "batt", "NEG", "gnd_1", "GND", WireColor.GREEN, WireGauge.AWG_8),
      WireConnection("st10", "batt", "POS", "start_rly", "BAT_30", WireColor.RED, WireGauge.AWG_8),
      WireConnection("st11", "fuse", "OUT", "key", "BAT", WireColor.RED, WireGauge.AWG_14),
      WireConnection("st12", "key", "ACC", "acc_bus", "A", WireColor.BLACK, WireGauge.AWG_14),
      WireConnection("st13", "key", "KILL", "cdi", "KILL", WireColor.BLACK_WHITE, WireGauge.AWG_20),
      WireConnection("st14", "key", "GND", "gnd_1", "GND", WireColor.GREEN, WireGauge.AWG_18),
      WireConnection("st15", "kill", "CDI_KILL", "cdi", "KILL", WireColor.BLACK_WHITE, WireGauge.AWG_20),
      WireConnection("st16", "kill", "GND", "gnd_1", "GND", WireColor.GREEN, WireGauge.AWG_20),
      WireConnection("st17", "cdi", "COIL_OUT", "coil", "PRIMARY", WireColor.BLACK_YELLOW, WireGauge.AWG_18),
      WireConnection("st18", "cdi", "GND", "gnd_1", "GND", WireColor.GREEN, WireGauge.AWG_18),
      WireConnection("st19", "coil", "GND", "gnd_1", "GND", WireColor.GREEN, WireGauge.AWG_16),

      WireConnection("st20", "acc_bus", "B", "start_btn", "IN", WireColor.BLACK, WireGauge.AWG_18),
      WireConnection("st21", "start_btn", "OUT", "start_rly", "SW_85", WireColor.YELLOW_RED, WireGauge.AWG_18),
      WireConnection("st22", "start_rly", "GND_86", "gnd_2", "GND", WireColor.GREEN, WireGauge.AWG_18),
      WireConnection("st23", "start_rly", "MTR_87", "starter", "POS", WireColor.RED, WireGauge.AWG_8),
      WireConnection("st24", "starter", "GND", "gnd_2", "GND", WireColor.GREEN, WireGauge.AWG_8),

      WireConnection("st25", "acc_bus", "C", "flasher", "B_IN", WireColor.BLACK, WireGauge.AWG_18),
      WireConnection("st26", "flasher", "L_OUT", "sig_sw", "IN", WireColor.GREY, WireGauge.AWG_18),
      WireConnection("st27", "sig_sw", "LEFT", "sig_l", "POS", WireColor.ORANGE, WireGauge.AWG_18),
      WireConnection("st28", "sig_sw", "RIGHT", "sig_r", "POS", WireColor.LIGHT_BLUE, WireGauge.AWG_18),
      WireConnection("st29", "sig_sw", "LEFT", "sig_ind_l", "POS", WireColor.ORANGE, WireGauge.AWG_20),
      WireConnection("st30", "sig_sw", "RIGHT", "sig_ind_r", "POS", WireColor.LIGHT_BLUE, WireGauge.AWG_20),
      WireConnection("st31", "sig_l", "GND", "gnd_2", "GND", WireColor.GREEN, WireGauge.AWG_18),
      WireConnection("st32", "sig_r", "GND", "gnd_2", "GND", WireColor.GREEN, WireGauge.AWG_18),
      WireConnection("st33", "sig_ind_l", "GND", "gnd_2", "GND", WireColor.GREEN, WireGauge.AWG_20),
      WireConnection("st33b", "sig_ind_r", "GND", "gnd_2", "GND", WireColor.GREEN, WireGauge.AWG_20),

      WireConnection("st34", "acc_bus", "D", "beam_sw", "IN", WireColor.BLACK, WireGauge.AWG_16),
      WireConnection("st35", "beam_sw", "LO", "headlight", "LO", WireColor.WHITE, WireGauge.AWG_16),
      WireConnection("st36", "beam_sw", "HI", "headlight", "HI", WireColor.BLUE, WireGauge.AWG_16),
      WireConnection("st37", "beam_sw", "HI", "hi_ind", "IN", WireColor.BLUE, WireGauge.AWG_20),
      WireConnection("st38", "headlight", "GND", "gnd_2", "GND", WireColor.GREEN, WireGauge.AWG_16),
      WireConnection("st39", "hi_ind", "GND", "gnd_2", "GND", WireColor.GREEN, WireGauge.AWG_20),

      WireConnection("st40", "acc_bus", "D", "dash_lt", "PWR", WireColor.BROWN, WireGauge.AWG_20),
      WireConnection("st41", "dash_lt", "GND", "gnd_2", "GND", WireColor.GREEN, WireGauge.AWG_20),
      WireConnection("st42", "acc_bus", "D", "tach", "PWR", WireColor.RED, WireGauge.AWG_20),
      WireConnection("st43", "stator", "PICKUP", "tach", "SIG", WireColor.PURPLE, WireGauge.AWG_20),
      WireConnection("st44", "tach", "GND", "gnd_1", "GND", WireColor.GREEN, WireGauge.AWG_20),
    )

    return HarnessDocument(
      id = "preset_custom_street_tracker",
      name = "Street Tracker Custom Prebuild",
      description = "Grouped custom build with 5W Stator, AC-CDI, E-Starter, Tachometer, Dashboard Light, Signal & Hi-Beam Indicators.",
      bikeStyle = "Custom Prebuild",
      components = components,
      wires = wires,
    )
  }

  fun customAdventureAuxPrebuild(): HarnessDocument {
    val components = listOf(
      PlacedComponent("batt", ComponentType.BATTERY_12V, "12V Battery", 60f, 80f, groupId = "grp_pwr", groupName = "Power"),
      PlacedComponent("fuse", ComponentType.MAIN_FUSE, "20A Main Fuse", 250f, 92f, fuseRatingAmps = 20, groupId = "grp_pwr", groupName = "Power"),
      PlacedComponent("key", ComponentType.IGNITION_SWITCH, "Key Switch", 440f, 80f, keyState = IgnitionKeyState.ON, groupId = "grp_pwr", groupName = "Power"),
      PlacedComponent("acc", ComponentType.JUNCTION_NODE, "+12V ACC Bus", 640f, 95f, groupId = "grp_pwr", groupName = "Power"),

      PlacedComponent("beam_sw", ComponentType.HEADLIGHT_SWITCH, "Aux Beam Sw", 820f, 30f, beamSwitchState = BeamSwitchState.HIGH, groupId = "grp_aux", groupName = "Aux Pods"),
      PlacedComponent("aux_rly", ComponentType.RELAY_4PIN, "Aux 4P Relay", 1020f, 30f, groupId = "grp_aux", groupName = "Aux Pods"),
      PlacedComponent("aux_lt", ComponentType.AUX_LIGHT, "Twin Aux Pods", 1230f, 30f, lightTech = LightTechnology.LED, groupId = "grp_aux", groupName = "Aux Pods"),

      PlacedComponent("hi_ind", ComponentType.HIGH_BEAM_INDICATOR, "Hi Beam Ind", 1230f, 180f, lightTech = LightTechnology.LED, groupId = "grp_dash", groupName = "Cockpit"),
      PlacedComponent("dash", ComponentType.DASHBOARD_LIGHT, "Dash Light", 1020f, 190f, lightTech = LightTechnology.LED, groupId = "grp_dash", groupName = "Cockpit"),
      PlacedComponent("vm", ComponentType.VOLTMETER, "Voltmeter", 820f, 190f, groupId = "grp_dash", groupName = "Cockpit"),

      PlacedComponent("flasher", ComponentType.FLASHER_RELAY, "2P Flasher", 440f, 250f, groupId = "grp_sig", groupName = "Hazard"),
      PlacedComponent("haz_sw", ComponentType.HAZARD_SWITCH, "Hazard Sw", 640f, 250f, hazardOn = true, groupId = "grp_sig", groupName = "Hazard"),
      PlacedComponent("sig_ind_l", ComponentType.SIGNAL_INDICATOR_L, "Left Sig Ind", 830f, 330f, lightTech = LightTechnology.LED, groupId = "grp_dash", groupName = "Cockpit"),
      PlacedComponent("sig_ind_r", ComponentType.SIGNAL_INDICATOR_R, "Right Sig Ind", 990f, 330f, lightTech = LightTechnology.LED, groupId = "grp_dash", groupName = "Cockpit"),

      PlacedComponent("gnd", ComponentType.GROUND_BUS, "Chassis GND", 540f, 440f),
    )

    val wires = listOf(
      WireConnection("ca1", "batt", "POS", "fuse", "IN", WireColor.RED, WireGauge.AWG_12),
      WireConnection("ca2", "batt", "NEG", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_12),
      WireConnection("ca3", "fuse", "OUT", "key", "BAT", WireColor.RED, WireGauge.AWG_12),
      WireConnection("ca4", "key", "ACC", "acc", "A", WireColor.BLACK, WireGauge.AWG_14),
      WireConnection("ca5", "key", "GND", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_18),

      WireConnection("ca6", "acc", "B", "beam_sw", "IN", WireColor.BLACK, WireGauge.AWG_16),
      WireConnection("ca7", "beam_sw", "LO", "aux_lt", "LO", WireColor.WHITE, WireGauge.AWG_16),
      WireConnection("ca8", "beam_sw", "HI", "aux_rly", "COIL_85", WireColor.BLUE, WireGauge.AWG_18),
      WireConnection("ca9", "aux_rly", "COIL_86", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_18),
      WireConnection("ca10", "fuse", "OUT", "aux_rly", "COM_30", WireColor.RED, WireGauge.AWG_14),
      WireConnection("ca11", "aux_rly", "NO_87", "aux_lt", "HI", WireColor.BLUE, WireGauge.AWG_14),
      WireConnection("ca12", "aux_rly", "NO_87", "hi_ind", "IN", WireColor.BLUE, WireGauge.AWG_20),
      WireConnection("ca13", "aux_lt", "GND", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_14),
      WireConnection("ca14", "hi_ind", "GND", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_20),

      WireConnection("ca15", "acc", "C", "dash", "PWR", WireColor.BROWN, WireGauge.AWG_20),
      WireConnection("ca16", "dash", "GND", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_20),
      WireConnection("ca17", "acc", "C", "vm", "POS", WireColor.RED, WireGauge.AWG_20),
      WireConnection("ca18", "vm", "NEG", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_20),

      WireConnection("ca19", "acc", "D", "flasher", "B_IN", WireColor.BLACK, WireGauge.AWG_18),
      WireConnection("ca20", "flasher", "L_OUT", "haz_sw", "IN", WireColor.GREY, WireGauge.AWG_18),
      WireConnection("ca21", "haz_sw", "LEFT", "sig_ind_l", "POS", WireColor.ORANGE, WireGauge.AWG_20),
      WireConnection("ca22", "haz_sw", "RIGHT", "sig_ind_r", "POS", WireColor.LIGHT_BLUE, WireGauge.AWG_20),
      WireConnection("ca23", "sig_ind_l", "GND", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_20),
      WireConnection("ca24", "sig_ind_r", "GND", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_20),
    )

    return HarnessDocument(
      id = "preset_custom_adventure_aux",
      name = "Adventure Aux & Hazard Prebuild",
      description = "Relay-switched twin aux pods + Hazard 2P Flasher + Signal Indicator + Hi-Beam Indicator + Cockpit Voltmeter.",
      bikeStyle = "ADV Custom Prebuild",
      components = components,
      wires = wires,
    )
  }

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
      WireConnection("w1", "stator", "AC_OUT", "reg", "AC_IN", WireColor.YELLOW, WireGauge.AWG_14),
      WireConnection("w2", "stator", "AC_OUT", "reg", "SENSE", WireColor.WHITE, WireGauge.AWG_16),
      WireConnection("w3", "stator", "EXCITER", "cdi", "AC_PWR", WireColor.BLACK_RED, WireGauge.AWG_20),
      WireConnection("w4", "stator", "PICKUP", "cdi", "PICKUP", WireColor.BLUE_YELLOW, WireGauge.AWG_20),
      WireConnection("w5", "stator", "GND", "gnd_left", "GND", WireColor.GREEN, WireGauge.AWG_14),

      WireConnection("w6", "reg", "DC_OUT", "batt", "POS", WireColor.RED, WireGauge.AWG_14),
      WireConnection("w7", "reg", "GND", "gnd_left", "GND", WireColor.GREEN, WireGauge.AWG_14),
      WireConnection("w8", "batt", "POS", "fuse", "IN", WireColor.RED, WireGauge.AWG_14),
      WireConnection("w9", "batt", "POS", "start_relay", "COM_30", WireColor.RED, WireGauge.AWG_8),
      WireConnection("w10", "batt", "NEG", "gnd_mid", "GND", WireColor.GREEN, WireGauge.AWG_8),
      WireConnection("w11", "fuse", "OUT", "key", "BAT", WireColor.RED, WireGauge.AWG_14),

      WireConnection("w12", "key", "KILL", "cdi", "KILL", WireColor.BLACK_WHITE, WireGauge.AWG_20),
      WireConnection("w13", "kill", "CDI_KILL", "cdi", "KILL", WireColor.BLACK_WHITE, WireGauge.AWG_20),
      WireConnection("w14", "key", "GND", "gnd_mid", "GND", WireColor.GREEN, WireGauge.AWG_18),
      WireConnection("w15", "kill", "GND", "gnd_left", "GND", WireColor.GREEN, WireGauge.AWG_20),
      WireConnection("w16", "cdi", "COIL_OUT", "coil", "PRIMARY", WireColor.BLACK_YELLOW, WireGauge.AWG_18),
      WireConnection("w17", "cdi", "GND", "gnd_left", "GND", WireColor.GREEN, WireGauge.AWG_18),
      WireConnection("w18", "coil", "GND", "gnd_left", "GND", WireColor.GREEN, WireGauge.AWG_16),

      WireConnection("w19", "key", "ACC", "acc_bus", "A", WireColor.BLACK, WireGauge.AWG_14),
      WireConnection("w20", "acc_bus", "B", "start_btn", "IN", WireColor.BLACK, WireGauge.AWG_18),
      WireConnection("w21", "start_btn", "OUT", "start_relay", "COIL_85", WireColor.YELLOW, WireGauge.AWG_18),
      WireConnection("w21b", "start_relay", "COIL_86", "gnd_mid", "GND", WireColor.GREEN, WireGauge.AWG_18),
      WireConnection("w21c", "start_relay", "NO_87", "starter", "POS", WireColor.RED, WireGauge.AWG_8),
      WireConnection("w21d", "starter", "GND", "gnd_right", "GND", WireColor.GREEN, WireGauge.AWG_8),

      WireConnection("w22", "acc_bus", "C", "flasher", "B_IN", WireColor.BLACK, WireGauge.AWG_18),
      WireConnection("w23", "flasher", "L_OUT", "sig_sw", "IN", WireColor.GREY, WireGauge.AWG_18),
      WireConnection("w25", "sig_sw", "LEFT", "sig_l", "POS", WireColor.ORANGE, WireGauge.AWG_18),
      WireConnection("w26", "sig_sw", "RIGHT", "sig_r", "POS", WireColor.LIGHT_BLUE, WireGauge.AWG_18),
      WireConnection("w27", "sig_l", "GND", "gnd_right", "GND", WireColor.GREEN, WireGauge.AWG_18),
      WireConnection("w28", "sig_r", "GND", "gnd_right", "GND", WireColor.GREEN, WireGauge.AWG_18),

      WireConnection("w29", "acc_bus", "C", "beam_sw", "IN", WireColor.BLACK, WireGauge.AWG_16),
      WireConnection("w30", "beam_sw", "LO", "headlight", "LO", WireColor.WHITE, WireGauge.AWG_16),
      WireConnection("w31", "beam_sw", "HI", "headlight", "HI", WireColor.BLUE, WireGauge.AWG_16),
      WireConnection("w32", "headlight", "GND", "gnd_right", "GND", WireColor.GREEN, WireGauge.AWG_16),

      WireConnection("w33", "acc_bus", "D", "brake_sw", "IN", WireColor.BLACK, WireGauge.AWG_18),
      WireConnection("w34", "acc_bus", "D", "taillight", "TAIL", WireColor.BROWN, WireGauge.AWG_18),
      WireConnection("w35", "brake_sw", "OUT", "taillight", "BRAKE", WireColor.GREEN_YELLOW, WireGauge.AWG_18),
      WireConnection("w36", "taillight", "GND", "gnd_right", "GND", WireColor.GREEN, WireGauge.AWG_16),

      WireConnection("w37", "acc_bus", "D", "horn_btn", "IN", WireColor.BLACK, WireGauge.AWG_16),
      WireConnection("w37b", "horn_btn", "OUT", "horn", "IN", WireColor.BLACK, WireGauge.AWG_16),
      WireConnection("w38", "horn", "GND", "gnd_mid", "GND", WireColor.GREEN, WireGauge.AWG_16),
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
      WireConnection("dc1", "stator", "AC_OUT", "reg", "AC_IN", WireColor.YELLOW, WireGauge.AWG_14),
      WireConnection("dc2", "stator", "PICKUP", "cdi", "PICKUP", WireColor.BLUE_YELLOW, WireGauge.AWG_20),
      WireConnection("dc3", "stator", "GND", "gnd_a", "GND", WireColor.GREEN, WireGauge.AWG_14),
      WireConnection("dc4", "reg", "DC_OUT", "batt", "POS", WireColor.RED, WireGauge.AWG_14),
      WireConnection("dc5", "reg", "GND", "gnd_a", "GND", WireColor.GREEN, WireGauge.AWG_14),
      WireConnection("dc6", "batt", "POS", "fuse", "IN", WireColor.RED, WireGauge.AWG_14),
      WireConnection("dc7", "batt", "NEG", "gnd_a", "GND", WireColor.GREEN, WireGauge.AWG_12),
      WireConnection("dc8", "fuse", "OUT", "key", "BAT", WireColor.RED, WireGauge.AWG_14),
      WireConnection("dc9", "key", "ACC", "acc_bus", "A", WireColor.BLACK, WireGauge.AWG_14),
      WireConnection("dc10", "acc_bus", "D", "cdi", "AC_PWR", WireColor.RED, WireGauge.AWG_18),
      WireConnection("dc11", "kill", "CDI_KILL", "cdi", "KILL", WireColor.BLACK_WHITE, WireGauge.AWG_20),
      WireConnection("dc12", "kill", "GND", "gnd_a", "GND", WireColor.GREEN, WireGauge.AWG_20),
      WireConnection("dc13", "cdi", "COIL_OUT", "coil", "PRIMARY", WireColor.BLACK_YELLOW, WireGauge.AWG_18),
      WireConnection("dc14", "cdi", "GND", "gnd_a", "GND", WireColor.GREEN, WireGauge.AWG_18),
      WireConnection("dc15", "coil", "GND", "gnd_a", "GND", WireColor.GREEN, WireGauge.AWG_16),
      WireConnection("dc16", "acc_bus", "C", "beam_sw", "IN", WireColor.BLACK, WireGauge.AWG_16),
      WireConnection("dc17", "beam_sw", "LO", "headlight", "LO", WireColor.WHITE, WireGauge.AWG_16),
      WireConnection("dc18", "beam_sw", "HI", "headlight", "HI", WireColor.BLUE, WireGauge.AWG_16),
      WireConnection("dc19", "headlight", "GND", "gnd_b", "GND", WireColor.GREEN, WireGauge.AWG_16),
      WireConnection("dc20", "acc_bus", "C", "brake_sw", "IN", WireColor.BLACK, WireGauge.AWG_18),
      WireConnection("dc21", "acc_bus", "C", "taillight", "TAIL", WireColor.BROWN, WireGauge.AWG_18),
      WireConnection("dc22", "brake_sw", "OUT", "taillight", "BRAKE", WireColor.GREEN_YELLOW, WireGauge.AWG_18),
      WireConnection("dc23", "taillight", "GND", "gnd_b", "GND", WireColor.GREEN, WireGauge.AWG_18),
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
      WireConnection("ks1", "stator", "EXCITER", "cdi", "AC_PWR", WireColor.BLACK_RED, WireGauge.AWG_20),
      WireConnection("ks2", "stator", "PICKUP", "cdi", "PICKUP", WireColor.BLUE_YELLOW, WireGauge.AWG_20),
      WireConnection("ks3", "stator", "AC_OUT", "beam_sw", "IN", WireColor.YELLOW, WireGauge.AWG_16),
      WireConnection("ks4", "beam_sw", "LO", "headlight", "LO", WireColor.WHITE, WireGauge.AWG_16),
      WireConnection("ks5", "beam_sw", "HI", "headlight", "HI", WireColor.BLUE, WireGauge.AWG_16),
      WireConnection("ks6", "headlight", "GND", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_16),
      WireConnection("ks7", "kill", "CDI_KILL", "cdi", "KILL", WireColor.BLACK_WHITE, WireGauge.AWG_20),
      WireConnection("ks8", "kill", "GND", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_20),
      WireConnection("ks9", "cdi", "COIL_OUT", "coil", "PRIMARY", WireColor.BLACK_YELLOW, WireGauge.AWG_18),
      WireConnection("ks10", "cdi", "GND", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_18),
      WireConnection("ks11", "coil", "GND", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_16),
      WireConnection("ks12", "stator", "GND", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_16),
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
