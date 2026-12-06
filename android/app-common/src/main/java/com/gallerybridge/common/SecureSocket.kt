package com.gallerybridge.common

import android.util.Base64
import android.os.Handler
import android.os.Looper
import okhttp3.*
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Small encrypted JSON transport. The relay sees only E: ciphertext envelopes. */
class SecureSocket(private val relay: String, private val secret: String,
                   private val onJson: (JSONObject) -> Unit,
                   private val onState: (String) -> Unit) {
    private val client = OkHttpClient()
    private var ws: WebSocket? = null
    private val handler = Handler(Looper.getMainLooper())
    private val heartbeat = object : Runnable {
        override fun run() {
            if (ws != null) {
                send(JSONObject().put("type", "keepalive").toString())
                handler.postDelayed(this, 4 * 60 * 1000L)
            }
        }
    }
    private val key = SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(secret.toByteArray()), "AES")

    fun connect() {
        val url = relay.trimEnd('/') + "/ws"
        ws = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                ws = webSocket
                onState("Connected")
                val room = MessageDigest.getInstance("SHA-256").digest(secret.toByteArray())
                    .joinToString("") { "%02x".format(it) }
                ws?.send(JSONObject().put("type", "join").put("room", room).toString())
                handler.removeCallbacks(heartbeat)
                handler.postDelayed(heartbeat, 4 * 60 * 1000L)
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (text.startsWith("E:")) runCatching { onJson(JSONObject(decrypt(text.drop(2)))) }
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { onState("Disconnected") }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { onState("Connection failed: ${t.message ?: "network error"}") }
        })
    }

    fun send(plainJson: String) {
        val nonce = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, nonce))
        val encrypted = nonce + cipher.doFinal(plainJson.toByteArray())
        ws?.send("E:" + Base64.encodeToString(encrypted, Base64.NO_WRAP))
    }

    fun waitUntilWritable() {
        while ((ws?.queueSize() ?: 0L) > 2L * 1024L * 1024L) Thread.sleep(25)
    }

    private fun decrypt(encoded: String): String {
        val all = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, all, 0, 12))
        return String(cipher.doFinal(all, 12, all.size - 12))
    }
    fun close() { handler.removeCallbacks(heartbeat); ws?.close(1000, "closed"); ws = null; client.dispatcher.executorService.shutdown() }
}
