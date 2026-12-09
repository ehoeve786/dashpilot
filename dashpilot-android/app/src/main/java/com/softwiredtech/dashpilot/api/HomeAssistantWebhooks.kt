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
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Home Assistant webhooks: set up in Commands > Controls (Home Assistant section), then offered as actions for
 * 3-, 4- and 5-finger taps in Commands > Multi-touch. A binding's control id is "ha:<hook id>".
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
    /** Binding control ids for a webhook start with this; the rest is the hook id. */
    const val CONTROL_PREFIX = "ha:"

    /** The single-webhook binding id used by the first build; migrated to a named hook on load. */
    const val LEGACY_CONTROL_ID = "home_assistant"

    /** Finger counts that can call a webhook. A 5-finger hold long enough is also the DashKit's factory reset. */
    val FINGER_COUNTS = 3..5

    private const val TAG = "HAWebhook"
    private const val PREFS = "ha_webhooks"
    private const val KEY_IDS = "ids"
    private const val KEY_ALIAS = "dashpilot_ha_webhooks"
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val MAX_LABEL = 40

    data class Hook(val id: String, val label: String, val maskedUrl: String)

    sealed class Result {
        data class Sent(val code: Int) : Result()
        data class HttpError(val code: Int) : Result()
        data class Failed(val reason: String) : Result()
        object NotSet : Result()
    }

    fun controlId(hookId: String) = CONTROL_PREFIX + hookId
    fun hookIdOf(controlId: String?): String? =
        controlId?.takeIf { it.startsWith(CONTROL_PREFIX) }?.removePrefix(CONTROL_PREFIX)?.takeIf { it.isNotEmpty() }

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

    /** Saved hooks in the order they were added. A hook whose URL no longer decrypts is listed as not set. */
    fun list(context: Context): List<Hook> {
        val p = prefs(context)
        return ids(context).map { id ->
            Hook(id, p.getString(labelKey(id), null).orEmpty(), load(context, id)?.let(::mask).orEmpty())
        }
    }

    /** Encrypts and stores a new hook. Its id, or null if [url] is not a valid webhook URL or encryption failed. */
    fun add(context: Context, label: String, url: String): String? {
        val sealed = seal(url) ?: return null
        val id = newId(context)
        prefs(context).edit()
            .putString(urlKey(id), sealed)
            .putString(labelKey(id), label.trim().take(MAX_LABEL))
            .putString(KEY_IDS, (ids(context) + id).joinToString(","))
            .apply()
        return id
    }

    /** Renames a hook, and replaces its URL when [url] is not blank. False if the new URL is not valid. */
    fun update(context: Context, id: String, label: String, url: String): Boolean {
        if (id !in ids(context)) return false
        val edit = prefs(context).edit().putString(labelKey(id), label.trim().take(MAX_LABEL))
        if (url.isNotBlank()) {
            val sealed = seal(url) ?: return false
            edit.putString(urlKey(id), sealed)
        }
        edit.apply()
        return true
    }

    fun delete(context: Context, id: String) {
        prefs(context).edit()
            .remove(urlKey(id))
            .remove(labelKey(id))
            .putString(KEY_IDS, (ids(context) - id).joinToString(","))
            .apply()
    }

    /**
     * The first build stored one URL per finger count (keys url_3 / label_3). Turns it into a named hook and
     * returns its id, or null when there is nothing to migrate.
     */
    fun migrateLegacy(context: Context, fingers: Int): String? {
        val p = prefs(context)
        val sealed = p.getString("url_$fingers", null) ?: return null
        val label = p.getString("label_$fingers", null).orEmpty()
        val id = newId(context)
        p.edit()
            .remove("url_$fingers")
            .remove("label_$fingers")
            .putString(urlKey(id), sealed)
            .putString(labelKey(id), label)
            .putString(KEY_IDS, (ids(context) + id).joinToString(","))
            .apply()
        return id
    }

    /**
     * POSTs {"source":"dashpilot","fingers":N} (or {"source":"dashpilot","test":true} for the Test button) to the
     * hook. One attempt, no retries.
     */
    suspend fun fire(context: Context, id: String, fingers: Int?): Result = withContext(Dispatchers.IO) {
        val url = load(context, id) ?: return@withContext Result.NotSet
        val json = if (fingers != null) """{"source":"dashpilot","fingers":$fingers}"""
        else """{"source":"dashpilot","test":true}"""
        val request = Request.Builder().url(url).post(json.toRequestBody("application/json".toMediaType())).build()
        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) Result.Sent(response.code) else Result.HttpError(response.code)
            }
        } catch (e: Exception) {
            // Never log the URL: it is the secret.
            Log.w(TAG, "webhook call failed: ${e.javaClass.simpleName}")
            Result.Failed(e.javaClass.simpleName)
        }
    }

    private fun seal(url: String): String? {
        val valid = validate(url) ?: return null
        return try {
            encrypt(valid.toString())
        } catch (e: Exception) {
            Log.w(TAG, "encrypt failed: ${e.javaClass.simpleName}")
            null
        }
    }

    private fun load(context: Context, id: String): HttpUrl? {
        val sealed = prefs(context).getString(urlKey(id), null) ?: return null
        val plain = try {
            decrypt(sealed)
        } catch (e: Exception) {
            // The Keystore key is gone (app data restored to another phone, key invalidated): treat as not set.
            Log.w(TAG, "decrypt failed: ${e.javaClass.simpleName}")
            return null
        }
        return validate(plain)
    }

    private fun ids(context: Context): List<String> =
        prefs(context).getString(KEY_IDS, null).orEmpty().split(',').filter { it.isNotBlank() }

    private fun newId(context: Context): String {
        val existing = ids(context).toSet()
        val random = SecureRandom()
        while (true) {
            val id = "%08x".format(random.nextInt())
            if (id !in existing) return id
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun urlKey(id: String) = "hook_url_$id"
    private fun labelKey(id: String) = "hook_label_$id"

    // The Keystore lookup is a binder call: once per process, not once per hook.
    @Volatile private var cachedKey: SecretKey? = null

    @Synchronized
    private fun key(): SecretKey = cachedKey ?: loadKey().also { cachedKey = it }

    private fun loadKey(): SecretKey {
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
