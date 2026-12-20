package com.example.simplebutton.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.simplebutton.model.TimetableRepository
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices

/**
 * Manages the OS-level Google Play Services Geofence around Lornshill Academy.
 * Provides near-zero-battery automatic detection of entering and leaving school grounds,
 * even when the app is closed.
 */
object SchoolGeofenceManager {

    private const val TAG = "SchoolGeofenceManager"
    const val GEOFENCE_ID = "lornshill_academy_campus"
    private const val REQUEST_CODE_GEOFENCE = 41001
    private const val PREFS_NAME = "lornshill_geofence_prefs"
    private const val KEY_GEOFENCE_REGISTERED = "geofence_registered"

    private fun isGeofenceRegistered(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_GEOFENCE_REGISTERED, false)
    }

    private fun setGeofenceRegistered(context: Context, registered: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_GEOFENCE_REGISTERED, registered)
            .apply()
    }

    private fun getGeofencePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context.applicationContext, SchoolGeofenceReceiver::class.java).apply {
            action = SchoolGeofenceReceiver.ACTION_GEOFENCE_EVENT
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getBroadcast(
            context.applicationContext,
            REQUEST_CODE_GEOFENCE,
            intent,
            flags
        )
    }

    fun canRegisterGeofence(context: Context): Boolean {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine) return false
        return SchoolVicinityChecker.hasBackgroundLocationPermission(context)
    }

    @SuppressLint("MissingPermission")
    fun registerGeofence(context: Context, force: Boolean = false) {
        val appContext = context.applicationContext
        if (!canRegisterGeofence(appContext)) {
            Log.d(TAG, "Skipping geofence registration: missing fine or background location permission")
            setGeofenceRegistered(appContext, false)
            return
        }
        if (!SchoolVicinityChecker.isSystemLocationEnabled(appContext)) {
            Log.d(TAG, "Skipping geofence registration: system location disabled")
            setGeofenceRegistered(appContext, false)
            return
        }
        if (!force && isGeofenceRegistered(appContext)) {
            return
        }

        try {
            val geofence = Geofence.Builder()
                .setRequestId(GEOFENCE_ID)
                .setCircularRegion(
                    SchoolVicinityChecker.SCHOOL_LATITUDE,
                    SchoolVicinityChecker.SCHOOL_LONGITUDE,
                    SchoolVicinityChecker.DEFAULT_VICINITY_RADIUS_METERS.toFloat()
                )
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(
                    Geofence.GEOFENCE_TRANSITION_ENTER or
                        Geofence.GEOFENCE_TRANSITION_EXIT or
                        Geofence.GEOFENCE_TRANSITION_DWELL
                )
                .setLoiteringDelay(60_000)
                .setNotificationResponsiveness(30_000)
                .build()

            val request = GeofencingRequest.Builder()
                .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
                .addGeofence(geofence)
                .build()

            val client = LocationServices.getGeofencingClient(appContext)
            client.addGeofences(request, getGeofencePendingIntent(appContext))
                .addOnSuccessListener {
                    setGeofenceRegistered(appContext, true)
                    Log.d(TAG, "Registered Lornshill Academy geofence (${SchoolVicinityChecker.DEFAULT_VICINITY_RADIUS_METERS.toInt()}m)")
                }
                .addOnFailureListener { e ->
                    setGeofenceRegistered(appContext, false)
                    Log.w(TAG, "Failed to register geofence: ${e.message}")
                }
        } catch (e: Exception) {
            setGeofenceRegistered(appContext, false)
            Log.w(TAG, "Geofence registration error: ${e.message}")
        }
    }

    fun removeGeofence(context: Context) {
        val appContext = context.applicationContext
        setGeofenceRegistered(appContext, false)
        try {
            val client = LocationServices.getGeofencingClient(appContext)
            client.removeGeofences(getGeofencePendingIntent(appContext))
                .addOnSuccessListener {
                    Log.d(TAG, "Removed Lornshill Academy geofence")
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "Failed to remove geofence: ${e.message}")
                }
        } catch (e: Exception) {
            Log.w(TAG, "Geofence removal error: ${e.message}")
        }
    }

    fun syncGeofenceRegistration(context: Context, repository: TimetableRepository, force: Boolean = false) {
        if (repository.schoolVicinityCheckEnabled.value) {
            registerGeofence(context, force = force)
        } else {
            removeGeofence(context)
        }
    }
}
