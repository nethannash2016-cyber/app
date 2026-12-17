package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ComponentPinCatalog
import com.example.model.GearShiftPress
import com.example.model.HarnessDocument
import com.example.model.PinSide
import com.example.model.PlacedComponent
import com.example.model.WireColor
import com.example.model.WireConnection
import com.example.model.WirePoint
import com.example.model.computeHorizontalWireCrossings
import com.example.model.orthogonalizeAnchors
import com.example.model.resolveDocumentWirePolylines
import com.example.model.resolveWirePolylinesDuringDrag
import com.example.sim.SignalKind
import com.example.sim.SimulationSnapshot
import com.example.sim.WireHealthStatus
import com.example.sim.WireRuntimeState
import com.example.ui.EditorMode
import com.example.ui.WireDragState
import com.example.ui.theme.BlueprintBorder
import com.example.ui.theme.BlueprintGridMajor
import com.example.ui.theme.BlueprintGridMinor
import com.example.ui.theme.BlueprintSurface
import com.example.ui.theme.BlueprintSurfaceElevated
import com.example.ui.theme.BlueprintVoid
import com.example.ui.theme.CdiViolet
import com.example.ui.theme.FaultCrimson
import com.example.ui.theme.GroundEmerald
import com.example.ui.theme.SparkAmber
import com.example.ui.theme.SparkAmberGlow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoltCyan
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private data class WireHandleDragState(
  val wireId: String,
  val handleKey: String,
  val activePointIndex: Int,
  val isSegmentSlide: Boolean = false,
  val slideHorizontal: Boolean = false,
  val slideEndPointIndex: Int = -1,
  val draftWaypoints: List<WirePoint>,
  val currentX: Float,
  val currentY: Float,
)

private data class AlignmentGuide(
  val isVertical: Boolean,
  val coord: Float,
  val spanStart: Float,
  val spanEnd: Float,
  val isPinMatch: Boolean,
)

private data class SmartSnapResult(
  val dxDp: Float,
  val dyDp: Float,
  val guides: List<AlignmentGuide>,
)

private data class ActiveComponentMoveDrag(
  val primaryComponentId: String,
  val movingIds: Set<String>,
  val anchorComponents: List<PlacedComponent>,
  val deltaXDp: Float = 0f,
  val deltaYDp: Float = 0f,
  val guides: List<AlignmentGuide> = emptyList(),
  val committed: Boolean = false,
)

