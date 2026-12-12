package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HarnessPresets
import com.example.data.PrebuildAssembly
import com.example.model.HarnessDocument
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

private enum class LibraryTab(val label: String) {
  SAVED_IMPORT("Saved & Import"),
  PREBUILDS("Custom Prebuilds"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HarnessLibrarySheet(
  activeDocument: HarnessDocument,
  savedHarnesses: List<HarnessDocument>,
  groupSelectionCount: Int = 0,
  onDismiss: () -> Unit,
  onNewBlank: () -> Unit,
  onSelectHarness: (HarnessDocument) -> Unit,
  onSaveCurrent: (name: String, description: String) -> Unit,
  onSaveAsCustomPrebuild: (name: String, description: String) -> Unit = { _, _ -> },
  onInsertPrebuild: (PrebuildAssembly) -> Unit = {},
  onImportFromFile: () -> Unit = {},
  onImportFromJsonText: (String) -> Boolean = { false },
  onExportHarness: (HarnessDocument) -> Unit = {},
  onDeleteSaved: (String) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var activeTab by remember { mutableStateOf(LibraryTab.SAVED_IMPORT) }
  var showSaveDialog by remember { mutableStateOf(false) }
  var showSavePrebuildDialog by remember { mutableStateOf(false) }
  var showPasteImportDialog by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = BlueprintSurface,
    contentColor = TextPrimary,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(0.84f)
        .padding(horizontal = 16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Wiring Library & Prebuilds",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
          )
          Text(
            text = "Save, import/export .json harnesses, or drop custom prebuilds",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        }
        Button(
          onClick = { showSaveDialog = true },
          colors = ButtonDefaults.buttonColors(containerColor = SparkAmber),
          modifier = Modifier.testTag("save_harness_button"),
        ) {
          Icon(Icons.Rounded.Save, contentDescription = "Save current harness")
          Text(" Save", modifier = Modifier.padding(start = 4.dp))
        }
      }

      Spacer(Modifier.height(10.dp))

      // Section Switcher Tabs
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        LibraryTabPill(
          icon = Icons.Rounded.FolderOpen,
          label = "Saved & Import",
          selected = activeTab == LibraryTab.SAVED_IMPORT,
          accent = VoltCyan,
          onClick = { activeTab = LibraryTab.SAVED_IMPORT },
          modifier = Modifier.weight(1f).testTag("library_tab_saved"),
        )
        LibraryTabPill(
          icon = Icons.Rounded.Build,
          label = "Custom Prebuilds",
          selected = activeTab == LibraryTab.PREBUILDS,
          accent = SparkAmber,
          onClick = { activeTab = LibraryTab.PREBUILDS },
          modifier = Modifier.weight(1f).testTag("library_tab_prebuilds"),
        )
      }

      Spacer(Modifier.height(10.dp))

