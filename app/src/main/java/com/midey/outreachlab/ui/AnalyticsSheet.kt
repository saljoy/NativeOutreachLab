package com.midey.outreachlab.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.midey.outreachlab.utils.ColumnAnalysisResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsSheet(
    result: ColumnAnalysisResult,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Text(
                "Analytics: ${result.header}",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                "Analyzed ${result.totalRows} total rows",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Divider(modifier = Modifier.padding(vertical = 12.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (result.topDomains.isNotEmpty()) {
                    item {
                        Text("Top Email Domains", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                    }
                    items(result.topDomains) { stat ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(stat.domain, style = MaterialTheme.typography.bodyMedium)
                            Text("${stat.count} leads", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                if (result.categories.isNotEmpty() && result.topDomains.isEmpty()) {
                    item {
                        Text("Value Breakdown", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                    }
                    items(result.categories) { cat ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(cat.category, style = MaterialTheme.typography.bodyMedium)
                            Text("${cat.count} occurrences", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                result.numericStats?.let { num ->
                    item {
                        Spacer(Modifier.height(8.dp))
                        Text("Numeric Distribution", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text("Min: ${num.min}  |  Max: ${num.max}  |  Median: ${num.median}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Button(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text("Close")
            }
        }
    }
}
