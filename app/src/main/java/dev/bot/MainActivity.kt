package dev.bot
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.*
import android.content.ClipData
import android.graphics.Typeface
import android.view.View
import android.text.SpannableString
import android.text.style.BackgroundColorSpan
import android.content.ClipboardManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import org.json.JSONArray
import java.text.DateFormat
import java.util.Date

private const val BROWN = 0xFF4A2C1A.toInt()
private const val ORANGE = 0xFFE8702A.toInt()

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("bot", MODE_PRIVATE) }
    private lateinit var history: LinearLayout
    private lateinit var usage: TextView

    private fun View.solid() {
        background = GradientDrawable().apply { cornerRadius = 36f; setColor(ORANGE) }
        (this as TextView).setTextColor(0xFFFFF4E0.toInt())
    }

    private fun card(v: TextView) = v.apply {
        setTextColor(BROWN); setHintTextColor(0xFF9C7B65.toInt()); textSize = 15f; setPadding(40, 32, 40, 32)
        background = GradientDrawable().apply { cornerRadius = 36f; setColor(0xFFF6E2BD.toInt()) }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val key = EditText(this).apply { hint = "Gemini API key"; inputType = 129; setText(prefs.getString("key", "")) }
        val model = EditText(this).apply { hint = "Model IDs, separated by commas"; setText(prefs.getString("model", "gemini-3.1-flash-lite")) }
        val save = Button(this).apply {
            text = "Save and turn on Momo"; isAllCaps = false
            setOnClickListener {
                prefs.edit().putString("key", key.text.toString().trim())
                    .putString("model", model.text.toString()).apply()
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        fun toggle(label: String, name: String, start: Boolean) = card(Switch(this).apply {
            text = label; isChecked = prefs.getBoolean(name, start)
            thumbTintList = android.content.res.ColorStateList.valueOf(ORANGE)
            trackTintList = android.content.res.ColorStateList.valueOf(BROWN)
            setOnCheckedChangeListener { _, on -> prefs.edit().putBoolean(name, on).apply() }
        })
        usage = TextView(this)
        history = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val name = EditText(this).apply {
            hint = "Your name (Momo will say it)"; setText(prefs.getString("name", ""))
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) { prefs.edit().putString("name", "$s").apply() }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }
        fun button(label: String, color: Int, radius: Float, act: () -> Unit) = Button(this).apply {
            text = label; isAllCaps = false; textSize = 15f; stateListAnimator = null
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(0xFFFFF4E0.toInt()); setPadding(32, 40, 32, 40)
            background = GradientDrawable().apply { cornerRadius = radius; setColor(color) }
            setOnClickListener { act() }
        }
        fun row(a: View, b: View) = LinearLayout(this).apply {
            addView(a, LinearLayout.LayoutParams(0, -1, 1f).apply { rightMargin = 12 })
            addView(b, LinearLayout.LayoutParams(0, -1, 1f).apply { leftMargin = 12 })
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 }
        }
        fun momo(act: (BotService) -> Unit) {
            BotService.instance?.let(act) ?: Toast.makeText(this, "Start Momo first", Toast.LENGTH_SHORT).show()
        }
        fun heading(t: String, size: Float) = TextView(this).apply {
            text = t; textSize = size; setTextColor(BROWN); setPadding(8, 32, 0, 24)
            typeface = Typeface.create("casual", Typeface.BOLD)
        }
        val start = button("Start Momo", ORANGE, 100f) {
            val running = BotService.instance
            if (running != null) running.show() else {
                Toast.makeText(this, "Open Downloaded apps, then turn Momo on", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(48, 48, 48, 48)
            addView(heading("Momo", 38f))
            addView(row(start, button("Sleep fully", BROWN, 100f) { BotService.instance?.shutdown() }))
            addView(heading("Setup", 20f))
            addView(card(name)); addView(card(key)); addView(card(model))
            addView(save.apply {
                isAllCaps = false; stateListAnimator = null; setTextColor(0xFFFFF4E0.toInt())
                background = GradientDrawable().apply { cornerRadius = 28f; setColor(ORANGE) }
            })
            addView(heading("Personality", 20f))
            addView(toggle("Voice only: tap, speak, go", "voiceOnly", false))
            addView(toggle("Sounds and chatter", "sound", true))
            addView(row(button("Make cute voice", ORANGE, 56f) { momo { it.makeVoice() } },
                button("Phone voice", BROWN, 56f) { momo { it.nextVoice() } }))
            addView(card(usage))
            addView(heading("History", 20f))
            addView(history)
        }
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; setBackgroundColor(0xFFFFF4E0.toInt()); addView(page) })
    }

    override fun onResume() {
        super.onResume()
        val calls = org.json.JSONObject(prefs.getString("calls", "{}")!!)
        val today = java.time.LocalDate.now(java.time.ZoneId.of("America/Los_Angeles")).toString()
        val rows = if (calls.optString("day") != today) "" else calls.keys().asSequence().filter { it != "day" }
            .joinToString("\n") { "$it: ${calls.getInt(it)}" }
        usage.text = "API calls today\n" + rows.ifEmpty { "None yet" }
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
                        }.setNegativeButton(if (BotService.instance?.busy == true) "Stop task" else "Close") { _, _ ->
                BotService.instance?.stopTask()
            }.show()
                }
            }))
        }
    }
}

