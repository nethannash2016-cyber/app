package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ComponentPinCatalog
import com.example.model.ComponentType
import com.example.model.GearShiftPress
import com.example.model.LightTechnology
import com.example.model.PinDefinition
import com.example.model.PinSide
import com.example.model.PlacedComponent
import com.example.sim.ComponentRuntimeState
import com.example.sim.PinRuntimeState
import com.example.sim.SignalKind
import com.example.ui.EditorMode
import com.example.ui.theme.BlueprintBorder
import com.example.ui.theme.BlueprintSurface
import com.example.ui.theme.BlueprintSurfaceElevated
import com.example.ui.theme.BrakeRed
import com.example.ui.theme.CdiViolet
import com.example.ui.theme.FaultCrimson
import com.example.ui.theme.GroundEmerald
import com.example.ui.theme.HighBeamBlue
import com.example.ui.theme.SparkAmber
import com.example.ui.theme.SparkAmberGlow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoltCyan
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun ComponentNodeCard(
  component: PlacedComponent,
  runtimeState: ComponentRuntimeState?,
  pinStates: Map<String, PinRuntimeState>,
  isSelected: Boolean,
  editorMode: EditorMode,
  animTimeProvider: () -> Float,
  engineRpm: Float,
  hoveredPinTarget: Pair<String, String>?,
  tapWireSourcePin: Pair<String, String>?,
  onSelect: () -> Unit,
  onToggleAction: () -> Unit,
  onPushButtonPress: (Boolean) -> Unit,
  onGearShiftPress: (GearShiftPress) -> Unit = {},
  onMoveDrag: (dxDp: Float, dyDp: Float, end: Boolean) -> Unit,
  onPinDragStart: (pinId: String, startWorldX: Float, startWorldY: Float) -> Unit,
  onPinDragDelta: (dxDp: Float, dyDp: Float) -> Unit,
  onPinDragEnd: () -> Unit,
  onPinTap: (pinId: String) -> Unit,
) {
  val density = LocalDensity.current
  val wDp = component.type.widthDp
  val hDp = component.type.heightDp
  val pins = ComponentPinCatalog.pinsFor(component)

  val borderColor = when {
    runtimeState?.isFaulted == true -> FaultCrimson
    isSelected -> SparkAmber
    runtimeState?.sparkActive == true -> CdiViolet
    runtimeState?.relayEnergized == true -> GroundEmerald
    runtimeState?.isEnergized == true -> VoltCyan.copy(alpha = 0.7f)
    else -> BlueprintBorder
  }

  val cardBg = if (isSelected) BlueprintSurfaceElevated else BlueprintSurface

  Box(
    modifier = Modifier
      .offset {
        IntOffset(
          with(density) { component.x.dp.toPx() }.roundToInt(),
          with(density) { component.y.dp.toPx() }.roundToInt(),
        )
      }
      .size(width = wDp.dp, height = hDp.dp)
      .testTag("component_${component.id}")
  ) {
    // Glowing light / spark aura behind card
    val lightGlow = runtimeState?.lightIntensity ?: 0f
    if (lightGlow > 0.05f || runtimeState?.sparkActive == true) {
      val glowColor = when {
        component.type == ComponentType.HEADLIGHT && runtimeState?.highBeamActive == true -> HighBeamBlue
        component.type == ComponentType.HEADLIGHT -> SparkAmberGlow
        component.type == ComponentType.AUX_LIGHT && runtimeState?.highBeamActive == true -> HighBeamBlue
        component.type == ComponentType.AUX_LIGHT -> SparkAmberGlow
        component.type == ComponentType.TAILLIGHT -> BrakeRed
        component.type == ComponentType.TURN_SIGNAL_L || component.type == ComponentType.TURN_SIGNAL_R -> SparkAmber
        runtimeState?.sparkActive == true -> VoltCyan
        else -> SparkAmber
      }
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            brush = Brush.radialGradient(
              colors = listOf(
                glowColor.copy(alpha = (0.36f * lightGlow.coerceAtLeast(0.55f)).coerceAtMost(0.45f)),
                Color.Transparent,
              )
            ),
            shape = RoundedCornerShape(14.dp),
          )
      )
    }

    val cardGesturesModifier = when {
      editorMode == EditorMode.MOVE -> Modifier.pointerInput(component.id, editorMode) {
        detectDragGestures(
          onDragStart = { onSelect() },
          onDrag = { change, dragAmount ->
            change.consume()
            onMoveDrag(
              dragAmount.x / density.density,
              dragAmount.y / density.density,
              false,
            )
          },
          onDragEnd = { onMoveDrag(0f, 0f, true) },
          onDragCancel = { onMoveDrag(0f, 0f, true) },
        )
      }
      component.type == ComponentType.PUSH_BUTTON -> Modifier.pointerInput(component.id, component.buttonLatching, editorMode) {
        detectTapGestures(
          onPress = {
            onSelect()
            onPushButtonPress(true)
            tryAwaitRelease()
            onPushButtonPress(false)
          }
        )
      }
      else -> Modifier.clickable {
        onSelect()
        if (isInteractiveSwitch(component.type)) {
          onToggleAction()
        }
      }
    }

    // Card Body
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(8.dp)
        .shadow(if (isSelected) 10.dp else 4.dp, RoundedCornerShape(10.dp))
        .clip(RoundedCornerShape(10.dp))
        .background(cardBg)
        .border(if (isSelected) 2.dp else 1.2.dp, borderColor, RoundedCornerShape(10.dp))
        .then(cardGesturesModifier)
        .padding(horizontal = 8.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = component.label,
          style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
          ),
          color = if (isSelected) SparkAmber else TextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Box(
          modifier = Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(
              when {
                runtimeState?.isFaulted == true -> FaultCrimson
                runtimeState?.sparkActive == true -> VoltCyan
                runtimeState?.relayEnergized == true -> GroundEmerald
                runtimeState?.isEnergized == true -> GroundEmerald
                else -> Color(0xFF334155)
              }
            )
        )
      }

      // Live Vector Symbol Canvas + Crisp Overlays
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .padding(vertical = 2.dp),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          drawComponentSymbol(
            component = component,
            runtimeState = runtimeState,
            animTimeProvider = animTimeProvider,
            engineRpm = engineRpm,
          )
        }
        when (component.type) {
          ComponentType.CDI_UNIT -> {
            val active = runtimeState?.sparkActive == true
            Text(
              text = component.cdiMode.shortLabel,
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
              ),
              color = if (active) SparkAmberGlow else VoltCyan,
              modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp),
            )
          }
          ComponentType.NE555_DELAY_OFF,
          ComponentType.NE555_DELAY_ON,
          ComponentType.MONOSTABLE_TIMER -> {
            val outActive = runtimeState?.relayEnergized == true
            val titleText = when (component.type) {
              ComponentType.NE555_DELAY_ON -> "NE555 ON"
              ComponentType.NE555_DELAY_OFF -> "NE555 OFF"
              ComponentType.MONOSTABLE_TIMER -> "MONO 1-SHOT"
              else -> "555"
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = titleText,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 7.5.sp,
                  fontWeight = FontWeight.Bold,
                  fontFamily = FontFamily.Monospace,
                ),
                color = if (outActive) GroundEmerald else SparkAmberGlow,
              )
              Text(
                text = "${"%.1f".format(component.timerDelaySec)}s",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 8.sp,
                  fontWeight = FontWeight.Bold,
                ),
                color = TextPrimary,
              )
            }
          }
          ComponentType.TRANSMISSION_GEARBOX -> {
            val gearChar = if (component.currentGear == 0) "N" else component.currentGear.toString()
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = gearChar,
                style = MaterialTheme.typography.titleLarge.copy(
                  fontSize = 24.sp,
                  fontWeight = FontWeight.ExtraBold,
                  fontFamily = FontFamily.Monospace,
                ),
                color = if (component.currentGear == 0) GroundEmerald else SparkAmberGlow,
              )
              Text(
                text = component.gearboxMaxMode.shortLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
                color = TextSecondary,
              )
            }
          }
          ComponentType.GEAR_INDICATOR -> {
            val gearText = runtimeState?.indicatedGearText ?: "--"
            val powered = runtimeState?.isEnergized == true
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = gearText,
                style = MaterialTheme.typography.headlineSmall.copy(
                  fontSize = 28.sp,
                  fontWeight = FontWeight.ExtraBold,
                  fontFamily = FontFamily.Monospace,
                ),
                color = when {
                  !powered -> Color(0xFF334155)
                  gearText == "N" -> GroundEmerald
                  gearText == "--" -> SparkAmber.copy(alpha = 0.65f)
                  else -> VoltCyan
                },
              )
              Text(
                text = component.gearboxMaxMode.shortLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
                color = TextSecondary,
              )
            }
          }
          ComponentType.GEAR_UP_DOWN_SWITCH -> {
            val upPressed = component.gearShiftPress == GearShiftPress.UP
            val dnPressed = component.gearShiftPress == GearShiftPress.DOWN
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
              verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(1f)
                  .clip(RoundedCornerShape(4.dp))
                  .background(if (upPressed) GroundEmerald.copy(alpha = 0.28f) else Color(0xFF1E293B))
                  .border(1.dp, if (upPressed) GroundEmerald else BlueprintBorder, RoundedCornerShape(4.dp))
                  .then(
                    if (editorMode != EditorMode.MOVE) {
                      Modifier.clickable {
                        onSelect()
                        onGearShiftPress(GearShiftPress.UP)
                      }
                    } else Modifier
                  ),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "▲ UP",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                  color = if (upPressed) GroundEmerald else TextPrimary,
                )
              }
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(1f)
                  .clip(RoundedCornerShape(4.dp))
                  .background(if (dnPressed) VoltCyan.copy(alpha = 0.28f) else Color(0xFF1E293B))
                  .border(1.dp, if (dnPressed) VoltCyan else BlueprintBorder, RoundedCornerShape(4.dp))
                  .then(
                    if (editorMode != EditorMode.MOVE) {
                      Modifier.clickable {
                        onSelect()
                        onGearShiftPress(GearShiftPress.DOWN)
                      }
                    } else Modifier
                  ),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "▼ DN",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                  color = if (dnPressed) VoltCyan else TextPrimary,
                )
              }
            }
          }
          ComponentType.VOLTMETER -> {
            val primary = runtimeState?.meterPrimaryText ?: "0.0 V"
            val secondary = runtimeState?.meterSecondaryText ?: "OPEN"
            val isFault = runtimeState?.isFaulted == true
            val isHigh = runtimeState?.isEnergized == true
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Text(
                text = primary,
                style = MaterialTheme.typography.titleMedium.copy(
                  fontSize = 18.sp,
                  fontWeight = FontWeight.ExtraBold,
                  fontFamily = FontFamily.Monospace,
                ),
                color = when {
                  isFault -> FaultCrimson
                  isHigh -> VoltCyan
                  else -> TextSecondary
                },
                maxLines = 1,
              )
              Text(
                text = secondary,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, fontWeight = FontWeight.Bold),
                color = if (isFault) FaultCrimson else TextSecondary,
                maxLines = 1,
              )
            }
          }
          ComponentType.VOLT_AMMETER -> {
            val voltsText = runtimeState?.meterPrimaryText ?: "0.0 V"
            val ampsText = runtimeState?.meterSecondaryText ?: "0.00 A"
            val isFault = runtimeState?.isFaulted == true
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
              Text(
                text = voltsText,
                style = MaterialTheme.typography.titleMedium.copy(
                  fontSize = 15.sp,
                  fontWeight = FontWeight.ExtraBold,
                  fontFamily = FontFamily.Monospace,
                ),
                color = if (isFault) FaultCrimson else VoltCyan,
                maxLines = 1,
              )
              Text(
                text = ampsText,
                style = MaterialTheme.typography.titleMedium.copy(
                  fontSize = 15.sp,
                  fontWeight = FontWeight.ExtraBold,
                  fontFamily = FontFamily.Monospace,
                ),
                color = SparkAmberGlow,
                maxLines = 1,
              )
            }
          }
          ComponentType.MULTIMETER -> {
            val primary = runtimeState?.meterPrimaryText ?: "0.00 V"
            val secondary = runtimeState?.meterSecondaryText ?: component.multimeterMode.shortLabel
            val beep = runtimeState?.continuityBeep == true
            val isFault = runtimeState?.isFaulted == true
            val isActive = runtimeState?.isEnergized == true
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 2.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(SparkAmber.copy(alpha = 0.2f))
                    .border(0.8.dp, SparkAmber, RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                  Text(
                    text = component.multimeterMode.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontSize = 7.5.sp,
                      fontWeight = FontWeight.ExtraBold,
                      fontFamily = FontFamily.Monospace,
                    ),
                    color = SparkAmberGlow,
                  )
                }
                if (beep) {
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(4.dp))
                      .background(GroundEmerald.copy(alpha = 0.25f))
                      .padding(horizontal = 4.dp, vertical = 1.dp)
                  ) {
                    Text(
                      text = "BEEP",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 7.sp,
                        fontWeight = FontWeight.ExtraBold,
                      ),
                      color = GroundEmerald,
                    )
                  }
                } else {
                  Text(
                    text = component.multimeterMode.unitLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                    color = TextSecondary,
                  )
                }
              }
              Text(
                text = primary,
                style = MaterialTheme.typography.titleMedium.copy(
                  fontSize = 18.sp,
                  fontWeight = FontWeight.ExtraBold,
                  fontFamily = FontFamily.Monospace,
                ),
                color = when {
                  isFault -> FaultCrimson
                  beep -> GroundEmerald
                  isActive -> VoltCyan
                  else -> TextPrimary.copy(alpha = 0.8f)
                },
                maxLines = 1,
              )
              Text(
                text = secondary,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
                color = if (beep) GroundEmerald else TextSecondary,
                maxLines = 1,
              )
            }
          }
          ComponentType.TACHOMETER -> {
            val rpmText = runtimeState?.meterPrimaryText ?: "---"
            val subText = runtimeState?.meterSecondaryText ?: "OFF"
            val powered = runtimeState?.isEnergized == true
            val redline = runtimeState?.isFaulted == true
            Box(modifier = Modifier.fillMaxSize()) {
              Column(
                modifier = Modifier
                  .align(Alignment.BottomCenter)
                  .padding(bottom = 1.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Text(
                  text = rpmText,
                  style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                  ),
                  color = when {
                    !powered -> TextSecondary
                    redline -> FaultCrimson
                    (runtimeState?.tachRpm ?: 0f) > 50f -> VoltCyan
                    else -> SparkAmberGlow
                  },
                  maxLines = 1,
                )
                Text(
                  text = subText,
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.5.sp, fontWeight = FontWeight.Bold),
                  color = if (redline) FaultCrimson else TextSecondary,
                  maxLines = 1,
                )
              }
            }
          }
          else -> Unit
        }
      }

      // Live Telemetry / Status footer
      Text(
        text = runtimeState?.statusText ?: component.type.shortTag,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
        color = when {
          runtimeState?.isFaulted == true -> FaultCrimson
          runtimeState?.sparkActive == true -> VoltCyan
          runtimeState?.isEnergized == true -> SparkAmberGlow
          else -> TextPrimary.copy(alpha = 0.72f)
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    // Terminal Pins mounted on card edges
    pins.forEach { pin ->
      val (pinWorldX, pinWorldY) = ComponentPinCatalog.pinOffset(component, pin.id)
      val localX = pinWorldX - component.x
      val localY = pinWorldY - component.y
      val pState = pinStates["${component.id}:${pin.id}"]
      val isHovered = hoveredPinTarget?.first == component.id && hoveredPinTarget.second == pin.id
      val isTapSelected = tapWireSourcePin?.first == component.id && tapWireSourcePin.second == pin.id

      PinTerminalHandle(
        pin = pin,
        localXDp = localX,
        localYDp = localY,
        signalKind = pState?.signalKind ?: SignalKind.NONE,
        isHovered = isHovered,
        isTapSelected = isTapSelected,
        onDragStart = { onPinDragStart(pin.id, pinWorldX, pinWorldY) },
        onDragDelta = onPinDragDelta,
        onDragEnd = onPinDragEnd,
        onTap = { onPinTap(pin.id) },
      )
    }
  }
}

