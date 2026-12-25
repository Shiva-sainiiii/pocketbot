package dev.bot
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val p = getSharedPreferences("bot", MODE_PRIVATE)
        val key = EditText(this).apply { hint = "Gemini API key"; inputType = 129; setText(p.getString("key", "")) }
        val model = EditText(this).apply { hint = "Model ID"; setText(p.getString("model", "gemini-3.1-flash-lite")) }
        val save = Button(this).apply {
            text = "Save and turn on bot"
            setOnClickListener {
                p.edit().putString("key", key.text.toString().trim())
                    .putString("model", model.text.toString().trim()).apply()
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(48, 160, 48, 48)
            addView(key); addView(model); addView(save)
        })
    }
}

class VoiceActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (b != null) return
        try {
            startActivityForResult(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM), 1)
        } catch (e: Exception) {
            Toast.makeText(this, "Voice input not available", Toast.LENGTH_LONG).show(); finish()
        }
    }
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        val said = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        finish()
        if (said != null) BotService.instance?.run(said)
    }
}
