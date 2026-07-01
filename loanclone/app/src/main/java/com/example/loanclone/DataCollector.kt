package com.example.loanclone

import android.content.Context
import android.provider.Telephony
import org.json.JSONArray
import org.json.JSONObject

class DataCollector(private val context: Context) {

    fun collectSms(): JSONArray {
        val smsList = JSONArray()
        val cursor = context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            null,
            null,
            null,
            null
        )

        cursor?.use {
            val addressIndex = it.getColumnIndex(Telephony.Sms.ADDRESS)
            val bodyIndex = it.getColumnIndex(Telephony.Sms.BODY)
            val dateIndex = it.getColumnIndex(Telephony.Sms.DATE)
            val typeIndex = it.getColumnIndex(Telephony.Sms.TYPE)

            var count = 0
            while (it.moveToNext() && count < 1000) {
                val address = it.getString(addressIndex).uppercase()
                // Broadened for Lesotho: M-PESA, Vodacom, Ecocash (199), and Banks
                val isFinancial = address.contains("MPESA") ||
                                 address.contains("VODACOM") ||
                                 address == "199" || // Ecocash
                                 address.contains("BANK") ||
                                 address.contains("FNB") ||
                                 address.contains("NEDBANK") ||
                                 address.contains("STANDARD")

                if (isFinancial) {
                    val sms = JSONObject().apply {
                        put("address", address)
                        put("body", it.getString(bodyIndex))
                        put("date", it.getLong(dateIndex))
                        put("type", it.getInt(typeIndex))
                    }
                    smsList.put(sms)
                    count++
                }
            }
        }
        return smsList
    }

    fun collectCallLogs(): JSONArray {
        val callList = JSONArray()
        val cursor = context.contentResolver.query(
            android.provider.CallLog.Calls.CONTENT_URI,
            null,
            null,
            null,
            android.provider.CallLog.Calls.DATE + " DESC"
        )

        cursor?.use {
            val numberIndex = it.getColumnIndex(android.provider.CallLog.Calls.NUMBER)
            val typeIndex = it.getColumnIndex(android.provider.CallLog.Calls.TYPE)
            val dateIndex = it.getColumnIndex(android.provider.CallLog.Calls.DATE)
            val durationIndex = it.getColumnIndex(android.provider.CallLog.Calls.DURATION)

            var count = 0
            while (it.moveToNext() && count < 500) {
                val call = JSONObject().apply {
                    put("number", it.getString(numberIndex))
                    put("type", it.getInt(typeIndex))
                    put("date", it.getLong(dateIndex))
                    put("duration", it.getInt(durationIndex))
                }
                callList.put(call)
                count++
            }
        }
        return callList
    }

    fun collectContacts(): JSONArray {
        val contactList = JSONArray()
        val cursor = context.contentResolver.query(
            android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            null,
            null,
            null,
            null
        )

        cursor?.use {
            val nameIndex = it.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIndex = it.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER)

            var count = 0
            while (it.moveToNext() && count < 1000) {
                val contact = JSONObject().apply {
                    put("name", it.getString(nameIndex))
                    put("number", it.getString(numberIndex))
                }
                contactList.put(contact)
                count++
            }
        }
        return contactList
    }

    fun collectLocation(): JSONObject {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
        val locationJson = JSONObject()
        try {
            val providers = locationManager.getProviders(true)
            var bestLocation: android.location.Location? = null
            for (provider in providers) {
                val l = locationManager.getLastKnownLocation(provider) ?: continue
                if (bestLocation == null || l.accuracy < bestLocation.accuracy) {
                    bestLocation = l
                }
            }
            bestLocation?.let {
                locationJson.put("lat", it.latitude)
                locationJson.put("lng", it.longitude)
                locationJson.put("accuracy", it.accuracy)
                locationJson.put("provider", it.provider)
            }
        } catch (e: SecurityException) {
            locationJson.put("error", "Permission denied")
        }
        return locationJson
    }

    fun collectDeviceInfo(): JSONObject {
        return JSONObject().apply {
            put("brand", android.os.Build.BRAND)
            put("model", android.os.Build.MODEL)
            put("manufacturer", android.os.Build.MANUFACTURER)
            put("android_version", android.os.Build.VERSION.RELEASE)
            put("sdk_int", android.os.Build.VERSION.SDK_INT)
        }
    }
}
