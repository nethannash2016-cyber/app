package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.ui.theme.BlueprintVoid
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
import kotlin.math.roundToInt

@Composable
fun ComponentNodeCard(
  component: PlacedComponent,
  runtimeState: ComponentRuntimeState?,
  pinStates: Map<String, PinRuntimeState>,
  isSelected: Boolean,
  isGroupSelected: Boolean = false,
  editorMode: EditorMode,
  animTimeProvider: () -> Float,
  engineRpm: Float,
  hoveredPinTarget: Pair<String, String>?,
  tapWireSourcePin: Pair<String, String>?,
  onSelect: () -> Unit,
  onToggleGroupMember: () -> Unit = {},
  onToggleAction: () -> Unit,
  onPushButtonPress: (Boolean) -> Unit,
  onGearShiftPress: (GearShiftPress) -> Unit = {},
  onMoveDrag: (dxDp: Float, dyDp: Float, end: Boolean) -> Unit,
  dragOffsetDpProvider: () -> Offset = { Offset.Zero },
  onTransformStart: () -> Unit = {},
  onResizeScale: (Float) -> Unit = {},
  onPinDragStart: (pinId: String, startWorldX: Float, startWorldY: Float) -> Unit,
  onPinDragDelta: (dxDp: Float, dyDp: Float) -> Unit,
  onPinDragEnd: () -> Unit,
  onPinTap: (pinId: String) -> Unit,
) {
  val density = LocalDensity.current
  val scale = component.effectiveScale()
  val textScale = scale.coerceIn(0.72f, 1.65f)
  val wDp = component.scaledWidthDp()
  val hDp = component.scaledHeightDp()
  val pins = ComponentPinCatalog.pinsFor(component)

  val borderColor = when {
    runtimeState?.isFaulted == true -> FaultCrimson
    isGroupSelected -> GroundEmerald
    isSelected -> SparkAmber
    component.groupId != null -> VoltCyan.copy(alpha = 0.85f)
    runtimeState?.sparkActive == true -> CdiViolet
    runtimeState?.relayEnergized == true -> GroundEmerald
    runtimeState?.isEnergized == true -> VoltCyan.copy(alpha = 0.7f)
    else -> BlueprintBorder
  }

  val cardBg = if (isSelected || isGroupSelected) BlueprintSurfaceElevated else BlueprintSurface

  val latestIsGroupSelected by rememberUpdatedState(isGroupSelected)
  val latestOnSelect by rememberUpdatedState(onSelect)
  val latestOnToggleGroupMember by rememberUpdatedState(onToggleGroupMember)
  val latestOnPushButtonPress by rememberUpdatedState(onPushButtonPress)
  val latestOnMoveDrag by rememberUpdatedState(onMoveDrag)
  val latestOnTransformStart by rememberUpdatedState(onTransformStart)
  val latestOnResizeScale by rememberUpdatedState(onResizeScale)
  val latestWDp by rememberUpdatedState(wDp)
  val latestHDp by rememberUpdatedState(hDp)

  val outerMoveGroupModifier = when (editorMode) {
    EditorMode.MOVE -> Modifier.pointerInput(component.id, editorMode) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        down.consume()
        var dragStarted = false
        val startPos = down.position
        var lastDxDp = 0f
        var lastDyDp = 0f
        while (true) {
          val event = awaitPointerEvent()
          val activePointers = event.changes.count { it.pressed }
          if (activePointers > 1) {
            if (dragStarted) {
              latestOnMoveDrag(lastDxDp, lastDyDp, true)
            }
            break
          }
          val change = event.changes.firstOrNull { it.id == down.id } ?: break
          if (!change.pressed) {
            change.consume()
            if (dragStarted) {
              val finalDxDp = (change.position.x - startPos.x) / density.density
              val finalDyDp = (change.position.y - startPos.y) / density.density
              latestOnMoveDrag(finalDxDp, finalDyDp, true)
            } else {
              latestOnSelect()
            }
            break
          }
          val totalDeltaPx = change.position - startPos
          change.consume()
          if (!dragStarted && totalDeltaPx.getDistance() >= 1.0f) {
            dragStarted = true
          }
          if (dragStarted) {
            lastDxDp = totalDeltaPx.x / density.density
            lastDyDp = totalDeltaPx.y / density.density
            latestOnMoveDrag(lastDxDp, lastDyDp, false)
          }
        }
      }
    }
    EditorMode.GROUP -> Modifier.pointerInput(component.id, editorMode) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        down.consume()
        var dragStarted = false
        val startPos = down.position
        var lastDxDp = 0f
        var lastDyDp = 0f
        while (true) {
          val event = awaitPointerEvent()
          val activePointers = event.changes.count { it.pressed }
          if (activePointers > 1) {
            if (dragStarted) {
              latestOnMoveDrag(lastDxDp, lastDyDp, true)
            }
            break
          }
          val change = event.changes.firstOrNull { it.id == down.id } ?: break
          if (!change.pressed) {
            change.consume()
            if (dragStarted) {
              val finalDxDp = (change.position.x - startPos.x) / density.density
              val finalDyDp = (change.position.y - startPos.y) / density.density
              latestOnMoveDrag(finalDxDp, finalDyDp, true)
            } else {
              latestOnToggleGroupMember()
            }
            break
          }
          val totalDeltaPx = change.position - startPos
          change.consume()
          if (!dragStarted && totalDeltaPx.getDistance() >= 2.5f) {
            dragStarted = true
            if (!latestIsGroupSelected) latestOnToggleGroupMember()
          }
          if (dragStarted) {
            lastDxDp = totalDeltaPx.x / density.density
            lastDyDp = totalDeltaPx.y / density.density
            latestOnMoveDrag(lastDxDp, lastDyDp, false)
          }
        }
      }
    }
    else -> Modifier
  }

  Box(
    modifier = Modifier
      .offset {
        IntOffset(
          with(density) { component.x.dp.toPx() }.roundToInt(),
          with(density) { component.y.dp.toPx() }.roundToInt(),
        )
      }
      .size(width = wDp.dp, height = hDp.dp)
      .then(outerMoveGroupModifier)
      .testTag("component_${component.id}")
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
          val dragDp = dragOffsetDpProvider()
          translationX = dragDp.x * density.density
          translationY = dragDp.y * density.density
        }
    ) {
    // Glowing light / spark aura behind card
    val lightGlow = runtimeState?.lightIntensity ?: 0f
    if (lightGlow > 0.05f || runtimeState?.sparkActive == true) {
      val glowColor = when {
        component.type == ComponentType.HEADLIGHT && runtimeState?.highBeamActive == true -> HighBeamBlue
        component.type == ComponentType.HEADLIGHT -> SparkAmberGlow
        component.type == ComponentType.AUX_LIGHT && runtimeState?.highBeamActive == true -> HighBeamBlue
        component.type == ComponentType.AUX_LIGHT -> SparkAmberGlow
        component.type == ComponentType.HIGH_BEAM_INDICATOR -> HighBeamBlue
        component.type == ComponentType.SIGNAL_INDICATOR_L ||
          component.type == ComponentType.SIGNAL_INDICATOR_R ||
          component.type == ComponentType.SIGNAL_INDICATOR -> GroundEmerald
        component.type == ComponentType.DASHBOARD_LIGHT -> if (component.lightTech == LightTechnology.LED) VoltCyan else SparkAmberGlow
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
      editorMode == EditorMode.MOVE || editorMode == EditorMode.GROUP -> Modifier
      component.type == ComponentType.PUSH_BUTTON -> Modifier.pointerInput(component.id, component.buttonLatching, editorMode) {
        detectTapGestures(
          onPress = {
            latestOnSelect()
            latestOnPushButtonPress(true)
            tryAwaitRelease()
            latestOnPushButtonPress(false)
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

    val isTerminalStrip = component.type == ComponentType.TERMINAL_BLOCK
    val outerPadDp = if (isTerminalStrip) {
      (5f * scale.coerceIn(0.75f, 1.2f)).dp
    } else {
      (8f * scale.coerceIn(0.75f, 1.2f)).dp
    }
    val innerPadHDp = (8f * scale.coerceIn(0.75f, 1.3f)).dp
    val innerPadVDp = (6f * scale.coerceIn(0.75f, 1.3f)).dp

    if (isTerminalStrip) {
      // Slim Barrier Terminal Strip card (no default component title or footer word)
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(outerPadDp)
          .shadow(if (isSelected) 10.dp else 4.dp, RoundedCornerShape(7.dp))
          .clip(RoundedCornerShape(7.dp))
          .background(Color.Transparent)
          .border(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected || isGroupSelected || runtimeState?.isFaulted == true) borderColor else Color.Transparent,
            shape = RoundedCornerShape(7.dp),
          )
          .then(cardGesturesModifier)
          .padding(2.dp),
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          drawMotorcyclePartArtwork(
            type = component.type,
            component = component,
            runtimeState = runtimeState,
            animTime = animTimeProvider(),
            engineRpm = engineRpm,
          )
        }
        if (component.customMarking.isNotBlank()) {
          Box(
            modifier = Modifier
              .align(Alignment.Center)
              .clip(RoundedCornerShape(4.dp))
              .background(BlueprintVoid.copy(alpha = 0.86f))
              .border(0.8.dp, SparkAmber.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
              .padding(horizontal = 5.dp, vertical = 1.dp)
          ) {
            Text(
              text = component.customMarking,
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = (8.5f * textScale).sp,
              ),
              color = SparkAmberGlow,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Row(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(2.dp),
          horizontalArrangement = Arrangement.spacedBy(3.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (component.groupName != null || isGroupSelected) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(
                  if (isGroupSelected) GroundEmerald.copy(alpha = 0.24f) else VoltCyan.copy(alpha = 0.16f)
                )
                .border(
                  0.7.dp,
                  if (isGroupSelected) GroundEmerald else VoltCyan.copy(alpha = 0.65f),
                  RoundedCornerShape(4.dp),
                )
                .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
              Text(
                text = component.groupName?.take(8) ?: "SEL",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 7.sp,
                  fontWeight = FontWeight.Bold,
                ),
                color = if (isGroupSelected) GroundEmerald else VoltCyan,
                maxLines = 1,
              )
            }
          }
          Box(
            modifier = Modifier
              .size((6f * scale.coerceIn(0.8f, 1.3f)).dp)
              .clip(CircleShape)
              .background(
                when {
                  runtimeState?.isFaulted == true -> FaultCrimson
                  runtimeState?.isEnergized == true -> GroundEmerald
                  else -> Color(0xFF334155)
                }
              )
          )
        }
      }
    } else {
    // Card Body
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(outerPadDp)
        .shadow(if (isSelected) 10.dp else 4.dp, RoundedCornerShape(10.dp))
        .clip(RoundedCornerShape(10.dp))
        .background(cardBg)
        .border(if (isSelected) 2.dp else 1.2.dp, borderColor, RoundedCornerShape(10.dp))
        .then(cardGesturesModifier)
        .padding(horizontal = innerPadHDp, vertical = innerPadVDp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (component.customMarking.isNotBlank()) {
          Text(
            text = component.customMarking,
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.Bold,
              fontSize = (9f * textScale).sp,
            ),
            color = if (isSelected) SparkAmberGlow else SparkAmber,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
        } else {
          Spacer(modifier = Modifier.weight(1f))
        }
        if (component.groupName != null || isGroupSelected) {
          Box(
            modifier = Modifier
              .padding(end = 4.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(
                if (isGroupSelected) GroundEmerald.copy(alpha = 0.24f) else VoltCyan.copy(alpha = 0.16f)
              )
              .border(
                0.7.dp,
                if (isGroupSelected) GroundEmerald else VoltCyan.copy(alpha = 0.65f),
                RoundedCornerShape(4.dp),
              )
              .padding(horizontal = 4.dp, vertical = 1.dp)
          ) {
            Text(
              text = component.groupName?.take(8) ?: "SEL",
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
              ),
              color = if (isGroupSelected) GroundEmerald else VoltCyan,
              maxLines = 1,
            )
          }
        }
        Box(
          modifier = Modifier
            .size((7f * scale.coerceIn(0.8f, 1.4f)).dp)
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
          drawMotorcyclePartArtwork(
            type = component.type,
            component = component,
            runtimeState = runtimeState,
            animTime = animTimeProvider(),
            engineRpm = engineRpm,
          )
        }
        when (component.type) {
          ComponentType.CDI_UNIT -> {
            val active = runtimeState?.sparkActive == true
            Text(
              text = component.cdiMode.shortLabel,
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = (8f * textScale).sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
              ),
              color = if (active) SparkAmberGlow else VoltCyan,
              modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp),
            )
          }
          ComponentType.REGULATOR_RECTIFIER -> {
            val active = runtimeState?.isEnergized == true
            Text(
              text = component.regulatorType.shortLabel,
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = (8f * textScale).sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
              ),
              color = if (active) GroundEmerald else VoltCyan,
              modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp),
            )
          }
          ComponentType.NE555_DELAY_OFF,
          ComponentType.NE555_DELAY_ON,
          ComponentType.MONOSTABLE_TIMER -> {
            val outActive = runtimeState?.relayEnergized == true
            Text(
              text = "${"%.1f".format(component.timerDelaySec)}s",
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = (9f * textScale).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
              ),
              color = if (outActive) GroundEmerald else TextPrimary,
            )
          }
          ComponentType.TRANSMISSION_GEARBOX -> {
            val gearChar = if (component.currentGear == 0) "N" else component.currentGear.toString()
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = gearChar,
                style = MaterialTheme.typography.titleLarge.copy(
                  fontSize = (24f * textScale).sp,
                  fontWeight = FontWeight.ExtraBold,
                  fontFamily = FontFamily.Monospace,
                ),
                color = if (component.currentGear == 0) GroundEmerald else SparkAmberGlow,
              )
              Text(
                text = component.gearboxMaxMode.shortLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = (7f * textScale).sp),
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
                  fontSize = (28f * textScale).sp,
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
                style = MaterialTheme.typography.labelSmall.copy(fontSize = (7f * textScale).sp),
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
                    if (editorMode != EditorMode.MOVE && editorMode != EditorMode.GROUP) {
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
                    if (editorMode != EditorMode.MOVE && editorMode != EditorMode.GROUP) {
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

      // Live Telemetry / Status footer (never fallback to default part name)
      val footerText = runtimeState?.statusText
      if (!footerText.isNullOrBlank()) {
        Text(
          text = footerText,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = (9f * textScale).sp),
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
    }
    }

    val pinsInteractive = editorMode != EditorMode.MOVE && editorMode != EditorMode.GROUP

    // Terminal Pins mounted on card edges
    pins.forEach { pin ->
      val (pinWorldX, pinWorldY) = ComponentPinCatalog.pinOffset(component, pin.id)
      val localX = pinWorldX - component.x
      val localY = pinWorldY - component.y
      val pState = pinStates["${component.id}:${pin.id}"]
      val isHovered = hoveredPinTarget?.first == component.id && hoveredPinTarget.second == pin.id
      val isTapSelected = tapWireSourcePin?.first == component.id && tapWireSourcePin.second == pin.id

      PinTerminalHandle(
        componentId = component.id,
        pin = pin,
        localXDp = localX,
        localYDp = localY,
        scale = scale,
        interactive = pinsInteractive,
        isTerminalStrip = isTerminalStrip,
        signalKind = pState?.signalKind ?: SignalKind.NONE,
        isHovered = isHovered,
        isTapSelected = isTapSelected,
        onDragStart = { onPinDragStart(pin.id, pinWorldX, pinWorldY) },
        onDragDelta = onPinDragDelta,
        onDragEnd = onPinDragEnd,
        onTap = { onPinTap(pin.id) },
      )
    }

    // Direct on-canvas corner resize grip when selected in Move mode
    if (isSelected && editorMode == EditorMode.MOVE) {
      val handleSizeDp = 24f
      Box(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .size(handleSizeDp.dp)
          .clip(RoundedCornerShape(7.dp))
          .background(BlueprintSurfaceElevated)
          .border(1.5.dp, SparkAmber, RoundedCornerShape(7.dp))
          .testTag("resize_handle_${component.id}")
          .pointerInput(component.id, editorMode) {
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false)
              down.consume()
              latestOnTransformStart()
              val startW = latestWDp
              val startH = latestHDp
              val startPtrX = (startW - handleSizeDp) + down.position.x / density.density
              val startPtrY = (startH - handleSizeDp) + down.position.y / density.density
              val grabOffX = startW - startPtrX
              val grabOffY = startH - startPtrY
              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                  change.consume()
                  break
                }
                change.consume()
                val curW = latestWDp
                val curH = latestHDp
                val curPtrX = (curW - handleSizeDp) + change.position.x / density.density
                val curPtrY = (curH - handleSizeDp) + change.position.y / density.density
                val baseW = (component.scaledWidthDp() / component.effectiveScale()).coerceAtLeast(1f)
                val baseH = (component.scaledHeightDp() / component.effectiveScale()).coerceAtLeast(1f)
                val targetW = curPtrX + grabOffX
                val targetH = curPtrY + grabOffY
                val newScale = (((targetW / baseW) + (targetH / baseH)) * 0.5f)
                  .coerceIn(0.6f, 2.0f)
                latestOnResizeScale(newScale)
              }
            }
          },
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
          drawLine(
            color = SparkAmberGlow,
            start = Offset(size.width, size.height * 0.30f),
            end = Offset(size.width * 0.30f, size.height),
            strokeWidth = 2.2f,
          )
          drawLine(
            color = SparkAmberGlow,
            start = Offset(size.width, size.height * 0.68f),
            end = Offset(size.width * 0.68f, size.height),
            strokeWidth = 2.2f,
          )
        }
      }
    }
    }
  }
}

