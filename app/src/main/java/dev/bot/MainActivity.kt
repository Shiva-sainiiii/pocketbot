package dev.bot
import android.app.Activity
import android.app.AlertDialog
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
            orientation = LinearLayout.VERTICAL; setPadding(48, 400, 48, 48)
            addView(key); addView(model); addView(save)
        })
    }
    override fun onResume() { super.onResume(); BotService.instance?.show() }
}

class VoiceActivity : Activity() {
    private lateinit var input: EditText
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        input = EditText(this).apply { hint = "Type a task" }
        val d = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("What should I do?")
            .setMessage("Last task:\n" + (BotService.instance?.log ?: "Bot is off").takeLast(400))
            .setView(input)
            .setPositiveButton("Run") { _, _ ->
                val task = input.text.toString().trim()
                if (task.isNotEmpty()) BotService.instance?.run(task)
            }
            .setNeutralButton("🎤 Speak", null)
            .setNegativeButton("Close", null)
            .setOnDismissListener { finish() }
            .show()
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            try {
                startActivityForResult(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN"), 1)
            } catch (e: Exception) {
                Toast.makeText(this, "Voice input not available", Toast.LENGTH_LONG).show()
            }
        }
    }
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { input.setText(it) }
    }
}
