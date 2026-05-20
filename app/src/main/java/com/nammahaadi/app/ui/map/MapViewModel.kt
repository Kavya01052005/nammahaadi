package com.nammahaadi.app.ui.map

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.auth.FirebaseAuth
import com.nammahaadi.app.data.model.LatLngPoint
import com.nammahaadi.app.data.model.Path
import com.nammahaadi.app.data.model.PathStatus
import com.nammahaadi.app.data.repository.PathRepository
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.util.UUID

class MapViewModel : ViewModel() {

    private val repository = PathRepository()
    private val auth = FirebaseAuth.getInstance()

    private val _paths = MutableLiveData<List<Path>>()
    val paths: LiveData<List<Path>> = _paths

    private val _tracingPoints = MutableLiveData<List<LatLng>>(emptyList())
    val tracingPoints: LiveData<List<LatLng>> = _tracingPoints

    private val _isTracing = MutableLiveData(false)
    val isTracing: LiveData<Boolean> = _isTracing

    private val _snackbarMessage = MutableLiveData<String?>()
    val snackbarMessage: LiveData<String?> = _snackbarMessage

    private val _isSaving = MutableLiveData(false)
    val isSaving: LiveData<Boolean> = _isSaving

    init {
        loadPaths()
    }

    private fun loadPaths() {
        repository.observePaths()
            .onEach { _paths.value = it }
            .catch { 
                if (it.message?.contains("PERMISSION_DENIED") == true) {
                    _snackbarMessage.value = "Firebase project not set up. Please replace google-services.json."
                } else {
                    _snackbarMessage.value = "Error loading paths: ${it.message}"
                }
            }
            .launchIn(viewModelScope)
    }

    fun startTracing() {
        _tracingPoints.value = emptyList()
        _isTracing.value = true
        _snackbarMessage.value = "Tap on the map to trace a path. Tap 'Stop Tracing' when done."
    }

    fun addTracingPoint(latLng: LatLng) {
        if (_isTracing.value == true) {
            val current = _tracingPoints.value?.toMutableList() ?: mutableListOf()
            current.add(latLng)
            _tracingPoints.value = current
        }
    }

    fun stopTracingAndSave(pathName: String) {
        val points = _tracingPoints.value
        if (points.isNullOrEmpty() || points.size < 2) {
            _snackbarMessage.value = "Please trace at least 2 points on the map."
            return
        }
        _isTracing.value = false
        val currentUser = auth.currentUser ?: run {
            _snackbarMessage.value = "Please login to save a path."
            return
        }

        val path = Path(
            id = UUID.randomUUID().toString(),
            name = pathName.ifBlank { "Shortcut ${System.currentTimeMillis()}" },
            points = points.map { LatLngPoint(it.latitude, it.longitude) },
            status = PathStatus.DRY,
            reportedBy = currentUser.displayName ?: "Anonymous",
            reportedByUid = currentUser.uid,
            updatedAt = System.currentTimeMillis()
        )

        viewModelScope.launch {
            _isSaving.value = true
            repository.savePath(path).fold(
                onSuccess = {
                    repository.incrementUserScore(currentUser.uid, currentUser.displayName ?: "", isNewPath = true)
                    _snackbarMessage.value = "Path saved successfully! +10 points"
                    _tracingPoints.value = emptyList()
                },
                onFailure = {
                    _snackbarMessage.value = "Failed to save path: ${it.message}"
                }
            )
            _isSaving.value = false
        }
    }

    fun cancelTracing() {
        _isTracing.value = false
        _tracingPoints.value = emptyList()
    }

    fun updatePathStatus(path: Path, newStatus: PathStatus) {
        val currentUser = auth.currentUser ?: run {
            _snackbarMessage.value = "Please login to update path status."
            return
        }
        viewModelScope.launch {
            repository.updatePathStatus(path.id, newStatus, currentUser.uid).fold(
                onSuccess = {
                    _snackbarMessage.value = "Status updated to ${newStatus.name}! +5 points"
                },
                onFailure = {
                    _snackbarMessage.value = "Failed to update: ${it.message}"
                }
            )
        }
    }

    fun clearSnackbar() { _snackbarMessage.value = null }

    fun isUserLoggedIn() = true // BYPASS FOR TESTING: Always return true
    fun getCurrentUserId() = auth.currentUser?.uid ?: "test_user_id"
}
