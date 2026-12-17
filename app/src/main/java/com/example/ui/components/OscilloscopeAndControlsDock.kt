package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import com.example.model.BeamSwitchState
import com.example.model.CdiMode
import com.example.model.ComponentType
import com.example.model.FlasherType
import com.example.model.GearShiftPress
import com.example.model.GearboxMaxMode
import com.example.model.HarnessDocument
import com.example.model.IgnitionKeyState
import com.example.model.LightTechnology
import com.example.model.LightWattageSlot
import com.example.model.MultimeterMode
import com.example.model.RegulatorType
import com.example.model.SignalSwitchState
import com.example.model.StatorType
import com.example.model.WireColor
import com.example.model.WireGauge
import com.example.sim.DiagnosticSeverity
import com.example.sim.FuseBlownEvent
import com.example.sim.SignalKind
import com.example.sim.SimulationSnapshot
import com.example.sim.WireHealthStatus
import com.example.ui.theme.BlueprintBorder
import com.example.ui.theme.BlueprintSurface
import com.example.ui.theme.BlueprintSurfaceElevated
import com.example.ui.theme.BlueprintVoid
import com.example.ui.theme.BrakeRed
import com.example.ui.theme.FaultCrimson
import com.example.ui.theme.GroundEmerald
import com.example.ui.theme.SparkAmber
import com.example.ui.theme.SparkAmberGlow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoltCyan
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun OscilloscopeAndControlsDock(
  document: HarnessDocument,
  snapshot: SimulationSnapshot,
  fuseBlownLog: List<FuseBlownEvent> = emptyList(),
  animTimeProvider: () -> Float,
  displayRefreshHz: Float,
  selectedComponentId: String?,
  selectedWireId: String?,
  throttleRpm: Float,
  engineRunning: Boolean,
  onToggleKey: () -> Unit,
  onToggleKill: () -> Unit,
  onKickstart: () -> Unit,
  onCycleBeam: () -> Unit,
  onCycleSignal: () -> Unit,
  onToggleHazard: () -> Unit,
  onToggleBrake: () -> Unit,
  onToggleComponentAction: (String) -> Unit,
  onPushButtonPress: (String, Boolean) -> Unit,
  onTogglePushButtonLatchMode: (String) -> Unit,
  onSetFuseRating: (String, Int) -> Unit,
  onSetCdiMode: (String, CdiMode) -> Unit,
  onSetStatorType: (String, StatorType) -> Unit,
  onSetRegulatorType: (String, RegulatorType) -> Unit,
  onSetLightTech: (String, LightTechnology) -> Unit,
  onSetLightChannelWattage: (String, LightWattageSlot, Int) -> Unit,
  onSetFlasherType: (String, FlasherType) -> Unit,
  onSetTimerDelay: (String, Float) -> Unit,
  onSetGearboxMaxMode: (String, GearboxMaxMode) -> Unit,
  onShiftGearboxManual: (String, Int) -> Unit,
  onTriggerGearSwitch: (String, GearShiftPress) -> Unit,
  onSetMultimeterMode: (String, MultimeterMode) -> Unit,
  onRenameComponent: (String, String) -> Unit,
  onSetComponentScale: (String, Float, Boolean) -> Unit,
  onSetComponentRotatedVertical: (String, Boolean) -> Unit = { _, _ -> },
  onSetTerminalCount: (String, Int) -> Unit = { _, _ -> },
  onThrottleChange: (Float) -> Unit,
  onSetWireColor: (WireColor) -> Unit,
  onSetWireGauge: (WireGauge) -> Unit,
  selectedWaypointIndex: Int? = null,
  onAddWireBend: (String) -> Unit = {},
  onRemoveWireBend: (String, Int?) -> Unit = { _, _ -> },
  onResetWireToAutoPath: (String) -> Unit = {},
  onOpenAnalysis: () -> Unit,
  onDeleteSelected: () -> Unit,
) {
  var controlsExpanded by remember { mutableStateOf(true) }
  var showDiagnostics by remember { mutableStateOf(false) }
  var showRenameDialog by remember { mutableStateOf(false) }

  val selectedComp = document.components.firstOrNull { it.id == selectedComponentId }
  val selectedWire = document.wires.firstOrNull { it.id == selectedWireId }

  val hasStator = document.components.any { it.type == ComponentType.STATOR_COIL }
  val hasKey = document.components.any { it.type == ComponentType.IGNITION_SWITCH }
  val hasKill = document.components.any { it.type == ComponentType.KILL_SWITCH }
  val hasBeam = document.components.any { it.type == ComponentType.HEADLIGHT_SWITCH }
  val hasSignal = document.components.any { it.type == ComponentType.SIGNAL_SWITCH }
  val hasHazard = document.components.any { it.type == ComponentType.HAZARD_SWITCH }
  val hasBrake = document.components.any { it.type == ComponentType.BRAKE_SWITCH }
  val pushButtons = document.components.filter { it.type == ComponentType.PUSH_BUTTON }
  val toggleSwitches = document.components.filter { it.type == ComponentType.TOGGLE_SWITCH }
  val gearUpDownSwitches = document.components.filter { it.type == ComponentType.GEAR_UP_DOWN_SWITCH }
  val gearboxes = document.components.filter { it.type == ComponentType.TRANSMISSION_GEARBOX }

  val keyIsOn = document.components.any {
    it.type == ComponentType.IGNITION_SWITCH && it.keyState == IgnitionKeyState.ON
  }
  val killIsRun = document.components.none {
    it.type == ComponentType.KILL_SWITCH && !it.killSwitchRun
  }
  val beamState = document.components.firstOrNull { it.type == ComponentType.HEADLIGHT_SWITCH }?.beamSwitchState
    ?: BeamSwitchState.OFF
  val sigState = document.components.firstOrNull { it.type == ComponentType.SIGNAL_SWITCH }?.signalSwitchState
    ?: SignalSwitchState.OFF
  val hazardOn = document.components.any { it.type == ComponentType.HAZARD_SWITCH && it.hazardOn }
  val brakeOn = document.components.any { it.type == ComponentType.BRAKE_SWITCH && it.brakePressed }

  Surface(
    color = BlueprintSurface.copy(alpha = 0.96f),
    tonalElevation = 8.dp,
    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, BlueprintBorder, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      // 1. Contextual Selection Bar (Wire color / Fuse rating / Push Button mode / CDI mode / Rename / Delete)
      AnimatedVisibility(visible = selectedWire != null || selectedComp != null) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(BlueprintSurfaceElevated)
            .border(1.dp, SparkAmber.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            if (selectedWire != null) {
              Row(
                modifier = Modifier
                  .weight(1f)
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("WIRE:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                WireColor.entries.forEach { wc ->
                  val isCurrent = wc == selectedWire.wireColor
                  Box(
                    modifier = Modifier
                      .size(28.dp)
                      .clip(CircleShape)
                      .background(Color(wc.hex))
                      .border(
                        width = if (isCurrent) 2.5.dp else 1.dp,
                        color = if (isCurrent) Color.White else BlueprintBorder,
                        shape = CircleShape,
                      )
                      .clickable { onSetWireColor(wc) }
                  ) {
                    wc.stripeHex?.let { stripe ->
                      Box(
                        modifier = Modifier
                          .align(Alignment.Center)
                          .fillMaxWidth()
                          .height(5.dp)
                          .background(Color(stripe))
                      )
                    }
                  }
                }
              }
            } else if (selectedComp != null) {
              val cState = snapshot.componentStates[selectedComp.id]
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = selectedComp.customMarking.ifBlank { selectedComp.type.displayName },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selectedComp.customMarking.isNotBlank()) SparkAmberGlow else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = if (selectedComp.customMarking.isNotBlank()) {
                      listOfNotNull(selectedComp.type.displayName, cState?.statusText?.takeIf { it.isNotBlank() }).joinToString(" • ")
                    } else {
                      cState?.statusText ?: ""
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = VoltCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                ActionChipButton(
                  icon = Icons.Rounded.Edit,
                  label = if (selectedComp.customMarking.isNotBlank()) "Edit Mark" else "Mark",
                  active = selectedComp.customMarking.isNotBlank(),
                  accent = SparkAmber,
                  onClick = { showRenameDialog = true },
                  tag = "custom_marking_button",
                )
                if (selectedComp.type == ComponentType.PUSH_BUTTON) {
                  ActionChipButton(
                    icon = Icons.Rounded.RadioButtonChecked,
                    label = if (selectedComp.buttonLatching) "Latching" else "Momentary",
                    active = selectedComp.buttonLatching,
                    accent = VoltCyan,
                    onClick = { onTogglePushButtonLatchMode(selectedComp.id) },
                  )
                } else if (selectedComp.type == ComponentType.MAIN_FUSE && selectedComp.fuseBlown) {
                  ActionChipButton(
                    icon = Icons.Rounded.Refresh,
                    label = "Replace",
                    active = true,
                    accent = FaultCrimson,
                    onClick = { onToggleComponentAction(selectedComp.id) },
                  )
                }
              }
            }

            Spacer(Modifier.width(6.dp))
            Box(
              modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(FaultCrimson.copy(alpha = 0.16f))
                .clickable { onDeleteSelected() }
                .testTag("delete_selected_button"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete selected item",
                tint = FaultCrimson,
                modifier = Modifier.size(20.dp),
              )
            }
          }

          // Wire Gauge & Live Thermal / Issue Analysis for Selected Wire
          if (selectedWire != null) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("SIZE:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
              WireGauge.entries.forEach { g ->
                SelectorOptionPill(
                  label = "${g.shortLabel} (${g.maxAmps.toInt()}A)",
                  selected = selectedWire.gauge == g,
                  accent = VoltCyan,
                  onClick = { onSetWireGauge(g) },
                )
              }
            }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              val bends = selectedWire.waypoints.size
              Text(
                text = if (bends == 0) "ROUTE: AUTO" else "ROUTE: $bends BENDS",
                style = MaterialTheme.typography.labelSmall,
                color = if (bends == 0) TextSecondary else SparkAmberGlow,
              )
              SelectorOptionPill(
                label = "+ Add Bend",
                selected = false,
                accent = VoltCyan,
                onClick = { onAddWireBend(selectedWire.id) },
              )
              if (bends > 0) {
                SelectorOptionPill(
                  label = if (selectedWaypointIndex != null && selectedWaypointIndex in selectedWire.waypoints.indices) {
                    "Del Bend #${selectedWaypointIndex + 1}"
                  } else {
                    "Del Last Bend"
                  },
                  selected = selectedWaypointIndex != null,
                  accent = SparkAmber,
                  onClick = { onRemoveWireBend(selectedWire.id, selectedWaypointIndex) },
                )
                SelectorOptionPill(
                  label = "Auto Path",
                  selected = false,
                  accent = GroundEmerald,
                  onClick = { onResetWireToAutoPath(selectedWire.id) },
                )
              }
            }
            val wState = snapshot.wireStates[selectedWire.id]
            if (wState != null) {
              val hColor = healthStatusColor(wState.healthStatus)
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .background(hColor.copy(alpha = 0.14f))
                  .border(1.dp, hColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                  .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${wState.healthStatus.label}: ${wState.analysisTitle}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = hColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${wState.estimatedTempC.toInt().coerceAtMost(999)}°C • Drop -${"%.2f".format(wState.voltageDropV)}V • ${wState.analysisDetail}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                wState.recommendedGauge?.let { rec ->
                  if (rec != selectedWire.gauge) {
                    Spacer(Modifier.width(6.dp))
                    SelectorOptionPill(
                      label = "Fix -> ${rec.shortLabel}",
                      selected = true,
                      accent = SparkAmber,
                      onClick = { onSetWireGauge(rec) },
                    )
                  }
                }
              }
            }
          }

          // Contextual Configuration Rows (Fuse rating, CDI type, Regulator type, Light LED/Bulb, Flasher type)
          when (selectedComp?.type) {
            ComponentType.MAIN_FUSE -> {
              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("RATING:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                  listOf(5, 10, 15, 20, 30).forEach { amps ->
                    SelectorOptionPill(
                      label = "${amps}A",
                      selected = selectedComp.fuseRatingAmps == amps,
                      accent = SparkAmber,
                      onClick = { onSetFuseRating(selectedComp.id, amps) },
                    )
                  }
                }
                val lastTrip = fuseBlownLog.firstOrNull { it.fuseComponentId == selectedComp.id }
                if (selectedComp.fuseBlown && lastTrip != null) {
                  Column(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(8.dp))
                      .background(FaultCrimson.copy(alpha = 0.14f))
                      .border(1.dp, FaultCrimson.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                      .clickable { onOpenAnalysis() }
                      .padding(horizontal = 8.dp, vertical = 5.dp)
                      .testTag("selected_fuse_trip_reason"),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Text(
                      text = "BLOWN CAUSE: ${lastTrip.causeTitle}",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = FaultCrimson,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = lastTrip.causeDetail,
                      style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                      color = TextPrimary,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
            ComponentType.CDI_UNIT -> {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("CDI TYPE:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                CdiMode.entries.forEach { mode ->
                  SelectorOptionPill(
                    label = mode.shortLabel,
                    selected = selectedComp.cdiMode == mode,
                    accent = VoltCyan,
                    onClick = { onSetCdiMode(selectedComp.id, mode) },
                  )
                }
              }
            }
            ComponentType.STATOR_COIL -> {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("STATOR:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                StatorType.entries.forEach { stType ->
                  SelectorOptionPill(
                    label = stType.shortLabel,
                    selected = selectedComp.statorType == stType,
                    accent = VoltCyan,
                    onClick = { onSetStatorType(selectedComp.id, stType) },
                  )
                }
              }
            }
            ComponentType.REGULATOR_RECTIFIER -> {
              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("REG TYPE:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                  RegulatorType.entries.forEach { regType ->
                    SelectorOptionPill(
                      label = regType.shortLabel,
                      selected = selectedComp.regulatorType == regType,
                      accent = GroundEmerald,
                      onClick = { onSetRegulatorType(selectedComp.id, regType) },
                    )
                  }
                }
                val regHint = when (selectedComp.regulatorType) {
                  RegulatorType.HALF_WAVE_AC -> "4-Pin Half-Wave: YEL (AC Light) + WHT (Charge) → RED (+13.8V) • GND"
                  RegulatorType.FULL_WAVE_SHUNT -> "4-Pin Full-Wave: Floating AC1 + AC2 → RED (+14.3V) • GND"
                  RegulatorType.HALF_WAVE_5PIN -> "5-Pin Half-Wave: YEL + WHT → RED (+14.1V) + BLK (SNS+ to Key ACC) • GND"
                  RegulatorType.FULL_WAVE_5PIN -> "5-Pin Full-Wave: Floating AC1 + AC2 → RED (+14.4V) + BLK (SNS+ to Key ACC) • GND"
                  RegulatorType.MOSFET_SERIES -> "MOSFET Series 4-Pin Full-Wave: AC1 + AC2 → RED (+14.4V low heat) • GND"
                  RegulatorType.AC_ONLY_LIMITER -> "AC Limiter 4-Pin: Caps AC headlight rail to ~12.8V (no DC battery charge)"
                }
                Text(
                  text = regHint,
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                )
              }
            }
            ComponentType.FLASHER_RELAY -> {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("FLASHER:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                FlasherType.entries.forEach { ft ->
                  SelectorOptionPill(
                    label = ft.label,
                    selected = selectedComp.flasherType == ft,
                    accent = SparkAmber,
                    onClick = { onSetFlasherType(selectedComp.id, ft) },
                  )
                }
              }
            }
            ComponentType.HEADLIGHT,
            ComponentType.AUX_LIGHT,
            ComponentType.TAILLIGHT,
            ComponentType.TURN_SIGNAL_L,
            ComponentType.TURN_SIGNAL_R,
            ComponentType.SIGNAL_INDICATOR_L,
            ComponentType.SIGNAL_INDICATOR_R,
            ComponentType.SIGNAL_INDICATOR,
            ComponentType.DASHBOARD_LIGHT,
            ComponentType.HIGH_BEAM_INDICATOR -> {
              Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("LIGHT TYPE:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                  LightTechnology.entries.forEach { tech ->
                    SelectorOptionPill(
                      label = if (tech == LightTechnology.LED) "LED (Low Draw)" else "Halogen / Bulb",
                      selected = selectedComp.lightTech == tech,
                      accent = if (tech == LightTechnology.LED) VoltCyan else SparkAmber,
                      onClick = { onSetLightTech(selectedComp.id, tech) },
                    )
                  }
                }
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  when (selectedComp.type) {
                    ComponentType.HEADLIGHT, ComponentType.AUX_LIGHT -> {
                      ManualWattageInputBox(
                        compKey = "${selectedComp.id}:${selectedComp.lightTech}:lo",
                        label = "LO:",
                        currentWatts = selectedComp.effectiveLowWattage(),
                        accent = SparkAmber,
                        tag = "manual_watt_lo_${selectedComp.id}",
                        onApplyWatts = { w ->
                          onSetLightChannelWattage(selectedComp.id, LightWattageSlot.LOW_BEAM, w)
                        },
                      )
                      ManualWattageInputBox(
                        compKey = "${selectedComp.id}:${selectedComp.lightTech}:hi",
                        label = "HI:",
                        currentWatts = selectedComp.effectiveHighWattage(),
                        accent = VoltCyan,
                        tag = "manual_watt_hi_${selectedComp.id}",
                        onApplyWatts = { w ->
                          onSetLightChannelWattage(selectedComp.id, LightWattageSlot.HIGH_BEAM, w)
                        },
                      )
                    }
                    ComponentType.TAILLIGHT -> {
                      ManualWattageInputBox(
                        compKey = "${selectedComp.id}:${selectedComp.lightTech}:tail",
                        label = "TAIL:",
                        currentWatts = selectedComp.effectiveTailWattage(),
                        accent = SparkAmber,
                        tag = "manual_watt_tail_${selectedComp.id}",
                        onApplyWatts = { w ->
                          onSetLightChannelWattage(selectedComp.id, LightWattageSlot.TAIL, w)
                        },
                      )
                      ManualWattageInputBox(
                        compKey = "${selectedComp.id}:${selectedComp.lightTech}:brake",
                        label = "BRAKE:",
                        currentWatts = selectedComp.effectiveBrakeWattage(),
                        accent = BrakeRed,
                        tag = "manual_watt_brake_${selectedComp.id}",
                        onApplyWatts = { w ->
                          onSetLightChannelWattage(selectedComp.id, LightWattageSlot.BRAKE, w)
                        },
                      )
                    }
                    else -> {
                      ManualWattageInputBox(
                        compKey = "${selectedComp.id}:${selectedComp.lightTech}:single",
                        label = "WATTS:",
                        currentWatts = selectedComp.effectiveWattage(),
                        accent = SparkAmber,
                        tag = "manual_watt_single_${selectedComp.id}",
                        onApplyWatts = { w ->
                          onSetLightChannelWattage(selectedComp.id, LightWattageSlot.SINGLE, w)
                        },
                      )
                    }
                  }
                  Text(
                    text = "Manual 1–200W",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextSecondary,
                  )
                }
              }
            }
            ComponentType.NE555_DELAY_ON,
            ComponentType.NE555_DELAY_OFF,
            ComponentType.MONOSTABLE_TIMER -> {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("DELAY:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                listOf(0.5f, 1f, 2f, 3f, 5f, 10f, 15f).forEach { sec ->
                  val label = if (sec < 1f) "${sec}s" else "${sec.toInt()}s"
                  SelectorOptionPill(
                    label = label,
                    selected = kotlin.math.abs(selectedComp.timerDelaySec - sec) < 0.2f,
                    accent = SparkAmber,
                    onClick = { onSetTimerDelay(selectedComp.id, sec) },
                  )
                }
              }
            }
            ComponentType.TRANSMISSION_GEARBOX -> {
              Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("GEARS:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                  GearboxMaxMode.entries.forEach { mode ->
                    SelectorOptionPill(
                      label = mode.label,
                      selected = selectedComp.gearboxMaxMode == mode,
                      accent = VoltCyan,
                      onClick = { onSetGearboxMaxMode(selectedComp.id, mode) },
                    )
                  }
                }
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("SHIFT:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                  SelectorOptionPill(
                    label = "▼ Down (-1)",
                    selected = false,
                    accent = VoltCyan,
                    onClick = { onShiftGearboxManual(selectedComp.id, -1) },
                  )
                  SelectorOptionPill(
                    label = "Gear: ${if (selectedComp.currentGear == 0) "N" else selectedComp.currentGear}",
                    selected = true,
                    accent = GroundEmerald,
                    onClick = {},
                  )
                  SelectorOptionPill(
                    label = "▲ Up (+1)",
                    selected = false,
                    accent = GroundEmerald,
                    onClick = { onShiftGearboxManual(selectedComp.id, +1) },
                  )
                }
              }
            }
            ComponentType.GEAR_INDICATOR -> {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("DISPLAY:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                GearboxMaxMode.entries.forEach { mode ->
                  SelectorOptionPill(
                    label = mode.label,
                    selected = selectedComp.gearboxMaxMode == mode,
                    accent = VoltCyan,
                    onClick = { onSetGearboxMaxMode(selectedComp.id, mode) },
                  )
                }
              }
            }
            ComponentType.MULTIMETER -> {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("MODE:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                MultimeterMode.entries.forEach { mode ->
                  SelectorOptionPill(
                    label = mode.shortLabel,
                    selected = selectedComp.multimeterMode == mode,
                    accent = SparkAmber,
                    onClick = { onSetMultimeterMode(selectedComp.id, mode) },
                  )
                }
              }
            }
            ComponentType.TERMINAL_BLOCK -> {
              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("TERMINALS:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                  (1..10).forEach { count ->
                    SelectorOptionPill(
                      label = "$count",
                      selected = selectedComp.effectiveTerminalCount() == count,
                      accent = SparkAmber,
                      onClick = { onSetTerminalCount(selectedComp.id, count) },
                    )
                  }
                }
                Text(
                  text = "Dual-contact strip (${selectedComp.effectiveTerminalCount()}×2): Upper & Lower contacts bridged per slot 1..${selectedComp.effectiveTerminalCount()}.",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                )
              }
            }
            else -> Unit
          }

          if (selectedComp != null) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text("ORIENT:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
              SelectorOptionPill(
                label = "Horizontal",
                selected = !selectedComp.rotatedVertical,
                accent = VoltCyan,
                onClick = { onSetComponentRotatedVertical(selectedComp.id, false) },
              )
              SelectorOptionPill(
                label = "Vertical",
                selected = selectedComp.rotatedVertical,
                accent = VoltCyan,
                onClick = { onSetComponentRotatedVertical(selectedComp.id, true) },
              )
            }
            val scale = selectedComp.effectiveScale()
            var sliderUndoCaptured by remember(selectedComp.id) { mutableStateOf(false) }
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text("SIZE:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
              Box(
                modifier = Modifier
                  .size(width = 30.dp, height = 26.dp)
                  .clip(RoundedCornerShape(7.dp))
                  .background(BlueprintSurface)
                  .border(1.dp, BlueprintBorder, RoundedCornerShape(7.dp))
                  .clickable {
                    onSetComponentScale(selectedComp.id, (scale - 0.15f).coerceAtLeast(0.6f), true)
                  }
                  .testTag("icon_size_minus"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "−",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                  color = TextPrimary,
                )
              }
              Slider(
                value = scale,
                onValueChange = { nextScale ->
                  val recordUndo = !sliderUndoCaptured
                  sliderUndoCaptured = true
                  onSetComponentScale(selectedComp.id, nextScale, recordUndo)
                },
                onValueChangeFinished = { sliderUndoCaptured = false },
                valueRange = 0.6f..2.0f,
                colors = SliderDefaults.colors(
                  thumbColor = SparkAmberGlow,
                  activeTrackColor = SparkAmber,
                  inactiveTrackColor = BlueprintBorder,
                ),
                modifier = Modifier
                  .weight(1f)
                  .height(26.dp)
                  .testTag("icon_size_slider"),
              )
              Box(
                modifier = Modifier
                  .size(width = 30.dp, height = 26.dp)
                  .clip(RoundedCornerShape(7.dp))
                  .background(BlueprintSurface)
                  .border(1.dp, BlueprintBorder, RoundedCornerShape(7.dp))
                  .clickable {
                    onSetComponentScale(selectedComp.id, (scale + 0.15f).coerceAtMost(2.0f), true)
                  }
                  .testTag("icon_size_plus"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "+",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                  color = TextPrimary,
                )
              }
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(7.dp))
                  .background(VoltCyan.copy(alpha = 0.16f))
                  .border(1.dp, VoltCyan.copy(alpha = 0.6f), RoundedCornerShape(7.dp))
                  .clickable { onSetComponentScale(selectedComp.id, 1.0f, true) }
                  .padding(horizontal = 8.dp, vertical = 4.dp)
                  .testTag("icon_size_reset"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "${(scale * 100f).roundToInt()}%",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                  color = VoltCyan,
                )
              }
            }
          }
        }
      }

      // 2. Live Oscilloscope + Telemetry Strip
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val wavePath = remember { Path() }
        val hasFaultDiag = remember(snapshot.diagnostics) {
          snapshot.diagnostics.any { it.severity == DiagnosticSeverity.FAULT }
        }
        val selectedWireState = selectedWire?.let { snapshot.wireStates[it.id] }
        val selectedCompState = selectedComp?.let { snapshot.componentStates[it.id] }
        Box(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(BlueprintVoid)
            .border(1.dp, BlueprintBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
          Canvas(modifier = Modifier.matchParentSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            val cy = size.height / 2f
            drawLine(BlueprintBorder.copy(alpha = 0.5f), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1f)
            val samplesCount = 48
            val tBase = animTimeProvider()
            val dx = size.width / (samplesCount - 1)
            val ampScale = size.height * 0.42f
            wavePath.reset()
            for (idx in 0 until samplesCount) {
              val t = tBase + idx * 0.015f
              val v = sampleScopePoint(
                idx = idx,
                t = t,
                selectedWireState = selectedWireState,
                selectedCompType = selectedComp?.type,
                selectedCompState = selectedCompState,
                snapshot = snapshot,
              )
              val x = idx * dx
              val y = cy - (v.coerceIn(-1f, 1f) * ampScale)
              if (idx == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }
            drawPath(
              path = wavePath,
              color = if (hasFaultDiag) FaultCrimson else VoltCyan,
              style = Stroke(width = 2.2f, cap = StrokeCap.Round),
            )
          }
          Text(
            text = snapshot.waveformLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.TopStart),
          )
        }

        Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 2.dp)) {
          Text(
            text = "${snapshot.engineRpm.toInt()} RPM • ${displayRefreshHz.toInt()}Hz",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (snapshot.isSparkFiring) GroundEmerald else TextSecondary,
          )
          Text(
            text = "${"%.1f".format(snapshot.batteryVoltage)}V • ${"%.1f".format(snapshot.totalLoadAmps)}A",
            style = MaterialTheme.typography.labelSmall,
            color = SparkAmberGlow,
          )
        }

        val wireIssueCount = remember(snapshot.wireAnalyses) {
          snapshot.wireAnalyses.count {
            it.runtime.healthStatus in setOf(
              WireHealthStatus.SHORT_CIRCUIT,
              WireHealthStatus.OVERLOAD_CRITICAL,
              WireHealthStatus.RUNNING_HOT,
              WireHealthStatus.WIRING_ISSUE,
            )
          }
        }
        val totalAuditAlerts = wireIssueCount + fuseBlownLog.size
        val hasCriticalWire = remember(snapshot.wireAnalyses, fuseBlownLog) {
          fuseBlownLog.isNotEmpty() || snapshot.wireAnalyses.any {
            it.runtime.healthStatus == WireHealthStatus.SHORT_CIRCUIT ||
              it.runtime.healthStatus == WireHealthStatus.OVERLOAD_CRITICAL
          }
        }
        val analysisAccent = when {
          hasCriticalWire -> FaultCrimson
          totalAuditAlerts > 0 -> SparkAmber
          else -> VoltCyan
        }

        Box(
          modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(analysisAccent.copy(alpha = if (totalAuditAlerts > 0) 0.22f else 0.14f))
            .border(1.dp, analysisAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .clickable { onOpenAnalysis() }
            .padding(horizontal = 8.dp)
            .testTag("wiring_analysis_button"),
          contentAlignment = Alignment.Center,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Analytics,
              contentDescription = "Open Wiring Analysis",
              tint = analysisAccent,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = if (totalAuditAlerts > 0) "$totalAuditAlerts" else "AUDIT",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
              color = analysisAccent,
            )
          }
        }

        if (snapshot.diagnostics.isNotEmpty()) {
          val hasFault = snapshot.diagnostics.any { it.severity == DiagnosticSeverity.FAULT }
          Box(
            modifier = Modifier
              .size(36.dp)
              .clip(RoundedCornerShape(8.dp))
              .background((if (hasFault) FaultCrimson else SparkAmber).copy(alpha = 0.18f))
              .clickable { showDiagnostics = !showDiagnostics },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.WarningAmber,
              contentDescription = "Circuit Diagnostics",
              tint = if (hasFault) FaultCrimson else SparkAmber,
              modifier = Modifier.size(18.dp),
            )
          }
        }

        Box(
          modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(BlueprintSurfaceElevated)
            .clickable { controlsExpanded = !controlsExpanded },
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (controlsExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
            contentDescription = if (controlsExpanded) "Collapse Controls" else "Expand Controls",
            tint = TextPrimary,
          )
        }
      }

      AnimatedVisibility(visible = showDiagnostics && snapshot.diagnostics.isNotEmpty()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(BlueprintVoid)
            .border(1.dp, FaultCrimson.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          snapshot.diagnostics.forEach { d ->
            Text(
              text = "${if (d.severity == DiagnosticSeverity.FAULT) "FAULT" else "NOTE"}: ${d.title} — ${d.detail}",
              style = MaterialTheme.typography.labelSmall,
              color = if (d.severity == DiagnosticSeverity.FAULT) FaultCrimson else SparkAmberGlow,
            )
          }
        }
      }

      // 3. Dynamic Rider Test Controls matching the parts actually placed on the canvas
      AnimatedVisibility(visible = controlsExpanded) {
        val hasAnyControl = hasKey || hasKill || hasBeam || hasSignal || hasHazard || hasBrake || pushButtons.isNotEmpty() || toggleSwitches.isNotEmpty() || gearUpDownSwitches.isNotEmpty() || gearboxes.isNotEmpty()
        if (!hasAnyControl) {
          Text(
            text = "Bench Controls: Add switches, push buttons, or gear switches to toggle them live here.",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
          )
        } else {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (hasKey) {
              ActionChipButton(
                icon = Icons.Rounded.Key,
                label = if (keyIsOn) "KEY ON" else "KEY OFF",
                active = keyIsOn,
                accent = GroundEmerald,
                onClick = onToggleKey,
                tag = "ctrl_key",
              )
            }
            if (hasKill) {
              ActionChipButton(
                icon = Icons.Rounded.PowerSettingsNew,
                label = if (killIsRun) "RUN" else "KILLED",
                active = killIsRun,
                accent = if (killIsRun) GroundEmerald else FaultCrimson,
                onClick = onToggleKill,
                tag = "ctrl_kill",
              )
            }
            pushButtons.forEach { btn ->
                Row(
                  modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (btn.buttonPressed) SparkAmber.copy(alpha = 0.28f) else BlueprintSurfaceElevated)
                    .border(1.dp, if (btn.buttonPressed) SparkAmber else BlueprintBorder, RoundedCornerShape(10.dp))
                    .pointerInput(btn.id, btn.buttonLatching) {
                      detectTapGestures(
                        onPress = {
                          onPushButtonPress(btn.id, true)
                          tryAwaitRelease()
                          onPushButtonPress(btn.id, false)
                        }
                      )
                    }
                    .padding(horizontal = 10.dp)
                    .testTag("ctrl_btn_${btn.id}"),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.RadioButtonChecked,
                    contentDescription = btn.label,
                    tint = if (btn.buttonPressed) SparkAmberGlow else TextSecondary,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = btn.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (btn.buttonPressed) TextPrimary else TextSecondary,
                  )
                }
              }
              toggleSwitches.forEach { sw ->
                ActionChipButton(
                  icon = Icons.Rounded.ToggleOn,
                  label = "${sw.label}: ${if (sw.switchClosed) "ON" else "OFF"}",
                  active = sw.switchClosed,
                  accent = GroundEmerald,
                  onClick = { onToggleComponentAction(sw.id) },
                )
              }
              if (hasBeam) {
                ActionChipButton(
                  icon = Icons.Rounded.Highlight,
                  label = "BEAM ${beamState.label}",
                  active = beamState != BeamSwitchState.OFF,
                  accent = VoltCyan,
                  onClick = onCycleBeam,
                  tag = "ctrl_beam",
                )
              }
              if (hasSignal) {
                ActionChipButton(
                  icon = Icons.Rounded.TurnRight,
                  label = "SIG ${sigState.label}",
                  active = sigState != SignalSwitchState.OFF,
                  accent = SparkAmber,
                  onClick = onCycleSignal,
                  tag = "ctrl_signal",
                )
              }
              if (hasHazard) {
                ActionChipButton(
                  icon = Icons.Rounded.WarningAmber,
                  label = if (hazardOn) "HAZARD ON" else "HAZARD",
                  active = hazardOn,
                  accent = BrakeRed,
                  onClick = onToggleHazard,
                  tag = "ctrl_hazard",
                )
              }
              if (hasBrake) {
                ActionChipButton(
                  icon = Icons.Rounded.DirectionsCar,
                  label = if (brakeOn) "BRAKE ON" else "BRAKE",
                  active = brakeOn,
                  accent = BrakeRed,
                  onClick = onToggleBrake,
                  tag = "ctrl_brake",
                )
              }
              gearUpDownSwitches.forEach { sw ->
                ActionChipButton(
                  icon = Icons.Rounded.ExpandMore,
                  label = "GEAR DN",
                  active = sw.gearShiftPress == GearShiftPress.DOWN,
                  accent = VoltCyan,
                  onClick = { onTriggerGearSwitch(sw.id, GearShiftPress.DOWN) },
                  tag = "ctrl_gear_dn_${sw.id}",
                )
                ActionChipButton(
                  icon = Icons.Rounded.ExpandLess,
                  label = "GEAR UP",
                  active = sw.gearShiftPress == GearShiftPress.UP,
                  accent = GroundEmerald,
                  onClick = { onTriggerGearSwitch(sw.id, GearShiftPress.UP) },
                  tag = "ctrl_gear_up_${sw.id}",
                )
              }
              if (gearUpDownSwitches.isEmpty() && gearboxes.isNotEmpty()) {
                gearboxes.forEach { gb ->
                  ActionChipButton(
                    icon = Icons.Rounded.ExpandMore,
                    label = "${gb.label} DN",
                    active = false,
                    accent = VoltCyan,
                    onClick = { onShiftGearboxManual(gb.id, -1) },
                  )
                  ActionChipButton(
                    icon = Icons.Rounded.ExpandLess,
                    label = "${gb.label} UP (${if (gb.currentGear == 0) "N" else gb.currentGear})",
                    active = gb.currentGear > 0,
                    accent = GroundEmerald,
                    onClick = { onShiftGearboxManual(gb.id, +1) },
                  )
                }
              }
          }
        }
      }

      // 4. Always-Visible Bottom Throttle Slider & Kickstart Button Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(BlueprintVoid.copy(alpha = 0.72f))
          .border(1.dp, BlueprintBorder, RoundedCornerShape(10.dp))
          .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
              if (snapshot.isCranking || engineRunning) SparkAmber.copy(alpha = 0.24f)
              else BlueprintSurfaceElevated
            )
            .border(
              width = 1.dp,
              color = if (snapshot.isCranking) SparkAmberGlow else if (engineRunning) GroundEmerald else BlueprintBorder,
              shape = RoundedCornerShape(8.dp),
            )
            .clickable { onKickstart() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("ctrl_kick"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Bolt,
            contentDescription = "Kickstart Engine",
            tint = if (snapshot.isCranking || engineRunning) SparkAmberGlow else SparkAmber,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = if (snapshot.isCranking) "CRANK" else "KICK",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = if (snapshot.isCranking) SparkAmberGlow else TextPrimary,
          )
        }

        Column(modifier = Modifier.weight(1f)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "THROTTLE",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
              color = TextSecondary,
            )
            Text(
              text = when {
                engineRunning -> "${snapshot.engineRpm.toInt()} RPM"
                snapshot.isCranking -> "CRANKING..."
                hasStator -> "SET ${throttleRpm.toInt()} RPM"
                else -> "${throttleRpm.toInt()} RPM (NO STATOR)"
              },
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
              color = when {
                engineRunning -> SparkAmberGlow
                snapshot.isCranking -> VoltCyan
                else -> TextSecondary
              },
            )
          }
          Slider(
            value = throttleRpm,
            onValueChange = onThrottleChange,
            valueRange = 800f..12000f,
            modifier = Modifier
              .fillMaxWidth()
              .height(26.dp)
              .testTag("throttle_slider"),
            colors = SliderDefaults.colors(
              thumbColor = if (engineRunning) SparkAmberGlow else SparkAmber,
              activeTrackColor = if (engineRunning) SparkAmber else VoltCyan.copy(alpha = 0.65f),
              inactiveTrackColor = BlueprintSurfaceElevated,
            ),
          )
        }
      }
    }
  }

  if (showRenameDialog && selectedComp != null) {
    var editedName by remember(selectedComp.id, showRenameDialog) { mutableStateOf(selectedComp.customMarking) }
    AlertDialog(
      onDismissRequest = { showRenameDialog = false },
      containerColor = BlueprintSurfaceElevated,
      title = { Text("Custom Marking / Name", color = TextPrimary) },
      text = {
        OutlinedTextField(
          value = editedName,
          onValueChange = { editedName = it },
          label = { Text("Canvas Marking") },
          placeholder = { Text("Optional marking (blank = hidden)") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("custom_marking_input"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onRenameComponent(selectedComp.id, editedName)
            showRenameDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = SparkAmber),
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (selectedComp.customMarking.isNotBlank() || editedName.isNotEmpty()) {
            TextButton(
              onClick = {
                onRenameComponent(selectedComp.id, "")
                showRenameDialog = false
              },
            ) {
              Text("Clear", color = FaultCrimson)
            }
          }
          TextButton(onClick = { showRenameDialog = false }) {
            Text("Cancel", color = TextSecondary)
          }
        }
      },
    )
  }
}

