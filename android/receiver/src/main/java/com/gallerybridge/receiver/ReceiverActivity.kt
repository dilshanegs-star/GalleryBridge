package com.gallerybridge.receiver

import android.app.Activity
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.*
import com.gallerybridge.common.SecureSocket
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.util.Base64

class ReceiverActivity : Activity() {
    private lateinit var secret: EditText; private lateinit var relay: EditText; private lateinit var status: TextView; private lateinit var items: LinearLayout
    private var socket: SecureSocket?=null
    private val downloads=mutableMapOf<String,OutputStream>()
    private val pendingUris=mutableMapOf<String,Uri>()
    override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState)
        val root=LinearLayout(this).apply { orientation=1; setPadding(24,32,24,24) }
        root.addView(TextView(this).apply { text="GalleryBridge Receiver"; textSize=26f })
        root.addView(TextView(this).apply { text="Create a strong secret, share it privately with the person setting up the home phone, then connect."; textSize=15f; setPadding(0,10,0,12) })
        secret=EditText(this).apply { hint="Pairing secret (use 24+ random characters)"; isSingleLine=true }
        relay=EditText(this).apply { hint="Relay address (wss://...)"; setText("wss://gallerybridge.dilshanegs.workers.dev"); isSingleLine=true }
        status=TextView(this).apply { text="Not connected"; setPadding(0,10,0,10) }
        val generate=Button(this).apply { text="Generate pairing secret"; setOnClickListener { secret.setText(java.util.UUID.randomUUID().toString().replace("-","")) } }
        val connect=Button(this).apply { text="Connect"; setOnClickListener { connect() } }
        val refresh=Button(this).apply { text="Browse home gallery"; setOnClickListener { socket?.send(JSONObject().put("type","list").toString()) } }
        items=LinearLayout(this).apply { orientation=1 }
        root.addView(secret); root.addView(generate); root.addView(relay); root.addView(connect); root.addView(refresh); root.addView(status); root.addView(ScrollView(this).apply { addView(items) }); setContentView(root)
    }
    private fun connect() { val s=secret.text.toString(); val r=relay.text.toString()
        if(s.length<24 || r.contains("YOUR-RELAY")) { status.text="Enter the shared secret and your deployed relay address."; return }
        socket?.close(); socket=SecureSocket(r,s,{ msg -> runOnUiThread { handle(msg) } },{ state -> runOnUiThread { status.text=state } }); socket?.connect()
    }
    private fun handle(msg:JSONObject) { when(msg.optString("type")) {
        "items" -> showItems(msg.optJSONArray("items") ?: JSONArray())
        "chunk" -> { val id=msg.optString("id"); downloads[id]?.write(Base64.getDecoder().decode(msg.getString("data"))) }
        "done" -> { val id=msg.optString("id"); downloads.remove(id)?.use { it.flush(); it.close() }; pendingUris.remove(id)?.let { uri -> contentResolver.update(uri,ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING,0) },null,null) }; status.text="Download saved to your gallery." }
        "error" -> status.text=msg.optString("message")
    } }
    private fun showItems(a:JSONArray) { items.removeAllViews(); status.text="${a.length()} items. Tap Download beside a file."; for(i in 0 until a.length()) { val o=a.getJSONObject(i); val button=Button(this).apply { text="${o.optString("name")}  ·  ${o.optLong("size")/1024} KB  ·  Download"; setOnClickListener { try { val id=java.util.UUID.randomUUID().toString(); downloads[id]=createDownload(id,o.optString("name","photo-$i"),o.optString("mime","application/octet-stream")); socket?.send(JSONObject().put("type","get").put("uri",o.getString("uri")).put("id",id).toString()); status.text="Downloading ${o.optString("name")}" } catch(e:Exception) { status.text="Could not create the download file." } } }; items.addView(button) } }
    private fun createDownload(id:String,name:String,mime:String):OutputStream {
        if(Build.VERSION.SDK_INT>=29) {
            val safeName=name.replace("/","_").replace("\\\\","_")
            val image=mime.startsWith("image/"); val collection=if(image) MediaStore.Images.Media.EXTERNAL_CONTENT_URI else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            val folder=if(image) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_MOVIES
            val values=ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME,safeName); put(MediaStore.MediaColumns.MIME_TYPE,mime); put(MediaStore.MediaColumns.RELATIVE_PATH,"$folder/GalleryBridge"); put(MediaStore.MediaColumns.IS_PENDING,1) }
            val uri=contentResolver.insert(collection,values) ?: throw IllegalStateException("insert failed")
            pendingUris[id]=uri
            return contentResolver.openOutputStream(uri,"w") ?: throw IllegalStateException("open failed")
        }
        return java.io.FileOutputStream(File(getExternalFilesDir(null),name.replace("/","_")))
    }
    override fun onDestroy() { socket?.close(); super.onDestroy() }
}
