package com.softwiredtech.dashpilot.api

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Home Assistant webhooks bound to multi-finger taps on the car's screen.
 *
 * A Home Assistant webhook trigger URL (https://<host>/api/webhook/<id>) is a bearer secret: anyone holding it can
 * fire the automation. So the URL is:
 *  - accepted only over https, with the /api/webhook/<id> path and no user info, query or fragment;
 *  - stored encrypted with an AES-GCM key held in the Android Keystore (the key never leaves it), in its own prefs
 *    file that is excluded from cloud backup and device transfer (res/xml/backup_rules.xml,
 *    data_extraction_rules.xml);
 *  - shown masked after it is saved, and never sent to the DashKit (the tap is detected in the app from the CAN
 *    stream; the DashKit's own slot for that finger count is cleared).
 * The request body carries only the finger count.
 */
object HomeAssistantWebhooks {
    /** The pseudo control id a finger binding uses for "Home Assistant webhook". */
    const val CONTROL_ID = "home_assistant"

    /** Finger counts that can call a webhook. 5 is left off: a 5-finger hold is the DashKit's factory reset. */
    val FINGER_COUNTS = 3..4

    private const val TAG = "HAWebhook"
    private const val PREFS = "ha_webhooks"
    private const val KEY_ALIAS = "dashpilot_ha_webhooks"
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    data class Saved(val label: String, val maskedUrl: String)

    sealed class Result {
        data class Sent(val code: Int) : Result()
        data class HttpError(val code: Int) : Result()
        data class Failed(val reason: String) : Result()
        object NotSet : Result()
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            // A redirect could send the request somewhere other than the host the user entered.
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .build()
    }

    /** The normalized URL when [raw] is a valid Home Assistant webhook URL, else null. */
    fun validate(raw: String): HttpUrl? {
        val url = raw.trim().toHttpUrlOrNull() ?: return null
        if (!url.isHttps) return null
        if (url.username.isNotEmpty() || url.password.isNotEmpty()) return null
        if (url.query != null || url.fragment != null) return null
        val segments = url.pathSegments
        if (segments.size != 3 || segments[0] != "api" || segments[1] != "webhook") return null
        if (segments[2].isBlank()) return null
        return url
    }

    /** https://host/api/webhook/••••1a2b: enough to tell webhooks apart without showing the secret. */
    fun mask(url: HttpUrl): String {
        val id = url.pathSegments[2]
        val tail = if (id.length > 8) id.takeLast(4) else ""
        val port = if (url.port != 443) ":${url.port}" else ""
        return "https://${url.host}$port/api/webhook/••••$tail"
    }

    fun saved(context: Context, fingers: Int): Saved? {
        val url = load(context, fingers) ?: return null
        val label = prefs(context).getString(labelKey(fingers), null).orEmpty()
        return Saved(label, mask(url))
    }

    /** Encrypts and stores [url] for [fingers]. False if it is not a valid webhook URL or encryption failed. */
    fun save(context: Context, fingers: Int, label: String, url: String): Boolean {
        val valid = validate(url) ?: return false
        val sealed = try {
            encrypt(valid.toString())
        } catch (e: Exception) {
            Log.w(TAG, "encrypt failed: ${e.javaClass.simpleName}")
            return false
        }
        prefs(context).edit()
            .putString(urlKey(fingers), sealed)
            .putString(labelKey(fingers), label.trim().take(40))
            .apply()
        return true
    }

    fun clear(context: Context, fingers: Int) {
        prefs(context).edit().remove(urlKey(fingers)).remove(labelKey(fingers)).apply()
    }

    /** Moves a stored webhook to another finger count (the binding's count was changed). */
    fun move(context: Context, from: Int, to: Int) {
        if (from == to) return
        val p = prefs(context)
        val sealed = p.getString(urlKey(from), null)
        val label = p.getString(labelKey(from), null)
        val edit = p.edit().remove(urlKey(from)).remove(labelKey(from)).remove(urlKey(to)).remove(labelKey(to))
        if (sealed != null) edit.putString(urlKey(to), sealed)
        if (label != null) edit.putString(labelKey(to), label)
        edit.apply()
    }

    /** POSTs {"source":"dashpilot","fingers":N} to the webhook stored for [fingers]. One attempt, no retries. */
    suspend fun fire(context: Context, fingers: Int): Result = withContext(Dispatchers.IO) {
        val url = load(context, fingers) ?: return@withContext Result.NotSet
        val body = """{"source":"dashpilot","fingers":$fingers}"""
            .toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url(url).post(body).build()
        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) Result.Sent(response.code) else Result.HttpError(response.code)
            }
        } catch (e: Exception) {
            // Never log the URL: it is the secret.
            Log.w(TAG, "webhook for $fingers fingers failed: ${e.javaClass.simpleName}")
            Result.Failed(e.javaClass.simpleName)
        }
    }

    private fun load(context: Context, fingers: Int): HttpUrl? {
        val sealed = prefs(context).getString(urlKey(fingers), null) ?: return null
        val plain = try {
            decrypt(sealed)
        } catch (e: Exception) {
            // The Keystore key is gone (app data restored to another phone, key invalidated): treat as not set.
            Log.w(TAG, "decrypt failed: ${e.javaClass.simpleName}")
            return null
        }
        return validate(plain)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun urlKey(fingers: Int) = "url_$fingers"
    private fun labelKey(fingers: Int) = "label_$fingers"

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val sealed = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + sealed, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        require(bytes.size > GCM_IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            key(),
            GCMParameterSpec(GCM_TAG_BITS, bytes, 0, GCM_IV_BYTES)
        )
        val plain = cipher.doFinal(bytes, GCM_IV_BYTES, bytes.size - GCM_IV_BYTES)
        return String(plain, Charsets.UTF_8)
    }
}
