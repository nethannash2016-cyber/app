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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ComponentPinCatalog
import com.example.model.ComponentType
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
  animTimeSec: Float,
  engineRpm: Float,
  hoveredPinTarget: Pair<String, String>?,
  tapWireSourcePin: Pair<String, String>?,
  onSelect: () -> Unit,
  onToggleAction: () -> Unit,
  onPushButtonPress: (Boolean) -> Unit,
  onMoveDrag: (dxDp: Float, dyDp: Float, end: Boolean) -> Unit,
  onPinDragStart: (pinId: String, startWorldX: Float, startWorldY: Float) -> Unit,
  onPinDragDelta: (dxDp: Float, dyDp: Float) -> Unit,
  onPinDragEnd: () -> Unit,
  onPinTap: (pinId: String) -> Unit,
) {
  val density = LocalDensity.current
  val wDp = component.type.widthDp
  val hDp = component.type.heightDp
  val pins = ComponentPinCatalog.pinsFor(component.type)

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

      // Live Vector Symbol Canvas
      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .padding(vertical = 2.dp)
      ) {
        drawComponentSymbol(
          component = component,
          runtimeState = runtimeState,
          animTimeSec = animTimeSec,
          engineRpm = engineRpm,
        )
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
)

private fun DrawScope.drawComponentSymbol(
  component: PlacedComponent,
  runtimeState: ComponentRuntimeState?,
  animTimeSec: Float,
  engineRpm: Float,
) {
  val cx = size.width / 2f
  val cy = size.height / 2f
  val r = (size.minDimension * 0.38f).coerceAtLeast(8f)
  val energized = runtimeState?.isEnergized == true

  when (component.type) {
    ComponentType.STATOR_COIL -> {
      drawCircle(color = VoltCyan.copy(alpha = if (energized) 0.9f else 0.4f), radius = r, center = Offset(cx, cy), style = Stroke(2.2f))
      val angle = if (engineRpm > 0f) (animTimeSec * (engineRpm / 60f) * 0.45f) % (2f * PI.toFloat()) else 0f
      for (i in 0 until 4) {
        val a = angle + i * (PI.toFloat() / 2f)
        drawLine(
          color = if (energized) SparkAmberGlow else Color(0xFF475569),
          start = Offset(cx, cy),
          end = Offset(cx + cos(a) * r * 0.85f, cy + sin(a) * r * 0.85f),
          strokeWidth = 3f,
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
        val flicker = ((animTimeSec * 40f).toInt() % 3) - 1
        val sparkPath = Path().apply {
          moveTo(gx, cy - 4f)
          lineTo(gx + 3f * flicker, cy)
          lineTo(gx - 2f * flicker, cy + 2f)
          lineTo(gx, cy + 5f)
        }
        drawPath(sparkPath, color = Color(0xFFE0F2FE), style = Stroke(3.2f, cap = StrokeCap.Round))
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
      val beamColor = if (runtimeState?.highBeamActive == true) HighBeamBlue else SparkAmberGlow
      if (intensity > 0.05f) {
        drawCircle(color = beamColor.copy(alpha = intensity * 0.55f), radius = r * 1.3f, center = Offset(cx, cy))
      }
      drawCircle(
        color = if (intensity > 0.05f) beamColor else Color(0xFF334155),
        radius = r * 0.85f,
        center = Offset(cx, cy),
      )
      drawCircle(color = TextPrimary.copy(alpha = 0.5f), radius = r * 0.85f, center = Offset(cx, cy), style = Stroke(2f))
    }

    ComponentType.AUX_LIGHT -> {
      val loOn = runtimeState?.lowBeamActive == true
      val hiOn = runtimeState?.highBeamActive == true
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
    }

    ComponentType.TAILLIGHT -> {
      val intensity = runtimeState?.lightIntensity ?: 0f
      if (intensity > 0.05f) {
        drawCircle(color = BrakeRed.copy(alpha = intensity * 0.65f), radius = r * 1.35f, center = Offset(cx, cy))
      }
      drawRoundRect(
        color = if (intensity > 0.05f) BrakeRed else Color(0xFF450A0A),
        topLeft = Offset(cx - r, cy - r * 0.65f),
        size = Size(r * 2f, r * 1.3f),
        cornerRadius = CornerRadius(8f, 8f),
      )
    }

    ComponentType.TURN_SIGNAL_L, ComponentType.TURN_SIGNAL_R -> {
      val on = runtimeState?.flasherOn == true
      if (on) {
        drawCircle(color = SparkAmber.copy(alpha = 0.6f), radius = r * 1.3f, center = Offset(cx, cy))
      }
      drawCircle(
        color = if (on) SparkAmberGlow else Color(0xFF422800),
        radius = r * 0.78f,
        center = Offset(cx, cy),
      )
      drawCircle(color = SparkAmber.copy(alpha = 0.7f), radius = r * 0.78f, center = Offset(cx, cy), style = Stroke(2f))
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
      val angle = if (energized) (animTimeSec * 14f) % (2f * PI.toFloat()) else 0.4f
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
  }
}
