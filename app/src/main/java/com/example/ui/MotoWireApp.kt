package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.GroupWork
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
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
import com.example.model.HarnessDocument
import com.example.model.WireColor
import com.example.model.WireGauge
import com.example.ui.components.HarnessLibrarySheet
import com.example.ui.components.OscilloscopeAndControlsDock
import com.example.ui.components.PartsTraySheet
import com.example.ui.components.SchematicCanvas
import com.example.ui.components.WiringAnalysisSheet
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

@Composable
fun MotoWireApp(viewModel: MotoWireViewModel) {
  val doc by viewModel.activeDocument.collectAsStateWithLifecycle()
  val snapshot by viewModel.simSnapshot.collectAsStateWithLifecycle()
  val editorMode by viewModel.editorMode.collectAsStateWithLifecycle()
  val selectedCompId by viewModel.selectedComponentId.collectAsStateWithLifecycle()
  val selectedWireId by viewModel.selectedWireId.collectAsStateWithLifecycle()
  val groupSelectionIds by viewModel.groupSelectionIds.collectAsStateWithLifecycle()
  val wireColorChoice by viewModel.wireColorChoice.collectAsStateWithLifecycle()
  val wireGaugeChoice by viewModel.wireGaugeChoice.collectAsStateWithLifecycle()
  val throttleRpm by viewModel.throttleRpm.collectAsStateWithLifecycle()
  val engineRunning by viewModel.engineRunning.collectAsStateWithLifecycle()
  val savedHarnesses by viewModel.savedHarnesses.collectAsStateWithLifecycle()
  val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
  val fuseBlownLog by viewModel.fuseBlownLog.collectAsStateWithLifecycle()
  val displayRefreshHz by viewModel.displayRefreshHz.collectAsStateWithLifecycle()

  val context = LocalContext.current
  val density = LocalDensity.current
  val view = LocalView.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val animTimeState = remember { mutableFloatStateOf(0f) }
  val animTimeProvider = remember { { animTimeState.floatValue } }

  var pendingExportDoc by remember { mutableStateOf<HarnessDocument?>(null) }
  val importFileLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      val readResult = runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
          ?: throw IllegalStateException("Unable to open selected file")
      }
      readResult.fold(
        onSuccess = { jsonText ->
          if (jsonText.isBlank()) {
            viewModel.notifyBanner("Import failed: selected JSON file is empty")
          } else {
            viewModel.importHarnessJson(jsonText, loadImmediately = true)
          }
        },
        onFailure = { err ->
          viewModel.notifyBanner("Import failed: ${err.message ?: "could not read file"}")
        },
      )
    }
  }
  val exportFileLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    val targetDoc = pendingExportDoc
    pendingExportDoc = null
    if (uri != null && targetDoc != null) {
      val writeResult = runCatching {
        val json = viewModel.exportHarnessJson(targetDoc)
        val stream = context.contentResolver.openOutputStream(uri)
          ?: throw IllegalStateException("Unable to open destination file")
        stream.bufferedWriter(Charsets.UTF_8).use { it.write(json) }
      }
      writeResult.fold(
        onSuccess = {
          viewModel.notifyBanner("Exported \"${targetDoc.name}\" JSON")
        },
        onFailure = { err ->
          viewModel.notifyBanner("Export failed: ${err.message ?: "could not write file"}")
        },
      )
    }
  }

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
  var showAnalysis by remember { mutableStateOf(false) }
  var showNameGroupDialog by remember { mutableStateOf(false) }
  var selectedWaypointIndex by remember(selectedWireId) { mutableStateOf<Int?>(null) }

  val namedGroups = remember(doc.components) {
    doc.components.mapNotNull { c ->
      c.groupId?.let { gid -> gid to (c.groupName ?: "Group") }
    }.distinctBy { it.first }
  }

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
        wireGaugeChoice = wireGaugeChoice,
        groupSelectionCount = groupSelectionIds.size,
        namedGroups = namedGroups,
        canUndo = viewModel.canUndo(),
        onModeChange = viewModel::setEditorMode,
        onSelectWireColor = viewModel::setWireColorChoice,
        onSelectWireGauge = viewModel::setWireGaugeChoice,
        onCreateGroupClick = { showNameGroupDialog = true },
        onUngroupClick = viewModel::ungroupSelected,
        onAlignRowClick = { viewModel.alignGroupSelection(alignRow = true) },
        onAlignColClick = { viewModel.alignGroupSelection(alignRow = false) },
        onDuplicateGroupClick = viewModel::duplicateGroupSelection,
        onDeleteGroupClick = viewModel::deleteGroupSelection,
        onClearGroupSelection = viewModel::clearGroupSelection,
        onSelectExistingGroup = viewModel::selectGroupById,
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
        fuseBlownLog = fuseBlownLog,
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
        onSetLightChannelWattage = viewModel::setLightChannelWattage,
        onSetFlasherType = viewModel::setFlasherType,
        onSetTimerDelay = viewModel::setTimerDelay,
        onSetGearboxMaxMode = viewModel::setGearboxMaxMode,
        onShiftGearboxManual = viewModel::shiftGearboxManual,
        onTriggerGearSwitch = viewModel::triggerGearUpDownSwitch,
        onSetMultimeterMode = viewModel::setMultimeterMode,
        onRenameComponent = viewModel::renameComponent,
        onSetComponentScale = viewModel::setComponentScale,
        onSetComponentRotatedVertical = viewModel::setComponentRotatedVertical,
        onSetTerminalCount = viewModel::setTerminalCount,
        onThrottleChange = viewModel::setThrottleRpm,
        onSetWireColor = { wc -> viewModel.setWireColorChoice(wc) },
        onSetWireGauge = { g -> viewModel.setWireGaugeChoice(g) },
        selectedWaypointIndex = selectedWaypointIndex,
        onAddWireBend = { wId ->
          viewModel.addWireBend(wId)
          selectedWaypointIndex = null
        },
        onRemoveWireBend = { wId, wpIdx ->
          viewModel.removeWireBend(wId, wpIdx)
          selectedWaypointIndex = null
        },
        onResetWireToAutoPath = { wId ->
          viewModel.resetWireToAutoPath(wId)
          selectedWaypointIndex = null
        },
        onOpenAnalysis = { showAnalysis = true },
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
        groupSelectionIds = groupSelectionIds,
        activeWireColorChoice = wireColorChoice,
        panOffset = panOffset,
        zoomScale = zoomScale,
        onPanZoomChange = { p, z ->
          panOffset = p
          zoomScale = z
        },
        onSelectComponent = viewModel::selectComponent,
        onSelectWire = viewModel::selectWire,
        onToggleGroupMember = viewModel::toggleGroupSelection,
        onToggleComponentAction = viewModel::toggleComponentAction,
        onPushButtonPress = viewModel::setPushButtonPressed,
        onTriggerGearSwitch = viewModel::triggerGearUpDownSwitch,
        onMoveComponent = viewModel::moveComponent,
        onTransformStart = viewModel::beginTransformUndo,
        onResizeComponent = { id, newScale -> viewModel.setComponentScale(id, newScale, recordUndo = false) },
        selectedWaypointIndex = selectedWaypointIndex,
        onSelectWaypoint = { selectedWaypointIndex = it },
        onCommitWireWaypoints = { wId, pts -> viewModel.setWireWaypoints(wId, pts, recordUndo = true) },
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
              EditorMode.WIRE -> "Tap Pin 1 -> tap canvas to bend -> tap Pin 2 • Tap wire to drag bends"
              EditorMode.MOVE -> "Tap & drag any icon to move • Drag corner grip or Size slider to resize"
              EditorMode.GROUP -> "Tap parts to multi-select • Drag to move selection • Group, Align or Clone above"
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
      groupSelectionCount = groupSelectionIds.size,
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
      onSaveAsCustomPrebuild = viewModel::saveSelectionAsCustomPrebuild,
      onInsertPrebuild = { prebuild ->
        val pxPerDp = density.density * zoomScale
        val targetWorldX = ((canvasSize.width * 0.25f) - panOffset.x) / pxPerDp
        val targetWorldY = ((canvasSize.height * 0.22f) - panOffset.y) / pxPerDp
        viewModel.insertPrebuildAssembly(
          prebuild = prebuild,
          targetWorldX = targetWorldX.coerceAtLeast(40f),
          targetWorldY = targetWorldY.coerceAtLeast(40f),
        )
      },
      onImportFromFile = {
        importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
      },
      onImportFromJsonText = { rawJson ->
        viewModel.importHarnessJson(rawJson, loadImmediately = true)
      },
      onExportHarness = { targetDoc ->
        pendingExportDoc = targetDoc
        val safeName = targetDoc.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "motowire" }
        exportFileLauncher.launch("${safeName}.json")
      },
      onDeleteSaved = viewModel::deleteSavedHarness,
    )
  }

  if (showAnalysis) {
    WiringAnalysisSheet(
      snapshot = snapshot,
      fuseBlownLog = fuseBlownLog,
      onClearFuseLog = viewModel::clearFuseBlownLog,
      onDismiss = { showAnalysis = false },
      onChangeWireGauge = viewModel::setWireGauge,
      onInspectWire = { wireId ->
        viewModel.selectWire(wireId)
        showAnalysis = false
      },
    )
  }

  if (showNameGroupDialog) {
    var grpName by remember { mutableStateOf("Group #${namedGroups.size + 1}") }
    AlertDialog(
      onDismissRequest = { showNameGroupDialog = false },
      containerColor = BlueprintSurfaceElevated,
      title = { Text("Name Component Group", color = TextPrimary) },
      text = {
        OutlinedTextField(
          value = grpName,
          onValueChange = { grpName = it },
          label = { Text("Group Name (e.g. Cockpit, Ignition)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("group_name_input"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.groupSelectedComponents(grpName)
            showNameGroupDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = GroundEmerald),
          modifier = Modifier.testTag("confirm_group_button"),
        ) {
          Text("Create Group", color = BlueprintVoid)
        }
      },
      dismissButton = {
        TextButton(onClick = { showNameGroupDialog = false }) {
          Text("Cancel", color = TextSecondary)
        }
      },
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
  wireGaugeChoice: WireGauge?,
  groupSelectionCount: Int,
  namedGroups: List<Pair<String, String>>,
  canUndo: Boolean,
  onModeChange: (EditorMode) -> Unit,
  onSelectWireColor: (WireColor?) -> Unit,
  onSelectWireGauge: (WireGauge?) -> Unit,
  onCreateGroupClick: () -> Unit,
  onUngroupClick: () -> Unit,
  onAlignRowClick: () -> Unit,
  onAlignColClick: () -> Unit,
  onDuplicateGroupClick: () -> Unit,
  onDeleteGroupClick: () -> Unit,
  onClearGroupSelection: () -> Unit,
  onSelectExistingGroup: (String) -> Unit,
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
        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
          label = "Move",
          selected = editorMode == EditorMode.MOVE,
          onClick = { onModeChange(EditorMode.MOVE) },
          modifier = Modifier.weight(1f).testTag("mode_move"),
        )
        ModePill(
          icon = Icons.Rounded.GroupWork,
          label = if (groupSelectionCount > 0) "Group ($groupSelectionCount)" else "Group",
          selected = editorMode == EditorMode.GROUP,
          onClick = { onModeChange(EditorMode.GROUP) },
          modifier = Modifier.weight(1f).testTag("mode_group"),
        )
        ModePill(
          icon = Icons.Rounded.TouchApp,
          label = "Test",
          selected = editorMode == EditorMode.TEST,
          onClick = { onModeChange(EditorMode.TEST) },
          modifier = Modifier.weight(1f).testTag("mode_test"),
        )
      }

      // Group Mode Action Bar
      AnimatedVisibility(visible = editorMode == EditorMode.GROUP || groupSelectionCount > 0) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            GroupActionChip(
              label = if (groupSelectionCount >= 2) "Group ($groupSelectionCount)" else "Group (2+)",
              accent = GroundEmerald,
              enabled = groupSelectionCount >= 2,
              onClick = onCreateGroupClick,
              modifier = Modifier.testTag("group_create_chip"),
            )
            GroupActionChip(
              label = "Ungroup",
              accent = VoltCyan,
              enabled = groupSelectionCount > 0,
              onClick = onUngroupClick,
              modifier = Modifier.testTag("group_ungroup_chip"),
            )
            GroupActionChip(
              label = "Align Row",
              accent = VoltCyan,
              enabled = groupSelectionCount >= 2,
              onClick = onAlignRowClick,
              modifier = Modifier.testTag("group_align_row_chip"),
            )
            GroupActionChip(
              label = "Align Col",
              accent = VoltCyan,
              enabled = groupSelectionCount >= 2,
              onClick = onAlignColClick,
              modifier = Modifier.testTag("group_align_col_chip"),
            )
            GroupActionChip(
              label = "Clone",
              accent = SparkAmber,
              enabled = groupSelectionCount > 0,
              onClick = onDuplicateGroupClick,
              modifier = Modifier.testTag("group_duplicate_chip"),
            )
            GroupActionChip(
              label = "Delete",
              accent = FaultCrimson,
              enabled = groupSelectionCount > 0,
              onClick = onDeleteGroupClick,
              modifier = Modifier.testTag("group_delete_chip"),
            )
            if (groupSelectionCount > 0) {
              GroupActionChip(
                label = "Clear",
                accent = TextSecondary,
                enabled = true,
                onClick = onClearGroupSelection,
                modifier = Modifier.testTag("group_clear_chip"),
              )
            }
          }
          if (namedGroups.isNotEmpty()) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "GROUPS:",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = TextSecondary,
              )
              namedGroups.forEach { (gid, gname) ->
                GroupActionChip(
                  label = gname,
                  accent = VoltCyan,
                  enabled = true,
                  onClick = { onSelectExistingGroup(gid) },
                  modifier = Modifier.testTag("select_group_$gid"),
                )
              }
            }
          }
        }
      }

      // Wire Color & Gauge Picker Bars when in Wire Mode
      AnimatedVisibility(visible = editorMode == EditorMode.WIRE) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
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

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "SIZE:",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
              color = TextSecondary,
            )
            val isGaugeAuto = wireGaugeChoice == null
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(if (isGaugeAuto) VoltCyan.copy(alpha = 0.22f) else BlueprintSurfaceElevated)
                .border(1.dp, if (isGaugeAuto) VoltCyan else BlueprintBorder, RoundedCornerShape(7.dp))
                .clickable { onSelectWireGauge(null) }
                .padding(horizontal = 7.dp, vertical = 3.dp)
                .testTag("wire_gauge_auto"),
            ) {
              Text(
                text = "AUTO",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                color = if (isGaugeAuto) VoltCyan else TextSecondary,
              )
            }
            WireGauge.entries.forEach { g ->
              val sel = wireGaugeChoice == g
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(7.dp))
                  .background(if (sel) VoltCyan.copy(alpha = 0.22f) else BlueprintSurfaceElevated)
                  .border(1.dp, if (sel) VoltCyan else BlueprintBorder, RoundedCornerShape(7.dp))
                  .clickable { onSelectWireGauge(g) }
                  .padding(horizontal = 7.dp, vertical = 3.dp)
                  .testTag("wire_gauge_${g.name}"),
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
      .padding(vertical = 8.dp, horizontal = 6.dp),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (selected) SparkAmber else TextSecondary,
      modifier = Modifier.size(15.dp),
    )
    Spacer(Modifier.width(4.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
      color = if (selected) SparkAmber else TextSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun GroupActionChip(
  label: String,
  accent: Color,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(7.dp))
      .background(if (enabled) accent.copy(alpha = 0.18f) else BlueprintSurfaceElevated)
      .border(1.dp, if (enabled) accent else BlueprintBorder.copy(alpha = 0.5f), RoundedCornerShape(7.dp))
      .then(if (enabled) Modifier.clickable { onClick() } else Modifier)
      .padding(horizontal = 8.dp, vertical = 4.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
      color = if (enabled) accent else TextSecondary.copy(alpha = 0.45f),
      maxLines = 1,
    )
  }
}
