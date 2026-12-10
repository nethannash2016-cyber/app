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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.example.model.BeamSwitchState
import com.example.model.ComponentType
import com.example.model.HarnessDocument
import com.example.model.IgnitionKeyState
import com.example.model.SignalSwitchState
import com.example.model.WireColor
import com.example.sim.DiagnosticSeverity
import com.example.sim.SimulationSnapshot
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

@Composable
fun OscilloscopeAndControlsDock(
  document: HarnessDocument,
  snapshot: SimulationSnapshot,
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
  onRenameComponent: (String, String) -> Unit,
  onThrottleChange: (Float) -> Unit,
  onSetWireColor: (WireColor) -> Unit,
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
                      .size(26.dp)
                      .clip(CircleShape)
                      .background(Color(wc.hex))
                      .border(
                        width = if (isCurrent) 2.5.dp else 1.dp,
                        color = if (isCurrent) Color.White else BlueprintBorder,
                        shape = CircleShape,
                      )
                      .clickable { onSetWireColor(wc) }
                  )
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
                    text = selectedComp.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = cState?.statusText ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = VoltCyan,
                    maxLines = 1,
                  )
                }
                IconButton(
                  onClick = { showRenameDialog = true },
                  modifier = Modifier.size(36.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Rename component",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp),
                  )
                }
                if (selectedComp.type == ComponentType.CDI_UNIT) {
                  ActionChipButton(
                    icon = Icons.Rounded.SwapHoriz,
                    label = selectedComp.cdiMode.label,
                    active = true,
                    accent = VoltCyan,
                    onClick = { onToggleComponentAction(selectedComp.id) },
                  )
                } else if (selectedComp.type == ComponentType.PUSH_BUTTON) {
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

          // Fuse Amp Rating Selector Row when a Fuse is selected
          if (selectedComp?.type == ComponentType.MAIN_FUSE) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("RATING:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
              listOf(5, 10, 15, 20, 30).forEach { amps ->
                val isSelected = selectedComp.fuseRatingAmps == amps
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isSelected) SparkAmber.copy(alpha = 0.24f) else BlueprintVoid)
                    .border(1.dp, if (isSelected) SparkAmber else BlueprintBorder, RoundedCornerShape(6.dp))
                    .clickable { onSetFuseRating(selectedComp.id, amps) }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                  Text(
                    text = "${amps}A",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isSelected) SparkAmberGlow else TextSecondary,
                  )
                }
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
            val cy = size.height / 2f
            drawLine(BlueprintBorder.copy(alpha = 0.5f), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1f)
            val samples = snapshot.waveformSamples
            if (samples.size > 1) {
              val path = Path()
              val dx = size.width / (samples.size - 1)
              samples.forEachIndexed { idx, v ->
                val x = idx * dx
                val y = cy - (v.coerceIn(-1f, 1f) * (size.height * 0.42f))
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
              }
              drawPath(
                path = path,
                color = if (snapshot.diagnostics.any { it.severity == DiagnosticSeverity.FAULT }) FaultCrimson else VoltCyan,
                style = Stroke(width = 2.2f, cap = StrokeCap.Round),
              )
            }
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
            text = "${snapshot.engineRpm.toInt()} RPM",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (snapshot.isSparkFiring) GroundEmerald else TextSecondary,
          )
          Text(
            text = "${"%.1f".format(snapshot.batteryVoltage)}V • ${"%.1f".format(snapshot.totalLoadAmps)}A",
            style = MaterialTheme.typography.labelSmall,
            color = SparkAmberGlow,
          )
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

      // 3. Dynamic Rider Test Controls matching the parts actually placed on the canvas!
      AnimatedVisibility(visible = controlsExpanded) {
        val hasAnyControl = hasStator || hasKey || hasKill || hasBeam || hasSignal || hasHazard || hasBrake || pushButtons.isNotEmpty() || toggleSwitches.isNotEmpty()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          if (!hasAnyControl) {
            Text(
              text = "Test Bench: Add switches, push buttons, fuses, relays, or stator to control them live here.",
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
              if (hasStator) {
                ActionChipButton(
                  icon = Icons.Rounded.Bolt,
                  label = "KICK",
                  active = snapshot.isCranking,
                  accent = SparkAmber,
                  onClick = onKickstart,
                  tag = "ctrl_kick",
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
            }
          }

          if (hasStator) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text("THROTTLE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
              Slider(
                value = throttleRpm,
                onValueChange = onThrottleChange,
                valueRange = 1350f..9500f,
                modifier = Modifier.weight(1f).height(28.dp),
                colors = SliderDefaults.colors(
                  thumbColor = if (engineRunning) SparkAmber else TextSecondary,
                  activeTrackColor = if (engineRunning) SparkAmber else BlueprintBorder,
                  inactiveTrackColor = BlueprintVoid,
                ),
              )
              Text(
                text = if (engineRunning) "${throttleRpm.toInt()} RPM" else "IDLE ${throttleRpm.toInt()}",
                style = MaterialTheme.typography.labelSmall,
                color = if (engineRunning) SparkAmberGlow else TextSecondary,
              )
            }
          }
        }
      }
    }
  }

  if (showRenameDialog && selectedComp != null) {
    var editedName by remember(selectedComp.id) { mutableStateOf(selectedComp.label) }
    AlertDialog(
      onDismissRequest = { showRenameDialog = false },
      containerColor = BlueprintSurfaceElevated,
      title = { Text("Rename Component", color = TextPrimary) },
      text = {
        OutlinedTextField(
          value = editedName,
          onValueChange = { editedName = it },
          label = { Text("Label") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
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
          Text("Rename")
        }
      },
      dismissButton = {
        TextButton(onClick = { showRenameDialog = false }) {
          Text("Cancel", color = TextSecondary)
        }
      },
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
