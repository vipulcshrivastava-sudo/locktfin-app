package com.vipul.locktfin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vipul.locktfin.data.AppCategory
import com.vipul.locktfin.data.AppUsageSummary
import com.vipul.locktfin.ui.PermissionHealth

@Composable
fun AnalyticsScreen(
    summaries: List<AppUsageSummary>,
    permissions: PermissionHealth,
    onRequestUsageAccess: () -> Unit,
    onRefresh: () -> Unit,
    onChangeCategory: (String, AppCategory) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val totalMillis = summaries.sumOf { it.foregroundMillis }
    val productiveMillis = summaries.filter { it.category == AppCategory.PRODUCTIVE }.sumOf { it.foregroundMillis }
    val distractingMillis = summaries.filter { it.category == AppCategory.DISTRACTING }.sumOf { it.foregroundMillis }
    val totalOpens = summaries.sumOf { it.openCount }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!permissions.usageStatsEnabled) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceVariant,
                    border = BorderStroke(1.dp, colors.tertiary)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Usage Access Permission Needed",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.tertiary
                        )
                        Text(
                            text = "Grant PACKAGE_USAGE_STATS access so Locktfin can read today's screen time, productive vs. distracting breakdown, and app open counts.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        Button(
                            onClick = onRequestUsageAccess,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.tertiary)
                        ) {
                            Text("Grant Usage Access")
                        }
                    }
                }
            }
        } else {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceVariant,
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Today's Total Screen Time", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                                Text(
                                    text = formatDuration(totalMillis),
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("App Opens", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                                Text(
                                    text = "$totalOpens",
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        val denom = (productiveMillis + distractingMillis).coerceAtLeast(1L).toFloat()
                        val prodFrac = (productiveMillis / denom).coerceIn(0f, 1f)
                        val distFrac = (distractingMillis / denom).coerceIn(0f, 1f)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.outline)
                        ) {
                            if (prodFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .weight(prodFrac.coerceAtLeast(0.01f))
                                        .fillMaxHeight()
                                        .background(colors.primary)
                                )
                            }
                            if (distFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .weight(distFrac.coerceAtLeast(0.01f))
                                        .fillMaxHeight()
                                        .background(colors.error)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Productive: ${formatDuration(productiveMillis)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary
                            )
                            Text(
                                text = "Distracting: ${formatDuration(distractingMillis)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.error
                            )
                        }

                        OutlinedButton(
                            onClick = onRefresh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Refresh UsageStats")
                        }
                    }
                }
            }

            items(summaries, key = { it.packageName }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.appName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${item.openCount} opens today",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            Text(
                                text = formatDuration(item.foregroundMillis),
                                style = MaterialTheme.typography.titleMedium,
                                color = when (item.category) {
                                    AppCategory.PRODUCTIVE -> colors.primary
                                    AppCategory.DISTRACTING -> colors.error
                                    AppCategory.NEUTRAL -> colors.onSurfaceVariant
                                }
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = item.category == cat,
                                    onClick = { onChangeCategory(item.packageName, cat) },
                                    label = { Text(cat.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.primaryContainer,
                                        selectedLabelColor = colors.primary
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDuration(millis: Long): String {
    val totalMinutes = (millis / 60_000L).toInt()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
