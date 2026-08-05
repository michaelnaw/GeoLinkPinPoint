package com.geolinkpinpoint.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.geolinkpinpoint.R
import kotlinx.coroutines.launch

/**
 * Parses a single coordinate value, tolerating surrounding whitespace and a
 * comma decimal separator (offered by keyboards in comma-decimal locales).
 * A comma is never part of a valid single lat/lng value, so normalizing it
 * to a dot is unambiguous.
 */
internal fun parseCoordinate(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()

@Composable
fun CoordinateInput(
    label: String,
    onSubmit: (Double, Double) -> Unit,
    onUseCurrentLocation: (() -> Unit)?,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false
) {
    var latText by rememberSaveable { mutableStateOf("") }
    var lngText by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val outOfRangeMsg = stringResource(R.string.coordinates_out_of_range)
    val invalidNumberMsg = stringResource(R.string.coordinates_invalid_number)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = latText,
                onValueChange = { latText = it },
                label = { Text(stringResource(R.string.latitude)) },
                leadingIcon = {
                    IconButton(onClick = {
                        latText = if (latText.startsWith("-")) latText.removePrefix("-") else "-$latText"
                    }) {
                        Text(
                            text = stringResource(R.string.plus_minus),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = lngText,
                onValueChange = { lngText = it },
                label = { Text(stringResource(R.string.longitude)) },
                leadingIcon = {
                    IconButton(onClick = {
                        lngText = if (lngText.startsWith("-")) lngText.removePrefix("-") else "-$lngText"
                    }) {
                        Text(
                            text = stringResource(R.string.plus_minus),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val lat = parseCoordinate(latText)
                    val lng = parseCoordinate(lngText)
                    if (lat != null && lng != null) {
                        if (lat in -90.0..90.0 && lng in -180.0..180.0) {
                            onSubmit(lat, lng)
                            latText = ""
                            lngText = ""
                        } else {
                            scope.launch { snackbarHostState.showSnackbar(outOfRangeMsg) }
                        }
                    } else {
                        scope.launch { snackbarHostState.showSnackbar(invalidNumberMsg) }
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.set_point, label))
            }
            if (onUseCurrentLocation != null) {
                OutlinedButton(
                    onClick = onUseCurrentLocation,
                    enabled = !isLoading,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.acquiring_location))
                    } else {
                        Text(stringResource(R.string.use_current))
                    }
                }
            }
        }
    }
}
