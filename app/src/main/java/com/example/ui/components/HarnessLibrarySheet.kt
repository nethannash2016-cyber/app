package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.HarnessPresets
import com.example.model.HarnessDocument
import com.example.ui.theme.BlueprintBorder
import com.example.ui.theme.BlueprintSurface
import com.example.ui.theme.BlueprintSurfaceElevated
import com.example.ui.theme.FaultCrimson
import com.example.ui.theme.GroundEmerald
import com.example.ui.theme.SparkAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoltCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HarnessLibrarySheet(
  activeDocument: HarnessDocument,
  savedHarnesses: List<HarnessDocument>,
  onDismiss: () -> Unit,
  onNewBlank: () -> Unit,
  onSelectHarness: (HarnessDocument) -> Unit,
  onSaveCurrent: (name: String, description: String) -> Unit,
  onDeleteSaved: (String) -> Unit,
) {
  var showSaveDialog by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = BlueprintSurface,
    contentColor = TextPrimary,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "My Wiring Harnesses",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
          )
          Text(
            text = "Start fresh, save custom builds, or load a reference template",
            style = MaterialTheme.typography.bodyMedium,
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

      Spacer(Modifier.height(12.dp))

      LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (savedHarnesses.isNotEmpty()) {
          item {
            Text(
              text = "SAVED CUSTOM HARNESSES",
              style = MaterialTheme.typography.labelMedium,
              color = VoltCyan,
            )
          }
          items(savedHarnesses, key = { it.id }) { doc ->
            HarnessRowCard(
              doc = doc,
              isActive = doc.id == activeDocument.id,
              canDelete = true,
              onSelect = {
                onSelectHarness(doc)
                onDismiss()
              },
              onDelete = { onDeleteSaved(doc.id) },
            )
          }
        }

        item {
          Text(
            text = "REFERENCE TEMPLATES (OPTIONAL)",
            style = MaterialTheme.typography.labelMedium,
            color = SparkAmber,
            modifier = Modifier.padding(top = 6.dp),
          )
        }
        items(HarnessPresets.allPresets(), key = { it.id }) { doc ->
          HarnessRowCard(
            doc = doc,
            isActive = doc.id == activeDocument.id,
            canDelete = false,
            onSelect = {
              onSelectHarness(doc)
              onDismiss()
            },
            onDelete = {},
          )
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
}

@Composable
private fun HarnessRowCard(
  doc: HarnessDocument,
  isActive: Boolean,
  canDelete: Boolean,
  onSelect: () -> Unit,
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
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
      )
      Text(
        text = "${doc.components.size} parts • ${doc.wires.size} wires",
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary.copy(alpha = 0.8f),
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