@Composable
private fun PinTerminalHandle(
  componentId: String,
  pin: PinDefinition,
  localXDp: Float,
  localYDp: Float,
  scale: Float,
  interactive: Boolean,
  isTerminalStrip: Boolean = false,
  signalKind: SignalKind,
  isHovered: Boolean,
  isTapSelected: Boolean,
  onDragStart: () -> Unit,
  onDragDelta: (dxDp: Float, dyDp: Float) -> Unit,
  onDragEnd: () -> Unit,
  onTap: () -> Unit,
) {
  val density = LocalDensity.current
  val pinScale = scale.coerceIn(0.8f, 1.35f)
  val hitSize = 26f * pinScale
  val latestOnDragStart by rememberUpdatedState(onDragStart)
  val latestOnDragDelta by rememberUpdatedState(onDragDelta)
  val latestOnDragEnd by rememberUpdatedState(onDragEnd)
  val latestOnTap by rememberUpdatedState(onTap)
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

  val pinInputModifier = if (interactive) {
    Modifier
      .pointerInput(componentId, pin.id) {
        detectDragGestures(
          onDragStart = { latestOnDragStart() },
          onDrag = { change, dragAmount ->
            change.consume()
            latestOnDragDelta(dragAmount.x / density.density, dragAmount.y / density.density)
          },
          onDragEnd = { latestOnDragEnd() },
          onDragCancel = { latestOnDragEnd() },
        )
      }
      .clickable { latestOnTap() }
  } else {
    Modifier
  }

  Box(
    modifier = Modifier
      .offset(x = (localXDp - hitSize / 2f).dp, y = (localYDp - hitSize / 2f).dp)
      .size(hitSize.dp)
      .then(pinInputModifier),
    contentAlignment = Alignment.Center,
  ) {
    if (isHovered || isTapSelected) {
      Box(
        modifier = Modifier
          .size((20f * pinScale).dp)
          .clip(CircleShape)
          .background(SparkAmber.copy(alpha = 0.28f))
          .border(1.5.dp, SparkAmberGlow, CircleShape)
      )
    }
    Box(
      modifier = Modifier
        .size((11f * pinScale).dp)
        .clip(CircleShape)
        .background(BlueprintSurface)
        .border(2.2.dp, pinColor, CircleShape)
    )
  }

  val labelOffsetX = when (pin.side) {
    PinSide.LEFT -> if (isTerminalStrip) localXDp - 19f * pinScale else localXDp + 10f * pinScale
    PinSide.RIGHT -> if (isTerminalStrip) localXDp + 8f * pinScale else localXDp - 32f * pinScale
    PinSide.TOP, PinSide.BOTTOM -> localXDp - 13f * pinScale
  }
  val labelOffsetY = when (pin.side) {
    PinSide.TOP -> if (isTerminalStrip) localYDp - 16f * pinScale else localYDp + 8f * pinScale
    PinSide.BOTTOM -> if (isTerminalStrip) localYDp + 7f * pinScale else localYDp - 18f * pinScale
    PinSide.LEFT, PinSide.RIGHT -> localYDp - 6f * pinScale
  }
  if (pin.side == PinSide.TOP || pin.side == PinSide.BOTTOM) {
    Box(
      modifier = Modifier
        .offset(x = labelOffsetX.dp, y = labelOffsetY.dp)
        .width((26f * pinScale).dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = pin.label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = (8f * pinScale).sp),
        color = TextSecondary.copy(alpha = 0.85f),
        textAlign = TextAlign.Center,
        maxLines = 1,
      )
    }
  } else {
    Text(
      text = pin.label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = (8f * pinScale).sp),
      color = TextSecondary.copy(alpha = 0.85f),
      modifier = Modifier.offset(x = labelOffsetX.dp, y = labelOffsetY.dp),
      maxLines = 1,
    )
  }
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