      if (activeTab == LibraryTab.SAVED_IMPORT) {
        // Import / Export Mode Bar
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          OutlinedButton(
            onClick = {
              onImportFromFile()
              onDismiss()
            },
            modifier = Modifier.weight(1f).testTag("import_file_button"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
          ) {
            Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = VoltCyan, modifier = Modifier.size(16.dp))
            Text(" Import File", color = VoltCyan, fontSize = 11.sp)
          }
          OutlinedButton(
            onClick = { showPasteImportDialog = true },
            modifier = Modifier.weight(1f).testTag("import_paste_button"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
          ) {
            Icon(Icons.Rounded.Code, contentDescription = null, tint = GroundEmerald, modifier = Modifier.size(16.dp))
            Text(" Paste JSON", color = GroundEmerald, fontSize = 11.sp)
          }
          OutlinedButton(
            onClick = { onExportHarness(activeDocument) },
            modifier = Modifier.weight(1f).testTag("export_active_button"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
          ) {
            Icon(Icons.Rounded.Download, contentDescription = null, tint = SparkAmber, modifier = Modifier.size(16.dp))
            Text(" Export", color = SparkAmber, fontSize = 11.sp)
          }
        }

        Spacer(Modifier.height(8.dp))

        OutlinedButton(
          onClick = {
            onNewBlank()
            onDismiss()
          },
          modifier = Modifier.fillMaxWidth().testTag("new_blank_harness_button"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, tint = GroundEmerald)
          Text(" Start New Blank Custom Wiring", color = GroundEmerald)
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          contentPadding = PaddingValues(bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (savedHarnesses.isNotEmpty()) {
            item {
              Text(
                text = "SAVED & IMPORTED HARNESSES",
                style = MaterialTheme.typography.labelMedium,
                color = VoltCyan,
              )
            }
            items(savedHarnesses, key = { "saved_${it.id}" }) { doc ->
              HarnessRowCard(
                doc = doc,
                isActive = doc.id == activeDocument.id,
                canDelete = true,
                onSelect = {
                  onSelectHarness(doc)
                  onDismiss()
                },
                onExport = { onExportHarness(doc) },
                onDelete = { onDeleteSaved(doc.id) },
              )
            }
          }

          item {
            Text(
              text = "REFERENCE TEMPLATES",
              style = MaterialTheme.typography.labelMedium,
              color = SparkAmber,
              modifier = Modifier.padding(top = 6.dp),
            )
          }
          items(HarnessPresets.allPresets(), key = { "preset_${it.id}" }) { doc ->
            HarnessRowCard(
              doc = doc,
              isActive = doc.id == activeDocument.id,
              canDelete = false,
              onSelect = {
                onSelectHarness(doc)
                onDismiss()
              },
              onExport = { onExportHarness(doc) },
              onDelete = {},
            )
          }
        }
      } else {
        // Custom Build for Prebuild Tab
        Button(
          onClick = { showSavePrebuildDialog = true },
          colors = ButtonDefaults.buttonColors(containerColor = VoltCyan),
          modifier = Modifier.fillMaxWidth().testTag("save_custom_prebuild_button"),
        ) {
          Icon(Icons.Rounded.AddBox, contentDescription = null, tint = BlueprintVoid)
          Text(
            text = if (groupSelectionCount > 0) {
              " Save $groupSelectionCount Selected Parts as Custom Prebuild"
            } else {
              " Save Current Bench as Custom Prebuild"
            },
            color = BlueprintVoid,
            fontWeight = FontWeight.Bold,
          )
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          contentPadding = PaddingValues(bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          item {
            Text(
              text = "INSERT PREBUILD MODULE ONTO CURRENT CANVAS",
              style = MaterialTheme.typography.labelMedium,
              color = GroundEmerald,
            )
          }
          items(HarnessPresets.allPrebuildAssemblies(), key = { it.id }) { pb ->
            PrebuildModuleCard(
              prebuild = pb,
              onInsert = {
                onInsertPrebuild(pb)
                onDismiss()
              },
            )
          }

          val savedPrebuilds = savedHarnesses.filter {
            it.bikeStyle.contains("Prebuild", ignoreCase = true) || it.id.startsWith("prebuild_")
          }
          if (savedPrebuilds.isNotEmpty()) {
            item {
              Text(
                text = "MY SAVED CUSTOM PREBUILDS",
                style = MaterialTheme.typography.labelMedium,
                color = VoltCyan,
                modifier = Modifier.padding(top = 6.dp),
              )
            }
            items(savedPrebuilds, key = { "pb_${it.id}" }) { doc ->
              HarnessRowCard(
                doc = doc,
                isActive = doc.id == activeDocument.id,
                canDelete = true,
                onSelect = {
                  onSelectHarness(doc)
                  onDismiss()
                },
                onExport = { onExportHarness(doc) },
                onDelete = { onDeleteSaved(doc.id) },
              )
            }
          }

          item {
            Text(
              text = "FULL CUSTOM PREBUILD BIKES",
              style = MaterialTheme.typography.labelMedium,
              color = SparkAmber,
              modifier = Modifier.padding(top = 6.dp),
            )
          }
          items(HarnessPresets.allCustomPrebuildHarnesses(), key = { "full_${it.id}" }) { doc ->
            HarnessRowCard(
              doc = doc,
              isActive = doc.id == activeDocument.id,
              canDelete = false,
              onSelect = {
                onSelectHarness(doc)
                onDismiss()
              },
              onExport = { onExportHarness(doc) },
              onDelete = {},
            )
          }
        }
      }
    }
  }

  if (showSaveDialog) {
    var name by remember {
      mutableStateOf(
        if (activeDocument.id.startsWith("preset_") || activeDocument.id == "custom_new_harness") {
          "My Custom Harness"
        } else activeDocument.name
      )
    }
    var desc by remember { mutableStateOf(activeDocument.description) }

    AlertDialog(
      onDismissRequest = { showSaveDialog = false },
      containerColor = BlueprintSurfaceElevated,
      title = { Text("Save Custom Wiring Harness", color = TextPrimary) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Harness Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("save_name_input"),
          )
          OutlinedTextField(
            value = desc,
            onValueChange = { desc = it },
            label = { Text("Notes / Bike Setup") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onSaveCurrent(name, desc)
            showSaveDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = SparkAmber),
          modifier = Modifier.testTag("confirm_save_button"),
        ) {
          Text("Save Locally")
        }
      },
      dismissButton = {
        TextButton(onClick = { showSaveDialog = false }) {
          Text("Cancel", color = TextSecondary)
        }
      },
    )
  }

