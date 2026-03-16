package com.example.giga_coverage

import android.content.Context
import com.example.giga_coverage.data.AppDatabase
import com.example.giga_coverage.data.OfflineMeasurement
import org.json.JSONObject

class OfflineMeasurementStorage(context: Context) {
    
    private val database = AppDatabase.getDatabase(context)
    private val dao = database.offlineMeasurementDao()
    
    companion object {
        const val MAX_STORED_MEASUREMENTS = 100
    }
    
    suspend fun saveMeasurement(measurements: Map<String, Any?>) {
        val measurementJson = JSONObject(measurements).toString()
        val offlineMeasurement = OfflineMeasurement(
            measurementJson = measurementJson
        )
        
        // Check if we're at the limit and remove oldest if necessary
        val currentCount = dao.getCount()
        if (currentCount >= MAX_STORED_MEASUREMENTS) {
            val excessCount = currentCount - MAX_STORED_MEASUREMENTS + 1
            dao.deleteOldestMeasurements(excessCount)
        }
        dao.insertMeasurement(offlineMeasurement)
    }
    
    suspend fun getAllPendingMeasurements(): List<Map<String, Any?>> {
        val storedMeasurements = dao.getAllMeasurements()
        return storedMeasurements.map { offlineMeasurement ->
            val measurementMap = mutableMapOf<String, Any?>()
            val jsonObject = JSONObject(offlineMeasurement.measurementJson)
            
            // Convert JSONObject back to Map, applying defaults for null values
            // to handle legacy stored measurements that were saved before default values were added
            val defaults = mapOf<String, Any>(
                CoverageMeasurements.KEY_LATITUDE to 0.0,
                CoverageMeasurements.KEY_LONGITUDE to 0.0,
                CoverageMeasurements.KEY_IS_POSITION_FROM_GPS to false,
                CoverageMeasurements.KEY_GPS_ACCURACY to 0.0,
                CoverageMeasurements.DOWNLOAD_SPEED to 0.0,
                CoverageMeasurements.UPLOAD_SPEED to 0.0,
                CoverageMeasurements.KEY_SIGNAL_STRENGTH_DBM to 0,
                CoverageMeasurements.KEY_SIGNAL_STRENGTH_ASU to 0,
                CoverageMeasurements.KEY_NETWORK_CODE to 0,
                CoverageMeasurements.KEY_MOBILE_COUNTRY_CODE to 0,
                CoverageMeasurements.KEY_CELL_ID to 0,
                CoverageMeasurements.KEY_TIMESTAMP to "",
                CoverageMeasurements.KEY_ANDROID_ID to "",
                CoverageMeasurements.KEY_APP_NAME to "",
                CoverageMeasurements.KEY_APP_VERSION to "",
                CoverageMeasurements.KEY_LIBRARY_VERSION to "",
                CoverageMeasurements.KEY_NETWORK_TYPE to "",
                CoverageMeasurements.KEY_DATA_NETWORK_TYPE to ""
            )
            
            val keys = jsonObject.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = if (jsonObject.isNull(key)) {
                    defaults[key] // Use default value instead of null
                } else {
                    jsonObject.get(key)
                }
                // Ensure timestamp is always a String (legacy data stored it as Long)
                measurementMap[key] = if (key == CoverageMeasurements.KEY_TIMESTAMP && value is Number) {
                    value.toLong().toString()
                } else {
                    value
                }
            }
            
            // Add storage metadata for potential debugging/tracking
            measurementMap["_offline_id"] = offlineMeasurement.id
            measurementMap["_offline_timestamp"] = offlineMeasurement.timestamp
            
            measurementMap
        }
    }
    
    suspend fun deleteMeasurement(measurementId: String) {
        dao.deleteMeasurement(measurementId)
    }
    
    suspend fun deleteAllMeasurements() {
        dao.deleteAllMeasurements()
    }
    
    suspend fun getStoredMeasurementsCount(): Int {
        return dao.getCount()
    }
}