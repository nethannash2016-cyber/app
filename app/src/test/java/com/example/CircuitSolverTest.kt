package com.example

import com.example.data.HarnessPresets
import com.example.model.ComponentType
import com.example.model.IgnitionKeyState
import com.example.model.PlacedComponent
import com.example.model.SignalSwitchState
import com.example.model.WireColor
import com.example.model.WireConnection
import com.example.sim.MotorcycleCircuitSolver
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
}
