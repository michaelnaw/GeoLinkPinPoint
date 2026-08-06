package com.geolinkpinpoint.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.geolinkpinpoint.R
import com.geolinkpinpoint.data.MeasurementEntity
import com.geolinkpinpoint.ui.MainViewModel
import com.geolinkpinpoint.util.GeoCalculations
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    viewModel: MainViewModel,
    snackbarHostState: SnackbarHostState,
    onLoadMeasurement: () -> Unit
) {
    val measurements by viewModel.measurements.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val measurementDeletedMsg = stringResource(R.string.measurement_deleted)
    val undoLabel = stringResource(R.string.action_undo)

    if (measurements.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.no_measurements_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.no_measurements_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = measurements,
                key = { it.id }
            ) { measurement ->
                MeasurementItem(
                    measurement = measurement,
                    onTap = {
                        viewModel.loadFromHistory(measurement)
                        onLoadMeasurement()
                    },
                    onDelete = {
                        viewModel.deleteFromHistory(measurement)
                        // Each launch captures its own measurement; SnackbarHostState
                        // queues messages, so rapid deletes each get their own Undo
                        // window and neither item is lost.
                        scope.launch {
                            val result = snackbarHostState.showSnackbar(
                                message = measurementDeletedMsg,
                                actionLabel = undoLabel,
                                duration = SnackbarDuration.Long
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.restoreToHistory(measurement)
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun MeasurementItem(
    measurement: MeasurementEntity,
    onTap: () -> Unit,
    onDelete: () -> Unit
) {
    val deleteLabel = stringResource(R.string.action_delete)
    val currentOnDelete by rememberUpdatedState(onDelete)
    val density = LocalDensity.current
    val positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold
    // Deliberately plain remember (NOT rememberSwipeToDismissBoxState, which is backed
    // by rememberSaveable): LazyColumn preserves saveable state per item key, so after
    // delete + snackbar Undo the re-inserted row would be restored in its dismissed
    // (invisible) state. A fresh non-saveable state per id renders the row again.
    val dismissState = remember(measurement.id) {
        SwipeToDismissBoxState(
            initialValue = SwipeToDismissBoxValue.Settled,
            density = density,
            confirmValueChange = { value ->
                if (value == SwipeToDismissBoxValue.EndToStart) {
                    currentOnDelete()
                    true
                } else {
                    false
                }
            },
            positionalThreshold = positionalThreshold
        )
    }

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val color by animateColorAsState(
                targetValue = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                    MaterialTheme.colorScheme.error
                } else {
                    Color.Transparent
                },
                label = "dismiss_bg"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(color)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.onError
                )
            }
        },
        enableDismissFromStartToEnd = false
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onTap)
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(deleteLabel) {
                            onDelete()
                            true
                        }
                    )
                },
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                val title = measurement.tag ?: stringResource(R.string.measurement_default_name, measurement.id)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (measurement.tag != null) FontWeight.Bold else FontWeight.Normal,
                    color = if (measurement.tag != null)
                        MaterialTheme.colorScheme.onSurface
                    else
                        MaterialTheme.colorScheme.onSurfaceVariant
                )
                val labelA = measurement.pointALabel ?: "%.4f, %.4f".format(
                    Locale.US, measurement.pointALatitude, measurement.pointALongitude
                )
                val labelB = measurement.pointBLabel ?: "%.4f, %.4f".format(
                    Locale.US, measurement.pointBLatitude, measurement.pointBLongitude
                )
                Text(
                    text = "$labelA  \u2192  $labelB",
                    // Force LTR so the A\u2192B order and arrow direction stay correct on RTL
                    // (e.g. Hebrew) locales; Hebrew label runs still render RTL internally
                    style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "%s | %.1f\u00B0 %s".format(
                        Locale.US,
                        GeoCalculations.formatDistance(measurement.distanceMeters),
                        measurement.bearingDegrees,
                        GeoCalculations.cardinalDirection(measurement.bearingDegrees)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                // LocalLocale (not Locale.getDefault()) so the date re-formats if the
                // user changes locale (new Compose ui lint check: NonObservableLocale)
                val dateFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", LocalLocale.current.platformLocale)
                Text(
                    text = dateFormat.format(Date(measurement.timestamp)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
