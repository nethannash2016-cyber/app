package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.example.model.GearShiftPress
import com.example.model.HarnessDocument
import com.example.model.WireColor
import com.example.sim.SignalKind
import com.example.sim.SimulationSnapshot
import com.example.sim.WireHealthStatus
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
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun SchematicCanvas(
  document: HarnessDocument,
  snapshot: SimulationSnapshot,
  animTimeProvider: () -> Float,
  editorMode: EditorMode,
  selectedComponentId: String?,
  selectedWireId: String?,
  groupSelectionIds: Set<String> = emptySet(),
  activeWireColorChoice: WireColor?,
  panOffset: Offset,
  zoomScale: Float,
  onPanZoomChange: (Offset, Float) -> Unit,
  onSelectComponent: (String?) -> Unit,
  onSelectWire: (String?) -> Unit,
  onToggleGroupMember: (String) -> Unit = {},
  onToggleComponentAction: (String) -> Unit,
  onPushButtonPress: (String, Boolean) -> Unit,
  onTriggerGearSwitch: (String, GearShiftPress) -> Unit = { _, _ -> },
  onMoveComponent: (String, Float, Float, Boolean) -> Unit,
  onAddWire: (String, String, String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val wirePath = remember { Path() }
  val previewPath = remember { Path() }
  val stripeDashEffect = remember(zoomScale) {
    PathEffect.dashPathEffect(floatArrayOf(10f * zoomScale, 12f * zoomScale))
  }
  val previewDashEffect = remember {
    PathEffect.dashPathEffect(floatArrayOf(14f, 8f))
  }

  var wireDrag by remember { mutableStateOf<WireDragState?>(null) }
  var tapWireSource by remember { mutableStateOf<Pair<String, String>?>(null) }

  val compMap = remember(document.components) { document.components.associateBy { it.id } }

  fun findClosestPin(worldX: Float, worldY: Float, excludeCompId: String? = null, excludePinId: String? = null): Pair<String, String>? {
    var bestDist = 34f
    var best: Pair<String, String>? = null
    for (c in document.components) {
      for (p in ComponentPinCatalog.pinsFor(c)) {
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

  val latestPan by rememberUpdatedState(panOffset)
  val latestZoom by rememberUpdatedState(zoomScale)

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
          val curZoom = latestZoom
          val curPan = latestPan
          val newZoom = (curZoom * zoom).coerceIn(0.25f, 2.50f)
          val zoomFactor = newZoom / curZoom
          val newPan = (curPan - centroid) * zoomFactor + centroid + pan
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

      // Draw dashed bounding frames around persistent groups & active Group Mode selection
      val groupDash = previewDashEffect
      val groupedClusters = document.components.filter { it.groupId != null }.groupBy { it.groupId }
      groupedClusters.values.forEach { members ->
        if (members.size >= 2) {
          val minX = members.minOf { it.x } - 10f
          val minY = members.minOf { it.y } - 10f
          val maxX = members.maxOf { it.x + it.type.widthDp } + 10f
          val maxY = members.maxOf { it.y + it.type.heightDp } + 10f
          val sx = panOffset.x + minX * pxPerDp
          val sy = panOffset.y + minY * pxPerDp
          val sw = (maxX - minX) * pxPerDp
          val sh = (maxY - minY) * pxPerDp
          drawRoundRect(
            color = VoltCyan.copy(alpha = 0.06f),
            topLeft = Offset(sx, sy),
            size = Size(sw, sh),
            cornerRadius = CornerRadius(14f * zoomScale, 14f * zoomScale),
          )
          drawRoundRect(
            color = VoltCyan.copy(alpha = 0.45f),
            topLeft = Offset(sx, sy),
            size = Size(sw, sh),
            cornerRadius = CornerRadius(14f * zoomScale, 14f * zoomScale),
            style = Stroke(width = 1.8f * zoomScale, pathEffect = groupDash),
          )
        }
      }
      if (groupSelectionIds.size >= 2) {
        val selMembers = document.components.filter { it.id in groupSelectionIds }
        if (selMembers.size >= 2) {
          val minX = selMembers.minOf { it.x } - 14f
          val minY = selMembers.minOf { it.y } - 14f
          val maxX = selMembers.maxOf { it.x + it.type.widthDp } + 14f
          val maxY = selMembers.maxOf { it.y + it.type.heightDp } + 14f
          val sx = panOffset.x + minX * pxPerDp
          val sy = panOffset.y + minY * pxPerDp
          val sw = (maxX - minX) * pxPerDp
          val sh = (maxY - minY) * pxPerDp
          drawRoundRect(
            color = GroundEmerald.copy(alpha = 0.08f),
            topLeft = Offset(sx, sy),
            size = Size(sw, sh),
            cornerRadius = CornerRadius(16f * zoomScale, 16f * zoomScale),
          )
          drawRoundRect(
            color = GroundEmerald.copy(alpha = 0.72f),
            topLeft = Offset(sx, sy),
            size = Size(sw, sh),
            cornerRadius = CornerRadius(16f * zoomScale, 16f * zoomScale),
            style = Stroke(width = 2.4f * zoomScale, pathEffect = groupDash),
          )
        }
      }

      val hasAnimatedOverlay = snapshot.wireStates.values.any {
        (it.energized && it.currentAmps > 0.05f) ||
          it.healthStatus == WireHealthStatus.RUNNING_HOT ||
          it.healthStatus == WireHealthStatus.OVERLOAD_CRITICAL ||
          it.healthStatus == WireHealthStatus.SHORT_CIRCUIT
      }
      val animTimeSec = if (hasAnimatedOverlay) animTimeProvider() else 0f
      val thermalPulse = (0.5f + 0.5f * sin(2.0 * PI * 2.2 * animTimeSec)).toFloat()

      for (w in document.wires) {
        val fc = compMap[w.fromComponentId] ?: continue
        val tc = compMap[w.toComponentId] ?: continue
        val (wx1, wy1) = ComponentPinCatalog.pinOffset(fc, w.fromPinId)
        val (wx2, wy2) = ComponentPinCatalog.pinOffset(tc, w.toPinId)

        val p1x = panOffset.x + wx1 * pxPerDp
        val p1y = panOffset.y + wy1 * pxPerDp
        val p2x = panOffset.x + wx2 * pxPerDp
        val p2y = panOffset.y + wy2 * pxPerDp
        val midX = (p1x + p2x) / 2f

        wirePath.reset()
        wirePath.moveTo(p1x, p1y)
        wirePath.lineTo(midX, p1y)
        wirePath.lineTo(midX, p2y)
        wirePath.lineTo(p2x, p2y)

        val wState = snapshot.wireStates[w.id]
        val isSel = w.id == selectedWireId
        val gaugeScale = w.gauge.strokeScale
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
            style = Stroke(width = 11f * gaugeScale * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
        }

        when (wState?.healthStatus) {
          WireHealthStatus.SHORT_CIRCUIT, WireHealthStatus.OVERLOAD_CRITICAL -> {
            drawPath(
              path = wirePath,
              color = FaultCrimson.copy(alpha = 0.35f + 0.35f * thermalPulse),
              style = Stroke(width = (10.5f * gaugeScale) * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
          }
          WireHealthStatus.RUNNING_HOT -> {
            drawPath(
              path = wirePath,
              color = Color(0xFFF97316).copy(alpha = 0.32f + 0.28f * thermalPulse),
              style = Stroke(width = (9.5f * gaugeScale) * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
          }
          WireHealthStatus.WIRING_ISSUE -> {
            drawPath(
              path = wirePath,
              color = SparkAmber.copy(alpha = 0.36f),
              style = Stroke(width = (8.5f * gaugeScale) * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
          }
          else -> if (wState?.energized == true) {
            drawPath(
              path = wirePath,
              color = glowColor.copy(alpha = 0.25f),
              style = Stroke(width = 7.5f * gaugeScale * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
          }
        }

        drawPath(
          path = wirePath,
          color = if (wState?.isFaultShort == true || wState?.healthStatus == WireHealthStatus.OVERLOAD_CRITICAL) {
            FaultCrimson
          } else {
            baseWireColor.copy(alpha = if (wState?.energized == true) 1f else 0.75f)
          },
          style = Stroke(width = 3.2f * gaugeScale * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        w.wireColor.stripeHex?.let { stripe ->
          drawPath(
            path = wirePath,
            color = Color(stripe),
            style = Stroke(
              width = 1.8f * gaugeScale * zoomScale,
              pathEffect = stripeDashEffect,
            ),
          )
        }

        if (wState != null && wState.energized && wState.currentAmps > 0.05f) {
          val speed = (0.35f + wState.currentAmps * 0.08f).coerceAtMost(1.8f)
          val rawPhase = (animTimeSec * speed) % 1f
          val phase = if (wState.flowReversed) 1f - rawPhase else rawPhase

          val seg1 = kotlin.math.abs(midX - p1x)
          val seg2 = kotlin.math.abs(p2y - p1y)
          val seg3 = kotlin.math.abs(p2x - midX)
          val totalLen = seg1 + seg2 + seg3
          if (totalLen > 0.001f) {
            for (bead in 0 until 3) {
              val t = (phase + bead / 3f) % 1f
              val target = t * totalLen
              val dotPos = when {
                target <= seg1 -> {
                  val frac = if (seg1 > 0.001f) target / seg1 else 0f
                  Offset(p1x + (midX - p1x) * frac, p1y)
                }
                target <= seg1 + seg2 -> {
                  val frac = if (seg2 > 0.001f) (target - seg1) / seg2 else 0f
                  Offset(midX, p1y + (p2y - p1y) * frac)
                }
                else -> {
                  val frac = if (seg3 > 0.001f) (target - seg1 - seg2) / seg3 else 0f
                  Offset(midX + (p2x - midX) * frac, p2y)
                }
              }
              drawCircle(color = Color.White, radius = 3.4f * zoomScale, center = dotPos)
              drawCircle(color = glowColor, radius = 5.4f * zoomScale, center = dotPos, alpha = 0.55f)
            }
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
        previewPath.reset()
        previewPath.moveTo(p1.x, p1.y)
        previewPath.lineTo(midX, p1.y)
        previewPath.lineTo(midX, p2.y)
        previewPath.lineTo(p2.x, p2.y)
        val dragColor = activeWireColorChoice?.let { Color(it.hex) } ?: SparkAmberGlow
        drawPath(
          path = previewPath,
          color = dragColor,
          style = Stroke(
            width = 3.5f * zoomScale,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = previewDashEffect,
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
        key(comp.id) {
          ComponentNodeCard(
            component = comp,
            runtimeState = snapshot.componentStates[comp.id],
            pinStates = snapshot.pinStates,
            isSelected = comp.id == selectedComponentId,
            isGroupSelected = comp.id in groupSelectionIds,
            editorMode = editorMode,
            animTimeProvider = animTimeProvider,
            engineRpm = snapshot.engineRpm,
            hoveredPinTarget = wireDrag?.hoveredTarget,
            tapWireSourcePin = tapWireSource,
            onSelect = { onSelectComponent(comp.id) },
            onToggleGroupMember = { onToggleGroupMember(comp.id) },
            onToggleAction = { onToggleComponentAction(comp.id) },
            onPushButtonPress = { pressed -> onPushButtonPress(comp.id, pressed) },
            onGearShiftPress = { dir -> onTriggerGearSwitch(comp.id, dir) },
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
