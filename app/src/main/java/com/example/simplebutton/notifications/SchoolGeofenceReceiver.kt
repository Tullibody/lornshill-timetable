package com.example.simplebutton.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.util.Log
import com.example.simplebutton.model.TimetableRepository
import com.example.simplebutton.wear.MobileWearableSyncManager
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Receives OS geofence transitions (ENTER / DWELL / EXIT) for Lornshill Academy
 * and immediately updates Off School Mode + syncs status to Wear OS.
 */
class SchoolGeofenceReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "SchoolGeofenceReceiver"
        const val ACTION_GEOFENCE_EVENT = "com.example.simplebutton.ACTION_SCHOOL_GEOFENCE_EVENT"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_GEOFENCE_EVENT) return

        val geofencingEvent = GeofencingEvent.fromIntent(intent) ?: return
        if (geofencingEvent.hasError()) {
            Log.w(TAG, "Geofencing error code: ${geofencingEvent.errorCode}")
            return
        }

        val triggeringGeofences = geofencingEvent.triggeringGeofences
        if (!triggeringGeofences.isNullOrEmpty() &&
            triggeringGeofences.none { it.requestId == SchoolGeofenceManager.GEOFENCE_ID }
        ) {
            return
        }

        val appContext = context.applicationContext
        val repository = TimetableRepository(appContext)
        if (!repository.schoolVicinityCheckEnabled.value) {
            return
        }

        // Do not overwrite QA simulated location checks during manual DevPanel simulation
        if (repository.simulatedLocation.value != null) {
            return
        }

        val transitionType = geofencingEvent.geofenceTransition
        val triggeringLoc = geofencingEvent.triggeringLocation
        val distMeters = if (triggeringLoc != null) {
            SchoolVicinityChecker.calculateDistanceMeters(
                triggeringLoc.latitude,
                triggeringLoc.longitude,
                SchoolVicinityChecker.SCHOOL_LATITUDE,
                SchoolVicinityChecker.SCHOOL_LONGITUDE
            ).toFloat()
        } else {
            when (transitionType) {
                Geofence.GEOFENCE_TRANSITION_ENTER,
                Geofence.GEOFENCE_TRANSITION_DWELL -> 0f
                else -> (SchoolVicinityChecker.DEFAULT_VICINITY_RADIUS_METERS + 100.0).toFloat()
            }
        }

        val pendingResult = goAsync()
        val wakeLock = try {
            val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "lornshill:GeofenceTransition")?.apply {
                setReferenceCounted(false)
                acquire(5000L)
            }
        } catch (_: Exception) {
            null
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (transitionType) {
                    Geofence.GEOFENCE_TRANSITION_EXIT -> {
                        Log.d(TAG, "Geofence EXIT detected (dist=${distMeters.toInt()}m) -> Telemetry updated")
                        repository.recordGeofenceTransition(
                            atSchool = false,
                            distanceMeters = distMeters,
                            source = "GeofenceExit",
                            updateAutoOffSchool = false
                        )
                        withTimeoutOrNull(2500L) {
                            try {
                                MobileWearableSyncManager.syncTimetableToWatches(appContext, repository)
                            } catch (_: Exception) {}
                        }
                    }
                    Geofence.GEOFENCE_TRANSITION_ENTER,
                    Geofence.GEOFENCE_TRANSITION_DWELL -> {
                        Log.d(TAG, "Geofence ENTER/DWELL detected (dist=${distMeters.toInt()}m) -> Notifications ACTIVE")
                        repository.recordGeofenceTransition(
                            atSchool = true,
                            distanceMeters = distMeters,
                            source = "GeofenceEnter",
                            updateAutoOffSchool = true
                        )
                        withTimeoutOrNull(2500L) {
                            try {
                                MobileWearableSyncManager.syncTimetableToWatches(appContext, repository)
                            } catch (_: Exception) {}
                        }
                    }
                }
            } finally {
                try {
                    if (wakeLock?.isHeld == true) {
                        wakeLock.release()
                    }
                } catch (_: Exception) {}
                pendingResult.finish()
            }
        }
    }
}
