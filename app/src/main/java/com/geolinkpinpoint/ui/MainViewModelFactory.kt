package com.geolinkpinpoint.ui

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import com.geolinkpinpoint.data.MeasurementRepository

class MainViewModelFactory(
    private val application: Application,
    private val repository: MeasurementRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            // ComponentActivity's default CreationExtras carry the SavedStateRegistry and
            // ViewModelStore owners, so the handle participates in saved-instance state
            // without any DI framework.
            return MainViewModel(application, repository, extras.createSavedStateHandle()) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