  if (showSavePrebuildDialog) {
    var pbName by remember { mutableStateOf("My Custom Prebuild") }
    var pbDesc by remember { mutableStateOf("Custom pre-wired motorcycle assembly") }
    AlertDialog(
      onDismissRequest = { showSavePrebuildDialog = false },
      containerColor = BlueprintSurfaceElevated,
      title = { Text("Save Custom Build for Prebuild", color = TextPrimary) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = if (groupSelectionCount > 0) {
              "Saves the $groupSelectionCount currently selected parts and internal wires into your Custom Prebuilds library."
            } else {
              "Saves the active workbench layout into your Custom Prebuilds library."
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
          OutlinedTextField(
            value = pbName,
            onValueChange = { pbName = it },
            label = { Text("Custom Prebuild Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("save_prebuild_name_input"),
          )
          OutlinedTextField(
            value = pbDesc,
            onValueChange = { pbDesc = it },
            label = { Text("Description") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onSaveAsCustomPrebuild(pbName, pbDesc)
            showSavePrebuildDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = VoltCyan),
        ) {
          Text("Save Prebuild", color = BlueprintVoid)
        }
      },
      dismissButton = {
        TextButton(onClick = { showSavePrebuildDialog = false }) {
          Text("Cancel", color = TextSecondary)
        }
      },
    )
  }

  if (showPasteImportDialog) {
    var jsonText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
      onDismissRequest = { showPasteImportDialog = false },
      containerColor = BlueprintSurfaceElevated,
      title = { Text("Import Saved Wiring JSON", color = TextPrimary) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Paste exported MotoWire JSON below to import & open it on the workbench.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
          OutlinedTextField(
            value = jsonText,
            onValueChange = {
              jsonText = it
              errorMsg = null
            },
            label = { Text("Wiring JSON") },
            minLines = 5,
            maxLines = 9,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth().testTag("paste_import_input"),
          )
          errorMsg?.let { err ->
            Text(text = err, color = FaultCrimson, style = MaterialTheme.typography.labelSmall)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val ok = onImportFromJsonText(jsonText)
            if (ok) {
              showPasteImportDialog = false
              onDismiss()
            } else {
              errorMsg = "Invalid or empty MotoWire JSON harness."
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = GroundEmerald),
          modifier = Modifier.testTag("confirm_paste_import_button"),
        ) {
          Text("Import Wiring", color = BlueprintVoid)
        }
      },
      dismissButton = {
        TextButton(onClick = { showPasteImportDialog = false }) {
          Text("Cancel", color = TextSecondary)
        }
      },
    )
  }
}

@Composable
private fun LibraryTabPill(
  icon: ImageVector,
  label: String,
  selected: Boolean,
  accent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(if (selected) accent.copy(alpha = 0.2f) else BlueprintSurfaceElevated)
      .border(1.2.dp, if (selected) accent else BlueprintBorder, RoundedCornerShape(10.dp))
      .clickable { onClick() }
      .padding(horizontal = 10.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(icon, contentDescription = null, tint = if (selected) accent else TextSecondary, modifier = Modifier.size(16.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
      color = if (selected) accent else TextSecondary,
      maxLines = 1,
    )
  }
}

@Composable
private fun PrebuildModuleCard(
  prebuild: PrebuildAssembly,
  onInsert: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(BlueprintSurfaceElevated)
      .border(1.2.dp, GroundEmerald.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
      .clickable { onInsert() }
      .padding(12.dp)
      .testTag("prebuild_item_${prebuild.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = prebuild.name,
          style = MaterialTheme.typography.titleSmall,
          color = TextPrimary,
        )
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(GroundEmerald.copy(alpha = 0.16f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
          Text(
            text = prebuild.category,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = GroundEmerald,
          )
        }
      }
      Text(
        text = prebuild.description,
        style = MaterialTheme.typography.bodySmall,
        color = TextSecondary,
      )
      Text(
        text = "${prebuild.components.size} grouped parts • ${prebuild.wires.size} pre-wired leads",
        style = MaterialTheme.typography.labelSmall,
        color = VoltCyan,
      )
    }
    Icon(
      imageVector = Icons.Rounded.AddBox,
      contentDescription = "Drop prebuild onto canvas",
      tint = GroundEmerald,
      modifier = Modifier.padding(start = 8.dp),
    )
  }
}

@Composable
private fun HarnessRowCard(
  doc: HarnessDocument,
  isActive: Boolean,
  canDelete: Boolean,
  onSelect: () -> Unit,
  onExport: () -> Unit,
  onDelete: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(BlueprintSurfaceElevated)
      .border(1.2.dp, if (isActive) SparkAmber else BlueprintBorder, RoundedCornerShape(12.dp))
      .clickable { onSelect() }
      .padding(12.dp)
      .testTag("harness_item_${doc.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = doc.name,
          style = MaterialTheme.typography.titleSmall,
          color = if (isActive) SparkAmber else TextPrimary,
        )
        Text(
          text = doc.bikeStyle,
          style = MaterialTheme.typography.labelSmall,
          color = VoltCyan,
        )
      }
      Text(
        text = doc.description,
        style = MaterialTheme.typography.bodySmall,
        color = TextSecondary,
      )
      Text(
        text = "${doc.components.size} parts • ${doc.wires.size} wires",
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary.copy(alpha = 0.8f),
      )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onExport) {
        Icon(
          imageVector = Icons.Rounded.Download,
          contentDescription = "Export JSON",
          tint = VoltCyan,
        )
      }
      if (canDelete) {
        IconButton(onClick = onDelete) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Delete saved harness",
            tint = FaultCrimson,
          )
        }
      }
    }
  }
}