class VoiceActivity : Activity() {
    private lateinit var input: EditText
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        BotService.instance?.pausedUntil = android.os.SystemClock.uptimeMillis() + 60000
        val voiceOnly = getSharedPreferences("bot", MODE_PRIVATE).getBoolean("voiceOnly", false)
        input = EditText(this).apply {
            hint = "Type a task"; setTextColor(BROWN); setHintTextColor(0xFF9C7B65.toInt()); setPadding(40, 32, 40, 32)
            background = GradientDrawable().apply { cornerRadius = 36f; setColor(0xFFF6E2BD.toInt()) }
        }
        val box = FrameLayout(this).apply { setPadding(48, 24, 48, 0); addView(input) }
        if (voiceOnly) { if (b == null) listen(true); return }
        val d = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
            .setTitle(if (BotService.instance?.busy == true) "What should I change?" else "What should I do?")
            .setMessage("Last task:\n" + (BotService.instance?.log ?: "Bot is off").takeLast(400))
            .setView(box)
            .setPositiveButton("Run") { _, _ ->
                val task = input.text.toString().trim()
                if (task.isNotEmpty()) BotService.instance?.run(task)
            }
            .setNeutralButton("Speak", null)
            .setNegativeButton("Close", null)
            .setOnDismissListener { finish() }
            .show()
        d.window?.setBackgroundDrawable(GradientDrawable().apply { cornerRadius = 48f; setColor(0xFFFFF4E0.toInt()) })
        for (i in listOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE)) d.getButton(i).setTextColor(BROWN)
        d.getButton(AlertDialog.BUTTON_NEUTRAL).apply {
            solid(); setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0)
            val mic = getDrawable(R.drawable.ic_mic)!!.apply { setBounds(0, 0, 56, 56) }
            setCompoundDrawables(mic, null, null, null)
            setOnClickListener { listen(false) }
        }
    }

    private fun View.solid() {
        background = GradientDrawable().apply { cornerRadius = 36f; setColor(ORANGE) }
        (this as TextView).setTextColor(0xFFFFF4E0.toInt())
    }

    private fun listen(direct: Boolean) {
        try {
            startActivityForResult(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN"), if (direct) 2 else 1)
        } catch (e: Exception) {
            Toast.makeText(this, "Voice input not available", Toast.LENGTH_LONG).show()
            if (direct) finish()
        }
    }
    override fun onDestroy() { super.onDestroy(); BotService.instance?.pausedUntil = 0 }
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        val said = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (req == 2) { finish(); if (said != null) BotService.instance?.run(said) }
        else if (said != null) input.setText(said)
    }
}
