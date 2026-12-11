package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.isActive
import com.example.data.HarnessPresets
import com.example.model.WireColor
import com.example.ui.components.HarnessLibrarySheet
import com.example.ui.components.OscilloscopeAndControlsDock
import com.example.ui.components.PartsTraySheet
import com.example.ui.components.SchematicCanvas
import com.example.ui.theme.BlueprintBorder
import com.example.ui.theme.BlueprintSurface
import com.example.ui.theme.BlueprintSurfaceElevated
import com.example.ui.theme.BlueprintVoid
import com.example.ui.theme.SparkAmber
import com.example.ui.theme.SparkAmberGlow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoltCyan

@Composable
fun MotoWireApp(viewModel: MotoWireViewModel) {
  val doc by viewModel.activeDocument.collectAsStateWithLifecycle()
  val snapshot by viewModel.simSnapshot.collectAsStateWithLifecycle()
  val editorMode by viewModel.editorMode.collectAsStateWithLifecycle()
  val selectedCompId by viewModel.selectedComponentId.collectAsStateWithLifecycle()
  val selectedWireId by viewModel.selectedWireId.collectAsStateWithLifecycle()
  val wireColorChoice by viewModel.wireColorChoice.collectAsStateWithLifecycle()
  val throttleRpm by viewModel.throttleRpm.collectAsStateWithLifecycle()
  val engineRunning by viewModel.engineRunning.collectAsStateWithLifecycle()
  val savedHarnesses by viewModel.savedHarnesses.collectAsStateWithLifecycle()
  val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
  val displayRefreshHz by viewModel.displayRefreshHz.collectAsStateWithLifecycle()

  val density = LocalDensity.current
  val view = LocalView.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val animTimeState = remember { mutableFloatStateOf(0f) }
  val animTimeProvider = remember { { animTimeState.floatValue } }

  LaunchedEffect(lifecycleOwner, viewModel) {
    lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
      var lastFrameNanos = 0L
      var smoothedHz = (view.display?.refreshRate ?: 60f).coerceIn(30f, 120f)
      while (isActive) {
        withFrameNanos { frameTimeNanos ->
          val dt = if (lastFrameNanos == 0L) {
            1f / smoothedHz
          } else {
            ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(1f / 144f, 0.05f)
          }
          lastFrameNanos = frameTimeNanos
          val displayRate = view.display?.refreshRate?.takeIf { it in 24f..144f }
          val instantHz = (1f / dt).coerceIn(30f, 120f)
          val measuredHz = displayRate ?: instantHz
          smoothedHz = smoothedHz * 0.85f + measuredHz * 0.15f
          animTimeState.floatValue = viewModel.onVsyncFrame(dt, smoothedHz)
        }
      }
    }
  }

  var panOffset by remember { mutableStateOf(Offset(24f, 40f)) }
  var zoomScale by remember { mutableFloatStateOf(0.85f) }
  var canvasSize by remember { mutableStateOf(IntSize.Zero) }

  fun applyZoomTarget(targetZoom: Float) {
    val clamped = targetZoom.coerceIn(0.25f, 2.50f)
    val factor = clamped / zoomScale
    val center = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
    panOffset = (panOffset - center) * factor + center
    zoomScale = clamped
  }

  var showPartsTray by remember { mutableStateOf(false) }
  var showLibrary by remember { mutableStateOf(false) }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(banner) {
    val msg = banner
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearBanner()
    }
  }

  Scaffold(
    containerColor = BlueprintVoid,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      WorkbenchTopBar(
        harnessName = doc.name,
        bikeStyle = doc.bikeStyle,
        editorMode = editorMode,
        wireColorChoice = wireColorChoice,
        canUndo = viewModel.canUndo(),
        onModeChange = viewModel::setEditorMode,
        onSelectWireColor = viewModel::setWireColorChoice,
        onUndo = viewModel::undo,
        onNewBlank = {
          viewModel.newBlankHarness()
          panOffset = Offset(24f, 40f)
          zoomScale = 0.85f
        },
        onResetView = {
          panOffset = Offset(24f, 40f)
          zoomScale = if (doc.components.size > 6) 0.56f else 0.85f
        },
        onOpenLibrary = { showLibrary = true },
      )
    },
    bottomBar = {
      OscilloscopeAndControlsDock(
        document = doc,
        snapshot = snapshot,
        animTimeProvider = animTimeProvider,
        displayRefreshHz = displayRefreshHz,
        selectedComponentId = selectedCompId,
        selectedWireId = selectedWireId,
        throttleRpm = throttleRpm,
        engineRunning = engineRunning,
        onToggleKey = viewModel::toggleAllKeys,
        onToggleKill = viewModel::toggleAllKillSwitches,
        onKickstart = viewModel::kickstart,
        onCycleBeam = viewModel::cycleAllBeamSwitches,
        onCycleSignal = viewModel::cycleAllSignalSwitches,
        onToggleHazard = viewModel::toggleHazardSwitches,
        onToggleBrake = viewModel::toggleBrakeSwitches,
        onToggleComponentAction = viewModel::toggleComponentAction,
        onPushButtonPress = viewModel::setPushButtonPressed,
        onTogglePushButtonLatchMode = viewModel::togglePushButtonLatchMode,
        onSetFuseRating = viewModel::setFuseRating,
        onSetCdiMode = viewModel::setCdiMode,
        onSetStatorType = viewModel::setStatorType,
        onSetRegulatorType = viewModel::setRegulatorType,
        onSetLightTech = viewModel::setLightTechnology,
        onSetLightWattage = viewModel::setLightWattage,
        onSetFlasherType = viewModel::setFlasherType,
        onSetTimerDelay = viewModel::setTimerDelay,
        onSetGearboxMaxMode = viewModel::setGearboxMaxMode,
        onShiftGearboxManual = viewModel::shiftGearboxManual,
        onTriggerGearSwitch = viewModel::triggerGearUpDownSwitch,
        onSetMultimeterMode = viewModel::setMultimeterMode,
        onRenameComponent = viewModel::renameComponent,
        onThrottleChange = viewModel::setThrottleRpm,
        onSetWireColor = { wc -> viewModel.setWireColorChoice(wc) },
        onDeleteSelected = viewModel::deleteSelected,
      )
    },
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showPartsTray = true },
        containerColor = SparkAmber,
        contentColor = BlueprintVoid,
        modifier = Modifier.testTag("add_component_fab"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "Add Motorcycle Component")
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .onSizeChanged { canvasSize = it }
    ) {
      SchematicCanvas(
        document = doc,
        snapshot = snapshot,
        animTimeProvider = animTimeProvider,
        editorMode = editorMode,
        selectedComponentId = selectedCompId,
        selectedWireId = selectedWireId,
        activeWireColorChoice = wireColorChoice,
        panOffset = panOffset,
        zoomScale = zoomScale,
        onPanZoomChange = { p, z ->
          panOffset = p
          zoomScale = z
        },
        onSelectComponent = viewModel::selectComponent,
        onSelectWire = viewModel::selectWire,
        onToggleComponentAction = viewModel::toggleComponentAction,
        onPushButtonPress = viewModel::setPushButtonPressed,
        onTriggerGearSwitch = viewModel::triggerGearUpDownSwitch,
        onMoveComponent = viewModel::moveComponent,
        onAddWire = viewModel::addWire,
      )

      if (doc.components.isEmpty()) {
        EmptyWorkbenchCard(
          onAddPart = { showPartsTray = true },
          onQuickStarterKit = {
            viewModel.loadHarness(HarnessPresets.blankWithBattery())
            panOffset = Offset(24f, 40f)
            zoomScale = 0.85f
          },
          onOpenTemplates = { showLibrary = true },
          modifier = Modifier.align(Alignment.Center),
        )
      } else {
          Surface(
            color = BlueprintSurface.copy(alpha = 0.86f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(start = 10.dp, top = 10.dp, end = 160.dp)
              .border(1.dp, BlueprintBorder, RoundedCornerShape(8.dp)),
          ) {
            val hint = when (editorMode) {
              EditorMode.WIRE -> "Drag pin-to-pin (or tap 2 pins) to wire • Pick wire color above"
              EditorMode.MOVE -> "Drag parts to arrange • Pinch/drag grid to pan & zoom"
              EditorMode.TEST -> "Tap/hold buttons & switches on diagram • Tap wires to probe"
            }
            Text(
              text = hint,
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
      }

      // Floating Zoom In / Zoom % / Zoom Out Pill Bar
      Surface(
        color = BlueprintSurface.copy(alpha = 0.92f),
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 4.dp,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(10.dp)
          .border(1.dp, BlueprintBorder, RoundedCornerShape(12.dp)),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
          IconButton(
            onClick = { applyZoomTarget(zoomScale / 1.25f) },
            enabled = zoomScale > 0.26f,
            modifier = Modifier
              .size(40.dp)
              .testTag("zoom_out_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Remove,
              contentDescription = "Zoom Out",
              tint = if (zoomScale > 0.26f) TextPrimary else TextSecondary.copy(alpha = 0.35f),
              modifier = Modifier.size(18.dp),
            )
          }
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .clickable { applyZoomTarget(0.85f) }
              .padding(horizontal = 6.dp, vertical = 6.dp)
              .testTag("zoom_reset_button"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "${(zoomScale * 100f).roundToInt()}%",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = SparkAmberGlow,
            )
          }
          IconButton(
            onClick = { applyZoomTarget(zoomScale * 1.25f) },
            enabled = zoomScale < 2.49f,
            modifier = Modifier
              .size(40.dp)
              .testTag("zoom_in_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = "Zoom In",
              tint = if (zoomScale < 2.49f) TextPrimary else TextSecondary.copy(alpha = 0.35f),
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }

  if (showPartsTray) {
    PartsTraySheet(
      onDismiss = { showPartsTray = false },
      onAddComponent = { type ->
        val offsetIndex = (doc.components.size % 5) * 32f
        val centerWorldX = (80f * density.density - panOffset.x) / (zoomScale * density.density) + offsetIndex
        val centerWorldY = (120f * density.density - panOffset.y) / (zoomScale * density.density) + offsetIndex
        viewModel.addComponent(type, centerWorldX, centerWorldY)
      },
    )
  }

  if (showLibrary) {
    HarnessLibrarySheet(
      activeDocument = doc,
      savedHarnesses = savedHarnesses,
      onDismiss = { showLibrary = false },
      onNewBlank = {
        viewModel.newBlankHarness()
        panOffset = Offset(24f, 40f)
        zoomScale = 0.85f
      },
      onSelectHarness = { selected ->
        viewModel.loadHarness(selected)
        panOffset = Offset(18f, 28f)
        zoomScale = if (selected.components.size > 6) 0.56f else 0.85f
      },
      onSaveCurrent = viewModel::saveCurrentHarness,
      onDeleteSaved = viewModel::deleteSavedHarness,
    )
  }
}

@Composable
private fun EmptyWorkbenchCard(
  onAddPart: () -> Unit,
  onQuickStarterKit: () -> Unit,
  onOpenTemplates: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = BlueprintSurface.copy(alpha = 0.94f),
    shape = RoundedCornerShape(16.dp),
    modifier = modifier
      .padding(24.dp)
      .border(1.dp, BlueprintBorder, RoundedCornerShape(16.dp)),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "Custom Motorcycle Wiring Bench",
        style = MaterialTheme.typography.titleMedium,
        color = SparkAmber,
        textAlign = TextAlign.Center,
      )
      Text(
        text = "Build your own harness from scratch: place Battery, Fuses, 4/5-Pin Relays, Push Buttons, Hazard Switch, Aux Hi/Lo Lights, Stator & CDI, pick wire colors, and test live.",
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(4.dp))
      Button(
        onClick = onAddPart,
        colors = ButtonDefaults.buttonColors(containerColor = SparkAmber),
        modifier = Modifier.fillMaxWidth().testTag("empty_add_part_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Text(" Add Your First Component", modifier = Modifier.padding(start = 6.dp))
      }
      OutlinedButton(
        onClick = onQuickStarterKit,
        modifier = Modifier.fillMaxWidth().testTag("empty_starter_kit_button"),
      ) {
        Text("Drop Battery + 15A Fuse + Ground", color = VoltCyan)
      }
      OutlinedButton(
        onClick = onOpenTemplates,
        modifier = Modifier.fillMaxWidth().testTag("empty_templates_button"),
      ) {
        Text("Browse Reference Templates", color = TextSecondary)
      }
    }
  }
}

@Composable
private fun WorkbenchTopBar(
  harnessName: String,
  bikeStyle: String,
  editorMode: EditorMode,
  wireColorChoice: WireColor?,
  canUndo: Boolean,
  onModeChange: (EditorMode) -> Unit,
  onSelectWireColor: (WireColor?) -> Unit,
  onUndo: () -> Unit,
  onNewBlank: () -> Unit,
  onResetView: () -> Unit,
  onOpenLibrary: () -> Unit,
) {
  Surface(
    color = BlueprintSurface,
    tonalElevation = 4.dp,
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, BlueprintBorder),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "MOTOWIRE",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = SparkAmber,
            )
            Text(
              text = "• $bikeStyle",
              style = MaterialTheme.typography.labelSmall,
              color = VoltCyan,
            )
          }
          Text(
            text = harnessName,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onUndo,
            enabled = canUndo,
            modifier = Modifier.testTag("undo_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Undo,
              contentDescription = "Undo",
              tint = if (canUndo) TextPrimary else TextSecondary.copy(alpha = 0.35f),
            )
          }
          IconButton(
            onClick = onNewBlank,
            modifier = Modifier.testTag("new_blank_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.NoteAdd,
              contentDescription = "New Blank Harness",
              tint = TextPrimary,
            )
          }
          IconButton(
            onClick = onResetView,
            modifier = Modifier.testTag("reset_view_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.CenterFocusStrong,
              contentDescription = "Fit Schematic View",
              tint = TextPrimary,
            )
          }
          IconButton(
            onClick = onOpenLibrary,
            modifier = Modifier.testTag("library_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.FolderOpen,
              contentDescription = "Open Harness Library",
              tint = SparkAmber,
            )
          }
        }
      }

      // Mode Switcher Pills
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ModePill(
          icon = Icons.Rounded.Cable,
          label = "Wire",
          selected = editorMode == EditorMode.WIRE,
          onClick = { onModeChange(EditorMode.WIRE) },
          modifier = Modifier.weight(1f).testTag("mode_wire"),
        )
        ModePill(
          icon = Icons.Rounded.OpenWith,
          label = "Move Parts",
          selected = editorMode == EditorMode.MOVE,
          onClick = { onModeChange(EditorMode.MOVE) },
          modifier = Modifier.weight(1f).testTag("mode_move"),
        )
        ModePill(
          icon = Icons.Rounded.TouchApp,
          label = "Test",
          selected = editorMode == EditorMode.TEST,
          onClick = { onModeChange(EditorMode.TEST) },
          modifier = Modifier.weight(1f).testTag("mode_test"),
        )
      }

      // Wire Color Picker Bar when in Wire Mode
      AnimatedVisibility(visible = editorMode == EditorMode.WIRE) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val isAuto = wireColorChoice == null
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(if (isAuto) SparkAmber.copy(alpha = 0.22f) else BlueprintSurfaceElevated)
              .border(1.dp, if (isAuto) SparkAmber else BlueprintBorder, RoundedCornerShape(8.dp))
              .clickable { onSelectWireColor(null) }
              .padding(horizontal = 8.dp, vertical = 4.dp)
              .testTag("wire_color_auto"),
          ) {
            Text(
              text = "AUTO",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
              color = if (isAuto) SparkAmberGlow else TextSecondary,
            )
          }
          WireColor.entries.forEach { wc ->
            val selected = wireColorChoice == wc
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (selected) Color(wc.hex).copy(alpha = 0.24f) else BlueprintSurfaceElevated)
                .border(1.dp, if (selected) Color.White else BlueprintBorder, RoundedCornerShape(8.dp))
                .clickable { onSelectWireColor(wc) }
                .padding(horizontal = 7.dp, vertical = 4.dp)
                .testTag("wire_color_${wc.name}"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(12.dp)
                  .clip(CircleShape)
                  .background(Color(wc.hex))
                  .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
              ) {
                wc.stripeHex?.let { stripe ->
                  Box(
                    modifier = Modifier
                      .align(Alignment.Center)
                      .fillMaxWidth()
                      .height(3.dp)
                      .background(Color(stripe))
                  )
                }
              }
              Text(
                text = wc.shortCode,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (selected) TextPrimary else TextSecondary,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ModePill(
  icon: ImageVector,
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(if (selected) SparkAmber.copy(alpha = 0.18f) else BlueprintSurfaceElevated)
      .border(1.dp, if (selected) SparkAmber else BlueprintBorder, RoundedCornerShape(10.dp))
      .clickable { onClick() }
      .padding(vertical = 8.dp, horizontal = 10.dp),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (selected) SparkAmber else TextSecondary,
      modifier = Modifier.size(16.dp),
    )
    Spacer(Modifier.width(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = if (selected) SparkAmber else TextSecondary,
    )
  }
}
