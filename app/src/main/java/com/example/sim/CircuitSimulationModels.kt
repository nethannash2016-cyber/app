package com.example.sim

import com.example.model.WireConnection
import com.example.model.WireGauge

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

enum class WireHealthStatus(val label: String) {
  SHORT_CIRCUIT("Dead Short"),
  OVERLOAD_CRITICAL("Overloaded"),
  RUNNING_HOT("Running Hot"),
  WIRING_ISSUE("Wiring Issue"),
  WARM("Warm"),
  OK("Healthy"),
  IDLE("Standby"),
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
  val gauge: WireGauge = WireGauge.AWG_18,
  val maxAmpacityAmps: Float = gauge.maxAmps,
  val ampacityRatio: Float = 0f,
  val estimatedTempC: Float = 28f,
  val voltageDropV: Float = 0f,
  val healthStatus: WireHealthStatus = WireHealthStatus.IDLE,
  val recommendedGauge: WireGauge? = null,
  val analysisTitle: String = "Standby (0.0A)",
  val analysisDetail: String = "No active load on this wire.",
)

data class WireAnalysisEntry(
  val wire: WireConnection,
  val fromLabel: String,
  val toLabel: String,
  val runtime: WireRuntimeState,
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

enum class FuseTripReason(val label: String) {
  DEAD_SHORT("Dead Short to Ground"),
  OVERLOAD("Current Overload"),
}

data class FuseBlownEvent(
  val id: String,
  val fuseComponentId: String,
  val fuseLabel: String,
  val ratingAmps: Int,
  val reason: FuseTripReason,
  val peakAmps: Float,
  val thresholdAmps: Float,
  val timestampSec: Float,
  val causeTitle: String,
  val causeDetail: String,
  val culpritComponents: List<String> = emptyList(),
  val activeBranchWireSummary: List<String> = emptyList(),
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
  val wireAnalyses: List<WireAnalysisEntry> = emptyList(),
  val componentStates: Map<String, ComponentRuntimeState> = emptyMap(),
  val diagnostics: List<DiagnosticMessage> = emptyList(),
  val trippedFuseIds: Set<String> = emptySet(),
  val fuseTripDetails: Map<String, FuseBlownEvent> = emptyMap(),
  val nextTimerTrackers: Map<String, TimerTrackState> = emptyMap(),
  val waveformSamples: List<Float> = emptyList(),
  val waveformLabel: String = "Select a wire or part to probe",
)
