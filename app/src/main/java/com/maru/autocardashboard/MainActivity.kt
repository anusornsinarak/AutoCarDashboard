package com.maru.autocardashboard

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.maru.autocardashboard.data.FavoritePlace
import com.maru.autocardashboard.data.PlaceCategory
import com.maru.autocardashboard.data.PreferencesStore
import com.maru.autocardashboard.data.TripTelemetryStore
import com.maru.autocardashboard.databinding.ActivityMainBinding
import com.maru.autocardashboard.databinding.DialogAddPlaceBinding
import com.maru.autocardashboard.databinding.DialogPlacesMenuBinding
import com.maru.autocardashboard.media.MediaControlBridge
import com.maru.autocardashboard.media.NowPlayingState
import com.maru.autocardashboard.ui.FavoritePlaceAdapter
import com.maru.autocardashboard.util.CarLauncherUtils
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Marker
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity(), LocationListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: PreferencesStore
    private var locationManager: LocationManager? = null
    private var lastLocation: Location? = null
    private var carMarker: Marker? = null
    private var followCarOnMap = true
    private var gpsListening = false

    private val clockHandler = Handler(Looper.getMainLooper())
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    private val clockRunnable = object : Runnable {
        override fun run() {
            binding.tvClock.text = timeFormat.format(Date())
            updateSongProgress(MediaControlBridge.currentState)
            clockHandler.postDelayed(this, 1000L)
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) {
                val pct = (level * 100f / scale).toInt()
                binding.tvBattery.text = "$pct%"
            }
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
            updateGpsBadge(getString(R.string.gps_no_permission), R.color.car_accent_amber, "GPS")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure osmdroid before inflating MapView (no legacy storage permission required)
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidTileCache = File(cacheDir, "osmdroid")
        }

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
        setupMap()
        setupDock()
        setupPoiButtons()
        setupMediaWidget()
        setupTripPill()

        renderMetrics()
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
        clockHandler.removeCallbacks(clockRunnable)
        clockHandler.post(clockRunnable)

        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

        MediaControlBridge.setListener { state -> renderNowPlaying(state) }
        MediaControlBridge.refreshFromSystem(this)
        updateMediaPermissionHint()

        checkAndStartGps()
    }

    override fun onPause() {
        clockHandler.removeCallbacks(clockRunnable)
        stopLocationUpdates()
        MediaControlBridge.setListener(null)
        runCatching { unregisterReceiver(batteryReceiver) }
        binding.mapView.onPause()
        super.onPause()
    }

    private fun setupMap() {
        val defaultPoint = GeoPoint(13.7563, 100.5018) // Bangkok default until GPS lock
        binding.mapView.apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(15.5)
            controller.setCenter(defaultPoint)
        }

        val marker = Marker(binding.mapView).apply {
            position = defaultPoint
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = ContextCompat.getDrawable(this@MainActivity, R.drawable.ic_navigation)
            title = "ตำแหน่งปัจจุบัน"
        }
        carMarker = marker
        binding.mapView.overlays.add(marker)

        binding.btnRecenterMap.setOnClickListener {
            followCarOnMap = true
            val loc = lastLocation
            if (loc != null) {
                binding.mapView.controller.animateTo(GeoPoint(loc.latitude, loc.longitude))
                binding.mapView.controller.setZoom(16.0)
            } else if (!hasLocationPermission()) {
                requestLocationPermissions()
            } else if (!isLocationProviderEnabled()) {
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
        }

        binding.btnOpenGoogleMaps.setOnClickListener {
            CarLauncherUtils.openMaps(this)
        }
    }

    private fun setupDock() {
        binding.btnDockPhone.setOnClickListener { CarLauncherUtils.openDialer(this) }
        binding.btnDockMusic.setOnClickListener { MediaControlBridge.openActiveMusicApp(this) }
        binding.btnDockMaps.setOnClickListener { CarLauncherUtils.openMaps(this) }
        binding.btnDockPlaces.setOnClickListener { showPlacesMenuDialog() }
    }

    private fun setupPoiButtons() {
        binding.btnPoiFuel.setOnClickListener { CarLauncherUtils.openMaps(this, "gas station near me") }
        binding.btnPoiParking.setOnClickListener { CarLauncherUtils.openMaps(this, "parking near me") }
        binding.btnPoiFood.setOnClickListener { CarLauncherUtils.openMaps(this, "restaurant near me") }
    }

    private fun setupMediaWidget() {
        binding.btnMediaPrev.setOnClickListener { MediaControlBridge.skipPrevious(this) }
        binding.btnMediaPlayPause.setOnClickListener { MediaControlBridge.playPause(this) }
        binding.btnMediaNext.setOnClickListener { MediaControlBridge.skipNext(this) }

        binding.ivAlbumArt.setOnClickListener { MediaControlBridge.openActiveMusicApp(this) }
        binding.tvMediaPermissionHint.setOnClickListener {
            runCatching {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }.onFailure {
                Toast.makeText(this, "กรุณาเปิดสิทธิ์เข้าถึงการแจ้งเตือนในตั้งค่าระบบ", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupTripPill() {
        binding.tripInfoPill.setOnClickListener { showPlacesMenuDialog() }
    }

    private fun updateMediaPermissionHint() {
        val granted = MediaControlBridge.isNotificationAccessGranted(this)
        binding.tvMediaPermissionHint.visibility = if (granted) View.GONE else View.VISIBLE
    }

    private fun renderNowPlaying(state: NowPlayingState) {
        if (state.hasActiveSession && state.title.isNotBlank()) {
            binding.tvSongTitle.text = state.title
            binding.tvSongArtist.text = state.artist.ifBlank { "กำลังเล่นเพลง" }
        } else {
            binding.tvSongTitle.text = getString(R.string.media_idle_title)
            binding.tvSongArtist.text = getString(R.string.media_idle_artist)
        }

        if (state.albumArt != null) {
            binding.ivAlbumArt.scaleType = ImageView.ScaleType.CENTER_CROP
            binding.ivAlbumArt.setImageBitmap(state.albumArt)
        } else {
            binding.ivAlbumArt.scaleType = ImageView.ScaleType.CENTER_INSIDE
            binding.ivAlbumArt.setImageResource(R.drawable.ic_music_white)
        }

        binding.btnMediaPlayPause.setImageResource(
            if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
        )

        updateSongProgress(state)
        updateMediaPermissionHint()
    }

    private fun updateSongProgress(state: NowPlayingState) {
        if (state.durationMs > 0L) {
            val pct = ((state.positionMs * 100L) / state.durationMs).toInt().coerceIn(0, 100)
            binding.pbSongProgress.progress = pct
        } else {
            binding.pbSongProgress.progress = 0
        }
    }

    private fun applyKeepScreenOn(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun showPlacesMenuDialog() {
        val sheet = BottomSheetDialog(this)
        val sheetBinding = DialogPlacesMenuBinding.inflate(LayoutInflater.from(this))
        sheet.setContentView(sheetBinding.root)

        val updateSheetControls = {
            sheetBinding.btnToggleUnit.text = getString(
                if (prefs.useMph) R.string.unit_mph else R.string.unit_kmh
            )
            sheetBinding.btnToggleKeepScreenOn.text = getString(
                if (prefs.keepScreenOn) R.string.action_keep_screen_on else R.string.action_keep_screen_off
            )
        }
        updateSheetControls()

        lateinit var adapter: FavoritePlaceAdapter
        adapter = FavoritePlaceAdapter(
            onPlaceClick = { place ->
                sheet.dismiss()
                CarLauncherUtils.openMaps(this, place.address)
            },
            onDeleteClick = { place ->
                confirmDeletePlace(place) { updated ->
                    adapter.submitList(updated)
                    sheetBinding.tvEmptyPlaces.visibility = if (updated.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        )

        sheetBinding.rvFavoritePlaces.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            this.adapter = adapter
        }

        val initial = prefs.getFavoritePlaces()
        adapter.submitList(initial)
        sheetBinding.tvEmptyPlaces.visibility = if (initial.isEmpty()) View.VISIBLE else View.GONE

        sheetBinding.btnAddPlace.setOnClickListener {
            showAddPlaceDialog { updated ->
                adapter.submitList(updated)
                sheetBinding.tvEmptyPlaces.visibility = if (updated.isEmpty()) View.VISIBLE else View.GONE
            }
        }

        sheetBinding.btnToggleUnit.setOnClickListener {
            prefs.useMph = !prefs.useMph
            updateSheetControls()
            renderMetrics()
        }

        sheetBinding.btnToggleKeepScreenOn.setOnClickListener {
            val next = !prefs.keepScreenOn
            prefs.keepScreenOn = next
            applyKeepScreenOn(next)
            updateSheetControls()
        }

        sheetBinding.btnResetTrip.setOnClickListener {
            TripTelemetryStore.reset()
            lastLocation = null
            renderMetrics()
            Toast.makeText(this, "รีเซ็ตข้อมูลทริปแล้ว", Toast.LENGTH_SHORT).show()
        }

        sheet.show()
    }

    private fun showAddPlaceDialog(onSaved: (List<FavoritePlace>) -> Unit) {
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
                onSaved(prefs.addFavoritePlace(name, address, category))
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun confirmDeletePlace(place: FavoritePlace, onDeleted: (List<FavoritePlace>) -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle(place.name)
            .setMessage(getString(R.string.confirm_delete_place, place.name))
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                onDeleted(prefs.removeFavoritePlace(place.id))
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
                updateGpsBadge(getString(R.string.gps_no_permission), R.color.car_accent_amber, "GPS")
                requestLocationPermissions()
            }
            !isLocationProviderEnabled() -> {
                updateGpsBadge(getString(R.string.gps_disabled), R.color.car_accent_red, "OFF")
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
            updateGpsBadge(getString(R.string.gps_waiting), R.color.car_accent_cyan, "GPS…")
        } catch (_: SecurityException) {
            updateGpsBadge(getString(R.string.gps_no_permission), R.color.car_accent_amber, "GPS")
        }
    }

    private fun stopLocationUpdates() {
        if (!gpsListening) return
        runCatching { locationManager?.removeUpdates(this) }
        gpsListening = false
    }

    private fun updateGpsBadge(subtitle: String, dotColorRes: Int, shortLabel: String) {
        binding.tvNavSubtitle.text = subtitle
        binding.tvGpsStatus.text = shortLabel
        val color = ContextCompat.getColor(this, dotColorRes)
        ViewCompat.setBackgroundTintList(binding.gpsIndicatorDot, ColorStateList.valueOf(color))
    }

    override fun onLocationChanged(location: Location) {
        TripTelemetryStore.gpsReady = true

        val prev = lastLocation
        var computedSpeedMs = 0f

        if (prev != null) {
            val deltaMeters = prev.distanceTo(location).toDouble()
            val deltaSeconds = (location.time - prev.time) / 1000.0
            if (deltaMeters >= 2.0 && deltaMeters < 500.0 && deltaSeconds > 0.1) {
                TripTelemetryStore.addDistance(deltaMeters)
                computedSpeedMs = (deltaMeters / deltaSeconds).toFloat()
            }
        }
        lastLocation = location

        val speedMs = if (location.hasSpeed()) location.speed.coerceAtLeast(0f) else computedSpeedMs
        val speedKmh = speedMs * 3.6f
        val cleanedKmh = if (speedKmh < 1.5f) 0f else speedKmh
        TripTelemetryStore.recordSpeed(cleanedKmh)

        val point = GeoPoint(location.latitude, location.longitude)
        carMarker?.apply {
            position = point
            if (location.hasBearing()) {
                rotation = -location.bearing
            }
        }
        if (followCarOnMap) {
            binding.mapView.controller.animateTo(point)
        }
        binding.mapView.invalidate()

        val coords = String.format(Locale.US, "%.4f, %.4f", location.latitude, location.longitude)
        updateGpsBadge(coords, R.color.car_accent_emerald, "GPS")
        renderMetrics()
    }

    override fun onProviderEnabled(provider: String) {
        checkAndStartGps()
    }

    override fun onProviderDisabled(provider: String) {
        if (!isLocationProviderEnabled()) {
            TripTelemetryStore.gpsReady = false
            updateGpsBadge(getString(R.string.gps_disabled), R.color.car_accent_red, "OFF")
        }
    }

    private fun renderMetrics() {
        val isMph = prefs.useMph
        val factor = if (isMph) 0.621371f else 1f
        val speedUnit = getString(if (isMph) R.string.unit_mph else R.string.unit_kmh)
        val distUnit = getString(if (isMph) R.string.unit_mi else R.string.unit_km)

        val speedKmh = TripTelemetryStore.currentSpeedKmh
        val speedDisplay = speedKmh * factor
        val maxDisplay = TripTelemetryStore.maxSpeedKmh * factor
        val avgDisplay = TripTelemetryStore.avgSpeedKmh * factor
        val distanceDisplay = (TripTelemetryStore.totalDistanceMeters / 1000.0) * factor

        binding.tvSpeedValue.text = String.format(Locale.getDefault(), "%.0f", speedDisplay)
        binding.tvSpeedUnit.text = speedUnit
        binding.tvMaxSpeed.text = String.format(Locale.getDefault(), "%.0f", maxDisplay)
        binding.tvAvgSpeed.text = String.format(Locale.getDefault(), "%.0f", avgDisplay)
        binding.tvTripDistance.text = String.format(Locale.getDefault(), "%.1f %s", distanceDisplay, distUnit)

        val dotColorRes = when {
            speedKmh >= 120f -> R.color.car_accent_red
            speedKmh >= 85f -> R.color.car_accent_amber
            else -> R.color.car_accent_emerald
        }
        ViewCompat.setBackgroundTintList(
            binding.speedDot,
            ColorStateList.valueOf(ContextCompat.getColor(this, dotColorRes))
        )
    }
}