@Composable
private fun PinTerminalHandle(
  pin: PinDefinition,
  localXDp: Float,
  localYDp: Float,
  signalKind: SignalKind,
  isHovered: Boolean,
  isTapSelected: Boolean,
  onDragStart: () -> Unit,
  onDragDelta: (dxDp: Float, dyDp: Float) -> Unit,
  onDragEnd: () -> Unit,
  onTap: () -> Unit,
) {
  val density = LocalDensity.current
  val hitSize = 26f
  val pinColor = when {
    isHovered || isTapSelected -> SparkAmberGlow
    signalKind == SignalKind.FAULT_SHORT -> FaultCrimson
    signalKind == SignalKind.HV_CDI_PULSE -> CdiViolet
    signalKind == SignalKind.DC_POWER -> SparkAmber
    signalKind == SignalKind.AC_STATOR -> VoltCyan
    signalKind == SignalKind.PULSED_FLASHER -> SparkAmberGlow
    signalKind == SignalKind.GROUND -> GroundEmerald
    else -> Color(pin.recommendedColor.hex)
  }

  Box(
    modifier = Modifier
      .offset(x = (localXDp - hitSize / 2f).dp, y = (localYDp - hitSize / 2f).dp)
      .size(hitSize.dp)
      .pointerInput(pin.id) {
        detectDragGestures(
          onDragStart = { onDragStart() },
          onDrag = { change, dragAmount ->
            change.consume()
            onDragDelta(dragAmount.x / density.density, dragAmount.y / density.density)
          },
          onDragEnd = onDragEnd,
          onDragCancel = onDragEnd,
        )
      }
      .clickable { onTap() },
    contentAlignment = Alignment.Center,
  ) {
    if (isHovered || isTapSelected) {
      Box(
        modifier = Modifier
          .size(20.dp)
          .clip(CircleShape)
          .background(SparkAmber.copy(alpha = 0.28f))
          .border(1.5.dp, SparkAmberGlow, CircleShape)
      )
    }
    Box(
      modifier = Modifier
        .size(11.dp)
        .clip(CircleShape)
        .background(BlueprintSurface)
        .border(2.2.dp, pinColor, CircleShape)
    )
  }

  val labelOffsetX = when (pin.side) {
    PinSide.LEFT -> localXDp + 10f
    PinSide.RIGHT -> localXDp - 32f
    PinSide.TOP, PinSide.BOTTOM -> localXDp - 12f
  }
  val labelOffsetY = when (pin.side) {
    PinSide.TOP -> localYDp + 8f
    PinSide.BOTTOM -> localYDp - 18f
    PinSide.LEFT, PinSide.RIGHT -> localYDp - 6f
  }
  Text(
    text = pin.label,
    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
    color = TextSecondary.copy(alpha = 0.85f),
    modifier = Modifier.offset(x = labelOffsetX.dp, y = labelOffsetY.dp),
    maxLines = 1,
  )
}