@Composable
private fun ManualWattageInputBox(
  compKey: String,
  label: String,
  currentWatts: Int,
  accent: Color,
  tag: String,
  onApplyWatts: (Int) -> Unit,
) {
  var text by remember(compKey) { mutableStateOf(currentWatts.toString()) }
  var focused by remember(compKey) { mutableStateOf(false) }
  val focusManager = LocalFocusManager.current

  LaunchedEffect(currentWatts, focused) {
    if (!focused && text.toIntOrNull() != currentWatts) {
      text = currentWatts.toString()
    }
  }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = TextSecondary,
    )
    Row(
      modifier = Modifier
        .height(34.dp)
        .clip(RoundedCornerShape(7.dp))
        .background(BlueprintVoid)
        .border(1.2.dp, if (focused) accent else BlueprintBorder, RoundedCornerShape(7.dp))
        .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      BasicTextField(
        value = text,
        onValueChange = { raw ->
          val filtered = raw.filter { it.isDigit() }.take(3)
          text = filtered
          val parsed = filtered.toIntOrNull()
          if (parsed != null && parsed in 1..200) {
            onApplyWatts(parsed)
          }
        },
        singleLine = true,
        textStyle = TextStyle(
          color = TextPrimary,
          fontSize = 13.sp,
          fontWeight = FontWeight.ExtraBold,
          fontFamily = FontFamily.Monospace,
          textAlign = TextAlign.End,
        ),
        cursorBrush = SolidColor(accent),
        keyboardOptions = KeyboardOptions(
          keyboardType = KeyboardType.Number,
          imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(
          onDone = {
            val clamped = (text.toIntOrNull() ?: currentWatts).coerceIn(1, 200)
            text = clamped.toString()
            onApplyWatts(clamped)
            focusManager.clearFocus()
          }
        ),
        modifier = Modifier
          .width(38.dp)
          .onFocusChanged { fs ->
            focused = fs.isFocused
            if (!fs.isFocused) {
              val clamped = (text.toIntOrNull() ?: currentWatts).coerceIn(1, 200)
              text = clamped.toString()
              onApplyWatts(clamped)
            }
          }
          .testTag(tag),
      )
      Text(
        text = "W",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = accent,
      )
    }
  }
}

