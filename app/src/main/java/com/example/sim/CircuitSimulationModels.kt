package com.example.sim

enum class SignalKind {
  NONE,
  GROUND,
  DC_POWER,
  AC_STATOR,
  HV_CDI_PULSE,
  PULSED_FLASHER,
  FAULT_SHORT,
}

enum class DiagnosticSeverity {
  INFO,
  WARNING,
  FAULT,
}

data class DiagnosticMessage(
  val severity: DiagnosticSeverity,
  val title: String,
  val detail: String,
)

data class PinRuntimeState(
  val pinKey: String,
  val voltage: Float,
  val signalKind: SignalKind,
  val currentAmps: Float = 0f,
)

data class WireRuntimeState(
  val wireId: String,
  val energized: Boolean,
  val currentAmps: Float,
  val voltage: Float,
  val signalKind: SignalKind,
  val flowReversed: Boolean = false,
  val isFaultShort: Boolean = false,
)

data class TimerTrackState(
  val prevTrigHigh: Boolean = false,
  val edgeTimeSec: Float = -1000f,
  val hasTriggered: Boolean = false,
)

data class ComponentRuntimeState(
  val componentId: String,
  val statusText: String,
  val isEnergized: Boolean = false,
  val voltage: Float = 0f,
  val currentAmps: Float = 0f,
  val powerWatts: Float = 0f,
  val sparkActive: Boolean = false,
  val lightIntensity: Float = 0f,
  val highBeamActive: Boolean = false,
  val lowBeamActive: Boolean = false,
  val brakeActive: Boolean = false,
  val flasherOn: Boolean = false,
  val relayEnergized: Boolean = false,
  val indicatedGearText: String? = null,
  val meterPrimaryText: String? = null,
  val meterSecondaryText: String? = null,
  val continuityBeep: Boolean = false,
  val tachRpm: Float = 0f,
  val isFaulted: Boolean = false,
  val faultMessage: String? = null,
)

data class SimulationSnapshot(
  val simTimeSec: Float = 0f,
  val engineRpm: Float = 0f,
  val isCranking: Boolean = false,
  val isSparkFiring: Boolean = false,
  val flasherPhaseOn: Boolean = false,
  val batteryVoltage: Float = 12.6f,
  val systemBusVoltage: Float = 0f,
  val totalLoadAmps: Float = 0f,
  val chargingAmps: Float = 0f,
  val statorAcVoltage: Float = 0f,
  val pinStates: Map<String, PinRuntimeState> = emptyMap(),
  val wireStates: Map<String, WireRuntimeState> = emptyMap(),
  val componentStates: Map<String, ComponentRuntimeState> = emptyMap(),
  val diagnostics: List<DiagnosticMessage> = emptyList(),
  val trippedFuseIds: Set<String> = emptySet(),
  val nextTimerTrackers: Map<String, TimerTrackState> = emptyMap(),
  val waveformSamples: List<Float> = emptyList(),
  val waveformLabel: String = "Select a wire or part to probe",
)
