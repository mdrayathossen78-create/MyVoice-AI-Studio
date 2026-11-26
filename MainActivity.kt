package com.raiyed.myvoiceaistudio

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.media.MediaRecorder
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import android.graphics.Typeface
import android.graphics.Color
import java.io.File
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var selectedLanguage = "bn"
    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private lateinit var input: EditText
    private lateinit var status: TextView
    private lateinit var cloudSwitch: Switch
    private val requestMicCode = 410

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(Color.rgb(13, 17, 28))
        }
        val scroller = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroller.addView(content)

        val title = TextView(this).apply {
            text = "MyVoice AI Studio"
            textSize = 27f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }
        content.addView(title)
        content.addView(label("Your Voice. Your AI. Your Studio.", 14f, Color.LTGRAY))
        content.addView(space(18))

        content.addView(label("Generation mode", 18f, Color.WHITE, true))
        cloudSwitch = Switch(this).apply {
            text = "Online Cloud (provider setup required)"
            setTextColor(Color.WHITE)
            isChecked = false
        }
        content.addView(cloudSwitch)
        content.addView(label("Offline mode uses Android TTS installed on this phone. Cloud generation is not connected yet.", 13f, Color.LTGRAY))
        cloudSwitch.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                cloudSwitch.isChecked = false
                Toast.makeText(this, "Cloud provider/API setup is required. Offline mode is available now.", Toast.LENGTH_LONG).show()
            }
        }

        content.addView(space(18))
        content.addView(label("Language", 18f, Color.WHITE, true))
        val languageRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val bangla = Button(this).apply { text = "বাংলা"; setOnClickListener { selectedLanguage = "bn"; status.text = "Language: বাংলা" } }
        val english = Button(this).apply { text = "English"; setOnClickListener { selectedLanguage = "en"; status.text = "Language: English" } }
        languageRow.addView(bangla, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        languageRow.addView(english, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        content.addView(languageRow)

        content.addView(space(12))
        content.addView(label("Text to speak", 18f, Color.WHITE, true))
        input = EditText(this).apply {
            hint = "এখানে আপনার লেখা লিখুন..."
            textSize = 17f
            minLines = 4
            gravity = Gravity.TOP
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setPadding(14, 14, 14, 14)
            setBackgroundColor(Color.rgb(31, 39, 55))
        }
        content.addView(input, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        content.addView(space(10))
        val speak = Button(this).apply {
            text = "▶  Generate / Play Voice"
            setOnClickListener { speakText(false) }
        }
        content.addView(speak)
        val save = Button(this).apply {
            text = "Save Speech Audio"
            setOnClickListener { speakText(true) }
        }
        content.addView(save)

        content.addView(space(20))
        content.addView(label("My personal voice sample", 18f, Color.WHITE, true))
        content.addView(label("Record and keep your own voice sample on this device. Recording does not itself create a cloned voice.", 13f, Color.LTGRAY))
        val record = Button(this).apply {
            text = "●  Start Voice Recording"
            setOnClickListener { startRecording() }
        }
        content.addView(record)
        val stop = Button(this).apply {
            text = "■  Stop & Save Recording"
            setOnClickListener { stopRecording() }
        }
        content.addView(stop)

        status = label("Ready. Choose a language and enter text.", 14f, Color.rgb(125, 220, 170))
        content.addView(space(12))
        content.addView(status)
        content.addView(space(8))
        content.addView(label("Privacy: voice samples are saved in this app's private storage and are not uploaded.", 12f, Color.LTGRAY))

        root.addView(scroller, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 5, 0, 5)
        }

    private fun space(height: Int) = android.view.View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, height)
    }

    override fun onInit(result: Int) {
        ttsReady = result == TextToSpeech.SUCCESS
        if (ttsReady) {
            setTtsLanguage()
            status.text = "TTS ready. Offline speech is available if this phone has a suitable voice installed."
        } else {
            status.text = "TTS could not start. Check Android Text-to-Speech settings."
        }
    }

    private fun setTtsLanguage() {
        val locale = if (selectedLanguage == "bn") Locale("bn", "BD") else Locale.US
        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            status.text = "Selected language voice is not installed or supported. Install it in phone TTS settings."
        }
    }

    private fun speakText(saveToFile: Boolean) {
        if (!ttsReady) {
            Toast.makeText(this, "Text-to-Speech is not ready yet.", Toast.LENGTH_SHORT).show()
            return
        }
        val text = input.text.toString().trim()
        if (text.isEmpty()) {
            input.error = "Please enter text first"
            return
        }
        setTtsLanguage()
        if (saveToFile) {
            val dir = getExternalFilesDir("audio") ?: filesDir
            val output = File(dir, "myvoice_${System.currentTimeMillis()}.wav")
            val params = HashMap<String, String>()
            params[TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID] = "save_audio"
            val result = tts?.synthesizeToFile(text, params, output.absolutePath)
            if (result == TextToSpeech.SUCCESS) {
                status.text = "Audio export requested: ${output.name}. Check app audio storage after synthesis finishes."
            } else {
                status.text = "Could not export audio. Try playback or check installed TTS voice."
            }
        } else {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "myvoice_speech")
            status.text = "Speaking with the selected Android TTS voice."
        }
    }

    private fun startRecording() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), requestMicCode)
            return
        }
        try {
            val dir = getExternalFilesDir("voice_samples") ?: filesDir
            recordingFile = File(dir, "my_voice_sample_${System.currentTimeMillis()}.m4a")
            recorder = if (android.os.Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()
            recorder?.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(recordingFile!!.absolutePath)
                prepare()
                start()
            }
            status.text = "Recording your voice sample..."
        } catch (e: Exception) {
            status.text = "Recording failed: ${e.localizedMessage ?: "unknown error"}"
            releaseRecorder()
        }
    }

    private fun stopRecording() {
        try {
            recorder?.stop()
            status.text = "Voice sample saved locally: ${recordingFile?.name ?: "recording"}"
        } catch (e: Exception) {
            status.text = "Recording was too short or could not be saved. Please try again."
            recordingFile?.delete()
        } finally {
            releaseRecorder()
        }
    }

    private fun releaseRecorder() {
        try { recorder?.reset() } catch (_: Exception) {}
        try { recorder?.release() } catch (_: Exception) {}
        recorder = null
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == requestMicCode && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startRecording()
        } else if (requestCode == requestMicCode) {
            status.text = "Microphone permission is needed to record your own sample."
        }
    }

    override fun onDestroy() {
        releaseRecorder()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
