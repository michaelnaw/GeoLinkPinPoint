package com.geolinkpinpoint.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.SnackbarHostState
import com.geolinkpinpoint.R
import com.geolinkpinpoint.ui.MainViewModel
import com.geolinkpinpoint.ui.components.CoordinateInput
import com.geolinkpinpoint.ui.components.PointCard
import com.geolinkpinpoint.util.GeoCalculations
import com.geolinkpinpoint.util.GeoPoint
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun MeasureScreen(viewModel: MainViewModel, snackbarHostState: SnackbarHostState) {
    val state by viewModel.measureState.collectAsState()
    val locationState by viewModel.locationState.collectAsState()
    var showManualInput by rememberSaveable { mutableStateOf(false) }
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    var tagText by rememberSaveable { mutableStateOf("") }
    var pendingLocationTarget by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val currentLocationLabel = stringResource(R.string.current_location)
    val permissionDeniedMsg = stringResource(R.string.location_permission_required)
    val approximateOnlyMsg = stringResource(R.string.location_approximate_only)
    val locationTimeoutMsg = stringResource(R.string.location_timeout)

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        when {
            // HIGH_ACCURACY requires FINE; with an "Approximate location" grant
            // (coarse only, Android 12+) fall back to balanced accuracy so updates
            // actually start instead of dying in a silent SecurityException (F4).
            fineGranted -> viewModel.startLocationUpdates(highAccuracy = true)
            coarseGranted -> {
                viewModel.startLocationUpdates(highAccuracy = false)
                scope.launch {
                    snackbarHostState.showSnackbar(approximateOnlyMsg)
                }
            }
            else -> {
                pendingLocationTarget = null
                scope.launch {
                    snackbarHostState.showSnackbar(permissionDeniedMsg)
                }
            }
        }
    }

    LaunchedEffect(locationState.hasLocation, pendingLocationTarget) {
        if (locationState.hasLocation && pendingLocationTarget != null) {
            val point = GeoPoint(locationState.latitude, locationState.longitude, currentLocationLabel)
            when (pendingLocationTarget) {
                "A" -> viewModel.setPointA(point)
                "B" -> viewModel.setPointB(point)
            }
            pendingLocationTarget = null
            viewModel.stopLocationUpdates()
        }
    }

    LaunchedEffect(pendingLocationTarget) {
        if (pendingLocationTarget != null) {
            delay(15_000L)
            pendingLocationTarget = null
            viewModel.stopLocationUpdates()
            scope.launch { snackbarHostState.showSnackbar(locationTimeoutMsg) }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopLocationUpdates()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PointCard(label = stringResource(R.string.point_label_a), point = state.pointA)
        PointCard(label = stringResource(R.string.point_label_b), point = state.pointB)

        // Instruction card for first-time users
        if (state.pointA == null && state.pointB == null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Text(
                    text = stringResource(R.string.instruction_share_location),
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        // Result card
        if (state.distanceMeters != null && state.bearingDegrees != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.result_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.distance_value, GeoCalculations.formatDistance(state.distanceMeters!!)),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = stringResource(R.string.bearing_value).format(
                            Locale.US,
                            state.bearingDegrees!!,
                            GeoCalculations.cardinalDirection(state.bearingDegrees!!)
                        ),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }

        // Action buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.pointA != null && state.pointB != null) {
                OutlinedButton(
                    onClick = { viewModel.swapPoints() },
                    modifier = Modifier.weight(1f)
                ) {
                    // Null description: the adjacent Text names the button in the merged node.
                    Icon(Icons.Default.SwapVert, contentDescription = null)
                    Text(" ${stringResource(R.string.action_swap)}")
                }
            }
            if (state.distanceMeters != null) {
                Button(
                    onClick = { showSaveDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    // Null description: the adjacent Text names the button in the merged node.
                    Icon(Icons.Default.Save, contentDescription = null)
                    Text(" ${stringResource(R.string.action_save)}")
                }
            }
        }

        // Manual input expandable
        TextButton(onClick = { showManualInput = !showManualInput }) {
            // Null description: the adjacent Text names the button in the merged node.
            Icon(
                if (showManualInput) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null
            )
            Text(" ${stringResource(R.string.manual_input)}")
        }

        AnimatedVisibility(visible = showManualInput) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CoordinateInput(
                    label = stringResource(R.string.point_a),
                    onSubmit = { lat, lng -> viewModel.setPointA(GeoPoint(lat, lng)) },
                    onUseCurrentLocation = {
                        if (locationState.hasLocation) {
                            viewModel.setPointA(GeoPoint(locationState.latitude, locationState.longitude, currentLocationLabel))
                        } else {
                            pendingLocationTarget = "A"
                            permissionLauncher.launch(arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            ))
                        }
                    },
                    snackbarHostState = snackbarHostState,
                    isLoading = pendingLocationTarget == "A"
                )
                CoordinateInput(
                    label = stringResource(R.string.point_b),
                    onSubmit = { lat, lng -> viewModel.setPointB(GeoPoint(lat, lng)) },
                    onUseCurrentLocation = {
                        if (locationState.hasLocation) {
                            viewModel.setPointB(GeoPoint(locationState.latitude, locationState.longitude, currentLocationLabel))
                        } else {
                            pendingLocationTarget = "B"
                            permissionLauncher.launch(arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            ))
                        }
                    },
                    snackbarHostState = snackbarHostState,
                    isLoading = pendingLocationTarget == "B"
                )
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = {
                showSaveDialog = false
                tagText = ""
            },
            title = { Text(stringResource(R.string.save_measurement_title)) },
            text = {
                OutlinedTextField(
                    value = tagText,
                    onValueChange = { tagText = it },
                    label = { Text(stringResource(R.string.name_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveToHistory(tagText.ifBlank { null })
                    showSaveDialog = false
                    tagText = ""
                }) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSaveDialog = false
                    tagText = ""
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
