package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ComponentCategory
import com.example.model.ComponentPinCatalog
import com.example.model.ComponentType
import com.example.ui.theme.BlueprintBorder
import com.example.ui.theme.BlueprintSurface
import com.example.ui.theme.BlueprintSurfaceElevated
import com.example.ui.theme.BlueprintVoid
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
  var expandedCategories by remember {
    mutableStateOf(emptySet<ComponentCategory>())
  }
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val allExpanded = expandedCategories.size == ComponentCategory.entries.size

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = BlueprintSurface,
    contentColor = TextPrimary,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(0.76f)
        .padding(horizontal = 16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Carbureted Motorcycle Components",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
          )
          Text(
            text = "Tap a category to expand, then tap any part to add",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
        TextButton(
          onClick = {
            expandedCategories = if (allExpanded) emptySet() else ComponentCategory.entries.toSet()
          },
          modifier = Modifier.testTag("toggle_all_categories_button"),
        ) {
          Text(
            text = if (allExpanded) "Collapse All" else "Expand All",
            style = MaterialTheme.typography.labelMedium,
            color = VoltCyan,
          )
        }
      }
      Spacer(Modifier.height(10.dp))

      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(ComponentCategory.entries, key = { it.name }) { category ->
          val itemsInCat = remember(category) {
            ComponentType.entries.filter { it.category == category && it != ComponentType.SIGNAL_INDICATOR }
          }
          val isExpanded = category in expandedCategories

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(BlueprintVoid.copy(alpha = 0.55f))
              .border(
                width = 1.dp,
                color = if (isExpanded) SparkAmber.copy(alpha = 0.45f) else BlueprintBorder,
                shape = RoundedCornerShape(14.dp),
              )
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .clickable {
                  expandedCategories = if (isExpanded) {
                    expandedCategories - category
                  } else {
                    expandedCategories + category
                  }
                }
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("category_header_${category.name}"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = category.title.uppercase(),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = if (isExpanded) SparkAmber else TextPrimary,
                )
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "${itemsInCat.size} parts",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                )
                Icon(
                  imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                  contentDescription = if (isExpanded) "Collapse ${category.title}" else "Expand ${category.title}",
                  tint = if (isExpanded) SparkAmber else TextSecondary,
                  modifier = Modifier.size(22.dp),
                )
              }
            }

            AnimatedVisibility(
              visible = isExpanded,
              enter = expandVertically(),
              exit = shrinkVertically(),
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                itemsInCat.forEach { type ->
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
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    PartTrayPreviewIcon(
                      type = type,
                      modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(BlueprintVoid.copy(alpha = 0.75f))
                        .border(1.dp, BlueprintBorder, RoundedCornerShape(8.dp))
                        .padding(4.dp),
                    )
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
    }
  }
}
