package dev.bot
import android.app.Activity
import android.app.AlertDialog
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// records until you stop talking, then sends the clip to Groq Whisper
fun Activity.whisper(key: String, done: (String?) -> Unit) {
    val file = File(cacheDir, "say.m4a")
    @Suppress("DEPRECATION") val rec = MediaRecorder()
    try {
        rec.setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
        rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        rec.setAudioSamplingRate(16000); rec.setAudioEncodingBitRate(64000)
        rec.setOutputFile(file.path); rec.prepare(); rec.start()
    } catch (e: Exception) {
        rec.release(); Toast.makeText(this, "Mic is busy", Toast.LENGTH_LONG).show(); done(null); return
    }
    val ui = Handler(Looper.getMainLooper())
    var ticks = 0; var quiet = 0; var heard = false; var over = false
    var dialog: AlertDialog? = null
    fun end(send: Boolean) {
        if (over) return
        over = true; ui.removeCallbacksAndMessages(null)
        try { rec.stop() } catch (e: Exception) {}
        rec.release()
        if (!send || isFinishing) { dialog?.dismiss(); done(null); return }
        dialog?.setTitle("Understanding...")
        Thread {
            var said: String? = null
            var problem = "Didn't catch that"
            try {
                val c = URL("https://api.groq.com/openai/v1/audio/transcriptions").openConnection() as HttpURLConnection
                c.doOutput = true; c.connectTimeout = 15000; c.readTimeout = 30000
                c.setRequestProperty("Authorization", "Bearer $key")
                c.setRequestProperty("Content-Type", "multipart/form-data; boundary=momo")
                c.outputStream.use { out ->
                    fun field(name: String, value: String) =
                        out.write("--momo\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n".toByteArray())
                    field("model", "whisper-large-v3-turbo")
                    field("prompt", "Momo, YouTube, WhatsApp, Instagram, Sourav Joshi vlogs kholo")
                    out.write("--momo\r\nContent-Disposition: form-data; name=\"file\"; filename=\"say.m4a\"\r\nContent-Type: audio/mp4\r\n\r\n".toByteArray())
                    out.write(file.readBytes())
                    out.write("\r\n--momo--\r\n".toByteArray())
                }
                if (c.responseCode == 200) said = JSONObject(c.inputStream.bufferedReader().readText()).getString("text").trim().replace(Regex("^\\p{M}+"), "")
                else problem = "Groq error ${c.responseCode}"
            } catch (e: Exception) { problem = "Groq: ${e.message}" }
            file.delete()
            ui.post {
                if (said.isNullOrEmpty()) Toast.makeText(this, problem, Toast.LENGTH_LONG).show()
                dialog?.dismiss()
                done(said?.ifEmpty { null })
            }
        }.start()
    }
    val wave = android.widget.TextView(this).apply { textSize = 28f; gravity = android.view.Gravity.CENTER; setTextColor(0xFFFF6B1A.toInt()) }
    val face = android.widget.LinearLayout(this).apply {
        orientation = android.widget.LinearLayout.VERTICAL; gravity = android.view.Gravity.CENTER_HORIZONTAL
        addView(android.widget.ImageView(context).apply { setImageResource(R.drawable.ic_happy) }, 200, 200)
        addView(wave)
    }
    var levels = "▁▁▁▁▁▁▁▁▁▁▁▁"
    dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
        .setTitle("Boliye, main sun rahi hoon...")
        .setNegativeButton("Stop") { _, _ -> end(false) }
        .setPositiveButton("Done", null)
        .setOnCancelListener { end(false) }
        .setView(face)
        .show()
    dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(0xFFD32F2F.toInt())
    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { end(true) }
    fun watch() {
        ui.postDelayed({
            ticks++
            val amp = rec.maxAmplitude
            levels = levels.drop(1) + "▁▂▃▄▅▆▇█"[(amp / 1000).coerceIn(0, 7)]
            wave.text = levels
            if (amp > 1800) { heard = true; quiet = 0 } else quiet++
            if ((heard && quiet >= 10) || ticks >= 75) end(heard)
            else if (!heard && ticks >= 30) end(false)
            else watch()
        }, 200)
    }
    watch()
}
