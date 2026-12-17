package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.model.BeamSwitchState
import com.example.model.ComponentType
import com.example.model.LightTechnology
import com.example.model.MultimeterMode
import com.example.model.PlacedComponent
import com.example.model.SignalSwitchState
import com.example.model.StatorType
import com.example.sim.ComponentRuntimeState
import com.example.ui.theme.BlueprintBorder
import com.example.ui.theme.BlueprintSurface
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
import kotlin.math.sin

@Composable
fun PartTrayPreviewIcon(
  type: ComponentType,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    drawMotorcyclePartArtwork(
      type = type,
      component = null,
      runtimeState = null,
      animTime = 0f,
      engineRpm = 0f,
      isPreview = true,
    )
  }
}

fun DrawScope.drawMotorcyclePartArtwork(
  type: ComponentType,
  component: PlacedComponent?,
  runtimeState: ComponentRuntimeState?,
  animTime: Float,
  engineRpm: Float,
  isPreview: Boolean = false,
) {
  if (size.width <= 1f || size.height <= 1f) return
  val cx = size.width / 2f
  val cy = size.height / 2f
  val r = (size.minDimension * 0.39f).coerceAtLeast(7f)
  val energized = runtimeState?.isEnergized == true
  val faulted = runtimeState?.isFaulted == true

  val verticalRot = component?.rotatedVertical == true && type != ComponentType.TERMINAL_BLOCK
  rotate(degrees = if (verticalRot) 90f else 0f, pivot = Offset(cx, cy)) {
  when (type) {
    ComponentType.BATTERY_12V -> {
      val bw = r * 1.95f
      val bh = r * 1.28f
      val left = cx - bw / 2f
      val top = cy - bh / 2f + r * 0.1f
      // Molded lead-acid terminal posts (+ red, - dark)
      drawRoundRect(
        color = FaultCrimson,
        topLeft = Offset(left + bw * 0.14f, top - r * 0.24f),
        size = Size(bw * 0.18f, r * 0.26f),
        cornerRadius = CornerRadius(2f, 2f),
      )
      drawRoundRect(
        color = Color(0xFF94A3B8),
        topLeft = Offset(left + bw * 0.68f, top - r * 0.24f),
        size = Size(bw * 0.18f, r * 0.26f),
        cornerRadius = CornerRadius(2f, 2f),
      )
      // Battery casing
      drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(left, top),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(5f, 5f),
      )
      // Top AGM lid cap strip
      drawRoundRect(
        color = Color(0xFF334155),
        topLeft = Offset(left, top),
        size = Size(bw, bh * 0.26f),
        cornerRadius = CornerRadius(4f, 4f),
      )
      // Charge fill bar inside body
      val pct = ((component?.batteryChargePct ?: 90f) / 100f).coerceIn(0.1f, 1f)
      val barColor = if (faulted) FaultCrimson else GroundEmerald.copy(alpha = 0.65f)
      drawRoundRect(
        color = barColor,
        topLeft = Offset(left + 4f, top + bh * 0.34f),
        size = Size((bw - 8f) * pct, bh * 0.56f),
        cornerRadius = CornerRadius(3f, 3f),
      )
      // Outer shell outline & vertical cell ribs
      drawRoundRect(
        color = if (faulted) FaultCrimson else GroundEmerald,
        topLeft = Offset(left, top),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(2f),
      )
      for (i in 1..2) {
        val rx = left + bw * (i / 3f)
        drawLine(
          color = Color(0xFF0F172A).copy(alpha = 0.65f),
          start = Offset(rx, top + bh * 0.28f),
          end = Offset(rx, top + bh - 2f),
          strokeWidth = 1.4f,
        )
      }
      // + and - embossing
      val pCx = left + bw * 0.23f
      val pCy = top + bh * 0.62f
      drawLine(Color.White, Offset(pCx - 3.5f, pCy), Offset(pCx + 3.5f, pCy), strokeWidth = 1.8f)
      drawLine(Color.White, Offset(pCx, pCy - 3.5f), Offset(pCx, pCy + 3.5f), strokeWidth = 1.8f)
      val mCx = left + bw * 0.77f
      drawLine(Color.White, Offset(mCx - 3.5f, pCy), Offset(mCx + 3.5f, pCy), strokeWidth = 1.8f)
    }

    ComponentType.MAIN_FUSE -> {
      val blown = component?.fuseBlown == true
      val col = if (blown) FaultCrimson else if (energized) SparkAmberGlow else SparkAmber
      val bodyW = r * 1.55f
      val bodyH = r * 0.88f
      val bodyLeft = cx - bodyW / 2f
      val bodyTop = cy - bodyH * 0.65f
      // Twin blade spades sticking down
      drawRoundRect(
        color = Color(0xFFCBD5E1),
        topLeft = Offset(cx - bodyW * 0.32f, bodyTop + bodyH - 1f),
        size = Size(bodyW * 0.18f, r * 0.56f),
        cornerRadius = CornerRadius(2f, 2f),
      )
      drawRoundRect(
        color = Color(0xFFCBD5E1),
        topLeft = Offset(cx + bodyW * 0.14f, bodyTop + bodyH - 1f),
        size = Size(bodyW * 0.18f, r * 0.56f),
        cornerRadius = CornerRadius(2f, 2f),
      )
      // Translucent ATO blade fuse plastic housing
      drawRoundRect(
        color = if (blown) FaultCrimson.copy(alpha = 0.28f) else col.copy(alpha = 0.24f),
        topLeft = Offset(bodyLeft, bodyTop),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(4f, 4f),
      )
      drawRoundRect(
        color = col,
        topLeft = Offset(bodyLeft, bodyTop),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(4f, 4f),
        style = Stroke(2f),
      )
      // Internal fuse link bridge
      if (!blown) {
        val link = Path().apply {
          moveTo(cx - bodyW * 0.24f, bodyTop + bodyH * 0.72f)
          cubicTo(
            cx - bodyW * 0.12f,
            bodyTop + bodyH * 0.22f,
            cx + bodyW * 0.12f,
            bodyTop + bodyH * 0.22f,
            cx + bodyW * 0.24f,
            bodyTop + bodyH * 0.72f,
          )
        }
        drawPath(link, color = col, style = Stroke(2.2f, cap = StrokeCap.Round))
      } else {
        drawLine(FaultCrimson, Offset(cx - bodyW * 0.24f, bodyTop + bodyH * 0.65f), Offset(cx - 2.5f, bodyTop + bodyH * 0.36f), strokeWidth = 2.2f)
        drawLine(FaultCrimson, Offset(cx + 2.5f, bodyTop + bodyH * 0.65f), Offset(cx + bodyW * 0.24f, bodyTop + bodyH * 0.36f), strokeWidth = 2.2f)
      }
    }

    ComponentType.STATOR_COIL -> {
      val stType = component?.statorType ?: StatorType.FOUR_WIRE_HALF_WAVE
      val isFullWave = stType == StatorType.FOUR_WIRE_FULL_WAVE || stType == StatorType.FIVE_WIRE_FULL_WAVE
      val isFiveWire = stType == StatorType.FIVE_WIRE_HALF_WAVE || stType == StatorType.FIVE_WIRE_FULL_WAVE
      val ringCol = when {
        faulted -> FaultCrimson
        energized && isFullWave -> GroundEmerald
        energized -> VoltCyan
        else -> VoltCyan.copy(alpha = 0.5f)
      }
      // Flywheel magnet outer shell
      drawCircle(color = Color(0xFF0F172A), radius = r * 1.05f, center = Offset(cx, cy))
      drawCircle(color = ringCol, radius = r * 1.05f, center = Offset(cx, cy), style = Stroke(2.2f))
      // Pickup coil block mounted at outer 2 o'clock edge
      drawRoundRect(
        color = Color(0xFF334155),
        topLeft = Offset(cx + r * 0.82f, cy - r * 0.55f),
        size = Size(r * 0.42f, r * 0.55f),
        cornerRadius = CornerRadius(3f, 3f),
      )
      drawRoundRect(
        color = if (energized) SparkAmberGlow else BlueprintBorder,
        topLeft = Offset(cx + r * 0.82f, cy - r * 0.55f),
        size = Size(r * 0.42f, r * 0.55f),
        cornerRadius = CornerRadius(3f, 3f),
        style = Stroke(1.4f),
      )
      // Copper stator poles (8 poles, with darker/wrapped exciter pole)
      val poleCount = if (isFiveWire) 8 else 6
      val angle = if (engineRpm > 0f) (animTime * (engineRpm / 60f) * 0.45f) % (2f * PI.toFloat()) else 0f
      for (i in 0 until poleCount) {
        val a = angle + i * (2f * PI.toFloat() / poleCount)
        val coilColor = when {
          i == 0 && !isFullWave -> FaultCrimson.copy(alpha = 0.85f) // epoxy-wrapped AC exciter bobbin
          energized -> Color(0xFFF59E0B)
          else -> Color(0xFFB45309)
        }
        val ex = cx + cos(a) * r * 0.84f
        val ey = cy + sin(a) * r * 0.84f
        drawLine(
          color = coilColor,
          start = Offset(cx + cos(a) * r * 0.30f, cy + sin(a) * r * 0.30f),
          end = Offset(ex, ey),
          strokeWidth = (r * 0.30f).coerceAtLeast(3.6f),
          cap = StrokeCap.Round,
        )
      }
      // Inner mounting plate & shaft hole
      drawCircle(color = Color(0xFF334155), radius = r * 0.34f, center = Offset(cx, cy))
      drawCircle(color = BlueprintSurface, radius = r * 0.16f, center = Offset(cx, cy))
    }

    ComponentType.REGULATOR_RECTIFIER -> {
      val bw = r * 1.9f
      val bh = r * 1.25f
      val left = cx - bw / 2f
      val top = cy - bh / 2f
      val pinCount = component?.regulatorType?.pinCount ?: 4
      val isFullWave = component?.regulatorType?.isFullWave == true
      // Aluminum cast baseplate + cooling fins
      drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(left, top),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(5f, 5f),
      )
      for (i in -3..3) {
        val fx = cx + i * (bw * 0.12f)
        drawLine(
          color = if (isFullWave) Color(0xFFCBD5E1) else Color(0xFF94A3B8),
          start = Offset(fx, top + 2f),
          end = Offset(fx, top + bh - 2f),
          strokeWidth = 2.2f,
          cap = StrokeCap.Round,
        )
      }
      drawRoundRect(
        color = if (faulted) FaultCrimson else if (energized) GroundEmerald else Color(0xFF64748B),
        topLeft = Offset(left, top),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(2f),
      )
      // Pigtail plug socket center notch with 4-pin or 5-pin brass terminals
      val plugW = if (pinCount == 5) bw * 0.64f else bw * 0.54f
      val plugH = bh * 0.36f
      val plugLeft = cx - plugW / 2f
      val plugTop = cy - plugH / 2f
      drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = Offset(plugLeft, plugTop),
        size = Size(plugW, plugH),
        cornerRadius = CornerRadius(3f, 3f),
      )
      for (p in 0 until pinCount) {
        val frac = (p + 1f) / (pinCount + 1f)
        val px = plugLeft + plugW * frac
        drawLine(
          color = SparkAmberGlow,
          start = Offset(px, plugTop + plugH * 0.25f),
          end = Offset(px, plugTop + plugH * 0.75f),
          strokeWidth = 2f,
          cap = StrokeCap.Round,
        )
      }
    }

    ComponentType.CDI_UNIT -> {
      val active = runtimeState?.sparkActive == true
      val bw = r * 2.1f
      val bh = r * 1.38f
      val left = cx - bw / 2f
      val top = cy - bh / 2f
      // CDI box casing
      drawRoundRect(
        color = if (active) CdiViolet.copy(alpha = 0.25f) else Color(0xFF1E293B),
        topLeft = Offset(left, top),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(6f, 6f),
      )
      // Connector plug socket block on top edge
      drawRoundRect(
        color = Color(0xFF334155),
        topLeft = Offset(cx - bw * 0.34f, top - r * 0.18f),
        size = Size(bw * 0.68f, r * 0.24f),
        cornerRadius = CornerRadius(3f, 3f),
      )
      drawRoundRect(
        color = if (active) CdiViolet else if (energized) VoltCyan else Color(0xFF64748B),
        topLeft = Offset(left, top),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(2f),
      )
      // Bolt emblem inside CDI
      val bolt = Path().apply {
        moveTo(cx + 3f, cy - r * 0.42f)
        lineTo(cx - 5f, cy)
        lineTo(cx + 1f, cy)
        lineTo(cx - 3f, cy + r * 0.42f)
        lineTo(cx + 6f, cy - 1f)
        lineTo(cx, cy - 1f)
        close()
      }
      drawPath(bolt, color = if (active) SparkAmberGlow else Color(0xFF94A3B8))
    }

    ComponentType.IGNITION_COIL -> {
      val spark = runtimeState?.sparkActive == true
      // Laminated coil cylinder on left
      val bodyW = r * 0.95f
      val bodyH = r * 0.85f
      drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(cx - r * 1.05f, cy - bodyH / 2f),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(5f, 5f),
      )
      drawRoundRect(
        color = if (spark) VoltCyan else Color(0xFF64748B),
        topLeft = Offset(cx - r * 1.05f, cy - bodyH / 2f),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(1.8f),
      )
      // Curved HV lead from coil cylinder to spark plug cap
      val lead = Path().apply {
        moveTo(cx - r * 0.1f, cy)
        cubicTo(cx + r * 0.25f, cy - r * 0.6f, cx + r * 0.6f, cy - r * 0.55f, cx + r * 0.65f, cy - r * 0.25f)
      }
      drawPath(lead, color = Color(0xFF94A3B8), style = Stroke(2.4f, cap = StrokeCap.Round))
      // Ceramic spark plug body + hex + electrode gap
      val px = cx + r * 0.65f
      drawLine(Color(0xFFE2E8F0), Offset(px, cy - r * 0.28f), Offset(px, cy + r * 0.16f), strokeWidth = 4.2f, cap = StrokeCap.Round)
      drawLine(Color(0xFF94A3B8), Offset(px - 4f, cy + r * 0.18f), Offset(px + 4f, cy + r * 0.18f), strokeWidth = 2.8f)
      drawLine(Color(0xFF94A3B8), Offset(px, cy + r * 0.2f), Offset(px, cy + r * 0.42f), strokeWidth = 2f)
      // Ground strap J-hook
      drawLine(Color(0xFF94A3B8), Offset(px + 3f, cy + r * 0.66f), Offset(px - 2f, cy + r * 0.66f), strokeWidth = 2f)
      if (spark || isPreview) {
        val flicker = if (spark) ((animTime * 40f).toInt() % 3) - 1 else 0
        val sparkCol = if (spark) Color(0xFFE0F2FE) else VoltCyan.copy(alpha = 0.65f)
        drawLine(sparkCol, Offset(px, cy + r * 0.42f), Offset(px + 2.5f * flicker, cy + r * 0.58f), strokeWidth = 2.6f, cap = StrokeCap.Round)
        if (spark) {
          drawCircle(VoltCyan.copy(alpha = 0.48f), radius = r * 0.45f, center = Offset(px, cy + r * 0.52f))
        }
      }
    }

    ComponentType.STARTER_MOTOR -> {
      val bw = r * 1.35f
      val bh = r * 0.92f
      // Starter motor drum
      drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(cx - r * 0.9f, cy - bh / 2f),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(7f, 7f),
      )
      drawRoundRect(
        color = if (energized) SparkAmberGlow else Color(0xFF64748B),
        topLeft = Offset(cx - r * 0.9f, cy - bh / 2f),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(7f, 7f),
        style = Stroke(2f),
      )
      // Pinion drive gear spinning on right
      val gCx = cx + r * 0.72f
      val gR = r * 0.42f
      val angle = if (energized) (animTime * 15f) % (2f * PI.toFloat()) else 0.35f
      for (i in 0 until 8) {
        val a = angle + i * (PI.toFloat() / 4f)
        drawLine(
          color = if (energized) SparkAmberGlow else Color(0xFF94A3B8),
          start = Offset(gCx + cos(a) * gR * 0.5f, cy + sin(a) * gR * 0.5f),
          end = Offset(gCx + cos(a) * gR * 1.15f, cy + sin(a) * gR * 1.15f),
          strokeWidth = 2.6f,
          cap = StrokeCap.Round,
        )
      }
      drawCircle(color = BlueprintSurface, radius = gR * 0.45f, center = Offset(gCx, cy))
      drawCircle(color = if (energized) SparkAmberGlow else Color(0xFF94A3B8), radius = gR * 0.45f, center = Offset(gCx, cy), style = Stroke(1.5f))
    }

    ComponentType.STARTER_SYSTEM -> {
      // Piggyback solenoid cylinder on top of motor drum + pinion gear
      val solW = r * 1.15f
      val solH = r * 0.45f
      drawRoundRect(
        color = Color(0xFF334155),
        topLeft = Offset(cx - r * 0.85f, cy - r * 0.72f),
        size = Size(solW, solH),
        cornerRadius = CornerRadius(5f, 5f),
      )
      drawRoundRect(
        color = if (energized) GroundEmerald else SparkAmber,
        topLeft = Offset(cx - r * 0.85f, cy - r * 0.72f),
        size = Size(solW, solH),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(1.6f),
      )
      val mtrW = r * 1.45f
      val mtrH = r * 0.78f
      drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(cx - r * 0.95f, cy - r * 0.16f),
        size = Size(mtrW, mtrH),
        cornerRadius = CornerRadius(7f, 7f),
      )
      drawRoundRect(
        color = if (energized) SparkAmberGlow else Color(0xFF64748B),
        topLeft = Offset(cx - r * 0.95f, cy - r * 0.16f),
        size = Size(mtrW, mtrH),
        cornerRadius = CornerRadius(7f, 7f),
        style = Stroke(2f),
      )
      val gCx = cx + r * 0.78f
      val gCy = cy + r * 0.22f
      val gR = r * 0.36f
      val angle = if (energized) (animTime * 15f) % (2f * PI.toFloat()) else 0.35f
      for (i in 0 until 8) {
        val a = angle + i * (PI.toFloat() / 4f)
        drawLine(
          color = if (energized) SparkAmberGlow else Color(0xFF94A3B8),
          start = Offset(gCx + cos(a) * gR * 0.45f, gCy + sin(a) * gR * 0.45f),
          end = Offset(gCx + cos(a) * gR * 1.1f, gCy + sin(a) * gR * 1.1f),
          strokeWidth = 2.4f,
          cap = StrokeCap.Round,
        )
      }
      drawCircle(color = BlueprintSurface, radius = gR * 0.4f, center = Offset(gCx, gCy))
    }

    ComponentType.RELAY_4PIN -> {
      val active = runtimeState?.relayEnergized == true
      // Bosch cube relay housing
      val cubeW = r * 1.78f
      val cubeH = r * 1.32f
      drawRoundRect(
        color = if (active) SparkAmber.copy(alpha = 0.2f) else Color(0xFF1E293B),
        topLeft = Offset(cx - cubeW / 2f, cy - cubeH / 2f),
        size = Size(cubeW, cubeH),
        cornerRadius = CornerRadius(5f, 5f),
      )
      drawRoundRect(
        color = if (active) GroundEmerald else Color(0xFF64748B),
        topLeft = Offset(cx - cubeW / 2f, cy - cubeH / 2f),
        size = Size(cubeW, cubeH),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(1.8f),
      )
      // Left electromagnetic coil box
      drawRect(
        color = if (active) SparkAmberGlow else Color(0xFF94A3B8),
        topLeft = Offset(cx - cubeW * 0.38f, cy - cubeH * 0.32f),
        size = Size(cubeW * 0.28f, cubeH * 0.64f),
        style = Stroke(1.6f),
      )
      drawLine(
        color = if (active) SparkAmberGlow else Color(0xFF94A3B8),
        start = Offset(cx - cubeW * 0.38f, cy + cubeH * 0.32f),
        end = Offset(cx - cubeW * 0.1f, cy - cubeH * 0.32f),
        strokeWidth = 1.6f,
      )
      // Right contact blade 30 -> 87
      val cCol = if (active) GroundEmerald else TextSecondary
      drawCircle(cCol, 3.2f, Offset(cx + cubeW * 0.08f, cy + cubeH * 0.16f))
      drawCircle(cCol, 3.2f, Offset(cx + cubeW * 0.36f, cy))
      drawLine(
        color = cCol,
        start = Offset(cx + cubeW * 0.08f, cy + cubeH * 0.16f),
        end = Offset(cx + cubeW * 0.34f, if (active) cy else cy - cubeH * 0.28f),
        strokeWidth = 2.4f,
        cap = StrokeCap.Round,
      )
    }

    ComponentType.RELAY_5PIN -> {
      val active = runtimeState?.relayEnergized == true
      val cubeW = r * 1.85f
      val cubeH = r * 1.38f
      drawRoundRect(
        color = if (active) SparkAmber.copy(alpha = 0.2f) else Color(0xFF1E293B),
        topLeft = Offset(cx - cubeW / 2f, cy - cubeH / 2f),
        size = Size(cubeW, cubeH),
        cornerRadius = CornerRadius(5f, 5f),
      )
      drawRoundRect(
        color = if (active) GroundEmerald else Color(0xFF64748B),
        topLeft = Offset(cx - cubeW / 2f, cy - cubeH / 2f),
        size = Size(cubeW, cubeH),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(1.8f),
      )
      drawRect(
        color = if (active) SparkAmberGlow else Color(0xFF94A3B8),
        topLeft = Offset(cx - cubeW * 0.39f, cy - cubeH * 0.32f),
        size = Size(cubeW * 0.26f, cubeH * 0.64f),
        style = Stroke(1.6f),
      )
      drawLine(
        color = if (active) SparkAmberGlow else Color(0xFF94A3B8),
        start = Offset(cx - cubeW * 0.39f, cy + cubeH * 0.32f),
        end = Offset(cx - cubeW * 0.13f, cy - cubeH * 0.32f),
        strokeWidth = 1.6f,
      )
      val com = Offset(cx + cubeW * 0.04f, cy)
      val nc = Offset(cx + cubeW * 0.36f, cy - cubeH * 0.26f)
      val no = Offset(cx + cubeW * 0.36f, cy + cubeH * 0.26f)
      drawCircle(VoltCyan, 3f, com)
      drawCircle(if (!active) SparkAmberGlow else TextSecondary, 3f, nc)
      drawCircle(if (active) GroundEmerald else TextSecondary, 3f, no)
      drawLine(
        color = if (active) GroundEmerald else SparkAmberGlow,
        start = com,
        end = if (active) no else nc,
        strokeWidth = 2.4f,
        cap = StrokeCap.Round,
      )
    }

    ComponentType.STARTER_RELAY -> {
      val active = runtimeState?.relayEnergized == true
      // Heavy round solenoid drum + top copper M6 power studs
      drawCircle(
        color = if (active) GroundEmerald.copy(alpha = 0.22f) else Color(0xFF1E293B),
        radius = r * 0.88f,
        center = Offset(cx, cy + r * 0.06f),
      )
      drawCircle(
        color = if (active) GroundEmerald else Color(0xFF64748B),
        radius = r * 0.88f,
        center = Offset(cx, cy + r * 0.06f),
        style = Stroke(2.2f),
      )
      // Twin copper M6 studs
      drawCircle(SparkAmber, 4f, Offset(cx - r * 0.38f, cy - r * 0.15f))
      drawCircle(SparkAmber, 4f, Offset(cx + r * 0.38f, cy - r * 0.15f))
      // Plunger bridge bar
      val barY = if (active) cy - r * 0.15f else cy + r * 0.28f
      drawLine(
        color = if (active) GroundEmerald else Color(0xFFCBD5E1),
        start = Offset(cx - r * 0.44f, barY),
        end = Offset(cx + r * 0.44f, barY),
        strokeWidth = 3.2f,
        cap = StrokeCap.Round,
      )
    }

    ComponentType.PUSH_BUTTON -> {
      val pressed = component?.buttonPressed == true
      val col = if (pressed) GroundEmerald else SparkAmber
      // Handlebar switch bezel pod + round tactile button cap
      drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(cx - r * 0.95f, cy - r * 0.72f),
        size = Size(r * 1.9f, r * 1.44f),
        cornerRadius = CornerRadius(7f, 7f),
      )
      drawRoundRect(
        color = col.copy(alpha = 0.75f),
        topLeft = Offset(cx - r * 0.95f, cy - r * 0.72f),
        size = Size(r * 1.9f, r * 1.44f),
        cornerRadius = CornerRadius(7f, 7f),
        style = Stroke(1.8f),
      )
      drawCircle(
        color = if (pressed) GroundEmerald else Color(0xFF334155),
        radius = r * 0.48f,
        center = Offset(cx, cy),
      )
      drawCircle(
        color = col,
        radius = r * 0.48f,
        center = Offset(cx, cy),
        style = Stroke(2.2f),
      )
    }

    ComponentType.TOGGLE_SWITCH -> {
      val closed = component?.switchClosed == true
      val col = if (closed) GroundEmerald else SparkAmber
      // Hex mounting bushing + bat-handle toggle lever
      drawCircle(color = Color(0xFF334155), radius = r * 0.5f, center = Offset(cx, cy + r * 0.2f))
      drawCircle(color = Color(0xFF94A3B8), radius = r * 0.5f, center = Offset(cx, cy + r * 0.2f), style = Stroke(2f))
      val tipX = if (closed) cx + r * 0.55f else cx - r * 0.55f
      drawLine(
        color = col,
        start = Offset(cx, cy + r * 0.2f),
        end = Offset(tipX, cy - r * 0.65f),
        strokeWidth = 3.4f,
        cap = StrokeCap.Round,
      )
      drawCircle(color = col, radius = 3.4f, center = Offset(tipX, cy - r * 0.65f))
    }

    ComponentType.IGNITION_SWITCH -> {
      val on = component == null || component.keyState.name == "ON"
      val col = if (on) GroundEmerald else BrakeRed
      // Brass/steel ignition barrel + keyway slot
      drawCircle(color = Color(0xFF1E293B), radius = r * 0.85f, center = Offset(cx, cy))
      drawCircle(color = col, radius = r * 0.85f, center = Offset(cx, cy), style = Stroke(2.4f))
      drawCircle(color = Color(0xFF475569), radius = r * 0.52f, center = Offset(cx, cy))
      val angle = if (on) -0.7f else -1.57f
      drawLine(
        color = SparkAmberGlow,
        start = Offset(cx - cos(angle) * r * 0.36f, cy - sin(angle) * r * 0.36f),
        end = Offset(cx + cos(angle) * r * 0.72f, cy + sin(angle) * r * 0.72f),
        strokeWidth = 3.4f,
        cap = StrokeCap.Round,
      )
    }

    ComponentType.KILL_SWITCH -> {
      val run = component?.killSwitchRun ?: true
      val col = if (run) GroundEmerald else FaultCrimson
      // Handlebar red engine stop rocker pod
      drawRoundRect(
        color = if (!run) FaultCrimson.copy(alpha = 0.28f) else Color(0xFF1E293B),
        topLeft = Offset(cx - r * 0.9f, cy - r * 0.7f),
        size = Size(r * 1.8f, r * 1.4f),
        cornerRadius = CornerRadius(6f, 6f),
      )
      drawRoundRect(
        color = col,
        topLeft = Offset(cx - r * 0.9f, cy - r * 0.7f),
        size = Size(r * 1.8f, r * 1.4f),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(2f),
      )
      // Engine-stop open circle arrow emblem
      drawArc(
        color = col,
        startAngle = -55f,
        sweepAngle = 290f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.36f, cy - r * 0.36f),
        size = Size(r * 0.72f, r * 0.72f),
        style = Stroke(2.2f, cap = StrokeCap.Round),
      )
      drawLine(col, Offset(cx, cy - r * 0.48f), Offset(cx, cy), strokeWidth = 2.4f, cap = StrokeCap.Round)
    }

    ComponentType.FLASHER_RELAY -> {
      val on = runtimeState?.flasherOn == true
      // Cylindrical 2-pin flasher relay barrel + side mounting bracket
      drawRoundRect(
        color = if (on) SparkAmber.copy(alpha = 0.3f) else Color(0xFF1E293B),
        topLeft = Offset(cx - r * 0.78f, cy - r * 0.78f),
        size = Size(r * 1.56f, r * 1.56f),
        cornerRadius = CornerRadius(8f, 8f),
      )
      drawRoundRect(
        color = if (on) SparkAmberGlow else Color(0xFF94A3B8),
        topLeft = Offset(cx - r * 0.78f, cy - r * 0.78f),
        size = Size(r * 1.56f, r * 1.56f),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(2f),
      )
      // Bottom 2-pin L-spades silhouette
      drawLine(SparkAmber, Offset(cx - r * 0.32f, cy + r * 0.28f), Offset(cx - r * 0.32f, cy - r * 0.25f), strokeWidth = 2.4f, cap = StrokeCap.Round)
      drawLine(VoltCyan, Offset(cx + r * 0.32f, cy + r * 0.28f), Offset(cx + r * 0.32f, cy - r * 0.25f), strokeWidth = 2.4f, cap = StrokeCap.Round)
    }

    ComponentType.SIGNAL_SWITCH -> {
      val st = component?.signalSwitchState ?: SignalSwitchState.OFF
      val leftActive = st == SignalSwitchState.LEFT
      val rightActive = st == SignalSwitchState.RIGHT
      // Handlebar slider block + left/right triangles + sliding thumb tab
      drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(cx - r * 1.05f, cy - r * 0.62f),
        size = Size(r * 2.1f, r * 1.24f),
        cornerRadius = CornerRadius(6f, 6f),
      )
      drawRoundRect(
        color = if (st != SignalSwitchState.OFF) SparkAmberGlow else BlueprintBorder,
        topLeft = Offset(cx - r * 1.05f, cy - r * 0.62f),
        size = Size(r * 2.1f, r * 1.24f),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(1.8f),
      )
      drawArrowTriangle(cx - r * 0.68f, cy, r * 0.36f, pointRight = false, color = if (leftActive) SparkAmberGlow else Color(0xFF64748B), filled = leftActive)
      drawArrowTriangle(cx + r * 0.68f, cy, r * 0.36f, pointRight = true, color = if (rightActive) SparkAmberGlow else Color(0xFF64748B), filled = rightActive)
      val knobX = when (st) {
        SignalSwitchState.LEFT -> cx - r * 0.22f
        SignalSwitchState.RIGHT -> cx + r * 0.22f
        SignalSwitchState.OFF -> cx
      }
      drawRoundRect(
        color = if (st != SignalSwitchState.OFF) SparkAmber else Color(0xFF94A3B8),
        topLeft = Offset(knobX - r * 0.16f, cy - r * 0.34f),
        size = Size(r * 0.32f, r * 0.68f),
        cornerRadius = CornerRadius(3f, 3f),
      )
    }

    ComponentType.HAZARD_SWITCH -> {
      val on = component?.hazardOn == true
      val pulsing = runtimeState?.flasherOn == true
      val col = if (pulsing) BrakeRed else if (on) SparkAmberGlow else TextSecondary
      val tri = Path().apply {
        moveTo(cx, cy - r * 0.82f)
        lineTo(cx + r * 0.88f, cy + r * 0.72f)
        lineTo(cx - r * 0.88f, cy + r * 0.72f)
        close()
      }
      if (on || isPreview) {
        drawPath(tri, color = (if (pulsing) BrakeRed else SparkAmber).copy(alpha = 0.25f))
      }
      drawPath(tri, color = col, style = Stroke(2.2f, join = StrokeJoin.Round))
      drawLine(col, Offset(cx, cy - r * 0.26f), Offset(cx, cy + r * 0.24f), strokeWidth = 2.4f, cap = StrokeCap.Round)
      drawCircle(col, 2.2f, Offset(cx, cy + r * 0.48f))
    }

    ComponentType.HEADLIGHT_SWITCH -> {
      val beam = component?.beamSwitchState ?: BeamSwitchState.LOW
      val col = when (beam) {
        BeamSwitchState.HIGH -> HighBeamBlue
        BeamSwitchState.LOW -> SparkAmberGlow
        BeamSwitchState.OFF -> TextSecondary
      }
      drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(cx - r * 1.0f, cy - r * 0.66f),
        size = Size(r * 2.0f, r * 1.32f),
        cornerRadius = CornerRadius(6f, 6f),
      )
      drawRoundRect(
        color = col,
        topLeft = Offset(cx - r * 1.0f, cy - r * 0.66f),
        size = Size(r * 2.0f, r * 1.32f),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(1.8f),
      )
      // Mini projector beam icon on rocker
      drawBeamIcon(cx, cy, r * 0.56f, color = col, isDipped = beam == BeamSwitchState.LOW)
    }

    ComponentType.BRAKE_SWITCH -> {
      val pressed = component?.brakePressed == true
      val col = if (pressed) BrakeRed else Color(0xFF94A3B8)
      // Threaded switch barrel + return spring coils
      drawRoundRect(
        color = Color(0xFF334155),
        topLeft = Offset(cx - r * 0.95f, cy - r * 0.34f),
        size = Size(r * 0.88f, r * 0.68f),
        cornerRadius = CornerRadius(3f, 3f),
      )
      drawRoundRect(
        color = col,
        topLeft = Offset(cx - r * 0.95f, cy - r * 0.34f),
        size = Size(r * 0.88f, r * 0.68f),
        cornerRadius = CornerRadius(3f, 3f),
        style = Stroke(1.6f),
      )
      // Spring zig-zag
      val sp = Path().apply {
        val sx = cx - r * 0.05f
        moveTo(sx, cy)
        val step = (if (pressed) r * 0.9f else r * 0.65f) / 4f
        lineTo(sx + step * 0.5f, cy - r * 0.25f)
        lineTo(sx + step * 1.5f, cy + r * 0.25f)
        lineTo(sx + step * 2.5f, cy - r * 0.25f)
        lineTo(sx + step * 3.5f, cy + r * 0.25f)
        lineTo(sx + step * 4.2f, cy)
      }
      drawPath(sp, color = col, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    ComponentType.HEADLIGHT -> {
      val intensity = runtimeState?.lightIntensity ?: 0f
      val isLed = component?.lightTech == LightTechnology.LED
      val beamColor = if (runtimeState?.highBeamActive == true) HighBeamBlue
      else if (isLed && intensity > 0.05f) Color(0xFFF8FAFC)
      else SparkAmberGlow
      if (intensity > 0.05f) {
        drawCircle(color = beamColor.copy(alpha = intensity * 0.52f), radius = r * 1.25f, center = Offset(cx, cy))
      }
      // Classic round chrome headlamp bucket
      drawCircle(
        color = if (intensity > 0.05f) beamColor else Color(0xFF1E293B),
        radius = r * 0.88f,
        center = Offset(cx, cy),
      )
      drawCircle(color = Color(0xFFCBD5E1), radius = r * 0.88f, center = Offset(cx, cy), style = Stroke(2.6f))
      drawCircle(color = Color(0xFF64748B), radius = r * 0.62f, center = Offset(cx, cy), style = Stroke(1.2f))
      if (isLed) {
        val dotCol = if (intensity > 0.05f) BlueprintSurface else VoltCyan.copy(alpha = 0.8f)
        drawCircle(dotCol, 2.4f, Offset(cx - r * 0.24f, cy - r * 0.16f))
        drawCircle(dotCol, 2.4f, Offset(cx + r * 0.24f, cy - r * 0.16f))
        drawCircle(dotCol, 2.4f, Offset(cx, cy + r * 0.22f))
      } else {
        // Horizontal H4 filament cap
        drawLine(
          color = if (intensity > 0.05f) BlueprintSurface else Color(0xFF94A3B8),
          start = Offset(cx - r * 0.26f, cy),
          end = Offset(cx + r * 0.26f, cy),
          strokeWidth = 2.4f,
          cap = StrokeCap.Round,
        )
      }
    }

    ComponentType.AUX_LIGHT -> {
      val loOn = runtimeState?.lowBeamActive == true
      val hiOn = runtimeState?.highBeamActive == true
      val loPod = Offset(cx - r * 0.52f, cy)
      val hiPod = Offset(cx + r * 0.52f, cy)
      val podR = r * 0.52f
      if (loOn) drawCircle(SparkAmberGlow.copy(alpha = 0.55f), r * 0.9f, loPod)
      if (hiOn) drawCircle(HighBeamBlue.copy(alpha = 0.6f), r * 0.92f, hiPod)
      // Mount bar between pods
      drawLine(Color(0xFF64748B), Offset(loPod.x, cy + podR * 0.9f), Offset(hiPod.x, cy + podR * 0.9f), strokeWidth = 2.4f)
      drawCircle(if (loOn) SparkAmberGlow else Color(0xFF1E293B), podR, loPod)
      drawCircle(Color(0xFFCBD5E1), podR, loPod, style = Stroke(1.8f))
      drawCircle(if (hiOn) HighBeamBlue else Color(0xFF1E293B), podR, hiPod)
      drawCircle(Color(0xFFCBD5E1), podR, hiPod, style = Stroke(1.8f))
    }

    ComponentType.TAILLIGHT -> {
      val intensity = runtimeState?.lightIntensity ?: 0f
      if (intensity > 0.05f) {
        drawCircle(color = BrakeRed.copy(alpha = intensity * 0.6f), radius = r * 1.28f, center = Offset(cx, cy))
      }
      // Sleek sculpted red tail lens + housing rim
      val lens = Path().apply {
        moveTo(cx - r * 0.95f, cy - r * 0.28f)
        cubicTo(cx - r * 0.5f, cy - r * 0.72f, cx + r * 0.5f, cy - r * 0.72f, cx + r * 0.95f, cy - r * 0.28f)
        lineTo(cx + r * 0.82f, cy + r * 0.52f)
        lineTo(cx - r * 0.82f, cy + r * 0.52f)
        close()
      }
      drawPath(lens, color = if (intensity > 0.05f) BrakeRed else Color(0xFF450A0A))
      drawPath(lens, color = Color(0xFFFCA5A5).copy(alpha = 0.7f), style = Stroke(1.8f, join = StrokeJoin.Round))
      for (i in -1..1) {
        drawCircle(
          color = if (intensity > 0.05f) Color(0xFFFEE2E2) else BrakeRed.copy(alpha = 0.7f),
          radius = 2.2f,
          center = Offset(cx + i * r * 0.4f, cy - r * 0.06f),
        )
      }
    }

    ComponentType.TURN_SIGNAL_L, ComponentType.TURN_SIGNAL_R -> {
      val on = runtimeState?.flasherOn == true
      val isLeft = type == ComponentType.TURN_SIGNAL_L
      if (on) {
        drawCircle(color = SparkAmber.copy(alpha = 0.6f), radius = r * 1.25f, center = Offset(cx, cy))
      }
      // Flexible rubber mounting stalk pointing inward + amber lens dome
      val stalkStart = Offset(if (isLeft) cx + r * 0.5f else cx - r * 0.5f, cy + r * 0.1f)
      val stalkEnd = Offset(if (isLeft) cx + r * 1.05f else cx - r * 1.05f, cy + r * 0.1f)
      drawLine(Color(0xFF64748B), stalkStart, stalkEnd, strokeWidth = 5f, cap = StrokeCap.Round)
      val podCx = if (isLeft) cx - r * 0.2f else cx + r * 0.2f
      drawOval(
        color = if (on) SparkAmberGlow else Color(0xFF422800),
        topLeft = Offset(podCx - r * 0.72f, cy - r * 0.52f),
        size = Size(r * 1.44f, r * 1.04f),
      )
      drawOval(
        color = SparkAmber,
        topLeft = Offset(podCx - r * 0.72f, cy - r * 0.52f),
        size = Size(r * 1.44f, r * 1.04f),
        style = Stroke(2f),
      )
    }

    ComponentType.SIGNAL_INDICATOR_L, ComponentType.SIGNAL_INDICATOR_R -> {
      val lit = runtimeState?.flasherOn == true || energized
      val isLeft = type == ComponentType.SIGNAL_INDICATOR_L
      drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = Offset(cx - r * 0.95f, cy - r * 0.66f),
        size = Size(r * 1.9f, r * 1.32f),
        cornerRadius = CornerRadius(6f, 6f),
      )
      drawRoundRect(
        color = if (lit) GroundEmerald else BlueprintBorder,
        topLeft = Offset(cx - r * 0.95f, cy - r * 0.66f),
        size = Size(r * 1.9f, r * 1.32f),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(1.8f),
      )
      val col = if (lit) GroundEmerald else GroundEmerald.copy(alpha = 0.36f)
      if (lit) {
        drawCircle(GroundEmerald.copy(alpha = 0.45f), r * 0.72f, Offset(cx, cy))
      }
      drawArrowTriangle(cx, cy, r * 0.56f, pointRight = !isLeft, color = col, filled = lit || isPreview)
    }

    ComponentType.SIGNAL_INDICATOR -> {
      val leftLit = runtimeState?.lowBeamActive == true
      val rightLit = runtimeState?.highBeamActive == true
      // Dash indicator bezel housing with opposing < and > green/amber turn arrows
      drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = Offset(cx - r * 1.2f, cy - r * 0.62f),
        size = Size(r * 2.4f, r * 1.24f),
        cornerRadius = CornerRadius(6f, 6f),
      )
      drawRoundRect(
        color = if (leftLit || rightLit) GroundEmerald else BlueprintBorder,
        topLeft = Offset(cx - r * 1.2f, cy - r * 0.62f),
        size = Size(r * 2.4f, r * 1.24f),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(1.8f),
      )
      val lCol = if (leftLit) GroundEmerald else GroundEmerald.copy(alpha = 0.28f)
      val rCol = if (rightLit) GroundEmerald else GroundEmerald.copy(alpha = 0.28f)
      if (leftLit) drawCircle(GroundEmerald.copy(alpha = 0.45f), r * 0.55f, Offset(cx - r * 0.58f, cy))
      if (rightLit) drawCircle(GroundEmerald.copy(alpha = 0.45f), r * 0.55f, Offset(cx + r * 0.58f, cy))
      drawArrowTriangle(cx - r * 0.58f, cy, r * 0.44f, pointRight = false, color = lCol, filled = leftLit || isPreview)
      drawArrowTriangle(cx + r * 0.58f, cy, r * 0.44f, pointRight = true, color = rCol, filled = rightLit || isPreview)
    }

    ComponentType.DASHBOARD_LIGHT -> {
      val lit = energized
      val glowCol = if (component?.lightTech == LightTechnology.LED) VoltCyan else SparkAmberGlow
      if (lit) {
        drawCircle(color = glowCol.copy(alpha = 0.42f), radius = r * 1.25f, center = Offset(cx, cy))
      }
      // Illuminated gauge face + glowing arc + needle
      drawCircle(
        color = if (lit) glowCol.copy(alpha = 0.22f) else Color(0xFF0F172A),
        radius = r * 0.88f,
        center = Offset(cx, cy),
      )
      drawCircle(
        color = if (lit) glowCol else Color(0xFF64748B),
        radius = r * 0.88f,
        center = Offset(cx, cy),
        style = Stroke(2.2f),
      )
      drawArc(
        color = if (lit) glowCol else Color(0xFF475569),
        startAngle = 145f,
        sweepAngle = 250f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.62f, cy - r * 0.62f),
        size = Size(r * 1.24f, r * 1.24f),
        style = Stroke(2.4f, cap = StrokeCap.Round),
      )
      // Backlit needle
      drawLine(
        color = if (lit) Color.White else TextSecondary,
        start = Offset(cx, cy + r * 0.08f),
        end = Offset(cx + r * 0.38f, cy - r * 0.36f),
        strokeWidth = 2.2f,
        cap = StrokeCap.Round,
      )
      // Odometer pill bar
      drawRoundRect(
        color = if (lit) glowCol.copy(alpha = 0.7f) else Color(0xFF334155),
        topLeft = Offset(cx - r * 0.32f, cy + r * 0.32f),
        size = Size(r * 0.64f, r * 0.2f),
        cornerRadius = CornerRadius(2f, 2f),
      )
    }

    ComponentType.HIGH_BEAM_INDICATOR -> {
      val lit = energized || runtimeState?.highBeamActive == true
      val col = if (lit) HighBeamBlue else HighBeamBlue.copy(alpha = 0.42f)
      drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = Offset(cx - r * 1.15f, cy - r * 0.68f),
        size = Size(r * 2.3f, r * 1.36f),
        cornerRadius = CornerRadius(6f, 6f),
      )
      drawRoundRect(
        color = if (lit) HighBeamBlue else BlueprintBorder,
        topLeft = Offset(cx - r * 1.15f, cy - r * 0.68f),
        size = Size(r * 2.3f, r * 1.36f),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(1.8f),
      )
      if (lit) {
        drawCircle(HighBeamBlue.copy(alpha = 0.48f), r * 0.85f, Offset(cx, cy))
      }
      drawBeamIcon(cx, cy, r * 0.76f, color = col, isDipped = false)
    }

    ComponentType.HORN -> {
      val honk = energized
      val col = if (honk) SparkAmberGlow else Color(0xFF94A3B8)
      // Circular disc horn with perforated center dome & mounting tab
      drawCircle(color = Color(0xFF1E293B), radius = r * 0.72f, center = Offset(cx - r * 0.2f, cy))
      drawCircle(color = col, radius = r * 0.72f, center = Offset(cx - r * 0.2f, cy), style = Stroke(2.4f))
      drawCircle(color = col.copy(alpha = 0.65f), radius = r * 0.36f, center = Offset(cx - r * 0.2f, cy), style = Stroke(1.6f))
      drawCircle(color = col, radius = 3.2f, center = Offset(cx - r * 0.2f, cy))
      if (honk || isPreview) {
        val waveCol = if (honk) SparkAmberGlow else Color(0xFF64748B)
        drawArc(waveCol, -42f, 84f, false, Offset(cx + r * 0.35f, cy - r * 0.55f), Size(r * 0.55f, r * 1.1f), style = Stroke(2.2f, cap = StrokeCap.Round))
        drawArc(if (honk) VoltCyan else Color(0xFF64748B), -42f, 84f, false, Offset(cx + r * 0.55f, cy - r * 0.85f), Size(r * 0.78f, r * 1.7f), style = Stroke(1.8f, cap = StrokeCap.Round))
      }
    }

    ComponentType.DUAL_HORN -> {
      val honk = energized
      val hornCol = if (honk) SparkAmberGlow else Color(0xFF94A3B8)
      drawCircle(color = Color(0xFF1E293B), radius = r * 0.44f, center = Offset(cx - r * 0.35f, cy - r * 0.42f))
      drawCircle(color = hornCol, radius = r * 0.44f, center = Offset(cx - r * 0.35f, cy - r * 0.42f), style = Stroke(2.1f))
      drawCircle(color = Color(0xFF1E293B), radius = r * 0.44f, center = Offset(cx - r * 0.35f, cy + r * 0.42f))
      drawCircle(color = hornCol, radius = r * 0.44f, center = Offset(cx - r * 0.35f, cy + r * 0.42f), style = Stroke(2.1f))
      if (honk || isPreview) {
        val waveCol = if (honk) SparkAmberGlow else Color(0xFF64748B)
        drawArc(waveCol, -45f, 90f, false, Offset(cx + r * 0.12f, cy - r * 0.8f), Size(r * 0.68f, r * 1.6f), style = Stroke(2.3f, cap = StrokeCap.Round))
        drawArc(if (honk) VoltCyan else Color(0xFF64748B), -45f, 90f, false, Offset(cx + r * 0.34f, cy - r * 1.0f), Size(r * 0.88f, r * 2.0f), style = Stroke(1.8f, cap = StrokeCap.Round))
      }
    }

    ComponentType.GROUND_BUS -> {
      // Brass chassis ring lug + standard ground symbol
      drawCircle(color = SparkAmber.copy(alpha = 0.25f), radius = r * 0.4f, center = Offset(cx, cy - r * 0.52f))
      drawCircle(color = GroundEmerald, radius = r * 0.4f, center = Offset(cx, cy - r * 0.52f), style = Stroke(2.2f))
      drawLine(GroundEmerald, Offset(cx, cy - r * 0.12f), Offset(cx, cy + r * 0.08f), strokeWidth = 2.4f)
      drawLine(GroundEmerald, Offset(cx - r * 0.8f, cy + r * 0.08f), Offset(cx + r * 0.8f, cy + r * 0.08f), strokeWidth = 2.6f, cap = StrokeCap.Round)
      drawLine(GroundEmerald, Offset(cx - r * 0.5f, cy + r * 0.42f), Offset(cx + r * 0.5f, cy + r * 0.42f), strokeWidth = 2.4f, cap = StrokeCap.Round)
      drawLine(GroundEmerald, Offset(cx - r * 0.22f, cy + r * 0.74f), Offset(cx + r * 0.22f, cy + r * 0.74f), strokeWidth = 2.2f, cap = StrokeCap.Round)
    }

    ComponentType.JUNCTION_NODE -> {
      val col = if (energized) SparkAmberGlow else Color(0xFF94A3B8)
      drawLine(col, Offset(cx - r * 0.95f, cy), Offset(cx + r * 0.95f, cy), strokeWidth = 2.4f)
      drawLine(col, Offset(cx, cy - r * 0.95f), Offset(cx, cy + r * 0.95f), strokeWidth = 2.4f)
      drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(cx - r * 0.38f, cy - r * 0.38f),
        size = Size(r * 0.76f, r * 0.76f),
        cornerRadius = CornerRadius(4f, 4f),
      )
      drawCircle(if (energized) SparkAmber else VoltCyan, radius = 4.2f, center = Offset(cx, cy))
    }

    ComponentType.TERMINAL_BLOCK -> {
      val count = component?.effectiveTerminalCount() ?: 4
      val isVertical = component?.rotatedVertical == true && !isPreview
      val housingBg = Color(0xFF0B0F17)
      val housingEdge = if (faulted) FaultCrimson else if (energized) SparkAmber else Color(0xFF334155)
      val busTint = if (energized) SparkAmberGlow.copy(alpha = 0.72f) else Color(0xFF64748B)
      val saddleCol = Color(0xFF94A3B8)
      val screwRimCol = Color(0xFFE2E8F0)
      val screwCoreCol = Color(0xFF94A3B8)
      val slotCol = Color(0xFF0F172A)

      if (!isVertical) {
        val bw = if (isPreview) r * 2.35f else size.width * 0.96f
        val bh = if (isPreview) r * 0.88f else (size.height * 0.86f).coerceAtLeast(18f)
        val left = cx - bw / 2f
        val top = cy - bh / 2f
        val earW = (bw * 0.075f).coerceIn(7f, 14f)
        val earH = bh * 0.72f
        val earTop = cy - earH / 2f

        // Left & right mounting ears with screw holes
        drawRoundRect(
          color = Color(0xFF151C28),
          topLeft = Offset(left, earTop),
          size = Size(earW + 3f, earH),
          cornerRadius = CornerRadius(3f, 3f),
        )
        drawRoundRect(
          color = Color(0xFF151C28),
          topLeft = Offset(left + bw - earW - 3f, earTop),
          size = Size(earW + 3f, earH),
          cornerRadius = CornerRadius(3f, 3f),
        )
        val holeR = (earW * 0.28f).coerceIn(2f, 3.6f)
        val leftHole = Offset(left + earW * 0.48f, cy)
        val rightHole = Offset(left + bw - earW * 0.48f, cy)
        drawCircle(color = Color(0xFF020617), radius = holeR, center = leftHole)
        drawCircle(color = Color(0xFF475569), radius = holeR, center = leftHole, style = Stroke(1f))
        drawCircle(color = Color(0xFF020617), radius = holeR, center = rightHole)
        drawCircle(color = Color(0xFF475569), radius = holeR, center = rightHole, style = Stroke(1f))

        // Main phenolic barrier strip housing
        val innerLeft = left + earW
        val innerW = (bw - earW * 2f).coerceAtLeast(16f)
        drawRoundRect(
          color = housingBg,
          topLeft = Offset(innerLeft, top),
          size = Size(innerW, bh),
          cornerRadius = CornerRadius(3.5f, 3.5f),
        )
        val saddleFill = if (energized) SparkAmberGlow.copy(alpha = 0.34f) else saddleCol.copy(alpha = 0.48f)
        val cellW = innerW / count.toFloat()
        val screwR = kotlin.math.min(cellW * 0.28f, bh * 0.19f).coerceIn(2.2f, 5.2f)
        val rowDy = bh * 0.23f

        for (i in 0 until count) {
          val bayLeft = innerLeft + i * cellW
          val tx = bayLeft + cellW * 0.5f

          // Metallic saddle bridge connecting dual-row screws (Upper <-> Lower per channel)
          val saddleW = (screwR * 1.95f).coerceAtMost(cellW * 0.70f)
          drawRoundRect(
            color = saddleFill,
            topLeft = Offset(tx - saddleW / 2f, cy - rowDy - screwR * 0.85f),
            size = Size(saddleW, (rowDy + screwR * 0.85f) * 2f),
            cornerRadius = CornerRadius(1.5f, 1.5f),
          )

          // Top & bottom Phillips terminal screws
          for (sy in floatArrayOf(cy - rowDy, cy + rowDy)) {
            drawCircle(color = screwCoreCol, radius = screwR, center = Offset(tx, sy))
            drawCircle(color = screwRimCol, radius = screwR, center = Offset(tx, sy), style = Stroke(1.1f))
            val cr = screwR * 0.56f
            drawLine(slotCol, Offset(tx - cr, sy), Offset(tx + cr, sy), strokeWidth = 1.2f, cap = StrokeCap.Round)
            drawLine(slotCol, Offset(tx, sy - cr), Offset(tx, sy + cr), strokeWidth = 1.2f, cap = StrokeCap.Round)
          }

          // Raised black insulating barrier divider between bays
          if (i < count - 1) {
            val divX = bayLeft + cellW
            drawLine(
              color = Color(0xFF273244),
              start = Offset(divX, top + 1.5f),
              end = Offset(divX, top + bh - 1.5f),
              strokeWidth = 2.2f,
            )
          }
        }

        // Translucent protective clear cover sheen + outer outline
        drawRoundRect(
          color = Color.White.copy(alpha = 0.07f),
          topLeft = Offset(innerLeft + 1f, top + 1f),
          size = Size(innerW - 2f, bh - 2f),
          cornerRadius = CornerRadius(3f, 3f),
        )
        drawLine(
          color = Color.White.copy(alpha = 0.24f),
          start = Offset(innerLeft + 4f, top + 2.5f),
          end = Offset(innerLeft + innerW - 4f, top + 2.5f),
          strokeWidth = 1.1f,
          cap = StrokeCap.Round,
        )
        drawRoundRect(
          color = housingEdge,
          topLeft = Offset(innerLeft, top),
          size = Size(innerW, bh),
          cornerRadius = CornerRadius(3.5f, 3.5f),
          style = Stroke(1.6f),
        )
      } else {
        val bw = (size.width * 0.86f).coerceAtLeast(18f)
        val bh = size.height * 0.96f
        val left = cx - bw / 2f
        val top = cy - bh / 2f
        val earH = (bh * 0.075f).coerceIn(7f, 14f)
        val earW = bw * 0.72f
        val earLeft = cx - earW / 2f

        // Top & bottom mounting ears with screw holes
        drawRoundRect(
          color = Color(0xFF151C28),
          topLeft = Offset(earLeft, top),
          size = Size(earW, earH + 3f),
          cornerRadius = CornerRadius(3f, 3f),
        )
        drawRoundRect(
          color = Color(0xFF151C28),
          topLeft = Offset(earLeft, top + bh - earH - 3f),
          size = Size(earW, earH + 3f),
          cornerRadius = CornerRadius(3f, 3f),
        )
        val holeR = (earH * 0.28f).coerceIn(2f, 3.6f)
        val topHole = Offset(cx, top + earH * 0.48f)
        val botHole = Offset(cx, top + bh - earH * 0.48f)
        drawCircle(color = Color(0xFF020617), radius = holeR, center = topHole)
        drawCircle(color = Color(0xFF475569), radius = holeR, center = topHole, style = Stroke(1f))
        drawCircle(color = Color(0xFF020617), radius = holeR, center = botHole)
        drawCircle(color = Color(0xFF475569), radius = holeR, center = botHole, style = Stroke(1f))

        // Main phenolic barrier strip housing
        val innerTop = top + earH
        val innerH = (bh - earH * 2f).coerceAtLeast(16f)
        drawRoundRect(
          color = housingBg,
          topLeft = Offset(left, innerTop),
          size = Size(bw, innerH),
          cornerRadius = CornerRadius(3.5f, 3.5f),
        )
        val saddleFill = if (energized) SparkAmberGlow.copy(alpha = 0.34f) else saddleCol.copy(alpha = 0.48f)
        val cellH = innerH / count.toFloat()
        val screwR = kotlin.math.min(cellH * 0.28f, bw * 0.19f).coerceIn(2.2f, 5.2f)
        val colDx = bw * 0.23f

        for (i in 0 until count) {
          val bayTop = innerTop + i * cellH
          val ty = bayTop + cellH * 0.5f

          val saddleH = (screwR * 1.95f).coerceAtMost(cellH * 0.70f)
          drawRoundRect(
            color = saddleFill,
            topLeft = Offset(cx - colDx - screwR * 0.85f, ty - saddleH / 2f),
            size = Size((colDx + screwR * 0.85f) * 2f, saddleH),
            cornerRadius = CornerRadius(1.5f, 1.5f),
          )

          for (sx in floatArrayOf(cx - colDx, cx + colDx)) {
            drawCircle(color = screwCoreCol, radius = screwR, center = Offset(sx, ty))
            drawCircle(color = screwRimCol, radius = screwR, center = Offset(sx, ty), style = Stroke(1.1f))
            val cr = screwR * 0.56f
            drawLine(slotCol, Offset(sx - cr, ty), Offset(sx + cr, ty), strokeWidth = 1.2f, cap = StrokeCap.Round)
            drawLine(slotCol, Offset(sx, ty - cr), Offset(sx, ty + cr), strokeWidth = 1.2f, cap = StrokeCap.Round)
          }

          if (i < count - 1) {
            val divY = bayTop + cellH
            drawLine(
              color = Color(0xFF273244),
              start = Offset(left + 1.5f, divY),
              end = Offset(left + bw - 1.5f, divY),
              strokeWidth = 2.2f,
            )
          }
        }

        drawRoundRect(
          color = Color.White.copy(alpha = 0.07f),
          topLeft = Offset(left + 1f, innerTop + 1f),
          size = Size(bw - 2f, innerH - 2f),
          cornerRadius = CornerRadius(3f, 3f),
        )
        drawLine(
          color = Color.White.copy(alpha = 0.24f),
          start = Offset(left + 2.5f, innerTop + 4f),
          end = Offset(left + 2.5f, innerTop + innerH - 4f),
          strokeWidth = 1.1f,
          cap = StrokeCap.Round,
        )
        drawRoundRect(
          color = housingEdge,
          topLeft = Offset(left, innerTop),
          size = Size(bw, innerH),
          cornerRadius = CornerRadius(3.5f, 3.5f),
          style = Stroke(1.6f),
        )
      }
    }

    ComponentType.NE555_DELAY_OFF,
    ComponentType.NE555_DELAY_ON,
    ComponentType.MONOSTABLE_TIMER -> {
      val outActive = runtimeState?.relayEnergized == true
      val bodyW = r * 2.15f
      val bodyH = r * 1.45f
      val pinCol = if (energized) VoltCyan else Color(0xFF64748B)
      for (i in 0..3) {
        val px = cx - bodyW * 0.36f + i * (bodyW * 0.24f)
        drawLine(pinCol, Offset(px, cy - bodyH * 0.72f), Offset(px, cy + bodyH * 0.72f), strokeWidth = 2.2f)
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
      drawCircle(pinCol, 2.5f, Offset(cx - bodyW * 0.36f, cy - bodyH * 0.28f))
      if (type == ComponentType.MONOSTABLE_TIMER) {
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
      for (i in 0 until 8) {
        val a = i * (PI.toFloat() / 4f)
        drawLine(
          color = if (energized) SparkAmber else Color(0xFF64748B),
          start = Offset(cx + cos(a) * drumR * 0.72f, cy + sin(a) * drumR * 0.72f),
          end = Offset(cx + cos(a) * drumR * 1.05f, cy + sin(a) * drumR * 1.05f),
          strokeWidth = (drumR * 0.2f).coerceAtLeast(2.6f),
          cap = StrokeCap.Round,
        )
      }
      drawCircle(Color(0xFF0F172A), drumR * 0.85f, Offset(cx, cy))
      drawCircle(
        color = if ((component?.currentGear ?: 0) == 0) GroundEmerald else if (energized) SparkAmberGlow else Color(0xFF64748B),
        radius = drumR * 0.85f,
        center = Offset(cx, cy),
        style = Stroke(2.2f),
      )
    }

    ComponentType.GEAR_INDICATOR -> {
      val bzW = r * 1.75f
      val bzH = r * 1.75f
      drawRoundRect(
        color = Color(0xFF020617),
        topLeft = Offset(cx - bzW / 2f, cy - bzH / 2f),
        size = Size(bzW, bzH),
        cornerRadius = CornerRadius(8f, 8f),
      )
      drawRoundRect(
        color = if (energized) VoltCyan else Color(0xFF475569),
        topLeft = Offset(cx - bzW / 2f, cy - bzH / 2f),
        size = Size(bzW, bzH),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(2.2f),
      )
      if (isPreview) {
        drawLine(GroundEmerald, Offset(cx - bzW * 0.2f, cy - bzH * 0.25f), Offset(cx - bzW * 0.2f, cy + bzH * 0.25f), strokeWidth = 2.4f)
        drawLine(GroundEmerald, Offset(cx - bzW * 0.2f, cy - bzH * 0.25f), Offset(cx + bzW * 0.2f, cy + bzH * 0.25f), strokeWidth = 2.4f)
        drawLine(GroundEmerald, Offset(cx + bzW * 0.2f, cy - bzH * 0.25f), Offset(cx + bzW * 0.2f, cy + bzH * 0.25f), strokeWidth = 2.4f)
      }
    }

    ComponentType.GEAR_UP_DOWN_SWITCH -> {
      drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = Offset(cx - r * 1.05f, cy - r * 0.85f),
        size = Size(r * 2.1f, r * 1.7f),
        cornerRadius = CornerRadius(6f, 6f),
      )
      if (isPreview) {
        drawRoundRect(
          color = VoltCyan.copy(alpha = 0.65f),
          topLeft = Offset(cx - r * 1.05f, cy - r * 0.85f),
          size = Size(r * 2.1f, r * 1.7f),
          cornerRadius = CornerRadius(6f, 6f),
          style = Stroke(1.8f),
        )
        drawLine(GroundEmerald, Offset(cx - r * 0.35f, cy - r * 0.18f), Offset(cx, cy - r * 0.5f), strokeWidth = 2.2f)
        drawLine(GroundEmerald, Offset(cx, cy - r * 0.5f), Offset(cx + r * 0.35f, cy - r * 0.18f), strokeWidth = 2.2f)
        drawLine(VoltCyan, Offset(cx - r * 0.35f, cy + r * 0.18f), Offset(cx, cy + r * 0.5f), strokeWidth = 2.2f)
        drawLine(VoltCyan, Offset(cx, cy + r * 0.5f), Offset(cx + r * 0.35f, cy + r * 0.18f), strokeWidth = 2.2f)
      }
    }

    ComponentType.VOLTMETER -> {
      val bezelW = if (isPreview) r * 2.1f else size.width * 0.92f
      val bezelH = if (isPreview) r * 1.45f else size.height * 0.90f
      drawRoundRect(
        color = Color(0xFF020617),
        topLeft = Offset(cx - bezelW / 2f, cy - bezelH / 2f),
        size = Size(bezelW, bezelH),
        cornerRadius = CornerRadius(7f, 7f),
      )
      drawRoundRect(
        color = if (faulted) FaultCrimson else if (energized) VoltCyan else Color(0xFF475569),
        topLeft = Offset(cx - bezelW / 2f, cy - bezelH / 2f),
        size = Size(bezelW, bezelH),
        cornerRadius = CornerRadius(7f, 7f),
        style = Stroke(2f),
      )
      if (isPreview) {
        drawLine(VoltCyan, Offset(cx - bezelW * 0.22f, cy - bezelH * 0.22f), Offset(cx, cy + bezelH * 0.24f), strokeWidth = 2.2f)
        drawLine(VoltCyan, Offset(cx, cy + bezelH * 0.24f), Offset(cx + bezelW * 0.22f, cy - bezelH * 0.22f), strokeWidth = 2.2f)
      }
    }

    ComponentType.VOLT_AMMETER -> {
      val bezelW = if (isPreview) r * 2.15f else size.width * 0.94f
      val bezelH = if (isPreview) r * 1.5f else size.height * 0.92f
      drawRoundRect(
        color = Color(0xFF020617),
        topLeft = Offset(cx - bezelW / 2f, cy - bezelH / 2f),
        size = Size(bezelW, bezelH),
        cornerRadius = CornerRadius(7f, 7f),
      )
      drawRoundRect(
        color = if (faulted) FaultCrimson else if (energized) SparkAmberGlow else Color(0xFF475569),
        topLeft = Offset(cx - bezelW / 2f, cy - bezelH / 2f),
        size = Size(bezelW, bezelH),
        cornerRadius = CornerRadius(7f, 7f),
        style = Stroke(2f),
      )
      drawLine(Color(0xFF1E293B), Offset(cx - bezelW * 0.42f, cy), Offset(cx + bezelW * 0.42f, cy), strokeWidth = 1.4f)
      if (isPreview) {
        drawLine(VoltCyan, Offset(cx - bezelW * 0.25f, cy - bezelH * 0.24f), Offset(cx + bezelW * 0.25f, cy - bezelH * 0.24f), strokeWidth = 2f)
        drawLine(SparkAmberGlow, Offset(cx - bezelW * 0.25f, cy + bezelH * 0.24f), Offset(cx + bezelW * 0.25f, cy + bezelH * 0.24f), strokeWidth = 2f)
      }
    }

    ComponentType.MULTIMETER -> {
      val bezelW = if (isPreview) r * 1.75f else size.width * 0.96f
      val bezelH = if (isPreview) r * 2.1f else size.height * 0.94f
      drawRoundRect(
        color = Color(0xFF020617),
        topLeft = Offset(cx - bezelW / 2f, cy - bezelH / 2f),
        size = Size(bezelW, bezelH),
        cornerRadius = CornerRadius(7f, 7f),
      )
      drawRoundRect(
        color = when {
          faulted -> FaultCrimson
          runtimeState?.continuityBeep == true -> GroundEmerald
          energized -> SparkAmberGlow
          else -> SparkAmber.copy(alpha = 0.6f)
        },
        topLeft = Offset(cx - bezelW / 2f, cy - bezelH / 2f),
        size = Size(bezelW, bezelH),
        cornerRadius = CornerRadius(7f, 7f),
        style = Stroke(2.2f),
      )
      val dialCenter = if (isPreview) Offset(cx, cy + bezelH * 0.18f) else Offset(cx + bezelW * 0.34f, cy + bezelH * 0.24f)
      val dialR = (size.minDimension * 0.14f).coerceAtLeast(4.5f)
      drawCircle(Color(0xFF1E293B), dialR, dialCenter)
      drawCircle(SparkAmber.copy(alpha = 0.65f), dialR, dialCenter, style = Stroke(1.3f))
      val angle = -2.2f + (component?.multimeterMode ?: MultimeterMode.DC_VOLTS).ordinal * 0.72f
      drawLine(
        color = SparkAmberGlow,
        start = dialCenter,
        end = Offset(dialCenter.x + cos(angle) * dialR * 0.85f, dialCenter.y + sin(angle) * dialR * 0.85f),
        strokeWidth = 1.8f,
        cap = StrokeCap.Round,
      )
    }

    ComponentType.TACHOMETER -> {
      val dialR = (size.minDimension * 0.45f).coerceAtLeast(8f)
      val rpm = runtimeState?.tachRpm ?: if (isPreview) 4500f else 0f
      val rpmFrac = (rpm / 12000f).coerceIn(0f, 1f)
      val redline = faulted
      drawCircle(Color(0xFF020617), dialR, Offset(cx, cy))
      drawCircle(
        color = when {
          redline -> FaultCrimson
          energized || isPreview -> VoltCyan
          else -> Color(0xFF475569)
        },
        radius = dialR,
        center = Offset(cx, cy),
        style = Stroke(2.2f),
      )
      val arcRadius = dialR * 0.82f
      val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)
      val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
      drawArc(
        color = if (energized || isPreview) VoltCyan.copy(alpha = 0.55f) else Color(0xFF334155),
        startAngle = 135f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(3f, cap = StrokeCap.Round),
      )
      drawArc(
        color = if (energized || isPreview) FaultCrimson else FaultCrimson.copy(alpha = 0.4f),
        startAngle = 315f,
        sweepAngle = 90f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(3f, cap = StrokeCap.Round),
      )
      if (!isPreview) {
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
      }
      val needleDeg = 135f + rpmFrac * 270f
      val needleRad = needleDeg * (PI.toFloat() / 180f)
      val needleColor = when {
        !energized && !isPreview -> Color(0xFF475569)
        redline -> FaultCrimson
        else -> SparkAmberGlow
      }
      drawLine(
        color = needleColor,
        start = Offset(cx, cy),
        end = Offset(cx + cos(needleRad) * dialR * 0.74f, cy + sin(needleRad) * dialR * 0.74f),
        strokeWidth = 2.4f,
        cap = StrokeCap.Round,
      )
      drawCircle(needleColor, 3f, Offset(cx, cy))
    }

    ComponentType.DIODE -> {
      val revBlocked = runtimeState?.meterPrimaryText == "BLOCKED"
      val col = when {
        faulted -> FaultCrimson
        revBlocked -> SparkAmber
        energized -> GroundEmerald
        else -> Color(0xFFCBD5E1)
      }
      val triHalfH = r * 0.7f
      val triLeftX = cx - r * 0.45f
      val triTipX = cx + r * 0.36f
      drawLine(col, Offset(cx - r * 1.15f, cy), Offset(triLeftX, cy), strokeWidth = 2.4f)
      drawLine(col, Offset(triTipX, cy), Offset(cx + r * 1.15f, cy), strokeWidth = 2.4f)
      val tri = Path().apply {
        moveTo(triLeftX, cy - triHalfH)
        lineTo(triTipX, cy)
        lineTo(triLeftX, cy + triHalfH)
        close()
      }
      if (energized || revBlocked || isPreview) {
        drawPath(tri, color = col.copy(alpha = 0.25f))
      }
      drawPath(tri, color = col, style = Stroke(2.2f, join = StrokeJoin.Round))
      drawLine(
        color = if (revBlocked) FaultCrimson else col,
        start = Offset(triTipX, cy - triHalfH),
        end = Offset(triTipX, cy + triHalfH),
        strokeWidth = 3.4f,
        cap = StrokeCap.Round,
      )
    }
  }
  }
}

