package com.geolinkpinpoint.location

import android.annotation.SuppressLint
import android.content.Context
import android.os.Looper
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LocationState(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val altitude: Double = 0.0,
    val accuracy: Float = 0f,
    val hasLocation: Boolean = false,
    val isAcquiringLocation: Boolean = false
)

class LocationHelper(context: Context) : DefaultLifecycleObserver {

    private companion object {
        private const val TAG = "LocationHelper"
    }

    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    private val _locationState = MutableStateFlow(LocationState())
    val locationState: StateFlow<LocationState> = _locationState.asStateFlow()

    private var updatesRequested = false
    private var boundLifecycle: Lifecycle? = null

    // Last accuracy mode requested by the UI layer. HIGH_ACCURACY requires
    // ACCESS_FINE_LOCATION; with a coarse-only ("Approximate") grant on Android 12+
    // it throws SecurityException, so the UI passes highAccuracy=false in that case
    // and we fall back to BALANCED_POWER_ACCURACY, which works with coarse.
    private var highAccuracy = true

    private fun buildLocationRequest(): LocationRequest = LocationRequest.Builder(
        if (highAccuracy) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY,
        1000L
    ).setMinUpdateIntervalMillis(500L).build()

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            // removeLocationUpdates is asynchronous: a result already dispatched to the main
            // looper can land after stopUpdates() wiped the state. Drop it so a frozen fix
            // is not resurrected as a live location. (updatesRequested stays true while
            // paused, so the onPause/onResume path is unaffected.)
            if (!updatesRequested) return
            result.lastLocation?.let { location ->
                _locationState.value = LocationState(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    altitude = location.altitude,
                    accuracy = location.accuracy,
                    hasLocation = true,
                    isAcquiringLocation = false
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startUpdates(highAccuracy: Boolean = true) {
        this.highAccuracy = highAccuracy
        updatesRequested = true
        try {
            fusedClient.requestLocationUpdates(
                buildLocationRequest(),
                locationCallback,
                Looper.getMainLooper()
            )
            if (!_locationState.value.hasLocation) {
                _locationState.value = _locationState.value.copy(isAcquiringLocation = true)
            }
        } catch (e: SecurityException) {
            updatesRequested = false
            _locationState.value = LocationState()
            Log.w(TAG, "Location permission revoked, cannot start updates", e)
        }
    }

    fun stopUpdates() {
        updatesRequested = false
        fusedClient.removeLocationUpdates(locationCallback)
        _locationState.value = LocationState()
    }

    fun bindToLifecycle(lifecycle: Lifecycle) {
        if (boundLifecycle === lifecycle) return
        boundLifecycle?.removeObserver(this)
        boundLifecycle = lifecycle
        lifecycle.addObserver(this)
    }

    @SuppressLint("MissingPermission")
    override fun onResume(owner: LifecycleOwner) {
        if (updatesRequested) {
            try {
                fusedClient.requestLocationUpdates(
                    buildLocationRequest(),
                    locationCallback,
                    Looper.getMainLooper()
                )
            } catch (e: SecurityException) {
                updatesRequested = false
                _locationState.value = LocationState()
                Log.w(TAG, "Location permission revoked, cannot resume updates", e)
            }
        }
    }

    override fun onPause(owner: LifecycleOwner) {
        if (updatesRequested) {
            fusedClient.removeLocationUpdates(locationCallback)
        }
    }
}
