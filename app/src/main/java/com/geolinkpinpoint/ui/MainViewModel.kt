package com.geolinkpinpoint.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.geolinkpinpoint.data.MeasurementEntity
import com.geolinkpinpoint.data.MeasurementRepository
import com.geolinkpinpoint.location.LocationHelper
import com.geolinkpinpoint.location.LocationState
import com.geolinkpinpoint.sensor.CompassHelper
import com.geolinkpinpoint.sensor.CompassState
import com.geolinkpinpoint.util.CsvUtils
import com.geolinkpinpoint.util.GeoCalculations
import com.geolinkpinpoint.util.GeoPoint
import com.geolinkpinpoint.util.GeoPointStateCodec
import com.geolinkpinpoint.util.GeoUriParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

data class MeasureState(
    val pointA: GeoPoint? = null,
    val pointB: GeoPoint? = null,
    val distanceMeters: Double? = null,
    val bearingDegrees: Double? = null
)

class MainViewModel(
    application: Application,
    private val repository: MeasurementRepository,
    private val savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private companion object {
        const val KEY_POINT_A = "pointA"
        const val KEY_POINT_B = "pointB"
    }

    val locationHelper = LocationHelper(application)
    val compassHelper = CompassHelper(application)

    // Restore points captured before a process death (e.g. between the two WhatsApp
    // shares of the primary flow) and recompute distance/bearing from them.
    private val _measureState = MutableStateFlow(
        recalculate(
            MeasureState(
                pointA = GeoPointStateCodec.decode(savedStateHandle[KEY_POINT_A]),
                pointB = GeoPointStateCodec.decode(savedStateHandle[KEY_POINT_B])
            )
        )
    )
    val measureState: StateFlow<MeasureState> = _measureState.asStateFlow()

    val locationState: StateFlow<LocationState> = locationHelper.locationState
    val compassState: StateFlow<CompassState> = compassHelper.compassState

    val measurements = repository.getAllMeasurements()

    // One-shot UI event: a shared geo: URI carried a place query but no usable
    // coordinates (e.g. geo:0,0?q=Some+Place). AppNavigation shows a snackbar and
    // calls [consumeGeoShareNoCoordinates] to reset it.
    private val _geoShareNoCoordinates = MutableStateFlow(false)
    val geoShareNoCoordinates: StateFlow<Boolean> = _geoShareNoCoordinates.asStateFlow()

    fun handleGeoUri(uri: String) {
        val point = GeoUriParser.parse(uri)
        if (point == null) {
            if (GeoUriParser.isPlaceQueryWithoutCoordinates(uri)) {
                _geoShareNoCoordinates.value = true
            }
            return
        }
        val current = _measureState.value
        if (current.pointA == null) {
            setPointA(point)
        } else {
            setPointB(point)
        }
    }

    fun consumeGeoShareNoCoordinates() {
        _geoShareNoCoordinates.value = false
    }

    fun setPointA(point: GeoPoint) {
        val current = _measureState.value.copy(pointA = point)
        updateMeasureState(recalculate(current))
    }

    fun setPointB(point: GeoPoint) {
        val current = _measureState.value.copy(pointB = point)
        updateMeasureState(recalculate(current))
    }

    fun clearPoints() {
        updateMeasureState(MeasureState())
    }

    fun swapPoints() {
        val current = _measureState.value
        val swapped = current.copy(pointA = current.pointB, pointB = current.pointA)
        updateMeasureState(recalculate(swapped))
    }

    fun saveToHistory(tag: String? = null) {
        val state = _measureState.value
        val a = state.pointA ?: return
        val b = state.pointB ?: return
        val dist = state.distanceMeters ?: return
        val bearing = state.bearingDegrees ?: return

        viewModelScope.launch {
            repository.insert(
                MeasurementEntity(
                    pointALatitude = a.latitude,
                    pointALongitude = a.longitude,
                    pointALabel = a.label,
                    pointBLatitude = b.latitude,
                    pointBLongitude = b.longitude,
                    pointBLabel = b.label,
                    distanceMeters = dist,
                    bearingDegrees = bearing,
                    tag = tag
                )
            )
        }
    }

    fun loadFromHistory(measurement: MeasurementEntity) {
        val pointA = GeoPoint(measurement.pointALatitude, measurement.pointALongitude, measurement.pointALabel)
        val pointB = GeoPoint(measurement.pointBLatitude, measurement.pointBLongitude, measurement.pointBLabel)
        updateMeasureState(
            MeasureState(
                pointA = pointA,
                pointB = pointB,
                distanceMeters = measurement.distanceMeters,
                bearingDegrees = measurement.bearingDegrees
            )
        )
    }

    fun deleteFromHistory(measurement: MeasurementEntity) {
        viewModelScope.launch {
            repository.delete(measurement)
        }
    }

    /**
     * Re-inserts a measurement that was just deleted (snackbar Undo). The entity keeps
     * its original primary key, which is free again after the delete, so the row comes
     * back exactly as it was.
     */
    fun restoreToHistory(measurement: MeasurementEntity) {
        viewModelScope.launch {
            repository.insert(measurement)
        }
    }

    fun startLocationUpdates(highAccuracy: Boolean = true) {
        locationHelper.startUpdates(highAccuracy)
    }

    fun stopLocationUpdates() {
        locationHelper.stopUpdates()
    }

    fun startCompass() {
        compassHelper.start()
    }

    fun stopCompass() {
        compassHelper.stop()
    }

    suspend fun exportMeasurementsCsv(): Uri? = withContext(Dispatchers.IO) {
        try {
            val items = repository.getAllMeasurementsOnce()
            if (items.isEmpty()) return@withContext null

            val app = getApplication<Application>()
            val exportDir = File(app.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, "measurements.csv")
            // Write to a temp file, then atomically rename over the final path so a
            // previously shared FileProvider URI never observes a partially written file.
            val tmp = File(exportDir, "measurements.csv.tmp")
            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

            tmp.bufferedWriter().use { writer ->
                writer.write("\uFEFF")  // UTF-8 BOM for Excel compatibility
                writer.write("Tag,PointA_Lat,PointA_Lng,PointA_Label,PointB_Lat,PointB_Lng,PointB_Label,Distance_m,Bearing_deg,Timestamp")
                writer.newLine()
                for (m in items) {
                    val fields = listOf(
                        CsvUtils.escapeCsv(m.tag ?: ""),
                        m.pointALatitude.toString(),
                        m.pointALongitude.toString(),
                        CsvUtils.escapeCsv(m.pointALabel ?: ""),
                        m.pointBLatitude.toString(),
                        m.pointBLongitude.toString(),
                        CsvUtils.escapeCsv(m.pointBLabel ?: ""),
                        String.format(Locale.US, "%.2f", m.distanceMeters),
                        String.format(Locale.US, "%.2f", m.bearingDegrees),
                        dateFormat.format(Date(m.timestamp))
                    )
                    writer.write(fields.joinToString(","))
                    writer.newLine()
                }
            }

            if (!tmp.renameTo(file)) {
                Log.e("MainViewModel", "CSV export failed: could not rename temp file")
                return@withContext null
            }

            FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("MainViewModel", "CSV export failed", e)
            null
        }
    }

    /**
     * Single write path for [MeasureState]: updates the flow and mirrors the points into
     * [savedStateHandle] so they survive process death (F16).
     */
    private fun updateMeasureState(state: MeasureState) {
        _measureState.value = state
        savedStateHandle[KEY_POINT_A] = GeoPointStateCodec.encode(state.pointA)
        savedStateHandle[KEY_POINT_B] = GeoPointStateCodec.encode(state.pointB)
    }

    private fun recalculate(state: MeasureState): MeasureState {
        val a = state.pointA
        val b = state.pointB
        if (a == null || b == null) {
            return state.copy(distanceMeters = null, bearingDegrees = null)
        }
        val distance = GeoCalculations.haversineDistance(a.latitude, a.longitude, b.latitude, b.longitude)
        val bearing = GeoCalculations.forwardBearing(a.latitude, a.longitude, b.latitude, b.longitude)
        return state.copy(distanceMeters = distance, bearingDegrees = bearing)
    }
}
