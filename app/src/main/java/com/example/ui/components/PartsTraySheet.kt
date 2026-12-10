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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ComponentCategory
import com.example.model.ComponentPinCatalog
import com.example.model.ComponentType
import com.example.ui.theme.BlueprintBorder
import com.example.ui.theme.BlueprintSurface
import com.example.ui.theme.BlueprintSurfaceElevated
import com.example.ui.theme.SparkAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoltCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartsTraySheet(
  onDismiss: () -> Unit,
  onAddComponent: (ComponentType) -> Unit,
) {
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
      Text(
        text = "Carbureted Motorcycle Components",
        style = MaterialTheme.typography.titleLarge,
        color = TextPrimary,
      )
      Text(
        text = "Tap any part to drop it onto your schematic canvas",
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
      )
      Spacer(Modifier.height(12.dp))

      LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        ComponentCategory.entries.forEach { category ->
          val itemsInCat = ComponentType.entries.filter { it.category == category }
          item(key = "header_${category.name}") {
            Text(
              text = category.title.uppercase(),
              style = MaterialTheme.typography.labelMedium,
              color = SparkAmber,
              modifier = Modifier.padding(top = 4.dp),
            )
          }
          items(itemsInCat, key = { it.name }) { type ->
            val pins = ComponentPinCatalog.pinsFor(type)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(BlueprintSurfaceElevated)
                .border(1.dp, BlueprintBorder, RoundedCornerShape(12.dp))
                .clickable {
                  onAddComponent(type)
                  onDismiss()
                }
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("add_part_${type.name}"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = type.displayName,
                  style = MaterialTheme.typography.titleSmall,
                  color = TextPrimary,
                )
                Text(
                  text = "Pins: ${pins.joinToString(" • ") { it.label }}",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                )
              }
              Text(
                text = "+ ADD",
                style = MaterialTheme.typography.labelMedium,
                color = VoltCyan,
              )
            }
          }
        }
      }
    }
  }
}