private fun isInteractiveSwitch(type: ComponentType): Boolean = type in setOf(
  ComponentType.IGNITION_SWITCH,
  ComponentType.KILL_SWITCH,
  ComponentType.SIGNAL_SWITCH,
  ComponentType.HAZARD_SWITCH,
  ComponentType.HEADLIGHT_SWITCH,
  ComponentType.BRAKE_SWITCH,
  ComponentType.TOGGLE_SWITCH,
  ComponentType.MAIN_FUSE,
  ComponentType.CDI_UNIT,
  ComponentType.STARTER_SYSTEM,
  ComponentType.MULTIMETER,
)

private fun DrawScope.drawComponentSymbol(
  component: PlacedComponent,
  runtimeState: ComponentRuntimeState?,
  animTimeProvider: () -> Float,
  engineRpm: Float,
) {
  val cx = size.width / 2f
  val cy = size.height / 2f
  val r = (size.minDimension * 0.38f).coerceAtLeast(8f)
  val energized = runtimeState?.isEnergized == true

  when (component.type) {
    ComponentType.STATOR_COIL -> {
      val isFullWave = component.statorType == com.example.model.StatorType.FOUR_WIRE_FULL_WAVE ||
        component.statorType == com.example.model.StatorType.FIVE_WIRE_FULL_WAVE
      val isFiveWire = component.statorType == com.example.model.StatorType.FIVE_WIRE_HALF_WAVE ||
        component.statorType == com.example.model.StatorType.FIVE_WIRE_FULL_WAVE
      val ringCol = when {
        runtimeState?.isFaulted == true -> FaultCrimson
        energized && isFullWave -> GroundEmerald
        energized -> VoltCyan
        else -> VoltCyan.copy(alpha = 0.4f)
      }
      drawCircle(color = ringCol, radius = r, center = Offset(cx, cy), style = Stroke(2.2f))
      if (isFullWave) {
        drawCircle(color = SparkAmber.copy(alpha = if (energized) 0.7f else 0.35f), radius = r * 1.16f, center = Offset(cx, cy), style = Stroke(1.4f))
      }
      val poleCount = if (isFiveWire) 5 else 4
      val angle = if (engineRpm > 0f) (animTimeProvider() * (engineRpm / 60f) * 0.45f) % (2f * PI.toFloat()) else 0f
      for (i in 0 until poleCount) {
        val a = angle + i * (2f * PI.toFloat() / poleCount)
        drawLine(
          color = if (energized) SparkAmberGlow else Color(0xFF475569),
          start = Offset(cx, cy),
          end = Offset(cx + cos(a) * r * 0.85f, cy + sin(a) * r * 0.85f),
          strokeWidth = 2.8f,
          cap = StrokeCap.Round,
        )
      }
      drawCircle(color = BlueprintSurface, radius = r * 0.25f, center = Offset(cx, cy))
    }

    ComponentType.REGULATOR_RECTIFIER -> {
      for (i in -2..2) {
        val x = cx + i * (r * 0.45f)
        drawLine(color = Color(0xFF64748B), start = Offset(x, cy - r), end = Offset(x, cy + r), strokeWidth = 2.5f)
      }
      drawRect(
        color = if (runtimeState?.isFaulted == true) FaultCrimson else if (energized) GroundEmerald else BlueprintBorder,
        topLeft = Offset(cx - r * 0.7f, cy - r * 0.5f),
        size = Size(r * 1.4f, r),
        style = Stroke(2f),
      )
    }

    ComponentType.BATTERY_12V -> {
      val bw = r * 1.8f
      val bh = r * 1.3f
      drawRect(color = Color(0xFF1E293B), topLeft = Offset(cx - bw / 2f, cy - bh / 2f), size = Size(bw, bh))
      drawRect(
        color = if (runtimeState?.isFaulted == true) FaultCrimson else GroundEmerald,
        topLeft = Offset(cx - bw / 2f, cy - bh / 2f),
        size = Size(bw, bh),
        style = Stroke(2f),
      )
      val pct = (component.batteryChargePct / 100f).coerceIn(0.1f, 1f)
      drawRect(
        color = if (runtimeState?.isFaulted == true) FaultCrimson else GroundEmerald.copy(alpha = 0.6f),
        topLeft = Offset(cx - bw / 2f + 3f, cy - bh / 2f + 3f),
        size = Size((bw - 6f) * pct, bh - 6f),
      )
    }

    ComponentType.MAIN_FUSE -> {
      val color = if (component.fuseBlown) FaultCrimson else if (energized) SparkAmberGlow else TextSecondary
      drawCircle(color = color, radius = 4f, center = Offset(cx - r * 0.9f, cy))
      drawCircle(color = color, radius = 4f, center = Offset(cx + r * 0.9f, cy))
      if (!component.fuseBlown) {
        val path = Path().apply {
          moveTo(cx - r * 0.9f, cy)
          cubicTo(cx - r * 0.3f, cy - r * 0.7f, cx + r * 0.3f, cy + r * 0.7f, cx + r * 0.9f, cy)
        }
        drawPath(path, color = color, style = Stroke(2.5f))
      } else {
        drawLine(color = FaultCrimson, start = Offset(cx - r * 0.9f, cy), end = Offset(cx - r * 0.25f, cy - r * 0.4f), strokeWidth = 2.5f)
        drawLine(color = FaultCrimson, start = Offset(cx + r * 0.25f, cy + r * 0.4f), end = Offset(cx + r * 0.9f, cy), strokeWidth = 2.5f)
      }
    }

    ComponentType.RELAY_4PIN -> {
      val active = runtimeState?.relayEnergized == true
      // Coil box on left
      drawRoundRect(
        color = if (active) SparkAmber.copy(alpha = 0.25f) else Color(0xFF1E293B),
        topLeft = Offset(cx - r * 1.15f, cy - r * 0.65f),
        size = Size(r * 0.85f, r * 1.3f),
        cornerRadius = CornerRadius(4f, 4f),
      )
      drawRoundRect(
        color = if (active) SparkAmberGlow else Color(0xFF64748B),
        topLeft = Offset(cx - r * 1.15f, cy - r * 0.65f),
        size = Size(r * 0.85f, r * 1.3f),
        cornerRadius = CornerRadius(4f, 4f),
        style = Stroke(1.8f),
      )
      // Coil diagonal slash
      drawLine(
        color = if (active) SparkAmberGlow else Color(0xFF64748B),
        start = Offset(cx - r * 1.15f, cy + r * 0.65f),
        end = Offset(cx - r * 0.3f, cy - r * 0.65f),
        strokeWidth = 1.8f,
      )
      // Switch contact 30 -> 87 on right
      val contactCol = if (active) GroundEmerald else TextSecondary
      drawCircle(color = contactCol, radius = 3.8f, center = Offset(cx + r * 0.1f, cy + r * 0.25f))
      drawCircle(color = contactCol, radius = 3.8f, center = Offset(cx + r * 1.1f, cy))
      drawLine(
        color = contactCol,
        start = Offset(cx + r * 0.1f, cy + r * 0.25f),
        end = Offset(cx + r * 1.05f, if (active) cy else cy - r * 0.55f),
        strokeWidth = 2.8f,
        cap = StrokeCap.Round,
      )
    }

    ComponentType.RELAY_5PIN -> {
      val active = runtimeState?.relayEnergized == true
      // Coil box on left
      drawRoundRect(
        color = if (active) SparkAmber.copy(alpha = 0.25f) else Color(0xFF1E293B),
        topLeft = Offset(cx - r * 1.2f, cy - r * 0.65f),
        size = Size(r * 0.8f, r * 1.3f),
        cornerRadius = CornerRadius(4f, 4f),
      )
      drawRoundRect(
        color = if (active) SparkAmberGlow else Color(0xFF64748B),
        topLeft = Offset(cx - r * 1.2f, cy - r * 0.65f),
        size = Size(r * 0.8f, r * 1.3f),
        cornerRadius = CornerRadius(4f, 4f),
        style = Stroke(1.8f),
      )
      drawLine(
        color = if (active) SparkAmberGlow else Color(0xFF64748B),
        start = Offset(cx - r * 1.2f, cy + r * 0.65f),
        end = Offset(cx - r * 0.4f, cy - r * 0.65f),
        strokeWidth = 1.8f,
      )
      // SPDT changeover contact: COM 30 -> NC 87a (top) or NO 87 (bottom)
      val comPos = Offset(cx + r * 0.05f, cy)
      val ncPos = Offset(cx + r * 1.05f, cy - r * 0.5f)
      val noPos = Offset(cx + r * 1.05f, cy + r * 0.5f)
      drawCircle(color = VoltCyan, radius = 3.6f, center = comPos)
      drawCircle(color = if (!active) SparkAmberGlow else TextSecondary, radius = 3.6f, center = ncPos)
      drawCircle(color = if (active) GroundEmerald else TextSecondary, radius = 3.6f, center = noPos)
      drawLine(
        color = if (active) GroundEmerald else SparkAmberGlow,
        start = comPos,
        end = if (active) noPos else ncPos,
        strokeWidth = 2.8f,
        cap = StrokeCap.Round,
      )
    }

    ComponentType.STARTER_RELAY -> {
      val active = runtimeState?.relayEnergized == true
      // Heavy cylindrical starter solenoid drum
      drawRoundRect(
        color = if (active) SparkAmber.copy(alpha = 0.25f) else Color(0xFF1E293B),
        topLeft = Offset(cx - r * 0.95f, cy - r * 0.65f),
        size = Size(r * 1.9f, r * 1.3f),
        cornerRadius = CornerRadius(10f, 10f),
      )
      drawRoundRect(
        color = if (active) GroundEmerald else Color(0xFF64748B),
        topLeft = Offset(cx - r * 0.95f, cy - r * 0.65f),
        size = Size(r * 1.9f, r * 1.3f),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(2.2f),
      )
      // Copper M6 studs and plunger contact bar
      val leftStud = Offset(cx - r * 0.45f, cy + r * 0.1f)
      val rightStud = Offset(cx + r * 0.45f, cy + r * 0.1f)
      drawCircle(color = SparkAmber, radius = 4.2f, center = leftStud)
      drawCircle(color = SparkAmber, radius = 4.2f, center = rightStud)
      val barY = if (active) cy + r * 0.1f else cy - r * 0.28f
      drawLine(
        color = if (active) GroundEmerald else TextSecondary,
        start = Offset(cx - r * 0.5f, barY),
        end = Offset(cx + r * 0.5f, barY),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round,
      )
    }

    ComponentType.PUSH_BUTTON -> {
      val pressed = component.buttonPressed
      val col = if (pressed) GroundEmerald else SparkAmber
      drawCircle(color = col, radius = 4f, center = Offset(cx - r * 0.85f, cy + r * 0.25f))
      drawCircle(color = col, radius = 4f, center = Offset(cx + r * 0.85f, cy + r * 0.25f))
      val bridgeY = if (pressed) cy + r * 0.2f else cy - r * 0.35f
      drawLine(color = col, start = Offset(cx - r * 0.8f, bridgeY), end = Offset(cx + r * 0.8f, bridgeY), strokeWidth = 3f, cap = StrokeCap.Round)
      drawLine(color = col, start = Offset(cx, bridgeY), end = Offset(cx, bridgeY - r * 0.55f), strokeWidth = 2.6f)
      drawLine(color = col, start = Offset(cx - r * 0.35f, bridgeY - r * 0.55f), end = Offset(cx + r * 0.35f, bridgeY - r * 0.55f), strokeWidth = 3f, cap = StrokeCap.Round)
    }

    ComponentType.HAZARD_SWITCH -> {
      val on = component.hazardOn
      val pulsing = runtimeState?.flasherOn == true
      val col = if (pulsing) BrakeRed else if (on) SparkAmberGlow else TextSecondary
      // Hazard warning triangle outline + L/R dual bridge
      val tri = Path().apply {
        moveTo(cx, cy - r * 0.82f)
        lineTo(cx + r * 0.85f, cy + r * 0.72f)
        lineTo(cx - r * 0.85f, cy + r * 0.72f)
        close()
      }
      if (on) {
        drawPath(tri, color = (if (pulsing) BrakeRed else SparkAmber).copy(alpha = 0.25f))
      }
      drawPath(tri, color = col, style = Stroke(2.2f))
      drawLine(color = col, start = Offset(cx, cy - r * 0.3f), end = Offset(cx, cy + r * 0.2f), strokeWidth = 2.5f, cap = StrokeCap.Round)
      drawCircle(color = col, radius = 2.2f, center = Offset(cx, cy + r * 0.45f))
    }

    ComponentType.TOGGLE_SWITCH, ComponentType.IGNITION_SWITCH, ComponentType.KILL_SWITCH,
    ComponentType.SIGNAL_SWITCH, ComponentType.HEADLIGHT_SWITCH, ComponentType.BRAKE_SWITCH -> {
      val closed = when (component.type) {
        ComponentType.TOGGLE_SWITCH -> component.switchClosed
        ComponentType.IGNITION_SWITCH -> component.keyState.name == "ON"
        ComponentType.KILL_SWITCH -> component.killSwitchRun
        ComponentType.BRAKE_SWITCH -> component.brakePressed
        ComponentType.SIGNAL_SWITCH -> component.signalSwitchState.name != "OFF"
        ComponentType.HEADLIGHT_SWITCH -> component.beamSwitchState.name != "OFF"
        else -> false
      }
      val col = if (closed) GroundEmerald else SparkAmber
      drawCircle(color = col, radius = 4f, center = Offset(cx - r * 0.8f, cy))
      drawCircle(color = col, radius = 4f, center = Offset(cx + r * 0.8f, cy))
      drawLine(
        color = col,
        start = Offset(cx - r * 0.8f, cy),
        end = Offset(cx + r * 0.7f, if (closed) cy else cy - r * 0.75f),
        strokeWidth = 3f,
        cap = StrokeCap.Round,
      )
    }

    ComponentType.IGNITION_COIL -> {
      val spark = runtimeState?.sparkActive == true
      for (i in 0..3) {
        val x = cx - r * 0.9f + i * (r * 0.38f)
        drawArc(
          color = if (spark) VoltCyan else Color(0xFF64748B),
          startAngle = 180f,
          sweepAngle = 180f,
          useCenter = false,
          topLeft = Offset(x, cy - r * 0.4f),
          size = Size(r * 0.38f, r * 0.8f),
          style = Stroke(2.4f),
        )
      }
      val gx = cx + r * 0.85f
      drawLine(color = Color(0xFF94A3B8), start = Offset(gx, cy - r * 0.9f), end = Offset(gx, cy - 4f), strokeWidth = 3f)
      drawLine(color = Color(0xFF94A3B8), start = Offset(gx, cy + r * 0.9f), end = Offset(gx, cy + 5f), strokeWidth = 3f)
      if (spark) {
        val flicker = ((animTimeProvider() * 40f).toInt() % 3) - 1
        val sparkCol = Color(0xFFE0F2FE)
        val p0 = Offset(gx, cy - 4f)
        val p1 = Offset(gx + 3f * flicker, cy)
        val p2 = Offset(gx - 2f * flicker, cy + 2f)
        val p3 = Offset(gx, cy + 5f)
        drawLine(color = sparkCol, start = p0, end = p1, strokeWidth = 3.2f, cap = StrokeCap.Round)
        drawLine(color = sparkCol, start = p1, end = p2, strokeWidth = 3.2f, cap = StrokeCap.Round)
        drawLine(color = sparkCol, start = p2, end = p3, strokeWidth = 3.2f, cap = StrokeCap.Round)
        drawCircle(color = VoltCyan.copy(alpha = 0.45f), radius = r * 0.65f, center = Offset(gx, cy))
      }
    }

    ComponentType.CDI_UNIT -> {
      val active = runtimeState?.sparkActive == true
      drawRoundRect(
        color = if (active) CdiViolet.copy(alpha = 0.25f) else Color(0xFF1E293B),
        topLeft = Offset(cx - r * 1.1f, cy - r * 0.75f),
        size = Size(r * 2.2f, r * 1.5f),
        cornerRadius = CornerRadius(6f, 6f),
      )
      drawRoundRect(
        color = if (active) CdiViolet else if (energized) VoltCyan else Color(0xFF475569),
        topLeft = Offset(cx - r * 1.1f, cy - r * 0.75f),
        size = Size(r * 2.2f, r * 1.5f),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(2f),
      )
      val bolt = Path().apply {
        moveTo(cx + 3f, cy - r * 0.45f)
        lineTo(cx - 6f, cy + 1f)
        lineTo(cx + 1f, cy + 1f)
        lineTo(cx - 3f, cy + r * 0.45f)
        lineTo(cx + 7f, cy - 1f)
        lineTo(cx, cy - 1f)
        close()
      }
      drawPath(bolt, color = if (active) SparkAmberGlow else Color(0xFF64748B))
    }

    ComponentType.HEADLIGHT -> {
      val intensity = runtimeState?.lightIntensity ?: 0f
      val isLed = component.lightTech == LightTechnology.LED
      val beamColor = if (runtimeState?.highBeamActive == true) HighBeamBlue else if (isLed && intensity > 0.05f) Color(0xFFF8FAFC) else SparkAmberGlow
      if (intensity > 0.05f) {
        drawCircle(color = beamColor.copy(alpha = intensity * 0.55f), radius = r * 1.3f, center = Offset(cx, cy))
      }
      drawCircle(
        color = if (intensity > 0.05f) beamColor else Color(0xFF334155),
        radius = r * 0.85f,
        center = Offset(cx, cy),
      )
      drawCircle(color = TextPrimary.copy(alpha = 0.5f), radius = r * 0.85f, center = Offset(cx, cy), style = Stroke(2f))
      if (isLed) {
        val dotCol = if (intensity > 0.05f) BlueprintSurface else VoltCyan.copy(alpha = 0.7f)
        drawCircle(color = dotCol, radius = 2.5f, center = Offset(cx - r * 0.28f, cy - r * 0.18f))
        drawCircle(color = dotCol, radius = 2.5f, center = Offset(cx + r * 0.28f, cy - r * 0.18f))
        drawCircle(color = dotCol, radius = 2.5f, center = Offset(cx, cy + r * 0.24f))
      }
    }

    ComponentType.AUX_LIGHT -> {
      val loOn = runtimeState?.lowBeamActive == true
      val hiOn = runtimeState?.highBeamActive == true
      val isLed = component.lightTech == LightTechnology.LED
      val loPod = Offset(cx - r * 0.55f, cy)
      val hiPod = Offset(cx + r * 0.55f, cy)
      val podR = r * 0.56f
      if (loOn) {
        drawCircle(color = SparkAmberGlow.copy(alpha = 0.55f), radius = r * 0.95f, center = loPod)
      }
      if (hiOn) {
        drawCircle(color = HighBeamBlue.copy(alpha = 0.65f), radius = r * 1.0f, center = hiPod)
      }
      drawCircle(color = if (loOn) SparkAmberGlow else Color(0xFF334155), radius = podR, center = loPod)
      drawCircle(color = TextPrimary.copy(alpha = 0.55f), radius = podR, center = loPod, style = Stroke(1.8f))
      drawCircle(color = if (hiOn) HighBeamBlue else Color(0xFF334155), radius = podR, center = hiPod)
      drawCircle(color = TextPrimary.copy(alpha = 0.55f), radius = podR, center = hiPod, style = Stroke(1.8f))
      if (isLed) {
        drawCircle(color = Color.White.copy(alpha = if (loOn) 0.9f else 0.35f), radius = 2.3f, center = loPod)
        drawCircle(color = Color.White.copy(alpha = if (hiOn) 0.9f else 0.35f), radius = 2.3f, center = hiPod)
      }
    }

    ComponentType.TAILLIGHT -> {
      val intensity = runtimeState?.lightIntensity ?: 0f
      val isLed = component.lightTech == LightTechnology.LED
      if (intensity > 0.05f) {
        drawCircle(color = BrakeRed.copy(alpha = intensity * 0.65f), radius = r * 1.35f, center = Offset(cx, cy))
      }
      drawRoundRect(
        color = if (intensity > 0.05f) BrakeRed else Color(0xFF450A0A),
        topLeft = Offset(cx - r, cy - r * 0.65f),
        size = Size(r * 2f, r * 1.3f),
        cornerRadius = CornerRadius(8f, 8f),
      )
      if (isLed) {
        for (i in -1..1) {
          drawCircle(
            color = if (intensity > 0.05f) Color(0xFFFCA5A5) else BrakeRed.copy(alpha = 0.65f),
            radius = 2.4f,
            center = Offset(cx + i * r * 0.45f, cy),
          )
        }
      }
    }

    ComponentType.TURN_SIGNAL_L, ComponentType.TURN_SIGNAL_R -> {
      val on = runtimeState?.flasherOn == true
      val isLed = component.lightTech == LightTechnology.LED
      if (on) {
        drawCircle(color = SparkAmber.copy(alpha = 0.6f), radius = r * 1.3f, center = Offset(cx, cy))
      }
      drawCircle(
        color = if (on) SparkAmberGlow else Color(0xFF422800),
        radius = r * 0.78f,
        center = Offset(cx, cy),
      )
      drawCircle(color = SparkAmber.copy(alpha = 0.7f), radius = r * 0.78f, center = Offset(cx, cy), style = Stroke(2f))
      if (isLed) {
        drawCircle(
          color = if (on) Color.White else SparkAmber.copy(alpha = 0.6f),
          radius = 2.6f,
          center = Offset(cx, cy),
        )
      }
    }

    ComponentType.FLASHER_RELAY -> {
      val on = runtimeState?.flasherOn == true
      drawRect(
        color = if (on) SparkAmber.copy(alpha = 0.35f) else Color(0xFF1E293B),
        topLeft = Offset(cx - r * 0.8f, cy - r * 0.7f),
        size = Size(r * 1.6f, r * 1.4f),
      )
      drawRect(
        color = if (on) SparkAmberGlow else Color(0xFF64748B),
        topLeft = Offset(cx - r * 0.8f, cy - r * 0.7f),
        size = Size(r * 1.6f, r * 1.4f),
        style = Stroke(2f),
      )
    }

    ComponentType.STARTER_MOTOR, ComponentType.STARTER_SYSTEM -> {
      drawCircle(color = if (energized) SparkAmberGlow else Color(0xFF475569), radius = r * 0.85f, center = Offset(cx, cy), style = Stroke(2.5f))
      val angle = if (energized) (animTimeProvider() * 14f) % (2f * PI.toFloat()) else 0.4f
      drawLine(
        color = if (energized) SparkAmberGlow else TextSecondary,
        start = Offset(cx - cos(angle) * r * 0.55f, cy - sin(angle) * r * 0.55f),
        end = Offset(cx + cos(angle) * r * 0.55f, cy + sin(angle) * r * 0.55f),
        strokeWidth = 2.5f,
      )
    }

    ComponentType.HORN -> {
      val honk = energized
      drawCircle(color = if (honk) SparkAmberGlow else Color(0xFF475569), radius = r * 0.65f, center = Offset(cx - r * 0.25f, cy), style = Stroke(2.4f))
      if (honk) {
        drawArc(color = SparkAmberGlow, startAngle = -45f, sweepAngle = 90f, useCenter = false, topLeft = Offset(cx + r * 0.2f, cy - r * 0.6f), size = Size(r * 0.7f, r * 1.2f), style = Stroke(2.4f))
        drawArc(color = VoltCyan, startAngle = -45f, sweepAngle = 90f, useCenter = false, topLeft = Offset(cx + r * 0.4f, cy - r * 0.9f), size = Size(r, r * 1.8f), style = Stroke(2f))
      }
    }

    ComponentType.DUAL_HORN -> {
      val honk = energized
      val hornCol = if (honk) SparkAmberGlow else Color(0xFF475569)
      drawCircle(color = hornCol, radius = r * 0.45f, center = Offset(cx - r * 0.35f, cy - r * 0.45f), style = Stroke(2.2f))
      drawCircle(color = hornCol, radius = r * 0.45f, center = Offset(cx - r * 0.35f, cy + r * 0.45f), style = Stroke(2.2f))
      if (honk) {
        drawArc(color = SparkAmberGlow, startAngle = -45f, sweepAngle = 90f, useCenter = false, topLeft = Offset(cx + r * 0.1f, cy - r * 0.85f), size = Size(r * 0.7f, r * 1.7f), style = Stroke(2.5f))
        drawArc(color = VoltCyan, startAngle = -45f, sweepAngle = 90f, useCenter = false, topLeft = Offset(cx + r * 0.35f, cy - r * 1.05f), size = Size(r * 0.9f, r * 2.1f), style = Stroke(2f))
      }
    }

    ComponentType.GROUND_BUS -> {
      drawLine(color = GroundEmerald, start = Offset(cx, cy - r * 0.8f), end = Offset(cx, cy - r * 0.1f), strokeWidth = 2.5f)
      drawLine(color = GroundEmerald, start = Offset(cx - r * 0.9f, cy - r * 0.1f), end = Offset(cx + r * 0.9f, cy - r * 0.1f), strokeWidth = 2.8f)
      drawLine(color = GroundEmerald, start = Offset(cx - r * 0.55f, cy + r * 0.3f), end = Offset(cx + r * 0.55f, cy + r * 0.3f), strokeWidth = 2.5f)
      drawLine(color = GroundEmerald, start = Offset(cx - r * 0.25f, cy + r * 0.7f), end = Offset(cx + r * 0.25f, cy + r * 0.7f), strokeWidth = 2.2f)
    }

    ComponentType.JUNCTION_NODE -> {
      drawLine(color = if (energized) SparkAmberGlow else TextSecondary, start = Offset(cx - r, cy), end = Offset(cx + r, cy), strokeWidth = 2.4f)
      drawLine(color = if (energized) SparkAmberGlow else TextSecondary, start = Offset(cx, cy - r), end = Offset(cx, cy + r), strokeWidth = 2.4f)
      drawCircle(color = if (energized) SparkAmber else VoltCyan, radius = 5.5f, center = Offset(cx, cy))
    }

    ComponentType.NE555_DELAY_OFF,
    ComponentType.NE555_DELAY_ON,
    ComponentType.MONOSTABLE_TIMER -> {
      val outActive = runtimeState?.relayEnergized == true
      val bodyW = r * 2.15f
      val bodyH = r * 1.45f
      // DIP-8 IC pins on top and bottom edges of chip body
      val pinCol = if (energized) VoltCyan else Color(0xFF64748B)
      for (i in 0..3) {
        val px = cx - bodyW * 0.36f + i * (bodyW * 0.24f)
        drawLine(color = pinCol, start = Offset(px, cy - bodyH * 0.72f), end = Offset(px, cy + bodyH * 0.72f), strokeWidth = 2.2f)
      }
      drawRoundRect(
        color = if (outActive) GroundEmerald.copy(alpha = 0.22f) else Color(0xFF0F172A),
        topLeft = Offset(cx - bodyW / 2f, cy - bodyH / 2f),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(5f, 5f),
      )
      drawRoundRect(
        color = if (outActive) GroundEmerald else if (energized) SparkAmberGlow else Color(0xFF475569),
        topLeft = Offset(cx - bodyW / 2f, cy - bodyH / 2f),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(2f),
      )
      // IC Pin-1 notch
      drawCircle(color = pinCol, radius = 2.6f, center = Offset(cx - bodyW * 0.36f, cy - bodyH * 0.28f))
      if (component.type == ComponentType.MONOSTABLE_TIMER) {
        // Subtle one-shot step pulse indicator on top-right corner of module
        val px0 = cx + bodyW * 0.14f
        val pyBase = cy - bodyH * 0.22f
        val pulsePath = Path().apply {
          moveTo(px0, pyBase)
          lineTo(px0 + 4f, pyBase)
          lineTo(px0 + 4f, pyBase - 7f)
          lineTo(px0 + 13f, pyBase - 7f)
          lineTo(px0 + 13f, pyBase)
          lineTo(px0 + 17f, pyBase)
        }
        drawPath(pulsePath, color = if (outActive) GroundEmerald else VoltCyan.copy(alpha = 0.8f), style = Stroke(1.8f))
      }
    }

    ComponentType.TRANSMISSION_GEARBOX -> {
      val drumR = r * 0.92f
      // Gear teeth ring
      for (i in 0 until 8) {
        val a = i * (PI.toFloat() / 4f)
        drawLine(
          color = if (energized) SparkAmber else Color(0xFF475569),
          start = Offset(cx + cos(a) * drumR * 0.75f, cy + sin(a) * drumR * 0.75f),
          end = Offset(cx + cos(a) * drumR * 1.05f, cy + sin(a) * drumR * 1.05f),
          strokeWidth = 4f,
          cap = StrokeCap.Round,
        )
      }
      drawCircle(color = Color(0xFF0F172A), radius = drumR * 0.85f, center = Offset(cx, cy))
      drawCircle(
        color = if (component.currentGear == 0) GroundEmerald else if (energized) SparkAmberGlow else Color(0xFF64748B),
        radius = drumR * 0.85f,
        center = Offset(cx, cy),
        style = Stroke(2.2f),
      )
    }

    ComponentType.GEAR_INDICATOR -> {
      val powered = energized
      val bzW = r * 1.75f
      val bzH = r * 1.75f
      drawRoundRect(
        color = Color(0xFF020617),
        topLeft = Offset(cx - bzW / 2f, cy - bzH / 2f),
        size = Size(bzW, bzH),
        cornerRadius = CornerRadius(8f, 8f),
      )
      drawRoundRect(
        color = if (powered) VoltCyan else Color(0xFF334155),
        topLeft = Offset(cx - bzW / 2f, cy - bzH / 2f),
        size = Size(bzW, bzH),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(2.2f),
      )
    }

    ComponentType.GEAR_UP_DOWN_SWITCH -> {
      // Drawn via interactive UP/DN overlay buttons inside Box
      drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = Offset(cx - r * 1.05f, cy - r * 0.85f),
        size = Size(r * 2.1f, r * 1.7f),
        cornerRadius = CornerRadius(6f, 6f),
      )
    }

    ComponentType.VOLTMETER -> {
      val bezelW = size.width * 0.92f
      val bezelH = size.height * 0.90f
      drawRoundRect(
        color = Color(0xFF020617),
        topLeft = Offset(cx - bezelW / 2f, cy - bezelH / 2f),
        size = Size(bezelW, bezelH),
        cornerRadius = CornerRadius(8f, 8f),
      )
      drawRoundRect(
        color = if (runtimeState?.isFaulted == true) FaultCrimson else if (energized) VoltCyan else Color(0xFF334155),
        topLeft = Offset(cx - bezelW / 2f, cy - bezelH / 2f),
        size = Size(bezelW, bezelH),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(2f),
      )
    }

    ComponentType.VOLT_AMMETER -> {
      val bezelW = size.width * 0.94f
      val bezelH = size.height * 0.92f
      drawRoundRect(
        color = Color(0xFF020617),
        topLeft = Offset(cx - bezelW / 2f, cy - bezelH / 2f),
        size = Size(bezelW, bezelH),
        cornerRadius = CornerRadius(8f, 8f),
      )
      drawRoundRect(
        color = if (runtimeState?.isFaulted == true) FaultCrimson else if (energized) SparkAmberGlow else Color(0xFF334155),
        topLeft = Offset(cx - bezelW / 2f, cy - bezelH / 2f),
        size = Size(bezelW, bezelH),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(2f),
      )
      // Horizontal divider between V and A displays
      drawLine(
        color = Color(0xFF1E293B),
        start = Offset(cx - bezelW * 0.42f, cy),
        end = Offset(cx + bezelW * 0.42f, cy),
        strokeWidth = 1.2f,
      )
    }

    ComponentType.MULTIMETER -> {
      val bezelW = size.width * 0.96f
      val bezelH = size.height * 0.94f
      drawRoundRect(
        color = Color(0xFF020617),
        topLeft = Offset(cx - bezelW / 2f, cy - bezelH / 2f),
        size = Size(bezelW, bezelH),
        cornerRadius = CornerRadius(8f, 8f),
      )
      drawRoundRect(
        color = when {
          runtimeState?.isFaulted == true -> FaultCrimson
          runtimeState?.continuityBeep == true -> GroundEmerald
          energized -> SparkAmberGlow
          else -> Color(0xFF475569)
        },
        topLeft = Offset(cx - bezelW / 2f, cy - bezelH / 2f),
        size = Size(bezelW, bezelH),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(2.2f),
      )
      // Subtle rotary dial indicator behind bottom-right corner of LCD
      val dialCenter = Offset(cx + bezelW * 0.34f, cy + bezelH * 0.24f)
      val dialR = (size.minDimension * 0.14f).coerceAtLeast(5f)
      drawCircle(color = Color(0xFF1E293B), radius = dialR, center = dialCenter)
      drawCircle(color = SparkAmber.copy(alpha = 0.55f), radius = dialR, center = dialCenter, style = Stroke(1.2f))
      val angle = -2.2f + component.multimeterMode.ordinal * 0.72f
      drawLine(
        color = SparkAmberGlow,
        start = dialCenter,
        end = Offset(dialCenter.x + cos(angle) * dialR * 0.85f, dialCenter.y + sin(angle) * dialR * 0.85f),
        strokeWidth = 1.8f,
        cap = StrokeCap.Round,
      )
    }

    ComponentType.TACHOMETER -> {
      val dialR = (size.minDimension * 0.45f).coerceAtLeast(10f)
      val rpm = runtimeState?.tachRpm ?: 0f
      val rpmFrac = (rpm / 12000f).coerceIn(0f, 1f)
      val redline = runtimeState?.isFaulted == true
      // Dial bezel
      drawCircle(color = Color(0xFF020617), radius = dialR, center = Offset(cx, cy))
      drawCircle(
        color = when {
          redline -> FaultCrimson
          energized -> VoltCyan
          else -> Color(0xFF334155)
        },
        radius = dialR,
        center = Offset(cx, cy),
        style = Stroke(2.2f),
      )
      // Normal range arc (135 deg -> +180 deg = 0..8k RPM) & Redline arc (+180..+270 = 8k..12k RPM)
      val arcRadius = dialR * 0.82f
      val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)
      val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
      drawArc(
        color = if (energized) VoltCyan.copy(alpha = 0.55f) else Color(0xFF334155),
        startAngle = 135f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(3.2f, cap = StrokeCap.Round),
      )
      drawArc(
        color = if (energized) FaultCrimson else FaultCrimson.copy(alpha = 0.4f),
        startAngle = 315f,
        sweepAngle = 90f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(3.2f, cap = StrokeCap.Round),
      )
      // Tick marks every 1k RPM (13 ticks from 0 to 12k)
      for (tIdx in 0..12) {
        val deg = 135f + tIdx * 22.5f
        val rad = deg * (PI.toFloat() / 180f)
        val innerR = dialR * if (tIdx % 2 == 0) 0.66f else 0.74f
        val outerR = dialR * 0.86f
        val tickCol = if (tIdx >= 8) FaultCrimson else if (energized) TextPrimary.copy(alpha = 0.75f) else TextSecondary.copy(alpha = 0.4f)
        drawLine(
          color = tickCol,
          start = Offset(cx + cos(rad) * innerR, cy + sin(rad) * innerR),
          end = Offset(cx + cos(rad) * outerR, cy + sin(rad) * outerR),
          strokeWidth = if (tIdx % 2 == 0) 1.8f else 1.1f,
        )
      }
      // Sweep needle
      val needleDeg = 135f + rpmFrac * 270f
      val needleRad = needleDeg * (PI.toFloat() / 180f)
      val needleColor = when {
        !energized -> Color(0xFF475569)
        redline -> FaultCrimson
        else -> SparkAmberGlow
      }
      drawLine(
        color = needleColor,
        start = Offset(cx, cy),
        end = Offset(cx + cos(needleRad) * dialR * 0.74f, cy + sin(needleRad) * dialR * 0.74f),
        strokeWidth = 2.6f,
        cap = StrokeCap.Round,
      )
      drawCircle(color = needleColor, radius = 3.5f, center = Offset(cx, cy))
    }

    ComponentType.DIODE -> {
      val revBlocked = runtimeState?.meterPrimaryText == "BLOCKED"
      val shorted = runtimeState?.isFaulted == true
      val col = when {
        shorted -> FaultCrimson
        revBlocked -> SparkAmber
        energized -> GroundEmerald
        else -> TextSecondary
      }
      val triHalfH = r * 0.72f
      val triLeftX = cx - r * 0.48f
      val triTipX = cx + r * 0.38f
      // Anode & Cathode leads
      drawLine(color = col, start = Offset(cx - r * 1.2f, cy), end = Offset(triLeftX, cy), strokeWidth = 2.5f)
      drawLine(color = col, start = Offset(triTipX, cy), end = Offset(cx + r * 1.2f, cy), strokeWidth = 2.5f)
      // Triangle symbol (A -> K)
      val tri = Path().apply {
        moveTo(triLeftX, cy - triHalfH)
        lineTo(triTipX, cy)
        lineTo(triLeftX, cy + triHalfH)
        close()
      }
      if (energized || revBlocked) {
        drawPath(tri, color = col.copy(alpha = 0.25f))
      }
      drawPath(tri, color = col, style = Stroke(2.4f))
      // Cathode barrier bar
      drawLine(
        color = if (revBlocked) FaultCrimson else col,
        start = Offset(triTipX, cy - triHalfH),
        end = Offset(triTipX, cy + triHalfH),
        strokeWidth = 3.6f,
        cap = StrokeCap.Round,
      )
    }
  }
}
