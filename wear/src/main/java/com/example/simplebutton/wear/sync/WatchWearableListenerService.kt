package com.example.simplebutton.wear.sync

import com.example.simplebutton.sync.TimetableSyncContract
import com.example.simplebutton.wear.data.WatchTimetableRepository
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import java.nio.charset.StandardCharsets

class WatchWearableListenerService : WearableListenerService() {

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        val repository = WatchTimetableRepository(applicationContext)

        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED) {
                val uri = event.dataItem.uri
                if (uri.path == TimetableSyncContract.PATH_TIMETABLE_DATA) {
                    val dataMapItem = DataMapItem.fromDataItem(event.dataItem)
                    WatchSyncManager.handleIncomingDataMap(dataMapItem, repository)
                }
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path == TimetableSyncContract.PATH_TIMETABLE_DATA) {
            val payload = String(messageEvent.data, StandardCharsets.UTF_8)
            val repository = WatchTimetableRepository(applicationContext)
            try {
                if (payload.trimStart().startsWith("{")) {
                    val obj = org.json.JSONObject(payload)
                    val timetableJson = obj.optString(TimetableSyncContract.KEY_TIMETABLE_JSON, "")
                    val profileJson = if (obj.has(TimetableSyncContract.KEY_PROFILE_JSON)) obj.getString(TimetableSyncContract.KEY_PROFILE_JSON) else null
                    val timestamp = obj.optLong(TimetableSyncContract.KEY_TIMESTAMP, System.currentTimeMillis())
                    val offSchoolMode = obj.optBoolean(TimetableSyncContract.KEY_OFF_SCHOOL_MODE, false)
                    val vicinityCheckEnabled = obj.optBoolean(TimetableSyncContract.KEY_VICINITY_CHECK_ENABLED, false)

                    if (timetableJson.isNotBlank()) {
                        repository.saveFromJson(timetableJson, profileJson, timestamp)
                    }
                    repository.setOffSchoolMode(offSchoolMode)
                    repository.setVicinityCheckEnabled(vicinityCheckEnabled)
                    return
                }
            } catch (_: Exception) {}
            repository.saveFromJson(payload, null, System.currentTimeMillis())
        }
    }
}
