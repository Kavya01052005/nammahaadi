package com.nammahaadi.app.ui.map

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.Dot
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PatternItem
import com.google.android.gms.maps.model.Polyline
import com.google.android.gms.maps.model.PolylineOptions
import com.google.android.material.snackbar.Snackbar
import com.nammahaadi.app.R
import com.nammahaadi.app.data.model.Path
import com.nammahaadi.app.data.model.PathStatus
import com.nammahaadi.app.databinding.FragmentMapBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MapFragment : Fragment(), OnMapReadyCallback {

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MapViewModel by viewModels()
    private lateinit var googleMap: GoogleMap
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private val drawnPolylines = mutableMapOf<String, Polyline>()
    private var tracingPolyline: Polyline? = null

    // Default center: Karnataka, India
    private val defaultLocation = LatLng(15.3173, 75.7139)

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            enableMyLocation()
        } else {
            showSnackbar("Location permission denied. Path tracing requires location access.")
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity())

        val mapFragment = childFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        checkMapsApiKey()
        setupButtons()
        observeViewModel()
    }

    private fun checkMapsApiKey() {
        val ai = requireContext().packageManager.getApplicationInfo(requireContext().packageName, PackageManager.GET_META_DATA)
        val bundle = ai.metaData
        val apiKey = bundle.getString("com.google.android.geo.API_KEY")
        if (apiKey == null || apiKey == "YOUR_GOOGLE_MAPS_API_KEY_HERE" || apiKey.isEmpty()) {
            AlertDialog.Builder(requireContext())
                .setTitle("⚠️ Maps API Key Missing")
                .setMessage("The map is blank because you haven't added your Google Maps API Key yet.\n\n" +
                        "1. Get a key from Google Cloud Console\n" +
                        "2. Replace 'YOUR_GOOGLE_MAPS_API_KEY_HERE' in app/build.gradle\n" +
                        "3. Sync and Rebuild.")
                .setPositiveButton("OK", null)
                .show()
        }
    }

    private fun setupButtons() {
        binding.btnTrace.setOnClickListener {
            if (!viewModel.isUserLoggedIn()) {
                showSnackbar("Please login to trace a path")
                return@setOnClickListener
            }
            checkLocationPermissionAndStart()
        }

        binding.btnStopTrace.setOnClickListener {
            showSavePathDialog()
        }

        binding.btnCancelTrace.setOnClickListener {
            viewModel.cancelTracing()
        }

        binding.btnMockPoint.setOnClickListener {
            val lastPoint = viewModel.tracingPoints.value?.lastOrNull()
            val newPoint = if (lastPoint != null) {
                LatLng(lastPoint.latitude + 0.001, lastPoint.longitude + 0.001)
            } else {
                defaultLocation
            }
            viewModel.addTracingPoint(newPoint)
            if (::googleMap.isInitialized) {
                googleMap.addMarker(
                    MarkerOptions()
                        .position(newPoint)
                        .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_CYAN))
                        .title("Mock Point")
                )
            }
        }
    }

    private fun checkLocationPermissionAndStart() {
        val fine = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine == PackageManager.PERMISSION_GRANTED && coarse == PackageManager.PERMISSION_GRANTED) {
            viewModel.startTracing()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    private fun observeViewModel() {
        viewModel.paths.observe(viewLifecycleOwner) { paths ->
            updateMapPolylines(paths)
        }

        viewModel.tracingPoints.observe(viewLifecycleOwner) { points ->
            updateTracingPolyline(points)
        }

        viewModel.isTracing.observe(viewLifecycleOwner) { isTracing ->
            binding.btnTrace.visibility = if (isTracing) View.GONE else View.VISIBLE
            binding.btnStopTrace.visibility = if (isTracing) View.VISIBLE else View.GONE
            binding.btnCancelTrace.visibility = if (isTracing) View.VISIBLE else View.GONE
            binding.btnMockPoint.visibility = if (isTracing) View.VISIBLE else View.GONE
            binding.tvTracingHint.visibility = if (isTracing) View.VISIBLE else View.GONE
        }

        viewModel.snackbarMessage.observe(viewLifecycleOwner) { msg ->
            msg?.let {
                showSnackbar(it)
                viewModel.clearSnackbar()
            }
        }

        viewModel.isSaving.observe(viewLifecycleOwner) { saving ->
            binding.progressBar.visibility = if (saving) View.VISIBLE else View.GONE
        }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        googleMap.uiSettings.apply {
            isZoomControlsEnabled = true
            isCompassEnabled = true
            isMyLocationButtonEnabled = true
        }

        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultLocation, 10f))

        // Handle tap to add tracing points
        googleMap.setOnMapClickListener { latLng ->
            if (viewModel.isTracing.value == true) {
                viewModel.addTracingPoint(latLng)
                googleMap.addMarker(
                    MarkerOptions()
                        .position(latLng)
                        .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_CYAN))
                        .title("Point ${(viewModel.tracingPoints.value?.size ?: 0)}")
                )
            }
        }

        // Tap on existing polyline to show status options
        googleMap.setOnPolylineClickListener { polyline ->
            val pathId = polyline.tag as? String ?: return@setOnPolylineClickListener
            val path = viewModel.paths.value?.find { it.id == pathId } ?: return@setOnPolylineClickListener
            showPathStatusDialog(path)
        }

        checkLocationPermission()
    }

    private fun checkLocationPermission() {
        val fine = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
        if (fine == PackageManager.PERMISSION_GRANTED) {
            enableMyLocation()
        }
    }

    private fun enableMyLocation() {
        try {
            googleMap.isMyLocationEnabled = true
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                location?.let {
                    googleMap.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(LatLng(it.latitude, it.longitude), 14f)
                    )
                }
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    private fun updateMapPolylines(paths: List<Path>) {
        if (!::googleMap.isInitialized) return
        // Remove old ones
        val currentIds = paths.map { it.id }.toSet()
        val toRemove = drawnPolylines.keys.filter { it !in currentIds }
        toRemove.forEach { id ->
            drawnPolylines[id]?.remove()
            drawnPolylines.remove(id)
        }

        paths.forEach { path ->
            if (path.points.size < 2) return@forEach
            val latLngs = path.points.map { LatLng(it.latitude, it.longitude) }
            val existing = drawnPolylines[path.id]

            if (existing != null) {
                // Update color if status changed
                existing.color = getStatusColor(path.status)
                existing.pattern = getStatusPattern(path.status)
            } else {
                val polylineOptions = PolylineOptions()
                    .addAll(latLngs)
                    .color(getStatusColor(path.status))
                    .width(12f)
                    .jointType(JointType.ROUND)
                    .pattern(getStatusPattern(path.status))
                    .clickable(true)

                val polyline = googleMap.addPolyline(polylineOptions)
                polyline.tag = path.id
                drawnPolylines[path.id] = polyline
            }
        }
    }

    private fun updateTracingPolyline(points: List<LatLng>) {
        if (!::googleMap.isInitialized) return
        tracingPolyline?.remove()
        if (points.size >= 2) {
            tracingPolyline = googleMap.addPolyline(
                PolylineOptions()
                    .addAll(points)
                    .color(Color.BLUE)
                    .width(10f)
                    .pattern(listOf(Dot(), Gap(10f)))
            )
        }
    }

    private fun showSavePathDialog() {
        val editText = EditText(requireContext()).apply {
            hint = "Enter path name (e.g. 'Rice Field Shortcut')"
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Save Path")
            .setMessage("Name this shortcut path:")
            .setView(editText)
            .setPositiveButton("Save") { _, _ ->
                viewModel.stopTracingAndSave(editText.text.toString())
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showPathStatusDialog(path: Path) {
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        val lastUpdated = sdf.format(Date(path.updatedAt))

        val statusLabels = arrayOf("✅ DRY – Safe to use", "🟡 MUDDY – Caution needed", "🔴 FLOODED – Do not use!")
        val statuses = arrayOf(PathStatus.DRY, PathStatus.MUDDY, PathStatus.FLOODED)
        val currentIndex = statuses.indexOf(path.status)

        AlertDialog.Builder(requireContext())
            .setTitle(path.name)
            .setMessage("Reported by: ${path.reportedBy}\nLast updated: $lastUpdated\nCurrent: ${path.status.name}")
            .setSingleChoiceItems(statusLabels, currentIndex) { dialog, which ->
                if (statuses[which] != path.status) {
                    viewModel.updatePathStatus(path, statuses[which])
                }
                dialog.dismiss()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun getStatusColor(status: PathStatus): Int = when (status) {
        PathStatus.DRY -> Color.parseColor("#4CAF50")      // Green
        PathStatus.MUDDY -> Color.parseColor("#FFC107")    // Amber
        PathStatus.FLOODED -> Color.parseColor("#F44336")  // Red
    }

    private fun getStatusPattern(status: PathStatus): List<PatternItem>? = when (status) {
        PathStatus.DRY -> null
        PathStatus.MUDDY -> listOf(Gap(10f), Dot(), Gap(10f))
        PathStatus.FLOODED -> listOf(Dot(), Gap(5f), Dot(), Gap(15f))
    }

    private fun showSnackbar(msg: String) {
        Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
