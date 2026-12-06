package com.gallerybridge.sender

import android.app.*
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import com.gallerybridge.common.SecureSocket
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.util.Base64

class SenderService : Service() {
    private var socket: SecureSocket? = null
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channel="gallerybridge"
        if (Build.VERSION.SDK_INT >= 26) { val nm=getSystemService(NotificationManager::class.java); nm.createNotificationChannel(NotificationChannel(channel,"GalleryBridge",NotificationManager.IMPORTANCE_LOW)) }
        startForeground(10, NotificationCompat.Builder(this,channel).setSmallIcon(android.R.drawable.ic_menu_gallery).setContentTitle("GalleryBridge is available").setContentText("Waiting for a request from your receiver phone").setOngoing(true).build())
        val code=intent?.getStringExtra("secret") ?: return START_NOT_STICKY
        val relay=intent.getStringExtra("relay") ?: return START_NOT_STICKY
        socket?.close()
        socket=SecureSocket(relay,code,{ msg -> handle(msg) },{ })
        socket?.connect()
        return START_STICKY
    }
    private fun handle(msg: JSONObject) { when(msg.optString("type")) {
        "list" -> socket?.send(JSONObject().put("type","items").put("items",gallery()).toString())
        "get" -> sendFile(msg.optString("uri"),msg.optString("id"))
    } }
    private fun gallery(): JSONArray {
        val out=JSONArray(); val collection=MediaStore.Files.getContentUri("external")
        val projection=arrayOf(MediaStore.Files.FileColumns._ID,MediaStore.Files.FileColumns.DISPLAY_NAME,MediaStore.Files.FileColumns.MIME_TYPE,MediaStore.Files.FileColumns.SIZE,MediaStore.Files.FileColumns.MEDIA_TYPE)
        val selection="${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
        val args=arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString())
        contentResolver.query(collection,projection,selection,args,"${MediaStore.Files.FileColumns.DATE_ADDED} DESC")?.use { c ->
            val id=c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID); val name=c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME); val mime=c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE); val size=c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
            while(c.moveToNext()) { val mediaId=c.getLong(id); out.put(JSONObject().put("id",mediaId.toString()).put("name",c.getString(name) ?: "Media").put("mime",c.getString(mime) ?: "application/octet-stream").put("size",c.getLong(size)).put("uri",Uri.withAppendedPath(collection,mediaId.toString()).toString())) }
        }; return out
    }
    private fun sendFile(uriText:String, requestId:String) {
        Thread { try {
            contentResolver.openInputStream(Uri.parse(uriText))?.use { input ->
                val buf=ByteArray(24*1024); var seq=0; BufferedInputStream(input).use { stream ->
                    while(true) { val n=stream.read(buf); if(n<0) break; socket?.waitUntilWritable(); val chunk=Base64.getEncoder().encodeToString(buf.copyOf(n)); socket?.send(JSONObject().put("type","chunk").put("id",requestId).put("seq",seq++).put("data",chunk).toString()) }
                }
                socket?.send(JSONObject().put("type","done").put("id",requestId).toString())
            }
        } catch(e:Exception) { socket?.send(JSONObject().put("type","error").put("id",requestId).put("message","Could not read that file").toString()) } }.start()
    }
    override fun onDestroy() { socket?.close(); super.onDestroy() }
}
