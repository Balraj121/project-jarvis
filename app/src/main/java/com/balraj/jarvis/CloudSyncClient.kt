package com.balraj.jarvis

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class CloudRoutine(val tasks: List<String>, val updatedAt: Long)

class CloudSyncClient(private val apiKey: String, private val projectId: String) {
    private var idToken: String? = null
    private var userId: String? = null

    fun createAccount(email: String, password: String): String {
        val result = authRequest(
            "accounts:signUp",
            JSONObject().put("email", email).put("password", password).put("returnSecureToken", true)
        )
        acceptAuth(result)
        return userId!!
    }

    fun signIn(email: String, password: String): String {
        val result = authRequest(
            "accounts:signInWithPassword",
            JSONObject().put("email", email).put("password", password).put("returnSecureToken", true)
        )
        acceptAuth(result)
        return userId!!
    }

    private fun acceptAuth(result: JSONObject) {
        idToken = result.optString("idToken").takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Firebase did not return an authentication token.")
        userId = result.optString("localId").takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Firebase did not return a user ID.")
    }

    private fun authRequest(endpoint: String, body: JSONObject): JSONObject {
        val url = "https://identitytoolkit.googleapis.com/v1/$endpoint?key=" +
            URLEncoder.encode(apiKey, "UTF-8")
        return request(url, "POST", body, null)
    }

    fun syncRoutine(dateKey: String, localTasks: List<String>, localUpdatedAt: Long): CloudRoutine {
        val uid = userId ?: throw IllegalStateException("Sign in to your cloud account first.")
        val token = idToken ?: throw IllegalStateException("Cloud session has expired. Sign in again.")
        val path = "users/$uid/routines/$dateKey"
        val url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents/$path"
        val cloud = try {
            val response = request(url, "GET", null, token)
            val fields = response.optJSONObject("fields")
            val taskValues = fields?.optJSONObject("tasks")?.optJSONObject("arrayValue")?.optJSONArray("values")
            val tasks = mutableListOf<String>()
            if (taskValues != null) {
                for (i in 0 until taskValues.length()) {
                    taskValues.optJSONObject(i)?.optString("stringValue")?.let { tasks.add(it) }
                }
            }
            val timestamp = fields?.optJSONObject("updatedAt")?.optString("timestampValue").orEmpty()
            CloudRoutine(tasks, parseTimestamp(timestamp))
        } catch (e: CloudHttpException) {
            if (e.statusCode == 404) null else throw e
        }

        if (cloud == null) {
            if (localTasks.isNotEmpty()) writeRoutine(url, token, localTasks)
            return CloudRoutine(localTasks, if (localTasks.isNotEmpty()) System.currentTimeMillis() else localUpdatedAt)
        }

        if (localUpdatedAt > cloud.updatedAt) {
            writeRoutine(url, token, localTasks)
            return CloudRoutine(localTasks, System.currentTimeMillis())
        }
        return cloud
    }

    private fun writeRoutine(url: String, token: String, tasks: List<String>) {
        val values = JSONArray()
        tasks.forEach { values.put(JSONObject().put("stringValue", it)) }
        val fields = JSONObject()
            .put("tasks", JSONObject().put("arrayValue", JSONObject().put("values", values)))
            .put("updatedAt", JSONObject().put("timestampValue", formatTimestamp(System.currentTimeMillis())))
        val patchUrl = "$url?updateMask.fieldPaths=tasks&updateMask.fieldPaths=updatedAt"
        request(patchUrl, "PATCH", JSONObject().put("fields", fields), token)
    }

    private fun request(url: String, method: String, body: JSONObject?, token: String?): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection)
        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.setRequestProperty("Accept", "application/json")
        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        if (!token.isNullOrBlank()) connection.setRequestProperty("Authorization", "Bearer $token")
        try {
            if (body != null) connection.outputStream.use {
                it.write(body.toString().toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val message = try {
                    JSONObject(raw).optJSONObject("error")?.optString("message")
                } catch (_: Exception) { null }
                throw CloudHttpException(code, message?.takeIf { it.isNotBlank() }
                    ?: "Cloud request failed (HTTP $code).")
            }
            return if (raw.isBlank()) JSONObject() else JSONObject(raw)
        } finally {
            connection.disconnect()
        }
    }

    private fun formatTimestamp(time: Long): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date(time))
    }

    private fun parseTimestamp(value: String): Long {
        if (value.isBlank()) return 0L
        return try {
            var normalized = value
            if (normalized.endsWith("Z") && !normalized.contains(".")) {
                normalized = normalized.dropLast(1) + ".000Z"
            } else if (normalized.matches(Regex(".*\\.\\d{1,2}Z$"))) {
                val fraction = normalized.substringAfterLast(".").dropLast(1).padEnd(3, '0')
                normalized = normalized.substringBeforeLast(".") + ".$fraction" + "Z"
            } else if (normalized.matches(Regex(".*\\.\\d{4,}Z$"))) {
                val fraction = normalized.substringAfterLast(".").dropLast(1).take(3)
                normalized = normalized.substringBeforeLast(".") + ".$fraction" + "Z"
            }
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            format.timeZone = TimeZone.getTimeZone("UTC")
            format.parse(normalized)?.time ?: 0L
        } catch (_: Exception) { 0L }
    }

    private class CloudHttpException(val statusCode: Int, message: String) : Exception(message)
}
