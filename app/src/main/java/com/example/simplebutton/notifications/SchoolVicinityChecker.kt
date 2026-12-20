package com.example.simplebutton.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.simplebutton.model.TimetableRepository
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Smart, battery-optimized background checker for school vicinity detection.
 *
 * Combines:
 * - Google Play Services FusedLocationProviderClient (Wi-Fi + Cell + GPS indoor/outdoor fixes)
 * - Framework LocationManager fallback
 * - Accuracy-aware boundary evaluation and strict cache freshness rules
 * - Safe fail-closed policy when away or unverified so notifications do not leak off-campus
 */
object SchoolVicinityChecker {

    private const val TAG = "SchoolVicinityChecker"

    // Official coordinates of Lornshill Academy, Tullibody Road, Alloa, Clackmannanshire (FK10 2ES)
    const val SCHOOL_LATITUDE = 56.1324
    const val SCHOOL_LONGITUDE = -3.8153

    // Vicinity boundary radius: 500m covers main buildings, 400m track, playing fields, and bus bay
    // without falsely matching nearby residential streets in Tullibody/Alloa.
    const val DEFAULT_VICINITY_RADIUS_METERS = 500.0

    const val MAX_INSTANT_CACHE_AGE_MS = 90_000L
    const val MAX_FALLBACK_CACHE_AGE_MS = 15 * 60_000L
    const val MAX_INSTANT_CACHE_ACCURACY_METERS = 200f
    const val MAX_CONFIDENT_ACCURACY_METERS = 250f
    const val BORDERLINE_ACCURACY_METERS = 100f
    const val MAX_USABLE_ACCURACY_METERS = 1000f
    const val MAX_UNAVAILABLE_GRACE_MS = 95 * 60_000L

    enum class VicinityResult {
        WITHIN_VICINITY,
        OUTSIDE_VICINITY,
        LOCATION_UNAVAILABLE
    }

    enum class PrecheckAction {
        NONE,
        RETURNED_TO_SCHOOL,
        PROMPT_ATTENDANCE_P1,
        ENTER_AUTO_OUT_OF_SCHOOL,
        STAY_SILENT_OUT_OF_SCHOOL,
        ESCALATE_PERMANENT_OFF_SCHOOL
    }

    data class CheckDetails(
        val result: VicinityResult,
        val distanceMeters: Double?,
        val latitude: Double?,
        val longitude: Double?,
        val source: String,
        val accuracyMeters: Float? = null
    )