private fun DrawScope.drawArrowTriangle(
  cx: Float,
  cy: Float,
  radius: Float,
  pointRight: Boolean,
  color: Color,
  filled: Boolean,
) {
  val dir = if (pointRight) 1f else -1f
  val p = Path().apply {
    moveTo(cx + dir * radius, cy)
    lineTo(cx - dir * radius * 0.65f, cy - radius * 0.78f)
    lineTo(cx - dir * radius * 0.65f, cy + radius * 0.78f)
    close()
  }
  if (filled) {
    drawPath(p, color = color)
  } else {
    drawPath(p, color = color, style = Stroke(1.8f, join = StrokeJoin.Round))
  }
}

private fun DrawScope.drawBeamIcon(
  cx: Float,
  cy: Float,
  radius: Float,
  color: Color,
  isDipped: Boolean,
) {
  // D-shaped reflector lens on right, beam rays extending left (standard ISO high/low beam emblem)
  val domeLeft = cx - radius * 0.05f
  val domePath = Path().apply {
    moveTo(domeLeft, cy - radius * 0.68f)
    cubicTo(
      cx + radius * 0.9f,
      cy - radius * 0.68f,
      cx + radius * 0.9f,
      cy + radius * 0.68f,
      domeLeft,
      cy + radius * 0.68f,
    )
    close()
  }
  drawPath(domePath, color = color.copy(alpha = 0.22f))
  drawPath(domePath, color = color, style = Stroke(2f, join = StrokeJoin.Round))
  val rayDy = if (isDipped) radius * 0.26f else 0f
  for (i in -1..1) {
    val ry = cy + i * radius * 0.42f
    drawLine(
      color = color,
      start = Offset(domeLeft - radius * 0.18f, ry),
      end = Offset(domeLeft - radius * 0.85f, ry + rayDy),
      strokeWidth = 2.1f,
      cap = StrokeCap.Round,
    )
  }
}
