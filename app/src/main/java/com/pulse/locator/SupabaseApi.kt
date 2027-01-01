package com.pulse.locator

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

class SupabaseApi(private val prefs: PrefsManager) {

    private fun isConfigured(): Boolean {
        val url = prefs.supabaseUrl
        val key = prefs.supabaseKey
        return url.startsWith("http") &&
            !url.contains("YOUR_PROJECT_ID") &&
            !key.contains("YOUR_SB_PUBLISHABLE_KEY")
    }

    private fun hashPassword(password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(password.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun request(
        method: String,
        path: String,
        body: String? = null,
        prefer: String? = null
    ): String? {
        if (!isConfigured()) return null
        val fullUrl = "${prefs.supabaseUrl}/rest/v1/$path"
        val conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("apikey", prefs.supabaseKey)
            setRequestProperty("Authorization", "Bearer ${prefs.supabaseKey}")
            setRequestProperty("Content-Type", "application/json")
            if (prefer != null) setRequestProperty("Prefer", prefer)
            if (body != null) doOutput = true
        }
        return try {
            if (body != null) {
                OutputStreamWriter(conn.outputStream).use { it.write(body) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use(BufferedReader::readText)
            if (code in 200..299) text else null
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Registers a brand new account with username, display name, and hashed password.
     */
    suspend fun registerAccount(displayName: String, username: String, password: String): AuthResult =
        withContext(Dispatchers.IO) {
            val cleanUser = username.lowercase().trim().removePrefix("@")
            val cleanName = displayName.trim()
            if (cleanUser.isBlank() || cleanName.isBlank() || password.length < 4) {
                return@withContext AuthResult(false, "Fill in all fields (password min 4 chars).")
            }
            // Check if username already exists
            val existing = findProfileByUsername(cleanUser)
            if (existing != null) {
                return@withContext AuthResult(false, "Username @$cleanUser is already taken. Try Log In instead.")
            }
            val payload = JSONObject().apply {
                put("username", cleanUser)
                put("display_name", cleanName)
                put("password_hash", hashPassword(password))
                put("status", "online")
                put("theme_palette", prefs.themePalette)
                put("dark_mode", prefs.darkMode)
            }
            val resp = request(
                "POST",
                "profiles",
                payload.toString(),
                prefer = "return=representation"
            ) ?: return@withContext AuthResult(false, "Could not create account. Did you add the password_hash column in SQL?")

            try {
                val arr = JSONArray(resp)
                if (arr.length() > 0) {
                    val obj = arr.getJSONObject(0)
                    prefs.userId = obj.optString("id", "")
                    prefs.displayName = obj.optString("display_name", cleanName)
                    prefs.username = obj.optString("username", cleanUser)
                    prefs.status = obj.optString("status", "online")
                    return@withContext AuthResult(true)
                }
            } catch (_: Exception) {}
            AuthResult(false, "Unexpected server response.")
        }

    /**
     * Logs into an existing account by verifying username + SHA-256 password hash.
     */
    suspend fun loginAccount(username: String, password: String): AuthResult =
        withContext(Dispatchers.IO) {
            val cleanUser = username.lowercase().trim().removePrefix("@")
            if (cleanUser.isBlank() || password.isBlank()) {
                return@withContext AuthResult(false, "Enter your username and password.")
            }
            val encoded = URLEncoder.encode(cleanUser, "UTF-8")
            val resp = request(
                "GET",
                "profiles?select=id,username,display_name,password_hash,status,theme_palette,dark_mode&username=eq.$encoded&limit=1"
            ) ?: return@withContext AuthResult(false, "Network error or missing password_hash column.")

            try {
                val arr = JSONArray(resp)
                if (arr.length() == 0) {
                    return@withContext AuthResult(false, "No account found for @$cleanUser.")
                }
                val obj = arr.getJSONObject(0)
                val storedHash = obj.optString("password_hash", "")
                if (storedHash.isBlank() || storedHash != hashPassword(password)) {
                    return@withContext AuthResult(false, "Wrong password for @$cleanUser.")
                }
                prefs.userId = obj.optString("id", "")
                prefs.username = obj.optString("username", cleanUser)
                prefs.displayName = obj.optString("display_name", cleanUser)
                prefs.status = obj.optString("status", "online")
                prefs.themePalette = obj.optString("theme_palette", "sage")
                prefs.darkMode = obj.optBoolean("dark_mode", false)
                return@withContext AuthResult(true)
            } catch (_: Exception) {}
            AuthResult(false, "Login failed.")
        }

    suspend fun upsertProfile(displayName: String, username: String, status: String): Boolean =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().apply {
                put("username", username.lowercase().trim())
                put("display_name", displayName.trim())
                put("status", status)
                put("theme_palette", prefs.themePalette)
                put("dark_mode", prefs.darkMode)
            }
            val resp = request(
                "POST",
                "profiles?on_conflict=username",
                payload.toString(),
                prefer = "resolution=merge-duplicates,return=representation"
            )
            if (resp != null) {
                try {
                    val arr = JSONArray(resp)
                    if (arr.length() > 0) {
                        prefs.userId = arr.getJSONObject(0).optString("id", prefs.userId)
                    }
                    return@withContext true
                } catch (_: Exception) {}
            }
            false
        }

    /**
     * Immediately updates your status ('online' or 'invisible') in BOTH `profiles` and `locations`.
     */
    suspend fun updateStatus(status: String): Boolean = withContext(Dispatchers.IO) {
        if (prefs.userId.isBlank()) return@withContext false
        val profilePatch = JSONObject().apply { put("status", status) }
        val ok1 = request("PATCH", "profiles?id=eq.${prefs.userId}", profilePatch.toString()) != null

        val locPatch = JSONObject().apply { put("status", status) }
        request("PATCH", "locations?user_id=eq.${prefs.userId}", locPatch.toString())
        ok1
    }

    suspend fun findProfileByUsername(username: String): Friend? = withContext(Dispatchers.IO) {
        val clean = username.lowercase().trim().removePrefix("@")
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val resp = request("GET", "profiles?select=username,display_name&username=eq.$encoded&limit=1")
            ?: return@withContext null
        try {
            val arr = JSONArray(resp)
            if (arr.length() > 0) {
                val o = arr.getJSONObject(0)
                return@withContext Friend(
                    name = o.optString("display_name", clean),
                    username = o.optString("username", clean)
                )
            }
        } catch (_: Exception) {}
        null
    }

    suspend fun fetchFriends(): List<Friend> = withContext(Dispatchers.IO) {
        if (prefs.userId.isBlank()) return@withContext emptyList()
        val resp = request("GET", "friends?select=friend_name,friend_username&owner_id=eq.${prefs.userId}")
            ?: return@withContext emptyList()
        val list = mutableListOf<Friend>()
        try {
            val arr = JSONArray(resp)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    Friend(
                        name = o.optString("friend_name"),
                        username = o.optString("friend_username")
                    )
                )
            }
        } catch (_: Exception) {}
        list
    }

    suspend fun addFriend(name: String, username: String): Boolean = withContext(Dispatchers.IO) {
        if (prefs.userId.isBlank()) return@withContext false
        val payload = JSONObject().apply {
            put("owner_id", prefs.userId)
            put("friend_name", name.trim())
            put("friend_username", username.lowercase().trim().removePrefix("@"))
        }
        request(
            "POST",
            "friends?on_conflict=owner_id,friend_username",
            payload.toString(),
            prefer = "resolution=merge-duplicates"
        ) != null
    }
	suspend fun removeFriend(friendUsername: String): Boolean = withContext(Dispatchers.IO) {
        if (prefs.userId.isBlank()) return@withContext false
        val clean = friendUsername.lowercase().trim().removePrefix("@")
        val encoded = URLEncoder.encode(clean, "UTF-8")
        request(
            "DELETE",
            "friends?owner_id=eq.${prefs.userId}&friend_username=eq.$encoded"
        ) != null
    }

    suspend fun pushLocation(lat: Double, lng: Double, status: String): Boolean =
        withContext(Dispatchers.IO) {
            if (prefs.userId.isBlank()) return@withContext false
            val payload = JSONObject().apply {
                put("user_id", prefs.userId)
                put("username", prefs.username)
                put("display_name", prefs.displayName)
                put("lat", lat)
                put("lng", lng)
                put("status", status)
            }
            request(
                "POST",
                "locations?on_conflict=user_id",
                payload.toString(),
                prefer = "resolution=merge-duplicates"
            ) != null
        }

    suspend fun fetchLocations(): List<LiveLocation> = withContext(Dispatchers.IO) {
        val resp = request("GET", "locations?select=*") ?: return@withContext emptyList()
        val list = mutableListOf<LiveLocation>()
        try {
            val arr = JSONArray(resp)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    LiveLocation(
                        userId = o.optString("user_id"),
                        username = o.optString("username"),
                        displayName = o.optString("display_name"),
                        lat = o.optDouble("lat", 0.0),
                        lng = o.optDouble("lng", 0.0),
                        status = o.optString("status", "online")
                    )
                )
            }
        } catch (_: Exception) {}
        list
    }