    /**
     * Calculates great-circle distance between two GPS coordinates using the Haversine formula.
     * Pure math implementation that is 100% testable on local JVM unit tests without the Android framework.
     */
    fun calculateDistanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadius = 6371000.0 // meters
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLon / 2) * Math.sin(dLon / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return earthRadius * c
    }

    /**
     * Checks if coordinates fall within the school's general vicinity.
     */
    fun isWithinSchoolVicinity(
        latitude: Double,
        longitude: Double,
        schoolLat: Double = SCHOOL_LATITUDE,
        schoolLng: Double = SCHOOL_LONGITUDE,
        radiusMeters: Double = DEFAULT_VICINITY_RADIUS_METERS
    ): Boolean {
        val distance = calculateDistanceMeters(latitude, longitude, schoolLat, schoolLng)
        return distance <= radiusMeters
    }

    /**
     * Evaluates a distance reading while accounting for horizontal location accuracy.
     * Prevents coarse indoor cell/Wi-Fi drift from falsely triggering Out Of School mode.
     */
    fun evaluateVicinityWithAccuracy(
        distanceMeters: Double,
        accuracyMeters: Float?,
        radiusMeters: Double = DEFAULT_VICINITY_RADIUS_METERS
    ): VicinityResult {
        if (accuracyMeters != null && accuracyMeters > MAX_CONFIDENT_ACCURACY_METERS) {
            return when {
                distanceMeters - accuracyMeters > radiusMeters -> VicinityResult.OUTSIDE_VICINITY
                accuracyMeters <= MAX_USABLE_ACCURACY_METERS && distanceMeters + accuracyMeters <= radiusMeters -> VicinityResult.WITHIN_VICINITY
                else -> VicinityResult.LOCATION_UNAVAILABLE
            }
        }
        return when {
            distanceMeters <= radiusMeters -> VicinityResult.WITHIN_VICINITY
            accuracyMeters != null && accuracyMeters > BORDERLINE_ACCURACY_METERS && distanceMeters - accuracyMeters <= radiusMeters -> VicinityResult.LOCATION_UNAVAILABLE
            else -> VicinityResult.OUTSIDE_VICINITY
        }
    }

    /**
     * Pure state-machine transition evaluator for the pre-period vicinity check.
     */
    fun evaluatePrecheckTransition(
        result: VicinityResult,
        periodIndex: Int,
        todayIso: String,
        manualOffSchoolMode: Boolean,
        autoOffSchoolActive: Boolean,
        autoOffSchoolDate: String,
        attendancePromptSentDate: String,
        attendanceConfirmedYesDate: String
    ): PrecheckAction {
        if (manualOffSchoolMode) return PrecheckAction.NONE
        return when (result) {
            VicinityResult.WITHIN_VICINITY -> PrecheckAction.RETURNED_TO_SCHOOL
            VicinityResult.LOCATION_UNAVAILABLE -> PrecheckAction.NONE
            VicinityResult.OUTSIDE_VICINITY -> {
                if (periodIndex == 1) {
                    when {
                        autoOffSchoolActive -> PrecheckAction.STAY_SILENT_OUT_OF_SCHOOL
                        attendancePromptSentDate == todayIso || attendanceConfirmedYesDate == todayIso -> PrecheckAction.NONE
                        else -> PrecheckAction.PROMPT_ATTENDANCE_P1
                    }
                } else {
                    if (autoOffSchoolActive) {
                        if (autoOffSchoolDate.isNotBlank() && autoOffSchoolDate != todayIso) {
                            PrecheckAction.ESCALATE_PERMANENT_OFF_SCHOOL
                        } else {
                            PrecheckAction.STAY_SILENT_OUT_OF_SCHOOL
                        }
                    } else {
                        PrecheckAction.ENTER_AUTO_OUT_OF_SCHOOL
                    }
                }
            }
        }
    }

    /**
     * Determines whether a period notification should be allowed if live location is temporarily unavailable.
     * Prevents breaking out of active Off School mode or firing alerts while unverified off-campus,
     * while preserving alerts between classes if the student was recently confirmed at school.
     */
    fun shouldAllowNotificationOnUnavailable(
        autoOffSchoolActive: Boolean,
        lastCheckAtSchool: Boolean,
        lastCheckTimeMs: Long,
        nowMs: Long,
        source: String
    ): Boolean {
        if (autoOffSchoolActive) return false
        if (!lastCheckAtSchool) return false
        if (source == "NoPermission" || source == "NoBackgroundPermission" || source == "LocationDisabled") {
            return false
        }
        if (lastCheckTimeMs <= 0L) return false
        val ageMs = nowMs - lastCheckTimeMs
        return ageMs in 0L..MAX_UNAVAILABLE_GRACE_MS
    }

    fun hasForegroundLocationPermission(context: Context): Boolean {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return hasFine || hasCoarse
    }

    fun hasPreciseLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    fun hasBackgroundLocationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isSystemLocationEnabled(context: Context): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return LocationManagerCompat.isLocationEnabled(locationManager)
    }

    /**
     * Performs a smart, battery-efficient vicinity check.
     * 1. Checks simulation override if set (for tests / Dev panel).
     * 2. Validates permissions and system location toggle.
     * 3. Checks very fresh accurate cached location (< 90s & <= 200m accuracy) if newer than last geofence exit.
     * 4. Requests a fresh fix via Play Services FusedLocationProviderClient (with high-accuracy retry if needed)
     *    and falls back to LocationManager if Play Services is unavailable.
     * 5. Falls back to semi-fresh cached location (< 15 min) only if newer than last geofence transition.
     */
    suspend fun checkIsAtSchool(
        context: Context,
        repository: TimetableRepository,
        isBackgroundCheck: Boolean = false
    ): CheckDetails = withContext(Dispatchers.IO) {
        // 1. Simulation override
        val sim = repository.simulatedLocation.value
        if (sim != null) {
            val dist = calculateDistanceMeters(sim.first, sim.second, SCHOOL_LATITUDE, SCHOOL_LONGITUDE)
            val isWithin = dist <= DEFAULT_VICINITY_RADIUS_METERS
            val res = if (isWithin) VicinityResult.WITHIN_VICINITY else VicinityResult.OUTSIDE_VICINITY
            Log.d(TAG, "Simulation location override: lat=${sim.first}, lng=${sim.second}, dist=${dist.toInt()}m -> $res")
            return@withContext CheckDetails(res, dist, sim.first, sim.second, "Simulated")
        }

        // 2. Permission & system location checks
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            Log.w(TAG, "Location permissions not granted for vicinity check")
            return@withContext CheckDetails(VicinityResult.LOCATION_UNAVAILABLE, null, null, null, "NoPermission")
        }

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext CheckDetails(VicinityResult.LOCATION_UNAVAILABLE, null, null, null, "NoLocationManager")

        if (!LocationManagerCompat.isLocationEnabled(locationManager)) {
            Log.w(TAG, "System Location Services disabled")
            return@withContext CheckDetails(VicinityResult.LOCATION_UNAVAILABLE, null, null, null, "LocationDisabled")
        }

        val hasBackground = hasBackgroundLocationPermission(context)

        // If running in background on Android 10+ without ACCESS_BACKGROUND_LOCATION, Android blocks background fixes
        if (isBackgroundCheck && !hasBackground) {
            Log.w(TAG, "Background location permission (Allow all the time) not granted")
            return@withContext CheckDetails(VicinityResult.LOCATION_UNAVAILABLE, null, null, null, "NoBackgroundPermission")
        }

        val checkStartMs = SystemClock.elapsedRealtime()
        val lastGeofenceTime = repository.lastGeofenceTransitionTime.value

        // 3. Gather best last-known location from Fused + LocationManager
        val fusedLast = getFusedLastLocation(context)
        val managerLast = getBestLastKnownLocation(locationManager, hasFine)
        val bestLast = pickBetterLocation(fusedLast, managerLast)

        if (bestLast != null && bestLast.time >= lastGeofenceTime) {
            val ageMs = getLocationAgeMs(bestLast)
            val accuracy = if (bestLast.hasAccuracy()) bestLast.accuracy else Float.MAX_VALUE
            if (ageMs < MAX_INSTANT_CACHE_AGE_MS && accuracy <= MAX_INSTANT_CACHE_ACCURACY_METERS) {
                val dist = calculateDistanceMeters(bestLast.latitude, bestLast.longitude, SCHOOL_LATITUDE, SCHOOL_LONGITUDE)
                val res = evaluateVicinityWithAccuracy(dist, bestLast.accuracy)
                if (res != VicinityResult.LOCATION_UNAVAILABLE) {
                    Log.d(TAG, "Using fresh cached location (${ageMs / 1000}s old, acc=${accuracy.toInt()}m): dist=${dist.toInt()}m -> $res")
                    return@withContext CheckDetails(res, dist, bestLast.latitude, bestLast.longitude, "Cached", bestLast.accuracy)
                }
            }
        }

        // 4. Request fresh location via FusedLocationProviderClient (Balanced Power -> High Accuracy if coarse/near edge)
        var freshLocation = requestFusedCurrentLocation(
            context = context,
            priority = Priority.PRIORITY_BALANCED_POWER_ACCURACY,
            timeoutMs = 2500L
        )

        val shouldRefineWithHighAccuracy = freshLocation == null ||
            (freshLocation.hasAccuracy() && freshLocation.accuracy > MAX_CONFIDENT_ACCURACY_METERS) ||
            run {
                val d = calculateDistanceMeters(freshLocation.latitude, freshLocation.longitude, SCHOOL_LATITUDE, SCHOOL_LONGITUDE)
                val acc = if (freshLocation.hasAccuracy()) freshLocation.accuracy.toDouble() else 100.0
                Math.abs(d - DEFAULT_VICINITY_RADIUS_METERS) <= acc
            }

        if (shouldRefineWithHighAccuracy && hasFine) {
            val highAccLocation = requestFusedCurrentLocation(
                context = context,
                priority = Priority.PRIORITY_HIGH_ACCURACY,
                timeoutMs = 3000L
            )
            if (highAccLocation != null) {
                freshLocation = pickBetterLocation(highAccLocation, freshLocation)
            }
        }

        // Fallback to framework LocationManager if Fused returned null and time budget allows
        val elapsedMs = SystemClock.elapsedRealtime() - checkStartMs
        if (freshLocation == null && elapsedMs < 5500L) {
            val remainingTimeout = (6800L - elapsedMs).coerceIn(800L, 1500L)
            freshLocation = requestSingleLocationFix(context, locationManager, hasFine, timeoutMs = remainingTimeout)
        }

        if (freshLocation != null) {
            val dist = calculateDistanceMeters(freshLocation.latitude, freshLocation.longitude, SCHOOL_LATITUDE, SCHOOL_LONGITUDE)
            val acc = if (freshLocation.hasAccuracy()) freshLocation.accuracy else null
            val res = evaluateVicinityWithAccuracy(dist, acc)
            if (res != VicinityResult.LOCATION_UNAVAILABLE) {
                Log.d(TAG, "Location check completed (FreshFix): dist=${dist.toInt()}m, acc=${acc?.toInt()}m -> $res")
                return@withContext CheckDetails(res, dist, freshLocation.latitude, freshLocation.longitude, "FreshFix", acc)
            }
        }

        // 5. Last resort fallback: semi-fresh cached location (< 15 min, <= 500m accuracy, newer than last geofence event)
        if (bestLast != null && bestLast.time >= lastGeofenceTime) {
            val ageMs = getLocationAgeMs(bestLast)
            val acc = if (bestLast.hasAccuracy()) bestLast.accuracy else null
            if (ageMs < MAX_FALLBACK_CACHE_AGE_MS && (acc == null || acc <= 500f)) {
                val dist = calculateDistanceMeters(bestLast.latitude, bestLast.longitude, SCHOOL_LATITUDE, SCHOOL_LONGITUDE)
                val res = evaluateVicinityWithAccuracy(dist, acc)
                if (res != VicinityResult.LOCATION_UNAVAILABLE) {
                    Log.d(TAG, "Fresh fix unavailable; using recent fallback location (${ageMs / 1000}s old): dist=${dist.toInt()}m -> $res")
                    return@withContext CheckDetails(res, dist, bestLast.latitude, bestLast.longitude, "LastKnownFallback", acc)
                }
            }
        }

        Log.w(TAG, "Location unavailable within timeout and no usable recent cache; unable to verify vicinity")
        CheckDetails(VicinityResult.LOCATION_UNAVAILABLE, null, null, null, "Timeout")
    }

    private fun getLocationAgeMs(location: Location): Long {
        val ageMs = if (location.elapsedRealtimeNanos > 0L) {
            (SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / 1_000_000L
        } else {
            System.currentTimeMillis() - location.time
        }
        return if (ageMs < -5000L) Long.MAX_VALUE else ageMs.coerceAtLeast(0L)
    }

    private fun pickBetterLocation(a: Location?, b: Location?): Location? {
        if (a == null) return b
        if (b == null) return a
        val timeDelta = a.time - b.time
        if (timeDelta > 60_000L) return a
        if (timeDelta < -60_000L) return b
        val accA = if (a.hasAccuracy()) a.accuracy else Float.MAX_VALUE
        val accB = if (b.hasAccuracy()) b.accuracy else Float.MAX_VALUE
        return if (accA <= accB) a else b
    }

    @SuppressLint("MissingPermission")
    private suspend fun getFusedLastLocation(context: Context): Location? = withTimeoutOrNull(600L) {
        try {
            LocationServices.getFusedLocationProviderClient(context).lastLocation.await()
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFusedCurrentLocation(
        context: Context,
        priority: Int,
        timeoutMs: Long
    ): Location? {
        val cts = CancellationTokenSource()
        return try {
            withTimeoutOrNull(timeoutMs) {
                val request = CurrentLocationRequest.Builder()
                    .setPriority(priority)
                    .setMaxUpdateAgeMillis(45_000L)
                    .setDurationMillis(timeoutMs)
                    .build()
                LocationServices.getFusedLocationProviderClient(context)
                    .getCurrentLocation(request, cts.token)
                    .await()
            }
        } catch (_: Exception) {
            null
        } finally {
            cts.cancel()
        }
    }

    private fun getBestLastKnownLocation(locationManager: LocationManager, hasFine: Boolean): Location? {
        val providers = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && locationManager.isProviderEnabled(LocationManager.FUSED_PROVIDER)) {
            providers.add(LocationManager.FUSED_PROVIDER)
        }
        if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            providers.add(LocationManager.NETWORK_PROVIDER)
        }
        if (hasFine && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            providers.add(LocationManager.GPS_PROVIDER)
        }
        if (locationManager.isProviderEnabled(LocationManager.PASSIVE_PROVIDER)) {
            providers.add(LocationManager.PASSIVE_PROVIDER)
        }

        var best: Location? = null
        for (provider in providers) {
            try {
                val loc = locationManager.getLastKnownLocation(provider) ?: continue
                best = pickBetterLocation(loc, best)
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }
        return best
    }

    private suspend fun requestSingleLocationFix(
        context: Context,
        locationManager: LocationManager,
        hasFine: Boolean,
        timeoutMs: Long
    ): Location? = withTimeoutOrNull(timeoutMs) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val provider = when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && locationManager.isProviderEnabled(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
                    locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                    hasFine && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                    locationManager.isProviderEnabled(LocationManager.PASSIVE_PROVIDER) -> LocationManager.PASSIVE_PROVIDER
                    else -> return@withTimeoutOrNull null
                }
                val cancellationSignal = CancellationSignal()
                suspendCancellableCoroutine<Location?> { cont ->
                    cont.invokeOnCancellation { cancellationSignal.cancel() }
                    try {
                        locationManager.getCurrentLocation(
                            provider,
                            cancellationSignal,
                            ContextCompat.getMainExecutor(context)
                        ) { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            } catch (_: Exception) {
                null
            }
        } else {
            // Android 10 and below fallback
            try {
                val provider = when {
                    locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                    hasFine && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                    else -> null
                } ?: return@withTimeoutOrNull null

                suspendCancellableCoroutine<Location?> { cont ->
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            try { locationManager.removeUpdates(this) } catch (_: Exception) {}
                            if (cont.isActive) cont.resume(location)
                        }
                        @Deprecated("Deprecated in Java")
                        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                        override fun onProviderEnabled(provider: String) {}
                        override fun onProviderDisabled(provider: String) {}
                    }
                    cont.invokeOnCancellation {
                        try { locationManager.removeUpdates(listener) } catch (_: Exception) {}
                    }
                    try {
                        locationManager.requestSingleUpdate(provider, listener, context.mainLooper)
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}
