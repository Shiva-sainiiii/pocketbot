package dev.bot
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.*
import android.content.ClipData
import android.text.SpannableString
import android.text.style.BackgroundColorSpan
import android.content.ClipboardManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import org.json.JSONArray
import java.text.DateFormat
import java.util.Date

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("bot", MODE_PRIVATE) }
    private lateinit var history: LinearLayout

    private fun card(v: TextView) = v.apply {
        setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); textSize = 15f; setPadding(40, 32, 40, 32)
        background = GradientDrawable().apply { cornerRadius = 36f; setColor(0xFF221B3A.toInt()) }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val key = EditText(this).apply { hint = "Gemini API key"; inputType = 129; setText(prefs.getString("key", "")) }
        val model = EditText(this).apply { hint = "Model IDs, separated by commas"; setText(prefs.getString("model", "gemini-3.1-flash-lite")) }
        val save = Button(this).apply {
            text = "Save and turn on bot"; isAllCaps = false
            setOnClickListener {
                prefs.edit().putString("key", key.text.toString().trim())
                    .putString("model", model.text.toString()).apply()
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        history = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(48, 48, 48, 48)
            addView(TextView(context).apply { text = "Momo"; textSize = 30f; setTextColor(Color.WHITE); setPadding(0, 0, 0, 40) })
            addView(card(key)); addView(card(model)); addView(card(save))
            addView(card(Button(context).apply {
                text = "Stop Momo completely"; isAllCaps = false
                setOnClickListener { BotService.instance?.shutdown() }
            }))
            addView(TextView(context).apply { text = "History"; textSize = 20f; setTextColor(Color.WHITE); setPadding(0, 24, 0, 24) })
            addView(history)
        }
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; setBackgroundColor(0xFF12101F.toInt()); addView(page) })
    }

    override fun onResume() {
        super.onResume()
        BotService.instance?.show()
        history.removeAllViews()
        val all = JSONArray(prefs.getString("history", "[]"))
        for (i in 0 until all.length()) {
            val h = all.getJSONObject(i)
            val time = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(h.getLong("time")))
            history.addView(card(TextView(this).apply {
                val status = h.getString("status")
                val (badge, color) = when {
                    status.startsWith("✅") -> " Done " to 0xFF1E8E5A
                    status.startsWith("⏹") -> " Stopped " to 0xFFB7791F
                    else -> " Failed " to 0xFFC0392B
                }
                text = SpannableString("$badge\n${h.getString("task")}\n$status\n$time").apply {
                    setSpan(BackgroundColorSpan(color.toInt()), 0, badge.length, 0)
                }
                setOnClickListener {
                    AlertDialog.Builder(context).setTitle("Steps").setMessage(h.getString("log"))
                        .setPositiveButton("Copy") { _, _ ->
                            getSystemService(ClipboardManager::class.java)
                                .setPrimaryClip(ClipData.newPlainText("log", h.getString("task") + "\n" + h.getString("log")))
                        }.setNegativeButton("Close", null).show()
                }
            }))
        }
    }
}

class VoiceActivity : Activity() {
    private lateinit var input: EditText
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        input = EditText(this).apply {
            hint = "Type a task"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); setPadding(40, 32, 40, 32)
            background = GradientDrawable().apply { cornerRadius = 36f; setColor(0xFF2D2450.toInt()); setStroke(3, 0xFF6C4CF1.toInt()) }
        }
        val box = FrameLayout(this).apply { setPadding(48, 24, 48, 0); addView(input) }
        val d = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("What should I do?")
            .setMessage("Last task:\n" + (BotService.instance?.log ?: "Bot is off").takeLast(400))
            .setView(box)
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