    suspend fun fetchMessages(): List<ChatMessage> = withContext(Dispatchers.IO) {
        val resp = request("GET", "messages?select=*&order=created_at.asc&limit=50")
            ?: return@withContext emptyList()
        val list = mutableListOf<ChatMessage>()
        try {
            val arr = JSONArray(resp)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    ChatMessage(
                        id = o.optString("id"),
                        senderName = o.optString("sender_name"),
                        senderUsername = o.optString("sender_username"),
                        body = o.optString("body"),
                        createdAt = o.optString("created_at")
                    )
                )
            }
        } catch (_: Exception) {}
        list
    }

    suspend fun sendMessage(body: String): Boolean = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            if (prefs.userId.isNotBlank()) put("sender_id", prefs.userId)
            put("sender_name", prefs.displayName)
            put("sender_username", prefs.username)
            put("body", body)
        }
        request("POST", "messages", payload.toString()) != null
    }

    suspend fun sendWalkieEvent(recipientUsername: String, audioBase64: String?): Boolean =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().apply {
                if (prefs.userId.isNotBlank()) put("sender_id", prefs.userId)
                put("sender_name", prefs.displayName)
                put("recipient_username", recipientUsername)
                if (audioBase64 != null) put("audio_base64", audioBase64)
            }
            request("POST", "walkie_events", payload.toString()) != null
        }

    suspend fun fetchLatestWalkieEvents(): List<WalkieEvent> = withContext(Dispatchers.IO) {
        val resp = request("GET", "walkie_events?select=*&order=created_at.desc&limit=5")
            ?: return@withContext emptyList()
        val list = mutableListOf<WalkieEvent>()
        try {
            val arr = JSONArray(resp)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val audio = if (o.isNull("audio_base64")) null else o.optString("audio_base64")
                list.add(
                    WalkieEvent(
                        id = o.optString("id"),
                        senderName = o.optString("sender_name"),
                        recipientUsername = o.optString("recipient_username", "ALL"),
                        audioBase64 = audio
                    )
                )
            }
        } catch (_: Exception) {}
        list
    }
}
