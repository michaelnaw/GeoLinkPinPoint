package com.geolinkpinpoint.ui.screens

import android.Manifest
import android.hardware.GeomagneticField
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.geolinkpinpoint.R
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import com.geolinkpinpoint.sensor.trueHeading
import com.geolinkpinpoint.ui.MainViewModel
import com.geolinkpinpoint.ui.components.CompassView
import com.geolinkpinpoint.util.GeoCalculations
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun GpsCompassScreen(viewModel: MainViewModel, snackbarHostState: SnackbarHostState) {
    val locationState by viewModel.locationState.collectAsState()
    val compassState by viewModel.compassState.collectAsState()
    val measureState by viewModel.measureState.collectAsState()
    val scope = rememberCoroutineScope()
    var hasTimedOut by remember { mutableStateOf(false) }
    val permissionDeniedMsg = stringResource(R.string.location_permission_required)
    val context = LocalContext.current
    val configuration = LocalConfiguration.current

    // Keep the compass aware of the current display rotation so the azimuth is remapped
    // correctly in landscape and reverse orientations (F2). Keyed on the configuration:
    // rotation changes recreate the Activity (and this composition), re-running the effect.
    LaunchedEffect(configuration) {
        viewModel.compassHelper.displayRotation =
            ContextCompat.getDisplayOrDefault(context).rotation
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.any { it }) {
            viewModel.startLocationUpdates()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(permissionDeniedMsg)
            }
        }
    }

    DisposableEffect(Unit) {
        viewModel.startCompass()
        onDispose {
            viewModel.stopCompass()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopLocationUpdates()
        }
    }

    // 15-second timeout while acquiring
    LaunchedEffect(locationState.isAcquiringLocation) {
        if (locationState.isAcquiringLocation) {
            delay(15_000L)
            hasTimedOut = true
            viewModel.stopLocationUpdates()
        }
    }

    // Clear timeout if location arrives (race condition safety)
    LaunchedEffect(locationState.hasLocation) {
        if (locationState.hasLocation) {
            hasTimedOut = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Compass
        Text(
            text = stringResource(R.string.compass_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        val bearingToTarget = if (measureState.pointA != null && measureState.pointB != null) {
            measureState.bearingDegrees?.toFloat()
        } else null

        // Magnetic declination at the current fix, so the dial, needle, numeric heading and
        // the target dot (a true-north bearing) all share the true-north frame (F3).
        // Recomputed once per fix; without a fix we fall back to raw magnetic azimuth.
        val declination = remember(
            locationState.hasLocation,
            locationState.latitude,
            locationState.longitude,
            locationState.altitude
        ) {
            if (locationState.hasLocation) {
                GeomagneticField(
                    locationState.latitude.toFloat(),
                    locationState.longitude.toFloat(),
                    locationState.altitude.toFloat(),
                    System.currentTimeMillis()
                ).declination
            } else {
                0f
            }
        }
        val headingDegrees = trueHeading(compassState.azimuth, declination)

        CompassView(
            azimuth = headingDegrees,
            bearingToTarget = bearingToTarget
        )

        Text(
            text = "%.0f\u00B0 %s".format(
                Locale.US,
                headingDegrees.toDouble(),
                GeoCalculations.cardinalDirection(headingDegrees.toDouble())
            ),
            style = MaterialTheme.typography.titleMedium
        )

        if (!compassState.isAvailable) {
            Text(
                text = stringResource(R.string.compass_not_available),
                color = MaterialTheme.colorScheme.error
            )
        }

        if (compassState.needsCalibration) {
            Text(
                text = stringResource(R.string.compass_needs_calibration),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // GPS info
        Text(
            text = stringResource(R.string.gps_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        when {
            locationState.hasLocation -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.latitude_value).format(Locale.US, locationState.latitude))
                        Text(stringResource(R.string.longitude_value).format(Locale.US, locationState.longitude))
                        Text(stringResource(R.string.altitude_value).format(Locale.US, locationState.altitude))
                        Text(stringResource(R.string.accuracy_value).format(Locale.US, locationState.accuracy))
                    }
                }
            }
            hasTimedOut -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.gps_location_timeout),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Button(onClick = {
                            hasTimedOut = false
                            viewModel.startLocationUpdates()
                        }) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }
            locationState.isAcquiringLocation -> {
                CircularProgressIndicator(modifier = Modifier.size(48.dp))
                Text(
                    text = stringResource(R.string.acquiring_location),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            else -> {
                Button(
                    onClick = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                ) {
                    Text(stringResource(R.string.enable_location))
                }
                Text(
                    text = stringResource(R.string.enable_location_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