@Composable
private fun SelectorOptionPill(
  label: String,
  selected: Boolean,
  accent: Color,
  onClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(6.dp))
      .background(if (selected) accent.copy(alpha = 0.24f) else BlueprintVoid)
      .border(1.dp, if (selected) accent else BlueprintBorder, RoundedCornerShape(6.dp))
      .clickable { onClick() }
      .padding(horizontal = 10.dp, vertical = 5.dp)
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = if (selected) TextPrimary else TextSecondary,
    )
  }
}

@Composable
private fun ActionChipButton(
  icon: ImageVector,
  label: String,
  active: Boolean,
  accent: Color,
  onClick: () -> Unit,
  tag: String = "",
) {
  Row(
    modifier = Modifier
      .height(40.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(if (active) accent.copy(alpha = 0.2f) else BlueprintSurfaceElevated)
      .border(1.dp, if (active) accent else BlueprintBorder, RoundedCornerShape(10.dp))
      .clickable { onClick() }
      .padding(horizontal = 10.dp)
      .then(if (tag.isNotEmpty()) Modifier.testTag(tag) else Modifier),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (active) accent else TextSecondary,
      modifier = Modifier.size(16.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = if (active) TextPrimary else TextSecondary,
    )
  }
}

private fun sampleScopePoint(
  idx: Int,
  t: Float,
  selectedWireState: com.example.sim.WireRuntimeState?,
  selectedCompType: ComponentType?,
  selectedCompState: com.example.sim.ComponentRuntimeState?,
  snapshot: SimulationSnapshot,
): Float {
  if (selectedWireState != null) {
    return when (selectedWireState.signalKind) {
      SignalKind.AC_STATOR -> {
        val freq = (snapshot.engineRpm / 60f).coerceAtLeast(1f) * 0.35f
        (sin(2.0 * PI * freq * t) * (snapshot.statorAcVoltage / 42f).coerceIn(0.15f, 1f)).toFloat()
      }
      SignalKind.HV_CDI_PULSE -> {
        val period = (60f / snapshot.engineRpm.coerceAtLeast(300f)).coerceIn(0.05f, 0.4f)
        val phase = (t % period) / period
        if (phase < 0.12f) 0.95f else if (phase < 0.22f) -0.45f else 0f
      }
      SignalKind.PULSED_FLASHER -> if (snapshot.flasherPhaseOn) 0.85f else 0.0f
      SignalKind.DC_POWER -> (selectedWireState.voltage / 15f).coerceIn(0.1f, 0.95f)
      SignalKind.FAULT_SHORT -> ((idx % 2) * 2 - 1) * 0.95f
      SignalKind.GROUND, SignalKind.NONE -> 0f
    }
  }
  if (selectedCompType != null && selectedCompState != null) {
    return when (selectedCompType) {
      ComponentType.STATOR_COIL -> {
        if (selectedCompState.isEnergized) {
          val freq = (snapshot.engineRpm / 60f).coerceAtLeast(1f) * 0.35f
          (sin(2.0 * PI * freq * t) * (snapshot.statorAcVoltage / 42f).coerceIn(0.15f, 1f)).toFloat()
        } else 0f
      }
      ComponentType.CDI_UNIT, ComponentType.IGNITION_COIL -> {
        if (selectedCompState.sparkActive) {
          val period = (60f / snapshot.engineRpm.coerceAtLeast(300f)).coerceIn(0.05f, 0.4f)
          val phase = (t % period) / period
          if (phase < 0.12f) 0.98f else if (phase < 0.20f) -0.40f else 0f
        } else 0f
      }
      ComponentType.TACHOMETER -> {
        if (selectedCompState.tachRpm > 50f) {
          val period = (60f / selectedCompState.tachRpm.coerceAtLeast(300f)).coerceIn(0.05f, 0.4f)
          val phase = (t % period) / period
          if (phase < 0.15f) 0.92f else 0f
        } else 0f
      }
      ComponentType.FLASHER_RELAY,
      ComponentType.TURN_SIGNAL_L,
      ComponentType.TURN_SIGNAL_R,
      ComponentType.SIGNAL_INDICATOR_L,
      ComponentType.SIGNAL_INDICATOR_R,
      ComponentType.SIGNAL_INDICATOR -> {
        if (selectedCompState.flasherOn) 0.85f else 0f
      }
      else -> if (selectedCompState.isEnergized) (selectedCompState.voltage / 15f).coerceIn(0.15f, 0.92f) else 0f
    }
  }
  return if (snapshot.engineRpm > 80f) {
    val ripple = sin(2.0 * PI * 4.0 * t).toFloat() * 0.04f
    ((snapshot.systemBusVoltage / 15f) + ripple).coerceIn(0f, 1f)
  } else {
    (snapshot.systemBusVoltage / 15f).coerceIn(0f, 1f)
  }
}
