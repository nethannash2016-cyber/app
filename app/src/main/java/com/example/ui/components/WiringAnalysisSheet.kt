package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.WireGauge
import com.example.sim.FuseBlownEvent
import com.example.sim.FuseTripReason
import com.example.sim.SimulationSnapshot
import com.example.sim.WireAnalysisEntry
import com.example.sim.WireHealthStatus
import com.example.ui.theme.BlueprintBorder
import com.example.ui.theme.BlueprintSurface
import com.example.ui.theme.BlueprintSurfaceElevated
import com.example.ui.theme.BlueprintVoid
import com.example.ui.theme.FaultCrimson
import com.example.ui.theme.GroundEmerald
import com.example.ui.theme.SparkAmber
import com.example.ui.theme.SparkAmberGlow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoltCyan

private enum class AnalysisFilter(val label: String) {
  ALL("All Wires"),
  ALERTS("Hot & Issues"),
  FUSE_LOG("Fuse Log"),
  HEALTHY("Healthy"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WiringAnalysisSheet(
  snapshot: SimulationSnapshot,
  fuseBlownLog: List<FuseBlownEvent> = emptyList(),
  onClearFuseLog: () -> Unit = {},
  onDismiss: () -> Unit,
  onChangeWireGauge: (String, WireGauge) -> Unit,
  onInspectWire: (String) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedFilter by remember {
    mutableStateOf(if (fuseBlownLog.isNotEmpty() && snapshot.wireAnalyses.isEmpty()) AnalysisFilter.FUSE_LOG else AnalysisFilter.ALL)
  }

  val analyses = snapshot.wireAnalyses
  val criticalOrHotCount = analyses.count {
    it.runtime.healthStatus == WireHealthStatus.SHORT_CIRCUIT ||
      it.runtime.healthStatus == WireHealthStatus.OVERLOAD_CRITICAL ||
      it.runtime.healthStatus == WireHealthStatus.RUNNING_HOT
  }
  val issueCount = analyses.count { it.runtime.healthStatus == WireHealthStatus.WIRING_ISSUE }
  val alertCount = criticalOrHotCount + issueCount
  val healthyCount = analyses.count {
    it.runtime.healthStatus == WireHealthStatus.OK || it.runtime.healthStatus == WireHealthStatus.WARM
  }
  val peakTempC = analyses.maxOfOrNull { it.runtime.estimatedTempC } ?: 28f

  val filteredList = remember(analyses, selectedFilter) {
    when (selectedFilter) {
      AnalysisFilter.ALL -> analyses
      AnalysisFilter.ALERTS -> analyses.filter {
        it.runtime.healthStatus in setOf(
          WireHealthStatus.SHORT_CIRCUIT,
          WireHealthStatus.OVERLOAD_CRITICAL,
          WireHealthStatus.RUNNING_HOT,
          WireHealthStatus.WIRING_ISSUE,
        )
      }
      AnalysisFilter.HEALTHY -> analyses.filter {
        it.runtime.healthStatus in setOf(WireHealthStatus.WARM, WireHealthStatus.OK, WireHealthStatus.IDLE)
      }
      AnalysisFilter.FUSE_LOG -> emptyList()
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = BlueprintSurface,
    contentColor = TextPrimary,
    modifier = Modifier.testTag("wiring_analysis_sheet"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(0.84f)
        .padding(horizontal = 14.dp)
        .padding(bottom = 14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Wiring & Thermal Analysis",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary,
          )
          Text(
            text = "Per-wire current, AWG heat & fault audit (${analyses.size} wires)",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close Analysis", tint = TextSecondary)
        }
      }

      // Summary Telemetry Cards
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SummaryStatBox(
          title = "HOT / OVER",
          value = "$criticalOrHotCount",
          accent = if (criticalOrHotCount > 0) FaultCrimson else GroundEmerald,
          modifier = Modifier.weight(1f),
        )
        SummaryStatBox(
          title = "FUSE TRIPS",
          value = "${fuseBlownLog.size}",
          accent = if (fuseBlownLog.isNotEmpty()) FaultCrimson else GroundEmerald,
          modifier = Modifier.weight(1f),
        )
        SummaryStatBox(
          title = "PEAK TEMP",
          value = "${peakTempC.toInt().coerceAtMost(999)}°C",
          accent = when {
            peakTempC >= 85f -> FaultCrimson
            peakTempC >= 65f -> SparkAmberGlow
            else -> VoltCyan
          },
          modifier = Modifier.weight(1f),
        )
        SummaryStatBox(
          title = "BUS LOAD",
          value = "${"%.1f".format(snapshot.totalLoadAmps)}A",
          accent = SparkAmberGlow,
          modifier = Modifier.weight(1f),
        )
      }

      // Filter Chips
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AnalysisFilter.entries.forEach { filter ->
          val count = when (filter) {
            AnalysisFilter.ALL -> analyses.size
            AnalysisFilter.ALERTS -> alertCount
            AnalysisFilter.FUSE_LOG -> fuseBlownLog.size
            AnalysisFilter.HEALTHY -> healthyCount
          }
          val selected = selectedFilter == filter
          val accent = when (filter) {
            AnalysisFilter.ALERTS -> if (alertCount > 0) FaultCrimson else SparkAmber
            AnalysisFilter.FUSE_LOG -> if (fuseBlownLog.isNotEmpty()) FaultCrimson else SparkAmberGlow
            AnalysisFilter.HEALTHY -> GroundEmerald
            AnalysisFilter.ALL -> VoltCyan
          }
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(if (selected) accent.copy(alpha = 0.22f) else BlueprintSurfaceElevated)
              .border(1.dp, if (selected) accent else BlueprintBorder, RoundedCornerShape(10.dp))
              .clickable { selectedFilter = filter }
              .padding(horizontal = 12.dp, vertical = 7.dp)
              .testTag("analysis_filter_${filter.name.lowercase()}"),
          ) {
            Text(
              text = "${filter.label} ($count)",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = if (selected) TextPrimary else TextSecondary,
            )
          }
        }
      }

      // Content: Fuse Log Tab vs Wire Analysis List
      if (selectedFilter == AnalysisFilter.FUSE_LOG) {
        if (fuseBlownLog.isEmpty()) {
          Surface(
            color = BlueprintSurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, BlueprintBorder, RoundedCornerShape(12.dp)),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = GroundEmerald,
                modifier = Modifier.size(28.dp),
              )
              Text(
                text = "No fuse trips recorded",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
              )
              Text(
                text = "Whenever a fuse blows due to a dead short or branch overload, the exact culprit path and current draw are logged here.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
              )
            }
          }
        } else {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Recent Fuse Blown Events (${fuseBlownLog.size})",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = FaultCrimson,
            )
            Text(
              text = "Clear Log",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = VoltCyan,
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { onClearFuseLog() }
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("clear_fuse_log_button"),
            )
          }
          LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
          ) {
            items(fuseBlownLog, key = { it.id }) { event ->
              FuseBlownEventCard(event = event)
            }
          }
        }
      } else if (filteredList.isEmpty()) {
        Surface(
          color = BlueprintSurfaceElevated,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BlueprintBorder, RoundedCornerShape(12.dp)),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = null,
              tint = GroundEmerald,
              modifier = Modifier.size(28.dp),
            )
            Text(
              text = if (analyses.isEmpty()) "No wires placed yet" else "No wires in this filter",
              style = MaterialTheme.typography.titleSmall,
              color = TextPrimary,
            )
            Text(
              text = if (analyses.isEmpty()) "Connect components on the canvas to analyze current, heat, and wire gauge." else "Switch filter tabs above to inspect all harness wires.",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().weight(1f),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          contentPadding = PaddingValues(bottom = 12.dp),
        ) {
          if (selectedFilter == AnalysisFilter.ALL && fuseBlownLog.isNotEmpty()) {
            item(key = "latest_fuse_banner") {
              FuseBlownEventCard(event = fuseBlownLog.first())
            }
          }
          items(filteredList, key = { it.wire.id }) { entry ->
            WireAnalysisCard(
              entry = entry,
              onChangeWireGauge = { gauge -> onChangeWireGauge(entry.wire.id, gauge) },
              onInspect = { onInspectWire(entry.wire.id) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FuseBlownEventCard(event: FuseBlownEvent) {
  val accent = if (event.reason == FuseTripReason.DEAD_SHORT) FaultCrimson else Color(0xFFF97316)
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(accent.copy(alpha = 0.12f))
      .border(1.2.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
      .padding(10.dp)
      .testTag("fuse_log_${event.id}"),
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.weight(1f),
      ) {
        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Text(
          text = event.causeTitle,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
          color = accent,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(6.dp))
          .background(accent.copy(alpha = 0.22f))
          .padding(horizontal = 6.dp, vertical = 2.dp),
      ) {
        Text(
          text = if (event.reason == FuseTripReason.DEAD_SHORT) "SHORT" else "${"%.1f".format(event.peakAmps)}A",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
          color = Color.White,
        )
      }
    }
    Text(
      text = event.causeDetail,
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
      color = TextPrimary,
    )
    if (event.culpritComponents.isNotEmpty()) {
      Text(
        text = (if (event.reason == FuseTripReason.DEAD_SHORT) "Fault Path: " else "Loads on Branch: ") +
          event.culpritComponents.joinToString(if (event.reason == FuseTripReason.DEAD_SHORT) " -> " else ", "),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
        color = SparkAmberGlow,
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "Rating: ${event.ratingAmps}A (Trips > ${"%.1f".format(event.thresholdAmps)}A)",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
        color = TextSecondary,
      )
      Text(
        text = "t = ${"%.1f".format(event.timestampSec)}s",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
        color = TextSecondary,
      )
    }
  }
}

@Composable
private fun SummaryStatBox(
  title: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(BlueprintSurfaceElevated)
      .border(1.dp, BlueprintBorder, RoundedCornerShape(10.dp))
      .padding(horizontal = 8.dp, vertical = 7.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
      color = TextSecondary,
      maxLines = 1,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
      color = accent,
      maxLines = 1,
    )
  }
}

@Composable
private fun WireAnalysisCard(
  entry: WireAnalysisEntry,
  onChangeWireGauge: (WireGauge) -> Unit,
  onInspect: () -> Unit,
) {
  val rt = entry.runtime
  val statusColor = healthStatusColor(rt.healthStatus)
  val statusIcon = when (rt.healthStatus) {
    WireHealthStatus.SHORT_CIRCUIT, WireHealthStatus.OVERLOAD_CRITICAL -> Icons.Rounded.LocalFireDepartment
    WireHealthStatus.RUNNING_HOT -> Icons.Rounded.Thermostat
    WireHealthStatus.WIRING_ISSUE -> Icons.Rounded.WarningAmber
    WireHealthStatus.WARM -> Icons.Rounded.ErrorOutline
    WireHealthStatus.OK, WireHealthStatus.IDLE -> Icons.Rounded.CheckCircle
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(BlueprintSurfaceElevated)
      .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
      .clickable { onInspect() }
      .padding(10.dp)
      .testTag("analysis_wire_${entry.wire.id}"),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    // Endpoint + Status Badge Row
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier = Modifier
          .size(16.dp)
          .clip(CircleShape)
          .background(Color(entry.wire.wireColor.hex))
          .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
      ) {
        entry.wire.wireColor.stripeHex?.let { stripe ->
          Box(
            modifier = Modifier
              .align(Alignment.Center)
              .fillMaxWidth()
              .height(4.dp)
              .background(Color(stripe))
          )
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${entry.fromLabel} -> ${entry.toLabel}",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${entry.wire.wireColor.displayName} • ${rt.gauge.displayName}",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
          color = TextSecondary,
          maxLines = 1,
        )
      }
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .background(statusColor.copy(alpha = 0.18f))
          .border(1.dp, statusColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
          .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(13.dp))
        Text(
          text = rt.healthStatus.label,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
          color = statusColor,
        )
      }
    }

    // Telemetry Metrics Row + Load Utilization Bar
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "${"%.1f".format(rt.currentAmps)}A / ${rt.maxAmpacityAmps.toInt()}A (${(rt.ampacityRatio * 100).toInt()}%)",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = statusColor,
      )
      Text(
        text = "${rt.estimatedTempC.toInt().coerceAtMost(999)}°C • Drop -${"%.2f".format(rt.voltageDropV)}V",
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary,
      )
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(5.dp)
        .clip(RoundedCornerShape(3.dp))
        .background(BlueprintVoid)
    ) {
      val fillFrac = rt.ampacityRatio.coerceIn(0.02f, 1.0f)
      Box(
        modifier = Modifier
          .fillMaxWidth(if (rt.currentAmps > 0.01f) fillFrac else 0f)
          .height(5.dp)
          .clip(RoundedCornerShape(3.dp))
          .background(statusColor)
      )
    }

    // Plain-English Diagnosis
    Text(
      text = "${rt.analysisTitle}: ${rt.analysisDetail}",
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
      color = if (rt.healthStatus == WireHealthStatus.OK || rt.healthStatus == WireHealthStatus.IDLE) {
        TextSecondary
      } else {
        TextPrimary
      },
    )

    // Gauge Switcher Row + One-Tap Upgrade CTA
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      rt.recommendedGauge?.let { rec ->
        if (rec != entry.wire.gauge) {
          Button(
            onClick = { onChangeWireGauge(rec) },
            colors = ButtonDefaults.buttonColors(
              containerColor = SparkAmber,
              contentColor = BlueprintVoid,
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
              .height(30.dp)
              .testTag("upgrade_wire_${entry.wire.id}"),
          ) {
            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
              text = "Use ${rec.shortLabel}",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
            )
          }
        }
      }
      WireGauge.entries.forEach { g ->
        val sel = g == entry.wire.gauge
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (sel) VoltCyan.copy(alpha = 0.22f) else BlueprintVoid)
            .border(1.dp, if (sel) VoltCyan else BlueprintBorder, RoundedCornerShape(6.dp))
            .clickable { onChangeWireGauge(g) }
            .padding(horizontal = 7.dp, vertical = 4.dp),
        ) {
          Text(
            text = "${g.shortLabel} (${g.maxAmps.toInt()}A)",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = if (sel) TextPrimary else TextSecondary,
          )
        }
      }
    }
  }
}

fun healthStatusColor(status: WireHealthStatus): Color = when (status) {
  WireHealthStatus.SHORT_CIRCUIT, WireHealthStatus.OVERLOAD_CRITICAL -> FaultCrimson
  WireHealthStatus.RUNNING_HOT -> Color(0xFFF97316)
  WireHealthStatus.WIRING_ISSUE -> SparkAmber
  WireHealthStatus.WARM -> SparkAmberGlow
  WireHealthStatus.OK -> GroundEmerald
  WireHealthStatus.IDLE -> TextSecondary
}
