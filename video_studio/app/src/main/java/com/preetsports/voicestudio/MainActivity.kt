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
    private var referenceUri: Uri? = null
    private var player: MediaPlayer? = null
    private lateinit var status: TextView
    private lateinit var endpointInput: EditText
    private lateinit var textInput: EditText
    private lateinit var transcript: EditText
    private lateinit var generateButton: Button
    private lateinit var playButton: Button
    private lateinit var saveButton: Button
    private var wavBytes: ByteArray? = null

    private val prefs by lazy { getSharedPreferences("preet_voice", MODE_PRIVATE) }
    private val baseUrl: String
        get() = endpointInput.text.toString().trim().trimEnd('/')

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(7,21,34)
        window.navigationBarColor = android.graphics.Color.rgb(7,21,34)
        val root = LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(28,24,28,24)
            setBackgroundColor(android.graphics.Color.rgb(7,21,34))
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        val title = TextView(this).apply {
            text="PREET VOICE STUDIO"; textSize=25f
            setTextColor(0xffffc86b.toInt()); gravity=Gravity.CENTER
            setPadding(0,12,0,22)
        }
        content.addView(title)

        content.addView(label("OmniVoice server URL"))
        endpointInput = EditText(this).apply {
            setSingleLine(true); textSize=14f
            setTextColor(-1); setHintTextColor(0xffaebdca.toInt())
            hint="https://your-voice-server.example"
            setText(prefs.getString("server_url","https://yt-25zl.onrender.com"))
            setBackgroundColor(0xff11283c.toInt())
        }
        content.addView(endpointInput, matchWrap())
        val serverRow=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        val saveServer=Button(this).apply { text="Save server" }
        val checkServer=Button(this).apply { text="Check server" }
        serverRow.addView(saveServer, LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f))
        serverRow.addView(checkServer, LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f))
        content.addView(serverRow)
        saveServer.setOnClickListener {
            val url=baseUrl
            if (!url.startsWith("https://") && !url.startsWith("http://")) {
                status.text="Enter a valid server URL beginning with https:// or http://"; return@setOnClickListener
            }
            prefs.edit().putString("server_url",url).apply()
            status.text="Server address saved."
        }
        checkServer.setOnClickListener { checkServer() }

        content.addView(label("Reference voice recording"))
        val pick=Button(this).apply { text="Choose your reference MP3 / WAV" }
        content.addView(pick)
        pick.setOnClickListener {
            val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type="audio/*"; addCategory(Intent.CATEGORY_OPENABLE)
            }
            startActivityForResult(i,10)
        }
        transcript=EditText(this).apply {
            hint="Reference transcript (optional)"; setTextColor(-1)
            setHintTextColor(0xffaebdca.toInt())
        }
        content.addView(transcript,matchWrap())
        content.addView(label("Text to speak · Hindi / Punjabi / Roman Hinglish"))
        textInput=EditText(this).apply {
            hint="Namaskar doston, swagat hai..."; minLines=6
            gravity=Gravity.TOP; setTextColor(-1)
            setHintTextColor(0xffaebdca.toInt())
            setBackgroundColor(0xff11283c.toInt())
        }
        content.addView(textInput,LinearLayout.LayoutParams(-1,260))
        generateButton=Button(this).apply { text="Generate cloned voice" }
        content.addView(generateButton)
        playButton=Button(this).apply { text="Play generated audio"; isEnabled=false }
        content.addView(playButton)
        saveButton=Button(this).apply { text="Save WAV to phone"; isEnabled=false }
        content.addView(saveButton)
        status=TextView(this).apply {
            text="Choose your reference recording and enter text."
            textSize=14f; setTextColor(0xffd5e1ed.toInt()); setPadding(0,18,0,10)
        }
        content.addView(status)
        scroll.addView(content)
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        setContentView(root)

        generateButton.setOnClickListener { generate() }
        playButton.setOnClickListener { playAudio() }
        saveButton.setOnClickListener {
            if (wavBytes == null) return@setOnClickListener
            val i=Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type="audio/wav"
                putExtra(Intent.EXTRA_TITLE,"preet-voice-output.wav")
            }
            startActivityForResult(i,11)
        }
    }

    private fun label(value:String)=TextView(this).apply {
        text=value; textSize=17f; setTextColor(-1); setPadding(0,18,0,7)
    }
    private fun matchWrap()=LinearLayout.LayoutParams(-1,ViewGroup.LayoutParams.WRAP_CONTENT)

    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=Activity.RESULT_OK || data?.data==null) return
        if(requestCode==10) {
            referenceUri=data.data
            try { contentResolver.takePersistableUriPermission(data.data!!,Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_:Exception) {}
            status.text="Reference recording selected."
        } else if(requestCode==11) {
            val bytes=wavBytes ?: return
            try {
                contentResolver.openOutputStream(data.data!!)?.use { it.write(bytes) }
                status.text="WAV saved to your selected phone folder."
            } catch(e:Exception) { status.text="Save failed: ${e.message}" }
        }
    }

    private fun checkServer() {
        val url=baseUrl
        if(url.isBlank()) { status.text="Enter your OmniVoice server URL."; return }
        status.text="Checking OmniVoice server…"
        thread {
            try {
                val c=URL("$url/api/voice/health").openConnection() as HttpURLConnection
                c.connectTimeout=15000; c.readTimeout=20000
                val body=c.inputStream.bufferedReader().use { it.readText() }
                val j=JSONObject(body)
                val installed=j.optBoolean("installed",false)
                val loaded=j.optBoolean("model_loaded",false)
                runOnUiThread {
                    status.text=if(installed) "OmniVoice server reachable · model ${if(loaded) "loaded" else "will load on first request"} · device ${j.optString("device","not loaded")}"
                    else "Server reachable, but OmniVoice is not installed there."
                }
            } catch(e:Exception) { runOnUiThread { status.text="Server check failed: ${e.message}" } }
        }
    }

    private fun generate() {
        val uri=referenceUri ?: run { status.text="Please choose a reference audio recording first."; return }
        val spoken=textInput.text.toString().trim()
        val url=baseUrl
        if(spoken.isEmpty()) { status.text="Enter text to speak."; return }
        if(!url.startsWith("https://") && !url.startsWith("http://")) { status.text="Enter a valid server URL."; return }
        prefs.edit().putString("server_url",url).apply()
        generateButton.isEnabled=false; playButton.isEnabled=false; saveButton.isEnabled=false
        status.text="Uploading reference audio and generating speech…"
        thread {
            try {
                val boundary="----PreetVoice"+UUID.randomUUID().toString().replace("-","")
                val conn=(URL("$url/api/voice/generate").openConnection() as HttpURLConnection).apply {
                    requestMethod="POST"; doOutput=true; connectTimeout=30000; readTimeout=900000
                    setRequestProperty("Content-Type","multipart/form-data; boundary=$boundary")
                }
                conn.outputStream.use { out ->
                    fun field(name:String,value:String) {
                        out.write("--$boundary\r\n".toByteArray())
                        out.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n".toByteArray())
                        out.write(value.toByteArray(Charsets.UTF_8)); out.write("\r\n".toByteArray())
                    }
                    field("text",spoken)
                    field("reference_transcript",transcript.text.toString())
                    out.write("--$boundary\r\n".toByteArray())
                    out.write("Content-Disposition: form-data; name=\"reference_audio\"; filename=\"preet-reference.mp3\"\r\n".toByteArray())
                    out.write("Content-Type: application/octet-stream\r\n\r\n".toByteArray())
                    contentResolver.openInputStream(uri)!!.use { it.copyTo(out) }
                    out.write("\r\n--$boundary--\r\n".toByteArray())
                }
                val code=conn.responseCode
                val body=(if(code in 200..299) conn.inputStream else conn.errorStream).bufferedReader().use { it.readText() }
                if(code !in 200..299) {
                    val detail=try { JSONObject(body).optString("detail",body) } catch (_:Exception) { body }
                    throw Exception(detail)
                }
                val rel=JSONObject(body).optString("download_url","")
                if(rel.isBlank()) throw Exception("Server response did not include an audio download URL.")
                val audioUrl=if(rel.startsWith("http")) rel else "$url$rel"
                val audioConn=URL(audioUrl).openConnection() as HttpURLConnection
                audioConn.connectTimeout=20000; audioConn.readTimeout=180000
                val audio=audioConn.inputStream.use { it.readBytes() }
                if(audio.isEmpty()) throw Exception("The server returned an empty WAV.")
                wavBytes=audio
                runOnUiThread {
                    status.text="Voice generated successfully · ${audio.size/1024} KB WAV ready."
                    playButton.isEnabled=true; saveButton.isEnabled=true; generateButton.isEnabled=true
                }
            } catch(e:Exception) {
                runOnUiThread {
                    status.text="Generation failed: ${e.message ?: "Unknown error"}"
                    generateButton.isEnabled=true
                }
            }
        }
    }

    private fun playAudio() {
        val bytes=wavBytes ?: return
        try {
            val file=java.io.File(cacheDir,"preet-output.wav"); file.writeBytes(bytes)
            player?.release()
            player=MediaPlayer().apply { setDataSource(file.absolutePath); prepare(); start() }
            status.text="Playing generated voice."
        } catch(e:Exception) { status.text="Playback error: ${e.message}" }
    }
    override fun onDestroy() { player?.release(); super.onDestroy() }
}