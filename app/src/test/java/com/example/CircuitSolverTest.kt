package com.example

import com.example.data.HarnessPresets
import com.example.data.HarnessRepository
import com.example.data.SavedHarnessDao
import com.example.data.SavedHarnessEntity
import com.example.model.BeamSwitchState
import com.example.model.CdiMode
import com.example.model.ComponentPinCatalog
import com.example.model.ComponentType
import com.example.model.FlasherType
import com.example.model.GearShiftPress
import com.example.model.GearboxMaxMode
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
import com.example.model.computeHorizontalWireCrossings
import com.example.model.orthogonalizeAnchors
import com.example.model.resolveDocumentWirePolylines
import com.example.model.resolveWirePolylinesDuringDrag
import com.example.sim.MotorcycleCircuitSolver
import com.example.sim.WireHealthStatus
import com.example.ui.EditorMode
import com.example.ui.MotoWireViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

  @Test
  fun `2-pin flasher relay oscillates without ground wire`() {
    val flComp = PlacedComponent("fl", ComponentType.FLASHER_RELAY, "2-Pin Flasher", 100f, 0f)
    val pins = ComponentPinCatalog.pinsFor(flComp)
    assertEquals(2, pins.size)
    assertTrue(pins.none { it.id == "GND" })

    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      flComp,
      PlacedComponent("sig", ComponentType.TURN_SIGNAL_L, "Left", 250f, 0f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 100f, 200f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "fl", "B_IN", WireColor.RED),
      WireConnection("w3", "fl", "L_OUT", "sig", "POS", WireColor.GREY),
      WireConnection("w4", "sig", "GND", "gnd", "GND", WireColor.GREEN),
    )
    val onSnap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.15f)
    val offSnap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.55f)
    assertTrue("2-pin flasher should blink ON without GND wire", onSnap.componentStates["sig"]?.flasherOn == true)
    assertFalse("2-pin flasher should alternate OFF phase", offSnap.componentStates["sig"]?.flasherOn == true)
  }

  @Test
  fun `cranking starter motor via starter relay or starter system does not blow parallel 15A main fuse`() {
    // 1. Classic AC-CDI Commuter with start button pressed
    val base = HarnessPresets.classicAcCdiCommuter()
    val crankingComps = base.components.map {
      if (it.id == "start_btn") it.copy(buttonPressed = true) else it
    }
    val snap = MotorcycleCircuitSolver.solve(crankingComps, base.wires, 420f, true, 0.1f)
    assertTrue("Starter motor must crank", snap.componentStates["starter"]?.isEnergized == true)
    assertFalse("15A main fuse must NOT blow when starter bypasses fuse", snap.trippedFuseIds.contains("fuse"))
    assertTrue(
      "Fuse current (${snap.componentStates["fuse"]?.currentAmps}) should reflect accessory+coil draw only (< 10A)",
      (snap.componentStates["fuse"]?.currentAmps ?: 99f) < 10f,
    )

    // 2. Starter + Solenoid (STARTER_SYSTEM) with 15A fuse feeding push button trigger
    val sysComps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("f", ComponentType.MAIN_FUSE, "15A Fuse", 100f, 0f, fuseRatingAmps = 15),
      PlacedComponent("btn", ComponentType.PUSH_BUTTON, "Start", 200f, 0f, buttonPressed = true),
      PlacedComponent("sys", ComponentType.STARTER_SYSTEM, "Starter+Sol", 320f, 0f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 150f, 200f),
    )
    val sysWires = listOf(
      WireConnection("s1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("s2", "b", "POS", "sys", "BAT_IN", WireColor.RED),
      WireConnection("s3", "b", "POS", "f", "IN", WireColor.RED),
      WireConnection("s4", "f", "OUT", "btn", "IN", WireColor.RED),
      WireConnection("s5", "btn", "OUT", "sys", "BTN_IN", WireColor.YELLOW),
      WireConnection("s6", "sys", "GND", "gnd", "GND", WireColor.GREEN),
    )
    val sysSnap = MotorcycleCircuitSolver.solve(sysComps, sysWires, 0f, false, 0.1f)
    assertTrue("STARTER_SYSTEM must crank when BTN_IN receives +12V", sysSnap.componentStates["sys"]?.isEnergized == true)
    assertFalse("15A fuse feeding start button must NOT blow", sysSnap.trippedFuseIds.contains("f"))
  }

  @Test
  fun `stator supports 4-wire half-wave, 5-wire half-wave, 4-wire full-wave, and 5-wire full-wave`() {
    val st4h = PlacedComponent("s1", ComponentType.STATOR_COIL, x = 0f, y = 0f, statorType = StatorType.FOUR_WIRE_HALF_WAVE)
    val st5h = PlacedComponent("s2", ComponentType.STATOR_COIL, x = 0f, y = 0f, statorType = StatorType.FIVE_WIRE_HALF_WAVE)
    val st4f = PlacedComponent("s3", ComponentType.STATOR_COIL, x = 0f, y = 0f, statorType = StatorType.FOUR_WIRE_FULL_WAVE)
    val st5f = PlacedComponent("s4", ComponentType.STATOR_COIL, x = 0f, y = 0f, statorType = StatorType.FIVE_WIRE_FULL_WAVE)

    assertEquals(4, ComponentPinCatalog.pinsFor(st4h).size)
    assertEquals(5, ComponentPinCatalog.pinsFor(st5h).size)
    assertTrue(ComponentPinCatalog.pinsFor(st5h).any { it.id == "CHARGE" })
    assertEquals(4, ComponentPinCatalog.pinsFor(st4f).size)
    assertTrue(ComponentPinCatalog.pinsFor(st4f).none { it.id == "EXCITER" })
    assertTrue(ComponentPinCatalog.pinsFor(st4f).any { it.id == "AC_2" })
    assertEquals(5, ComponentPinCatalog.pinsFor(st5f).size)
    assertTrue(ComponentPinCatalog.pinsFor(st5f).any { it.id == "AC_2" } && ComponentPinCatalog.pinsFor(st5f).any { it.id == "EXCITER" })

    // 5-wire half-wave charges battery via CHARGE tap while powering AC headlight via AC_OUT
    val hw5Comps = listOf(
      st5h,
      PlacedComponent("reg", ComponentType.REGULATOR_RECTIFIER, x = 200f, y = 0f, regulatorType = RegulatorType.HALF_WAVE_AC),
      PlacedComponent("b", ComponentType.BATTERY_12V, x = 400f, y = 0f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, x = 200f, y = 200f),
    )
    val hw5Wires = listOf(
      WireConnection("w1", "s2", "CHARGE", "reg", "AC_IN", WireColor.WHITE),
      WireConnection("w2", "s2", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w3", "reg", "DC_OUT", "b", "POS", WireColor.RED),
      WireConnection("w4", "reg", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w5", "b", "NEG", "gnd", "GND", WireColor.GREEN),
    )
    val hw5Snap = MotorcycleCircuitSolver.solve(hw5Comps, hw5Wires, 3000f, false, 0.1f)
    assertTrue("5-wire half-wave stator must charge battery", hw5Snap.chargingAmps > 0.5f)

    // 4-wire full-wave floating stator + Full-Wave regulator charges stronger than 5-wire half-wave
    val fw4Comps = listOf(
      st4f,
      PlacedComponent("reg", ComponentType.REGULATOR_RECTIFIER, x = 200f, y = 0f, regulatorType = RegulatorType.FULL_WAVE_SHUNT),
      PlacedComponent("b", ComponentType.BATTERY_12V, x = 400f, y = 0f),
      PlacedComponent("mm", ComponentType.MULTIMETER, x = 200f, y = 160f, multimeterMode = MultimeterMode.RESISTANCE),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, x = 200f, y = 320f),
    )
    val fw4Wires = listOf(
      WireConnection("w1", "s3", "AC_OUT", "reg", "AC_IN", WireColor.YELLOW),
      WireConnection("w2", "s3", "AC_2", "reg", "SENSE", WireColor.WHITE),
      WireConnection("w3", "reg", "DC_OUT", "b", "POS", WireColor.RED),
      WireConnection("w4", "reg", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w5", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w6", "mm", "POS", "s3", "AC_OUT", WireColor.YELLOW),
      WireConnection("w7", "mm", "COM", "s3", "AC_2", WireColor.WHITE),
    )
    val fw4Snap = MotorcycleCircuitSolver.solve(fw4Comps, fw4Wires, 3000f, false, 0.1f)
    assertTrue(
      "Full-wave stator + shunt reg (${fw4Snap.chargingAmps}A) must charge faster than half-wave (${hw5Snap.chargingAmps}A)",
      fw4Snap.chargingAmps > hw5Snap.chargingAmps,
    )
    assertEquals("1.3 Ω", fw4Snap.componentStates["mm"]?.meterPrimaryText)

    // 5-wire full-wave stator also drives AC-CDI spark while charging full-wave
    val fw5Comps = listOf(
      st5f,
      PlacedComponent("cdi", ComponentType.CDI_UNIT, x = 200f, y = 0f, cdiMode = CdiMode.AC_CDI),
      PlacedComponent("coil", ComponentType.IGNITION_COIL, x = 400f, y = 0f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, x = 200f, y = 200f),
    )
    val fw5Wires = listOf(
      WireConnection("a1", "s4", "EXCITER", "cdi", "AC_PWR", WireColor.BLACK_RED),
      WireConnection("a2", "s4", "PICKUP", "cdi", "PICKUP", WireColor.BLUE_YELLOW),
      WireConnection("a3", "s4", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("a4", "cdi", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("a5", "cdi", "COIL_OUT", "coil", "PRIMARY", WireColor.BLACK_YELLOW),
      WireConnection("a6", "coil", "GND", "gnd", "GND", WireColor.GREEN),
    )
    val fw5Snap = MotorcycleCircuitSolver.solve(fw5Comps, fw5Wires, 1800f, false, 0.1f)
    assertTrue("5-wire full-wave stator with exciter must fire AC-CDI spark", fw5Snap.isSparkFiring)
  }

  @Test
  fun `monostable timer delay module fires fixed one-shot pulse and does not retrigger while held`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("sw", ComponentType.TOGGLE_SWITCH, "Trig", 100f, 0f, switchClosed = false),
      PlacedComponent("mono", ComponentType.MONOSTABLE_TIMER, "Mono 555", 220f, 0f, timerDelaySec = 2.0f),
      PlacedComponent("horn", ComponentType.HORN, "Load", 380f, 0f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 220f, 200f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "mono", "VCC", WireColor.RED),
      WireConnection("w3", "b", "POS", "sw", "IN", WireColor.RED),
      WireConnection("w4", "sw", "OUT", "mono", "TRIG", WireColor.YELLOW),
      WireConnection("w5", "mono", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w6", "mono", "OUT", "horn", "IN", WireColor.BLUE),
      WireConnection("w7", "horn", "GND", "gnd", "GND", WireColor.GREEN),
    )

    // Idle before trigger
    val idleSnap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.5f)
    assertFalse(idleSnap.componentStates["horn"]?.isEnergized == true)

    // Rising edge on TRIG starts 2.0s one-shot pulse immediately
    val trigHighComps = comps.map { if (it.id == "sw") it.copy(switchClosed = true) else it }
    val tEdge = MotorcycleCircuitSolver.solve(trigHighComps, wires, 0f, false, 1.0f, timerTrackers = idleSnap.nextTimerTrackers)
    assertTrue("Monostable OUT must turn ON at trigger edge", tEdge.componentStates["horn"]?.isEnergized == true)

    // Release TRIG early at t=1.4s -> output stays ON for remainder of 2.0s pulse
    val tHold = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 1.4f, timerTrackers = tEdge.nextTimerTrackers)
    assertTrue("Monostable OUT must stay ON after brief trigger release", tHold.componentStates["horn"]?.isEnergized == true)

    // At t=3.2s (> 1.0 + 2.0) pulse ends
    val tDone = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 3.2f, timerTrackers = tHold.nextTimerTrackers)
    assertFalse("Monostable OUT must turn OFF once 2.0s elapsed", tDone.componentStates["horn"]?.isEnergized == true)

    // Holding TRIG continuously HIGH across the pulse end must NOT retrigger a second pulse
    val tHeldStart = MotorcycleCircuitSolver.solve(trigHighComps, wires, 0f, false, 4.0f, timerTrackers = tDone.nextTimerTrackers)
    assertTrue("New rising edge after LOW should start fresh pulse", tHeldStart.componentStates["horn"]?.isEnergized == true)
    val tHeldExpired = MotorcycleCircuitSolver.solve(trigHighComps, wires, 0f, false, 6.5f, timerTrackers = tHeldStart.nextTimerTrackers)
    assertFalse("Monostable must stay OFF after delay even if TRIG stays held HIGH", tHeldExpired.componentStates["horn"]?.isEnergized == true)
  }

  @Test
  fun `cdi supports 4-pin lifan ac, 4-pin xrm dc, 5-pin ac, 6-pin ac, and 6-pin dc variants`() {
    val cdi4Lifan = PlacedComponent("c1", ComponentType.CDI_UNIT, x = 0f, y = 0f, cdiMode = CdiMode.FOUR_PIN_LIFAN)
    val cdi4Xrm = PlacedComponent("c2", ComponentType.CDI_UNIT, x = 0f, y = 0f, cdiMode = CdiMode.FOUR_PIN_XRM)
    val cdi5 = PlacedComponent("c3", ComponentType.CDI_UNIT, x = 0f, y = 0f, cdiMode = CdiMode.AC_CDI)
    val cdi6Ac = PlacedComponent("c4", ComponentType.CDI_UNIT, x = 0f, y = 0f, cdiMode = CdiMode.SIX_PIN_AC)
    val cdi6Dc = PlacedComponent("c5", ComponentType.CDI_UNIT, x = 0f, y = 0f, cdiMode = CdiMode.DC_CDI)

    assertEquals(4, ComponentPinCatalog.pinsFor(cdi4Lifan).size)
    assertEquals(4, ComponentPinCatalog.pinsFor(cdi4Xrm).size)
    assertEquals(5, ComponentPinCatalog.pinsFor(cdi5).size)
    assertEquals(6, ComponentPinCatalog.pinsFor(cdi6Ac).size)
    assertEquals(6, ComponentPinCatalog.pinsFor(cdi6Dc).size)
    assertTrue(ComponentPinCatalog.pinsFor(cdi4Lifan).none { it.id == "KILL" })
    assertTrue(ComponentPinCatalog.pinsFor(cdi4Xrm).none { it.id == "KILL" })
    assertTrue(ComponentPinCatalog.pinsFor(cdi6Ac).any { it.id == "GND_2" })
    assertTrue(ComponentPinCatalog.pinsFor(cdi6Dc).any { it.id == "GND_2" })

    // 1. 4-Pin Lifan AC-CDI sparks from stator exciter and dies when exciter is grounded by kill switch
    val lifanComps = listOf(
      PlacedComponent("st", ComponentType.STATOR_COIL, x = 0f, y = 0f),
      cdi4Lifan,
      PlacedComponent("kill", ComponentType.KILL_SWITCH, x = 120f, y = 120f, killSwitchRun = true),
      PlacedComponent("coil", ComponentType.IGNITION_COIL, x = 250f, y = 0f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, x = 120f, y = 240f),
    )
    val lifanWires = listOf(
      WireConnection("w1", "st", "EXCITER", "c1", "AC_PWR", WireColor.BLACK_RED),
      WireConnection("w2", "st", "PICKUP", "c1", "PICKUP", WireColor.BLUE_YELLOW),
      WireConnection("w3", "st", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w4", "c1", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w5", "c1", "COIL_OUT", "coil", "PRIMARY", WireColor.BLACK_YELLOW),
      WireConnection("w6", "coil", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w7", "kill", "CDI_KILL", "c1", "AC_PWR", WireColor.BLACK_WHITE),
      WireConnection("w8", "kill", "GND", "gnd", "GND", WireColor.GREEN),
    )
    val lifanRun = MotorcycleCircuitSolver.solve(lifanComps, lifanWires, 1800f, false, 0.1f)
    assertTrue("4-pin Lifan AC CDI must spark", lifanRun.isSparkFiring)
    val lifanKilled = MotorcycleCircuitSolver.solve(
      lifanComps.map { if (it.id == "kill") it.copy(killSwitchRun = false) else it },
      lifanWires,
      1800f,
      false,
      0.1f,
    )
    assertFalse("Grounding 4-pin Lifan exciter via kill switch must stop spark", lifanKilled.isSparkFiring)

    // 2. 4-Pin XRM DC-CDI sparks from +12V battery without stator exciter
    val xrmComps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, x = 0f, y = 0f),
      PlacedComponent("st", ComponentType.STATOR_COIL, x = 0f, y = 160f, statorType = StatorType.FOUR_WIRE_FULL_WAVE),
      cdi4Xrm,
      PlacedComponent("coil", ComponentType.IGNITION_COIL, x = 260f, y = 0f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, x = 120f, y = 260f),
    )
    val xrmWires = listOf(
      WireConnection("x1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("x2", "b", "POS", "c2", "AC_PWR", WireColor.RED),
      WireConnection("x3", "st", "PICKUP", "c2", "PICKUP", WireColor.BLUE_YELLOW),
      WireConnection("x4", "st", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("x5", "c2", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("x6", "c2", "COIL_OUT", "coil", "PRIMARY", WireColor.BLACK_YELLOW),
      WireConnection("x7", "coil", "GND", "gnd", "GND", WireColor.GREEN),
    )
    val xrmSnap = MotorcycleCircuitSolver.solve(xrmComps, xrmWires, 1600f, false, 0.1f)
    assertTrue("4-pin XRM DC CDI must spark from +12V battery", xrmSnap.isSparkFiring)

    // 3. 6-Pin AC CDI sparks via secondary ground pin GND_2 and stops when KILL is grounded
    val sixAcComps = listOf(
      PlacedComponent("st", ComponentType.STATOR_COIL, x = 0f, y = 0f),
      cdi6Ac,
      PlacedComponent("kill", ComponentType.KILL_SWITCH, x = 120f, y = 160f, killSwitchRun = true),
      PlacedComponent("coil", ComponentType.IGNITION_COIL, x = 260f, y = 0f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, x = 120f, y = 280f),
    )
    val sixAcWires = listOf(
      WireConnection("a1", "st", "EXCITER", "c4", "AC_PWR", WireColor.BLACK_RED),
      WireConnection("a2", "st", "PICKUP", "c4", "PICKUP", WireColor.BLUE_YELLOW),
      WireConnection("a3", "st", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("a4", "c4", "GND_2", "gnd", "GND", WireColor.GREEN),
      WireConnection("a5", "c4", "COIL_OUT", "coil", "PRIMARY", WireColor.BLACK_YELLOW),
      WireConnection("a6", "coil", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("a7", "kill", "CDI_KILL", "c4", "KILL", WireColor.BLACK_WHITE),
      WireConnection("a8", "kill", "GND", "gnd", "GND", WireColor.GREEN),
    )
    val sixAcRun = MotorcycleCircuitSolver.solve(sixAcComps, sixAcWires, 1800f, false, 0.1f)
    assertTrue("6-pin AC CDI must spark when grounded on GND_2", sixAcRun.isSparkFiring)
    val sixAcKilled = MotorcycleCircuitSolver.solve(
      sixAcComps.map { if (it.id == "kill") it.copy(killSwitchRun = false) else it },
      sixAcWires,
      1800f,
      false,
      0.1f,
    )
    assertFalse("6-pin AC CDI KILL pin must suppress spark", sixAcKilled.isSparkFiring)
  }

  @Test
  fun `per-wire branch current isolates starter cable from parallel fuse wire`() {
    val base = HarnessPresets.classicAcCdiCommuter()
    val crankingComps = base.components.map {
      if (it.id == "start_btn") it.copy(buttonPressed = true) else it
    }
    val snap = MotorcycleCircuitSolver.solve(crankingComps, base.wires, 420f, true, 0.1f)

    val starterCable = snap.wireStates["w9"]
    val starterOutCable = snap.wireStates["w21c"]
    val fuseWire = snap.wireStates["w8"]
    assertTrue("Starter 8 AWG feed cable must carry ~42A during crank (was ${starterCable?.currentAmps})", (starterCable?.currentAmps ?: 0f) >= 40f)
    assertTrue("Starter 8 AWG motor cable must carry ~42A during crank (was ${starterOutCable?.currentAmps})", (starterOutCable?.currentAmps ?: 0f) >= 40f)
    assertEquals(WireGauge.AWG_8, starterCable?.gauge)
    assertTrue("8 AWG cable should stay safe during 42A crank", starterCable?.healthStatus in setOf(WireHealthStatus.WARM, WireHealthStatus.OK))
    assertTrue("Parallel 14 AWG fuse wire must isolate accessory draw (< 6A, was ${fuseWire?.currentAmps})", (fuseWire?.currentAmps ?: 99f) < 6.0f)
    assertEquals(WireHealthStatus.OK, fuseWire?.healthStatus)
  }

  @Test
  fun `undersized 20 AWG wire flags thermal overload and upgrading to 8 AWG resolves it`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("mtr", ComponentType.STARTER_MOTOR, "Starter", 220f, 0f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 110f, 200f),
    )
    val thinWires = listOf(
      WireConnection("w_bat_gnd", "b", "NEG", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_8),
      WireConnection("w_thin_pos", "b", "POS", "mtr", "POS", WireColor.RED, WireGauge.AWG_20),
      WireConnection("w_mtr_gnd", "mtr", "GND", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_8),
    )
    val hotSnap = MotorcycleCircuitSolver.solve(comps, thinWires, 0f, false, 0.1f)
    val thinState = hotSnap.wireStates["w_thin_pos"]!!
    assertEquals(WireHealthStatus.OVERLOAD_CRITICAL, thinState.healthStatus)
    assertTrue("20 AWG at 42A must compute high estimated temp", thinState.estimatedTempC > 120f)
    assertEquals(WireGauge.AWG_8, thinState.recommendedGauge)

    // Upgrading the undersized wire to 8 AWG resolves the overload
    val thickWires = thinWires.map {
      if (it.id == "w_thin_pos") it.copy(gauge = WireGauge.AWG_8) else it
    }
    val coolSnap = MotorcycleCircuitSolver.solve(comps, thickWires, 0f, false, 0.1f)
    val thickState = coolSnap.wireStates["w_thin_pos"]!!
    assertEquals(WireHealthStatus.WARM, thickState.healthStatus)
    assertTrue("8 AWG temp must stay cool (<60C, was ${thickState.estimatedTempC})", thickState.estimatedTempC < 60f)
  }

  @Test
  fun `wire analysis detects open ground, raw ac to dc battery, dead short, and blown fuse per wire`() {
    // 1. Missing Ground on Horn + Raw Stator AC wired to Battery POS
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("st", ComponentType.STATOR_COIL, "Stator", 0f, 160f),
      PlacedComponent("horn", ComponentType.HORN, "Horn", 240f, 0f),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 120f, 280f),
    )
    val issueWires = listOf(
      WireConnection("w_b_gnd", "b", "NEG", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_8),
      WireConnection("w_st_gnd", "st", "GND", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_16),
      WireConnection("w_horn_pwr", "b", "POS", "horn", "IN", WireColor.PINK, WireGauge.AWG_16), // horn GND missing!
      WireConnection("w_raw_ac", "st", "AC_OUT", "b", "POS", WireColor.YELLOW, WireGauge.AWG_14), // raw AC on battery!
    )
    val issueSnap = MotorcycleCircuitSolver.solve(comps, issueWires, 1800f, false, 0.1f)
    assertEquals(WireHealthStatus.WIRING_ISSUE, issueSnap.wireStates["w_horn_pwr"]?.healthStatus)
    assertTrue(issueSnap.wireStates["w_horn_pwr"]?.analysisTitle?.contains("Missing Ground") == true)
    assertEquals(WireHealthStatus.WIRING_ISSUE, issueSnap.wireStates["w_raw_ac"]?.healthStatus)
    assertTrue(issueSnap.wireStates["w_raw_ac"]?.analysisTitle?.contains("Raw Stator AC") == true)

    // 2. Dead Short directly across Battery + Blown Fuse wire
    val shortComps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("f", ComponentType.MAIN_FUSE, "5A Fuse", 120f, 0f, fuseRatingAmps = 5, fuseBlown = true),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 120f, 200f),
    )
    val shortWires = listOf(
      WireConnection("w_b_neg", "b", "NEG", "gnd", "GND", WireColor.GREEN, WireGauge.AWG_8),
      WireConnection("w_short", "b", "POS", "gnd", "GND", WireColor.RED, WireGauge.AWG_16),
      WireConnection("w_fuse_in", "b", "POS", "f", "IN", WireColor.RED, WireGauge.AWG_14),
    )
    val shortSnap = MotorcycleCircuitSolver.solve(shortComps, shortWires, 0f, false, 0.1f)
    assertEquals(WireHealthStatus.SHORT_CIRCUIT, shortSnap.wireStates["w_short"]?.healthStatus)
    assertTrue(shortSnap.wireStates["w_short"]?.analysisTitle?.contains("DEAD SHORT") == true)
    // w_fuse_in sits on the shorted POS rail (or blown fuse) and must NOT pretend to be OK
    assertEquals(WireHealthStatus.WIRING_ISSUE, shortSnap.wireStates["w_fuse_in"]?.healthStatus)
  }

  private fun createFakeRepo(): HarnessRepository {
    val flow = MutableStateFlow<List<SavedHarnessEntity>>(emptyList())
    val dao = object : SavedHarnessDao {
      override fun observeAllHarnesses(): Flow<List<SavedHarnessEntity>> = flow
      override suspend fun upsertHarness(entity: SavedHarnessEntity) {
        flow.value = flow.value.filterNot { it.id == entity.id } + entity
      }
      override suspend fun deleteHarnessById(id: String) {
        flow.value = flow.value.filterNot { it.id == id }
      }
    }
    return HarnessRepository(dao)
  }

  @Test
  fun `signal indicator, dashboard light, and hi-beam indicator illuminate independently and require ground`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("swL", ComponentType.TOGGLE_SWITCH, "Left Sw", 120f, 0f, switchClosed = true),
      PlacedComponent("swR", ComponentType.TOGGLE_SWITCH, "Right Sw", 120f, 120f, switchClosed = false),
      PlacedComponent("swHi", ComponentType.TOGGLE_SWITCH, "Hi Sw", 120f, 240f, switchClosed = true),
      PlacedComponent("sigInd", ComponentType.SIGNAL_INDICATOR, "Sig Ind", 300f, 0f, lightTech = LightTechnology.LED),
      PlacedComponent("dashLt", ComponentType.DASHBOARD_LIGHT, "Dash", 300f, 140f, lightTech = LightTechnology.LED),
      PlacedComponent("hiInd", ComponentType.HIGH_BEAM_INDICATOR, "Hi Ind", 300f, 280f, lightTech = LightTechnology.LED),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 160f, 400f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "swL", "IN", WireColor.RED),
      WireConnection("w3", "b", "POS", "swR", "IN", WireColor.RED),
      WireConnection("w4", "b", "POS", "swHi", "IN", WireColor.RED),
      WireConnection("w5", "swL", "OUT", "sigInd", "L_IN", WireColor.ORANGE),
      WireConnection("w6", "swR", "OUT", "sigInd", "R_IN", WireColor.LIGHT_BLUE),
      WireConnection("w7", "sigInd", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w8", "b", "POS", "dashLt", "PWR", WireColor.BROWN),
      WireConnection("w9", "dashLt", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w10", "swHi", "OUT", "hiInd", "IN", WireColor.BLUE),
      WireConnection("w11", "hiInd", "GND", "gnd", "GND", WireColor.GREEN),
    )

    val leftOnlySnap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.1f)
    val sigStateL = leftOnlySnap.componentStates["sigInd"]!!
    assertTrue("Left arrow must light when L_IN powered", sigStateL.lowBeamActive)
    assertFalse("Right arrow must stay dark when R_IN unpowered", sigStateL.highBeamActive)
    assertTrue("Dashboard light must glow when PWR + GND wired", leftOnlySnap.componentStates["dashLt"]?.isEnergized == true)
    assertTrue("Hi-Beam indicator must light when IN + GND wired", leftOnlySnap.componentStates["hiInd"]?.highBeamActive == true)

    val bothComps = comps.map { if (it.id == "swR") it.copy(switchClosed = true) else it }
    val hazardSnap = MotorcycleCircuitSolver.solve(bothComps, wires, 0f, false, 0.1f)
    assertTrue(hazardSnap.componentStates["sigInd"]?.lowBeamActive == true)
    assertTrue(hazardSnap.componentStates["sigInd"]?.highBeamActive == true)

    // Removing GND from indicators turns them OFF
    val noGndWires = wires.filterNot { it.id in setOf("w7", "w9", "w11") }
    val noGndSnap = MotorcycleCircuitSolver.solve(bothComps, noGndWires, 0f, false, 0.1f)
    assertFalse("Signal indicator needs GND", noGndSnap.componentStates["sigInd"]?.isEnergized == true)
    assertFalse("Dash light needs GND", noGndSnap.componentStates["dashLt"]?.isEnergized == true)
    assertFalse("Hi-beam indicator needs GND", noGndSnap.componentStates["hiInd"]?.isEnergized == true)
  }

  @Test
  fun `custom street tracker prebuild sparks, drives tachometer, and lights all dashboard indicators`() {
    val prebuild = HarnessPresets.customStreetTrackerPrebuild()
    assertTrue("Prebuild must contain grouped parts", prebuild.components.any { it.groupId != null })

    val snap = MotorcycleCircuitSolver.solve(prebuild.components, prebuild.wires, 3200f, false, 0.15f)
    assertTrue("Street Tracker prebuild must fire spark", snap.isSparkFiring)
    assertEquals("3200", snap.componentStates["tach"]?.meterPrimaryText)
    assertTrue("Left signal indicator must blink", snap.componentStates["sig_ind_l"]?.flasherOn == true)
    assertFalse("Right signal indicator must stay dark when switch is LEFT", snap.componentStates["sig_ind_r"]?.flasherOn == true)
    assertTrue("Hi beam indicator must glow on HIGH", snap.componentStates["hi_ind"]?.highBeamActive == true)
    assertTrue("Dashboard backlight must glow", snap.componentStates["dash_lt"]?.isEnergized == true)
  }

  @Test
  fun `json export and import roundtrip preserves indicator types, wire gauges, custom wattages, and group metadata`() {
    val repo = createFakeRepo()
    val base = HarnessPresets.customStreetTrackerPrebuild()
    val original = base.copy(
      components = base.components.map { c ->
        if (c.id == "headlight") c.copy(customLowWattage = 18, customHighWattage = 55) else c
      }
    )
    val json = repo.exportHarnessToJson(original)

    val parsedResult = repo.importHarnessFromJson(json)
    assertTrue("Valid exported JSON must import cleanly", parsedResult.isSuccess)
    val parsed = parsedResult.getOrThrow()
    assertEquals(original.name, parsed.name)
    assertEquals(original.components.size, parsed.components.size)
    assertEquals(original.wires.size, parsed.wires.size)
    assertEquals("Cockpit", parsed.components.first { it.id == "sig_ind_l" }.groupName)
    assertEquals("Cockpit", parsed.components.first { it.id == "sig_ind_r" }.groupName)
    val parsedHeadlight = parsed.components.first { it.id == "headlight" }
    assertEquals(18, parsedHeadlight.effectiveLowWattage())
    assertEquals(55, parsedHeadlight.effectiveHighWattage())
    assertEquals(WireGauge.AWG_8, parsed.wires.first { it.id == "st10" }.gauge)

    assertTrue("Empty JSON must fail cleanly", repo.importHarnessFromJson("   ").isFailure)
    assertTrue("Malformed JSON must fail cleanly", repo.importHarnessFromJson("{bad json").isFailure)
  }

  @Test
  fun `group mode multi-select, move together, group naming, alignment, duplication, and prebuild insertion work`() {
    val vm = MotoWireViewModel(createFakeRepo())
    val prebuilds = HarnessPresets.allPrebuildAssemblies()
    assertTrue("Expected >= 6 modular prebuilds", prebuilds.size >= 6)

    val starterPack = prebuilds.first { it.id == "pb_starter_pack" }
    vm.insertPrebuildAssembly(starterPack, targetWorldX = 200f, targetWorldY = 200f)

    val docAfterInsert = vm.activeDocument.value
    assertEquals(starterPack.components.size, docAfterInsert.components.size)
    assertEquals(starterPack.wires.size, docAfterInsert.wires.size)
    assertTrue(docAfterInsert.components.all { it.groupId != null && it.groupName == starterPack.name })
    assertEquals(starterPack.components.size, vm.groupSelectionIds.value.size)

    // Switch to Group mode and drag whole selection together by (+40, +20)
    vm.setEditorMode(EditorMode.GROUP)
    val firstCompBefore = vm.activeDocument.value.components.first()
    val secondCompBefore = vm.activeDocument.value.components[1]
    vm.moveComponent(firstCompBefore.id, 40f, 20f, snap = true)
    val firstCompAfter = vm.activeDocument.value.components.first { it.id == firstCompBefore.id }
    val secondCompAfter = vm.activeDocument.value.components.first { it.id == secondCompBefore.id }
    assertEquals(firstCompBefore.x + 40f, firstCompAfter.x, 0.1f)
    assertEquals(secondCompBefore.x + 40f, secondCompAfter.x, 0.1f)
    assertEquals(secondCompBefore.y + 20f, secondCompAfter.y, 0.1f)

    // Align row & duplicate with internal wires
    vm.alignGroupSelection(alignRow = true)
    val rowYs = vm.activeDocument.value.components.map { it.y }.distinct()
    assertEquals("Align Row must place all selected components on same Y coordinate", 1, rowYs.size)

    vm.duplicateGroupSelection()
    assertEquals(starterPack.components.size * 2, vm.activeDocument.value.components.size)
    assertEquals(starterPack.wires.size * 2, vm.activeDocument.value.wires.size)

    // Rename group & ungroup
    vm.groupSelectedComponents("Cloned Starter")
    assertTrue(vm.groupSelectionIds.value.all { id ->
      vm.activeDocument.value.components.first { it.id == id }.groupName == "Cloned Starter"
    })
    vm.ungroupSelected()
    assertTrue(vm.groupSelectionIds.value.all { id ->
      vm.activeDocument.value.components.first { it.id == id }.groupId == null
    })
  }

  @Test
  fun `separate left and right signal indicators light independently and require ground`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("swL", ComponentType.TOGGLE_SWITCH, "Left Sw", 120f, 0f, switchClosed = true),
      PlacedComponent("swR", ComponentType.TOGGLE_SWITCH, "Right Sw", 120f, 120f, switchClosed = false),
      PlacedComponent("indL", ComponentType.SIGNAL_INDICATOR_L, "Ind L", 300f, 0f, lightTech = LightTechnology.LED, customWattage = 6),
      PlacedComponent("indR", ComponentType.SIGNAL_INDICATOR_R, "Ind R", 300f, 120f, lightTech = LightTechnology.LED, customWattage = 6),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 160f, 260f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "swL", "IN", WireColor.RED),
      WireConnection("w3", "b", "POS", "swR", "IN", WireColor.RED),
      WireConnection("w4", "swL", "OUT", "indL", "POS", WireColor.ORANGE),
      WireConnection("w5", "indL", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w6", "swR", "OUT", "indR", "POS", WireColor.LIGHT_BLUE),
      WireConnection("w7", "indR", "GND", "gnd", "GND", WireColor.GREEN),
    )

    val leftSnap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.1f)
    assertTrue("Left indicator must light when POS + GND powered", leftSnap.componentStates["indL"]?.flasherOn == true)
    assertFalse("Right indicator must remain off", leftSnap.componentStates["indR"]?.flasherOn == true)
    assertTrue((leftSnap.componentStates["indL"]?.currentAmps ?: 0f) > 0.4f)

    val noGndSnap = MotorcycleCircuitSolver.solve(comps, wires.filterNot { it.id == "w5" }, 0f, false, 0.1f)
    assertFalse("Left indicator without GND must not energize", noGndSnap.componentStates["indL"]?.isEnergized == true)
  }

  @Test
  fun `manual LO and HI wattage on headlight and aux light drive distinct currents`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("beam", ComponentType.HEADLIGHT_SWITCH, "Beam", 120f, 0f, beamSwitchState = BeamSwitchState.LOW),
      PlacedComponent(
        "hl",
        ComponentType.HEADLIGHT,
        "Headlight",
        260f,
        0f,
        lightTech = LightTechnology.BULB,
        customLowWattage = 15,
        customHighWattage = 60,
      ),
      PlacedComponent(
        "aux",
        ComponentType.AUX_LIGHT,
        "Aux",
        260f,
        140f,
        lightTech = LightTechnology.LED,
        customLowWattage = 12,
        customHighWattage = 48,
      ),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 140f, 260f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "beam", "IN", WireColor.RED),
      WireConnection("w3", "beam", "LO", "hl", "LO", WireColor.WHITE),
      WireConnection("w4", "beam", "HI", "hl", "HI", WireColor.BLUE),
      WireConnection("w5", "hl", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w6", "beam", "LO", "aux", "LO", WireColor.WHITE),
      WireConnection("w7", "beam", "HI", "aux", "HI", WireColor.BLUE),
      WireConnection("w8", "aux", "GND", "gnd", "GND", WireColor.GREEN),
    )

    val loSnap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.1f)
    val hlLoAmps = loSnap.componentStates["hl"]!!.currentAmps
    val auxLoAmps = loSnap.componentStates["aux"]!!.currentAmps
    assertTrue("15W LO headlight should draw ~1.3A, got $hlLoAmps", hlLoAmps in 1.0f..1.6f)
    assertTrue("12W LO aux LED should draw ~0.95A, got $auxLoAmps", auxLoAmps in 0.7f..1.2f)

    val hiComps = comps.map { if (it.id == "beam") it.copy(beamSwitchState = BeamSwitchState.HIGH) else it }
    val hiSnap = MotorcycleCircuitSolver.solve(hiComps, wires, 0f, false, 0.1f)
    val hlHiAmps = hiSnap.componentStates["hl"]!!.currentAmps
    val auxHiAmps = hiSnap.componentStates["aux"]!!.currentAmps
    assertTrue("60W HI headlight should draw ~5A (>3x LO), got $hlHiAmps", hlHiAmps > hlLoAmps * 3.0f)
    assertTrue("48W HI aux LED should draw ~3.8A (>3x LO), got $auxHiAmps", auxHiAmps > auxLoAmps * 3.0f)
  }

  @Test
  fun `manual TAIL and BRAKE wattage on taillight drive distinct currents`() {
    val comps = listOf(
      PlacedComponent("b", ComponentType.BATTERY_12V, "Batt", 0f, 0f),
      PlacedComponent("brk", ComponentType.BRAKE_SWITCH, "Brake", 120f, 100f, brakePressed = false),
      PlacedComponent(
        "tail",
        ComponentType.TAILLIGHT,
        "Tail",
        280f,
        40f,
        lightTech = LightTechnology.BULB,
        customTailWattage = 3,
        customBrakeWattage = 28,
      ),
      PlacedComponent("gnd", ComponentType.GROUND_BUS, "GND", 140f, 220f),
    )
    val wires = listOf(
      WireConnection("w1", "b", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w2", "b", "POS", "tail", "TAIL", WireColor.BROWN),
      WireConnection("w3", "b", "POS", "brk", "IN", WireColor.BLACK),
      WireConnection("w4", "brk", "OUT", "tail", "BRAKE", WireColor.GREEN_YELLOW),
      WireConnection("w5", "tail", "GND", "gnd", "GND", WireColor.GREEN),
    )

    val tailOnlySnap = MotorcycleCircuitSolver.solve(comps, wires, 0f, false, 0.1f)
    val tailAmps = tailOnlySnap.componentStates["tail"]!!.currentAmps
    assertTrue("3W tail should draw ~0.26A, got $tailAmps", tailAmps in 0.15f..0.4f)

    val brakeComps = comps.map { if (it.id == "brk") it.copy(brakePressed = true) else it }
    val brakeSnap = MotorcycleCircuitSolver.solve(brakeComps, wires, 0f, false, 0.1f)
    val brakeAmps = brakeSnap.componentStates["tail"]!!.currentAmps
    assertTrue("3W tail + 28W brake should draw ~2.6A, got $brakeAmps", brakeAmps > 2.1f)
  }

  @Test
  fun `viewModel setLightChannelWattage updates single, LO, HI, TAIL, and BRAKE slots`() {
    val vm = MotoWireViewModel(createFakeRepo())
    vm.addComponent(ComponentType.HEADLIGHT, 100f, 100f)
    vm.addComponent(ComponentType.TAILLIGHT, 220f, 100f)
    vm.addComponent(ComponentType.SIGNAL_INDICATOR_L, 340f, 100f)

    val hlId = vm.activeDocument.value.components.first { it.type == ComponentType.HEADLIGHT }.id
    val tailId = vm.activeDocument.value.components.first { it.type == ComponentType.TAILLIGHT }.id
    val indId = vm.activeDocument.value.components.first { it.type == ComponentType.SIGNAL_INDICATOR_L }.id

    vm.setLightChannelWattage(hlId, LightWattageSlot.LOW_BEAM, 22)
    vm.setLightChannelWattage(hlId, LightWattageSlot.HIGH_BEAM, 65)
    vm.setLightChannelWattage(tailId, LightWattageSlot.TAIL, 4)
    vm.setLightChannelWattage(tailId, LightWattageSlot.BRAKE, 30)
    vm.setLightChannelWattage(indId, LightWattageSlot.SINGLE, 9)

    val docs = vm.activeDocument.value.components
    val hl = docs.first { it.id == hlId }
    val tail = docs.first { it.id == tailId }
    val ind = docs.first { it.id == indId }

    assertEquals(22, hl.effectiveLowWattage())
    assertEquals(65, hl.effectiveHighWattage())
    assertEquals(4, tail.effectiveTailWattage())
    assertEquals(30, tail.effectiveBrakeWattage())
    assertEquals(9, ind.effectiveWattage())
  }

  @Test
  fun `adjustable component icon scale updates dimensions, pin offsets, JSON roundtrip, and undo`() {
    val repo = createFakeRepo()
    val vm = MotoWireViewModel(repo)
    vm.addComponent(ComponentType.BATTERY_12V, 100f, 100f)
    val battId = vm.activeDocument.value.components.first().id

    val initialBatt = vm.activeDocument.value.components.first { it.id == battId }
    assertEquals(1.0f, initialBatt.effectiveScale(), 0.001f)
    assertEquals(ComponentType.BATTERY_12V.widthDp, initialBatt.scaledWidthDp(), 0.01f)

    // Resize to 1.5x with undo recorded
    vm.setComponentScale(battId, 1.5f, recordUndo = true)
    val enlarged = vm.activeDocument.value.components.first { it.id == battId }
    assertEquals(1.5f, enlarged.effectiveScale(), 0.001f)
    assertEquals(ComponentType.BATTERY_12V.widthDp * 1.5f, enlarged.scaledWidthDp(), 0.01f)
    assertEquals(ComponentType.BATTERY_12V.heightDp * 1.5f, enlarged.scaledHeightDp(), 0.01f)

    // Pin offsets must track scaled right/bottom edges
    val (posX, posY) = ComponentPinCatalog.pinOffset(enlarged, "POS")
    assertEquals(enlarged.x + enlarged.scaledWidthDp(), posX, 0.01f)
    assertEquals(enlarged.y + enlarged.scaledHeightDp() * 0.32f, posY, 0.01f)

    // Clamping bounds (0.6f..2.0f)
    vm.setComponentScale(battId, 5.0f, recordUndo = false)
    assertEquals(2.0f, vm.activeDocument.value.components.first { it.id == battId }.effectiveScale(), 0.001f)
    vm.setComponentScale(battId, 0.1f, recordUndo = false)
    assertEquals(0.6f, vm.activeDocument.value.components.first { it.id == battId }.effectiveScale(), 0.001f)

    // JSON roundtrip preserves iconScale
    val json = repo.exportHarnessToJson(vm.activeDocument.value)
    val imported = repo.importHarnessFromJson(json).getOrThrow()
    assertEquals(0.6f, imported.components.first { it.id == battId }.effectiveScale(), 0.001f)

    // Undo restores 1.0f prior to resize
    vm.undo()
    assertEquals(1.0f, vm.activeDocument.value.components.first { it.id == battId }.effectiveScale(), 0.001f)

    // Move transform undo restores original position
    vm.beginTransformUndo()
    vm.moveComponent(battId, 40f, 60f, snap = true)
    assertEquals(140f, vm.activeDocument.value.components.first { it.id == battId }.x, 0.01f)
    assertEquals(160f, vm.activeDocument.value.components.first { it.id == battId }.y, 0.01f)
    vm.undo()
    assertEquals(100f, vm.activeDocument.value.components.first { it.id == battId }.x, 0.01f)
    assertEquals(100f, vm.activeDocument.value.components.first { it.id == battId }.y, 0.01f)
  }

  @Test
  fun `custom wire waypoints route freely, edit bends, move with groups, and persist in JSON`() {
    val repo = createFakeRepo()
    val vm = MotoWireViewModel(repo)
    vm.addComponent(ComponentType.BATTERY_12V, 60f, 100f)
    vm.addComponent(ComponentType.MAIN_FUSE, 320f, 100f)
    val batt = vm.activeDocument.value.components.first { it.type == ComponentType.BATTERY_12V }
    val fuse = vm.activeDocument.value.components.first { it.type == ComponentType.MAIN_FUSE }

    val customPts = listOf(WirePoint(220f, 40f), WirePoint(280f, 40f))
    vm.addWire(batt.id, "POS", fuse.id, "IN", waypoints = customPts)
    val wire = vm.activeDocument.value.wires.first()
    assertEquals(customPts, wire.waypoints)

    val poly = wire.polylinePoints(batt, fuse)
    assertTrue("Expected orthogonal segments with pin stubs, got ${poly.size}", poly.size >= 4)
    assertTrue(poly.any { kotlin.math.abs(it.x - 220f) < 0.01f && kotlin.math.abs(it.y - 40f) < 0.01f })
    assertTrue(poly.any { kotlin.math.abs(it.x - 280f) < 0.01f && kotlin.math.abs(it.y - 40f) < 0.01f })
    for (i in 0 until poly.size - 1) {
      val dx = kotlin.math.abs(poly[i + 1].x - poly[i].x)
      val dy = kotlin.math.abs(poly[i + 1].y - poly[i].y)
      assertTrue("Segment $i must be strictly H or V, got dx=$dx dy=$dy", dx <= 0.05f || dy <= 0.05f)
    }

    // Add bend creates an orthogonal rectangular jog without diagonal segments
    val prevCount = wire.waypoints.size
    vm.addWireBend(wire.id)
    val afterBend = vm.activeDocument.value.wires.first()
    assertTrue(afterBend.waypoints.size > prevCount)
    val bendPoly = afterBend.polylinePoints(batt, fuse)
    for (i in 0 until bendPoly.size - 1) {
      val dx = kotlin.math.abs(bendPoly[i + 1].x - bendPoly[i].x)
      val dy = kotlin.math.abs(bendPoly[i + 1].y - bendPoly[i].y)
      assertTrue("Bent segment $i must be strictly H or V, got dx=$dx dy=$dy", dx <= 0.05f || dy <= 0.05f)
    }
    vm.removeWireBend(wire.id, waypointIndex = 1)
    assertEquals(afterBend.waypoints.size - 1, vm.activeDocument.value.wires.first().waypoints.size)
    vm.resetWireToAutoPath(wire.id)
    assertTrue(vm.activeDocument.value.wires.first().waypoints.isEmpty())
    vm.undo()
    assertEquals(afterBend.waypoints.size - 1, vm.activeDocument.value.wires.first().waypoints.size)

    // Restoring original 2 waypoints via undo back to custom wire creation
    vm.undo()
    vm.undo()
    assertEquals(2, vm.activeDocument.value.wires.first().waypoints.size)

    // Moving a group shifts internal custom wire waypoints with the components
    vm.setEditorMode(EditorMode.GROUP)
    vm.toggleGroupSelection(batt.id)
    vm.toggleGroupSelection(fuse.id)
    vm.moveComponent(batt.id, 40f, 20f, snap = true)
    val shiftedWire = vm.activeDocument.value.wires.first()
    assertEquals(260f, shiftedWire.waypoints[0].x, 0.01f)
    assertEquals(60f, shiftedWire.waypoints[0].y, 0.01f)

    // JSON export/import roundtrip preserves custom waypoints
    val json = repo.exportHarnessToJson(vm.activeDocument.value)
    val imported = repo.importHarnessFromJson(json).getOrThrow()
    assertEquals(shiftedWire.waypoints, imported.wires.first().waypoints)
  }

  @Test
  fun `orthogonalizeAnchors converts arbitrary diagonal points into strict H-V segments without spikes`() {
    val diag = listOf(WirePoint(10f, 20f), WirePoint(110f, 85f), WirePoint(240f, 150f))
    val ortho = orthogonalizeAnchors(diag, startHorizontal = true)
    assertTrue(ortho.size >= 4)
    assertEquals(10f, ortho.first().x, 0.01f)
    assertEquals(20f, ortho.first().y, 0.01f)
    assertEquals(240f, ortho.last().x, 0.01f)
    assertEquals(150f, ortho.last().y, 0.01f)
    for (i in 0 until ortho.size - 1) {
      val dx = kotlin.math.abs(ortho[i + 1].x - ortho[i].x)
      val dy = kotlin.math.abs(ortho[i + 1].y - ortho[i].y)
      assertTrue("Segment $i must be strictly H or V, got dx=$dx dy=$dy", dx <= 0.05f || dy <= 0.05f)
    }

    // Single diagonal waypoint produces zero backtracking reversals
    val singleWp = orthogonalizeAnchors(
      listOf(WirePoint(0f, 100f), WirePoint(60f, 40f), WirePoint(140f, 100f)),
      startHorizontal = true,
    )
    for (i in 0 until singleWp.size - 1) {
      val dx = kotlin.math.abs(singleWp[i + 1].x - singleWp[i].x)
      val dy = kotlin.math.abs(singleWp[i + 1].y - singleWp[i].y)
      assertTrue(dx <= 0.05f || dy <= 0.05f)
      assertTrue("Horizontal x should advance monotonically", singleWp[i + 1].x >= singleWp[i].x - 0.01f)
    }
  }

  @Test
  fun `computeHorizontalWireCrossings detects interior crossings and ignores shared endpoints`() {
    val polylines = listOf(
      // Wire 0: Horizontal at y=100 from x=20..200
      listOf(WirePoint(20f, 100f), WirePoint(200f, 100f)),
      // Wire 1: Vertical crossing Wire 0 at x=120
      listOf(WirePoint(120f, 40f), WirePoint(120f, 180f)),
      // Wire 2: Vertical sharing left endpoint x=20 (should NOT count as a crossover)
      listOf(WirePoint(20f, 40f), WirePoint(20f, 180f)),
      // Wire 3: Parallel horizontal line (should NOT count as a crossover)
      listOf(WirePoint(40f, 100f), WirePoint(180f, 100f)),
    )
    val wire0Crossings = computeHorizontalWireCrossings(0, polylines)
    assertEquals(listOf(120f), wire0Crossings[0])
    val wire1Crossings = computeHorizontalWireCrossings(1, polylines)
    assertTrue("Vertical segment carries no horizontal bridge", wire1Crossings.isEmpty())
  }

  @Test
  fun `resolveDocumentWirePolylines separates parallel wires sharing the same straight line`() {
    val j1 = PlacedComponent(id = "j1", type = ComponentType.JUNCTION_NODE, x = 100f, y = 100f)
    val j2 = PlacedComponent(id = "j2", type = ComponentType.JUNCTION_NODE, x = 500f, y = 100f)
    val compMap = listOf(j1, j2).associateBy { it.id }

    // Three horizontal wires all aligned along the exact same y coordinate with no obstacle in between
    val w1 = WireConnection("w1", "j1", "C", "j2", "A")
    val w2 = WireConnection("w2", "j1", "C", "j2", "A")
    val w3 = WireConnection("w3", "j1", "C", "j2", "A")
    val resolved = resolveDocumentWirePolylines(listOf(w1, w2, w3), compMap)

    val pts1 = resolved.getValue("w1")
    val pts2 = resolved.getValue("w2")
    val pts3 = resolved.getValue("w3")
    assertEquals(2, pts1.size)
    assertTrue("Second horizontal wire on same straight should detour to a parallel lane", pts2.size >= 4)
    assertTrue("Third horizontal wire on same straight should detour to a distinct lane", pts3.size >= 4)

    // Verify zero long collinear overlap (>= 16dp) across resolved polylines and strict H/V segments
    val allLists = listOf(pts1, pts2, pts3)
    for (pts in allLists) {
      for (i in 0 until pts.size - 1) {
        val dx = kotlin.math.abs(pts[i + 1].x - pts[i].x)
        val dy = kotlin.math.abs(pts[i + 1].y - pts[i].y)
        assertTrue("Segment must remain H or V", dx <= 0.05f || dy <= 0.05f)
      }
    }
    val w2MainY = pts2[pts2.size / 2].y
    val w3MainY = pts3[pts3.size / 2].y
    val w1Y = pts1[0].y
    assertTrue("Wire 2 lane must separate from Wire 1", kotlin.math.abs(w2MainY - w1Y) >= 8f)
    assertTrue("Wire 3 lane must separate from Wire 1", kotlin.math.abs(w3MainY - w1Y) >= 8f)
    assertTrue("Wire 2 and Wire 3 lanes must separate from each other", kotlin.math.abs(w2MainY - w3MainY) >= 8f)
  }

  @Test
  fun `resolveDocumentWirePolylines fans out shared midX vertical auto-bus legs cleanly`() {
    val srcTop = PlacedComponent(id = "s1", type = ComponentType.BATTERY_12V, x = 60f, y = 60f)
    val srcMid = PlacedComponent(id = "s2", type = ComponentType.BATTERY_12V, x = 60f, y = 200f)
    val srcBot = PlacedComponent(id = "s3", type = ComponentType.BATTERY_12V, x = 60f, y = 340f)
    val dstTop = PlacedComponent(id = "d1", type = ComponentType.MAIN_FUSE, x = 360f, y = 120f)
    val dstMid = PlacedComponent(id = "d2", type = ComponentType.MAIN_FUSE, x = 360f, y = 260f)
    val dstBot = PlacedComponent(id = "d3", type = ComponentType.MAIN_FUSE, x = 360f, y = 400f)
    val compMap = listOf(srcTop, srcMid, srcBot, dstTop, dstMid, dstBot).associateBy { it.id }

    // Crossed pairs with overlapping vertical runs around identical midX
    val w1 = WireConnection("w1", "s1", "POS", "d3", "IN")
    val w2 = WireConnection("w2", "s2", "POS", "d2", "IN")
    val w3 = WireConnection("w3", "s3", "POS", "d1", "IN")
    val resolved = resolveDocumentWirePolylines(listOf(w1, w2, w3), compMap)

    val midXs = listOf("w1", "w2", "w3").map { id ->
      val pts = resolved.getValue(id)
      // Find the interior vertical segment
      val vIdx = (1 until pts.size - 2).first { i -> kotlin.math.abs(pts[i].x - pts[i + 1].x) <= 0.5f }
      pts[vIdx].x
    }
    assertTrue("midX 0 vs 1 must be separated", kotlin.math.abs(midXs[0] - midXs[1]) >= 8f)
    assertTrue("midX 0 vs 2 must be separated", kotlin.math.abs(midXs[0] - midXs[2]) >= 8f)
    assertTrue("midX 1 vs 2 must be separated", kotlin.math.abs(midXs[1] - midXs[2]) >= 8f)
  }

  @Test
  fun `4-pin and 5-pin half-wave and full-wave regulators expose exact pins, regulation, and wire pruning`() {
    val reg4Half = PlacedComponent("r1", ComponentType.REGULATOR_RECTIFIER, x = 0f, y = 0f, regulatorType = RegulatorType.HALF_WAVE_AC)
    val reg4Full = PlacedComponent("r2", ComponentType.REGULATOR_RECTIFIER, x = 0f, y = 0f, regulatorType = RegulatorType.FULL_WAVE_SHUNT)
    val reg5Half = PlacedComponent("r3", ComponentType.REGULATOR_RECTIFIER, x = 200f, y = 0f, regulatorType = RegulatorType.HALF_WAVE_5PIN)
    val reg5Full = PlacedComponent("r4", ComponentType.REGULATOR_RECTIFIER, x = 200f, y = 0f, regulatorType = RegulatorType.FULL_WAVE_5PIN)

    val pins4H = ComponentPinCatalog.pinsFor(reg4Half)
    val pins4F = ComponentPinCatalog.pinsFor(reg4Full)
    val pins5H = ComponentPinCatalog.pinsFor(reg5Half)
    val pins5F = ComponentPinCatalog.pinsFor(reg5Full)

    assertEquals(4, pins4H.size)
    assertEquals(4, pins4F.size)
    assertEquals(5, pins5H.size)
    assertEquals(5, pins5F.size)
    assertTrue(pins4H.none { it.id == "IGN_SENSE" })
    assertTrue(pins4F.none { it.id == "IGN_SENSE" })
    assertTrue(pins5H.any { it.id == "IGN_SENSE" && it.label == "SNS+" })
    assertTrue(pins5F.any { it.id == "IGN_SENSE" && it.label == "SNS+" })

    // 5-Pin Full-Wave with IGN_SENSE wired to Key ACC charges cleanly at <= 14.45V without open-sense warning
    val statorFw = PlacedComponent("st", ComponentType.STATOR_COIL, x = 0f, y = 0f, statorType = StatorType.FOUR_WIRE_FULL_WAVE)
    val batt = PlacedComponent("bat", ComponentType.BATTERY_12V, x = 400f, y = 0f)
    val key = PlacedComponent("key", ComponentType.IGNITION_SWITCH, x = 400f, y = 160f, keyState = IgnitionKeyState.ON)
    val gnd = PlacedComponent("gnd", ComponentType.GROUND_BUS, x = 200f, y = 300f)

    val wired5Fw = listOf(
      WireConnection("w1", "st", "AC_OUT", "r4", "AC_IN", WireColor.YELLOW),
      WireConnection("w2", "st", "AC_2", "r4", "SENSE", WireColor.PINK),
      WireConnection("w3", "r4", "DC_OUT", "bat", "POS", WireColor.RED),
      WireConnection("w4", "r4", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w5", "bat", "NEG", "gnd", "GND", WireColor.GREEN),
      WireConnection("w6", "bat", "POS", "key", "BAT", WireColor.RED),
      WireConnection("w7", "key", "ACC", "r4", "IGN_SENSE", WireColor.BLACK),
    )
    val snap5FwSensed = MotorcycleCircuitSolver.solve(
      listOf(statorFw, reg5Full, batt, key, gnd),
      wired5Fw,
      engineRpm = 3500f,
      isCranking = false,
      simTimeSec = 0.1f,
    )
    assertTrue("5-pin full-wave must charge strongly", snap5FwSensed.chargingAmps > 2.0f)
    assertTrue("Sensed 5-pin full-wave clamps <= 14.45V", snap5FwSensed.batteryVoltage <= 14.45f)
    assertTrue(snap5FwSensed.diagnostics.none { it.title == "5-Pin IGN_SENSE Open" })

    // 5-Pin Half-Wave with IGN_SENSE unwired warns and floats higher, while still charging less than 5-pin Full-Wave
    val statorHw = PlacedComponent("st", ComponentType.STATOR_COIL, x = 0f, y = 0f, statorType = StatorType.FIVE_WIRE_HALF_WAVE)
    val wired5HwOpen = listOf(
      WireConnection("w1", "st", "AC_OUT", "r3", "AC_IN", WireColor.YELLOW),
      WireConnection("w2", "st", "CHARGE", "r3", "SENSE", WireColor.WHITE),
      WireConnection("w3", "st", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w4", "r3", "DC_OUT", "bat", "POS", WireColor.RED),
      WireConnection("w5", "r3", "GND", "gnd", "GND", WireColor.GREEN),
      WireConnection("w6", "bat", "NEG", "gnd", "GND", WireColor.GREEN),
    )
    val snap5HwOpen = MotorcycleCircuitSolver.solve(
      listOf(statorHw, reg5Half, batt, gnd),
      wired5HwOpen,
      engineRpm = 3500f,
      isCranking = false,
      simTimeSec = 0.1f,
    )
    assertTrue(snap5HwOpen.diagnostics.any { it.title == "5-Pin IGN_SENSE Open" })
    assertTrue("Open sense 5-pin half-wave floats above 14.4V", snap5HwOpen.batteryVoltage > 14.4f)
    assertTrue(
      "5-pin full-wave (${snap5FwSensed.chargingAmps}A) must charge faster than 5-pin half-wave (${snap5HwOpen.chargingAmps}A)",
      snap5FwSensed.chargingAmps > snap5HwOpen.chargingAmps,
    )

    // 5-Pin IGN_SENSE shorted to GND flags FAULT
    val snapSenseShort = MotorcycleCircuitSolver.solve(
      listOf(statorFw, reg5Full, batt, gnd),
      wired5Fw.filterNot { it.id == "w6" || it.id == "w7" } +
        WireConnection("wShort", "r4", "IGN_SENSE", "gnd", "GND", WireColor.BLACK),
      engineRpm = 2000f,
      isCranking = false,
      simTimeSec = 0.1f,
    )
    assertTrue(snapSenseShort.diagnostics.any { it.title == "5-Pin Reg Sense Shorted" })

    // Switching from 5-Pin to 4-Pin prunes IGN_SENSE wires cleanly
    val repo = createFakeRepo()
    val vm = MotoWireViewModel(repo)
    vm.addComponent(ComponentType.REGULATOR_RECTIFIER, 100f, 100f)
    vm.addComponent(ComponentType.BATTERY_12V, 320f, 100f)
    val regComp = vm.activeDocument.value.components.first { it.type == ComponentType.REGULATOR_RECTIFIER }
    val batComp = vm.activeDocument.value.components.first { it.type == ComponentType.BATTERY_12V }
    vm.setRegulatorType(regComp.id, RegulatorType.FULL_WAVE_5PIN)
    vm.addWire(regComp.id, "DC_OUT", batComp.id, "POS")
    vm.addWire(regComp.id, "IGN_SENSE", batComp.id, "POS")
    assertEquals(2, vm.activeDocument.value.wires.size)

    vm.setRegulatorType(regComp.id, RegulatorType.FULL_WAVE_SHUNT)
    assertEquals(1, vm.activeDocument.value.wires.size)
    assertTrue(vm.activeDocument.value.wires.none { it.fromPinId == "IGN_SENSE" || it.toPinId == "IGN_SENSE" })
  }

  @Test
  fun `chassis ground has single output, terminal block scales 1 to 10, parts rotate H-V, and wires avoid parts`() {
    // 1. Chassis Ground has only 1 output pin ("GND")
    val gndPins = ComponentPinCatalog.pinsFor(ComponentType.GROUND_BUS)
    assertEquals(1, gndPins.size)
    assertEquals("GND", gndPins.first().id)

    // 2. Custom Terminal Block supports 1 to 10 terminals, bridges power, and prunes orphaned wires
    val repo = createFakeRepo()
    val vm = MotoWireViewModel(repo)
    vm.addComponent(ComponentType.BATTERY_12V, 60f, 100f)
    vm.addComponent(ComponentType.TERMINAL_BLOCK, 260f, 100f)
    vm.addComponent(ComponentType.HORN, 620f, 100f)
    vm.addComponent(ComponentType.GROUND_BUS, 260f, 260f)

    val bat = vm.activeDocument.value.components.first { it.type == ComponentType.BATTERY_12V }
    val term = vm.activeDocument.value.components.first { it.type == ComponentType.TERMINAL_BLOCK }
    val horn = vm.activeDocument.value.components.first { it.type == ComponentType.HORN }
    val gnd = vm.activeDocument.value.components.first { it.type == ComponentType.GROUND_BUS }

    vm.setTerminalCount(term.id, 1)
    assertEquals(2, ComponentPinCatalog.pinsFor(vm.activeDocument.value.components.first { it.id == term.id }).size)

    vm.setTerminalCount(term.id, 10)
    val term10 = vm.activeDocument.value.components.first { it.id == term.id }
    val pins10 = ComponentPinCatalog.pinsFor(term10)
    assertEquals(20, pins10.size)
    assertEquals("T1_TOP", pins10.first().id)
    assertEquals("T10_BOT", pins10.last().id)

    // Channel 1 passes +12V from Upper (T1_TOP) to Lower (T1_BOT) to Horn; Channel 2 isolates GND via T2_TOP <-> T2_BOT without shorting +12V!
    vm.addWire(bat.id, "POS", term.id, "T1_TOP")
    vm.addWire(term.id, "T1_BOT", horn.id, "IN")
    vm.addWire(horn.id, "GND", term.id, "T2_TOP")
    vm.addWire(term.id, "T2_BOT", gnd.id, "GND")
    vm.addWire(bat.id, "NEG", gnd.id, "GND")
    vm.addWire(bat.id, "POS", term.id, "T10_TOP")
    vm.addWire(term.id, "T10_BOT", horn.id, "IN")

    val termSnap = MotorcycleCircuitSolver.solve(
      vm.activeDocument.value.components,
      vm.activeDocument.value.wires,
      engineRpm = 0f,
      isCranking = false,
      simTimeSec = 0.1f,
    )
    assertTrue("Dual-contact slot 1 (upper->lower) and slot 2 (GND upper->lower) must power horn without shorting", termSnap.componentStates[horn.id]?.isEnergized == true)
    assertTrue(termSnap.diagnostics.none { it.severity == com.example.sim.DiagnosticSeverity.FAULT })

    // Lower terminal count to 4 -> wires on T10_TOP and T10_BOT are pruned cleanly
    vm.setTerminalCount(term.id, 4)
    assertTrue(vm.activeDocument.value.wires.none { it.fromPinId.startsWith("T10") || it.toPinId.startsWith("T10") })

    // 3. Horizontal <-> Vertical rotation swaps dimensions and rotates pins 90° + custom marking + roundtrips JSON
    val horizTerm = vm.activeDocument.value.components.first { it.id == term.id }
    assertEquals("", horizTerm.customMarking)
    val origW = horizTerm.scaledWidthDp()
    val origH = horizTerm.scaledHeightDp()
    assertTrue("Terminal block must stay slim (<= 50dp)", origH <= 50f)
    vm.setComponentRotatedVertical(term.id, true)
    vm.setComponentCustomMarking(term.id, "ACC BUS")
    val vertTerm = vm.activeDocument.value.components.first { it.id == term.id }
    assertEquals(origH, vertTerm.scaledWidthDp(), 0.01f)
    assertEquals(origW, vertTerm.scaledHeightDp(), 0.01f)
    assertEquals(com.example.model.PinSide.RIGHT, ComponentPinCatalog.pinSide(vertTerm, "T1_TOP"))
    assertEquals(com.example.model.PinSide.LEFT, ComponentPinCatalog.pinSide(vertTerm, "T1_BOT"))
    assertEquals("ACC BUS", vertTerm.customMarking)

    val json = repo.exportHarnessToJson(vm.activeDocument.value)
    val imported = repo.importHarnessFromJson(json).getOrThrow()
    val importedTerm = imported.components.first { it.id == term.id }
    assertTrue(importedTerm.rotatedVertical)
    assertEquals(4, importedTerm.effectiveTerminalCount())
    assertEquals("ACC BUS", importedTerm.customMarking)

    vm.setComponentCustomMarking(term.id, "")
    val clearedTerm = vm.activeDocument.value.components.first { it.id == term.id }
    assertEquals("", clearedTerm.customMarking)
    assertEquals(ComponentType.TERMINAL_BLOCK.displayName, clearedTerm.label)

    // 4. Wires prevent going under parts (blocking component between source and destination)
    val cSrc = PlacedComponent("src", ComponentType.BATTERY_12V, x = 0f, y = 100f)
    val cBlock = PlacedComponent("blk", ComponentType.MAIN_FUSE, x = 220f, y = 95f)
    val cDst = PlacedComponent("dst", ComponentType.HORN, x = 440f, y = 100f)
    val blockedWire = WireConnection("wb", "src", "POS", "dst", "IN")
    val backWire = WireConnection("wback", "dst", "IN", "src", "POS")
    val compMap = listOf(cSrc, cBlock, cDst).associateBy { it.id }
    val routed = resolveDocumentWirePolylines(listOf(blockedWire), compMap).getValue("wb")

    fun segmentCutsInterior(a: WirePoint, b: WirePoint, c: PlacedComponent): Boolean {
      val pad = 1.0f
      val left = c.x + pad
      val right = c.x + c.scaledWidthDp() - pad
      val top = c.y + pad
      val bottom = c.y + c.scaledHeightDp() - pad
      val isH = kotlin.math.abs(a.y - b.y) <= 0.5f
      return if (isH) {
        val y = (a.y + b.y) * 0.5f
        val minX = kotlin.math.min(a.x, b.x)
        val maxX = kotlin.math.max(a.x, b.x)
        y in top..bottom && maxX > left && minX < right
      } else {
        val x = (a.x + b.x) * 0.5f
        val minY = kotlin.math.min(a.y, b.y)
        val maxY = kotlin.math.max(a.y, b.y)
        x in left..right && maxY > top && minY < bottom
      }
    }

    assertTrue("Detoured wire should bend around blocking fuse", routed.size >= 6)
    for (i in 0 until routed.size - 1) {
      for (comp in listOf(cSrc, cBlock, cDst)) {
        assertTrue(
          "Segment $i (${routed[i]} -> ${routed[i + 1]}) must not cut under ${comp.id}",
          !segmentCutsInterior(routed[i], routed[i + 1], comp),
        )
      }
    }

    // Reverse facing wire (pin on left edge going right behind own body) must also clear parts
    val backLeft = PlacedComponent("hl", ComponentType.HEADLIGHT, x = 0f, y = 100f)
    val backRight = PlacedComponent("bat2", ComponentType.BATTERY_12V, x = 300f, y = 100f)
    val revWire = WireConnection("wrev", "hl", "LO", "bat2", "POS")
    val revRouted = resolveDocumentWirePolylines(listOf(revWire), listOf(backLeft, backRight).associateBy { it.id }).getValue("wrev")
    for (i in 0 until revRouted.size - 1) {
      for (comp in listOf(backLeft, backRight)) {
        assertTrue(
          "Reverse wire segment $i (${revRouted[i]} -> ${revRouted[i + 1]}) must not cut under ${comp.id}",
          !segmentCutsInterior(revRouted[i], revRouted[i + 1], comp),
        )
      }
    }
    assertEquals(backWire.fromComponentId, "dst")
  }

  @Test
  fun `resolveWirePolylinesDuringDrag shifts moving endpoints rigidly or incrementally without recomputing static wires`() {
    val c1 = PlacedComponent("b1", ComponentType.BATTERY_12V, x = 40f, y = 100f)
    val c2 = PlacedComponent("f1", ComponentType.MAIN_FUSE, x = 240f, y = 100f)
    val c3 = PlacedComponent("h1", ComponentType.HORN, x = 440f, y = 240f)
    val c4 = PlacedComponent("k1", ComponentType.IGNITION_SWITCH, x = 40f, y = 320f)
    val wMoving = WireConnection("w_move", "b1", "POS", "f1", "IN")
    val wStatic = WireConnection("w_stat", "h1", "PWR", "k1", "BAT")
    val wGroup = WireConnection("w_grp", "b1", "NEG", "f1", "OUT")
    val comps = listOf(c1, c2, c3, c4)
    val compMap = comps.associateBy { it.id }
    val wires = listOf(wMoving, wStatic, wGroup)
    val baseResolved = resolveDocumentWirePolylines(wires, compMap)

    // Drag only b1 by (+50, +30): w_stat stays identical reference, w_move follows new b1 pin pos
    val singleDrag = resolveWirePolylinesDuringDrag(
      wires = wires,
      compMap = compMap,
      baseResolved = baseResolved,
      movingIds = setOf("b1"),
      deltaXDp = 50f,
      deltaYDp = 30f,
    )
    assertTrue("Static wire should reuse existing polyline", singleDrag["w_stat"] === baseResolved["w_stat"])
    val movedB1 = c1.copy(x = c1.x + 50f, y = c1.y + 30f)
    val (expStartX, expStartY) = ComponentPinCatalog.pinOffset(movedB1, "POS")
    assertEquals(expStartX, singleDrag.getValue("w_move").first().x, 0.05f)
    assertEquals(expStartY, singleDrag.getValue("w_move").first().y, 0.05f)

    // Drag group {b1, f1} by (+40, -20): w_move and w_grp both endpoints shift rigidly
    val groupDrag = resolveWirePolylinesDuringDrag(
      wires = wires,
      compMap = compMap,
      baseResolved = baseResolved,
      movingIds = setOf("b1", "f1"),
      deltaXDp = 40f,
      deltaYDp = -20f,
    )
    val basePts = baseResolved.getValue("w_move")
    val grpPts = groupDrag.getValue("w_move")
    assertEquals(basePts.size, grpPts.size)
    assertEquals(basePts.first().x + 40f, grpPts.first().x, 0.05f)
    assertEquals(basePts.first().y - 20f, grpPts.first().y, 0.05f)
  }

  @Test
  fun `fuse blown event logs exact root cause for dead short and overload in ViewModel`() {
    val repo = createFakeRepo()
    val vm = MotoWireViewModel(repo)
    vm.addComponent(ComponentType.BATTERY_12V, 40f, 100f)
    vm.addComponent(ComponentType.MAIN_FUSE, 220f, 100f)
    vm.addComponent(ComponentType.TOGGLE_SWITCH, 380f, 100f)
    vm.addComponent(ComponentType.GROUND_BUS, 220f, 260f)

    val bat = vm.activeDocument.value.components.first { it.type == ComponentType.BATTERY_12V }
    val fuse = vm.activeDocument.value.components.first { it.type == ComponentType.MAIN_FUSE }
    val sw = vm.activeDocument.value.components.first { it.type == ComponentType.TOGGLE_SWITCH }
    val gnd = vm.activeDocument.value.components.first { it.type == ComponentType.GROUND_BUS }

    // Wire Battery -> Fuse -> Toggle Switch -> Ground (dead short when closed!)
    vm.addWire(bat.id, "NEG", gnd.id, "GND")
    vm.addWire(bat.id, "POS", fuse.id, "IN")
    vm.addWire(fuse.id, "OUT", sw.id, "IN")
    vm.addWire(sw.id, "OUT", gnd.id, "GND")

    vm.onVsyncFrame(0.016f, 60f)
    assertTrue("No fuse trip while toggle switch is open", vm.fuseBlownLog.value.isEmpty())

    // Close switch -> triggers Dead Short and logs exact fault path
    vm.toggleComponentAction(sw.id)
    vm.onVsyncFrame(0.016f, 60f)

    assertTrue(vm.activeDocument.value.components.first { it.id == fuse.id }.fuseBlown)
    assertEquals(1, vm.fuseBlownLog.value.size)
    val shortEvent = vm.fuseBlownLog.value.first()
    assertEquals(com.example.sim.FuseTripReason.DEAD_SHORT, shortEvent.reason)
    assertTrue(shortEvent.causeTitle.contains("Dead Short"))
    assertTrue(shortEvent.causeDetail.contains("Ground"))

    // Replace fuse, remove short wire, test amp overload on a 5A fuse feeding high-wattage Headlights
    vm.deleteSelected() // nothing selected, remove last wire via loadHarness/new test branch
    vm.clearFuseBlownLog()
    assertTrue(vm.fuseBlownLog.value.isEmpty())

    val vm2 = MotoWireViewModel(repo)
    vm2.addComponent(ComponentType.BATTERY_12V, 40f, 100f)
    vm2.addComponent(ComponentType.MAIN_FUSE, 220f, 100f)
    vm2.addComponent(ComponentType.HEADLIGHT, 420f, 100f)
    vm2.addComponent(ComponentType.HEADLIGHT, 420f, 240f)
    vm2.addComponent(ComponentType.GROUND_BUS, 220f, 340f)

    val b2 = vm2.activeDocument.value.components.first { it.type == ComponentType.BATTERY_12V }
    val f2 = vm2.activeDocument.value.components.first { it.type == ComponentType.MAIN_FUSE }
    val hls = vm2.activeDocument.value.components.filter { it.type == ComponentType.HEADLIGHT }
    val g2 = vm2.activeDocument.value.components.first { it.type == ComponentType.GROUND_BUS }

    vm2.setFuseRating(f2.id, 5)
    vm2.setComponentCustomMarking(hls[0].id, "Spot Lamp A")
    vm2.setLightWattage(hls[0].id, 60)
    vm2.setLightWattage(hls[1].id, 60)
    vm2.addWire(b2.id, "NEG", g2.id, "GND")
    vm2.addWire(b2.id, "POS", f2.id, "IN")
    vm2.addWire(f2.id, "OUT", hls[0].id, "HI")
    vm2.addWire(f2.id, "OUT", hls[1].id, "HI")
    vm2.addWire(hls[0].id, "GND", g2.id, "GND")
    vm2.addWire(hls[1].id, "GND", g2.id, "GND")

    vm2.onVsyncFrame(0.016f, 60f)
    assertTrue(vm2.activeDocument.value.components.first { it.id == f2.id }.fuseBlown)
    val overloadEvent = vm2.fuseBlownLog.value.firstOrNull()
    assertTrue(overloadEvent != null)
    assertEquals(com.example.sim.FuseTripReason.OVERLOAD, overloadEvent!!.reason)
    assertTrue(overloadEvent.peakAmps > 6.25f)
    assertTrue(overloadEvent.culpritComponents.any { it.contains("Spot Lamp A") })
  }

  @Test
  fun `resolveDocumentWirePolylines separates parallel vertical and post-obstacle wires without overlapping`() {
    // Two Junction Nodes aligned vertically -> vertical wires along same X axis must fan out cleanly
    val top = PlacedComponent("vt", ComponentType.JUNCTION_NODE, x = 200f, y = 40f)
    val bot = PlacedComponent("vb", ComponentType.JUNCTION_NODE, x = 200f, y = 340f)
    val vW1 = WireConnection("vw1", "vt", "D", "vb", "B")
    val vW2 = WireConnection("vw2", "vt", "D", "vb", "B")
    val vW3 = WireConnection("vw3", "vt", "D", "vb", "B")
    val vMap = listOf(top, bot).associateBy { it.id }

    val vResolved = resolveDocumentWirePolylines(listOf(vW1, vW2, vW3), vMap)
    val vp1 = vResolved.getValue("vw1")
    val vp2 = vResolved.getValue("vw2")
    val vp3 = vResolved.getValue("vw3")

    // Collect every interior segment (>= 20dp) across all 3 vertical wires and ensure no two wires overlap > 5dp
    data class OrthoSpan(val wireId: String, val isH: Boolean, val perp: Float, val minA: Float, val maxA: Float)
    val spans = listOf("vw1" to vp1, "vw2" to vp2, "vw3" to vp3).flatMap { (id, pts) ->
      (0 until pts.size - 1).mapNotNull { i ->
        val a = pts[i]
        val b = pts[i + 1]
        val isH = kotlin.math.abs(a.y - b.y) <= 0.5f
        val perp = if (isH) (a.y + b.y) * 0.5f else (a.x + b.x) * 0.5f
        val minA = kotlin.math.min(if (isH) a.x else a.y, if (isH) b.x else b.y)
        val maxA = kotlin.math.max(if (isH) a.x else a.y, if (isH) b.x else b.y)
        if (maxA - minA >= 20f) OrthoSpan(id, isH, perp, minA, maxA) else null
      }
    }
    for (i in spans.indices) {
      for (j in i + 1 until spans.size) {
        val s1 = spans[i]
        val s2 = spans[j]
        if (s1.wireId == s2.wireId || s1.isH != s2.isH) continue
        if (kotlin.math.abs(s1.perp - s2.perp) < 5.0f) {
          val overlap = kotlin.math.min(s1.maxA, s2.maxA) - kotlin.math.max(s1.minA, s2.minA)
          assertTrue(
            "Parallel vertical/horizontal spans ${s1.wireId} and ${s2.wireId} overlapped by $overlap dp",
            overlap < 5.0f,
          )
        }
      }
    }
  }
}
