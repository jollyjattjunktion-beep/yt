package com.preetsports.voicestudio

import android.app.Activity
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import org.json.JSONObject
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val baseUrl = "https://yt-25zl.onrender.com"
    private var referenceUri: Uri? = null
    private var player: MediaPlayer? = null
    private lateinit var status: TextView
    private lateinit var textInput: EditText
    private lateinit var transcript: EditText
    private lateinit var pickButton: Button
    private lateinit var generateButton: Button
    private lateinit var playButton: Button
    private var wavBytes: ByteArray? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(7,21,34)
        window.navigationBarColor = android.graphics.Color.rgb(7,21,34)
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(28,28,28,28); setBackgroundColor(android.graphics.Color.rgb(7,21,34)) }
        val title = TextView(this).apply { text="PREET VOICE STUDIO"; textSize=25f; setTextColor(0xffffc86b.toInt()); gravity=Gravity.CENTER; setPadding(0,12,0,22) }
        root.addView(title)
        root.addView(TextView(this).apply { text="Reference voice recording"; textSize=18f; setTextColor(-1) })
        pickButton=Button(this).apply { text="Choose your reference MP3 / WAV" }
        root.addView(pickButton)
        pickButton.setOnClickListener { val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type="audio/*"; addCategory(Intent.CATEGORY_OPENABLE) }; startActivityForResult(i,10) }
        transcript=EditText(this).apply { hint="Reference transcript (optional)"; setTextColor(-1); setHintTextColor(0xffaebdca.toInt()) }
        root.addView(transcript, ViewGroup.LayoutParams(-1,ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(TextView(this).apply { text="Text to speak · Hindi / Punjabi / Roman Hinglish"; textSize=18f; setTextColor(-1); setPadding(0,22,0,8) })
        textInput=EditText(this).apply { hint="Namaskar doston, swagat hai..."; minLines=6; gravity=Gravity.TOP; setTextColor(-1); setHintTextColor(0xffaebdca.toInt()); setBackgroundColor(0xff11283c.toInt()) }
        root.addView(textInput, LinearLayout.LayoutParams(-1,0,1f))
        generateButton=Button(this).apply { text="Generate cloned voice" }
        root.addView(generateButton)
        playButton=Button(this).apply { text="Play generated audio"; isEnabled=false }
        root.addView(playButton)
        status=TextView(this).apply { text="Choose the voice recording you uploaded, then enter text."; textSize=14f; setTextColor(0xffd5e1ed.toInt()); setPadding(0,18,0,10) }
        root.addView(status)
        setContentView(root)
        generateButton.setOnClickListener { generate() }
        playButton.setOnClickListener { playAudio() }
    }

    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode==10 && resultCode==Activity.RESULT_OK) {
            referenceUri=data?.data
            referenceUri?.let { contentResolver.takePersistableUriPermission(it,Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            status.text="Reference voice selected. It will be used for this generation."
        }
    }

    private fun generate() {
        val uri=referenceUri ?: run { status.text="Please choose the uploaded reference audio first."; return }
        val spoken=textInput.text.toString().trim()
        if(spoken.isEmpty()) { status.text="Enter text to speak."; return }
        generateButton.isEnabled=false; status.text="Connecting to the voice server…"
        thread {
            try {
                val boundary="----PreetVoice"+UUID.randomUUID().toString().replace("-","")
                val conn=(URL("$baseUrl/api/voice/generate").openConnection() as HttpURLConnection).apply {
                    requestMethod="POST"; doOutput=true; connectTimeout=30000; readTimeout=600000
                    setRequestProperty("Content-Type","multipart/form-data; boundary=$boundary")
                }
                val out=conn.outputStream
                fun field(name:String,value:String) { out.write("--$boundary\r\n".toByteArray()); out.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n".toByteArray()); out.write(value.toByteArray(Charsets.UTF_8)); out.write("\r\n".toByteArray()) }
                field("text",spoken); field("reference_transcript",transcript.text.toString())
                out.write("--$boundary\r\n".toByteArray())
                out.write("Content-Disposition: form-data; name=\"reference_audio\"; filename=\"preet-reference.mp3\"\r\n".toByteArray())
                out.write("Content-Type: application/octet-stream\r\n\r\n".toByteArray())
                contentResolver.openInputStream(uri)!!.use { it.copyTo(out) }
                out.write("\r\n--$boundary--\r\n".toByteArray()); out.flush(); out.close()
                val code=conn.responseCode
                val body=(if(code in 200..299) conn.inputStream else conn.errorStream).bufferedReader().use { it.readText() }
                if(code !in 200..299) throw Exception(body)
                val rel=Regex("\"download_url\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.get(1) ?: throw Exception("No audio URL in response")
                val audioConn=URL(baseUrl+rel).openConnection() as HttpURLConnection
                wavBytes=audioConn.inputStream.use { it.readBytes() }
                runOnUiThread { status.text="Voice generated successfully · WAV ready."; playButton.isEnabled=true; generateButton.isEnabled=true }
            } catch(e:Exception) {
                val raw = e.message ?: "Unknown error"
                val detail = try { JSONObject(raw).optString("detail", raw) } catch (_: Exception) { raw }
                runOnUiThread {
                    status.text = "Generation failed: $detail\\nThe app is connected, but the voice model server is not ready."
                    generateButton.isEnabled = true
                }
            }
        }
    }

    private fun playAudio() {
        val bytes=wavBytes ?: return
        try {
            val file=java.io.File(cacheDir,"preet-output.wav"); file.writeBytes(bytes)
            player?.release(); player=MediaPlayer().apply { setDataSource(file.absolutePath); prepare(); start() }
            status.text="Playing generated voice. Use the share button in Android file manager to save the WAV from app storage is not yet available."
        } catch(e:Exception) { status.text="Playback error: "+e.message }
    }
    override fun onDestroy() { player?.release(); super.onDestroy() }
}