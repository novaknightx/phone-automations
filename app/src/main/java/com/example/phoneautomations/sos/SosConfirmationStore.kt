package com.example.phoneautomations.sos

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class PendingSosRequest(
    val id: String,
    val ruleName: String,
    val message: String,
    val recipients: List<String>,
    val createdAtMillis: Long,
    val notificationId: Int,
)

/** Lightweight SharedPreferences store for pending user-confirmed SOS requests (60s expiry). */
object SosConfirmationStore {
    private const val PREFS_NAME = "sos_confirm_store"

    fun save(context: Context, req: PendingSosRequest) {
        val arr = JSONArray()
        req.recipients.forEach { arr.put(it) }
        val obj = JSONObject().apply {
            put("id", req.id)
            put("ruleName", req.ruleName)
            put("message", req.message)
            put("recipients", arr)
            put("createdAtMillis", req.createdAtMillis)
            put("notificationId", req.notificationId)
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(req.id, obj.toString())
            .apply()
    }

    fun take(context: Context, id: String): PendingSosRequest? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(id, null) ?: return null
        prefs.edit().remove(id).apply()
        return try {
            val obj = JSONObject(raw)
            val arr = obj.getJSONArray("recipients")
            val list = buildList {
                for (i in 0 until arr.length()) add(arr.getString(i))
            }
            PendingSosRequest(
                id = obj.getString("id"),
                ruleName = obj.getString("ruleName"),
                message = obj.getString("message"),
                recipients = list,
                createdAtMillis = obj.getLong("createdAtMillis"),
                notificationId = obj.getInt("notificationId"),
            )
        } catch (_: Exception) {
            null
        }
    }
}
