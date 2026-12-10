package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.example.model.ComponentPinCatalog
import com.example.model.HarnessDocument
import com.example.model.WireColor
import com.example.sim.SignalKind
import com.example.sim.SimulationSnapshot
import com.example.ui.EditorMode
import com.example.ui.WireDragState
import com.example.ui.theme.BlueprintGridMajor
import com.example.ui.theme.BlueprintGridMinor
import com.example.ui.theme.BlueprintVoid
import com.example.ui.theme.CdiViolet
import com.example.ui.theme.FaultCrimson
import com.example.ui.theme.GroundEmerald
import com.example.ui.theme.SparkAmber
import com.example.ui.theme.SparkAmberGlow
import com.example.ui.theme.VoltCyan
import kotlin.math.hypot

@Composable
fun SchematicCanvas(
  document: HarnessDocument,
  snapshot: SimulationSnapshot,
  editorMode: EditorMode,
  selectedComponentId: String?,
  selectedWireId: String?,
  activeWireColorChoice: WireColor?,
  panOffset: Offset,
  zoomScale: Float,
  onPanZoomChange: (Offset, Float) -> Unit,
  onSelectComponent: (String?) -> Unit,
  onSelectWire: (String?) -> Unit,
  onToggleComponentAction: (String) -> Unit,
  onPushButtonPress: (String, Boolean) -> Unit,
  onMoveComponent: (String, Float, Float, Boolean) -> Unit,
  onAddWire: (String, String, String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val animTimeSec = snapshot.simTimeSec

  var wireDrag by remember { mutableStateOf<WireDragState?>(null) }
  var tapWireSource by remember { mutableStateOf<Pair<String, String>?>(null) }

  val compMap = remember(document.components) { document.components.associateBy { it.id } }

  fun findClosestPin(worldX: Float, worldY: Float, excludeCompId: String? = null, excludePinId: String? = null): Pair<String, String>? {
    var bestDist = 34f
    var best: Pair<String, String>? = null
    for (c in document.components) {
      for (p in ComponentPinCatalog.pinsFor(c.type)) {
        if (c.id == excludeCompId && p.id == excludePinId) continue
        val (px, py) = ComponentPinCatalog.pinOffset(c, p.id)
        val d = hypot(px - worldX, py - worldY)
        if (d < bestDist) {
          bestDist = d
          best = c.id to p.id
        }
      }
    }
    return best
  }

  fun findClosestWire(worldX: Float, worldY: Float): String? {
    var bestDist = 20f
    var bestId: String? = null
    for (w in document.wires) {
      val fc = compMap[w.fromComponentId] ?: continue
      val tc = compMap[w.toComponentId] ?: continue
      val (x1, y1) = ComponentPinCatalog.pinOffset(fc, w.fromPinId)
      val (x2, y2) = ComponentPinCatalog.pinOffset(tc, w.toPinId)
      val midX = (x1 + x2) / 2f
      val d1 = distPointToSegment(worldX, worldY, x1, y1, midX, y1)
      val d2 = distPointToSegment(worldX, worldY, midX, y1, midX, y2)
      val d3 = distPointToSegment(worldX, worldY, midX, y2, x2, y2)
      val d = minOf(d1, d2, d3)
      if (d < bestDist) {
        bestDist = d
        bestId = w.id
      }
    }
    return bestId
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(BlueprintVoid)
      .testTag("schematic_canvas")
      .pointerInput(panOffset, zoomScale, document.wires) {
        detectTapGestures { tapOffset ->
          val worldX = (tapOffset.x - panOffset.x) / (zoomScale * density.density)
          val worldY = (tapOffset.y - panOffset.y) / (zoomScale * density.density)
          val hitWire = findClosestWire(worldX, worldY)
          if (hitWire != null) {
            onSelectWire(hitWire)
          } else {
            onSelectComponent(null)
            onSelectWire(null)
            tapWireSource = null
          }
        }
      }
      .pointerInput(Unit) {
        detectTransformGestures { centroid, pan, zoom, _ ->
          val newZoom = (zoomScale * zoom).coerceIn(0.38f, 2.0f)
          val zoomFactor = newZoom / zoomScale
          val newPan = (panOffset - centroid) * zoomFactor + centroid + pan
          onPanZoomChange(newPan, newZoom)
        }
      }
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val pxPerDp = density.density * zoomScale

      val minorStep = 20f * pxPerDp
      val majorStep = 100f * pxPerDp
      if (minorStep > 6f) {
        var gx = ((panOffset.x % minorStep) + minorStep) % minorStep
        while (gx < size.width) {
          drawLine(BlueprintGridMinor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
          gx += minorStep
        }
        var gy = ((panOffset.y % minorStep) + minorStep) % minorStep
        while (gy < size.height) {
          drawLine(BlueprintGridMinor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
          gy += minorStep
        }
      }
      var mx = ((panOffset.x % majorStep) + majorStep) % majorStep
      while (mx < size.width) {
        drawLine(BlueprintGridMajor, Offset(mx, 0f), Offset(mx, size.height), strokeWidth = 1.4f)
        mx += majorStep
      }
      var my = ((panOffset.y % majorStep) + majorStep) % majorStep
      while (my < size.height) {
        drawLine(BlueprintGridMajor, Offset(0f, my), Offset(size.width, my), strokeWidth = 1.4f)
        my += majorStep
      }

      for (w in document.wires) {
        val fc = compMap[w.fromComponentId] ?: continue
        val tc = compMap[w.toComponentId] ?: continue
        val (wx1, wy1) = ComponentPinCatalog.pinOffset(fc, w.fromPinId)
        val (wx2, wy2) = ComponentPinCatalog.pinOffset(tc, w.toPinId)

        val p1 = Offset(panOffset.x + wx1 * pxPerDp, panOffset.y + wy1 * pxPerDp)
        val p2 = Offset(panOffset.x + wx2 * pxPerDp, panOffset.y + wy2 * pxPerDp)
        val midX = (p1.x + p2.x) / 2f

        val wirePath = Path().apply {
          moveTo(p1.x, p1.y)
          lineTo(midX, p1.y)
          lineTo(midX, p2.y)
          lineTo(p2.x, p2.y)
        }

        val wState = snapshot.wireStates[w.id]
        val isSel = w.id == selectedWireId
        val baseWireColor = Color(w.wireColor.hex)
        val glowColor = when (wState?.signalKind) {
          SignalKind.FAULT_SHORT -> FaultCrimson
          SignalKind.HV_CDI_PULSE -> CdiViolet
          SignalKind.AC_STATOR -> VoltCyan
          SignalKind.PULSED_FLASHER -> SparkAmberGlow
          SignalKind.DC_POWER -> SparkAmber
          SignalKind.GROUND -> GroundEmerald
          else -> baseWireColor
        }

        if (isSel) {
          drawPath(
            path = wirePath,
            color = SparkAmberGlow.copy(alpha = 0.45f),
            style = Stroke(width = 11f * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
        }

        if (wState?.energized == true) {
          drawPath(
            path = wirePath,
            color = glowColor.copy(alpha = 0.25f),
            style = Stroke(width = 7.5f * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
        }

        drawPath(
          path = wirePath,
          color = if (wState?.isFaultShort == true) FaultCrimson else baseWireColor.copy(alpha = if (wState?.energized == true) 1f else 0.75f),
          style = Stroke(width = 3.2f * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        w.wireColor.stripeHex?.let { stripe ->
          drawPath(
            path = wirePath,
            color = Color(stripe),
            style = Stroke(
              width = 1.8f * zoomScale,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * zoomScale, 12f * zoomScale)),
            ),
          )
        }

        if (wState != null && wState.energized && wState.currentAmps > 0.05f) {
          val speed = (0.35f + wState.currentAmps * 0.08f).coerceAtMost(1.8f)
          val rawPhase = (animTimeSec * speed) % 1f
          val phase = if (wState.flowReversed) 1f - rawPhase else rawPhase

          val pts = listOf(p1, Offset(midX, p1.y), Offset(midX, p2.y), p2)
          for (bead in 0 until 3) {
            val t = (phase + bead / 3f) % 1f
            val dotPos = samplePolyline(pts, t)
            drawCircle(color = Color.White, radius = 3.4f * zoomScale, center = dotPos)
            drawCircle(color = glowColor, radius = 5.4f * zoomScale, center = dotPos, alpha = 0.55f)
          }
        }
      }

      wireDrag?.let { drag ->
        val p1 = Offset(panOffset.x + drag.startWorldX * pxPerDp, panOffset.y + drag.startWorldY * pxPerDp)
        val p2 = if (drag.hoveredTarget != null) {
          val tc = compMap[drag.hoveredTarget.first]
          val (tx, ty) = if (tc != null) ComponentPinCatalog.pinOffset(tc, drag.hoveredTarget.second)
          else drag.currentWorldX to drag.currentWorldY
          Offset(panOffset.x + tx * pxPerDp, panOffset.y + ty * pxPerDp)
        } else {
          Offset(panOffset.x + drag.currentWorldX * pxPerDp, panOffset.y + drag.currentWorldY * pxPerDp)
        }
        val midX = (p1.x + p2.x) / 2f
        val previewPath = Path().apply {
          moveTo(p1.x, p1.y)
          lineTo(midX, p1.y)
          lineTo(midX, p2.y)
          lineTo(p2.x, p2.y)
        }
        val dragColor = activeWireColorChoice?.let { Color(it.hex) } ?: SparkAmberGlow
        drawPath(
          path = previewPath,
          color = dragColor,
          style = Stroke(
            width = 3.5f * zoomScale,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f)),
          ),
        )
      }
    }

    Box(
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
          translationX = panOffset.x
          translationY = panOffset.y
          scaleX = zoomScale
          scaleY = zoomScale
          transformOrigin = TransformOrigin(0f, 0f)
        }
    ) {
      document.components.forEach { comp ->
        ComponentNodeCard(
          component = comp,
          runtimeState = snapshot.componentStates[comp.id],
          pinStates = snapshot.pinStates,
          isSelected = comp.id == selectedComponentId,
          editorMode = editorMode,
          animTimeSec = animTimeSec,
          engineRpm = snapshot.engineRpm,
          hoveredPinTarget = wireDrag?.hoveredTarget,
          tapWireSourcePin = tapWireSource,
          onSelect = { onSelectComponent(comp.id) },
          onToggleAction = { onToggleComponentAction(comp.id) },
          onPushButtonPress = { pressed -> onPushButtonPress(comp.id, pressed) },
          onMoveDrag = { dx, dy, end -> onMoveComponent(comp.id, dx, dy, end) },
          onPinDragStart = { pinId, sx, sy ->
            tapWireSource = null
            wireDrag = WireDragState(
              fromComponentId = comp.id,
              fromPinId = pinId,
              startWorldX = sx,
              startWorldY = sy,
              currentWorldX = sx,
              currentWorldY = sy,
            )
          },
          onPinDragDelta = { dx, dy ->
            wireDrag = wireDrag?.let { cur ->
              val nx = cur.currentWorldX + dx
              val ny = cur.currentWorldY + dy
              val hovered = findClosestPin(nx, ny, cur.fromComponentId, cur.fromPinId)
              cur.copy(currentWorldX = nx, currentWorldY = ny, hoveredTarget = hovered)
            }
          },
          onPinDragEnd = {
            wireDrag?.let { drag ->
              val target = drag.hoveredTarget ?: findClosestPin(
                drag.currentWorldX,
                drag.currentWorldY,
                drag.fromComponentId,
                drag.fromPinId,
              )
              if (target != null) {
                onAddWire(drag.fromComponentId, drag.fromPinId, target.first, target.second)
              }
            }
            wireDrag = null
          },
          onPinTap = { pinId ->
            val src = tapWireSource
            if (src == null) {
              tapWireSource = comp.id to pinId
            } else if (src.first == comp.id && src.second == pinId) {
              tapWireSource = null
            } else {
              onAddWire(src.first, src.second, comp.id, pinId)
              tapWireSource = null
            }
          },
        )
      }
    }
  }
}

private fun samplePolyline(pts: List<Offset>, t: Float): Offset {
  var totalLen = 0f
  val segLens = FloatArray(pts.size - 1)
  for (i in 0 until pts.size - 1) {
    val l = hypot(pts[i + 1].x - pts[i].x, pts[i + 1].y - pts[i].y)
    segLens[i] = l
    totalLen += l
  }
  if (totalLen <= 0.001f) return pts.first()
  var target = t * totalLen
  for (i in segLens.indices) {
    val l = segLens[i]
    if (target <= l || i == segLens.lastIndex) {
      val frac = if (l > 0.001f) (target / l).coerceIn(0f, 1f) else 0f
      return Offset(
        pts[i].x + (pts[i + 1].x - pts[i].x) * frac,
        pts[i].y + (pts[i + 1].y - pts[i].y) * frac,
      )
    }
    target -= l
  }
  return pts.last()
}

private fun distPointToSegment(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
  val dx = x2 - x1
  val dy = y2 - y1
  val lenSq = dx * dx + dy * dy
  if (lenSq < 0.0001f) return hypot(px - x1, py - y1)
  val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
  val projX = x1 + t * dx
  val projY = y1 + t * dy
  return hypot(px - projX, py - projY)
}