private data class BridgeOverlayDraw(
  val path: Path,
  val wire: WireConnection,
  val wireState: WireRuntimeState?,
  val isSelected: Boolean,
  val gaugeScale: Float,
  val baseColor: Color,
  val glowColor: Color,
)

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
  onTransformStart: () -> Unit = {},
  onResizeComponent: (String, Float) -> Unit = { _, _ -> },
  selectedWaypointIndex: Int? = null,
  onSelectWaypoint: (Int?) -> Unit = {},
  onCommitWireWaypoints: (String, List<WirePoint>) -> Unit = { _, _ -> },
  onAddWire: (String, String, String, String, List<WirePoint>) -> Unit,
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
  var tapWireWaypoints by remember { mutableStateOf<List<WirePoint>>(emptyList()) }
  var wireHandleDrag by remember { mutableStateOf<WireHandleDragState?>(null) }
  val activeMoveDragState = remember { mutableStateOf<ActiveComponentMoveDrag?>(null) }

  LaunchedEffect(editorMode) {
    activeMoveDragState.value = null
    if (editorMode != EditorMode.WIRE) {
      tapWireSource = null
      tapWireWaypoints = emptyList()
    }
  }
  LaunchedEffect(document.components) {
    val cur = activeMoveDragState.value
    if (cur != null && cur.committed && document.components !== cur.anchorComponents) {
      activeMoveDragState.value = null
    }
  }
  LaunchedEffect(selectedWireId) {
    wireHandleDrag = null
  }

  val compMap = remember(document.components) { document.components.associateBy { it.id } }
  val resolvedWirePolylines = remember(document.wires, compMap, wireHandleDrag) {
    val drafts = wireHandleDrag?.let { mapOf(it.wireId to it.draftWaypoints) } ?: emptyMap()
    resolveDocumentWirePolylines(
      wires = document.wires,
      compMap = compMap,
      activeDrafts = drafts,
      skipDeconflictWireId = wireHandleDrag?.wireId,
    )
  }
  val cachedResolvedWires = remember(document.wires, resolvedWirePolylines) {
    val pairs = ArrayList<Pair<WireConnection, List<WirePoint>>>(document.wires.size)
    val polylines = ArrayList<List<WirePoint>>(document.wires.size)
    for (w in document.wires) {
      val pts = resolvedWirePolylines[w.id] ?: continue
      if (pts.size < 2) continue
      pairs.add(w to pts)
      polylines.add(pts)
    }
    val crossings = polylines.indices.map { idx ->
      computeHorizontalWireCrossings(idx, polylines)
    }
    pairs to crossings
  }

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

  fun findClosestWire(
    worldX: Float,
    worldY: Float,
    wires: List<WireConnection>,
    curCompMap: Map<String, PlacedComponent>,
    polylines: Map<String, List<WirePoint>>,
  ): String? {
    var bestDist = 20f
    var bestId: String? = null
    for (w in wires) {
      val fc = curCompMap[w.fromComponentId] ?: continue
      val tc = curCompMap[w.toComponentId] ?: continue
      val pts = polylines[w.id] ?: w.polylinePoints(fc, tc)
      for (i in 0 until pts.size - 1) {
        val d = distPointToSegment(worldX, worldY, pts[i].x, pts[i].y, pts[i + 1].x, pts[i + 1].y)
        if (d < bestDist) {
          bestDist = d
          bestId = w.id
        }
      }
    }
    return bestId
  }

  val latestPan by rememberUpdatedState(panOffset)
  val latestZoom by rememberUpdatedState(zoomScale)
  val latestEditorMode by rememberUpdatedState(editorMode)
  val latestDocument by rememberUpdatedState(document)
  val latestCompMap by rememberUpdatedState(compMap)
  val latestResolvedWirePolylines by rememberUpdatedState(resolvedWirePolylines)
  val latestSelectedComponentId by rememberUpdatedState(selectedComponentId)
  val latestGroupSelectionIds by rememberUpdatedState(groupSelectionIds)

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(BlueprintVoid)
      .testTag("schematic_canvas")
      .pointerInput(Unit) {
        detectTapGestures { tapOffset ->
          val curPan = latestPan
          val curZoom = latestZoom
          val worldX = (tapOffset.x - curPan.x) / (curZoom * density.density)
          val worldY = (tapOffset.y - curPan.y) / (curZoom * density.density)
          if (latestEditorMode == EditorMode.WIRE && tapWireSource != null) {
            tapWireWaypoints = tapWireWaypoints + WirePoint(
              x = (worldX * 2f).roundToInt() / 2f,
              y = (worldY * 2f).roundToInt() / 2f,
            )
            return@detectTapGestures
          }
          val hitWire = findClosestWire(
            worldX = worldX,
            worldY = worldY,
            wires = latestDocument.wires,
            curCompMap = latestCompMap,
            polylines = latestResolvedWirePolylines,
          )
          if (hitWire != null) {
            onSelectWire(hitWire)
          } else {
            onSelectComponent(null)
            onSelectWire(null)
            onSelectWaypoint(null)
            tapWireSource = null
            tapWireWaypoints = emptyList()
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
      val subStep = 10f * pxPerDp
      val majorStep = 100f * pxPerDp
      if (subStep >= 10f) {
        val subColor = BlueprintGridMinor.copy(alpha = 0.35f)
        var sx = ((panOffset.x % subStep) + subStep) % subStep
        while (sx < size.width) {
          drawLine(subColor, Offset(sx, 0f), Offset(sx, size.height), strokeWidth = 0.6f)
          sx += subStep
        }
        var sy = ((panOffset.y % subStep) + subStep) % subStep
        while (sy < size.height) {
          drawLine(subColor, Offset(0f, sy), Offset(size.width, sy), strokeWidth = 0.6f)
          sy += subStep
        }
      }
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
        drawLine(BlueprintGridMajor, Offset(mx, 0f), Offset(mx, size.height), strokeWidth = 1.5f)
        mx += majorStep
      }
      var my = ((panOffset.y % majorStep) + majorStep) % majorStep
      while (my < size.height) {
        drawLine(BlueprintGridMajor, Offset(0f, my), Offset(size.width, my), strokeWidth = 1.5f)
        my += majorStep
      }
      // Subtle anchor dots at 100dp major intersections for crisp spatial alignment cues
      if (majorStep >= 40f) {
        var ix = ((panOffset.x % majorStep) + majorStep) % majorStep
        while (ix < size.width) {
          var iy = ((panOffset.y % majorStep) + majorStep) % majorStep
          while (iy < size.height) {
            drawCircle(
              color = VoltCyan.copy(alpha = 0.28f),
              radius = (1.8f * zoomScale).coerceIn(1.2f, 2.8f),
              center = Offset(ix, iy),
            )
            iy += majorStep
          }
          ix += majorStep
        }
      }

      val activeDrag = activeMoveDragState.value
      val isActiveDrag = activeDrag != null && activeDrag.anchorComponents === latestDocument.components
      val dragIds = if (isActiveDrag) activeDrag!!.movingIds else emptySet()
      val dragDx = if (isActiveDrag) activeDrag!!.deltaXDp else 0f
      val dragDy = if (isActiveDrag) activeDrag!!.deltaYDp else 0f

      // Draw dashed bounding frames around persistent groups & active Group Mode selection
      val groupDash = previewDashEffect
      val groupedClusters = document.components.filter { it.groupId != null }.groupBy { it.groupId }
      groupedClusters.values.forEach { members ->
        if (members.size >= 2) {
          val minX = members.minOf { if (it.id in dragIds) it.x + dragDx else it.x } - 10f
          val minY = members.minOf { if (it.id in dragIds) it.y + dragDy else it.y } - 10f
          val maxX = members.maxOf { (if (it.id in dragIds) it.x + dragDx else it.x) + it.scaledWidthDp() } + 10f
          val maxY = members.maxOf { (if (it.id in dragIds) it.y + dragDy else it.y) + it.scaledHeightDp() } + 10f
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
          val minX = selMembers.minOf { if (it.id in dragIds) it.x + dragDx else it.x } - 14f
          val minY = selMembers.minOf { if (it.id in dragIds) it.y + dragDy else it.y } - 14f
          val maxX = selMembers.maxOf { (if (it.id in dragIds) it.x + dragDx else it.x) + it.scaledWidthDp() } + 14f
          val maxY = selMembers.maxOf { (if (it.id in dragIds) it.y + dragDy else it.y) + it.scaledHeightDp() } + 14f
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
          it.healthStatus == WireHealthStatus.WARM ||
          it.healthStatus == WireHealthStatus.RUNNING_HOT ||
          it.healthStatus == WireHealthStatus.OVERLOAD_CRITICAL ||
          it.healthStatus == WireHealthStatus.SHORT_CIRCUIT
      }
      val animTimeSec = if (hasAnimatedOverlay) animTimeProvider() else 0f
      val thermalPulse = (0.5f + 0.5f * sin(2.0 * PI * 2.4 * animTimeSec)).toFloat()
      val fastThermalPulse = (0.5f + 0.5f * sin(2.0 * PI * 4.5 * animTimeSec)).toFloat()
      val hotShimmerEffect = if (hasAnimatedOverlay) {
        PathEffect.dashPathEffect(
          intervals = floatArrayOf(12f * zoomScale, 10f * zoomScale),
          phase = -(animTimeSec * 48f * zoomScale),
        )
      } else null
      val criticalShimmerEffect = if (hasAnimatedOverlay) {
        PathEffect.dashPathEffect(
          intervals = floatArrayOf(14f * zoomScale, 8f * zoomScale),
          phase = -(animTimeSec * 82f * zoomScale),
        )
      } else null

      val (resolvedWires, crossingsByWireIdx) = if (isActiveDrag && (dragDx != 0f || dragDy != 0f)) {
        val dragPolyMap = resolveWirePolylinesDuringDrag(
          wires = document.wires,
          compMap = compMap,
          baseResolved = resolvedWirePolylines,
          movingIds = dragIds,
          deltaXDp = dragDx,
          deltaYDp = dragDy,
        )
        val pairs = ArrayList<Pair<WireConnection, List<WirePoint>>>(document.wires.size)
        val polylines = ArrayList<List<WirePoint>>(document.wires.size)
        for (w in document.wires) {
          val pts = dragPolyMap[w.id] ?: continue
          if (pts.size < 2) continue
          pairs.add(w to pts)
          polylines.add(pts)
        }
        val crossings = polylines.indices.map { idx ->
          computeHorizontalWireCrossings(idx, polylines)
        }
        pairs to crossings
      } else {
        cachedResolvedWires
      }

      val bridgeOverlays = mutableListOf<BridgeOverlayDraw>()
      val bridgeRadiusPx = 7.5f * pxPerDp

      for (wireIndex in resolvedWires.indices) {
        val (w, worldPts) = resolvedWires[wireIndex]
        val crossingsMap = crossingsByWireIdx[wireIndex]
        val screenPts = worldPts.map { pt ->
          Offset(panOffset.x + pt.x * pxPerDp, panOffset.y + pt.y * pxPerDp)
        }

        wirePath.reset()
        wirePath.moveTo(screenPts[0].x, screenPts[0].y)
        val wireBridgePath = if (crossingsMap.isNotEmpty()) Path() else null

        for (segIdx in 0 until screenPts.size - 1) {
          val s0 = screenPts[segIdx]
          val s1 = screenPts[segIdx + 1]
          val crossXs = crossingsMap[segIdx]
          if (crossXs.isNullOrEmpty()) {
            wirePath.lineTo(s1.x, s1.y)
          } else {
            val leftToRight = s1.x >= s0.x
            val ordered = if (leftToRight) crossXs.sorted() else crossXs.sortedDescending()
            val minSegX = min(s0.x, s1.x) + 3f * pxPerDp
            val maxSegX = max(s0.x, s1.x) - 3f * pxPerDp
            var cursorX = s0.x
            val cy = s0.y
            for (cxWorld in ordered) {
              val cxScreen = panOffset.x + cxWorld * pxPerDp
              val startX = if (leftToRight) cxScreen - bridgeRadiusPx else cxScreen + bridgeRadiusPx
              val endX = if (leftToRight) cxScreen + bridgeRadiusPx else cxScreen - bridgeRadiusPx
              val fits = if (leftToRight) {
                startX >= cursorX && endX <= maxSegX
              } else {
                startX <= cursorX && endX >= minSegX
              }
              if (!fits) continue
              wirePath.lineTo(startX, cy)
              val arcRect = Rect(
                left = cxScreen - bridgeRadiusPx,
                top = cy - bridgeRadiusPx,
                right = cxScreen + bridgeRadiusPx,
                bottom = cy + bridgeRadiusPx,
              )
              val startAngle = if (leftToRight) 180f else 0f
              val sweepAngle = if (leftToRight) 180f else -180f
              wirePath.arcTo(arcRect, startAngle, sweepAngle, false)
              wireBridgePath?.let { bp ->
                bp.moveTo(startX, cy)
                bp.arcTo(arcRect, startAngle, sweepAngle, false)
              }
              cursorX = endX
            }
            wirePath.lineTo(s1.x, s1.y)
          }
        }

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
              color = FaultCrimson.copy(alpha = 0.28f + 0.45f * fastThermalPulse),
              style = Stroke(
                width = ((13.5f + 3.5f * fastThermalPulse) * gaugeScale) * zoomScale,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
              ),
            )
            drawPath(
              path = wirePath,
              color = Color(0xFFF97316).copy(alpha = 0.35f + 0.35f * thermalPulse),
              style = Stroke(
                width = (8.5f * gaugeScale) * zoomScale,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
              ),
            )
          }
          WireHealthStatus.RUNNING_HOT -> {
            drawPath(
              path = wirePath,
              color = Color(0xFFF97316).copy(alpha = 0.28f + 0.36f * thermalPulse),
              style = Stroke(
                width = ((10.5f + 2.5f * thermalPulse) * gaugeScale) * zoomScale,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
              ),
            )
          }
          WireHealthStatus.WARM -> {
            drawPath(
              path = wirePath,
              color = SparkAmber.copy(alpha = 0.20f + 0.14f * thermalPulse),
              style = Stroke(
                width = (8.2f * gaugeScale) * zoomScale,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
              ),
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
          color = when {
            wState?.isFaultShort == true || wState?.healthStatus == WireHealthStatus.OVERLOAD_CRITICAL -> FaultCrimson
            wState?.healthStatus == WireHealthStatus.RUNNING_HOT -> Color(0xFFFB923C)
            else -> baseWireColor.copy(alpha = if (wState?.energized == true) 1f else 0.75f)
          },
          style = Stroke(width = 3.2f * gaugeScale * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Sliding thermal surge dashes on hot / overloaded wires
        when (wState?.healthStatus) {
          WireHealthStatus.SHORT_CIRCUIT, WireHealthStatus.OVERLOAD_CRITICAL -> {
            drawPath(
              path = wirePath,
              color = Color(0xFFFDE047).copy(alpha = 0.68f + 0.27f * fastThermalPulse),
              style = Stroke(
                width = 2.4f * gaugeScale * zoomScale,
                cap = StrokeCap.Round,
                pathEffect = criticalShimmerEffect,
              ),
            )
          }
          WireHealthStatus.RUNNING_HOT -> {
            drawPath(
              path = wirePath,
              color = Color(0xFFFBBF24).copy(alpha = 0.55f + 0.30f * thermalPulse),
              style = Stroke(
                width = 2.0f * gaugeScale * zoomScale,
                cap = StrokeCap.Round,
                pathEffect = hotShimmerEffect,
              ),
            )
          }
          else -> Unit
        }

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

        if (wireBridgePath != null && !wireBridgePath.isEmpty) {
          bridgeOverlays.add(
            BridgeOverlayDraw(
              path = wireBridgePath,
              wire = w,
              wireState = wState,
              isSelected = isSel,
              gaugeScale = gaugeScale,
              baseColor = baseWireColor,
              glowColor = glowColor,
            )
          )
        }
      }

      // Pass 2: Draw jump-bridge arches on top of crossed vertical wires with BlueprintVoid casing
      for (ov in bridgeOverlays) {
        drawPath(
          path = ov.path,
          color = BlueprintVoid,
          style = Stroke(
            width = (3.2f * ov.gaugeScale + 5.2f) * zoomScale,
            cap = StrokeCap.Butt,
            join = StrokeJoin.Round,
          ),
        )
        if (ov.isSelected) {
          drawPath(
            path = ov.path,
            color = SparkAmberGlow.copy(alpha = 0.45f),
            style = Stroke(width = 11f * ov.gaugeScale * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
        }
        when (ov.wireState?.healthStatus) {
          WireHealthStatus.SHORT_CIRCUIT, WireHealthStatus.OVERLOAD_CRITICAL -> {
            drawPath(
              path = ov.path,
              color = FaultCrimson.copy(alpha = 0.28f + 0.45f * fastThermalPulse),
              style = Stroke(
                width = ((13.5f + 3.5f * fastThermalPulse) * ov.gaugeScale) * zoomScale,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
              ),
            )
          }
          WireHealthStatus.RUNNING_HOT -> {
            drawPath(
              path = ov.path,
              color = Color(0xFFF97316).copy(alpha = 0.28f + 0.36f * thermalPulse),
              style = Stroke(
                width = ((10.5f + 2.5f * thermalPulse) * ov.gaugeScale) * zoomScale,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
              ),
            )
          }
          WireHealthStatus.WARM -> {
            drawPath(
              path = ov.path,
              color = SparkAmber.copy(alpha = 0.20f + 0.14f * thermalPulse),
              style = Stroke(width = (8.2f * ov.gaugeScale) * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
          }
          WireHealthStatus.WIRING_ISSUE -> {
            drawPath(
              path = ov.path,
              color = SparkAmber.copy(alpha = 0.36f),
              style = Stroke(width = (8.5f * ov.gaugeScale) * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
          }
          else -> if (ov.wireState?.energized == true) {
            drawPath(
              path = ov.path,
              color = ov.glowColor.copy(alpha = 0.25f),
              style = Stroke(width = 7.5f * ov.gaugeScale * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
          }
        }
        drawPath(
          path = ov.path,
          color = when {
            ov.wireState?.isFaultShort == true || ov.wireState?.healthStatus == WireHealthStatus.OVERLOAD_CRITICAL -> FaultCrimson
            ov.wireState?.healthStatus == WireHealthStatus.RUNNING_HOT -> Color(0xFFFB923C)
            else -> ov.baseColor.copy(alpha = if (ov.wireState?.energized == true) 1f else 0.75f)
          },
          style = Stroke(width = 3.2f * ov.gaugeScale * zoomScale, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        when (ov.wireState?.healthStatus) {
          WireHealthStatus.SHORT_CIRCUIT, WireHealthStatus.OVERLOAD_CRITICAL -> {
            drawPath(
              path = ov.path,
              color = Color(0xFFFDE047).copy(alpha = 0.68f + 0.27f * fastThermalPulse),
              style = Stroke(
                width = 2.4f * ov.gaugeScale * zoomScale,
                cap = StrokeCap.Round,
                pathEffect = criticalShimmerEffect,
              ),
            )
          }
          WireHealthStatus.RUNNING_HOT -> {
            drawPath(
              path = ov.path,
              color = Color(0xFFFBBF24).copy(alpha = 0.55f + 0.30f * thermalPulse),
              style = Stroke(
                width = 2.0f * ov.gaugeScale * zoomScale,
                cap = StrokeCap.Round,
                pathEffect = hotShimmerEffect,
              ),
            )
          }
          else -> Unit
        }
        ov.wire.wireColor.stripeHex?.let { stripe ->
          drawPath(
            path = ov.path,
            color = Color(stripe),
            style = Stroke(
              width = 1.8f * ov.gaugeScale * zoomScale,
              pathEffect = stripeDashEffect,
            ),
          )
        }
      }

      // Pass 3: Animated current beads & thermal overload pulse markers
      for ((w, worldPts) in resolvedWires) {
        val wState = snapshot.wireStates[w.id] ?: continue
        val isThermalAlert = wState.healthStatus == WireHealthStatus.SHORT_CIRCUIT ||
          wState.healthStatus == WireHealthStatus.OVERLOAD_CRITICAL ||
          wState.healthStatus == WireHealthStatus.RUNNING_HOT
        if ((!wState.energized || wState.currentAmps <= 0.05f) && !isThermalAlert) continue
        val screenPts = worldPts.map { pt ->
          Offset(panOffset.x + pt.x * pxPerDp, panOffset.y + pt.y * pxPerDp)
        }
        val glowColor = when {
          wState.healthStatus == WireHealthStatus.SHORT_CIRCUIT || wState.healthStatus == WireHealthStatus.OVERLOAD_CRITICAL -> FaultCrimson
          wState.healthStatus == WireHealthStatus.RUNNING_HOT -> Color(0xFFF97316)
          wState.signalKind == SignalKind.FAULT_SHORT -> FaultCrimson
          wState.signalKind == SignalKind.HV_CDI_PULSE -> CdiViolet
          wState.signalKind == SignalKind.AC_STATOR -> VoltCyan
          wState.signalKind == SignalKind.PULSED_FLASHER -> SparkAmberGlow
          wState.signalKind == SignalKind.DC_POWER -> SparkAmber
          wState.signalKind == SignalKind.GROUND -> GroundEmerald
          else -> Color(w.wireColor.hex)
        }
        val baseSpeed = (0.35f + wState.currentAmps * 0.08f).coerceAtMost(1.8f)
        val speed = when (wState.healthStatus) {
          WireHealthStatus.SHORT_CIRCUIT, WireHealthStatus.OVERLOAD_CRITICAL -> maxOf(baseSpeed, 1.55f)
          WireHealthStatus.RUNNING_HOT -> maxOf(baseSpeed, 1.05f)
          else -> baseSpeed
        }
        val rawPhase = (animTimeSec * speed) % 1f
        val phase = if (wState.flowReversed) 1f - rawPhase else rawPhase

        val segLens = FloatArray(screenPts.size - 1)
        var totalLen = 0f
        for (i in segLens.indices) {
          val l = hypot(screenPts[i + 1].x - screenPts[i].x, screenPts[i + 1].y - screenPts[i].y)
          segLens[i] = l
          totalLen += l
        }
        if (totalLen > 0.001f) {
          fun pointAlongPath(targetDist: Float): Offset {
            var rem = targetDist
            var dotPos = screenPts.last()
            for (i in segLens.indices) {
              val segL = segLens[i]
              if (rem <= segL || i == segLens.lastIndex) {
                val frac = if (segL > 0.001f) (rem / segL).coerceIn(0f, 1f) else 0f
                dotPos = Offset(
                  screenPts[i].x + (screenPts[i + 1].x - screenPts[i].x) * frac,
                  screenPts[i].y + (screenPts[i + 1].y - screenPts[i].y) * frac,
                )
                break
              }
              rem -= segL
            }
            return dotPos
          }

          val beadCount = when (wState.healthStatus) {
            WireHealthStatus.SHORT_CIRCUIT, WireHealthStatus.OVERLOAD_CRITICAL -> 5
            WireHealthStatus.RUNNING_HOT -> 4
            else -> 3
          }
          val beadRadius = when (wState.healthStatus) {
            WireHealthStatus.SHORT_CIRCUIT, WireHealthStatus.OVERLOAD_CRITICAL -> 4.1f * zoomScale
            WireHealthStatus.RUNNING_HOT -> 3.8f * zoomScale
            else -> 3.4f * zoomScale
          }
          for (bead in 0 until beadCount) {
            val t = (phase + bead / beadCount.toFloat()) % 1f
            val dotPos = pointAlongPath(t * totalLen)
            drawCircle(
              color = if (wState.healthStatus == WireHealthStatus.OVERLOAD_CRITICAL || wState.healthStatus == WireHealthStatus.SHORT_CIRCUIT) {
                Color(0xFFFEF08A)
              } else {
                Color.White
              },
              radius = beadRadius,
              center = dotPos,
            )
            drawCircle(color = glowColor, radius = beadRadius * 1.75f, center = dotPos, alpha = 0.60f)
          }

          if (isThermalAlert && totalLen >= 28f * zoomScale) {
            val midPos = pointAlongPath(totalLen * 0.5f)
            val pulseWave = if (wState.healthStatus == WireHealthStatus.RUNNING_HOT) thermalPulse else fastThermalPulse
            val ringRadius = (5.5f + 5.5f * pulseWave) * zoomScale
            drawCircle(
              color = glowColor.copy(alpha = 0.80f - 0.55f * pulseWave),
              radius = ringRadius,
              center = midPos,
              style = Stroke(width = 2.0f * zoomScale),
            )
            drawCircle(
              color = glowColor.copy(alpha = 0.35f),
              radius = 4.5f * zoomScale,
              center = midPos,
            )
          }
        }
      }

      // Live Smart Alignment Guides while dragging components
      if (isActiveDrag && activeDrag!!.guides.isNotEmpty()) {
        for (guide in activeDrag.guides) {
          val guideColor = if (guide.isPinMatch) VoltCyan else SparkAmberGlow
          if (guide.isVertical) {
            val sx = panOffset.x + guide.coord * pxPerDp
            val sy0 = panOffset.y + (guide.spanStart - 22f) * pxPerDp
            val sy1 = panOffset.y + (guide.spanEnd + 22f) * pxPerDp
            drawLine(
              color = guideColor.copy(alpha = 0.88f),
              start = Offset(sx, sy0),
              end = Offset(sx, sy1),
              strokeWidth = (if (guide.isPinMatch) 2.2f else 1.6f) * zoomScale,
              pathEffect = previewDashEffect,
            )
            drawCircle(color = guideColor, radius = 3.5f * zoomScale, center = Offset(sx, panOffset.y + guide.spanStart * pxPerDp))
            drawCircle(color = guideColor, radius = 3.5f * zoomScale, center = Offset(sx, panOffset.y + guide.spanEnd * pxPerDp))
          } else {
            val sy = panOffset.y + guide.coord * pxPerDp
            val sx0 = panOffset.x + (guide.spanStart - 22f) * pxPerDp
            val sx1 = panOffset.x + (guide.spanEnd + 22f) * pxPerDp
            drawLine(
              color = guideColor.copy(alpha = 0.88f),
              start = Offset(sx0, sy),
              end = Offset(sx1, sy),
              strokeWidth = (if (guide.isPinMatch) 2.2f else 1.6f) * zoomScale,
              pathEffect = previewDashEffect,
            )
            drawCircle(color = guideColor, radius = 3.5f * zoomScale, center = Offset(panOffset.x + guide.spanStart * pxPerDp, sy))
            drawCircle(color = guideColor, radius = 3.5f * zoomScale, center = Offset(panOffset.x + guide.spanEnd * pxPerDp, sy))
          }
        }
      }

      // Live tap-to-route orthogonal custom path preview
      tapWireSource?.let { (srcCompId, srcPinId) ->
        val srcComp = compMap[srcCompId]
        if (srcComp != null && tapWireWaypoints.isNotEmpty()) {
          val (sx, sy) = ComponentPinCatalog.pinOffset(srcComp, srcPinId)
          val startH = ComponentPinCatalog.pinSide(srcComp, srcPinId).let {
            it == PinSide.LEFT || it == PinSide.RIGHT
          }
          val orthoPreview = orthogonalizeAnchors(
            anchors = listOf(WirePoint(sx, sy)) + tapWireWaypoints,
            startHorizontal = startH,
          )
          val dragColor = activeWireColorChoice?.let { Color(it.hex) } ?: SparkAmberGlow
          previewPath.reset()
          previewPath.moveTo(panOffset.x + orthoPreview[0].x * pxPerDp, panOffset.y + orthoPreview[0].y * pxPerDp)
          for (i in 1 until orthoPreview.size) {
            previewPath.lineTo(panOffset.x + orthoPreview[i].x * pxPerDp, panOffset.y + orthoPreview[i].y * pxPerDp)
          }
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
          tapWireWaypoints.forEach { wp ->
            val center = Offset(panOffset.x + wp.x * pxPerDp, panOffset.y + wp.y * pxPerDp)
            drawCircle(color = BlueprintVoid, radius = 6f * zoomScale, center = center)
            drawCircle(color = dragColor, radius = 4.2f * zoomScale, center = center)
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
        val fc = compMap[drag.fromComponentId]
        val fromSide = fc?.let { ComponentPinCatalog.pinSide(it, drag.fromPinId) } ?: PinSide.RIGHT
        val startH = fromSide == PinSide.LEFT || fromSide == PinSide.RIGHT
        val tc = drag.hoveredTarget?.let { compMap[it.first] }
        val toSide = if (tc != null && drag.hoveredTarget != null) {
          ComponentPinCatalog.pinSide(tc, drag.hoveredTarget.second)
        } else null
        val toVertical = toSide == PinSide.TOP || toSide == PinSide.BOTTOM
        previewPath.reset()
        previewPath.moveTo(p1.x, p1.y)
        when {
          !startH && toVertical -> {
            val midY = (p1.y + p2.y) / 2f
            previewPath.lineTo(p1.x, midY)
            previewPath.lineTo(p2.x, midY)
          }
          startH && toVertical -> {
            previewPath.lineTo(p2.x, p1.y)
          }
          !startH && toSide != null && !toVertical -> {
            previewPath.lineTo(p1.x, p2.y)
          }
          else -> {
            val midX = (p1.x + p2.x) / 2f
            previewPath.lineTo(midX, p1.y)
            previewPath.lineTo(midX, p2.y)
          }
        }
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
            onMoveDrag = { dxDp, dyDp, end ->
              val currentDoc = latestDocument
              val curDrag = activeMoveDragState.value
              val movingIds: Set<String> = if (
                curDrag != null &&
                curDrag.primaryComponentId == comp.id &&
                curDrag.anchorComponents === currentDoc.components
              ) {
                if (latestEditorMode == EditorMode.GROUP) {
                  curDrag.movingIds + latestGroupSelectionIds
                } else {
                  curDrag.movingIds
                }
              } else {
                when (latestEditorMode) {
                  EditorMode.GROUP -> {
                    val sel = latestGroupSelectionIds
                    if (comp.id in sel) sel else sel + comp.id
                  }
                  else -> {
                    val gid = comp.groupId
                    if (gid != null) {
                      currentDoc.components.filter { it.groupId == gid }.map { it.id }.toSet()
                    } else {
                      setOf(comp.id)
                    }
                  }
                }
              }
              val snapResult = computeSmartMoveSnap(
                primaryComp = comp,
                movingIds = movingIds,
                allComponents = currentDoc.components,
                rawDxDp = dxDp,
                rawDyDp = dyDp,
                snapToGridOnMiss = end,
              )
              val effDx = snapResult.dxDp
              val effDy = snapResult.dyDp
              if (!end) {
                activeMoveDragState.value = ActiveComponentMoveDrag(
                  primaryComponentId = comp.id,
                  movingIds = movingIds,
                  anchorComponents = currentDoc.components,
                  deltaXDp = effDx,
                  deltaYDp = effDy,
                  guides = snapResult.guides,
                  committed = false,
                )
              } else {
                val willChangeDoc = (effDx != 0f || effDy != 0f) && currentDoc.components.any { c ->
                  if (c.id !in movingIds) false
                  else (c.x + effDx) != c.x || (c.y + effDy) != c.y
                }
                if (willChangeDoc) {
                  activeMoveDragState.value = ActiveComponentMoveDrag(
                    primaryComponentId = comp.id,
                    movingIds = movingIds,
                    anchorComponents = currentDoc.components,
                    deltaXDp = effDx,
                    deltaYDp = effDy,
                    guides = emptyList(),
                    committed = true,
                  )
                  onTransformStart()
                  onMoveComponent(comp.id, effDx, effDy, false)
                } else {
                  activeMoveDragState.value = null
                }
                if (latestEditorMode == EditorMode.MOVE && latestSelectedComponentId != comp.id) {
                  onSelectComponent(comp.id)
                }
              }
            },
            dragOffsetDpProvider = {
              val cur = activeMoveDragState.value
              if (cur != null && cur.anchorComponents === latestDocument.components && comp.id in cur.movingIds) {
                Offset(cur.deltaXDp, cur.deltaYDp)
              } else {
                Offset.Zero
              }
            },
            onTransformStart = onTransformStart,
            onResizeScale = { newScale -> onResizeComponent(comp.id, newScale) },
            onPinDragStart = { pinId, sx, sy ->
              tapWireSource = null
              tapWireWaypoints = emptyList()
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
                  onAddWire(drag.fromComponentId, drag.fromPinId, target.first, target.second, emptyList())
                }
              }
              wireDrag = null
            },
            onPinTap = { pinId ->
              val src = tapWireSource
              if (src == null) {
                tapWireSource = comp.id to pinId
                tapWireWaypoints = emptyList()
              } else if (src.first == comp.id && src.second == pinId) {
                tapWireSource = null
                tapWireWaypoints = emptyList()
              } else {
                val finalWaypoints = if (tapWireWaypoints.isNotEmpty()) {
                  val srcComp = compMap[src.first]
                  if (srcComp != null) {
                    val (sx, sy) = ComponentPinCatalog.pinOffset(srcComp, src.second)
                    val (tx, ty) = ComponentPinCatalog.pinOffset(comp, pinId)
                    val startH = ComponentPinCatalog.pinSide(srcComp, src.second).let {
                      it == PinSide.LEFT || it == PinSide.RIGHT
                    }
                    val fullOrtho = orthogonalizeAnchors(
                      anchors = listOf(WirePoint(sx, sy)) + tapWireWaypoints + listOf(WirePoint(tx, ty)),
                      startHorizontal = startH,
                    )
                    if (fullOrtho.size > 2) fullOrtho.subList(1, fullOrtho.size - 1) else emptyList()
                  } else {
                    tapWireWaypoints
                  }
                } else {
                  emptyList()
                }
                onAddWire(src.first, src.second, comp.id, pinId, finalWaypoints)
                tapWireSource = null
                tapWireWaypoints = emptyList()
              }
            },
          )
        }
      }

      // Interactive Orthogonal Corner & Segment-Slide Handles for the Selected Wire
      val selWire = document.wires.firstOrNull { it.id == selectedWireId }
      if (selWire != null) {
        val fc = compMap[selWire.fromComponentId]
        val tc = compMap[selWire.toComponentId]
        if (fc != null && tc != null) {
          val activeDrag = wireHandleDrag?.takeIf { it.wireId == selWire.id }
          val effectiveWire = if (activeDrag != null) selWire.copy(waypoints = activeDrag.draftWaypoints) else selWire
          val worldPts = resolvedWirePolylines[selWire.id] ?: effectiveWire.polylinePoints(fc, tc)
          val (x1, y1) = ComponentPinCatalog.pinOffset(fc, selWire.fromPinId)
          val (x2, y2) = ComponentPinCatalog.pinOffset(tc, selWire.toPinId)
          val startH = ComponentPinCatalog.pinSide(fc, selWire.fromPinId).let {
            it == PinSide.LEFT || it == PinSide.RIGHT
          }

          fun commitNormalized(draft: List<WirePoint>, focusIdx: Int?) {
            val fullOrtho = orthogonalizeAnchors(
              anchors = listOf(WirePoint(x1, y1)) + draft + listOf(WirePoint(x2, y2)),
              startHorizontal = startH,
            )
            val normalized = if (fullOrtho.size > 2) fullOrtho.subList(1, fullOrtho.size - 1) else emptyList()
            onCommitWireWaypoints(selWire.id, normalized)
            onSelectWaypoint(focusIdx?.takeIf { it in normalized.indices })
          }

          if (activeDrag != null) {
            key(activeDrag.handleKey) {
              WireRouteHandle(
                handleKey = activeDrag.handleKey,
                worldX = activeDrag.currentX,
                worldY = activeDrag.currentY,
                isSegmentSlide = activeDrag.isSegmentSlide,
                slideHorizontal = activeDrag.slideHorizontal,
                isSelectedWaypoint = !activeDrag.isSegmentSlide,
                onStartDrag = {},
                onDragBy = { dx, dy ->
                  wireHandleDrag = wireHandleDrag?.let { st ->
                    if (st.isSegmentSlide) {
                      if (st.slideHorizontal) {
                        val ny = st.currentY + dy
                        val updated = st.draftWaypoints.toMutableList().apply {
                          this[st.activePointIndex] = this[st.activePointIndex].copy(y = ny)
                          if (st.slideEndPointIndex in indices) {
                            this[st.slideEndPointIndex] = this[st.slideEndPointIndex].copy(y = ny)
                          }
                        }
                        st.copy(draftWaypoints = updated, currentY = ny)
                      } else {
                        val nx = st.currentX + dx
                        val updated = st.draftWaypoints.toMutableList().apply {
                          this[st.activePointIndex] = this[st.activePointIndex].copy(x = nx)
                          if (st.slideEndPointIndex in indices) {
                            this[st.slideEndPointIndex] = this[st.slideEndPointIndex].copy(x = nx)
                          }
                        }
                        st.copy(draftWaypoints = updated, currentX = nx)
                      }
                    } else {
                      val nx = st.currentX + dx
                      val ny = st.currentY + dy
                      val updated = st.draftWaypoints.toMutableList().apply {
                        this[st.activePointIndex] = WirePoint(nx, ny)
                      }
                      st.copy(draftWaypoints = updated, currentX = nx, currentY = ny)
                    }
                  }
                },
                onEndDrag = {
                  wireHandleDrag?.let { st ->
                    commitNormalized(st.draftWaypoints, st.activePointIndex)
                  }
                  wireHandleDrag = null
                },
                onTap = {},
              )
            }
          } else {
            // Corner handles on every orthogonal bend vertex (indices 1 .. size - 2)
            for (ptIdx in 1 until worldPts.size - 1) {
              val corner = worldPts[ptIdx]
              val wpIdx = ptIdx - 1
              val hKey = "corner_${selWire.id}_$wpIdx"
              key(hKey) {
                WireRouteHandle(
                  handleKey = hKey,
                  worldX = corner.x,
                  worldY = corner.y,
                  isSegmentSlide = false,
                  slideHorizontal = false,
                  isSelectedWaypoint = selectedWaypointIndex == wpIdx,
                  onStartDrag = {
                    val seededInterior = worldPts.subList(1, worldPts.size - 1).toList()
                    wireHandleDrag = WireHandleDragState(
                      wireId = selWire.id,
                      handleKey = hKey,
                      activePointIndex = wpIdx.coerceIn(0, seededInterior.lastIndex),
                      isSegmentSlide = false,
                      draftWaypoints = seededInterior,
                      currentX = corner.x,
                      currentY = corner.y,
                    )
                  },
                  onDragBy = { _, _ -> },
                  onEndDrag = {},
                  onTap = { onSelectWaypoint(wpIdx) },
                )
              }
            }

            // Orthogonal Segment Slide handles on segments >= 24dp
            for (segIdx in 0 until worldPts.size - 1) {
              val a = worldPts[segIdx]
              val b = worldPts[segIdx + 1]
              val segLen = hypot(b.x - a.x, b.y - a.y)
              if (segLen >= 24f) {
                val segKey = "seg_${selWire.id}_$segIdx"
                val isHorizSeg = abs(a.y - b.y) <= 0.5f
                val mx = (a.x + b.x) / 2f
                val my = (a.y + b.y) / 2f
                key(segKey) {
                  WireRouteHandle(
                    handleKey = segKey,
                    worldX = mx,
                    worldY = my,
                    isSegmentSlide = true,
                    slideHorizontal = isHorizSeg,
                    isSelectedWaypoint = false,
                    onStartDrag = {
                      val pts = worldPts.toMutableList()
                      var sIdx = segIdx
                      if (sIdx == 0) {
                        pts.add(1, pts[0])
                        sIdx++
                      }
                      if (sIdx >= pts.size - 2) {
                        pts.add(pts.size - 1, pts.last())
                      }
                      val seededInterior = pts.subList(1, pts.size - 1).toList()
                      val startIdx = (sIdx - 1).coerceIn(0, seededInterior.lastIndex)
                      val endIdx = sIdx.coerceIn(0, seededInterior.lastIndex)
                      wireHandleDrag = WireHandleDragState(
                        wireId = selWire.id,
                        handleKey = segKey,
                        activePointIndex = startIdx,
                        isSegmentSlide = true,
                        slideHorizontal = isHorizSeg,
                        slideEndPointIndex = endIdx,
                        draftWaypoints = seededInterior,
                        currentX = mx,
                        currentY = my,
                      )
                    },
                    onDragBy = { _, _ -> },
                    onEndDrag = {},
                    onTap = { onSelectWaypoint(null) },
                  )
                }
              }
            }
          }
        }
      }
    }

    // Floating Tap-to-Route banner when drawing a custom wire point-by-point
    if (editorMode == EditorMode.WIRE && tapWireSource != null) {
      Surface(
        color = BlueprintSurfaceElevated.copy(alpha = 0.95f),
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 6.dp,
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(horizontal = 12.dp, vertical = 12.dp)
          .border(1.2.dp, SparkAmber, RoundedCornerShape(12.dp)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Tap grid to place bend (${tapWireWaypoints.size}) • Tap target pin",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = TextPrimary,
          )
          if (tapWireWaypoints.isNotEmpty()) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(VoltCyan.copy(alpha = 0.18f))
                .border(1.dp, VoltCyan, RoundedCornerShape(6.dp))
                .clickable { tapWireWaypoints = tapWireWaypoints.dropLast(1) }
                .padding(horizontal = 7.dp, vertical = 3.dp)
                .testTag("tap_route_undo_pt"),
            ) {
              Text(
                text = "Undo Pt",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = VoltCyan,
              )
            }
          }
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .background(FaultCrimson.copy(alpha = 0.18f))
              .border(1.dp, FaultCrimson, RoundedCornerShape(6.dp))
              .clickable {
                tapWireSource = null
                tapWireWaypoints = emptyList()
              }
              .padding(horizontal = 7.dp, vertical = 3.dp)
              .testTag("tap_route_cancel"),
          ) {
            Text(
              text = "Cancel",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
              color = FaultCrimson,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun WireRouteHandle(
  handleKey: String,
  worldX: Float,
  worldY: Float,
  isSegmentSlide: Boolean,
  slideHorizontal: Boolean,
  isSelectedWaypoint: Boolean,
  onStartDrag: () -> Unit,
  onDragBy: (dxDp: Float, dyDp: Float) -> Unit,
  onEndDrag: () -> Unit,
  onTap: () -> Unit,
) {
  val density = LocalDensity.current
  val hitSize = 28f
  val latestOnStart by rememberUpdatedState(onStartDrag)
  val latestOnDragBy by rememberUpdatedState(onDragBy)
  val latestOnEnd by rememberUpdatedState(onEndDrag)
  val latestOnTap by rememberUpdatedState(onTap)

  Box(
    modifier = Modifier
      .offset(x = (worldX - hitSize / 2f).dp, y = (worldY - hitSize / 2f).dp)
      .size(hitSize.dp)
      .testTag("wire_handle_$handleKey")
      .pointerInput(handleKey) {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          down.consume()
          var dragged = false
          var movedPx = 0f
          var prevPos = down.position
          while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
              change.consume()
              if (dragged) {
                latestOnEnd()
              } else {
                latestOnTap()
              }
              break
            }
            val delta = change.position - prevPos
            prevPos = change.position
            if (delta != Offset.Zero) {
              movedPx += delta.getDistance()
              if (!dragged && movedPx >= 2.5f) {
                dragged = true
                latestOnStart()
              }
              if (dragged) {
                change.consume()
                latestOnDragBy(delta.x / density.density, delta.y / density.density)
              }
            }
          }
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    if (isSegmentSlide) {
      val pillW = if (slideHorizontal) 22.dp else 10.dp
      val pillH = if (slideHorizontal) 10.dp else 22.dp
      Box(
        modifier = Modifier
          .size(width = pillW, height = pillH)
          .clip(RoundedCornerShape(5.dp))
          .background(BlueprintSurfaceElevated.copy(alpha = 0.95f))
          .border(1.4.dp, VoltCyan, RoundedCornerShape(5.dp)),
      )
    } else {
      Box(
        modifier = Modifier
          .size(if (isSelectedWaypoint) 16.dp else 13.dp)
          .clip(CircleShape)
          .background(if (isSelectedWaypoint) SparkAmberGlow else BlueprintSurface)
          .border(2.2.dp, if (isSelectedWaypoint) Color.White else SparkAmber, CircleShape)
      )
    }
  }
}

private fun computeSmartMoveSnap(
  primaryComp: PlacedComponent,
  movingIds: Set<String>,
  allComponents: List<PlacedComponent>,
  rawDxDp: Float,
  rawDyDp: Float,
  snapToGridOnMiss: Boolean,
): SmartSnapResult {
  if (rawDxDp == 0f && rawDyDp == 0f) {
    return SmartSnapResult(0f, 0f, emptyList())
  }
  val w = primaryComp.scaledWidthDp()
  val h = primaryComp.scaledHeightDp()
  val rawX = primaryComp.x + rawDxDp
  val rawY = primaryComp.y + rawDyDp

  val primaryPins = ComponentPinCatalog.pinsFor(primaryComp).map { p ->
    val (px, py) = ComponentPinCatalog.pinOffset(primaryComp, p.id)
    (px - primaryComp.x) to (py - primaryComp.y)
  }
  val neighbors = allComponents.filter { it.id !in movingIds }

  var bestXShift: Float? = null
  var bestXScore = Float.MAX_VALUE
  var bestXGuide: AlignmentGuide? = null

  var bestYShift: Float? = null
  var bestYScore = Float.MAX_VALUE
  var bestYGuide: AlignmentGuide? = null

  val pinTol = 8.5f
  val edgeTol = 7.0f

  for (other in neighbors) {
    val ow = other.scaledWidthDp()
    val oh = other.scaledHeightDp()
    val otherPins = ComponentPinCatalog.pinsFor(other).map { p ->
      ComponentPinCatalog.pinOffset(other, p.id)
    }

    // 1. Pin-to-pin alignment (highest priority so connecting wires become dead straight)
    for ((lx, ly) in primaryPins) {
      val curPx = rawX + lx
      val curPy = rawY + ly
      for ((ox, oy) in otherPins) {
        val dx = ox - curPx
        val absDx = abs(dx)
        if (absDx <= pinTol && absDx < bestXScore) {
          bestXScore = absDx
          bestXShift = dx
          bestXGuide = AlignmentGuide(
            isVertical = true,
            coord = ox,
            spanStart = min(curPy, oy),
            spanEnd = max(curPy, oy),
            isPinMatch = true,
          )
        }
        val dy = oy - curPy
        val absDy = abs(dy)
        if (absDy <= pinTol && absDy < bestYScore) {
          bestYScore = absDy
          bestYShift = dy
          bestYGuide = AlignmentGuide(
            isVertical = false,
            coord = oy,
            spanStart = min(curPx, ox),
            spanEnd = max(curPx, ox),
            isPinMatch = true,
          )
        }
      }
    }

    // 2. Component edge & center alignment
    val myXs = floatArrayOf(rawX, rawX + w * 0.5f, rawX + w)
    val otherXs = floatArrayOf(other.x, other.x + ow * 0.5f, other.x + ow)
    for (mx in myXs) {
      for (ox in otherXs) {
        val dx = ox - mx
        val score = abs(dx) + 1.5f // Slight tie-break preference for pin alignment over edge alignment
        if (abs(dx) <= edgeTol && score < bestXScore) {
          bestXScore = score
          bestXShift = dx
          bestXGuide = AlignmentGuide(
            isVertical = true,
            coord = ox,
            spanStart = min(rawY, other.y),
            spanEnd = max(rawY + h, other.y + oh),
            isPinMatch = false,
          )
        }
      }
    }

    val myYs = floatArrayOf(rawY, rawY + h * 0.5f, rawY + h)
    val otherYs = floatArrayOf(other.y, other.y + oh * 0.5f, other.y + oh)
    for (my in myYs) {
      for (oy in otherYs) {
        val dy = oy - my
        val score = abs(dy) + 1.5f
        if (abs(dy) <= edgeTol && score < bestYScore) {
          bestYScore = score
          bestYShift = dy
          bestYGuide = AlignmentGuide(
            isVertical = false,
            coord = oy,
            spanStart = min(rawX, other.x),
            spanEnd = max(rawX + w, other.x + ow),
            isPinMatch = false,
          )
        }
      }
    }
  }

  val finalDx = when {
    bestXShift != null -> rawDxDp + bestXShift
    snapToGridOnMiss -> ((rawX / 10f).roundToInt() * 10f) - primaryComp.x
    else -> rawDxDp
  }
  val finalDy = when {
    bestYShift != null -> rawDyDp + bestYShift
    snapToGridOnMiss -> ((rawY / 10f).roundToInt() * 10f) - primaryComp.y
    else -> rawDyDp
  }

  val guides = buildList {
    bestXGuide?.let { add(it) }
    bestYGuide?.let { add(it) }
  }
  return SmartSnapResult(dxDp = finalDx, dyDp = finalDy, guides = guides)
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
