package com.example

import com.example.data.HarnessPresets
import com.example.model.CdiMode
import com.example.model.ComponentType
import com.example.model.FlasherType
import com.example.model.GearShiftPress
import com.example.model.GearboxMaxMode
import com.example.model.IgnitionKeyState
import com.example.model.LightTechnology
import com.example.model.MultimeterMode
import com.example.model.PlacedComponent
import com.example.model.RegulatorType
import com.example.model.SignalSwitchState
import com.example.model.WireColor
import com.example.model.WireConnection
import com.example.sim.MotorcycleCircuitSolver
import com.example.ui.MotoWireViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CircuitSolverTest {

  @Test
  fun `classic AC-CDI commuter sparks when cranked with key ON and kill RUN`() {
    val doc = HarnessPresets.classicAcCdiCommuter()
    val snap = MotorcycleCircuitSolver.solve(
      components = doc.components,
      wires = doc.wires,
      engineRpm = 1500f,
      isCranking = false,
      simTimeSec = 0.1f,
    )
    assertTrue("Expected spark to fire at 1500 RPM", snap.isSparkFiring)
    assertTrue("Expected regulator charging voltage > 13V", snap.batteryVoltage > 13.0f)
    assertTrue("Expected headlight energized on LO beam", snap.componentStates["headlight"]?.isEnergized == true)
    assertFalse("Expected high beam off on LO setting", snap.componentStates["headlight"]?.highBeamActive == true)
    assertTrue("Expected left signal blinking during flasher ON phase", snap.componentStates["sig_l"]?.flasherOn == true)
    assertFalse("Expected right signal off", snap.componentStates["sig_r"]?.flasherOn == true)
    assertFalse("Horn should stay silent until push button is pressed", snap.componentStates["horn"]?.isEnergized == true)
  }

  @Test
  fun `kill switch or key OFF suppresses AC-CDI spark`() {
    val doc = HarnessPresets.classicAcCdiCommuter()
    val killedComps = doc.components.map {
      if (it.type == ComponentType.KILL_SWITCH) it.copy(killSwitchRun = false) else it
    }
    val killedSnap = MotorcycleCircuitSolver.solve(killedComps, doc.wires, 1500f, false, 0.1f)
    assertFalse("Kill switch must suppress spark", killedSnap.isSparkFiring)

    val keyOffComps = doc.components.map {
      if (it.type == ComponentType.IGNITION_SWITCH) it.copy(keyState = IgnitionKeyState.OFF) else it
    }
    val keyOffSnap = MotorcycleCircuitSolver.solve(keyOffComps, doc.wires, 1500f, false, 0.1f)
    assertFalse("Key OFF must suppress spark and accessory power", keyOffSnap.isSparkFiring)
    assertFalse("Key OFF must turn off headlight", keyOffSnap.componentStates["headlight"]?.isEnergized == true)
  }

  @Test
  fun `dc-cdi cafe racer fires spark from battery power without exciter coil`() {
    val doc = HarnessPresets.dcCdiCafeRacer()
    val snap = MotorcycleCircuitSolver.solve(doc.components, doc.wires, 1800f, false, 0.2f)
    assertTrue("DC-CDI should spark from +12V battery/acc bus", snap.isSparkFiring)
    assertTrue("High beam should be active", snap.componentStates["headlight"]?.highBeamActive == true)
  }

  @Test
  fun `kickstart scrambler lights AC headlight and sparks without battery`() {
    val doc = HarnessPresets.kickstartScrambler()
    val snap = MotorcycleCircuitSolver.solve(doc.components, doc.wires, 2400f, false, 0.2f)
    assertTrue("Magneto AC-CDI should spark", snap.isSparkFiring)
    assertTrue("AC headlight should glow directly from stator", snap.componentStates["headlight"]?.isEnergized == true)
  }

  @Test
  fun `custom push button and 4-pin relay energize horn only when pressed`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("f", ComponentType.MAIN_FUSE, "10A Fuse", 100f, 0f, fuseRatingAmps = 10),
      PlacedComponent("btn", ComponentType.PUSH_BUTTON, "Horn Btn", 200f, 0f, buttonPressed = false),
      PlacedComponent("rel", ComponentType.RELAY_4PIN, "Horn Relay", 300f, 0f),
      PlacedComponent("horn", ComponentType.HORN, "Horn", 400f, 0f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 200f, 200f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "f", "IN", WireColor.RED),
      WireConnection("w3", "f", "OUT", "btn", "IN", WireColor.RED),
      WireConnection("w4", "f", "OUT", "rel", "COM_30", WireColor.RED),
      WireConnection("w5", "btn", "OUT", "rel", "COIL_85", WireColor.YELLOW),
      WireConnection("w6", "rel", "COIL_86", "gnd", "GND", WireColor.GREEN),
      WireConnection("w7", "rel", "NO_87", "horn", "IN", WireColor.BLACK),
      WireConnection("w8", "horn", "GND", "gnd", "GND", WireColor.GREEN),
    )

    val idleSnap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.1f)
    assertFalse("Relay must stay open when button not pressed", idleSnap.componentStates["rel"]?.relayEnergized == true)
    assertFalse("Horn must stay silent when relay open", idleSnap.componentStates["horn"]?.isEnergized == true)

    val pressedComps = comps.map { if (it.id == "btn") it.copy(buttonPressed = true) else it }
    val pressedSnap = MotorcycleCircuitSolver.solve(pressedComps, wires, 0f, false, 0.1f)
    assertTrue("Relay must close 30->87 when button pressed", pressedSnap.componentStates["rel"]?.relayEnergized == true)
    assertTrue("Horn must honk when relay closes", pressedSnap.componentStates["horn"]?.isEnergized == true)
    assertTrue("10A fuse should hold ~3.3A horn+coil load", pressedSnap.trippedFuseIds.isEmpty())
  }

  @Test
  fun `undersized 5A fuse blows when driving heavy starter motor load`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("f", ComponentType.MAIN_FUSE, "5A Fuse", 100f, 0f, fuseRatingAmps = 5),
      PlacedComponent("mtr", ComponentType.STARTER_MOTOR, "Starter", 200f, 0f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 100f, 200f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "f", "IN", WireColor.RED),
      WireConnection("w3", "f", "OUT", "mtr", "POS", WireColor.RED),
      WireConnection("w4", "mtr", "GND", "gnd", "GND", WireColor.GREEN),
    )
    val snap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.1f)
    assertTrue("5A fuse must blow on 42A starter motor draw", snap.trippedFuseIds.contains("f"))
  }

  @Test
  fun `dead short across battery through main fuse trips fuse`() {
    val base = HarnessPresets.classicAcCdiCommuter()
    val shortWire = WireConnection("short1", "key", "ACC", "gnd_mid", "GND", WireColor.RED)
    val snap = MotorcycleCircuitSolver.solve(
      components = base.components,
      wires = base.wires + shortWire,
      engineRpm = 0f,
      isCranking = false,
      simTimeSec = 0.1f,
    )
    assertTrue("Main fuse should trip on dead short", snap.trippedFuseIds.contains("fuse"))
    assertTrue("Diagnostics should report fault", snap.diagnostics.isNotEmpty())
  }

  @Test
  fun `brake switch energizes brake filament on taillight`() {
    val base = HarnessPresets.classicAcCdiCommuter()
    val comps = base.components.map {
      if (it.type == ComponentType.BRAKE_SWITCH) it.copy(brakePressed = true) else it
    }
    val snap = MotorcycleCircuitSolver.solve(comps, base.wires, 0f, false, 0.1f)
    assertTrue("Brake light should activate when brake switch closed", snap.componentStates["taillight"]?.brakeActive == true)
    assertEquals(1.0f, snap.componentStates["taillight"]?.lightIntensity ?: 0f, 0.01f)
  }

  @Test
  fun `flasher relay alternates ON and OFF phases`() {
    val base = HarnessPresets.classicAcCdiCommuter().let { d ->
      d.copy(components = d.components.map {
        if (it.type == ComponentType.SIGNAL_SWITCH) it.copy(signalSwitchState = SignalSwitchState.RIGHT)
        else it
      })
    }
    val onSnap = MotorcycleCircuitSolver.solve(base.components, base.wires, 0f, false, 0.15f)
    val offSnap = MotorcycleCircuitSolver.solve(base.components, base.wires, 0f, false, 0.55f)
    assertTrue(onSnap.componentStates["sig_r"]?.flasherOn == true)
    assertFalse(offSnap.componentStates["sig_r"]?.flasherOn == true)
  }

  @Test
  fun `5-pin relay switches aux lights between NC low beam and NO high beam`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("sw", ComponentType.TOGGLE_SWITCH, "Hi Trigger", 100f, 0f, switchClosed = false),
      PlacedComponent("rel5", ComponentType.RELAY_5PIN, "5-Pin Relay", 200f, 0f),
      PlacedComponent("aux", ComponentType.AUX_LIGHT, "Aux Pods", 350f, 0f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 200f, 200f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "rel5", "COM_30", WireColor.RED),
      WireConnection("w3", "b", "POS", "sw", "IN", WireColor.RED),
      WireConnection("w4", "sw", "OUT", "rel5", "COIL_85", WireColor.YELLOW),
      WireConnection("w5", "rel5", "COIL_86", "gnd", "GND", WireColor.GREEN),
      WireConnection("w6", "rel5", "NC_87A", "aux", "LO", WireColor.WHITE),
      WireConnection("w7", "rel5", "NO_87", "aux", "HI", WireColor.BLUE),
      WireConnection("w8", "aux", "GND", "gnd", "GND", WireColor.GREEN),
    )

    val ncSnap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.1f)
    assertFalse("Relay coil must be off", ncSnap.componentStates["rel5"]?.relayEnergized == true)
    assertTrue("NC 87a should light aux LO beam", ncSnap.componentStates["aux"]?.lowBeamActive == true)
    assertFalse("NO 87 should be off", ncSnap.componentStates["aux"]?.highBeamActive == true)

    val triggeredComps = comps.map { if (it.id == "sw") it.copy(switchClosed = true) else it }
    val noSnap = MotorcycleCircuitSolver.solve(triggeredComps, wires, 0f, false, 0.1f)
    assertTrue("Relay coil must energize", noSnap.componentStates["rel5"]?.relayEnergized == true)
    assertFalse("NC 87a must open when energized", noSnap.componentStates["aux"]?.lowBeamActive == true)
    assertTrue("NO 87 should light aux HI beam", noSnap.componentStates["aux"]?.highBeamActive == true)
  }

  @Test
  fun `hazard switch flashes both left and right turn signals simultaneously`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("fl", ComponentType.FLASHER_RELAY, "Flasher", 100f, 0f),
      PlacedComponent("haz", ComponentType.HAZARD_SWITCH, "Hazard", 220f, 0f, hazardOn = false),
      PlacedComponent("sigL", ComponentType.TURN_SIGNAL_L, "Left", 350f, 0f),
      PlacedComponent("sigR", ComponentType.TURN_SIGNAL_R, "Right", 350f, 100f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 200f, 220f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "fl", "B_IN", WireColor.RED),
      WireConnection("w3", "fl", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w4", "fl", "L_OUT", "haz", "IN", WireColor.GREY),
      WireConnection("w5", "haz", "LEFT", "sigL", "POS", WireColor.ORANGE),
      WireConnection("w6", "haz", "RIGHT", "sigR", "POS", WireColor.LIGHT_BLUE),
      WireConnection("w7", "sigL", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w8", "sigR", "GND", "gnd", "GND", WireColor.GREEN),
    )

    val offSnap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.15f)
    assertFalse(offSnap.componentStates["sigL"]?.flasherOn == true)
    assertFalse(offSnap.componentStates["sigR"]?.flasherOn == true)

    val hazOnComps = comps.map { if (it.id == "haz") it.copy(hazardOn = true) else it }
    val pulseOnSnap = MotorcycleCircuitSolver.solve(hazOnComps, wires, 0f, false, 0.15f)
    assertTrue("Left signal should blink with hazard ON", pulseOnSnap.componentStates["sigL"]?.flasherOn == true)
    assertTrue("Right signal should blink with hazard ON", pulseOnSnap.componentStates["sigR"]?.flasherOn == true)

    val pulseOffSnap = MotorcycleCircuitSolver.solve(hazOnComps, wires, 0f, false, 0.55f)
    assertFalse(pulseOffSnap.componentStates["sigL"]?.flasherOn == true)
    assertFalse(pulseOffSnap.componentStates["sigR"]?.flasherOn == true)
  }

  @Test
  fun `starter relay engages starter motor and dual horn draws both tones`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("btn", ComponentType.PUSH_BUTTON, "Start", 100f, 0f, buttonPressed = true),
      PlacedComponent("srel", ComponentType.STARTER_RELAY, "Starter Relay", 200f, 0f),
      PlacedComponent("mtr", ComponentType.STARTER_MOTOR, "Starter", 320f, 0f),
      PlacedComponent("dhorn", ComponentType.DUAL_HORN, "Dual Horn", 320f, 120f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 200f, 240f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "srel", "BAT_30", WireColor.RED),
      WireConnection("w3", "b", "POS", "btn", "IN", WireColor.RED),
      WireConnection("w4", "btn", "OUT", "srel", "SW_85", WireColor.YELLOW_RED),
      WireConnection("w5", "srel", "GND_86", "gnd", "GND", WireColor.GREEN),
      WireConnection("w6", "srel", "MTR_87", "mtr", "POS", WireColor.RED),
      WireConnection("w7", "mtr", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w8", "b", "POS", "dhorn", "IN_HI", WireColor.BLACK),
      WireConnection("w9", "b", "POS", "dhorn", "IN_LO", WireColor.PINK),
      WireConnection("w10", "dhorn", "GND", "gnd", "GND", WireColor.GREEN),
    )
    val snap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.1f)
    assertTrue("Starter relay must engage", snap.componentStates["srel"]?.relayEnergized == true)
    assertTrue("Starter motor must crank", snap.componentStates["mtr"]?.isEnergized == true)
    assertTrue("Dual horn must draw > 5A when both tones active", (snap.componentStates["dhorn"]?.currentAmps ?: 0f) > 5.0f)
  }

  @Test
  fun `led lights draw less current than bulbs and thermal flasher detects led hyperflash`() {
    val base = HarnessPresets.classicAcCdiCommuter()
    val bulbSnap = MotorcycleCircuitSolver.solve(base.components, base.wires, 0f, false, 0.1f)
    val bulbHeadlightAmps = bulbSnap.componentStates["headlight"]?.currentAmps ?: 0f

    val ledComps = base.components.map { c ->
      when (c.type) {
        ComponentType.HEADLIGHT, ComponentType.TURN_SIGNAL_L, ComponentType.TURN_SIGNAL_R ->
          c.copy(lightTech = LightTechnology.LED)
        ComponentType.FLASHER_RELAY ->
          c.copy(flasherType = FlasherType.THERMAL_2PIN)
        else -> c
      }
    }
    val ledSnap = MotorcycleCircuitSolver.solve(ledComps, base.wires, 0f, false, 0.1f)
    val ledHeadlightAmps = ledSnap.componentStates["headlight"]?.currentAmps ?: 0f

    assertTrue("LED headlight ($ledHeadlightAmps A) must draw less than Bulb ($bulbHeadlightAmps A)", ledHeadlightAmps < bulbHeadlightAmps * 0.5f)
    assertTrue("Thermal flasher with LEDs should report hyperflash diagnostic", ledSnap.diagnostics.any { it.title.contains("Hyperflash") })
  }

  @Test
  fun `regulator types and cdi types behave distinctly`() {
    val base = HarnessPresets.classicAcCdiCommuter()
    val halfWaveComps = base.components.map {
      if (it.type == ComponentType.REGULATOR_RECTIFIER) it.copy(regulatorType = RegulatorType.HALF_WAVE_AC) else it
    }
    val mosfetComps = base.components.map {
      if (it.type == ComponentType.REGULATOR_RECTIFIER) it.copy(regulatorType = RegulatorType.MOSFET_SERIES) else it
    }
    val hwSnap = MotorcycleCircuitSolver.solve(halfWaveComps, base.wires, 2500f, false, 0.1f)
    val mosSnap = MotorcycleCircuitSolver.solve(mosfetComps, base.wires, 2500f, false, 0.1f)
    assertTrue("MOSFET series should deliver higher charging current than half-wave", mosSnap.chargingAmps > hwSnap.chargingAmps)

    val racingCdiComps = base.components.map {
      if (it.type == ComponentType.CDI_UNIT) it.copy(cdiMode = CdiMode.RACING_AC_CDI) else it
    }
    val racingSnap = MotorcycleCircuitSolver.solve(racingCdiComps, base.wires, 110f, false, 0.1f)
    assertTrue("Racing AC-CDI should fire down to 110 RPM", racingSnap.isSparkFiring)
    assertEquals(28000f, racingSnap.componentStates["coil"]?.voltage ?: 0f, 1f)
  }

  @Test
  fun `custom light wattage scales current draw and trips undersized fuse`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("f", ComponentType.MAIN_FUSE, "5A Fuse", 100f, 0f, fuseRatingAmps = 5),
      PlacedComponent("hl", ComponentType.HEADLIGHT, "Headlight", 220f, 0f, lightTech = LightTechnology.BULB, customWattage = 35),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 100f, 200f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "f", "IN", WireColor.RED),
      WireConnection("w3", "f", "OUT", "hl", "HI", WireColor.BLUE),
      WireConnection("w4", "hl", "GND", "gnd", "GND", WireColor.GREEN),
    )

    val snap35 = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.1f)
    val amps35 = snap35.componentStates["hl"]?.currentAmps ?: 0f
    assertTrue("35W bulb should not blow 5A fuse", snap35.trippedFuseIds.isEmpty())

    val comps100 = comps.map { if (it.id == "hl") it.copy(customWattage = 100) else it }
    val snap100 = MotorcycleCircuitSolver.solve(comps100, wires, 0f, false, 0.1f)
    val amps100 = snap100.componentStates["hl"]?.currentAmps ?: 0f
    assertTrue("100W bulb ($amps100 A) should draw > 2.5x 35W bulb ($amps35 A)", amps100 > amps35 * 2.5f)
    assertTrue("100W bulb should blow 5A fuse", snap100.trippedFuseIds.contains("f"))
  }

  @Test
  fun `ne555 delay-on waits for configured delay before energizing load`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("sw", ComponentType.TOGGLE_SWITCH, "Trig", 100f, 0f, switchClosed = true),
      PlacedComponent("t555", ComponentType.NE555_DELAY_ON, "555 On", 220f, 0f, timerDelaySec = 3.0f),
      PlacedComponent("horn", ComponentType.HORN, "Load", 350f, 0f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 200f, 200f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "t555", "VCC", WireColor.RED),
      WireConnection("w3", "b", "POS", "sw", "IN", WireColor.RED),
      WireConnection("w4", "sw", "OUT", "t555", "TRIG", WireColor.YELLOW),
      WireConnection("w5", "t555", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w6", "t555", "OUT", "horn", "IN", WireColor.BLUE),
      WireConnection("w7", "horn", "GND", "gnd", "GND", WireColor.GREEN),
    )

    val t0 = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 1.0f)
    assertFalse("Delay-On output must stay OFF immediately at trigger edge", t0.componentStates["horn"]?.isEnergized == true)

    val t2 = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 2.5f, timerTrackers = t0.nextTimerTrackers)
    assertFalse("Delay-On output must stay OFF before 3.0s elapsed", t2.componentStates["horn"]?.isEnergized == true)

    val t4 = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 4.2f, timerTrackers = t2.nextTimerTrackers)
    assertTrue("Delay-On output must turn ON after 3.0s elapsed", t4.componentStates["horn"]?.isEnergized == true)
  }

  @Test
  fun `ne555 delay-off holds output after trigger drops then shuts off after delay`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("btn", ComponentType.PUSH_BUTTON, "Trig", 100f, 0f, buttonPressed = true),
      PlacedComponent("t555", ComponentType.NE555_DELAY_OFF, "555 Off", 220f, 0f, timerDelaySec = 3.0f),
      PlacedComponent("hl", ComponentType.HEADLIGHT, "Aux", 350f, 0f, lightTech = LightTechnology.LED),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 200f, 200f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "t555", "VCC", WireColor.RED),
      WireConnection("w3", "b", "POS", "btn", "IN", WireColor.RED),
      WireConnection("w4", "btn", "OUT", "t555", "TRIG", WireColor.YELLOW),
      WireConnection("w5", "t555", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w6", "t555", "OUT", "hl", "LO", WireColor.BLUE),
      WireConnection("w7", "hl", "GND", "gnd", "GND", WireColor.GREEN),
    )

    val tTrig = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 1.0f)
    assertTrue("Delay-Off output must turn ON while triggered", tTrig.componentStates["hl"]?.isEnergized == true)

    val released = comps.map { if (it.id == "btn") it.copy(buttonPressed = false) else it }
    val tHold = MotorcycleCircuitSolver.solve(released, wires, 0f, false, 2.5f, timerTrackers = tTrig.nextTimerTrackers)
    assertTrue("Delay-Off output must hold ON during 3.0s window", tHold.componentStates["hl"]?.isEnergized == true)

    val tExpired = MotorcycleCircuitSolver.solve(released, wires, 0f, false, 6.0f, timerTrackers = tHold.nextTimerTrackers)
    assertFalse("Delay-Off output must turn OFF once delay expires", tExpired.componentStates["hl"]?.isEnergized == true)
  }

  @Test
  fun `gearbox, gear up-down switch, and gear indicator support 4th, 5th, and 6th gear modes`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("gsw", ComponentType.GEAR_UP_DOWN_SWITCH, "Up/Dn", 100f, 0f, gearShiftPress = GearShiftPress.UP),
      PlacedComponent("gb", ComponentType.TRANSMISSION_GEARBOX, "Gearbox", 220f, 0f, currentGear = 0, gearboxMaxMode = GearboxMaxMode.SIX_SPEED),
      PlacedComponent("ind", ComponentType.GEAR_INDICATOR, "Gear Ind", 380f, 0f, gearboxMaxMode = GearboxMaxMode.SIX_SPEED),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 220f, 240f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "gsw", "IN", WireColor.RED),
      WireConnection("w3", "b", "POS", "ind", "VCC", WireColor.RED),
      WireConnection("w4", "gsw", "UP", "gb", "UP_IN", WireColor.YELLOW_RED),
      WireConnection("w5", "gsw", "DN", "gb", "DN_IN", WireColor.WHITE_BLUE),
      WireConnection("w6", "gb", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w7", "ind", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w8", "gb", "G_N", "ind", "G_N", WireColor.GREEN_YELLOW),
      WireConnection("w9", "gb", "G_1", "ind", "G_1", WireColor.PINK),
      WireConnection("w10", "gb", "G_4", "ind", "G_4", WireColor.ORANGE),
      WireConnection("w11", "gb", "G_5", "ind", "G_5", WireColor.LIGHT_BLUE),
      WireConnection("w12", "gb", "G_6", "ind", "G_6", WireColor.PURPLE),
    )

    val neutralSnap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.1f)
    assertEquals("N", neutralSnap.componentStates["ind"]?.indicatedGearText)
    assertTrue("Gear Up switch should deliver +12V to gearbox UP_IN", (neutralSnap.pinStates["gb:UP_IN"]?.voltage ?: 0f) >= 8.0f)

    val gear6Comps = comps.map { if (it.id == "gb") it.copy(currentGear = 6) else it }
    val snap6 = MotorcycleCircuitSolver.solve(gear6Comps, wires, 0f, false, 0.1f)
    assertEquals("6", snap6.componentStates["ind"]?.indicatedGearText)

    val fourSpeedComps = gear6Comps.map {
      if (it.id == "gb" || it.id == "ind") it.copy(gearboxMaxMode = GearboxMaxMode.FOUR_SPEED) else it
    }
    val snap4 = MotorcycleCircuitSolver.solve(fourSpeedComps, wires, 0f, false, 0.1f)
    assertEquals("4", snap4.componentStates["ind"]?.indicatedGearText)
  }

  @Test
  fun `rpm physics step matches across 30hz, 60hz, 90hz, and 120hz refresh rates`() {
    fun simulateHalfSecond(hz: Int): Float {
      var rpm = 0f
      val dt = 1f / hz
      val steps = hz / 2
      repeat(steps) {
        rpm = MotoWireViewModel.stepRpm(rpm, 3200f, dt)
      }
      return rpm
    }

    val rpm30 = simulateHalfSecond(30)
    val rpm60 = simulateHalfSecond(60)
    val rpm90 = simulateHalfSecond(90)
    val rpm120 = simulateHalfSecond(120)

    assertEquals(rpm30, rpm60, 15f)
    assertEquals(rpm60, rpm90, 15f)
    assertEquals(rpm90, rpm120, 15f)
  }

  @Test
  fun `voltmeter reads dc voltage, reverse polarity, and stator ac voltage`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f, batteryChargePct = 92f),
      PlacedComponent("st", ComponentType.STATOR_COIL, "Stator", 0f, 150f),
      PlacedComponent("vm_dc", ComponentType.VOLTMETER, "DC Voltmeter", 200f, 0f),
      PlacedComponent("vm_rev", ComponentType.VOLTMETER, "Rev Voltmeter", 200f, 120f),
      PlacedComponent("vm_ac", ComponentType.VOLTMETER, "AC Voltmeter", 200f, 240f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 100f, 320f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "st", "GND", "gnd", "GND", WireColor.GREEN),
      // Forward DC voltmeter
      WireConnection("w3", "b", "POS", "vm_dc", "POS", WireColor.RED),
      WireConnection("w4", "vm_dc", "NEG", "gnd", "GND", WireColor.GREEN),
      // Reversed polarity DC voltmeter
      WireConnection("w5", "vm_rev", "POS", "gnd", "GND", WireColor.GREEN),
      WireConnection("w6", "vm_rev", "NEG", "b", "POS", WireColor.RED),
      // Stator AC voltmeter
      WireConnection("w7", "st", "AC_OUT", "vm_ac", "POS", WireColor.YELLOW),
      WireConnection("w8", "vm_ac", "NEG", "gnd", "GND", WireColor.GREEN),
    )

    val snap = MotorcycleCircuitSolver.solve(comps, wires, 1500f, false, 0.1f)
    val dcV = snap.componentStates["vm_dc"]?.voltage ?: 0f
    val revV = snap.componentStates["vm_rev"]?.voltage ?: 0f
    val acV = snap.componentStates["vm_ac"]?.voltage ?: 0f

    assertTrue("Forward DC voltmeter must read >12V (was $dcV)", dcV in 12.0f..13.2f)
    assertTrue("Reversed voltmeter must read negative (was $revV)", revV < -11.5f)
    assertTrue("Reversed voltmeter must flag fault/warning", snap.componentStates["vm_rev"]?.isFaulted == true)
    assertTrue("Stator AC voltmeter must read ~12.3V AC at 1500 RPM (was $acV)", acV in 11.5f..13.5f)
    assertEquals("AC STATOR", snap.componentStates["vm_ac"]?.meterSecondaryText)
  }

  @Test
  fun `voltmeter with ammeter measures bus voltage and series branch current`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("va", ComponentType.VOLT_AMMETER, "V/A Meter", 180f, 0f),
      PlacedComponent("hl", ComponentType.HEADLIGHT, "Headlight", 360f, 0f, lightTech = LightTechnology.BULB, customWattage = 35),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 180f, 200f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "va", "V_POS", WireColor.RED),
      WireConnection("w3", "b", "POS", "va", "SHUNT_IN", WireColor.YELLOW),
      WireConnection("w4", "va", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w5", "va", "SHUNT_OUT", "hl", "LO", WireColor.WHITE),
      WireConnection("w6", "hl", "GND", "gnd", "GND", WireColor.GREEN),
    )

    val snap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.1f)
    val vaState = snap.componentStates["va"]
    assertTrue("Volt-Ammeter must measure ~12V (was ${vaState?.voltage})", (vaState?.voltage ?: 0f) > 11.5f)
    assertTrue("Volt-Ammeter must measure ~2.9A load (was ${vaState?.currentAmps})", (vaState?.currentAmps ?: 0f) > 2.2f)
    assertTrue("Headlight fed through V/A shunt must light up", snap.componentStates["hl"]?.isEnergized == true)
  }

  @Test
  fun `multimeter supports dc volts, ac volts, dc amps, resistance, continuity, diode, and frequency`() {
    // 1. DC Volts + AC Volts + Frequency
    val voltComps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("st", ComponentType.STATOR_COIL, "Stator", 0f, 160f),
      PlacedComponent("mm_dc", ComponentType.MULTIMETER, "MM DC", 200f, 0f, multimeterMode = MultimeterMode.DC_VOLTS),
      PlacedComponent("mm_ac", ComponentType.MULTIMETER, "MM AC", 200f, 160f, multimeterMode = MultimeterMode.AC_VOLTS),
      PlacedComponent("mm_hz", ComponentType.MULTIMETER, "MM Hz", 200f, 320f, multimeterMode = MultimeterMode.FREQUENCY),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 100f, 440f),
    )
    val voltWires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "st", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w3", "b", "POS", "mm_dc", "POS", WireColor.RED),
      WireConnection("w4", "mm_dc", "COM", "gnd", "GND", WireColor.BLACK),
      WireConnection("w5", "st", "AC_OUT", "mm_ac", "POS", WireColor.YELLOW),
      WireConnection("w6", "mm_ac", "COM", "gnd", "GND", WireColor.BLACK),
      WireConnection("w7", "st", "AC_OUT", "mm_hz", "POS", WireColor.YELLOW),
      WireConnection("w8", "mm_hz", "COM", "gnd", "GND", WireColor.BLACK),
    )
    val voltSnap = MotorcycleCircuitSolver.solve(voltComps, voltWires, 1500f, false, 0.1f)
    assertTrue("MM DC V > 12V", (voltSnap.componentStates["mm_dc"]?.voltage ?: 0f) > 12.0f)
    assertTrue("MM AC V ~12.3V", (voltSnap.componentStates["mm_ac"]?.voltage ?: 0f) in 11.5f..13.5f)
    assertEquals("50.0 Hz", voltSnap.componentStates["mm_hz"]?.meterPrimaryText)

    // 2. DC Amps + Resistance + Continuity + Diode
    val diagComps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("hl", ComponentType.HEADLIGHT, "LED HL", 360f, 0f, lightTech = LightTechnology.LED, customWattage = 18),
      PlacedComponent("sw", ComponentType.TOGGLE_SWITCH, "Test Sw", 0f, 200f, switchClosed = true),
      PlacedComponent("mm_a", ComponentType.MULTIMETER, "MM A", 180f, 0f, multimeterMode = MultimeterMode.DC_AMPS),
      PlacedComponent("mm_c", ComponentType.MULTIMETER, "MM Cont", 180f, 200f, multimeterMode = MultimeterMode.CONTINUITY),
      PlacedComponent("mm_d", ComponentType.MULTIMETER, "MM Diode", 180f, 360f, multimeterMode = MultimeterMode.DIODE),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 180f, 480f),
    )
    val diagWires = listOf(
      WireConnection("d1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("d2", "b", "POS", "mm_a", "POS", WireColor.RED),
      WireConnection("d3", "mm_a", "COM", "hl", "LO", WireColor.WHITE),
      WireConnection("d4", "hl", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("d5", "mm_c", "POS", "sw", "IN", WireColor.RED),
      WireConnection("d6", "sw", "OUT", "mm_c", "COM", WireColor.BLACK),
      WireConnection("d7", "mm_d", "POS", "hl", "HI", WireColor.BLUE),
      WireConnection("d8", "mm_d", "COM", "gnd", "GND", WireColor.GREEN),
    )
    val diagSnap = MotorcycleCircuitSolver.solve(diagComps, diagWires, 0f, false, 0.1f)
    assertTrue("MM DC_AMPS must measure LED headlight draw (~1.4A)", (diagSnap.componentStates["mm_a"]?.currentAmps ?: 0f) in 1.0f..2.2f)
    assertTrue("MM CONTINUITY must beep on closed switch", diagSnap.componentStates["mm_c"]?.continuityBeep == true)
    assertTrue("MM DIODE must measure LED forward voltage (~2.85V)", (diagSnap.componentStates["mm_d"]?.voltage ?: 0f) > 2.0f)

    val openOhmsComps = diagComps.map {
      when (it.id) {
        "sw" -> it.copy(switchClosed = false)
        "mm_c" -> it.copy(multimeterMode = MultimeterMode.RESISTANCE)
        else -> it
      }
    }
    val openOhmsSnap = MotorcycleCircuitSolver.solve(openOhmsComps, diagWires, 0f, false, 0.1f)
    assertEquals("OL", openOhmsSnap.componentStates["mm_c"]?.meterPrimaryText)
    assertFalse(openOhmsSnap.componentStates["mm_c"]?.continuityBeep == true)
  }

  @Test
  fun `diode conducts forward, blocks reverse backfeed, and isolates dual inputs`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("swL", ComponentType.TOGGLE_SWITCH, "Left Sw", 100f, 0f, switchClosed = true),
      PlacedComponent("swR", ComponentType.TOGGLE_SWITCH, "Right Sw", 100f, 120f, switchClosed = false),
      PlacedComponent("dL", ComponentType.DIODE, "Diode L", 220f, 0f),
      PlacedComponent("dR", ComponentType.DIODE, "Diode R", 220f, 120f),
      PlacedComponent("ind", ComponentType.TURN_SIGNAL_L, "Dash Ind", 380f, 60f, lightTech = LightTechnology.LED),
      PlacedComponent("d_rev", ComponentType.DIODE, "Rev Diode", 220f, 240f),
      PlacedComponent("horn", ComponentType.HORN, "Blocked Horn", 380f, 240f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 220f, 360f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "swL", "IN", WireColor.RED),
      WireConnection("w3", "b", "POS", "swR", "IN", WireColor.RED),
      WireConnection("w4", "swL", "OUT", "dL", "ANODE", WireColor.ORANGE),
      WireConnection("w5", "swR", "OUT", "dR", "ANODE", WireColor.LIGHT_BLUE),
      WireConnection("w6", "dL", "CATHODE", "ind", "POS", WireColor.GREY),
      WireConnection("w7", "dR", "CATHODE", "ind", "POS", WireColor.GREY),
      WireConnection("w8", "ind", "GND", "gnd", "GND", WireColor.GREEN),
      // Reverse diode blocking battery +12V on cathode
      WireConnection("w9", "b", "POS", "d_rev", "CATHODE", WireColor.RED),
      WireConnection("w10", "d_rev", "ANODE", "horn", "IN", WireColor.BLACK),
      WireConnection("w11", "horn", "GND", "gnd", "GND", WireColor.GREEN),
    )

    val snap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.1f)
    assertTrue("Forward diode must energize shared indicator", snap.componentStates["ind"]?.isEnergized == true)
    assertTrue("Left diode must conduct with ~0.7V drop", (snap.componentStates["dL"]?.voltage ?: 0f) in 11.4f..12.2f)
    assertEquals("Right diode must block reverse backfeed from Left bus", 0f, snap.pinStates["swR:OUT"]?.voltage ?: -1f, 0.01f)
    assertEquals("BLOCKED", snap.componentStates["dR"]?.meterPrimaryText)
    assertEquals("BLOCKED", snap.componentStates["d_rev"]?.meterPrimaryText)
    assertFalse("Reverse diode must keep horn silent", snap.componentStates["horn"]?.isEnergized == true)

    // Standalone Multimeter Diode test on discrete Diode
    val testComps = listOf(
      PlacedComponent("d", ComponentType.DIODE, "Diode", 0f, 0f),
      PlacedComponent("mm", ComponentType.MULTIMETER, "DMM", 200f, 0f, multimeterMode = MultimeterMode.DIODE),
    )
    val fwdWires = listOf(
      WireConnection("t1", "mm", "POS", "d", "ANODE", WireColor.RED),
      WireConnection("t2", "mm", "COM", "d", "CATHODE", WireColor.BLACK),
    )
    val revWires = listOf(
      WireConnection("t1", "mm", "POS", "d", "CATHODE", WireColor.RED),
      WireConnection("t2", "mm", "COM", "d", "ANODE", WireColor.BLACK),
    )
    val fwdSnap = MotorcycleCircuitSolver.solve(testComps, fwdWires, 0f, false, 0.1f)
    val revSnap = MotorcycleCircuitSolver.solve(testComps, revWires, 0f, false, 0.1f)
    assertEquals(0.70f, fwdSnap.componentStates["mm"]?.voltage ?: 0f, 0.01f)
    assertEquals("OL", revSnap.componentStates["mm"]?.meterPrimaryText)
  }

  @Test
  fun `tachometer displays rpm from ignition pulse and clears when killed or unpowered`() {
    val base = HarnessPresets.classicAcCdiCommuter()
    val tach = PlacedComponent("tach", ComponentType.TACHOMETER, "Tachometer", 820f, 20f)
    val comps = base.components + tach
    val wires = base.wires + listOf(
      WireConnection("tw1", "key", "ACC", "tach", "PWR", WireColor.RED),
      WireConnection("tw2", "cdi", "COIL_OUT", "tach", "SIG", WireColor.PURPLE),
      WireConnection("tw3", "tach", "GND", "gnd_mid", "GND", WireColor.GREEN),
    )

    val runSnap = MotorcycleCircuitSolver.solve(comps, wires, 2400f, false, 0.1f)
    val tachState = runSnap.componentStates["tach"]
    assertEquals(2400f, tachState?.tachRpm ?: 0f, 1f)
    assertEquals("2400", tachState?.meterPrimaryText)
    assertFalse("2400 RPM is below redline", tachState?.isFaulted == true)

    val redlineSnap = MotorcycleCircuitSolver.solve(comps, wires, 8500f, false, 0.1f)
    assertEquals(8500f, redlineSnap.componentStates["tach"]?.tachRpm ?: 0f, 1f)
    assertEquals("REDLINE!", redlineSnap.componentStates["tach"]?.meterSecondaryText)
    assertTrue(redlineSnap.componentStates["tach"]?.isFaulted == true)

    val killedComps = comps.map { if (it.type == ComponentType.KILL_SWITCH) it.copy(killSwitchRun = false) else it }
    val killSnap = MotorcycleCircuitSolver.solve(killedComps, wires, 2400f, false, 0.1f)
    assertEquals(0f, killSnap.componentStates["tach"]?.tachRpm ?: -1f, 0.1f)
    assertEquals("0", killSnap.componentStates["tach"]?.meterPrimaryText)
  }
}
