package com.maru.autocardashboard

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.maru.autocardashboard.data.FavoritePlace
import com.maru.autocardashboard.data.PlaceCategory
import com.maru.autocardashboard.data.PreferencesStore
import com.maru.autocardashboard.data.TripTelemetryStore
import com.maru.autocardashboard.databinding.ActivityMainBinding
import com.maru.autocardashboard.databinding.DialogAddPlaceBinding
import com.maru.autocardashboard.ui.FavoritePlaceAdapter
import com.maru.autocardashboard.util.CarLauncherUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity(), LocationListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: PreferencesStore
    private lateinit var placeAdapter: FavoritePlaceAdapter
    private var locationManager: LocationManager? = null
    private var lastLocation: Location? = null
    private var gpsListening = false

    private val clockHandler = Handler(Looper.getMainLooper())
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("EEEE d MMM yyyy", Locale("th", "TH"))

    private val clockRunnable = object : Runnable {
        override fun run() {
            val now = Date()
            binding.tvClock.text = timeFormat.format(now)
            binding.tvDate.text = dateFormat.format(now)
            clockHandler.postDelayed(this, 1000L)
        }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            startLocationUpdates()
        } else {
            updateGpsBadge(getString(R.string.gps_no_permission), R.color.car_accent_amber)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val baseLeft = binding.root.paddingLeft
        val baseTop = binding.root.paddingTop
        val baseRight = binding.root.paddingRight
        val baseBottom = binding.root.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(
                baseLeft + systemBars.left,
                baseTop + systemBars.top,
                baseRight + systemBars.right,
                baseBottom + systemBars.bottom
            )
            insets
        }

        prefs = PreferencesStore(this)
        locationManager = getSystemService(LOCATION_SERVICE) as? LocationManager

        applyKeepScreenOn(prefs.keepScreenOn)
        setupShortcuts()
        setupTripControls()
        setupFavoritePlaces()
        setupGpsCard()

        renderMetrics()
    }

    override fun onResume() {
        super.onResume()
        clockHandler.removeCallbacks(clockRunnable)
        clockHandler.post(clockRunnable)
        loadPlaces()
        checkAndStartGps()
    }

    override fun onPause() {
        clockHandler.removeCallbacks(clockRunnable)
        stopLocationUpdates()
        super.onPause()
    }

    private fun setupGpsCard() {
        binding.gpsStatusCard.setOnClickListener {
            if (!hasLocationPermission()) {
                requestLocationPermissions()
            } else if (!isLocationProviderEnabled()) {
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            } else {
                startLocationUpdates()
            }
        }
    }

    private fun setupShortcuts() {
        binding.btnQuickMaps.setOnClickListener { CarLauncherUtils.openMaps(this) }
        binding.btnQuickMusic.setOnClickListener { CarLauncherUtils.openMusic(this) }
        binding.btnQuickPhone.setOnClickListener { CarLauncherUtils.openDialer(this) }
        binding.btnQuickVoice.setOnClickListener { CarLauncherUtils.openVoiceAssistant(this) }
    }

    private fun setupTripControls() {
        updateUnitButtonLabel()
        binding.btnToggleUnit.setOnClickListener {
            prefs.useMph = !prefs.useMph
            updateUnitButtonLabel()
            renderMetrics()
        }

        binding.btnToggleKeepScreenOn.setOnClickListener {
            val next = !prefs.keepScreenOn
            prefs.keepScreenOn = next
            applyKeepScreenOn(next)
        }

        binding.btnResetTrip.setOnClickListener {
            TripTelemetryStore.reset()
            lastLocation = null
            renderMetrics()
            Toast.makeText(this, "รีเซ็ตข้อมูลทริปแล้ว", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateUnitButtonLabel() {
        val unitText = getString(if (prefs.useMph) R.string.unit_mph else R.string.unit_kmh)
        binding.btnToggleUnit.text = unitText
        binding.tvSpeedUnit.text = unitText
    }

    private fun applyKeepScreenOn(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            binding.btnToggleKeepScreenOn.text = getString(R.string.action_keep_screen_on)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            binding.btnToggleKeepScreenOn.text = getString(R.string.action_keep_screen_off)
        }
    }

    private fun setupFavoritePlaces() {
        placeAdapter = FavoritePlaceAdapter(
            onPlaceClick = { place -> CarLauncherUtils.openMaps(this, place.address) },
            onDeleteClick = { place -> confirmDeletePlace(place) }
        )
        binding.rvFavoritePlaces.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = placeAdapter
        }

        binding.btnAddPlace.setOnClickListener { showAddPlaceDialog() }
    }

    private fun loadPlaces() {
        val places = prefs.getFavoritePlaces()
        placeAdapter.submitList(places)
        binding.tvEmptyPlaces.visibility = if (places.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showAddPlaceDialog() {
        val dialogBinding = DialogAddPlaceBinding.inflate(LayoutInflater.from(this))
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_add_place_title)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.btn_save) { _, _ ->
                val name = dialogBinding.etPlaceName.text?.toString()?.trim().orEmpty()
                val address = dialogBinding.etPlaceAddress.text?.toString()?.trim().orEmpty()
                if (name.isEmpty() || address.isEmpty()) {
                    Toast.makeText(this, "กรุณากรอกชื่อสถานที่และที่อยู่", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val category = when (dialogBinding.chipGroupCategory.checkedChipId) {
                    R.id.chipHome -> PlaceCategory.HOME
                    R.id.chipWork -> PlaceCategory.WORK
                    R.id.chipFuel -> PlaceCategory.FUEL
                    R.id.chipFood -> PlaceCategory.FOOD
                    R.id.chipParking -> PlaceCategory.PARKING
                    else -> PlaceCategory.OTHER
                }
                val updated = prefs.addFavoritePlace(name, address, category)
                placeAdapter.submitList(updated)
                binding.tvEmptyPlaces.visibility = if (updated.isEmpty()) View.VISIBLE else View.GONE
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun confirmDeletePlace(place: FavoritePlace) {
        MaterialAlertDialogBuilder(this)
            .setTitle(place.name)
            .setMessage(getString(R.string.confirm_delete_place, place.name))
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                val updated = prefs.removeFavoritePlace(place.id)
                placeAdapter.submitList(updated)
                binding.tvEmptyPlaces.visibility = if (updated.isEmpty()) View.VISIBLE else View.GONE
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    private fun requestLocationPermissions() {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun isLocationProviderEnabled(): Boolean {
        val lm = locationManager ?: return false
        return runCatching {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(false)
    }

    private fun checkAndStartGps() {
        when {
            !hasLocationPermission() -> {
                updateGpsBadge(getString(R.string.gps_no_permission), R.color.car_accent_amber)
                requestLocationPermissions()
            }
            !isLocationProviderEnabled() -> {
                updateGpsBadge(getString(R.string.gps_disabled), R.color.car_accent_red)
            }
            else -> startLocationUpdates()
        }
    }

    private fun startLocationUpdates() {
        val lm = locationManager ?: return
        if (!hasLocationPermission() || gpsListening) return

        try {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500L, 1f, this)
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000L, 5f, this)
            }
            gpsListening = true
            updateGpsBadge(getString(R.string.gps_waiting), R.color.car_accent_cyan)
        } catch (_: SecurityException) {
            updateGpsBadge(getString(R.string.gps_no_permission), R.color.car_accent_amber)
        }
    }

    private fun stopLocationUpdates() {
        if (!gpsListening) return
        try {
            locationManager?.removeUpdates(this)
        } catch (_: Exception) {
            // Ignore cleanup failure
        }
        gpsListening = false
    }

    private fun updateGpsBadge(text: String, dotColorRes: Int) {
        binding.tvGpsStatus.text = text
        val color = ContextCompat.getColor(this, dotColorRes)
        ViewCompat.setBackgroundTintList(binding.gpsIndicatorDot, ColorStateList.valueOf(color))
    }

    override fun onLocationChanged(location: Location) {
        TripTelemetryStore.gpsReady = true
        updateGpsBadge(getString(R.string.gps_ready), R.color.car_accent_emerald)

        val prev = lastLocation
        var computedSpeedMs = 0f

        if (prev != null) {
            val deltaMeters = prev.distanceTo(location).toDouble()
            val deltaSeconds = (location.time - prev.time) / 1000.0
            // Ignore obvious GPS jitter (< 2m) or huge unrealistic jumps
            if (deltaMeters >= 2.0 && deltaMeters < 500.0 && deltaSeconds > 0.1) {
                TripTelemetryStore.addDistance(deltaMeters)
                computedSpeedMs = (deltaMeters / deltaSeconds).toFloat()
            }
        }
        lastLocation = location

        val speedMs = if (location.hasSpeed()) {
            location.speed.coerceAtLeast(0f)
        } else {
            computedSpeedMs
        }

        val speedKmh = speedMs * 3.6f
        // Filter stationary drift
        val cleanedKmh = if (speedKmh < 1.5f) 0f else speedKmh
        TripTelemetryStore.recordSpeed(cleanedKmh)
        renderMetrics()
    }

    override fun onProviderEnabled(provider: String) {
        checkAndStartGps()
    }

    override fun onProviderDisabled(provider: String) {
        if (!isLocationProviderEnabled()) {
            TripTelemetryStore.gpsReady = false
            updateGpsBadge(getString(R.string.gps_disabled), R.color.car_accent_red)
        }
    }

    private fun renderMetrics() {
        val isMph = prefs.useMph
        val factor = if (isMph) 0.621371f else 1f

        val speedDisplay = TripTelemetryStore.currentSpeedKmh * factor
        val maxDisplay = TripTelemetryStore.maxSpeedKmh * factor
        val avgDisplay = TripTelemetryStore.avgSpeedKmh * factor
        val distanceDisplay = (TripTelemetryStore.totalDistanceMeters / 1000.0) * factor
        val distanceUnit = getString(if (isMph) R.string.unit_mi else R.string.unit_km)

        binding.tvSpeedValue.text = String.format(Locale.getDefault(), "%.0f", speedDisplay)
        binding.tvMaxSpeed.text = String.format(Locale.getDefault(), "%.0f", maxDisplay)
        binding.tvAvgSpeed.text = String.format(Locale.getDefault(), "%.0f", avgDisplay)
        binding.tvTripDistance.text = String.format(Locale.getDefault(), "%.1f %s", distanceDisplay, distanceUnit)
        binding.speedGaugeView.setSpeed(speedDisplay, isMph)
    }
}
