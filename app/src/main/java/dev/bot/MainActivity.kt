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
import android.text.style.ImageSpan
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
        val groq = EditText(this).apply {
            hint = "Groq API key (better listening)"; inputType = 129; setText(prefs.getString("groq", ""))
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) { prefs.edit().putString("groq", "$s".trim()).apply() }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }
        fun button(label: CharSequence, color: Int, radius: Float, act: () -> Unit) = Button(this).apply {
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
        fun heading(t: CharSequence, size: Float) = TextView(this).apply {
            text = t; textSize = size; setTextColor(BROWN); setPadding(8, 32, 0, 24)
            typeface = Typeface.create("casual", Typeface.BOLD)
        }
        val start = button("Start Momo".withIcon(R.drawable.ic_play), ORANGE, 100f) {
            val running = BotService.instance
            if (running != null) running.show() else {
                Toast.makeText(this, "Open Downloaded apps, then turn Momo on", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(48, 48, 48, 48)
            addView(heading("Momo", 38f))
            addView(row(start, button("Sleep fully".withIcon(R.drawable.ic_moon), BROWN, 100f) { BotService.instance?.shutdown() }))
            addView(heading("Setup", 20f))
            addView(card(name).lead(R.drawable.ic_user)); addView(card(key).lead(R.drawable.ic_key)); addView(card(model).lead(R.drawable.ic_chip)); addView(card(groq).lead(R.drawable.ic_mic))
            addView(save.apply {
                isAllCaps = false; stateListAnimator = null; setTextColor(0xFFFFF4E0.toInt())
                background = GradientDrawable().apply { cornerRadius = 28f; setColor(ORANGE) }
            })
            addView(heading("Personality", 20f))
            addView(toggle("Voice only: tap, speak, go", "voiceOnly", false))
            addView(toggle("Sounds and chatter", "sound", true))
            addView(button("Make cute voice".withIcon(R.drawable.ic_voice), ORANGE, 56f) { momo { it.makeVoice() } })
            (getChildAt(childCount - 1).layoutParams as LinearLayout.LayoutParams).bottomMargin = 24
            addView(card(usage))
            addView(heading("History".withIcon(R.drawable.ic_chart, BROWN), 20f))
            addView(history)
        }
        save.text = "Save and turn on Momo".withIcon(R.drawable.ic_check)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; setBackgroundColor(0xFFFFF4E0.toInt()); addView(page) })
    }

    private fun String.withIcon(res: Int, color: Int = 0xFFFFF4E0.toInt()): CharSequence {
        val d = getDrawable(res)!!.mutate().apply { setTint(color); setBounds(0, 0, intrinsicWidth, intrinsicHeight) }
        return SpannableString("   $this").apply { setSpan(ImageSpan(d), 0, 1, 0) }
    }

    private fun TextView.lead(res: Int) = apply {
        val d = getDrawable(res)!!.mutate().apply { setTint(ORANGE); setBounds(0, 0, intrinsicWidth, intrinsicHeight) }
        setCompoundDrawables(d, null, null, null); compoundDrawablePadding = 28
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
            val status = h.getString("status")
            val (label, color, icon) = when {
                status.startsWith("✅") -> Triple("Done", 0xFF1E8E5A, R.drawable.ic_check)
                status.startsWith("⏹") -> Triple("Stopped", 0xFFB7791F, R.drawable.ic_stop)
                else -> Triple("Failed", 0xFFC0392B, R.drawable.ic_cross)
            }
            val log = h.getString("log").replace(Regex("[✅❌⏹] ?"), "")
            fun line(t: CharSequence, size: Float, tint: Int) = TextView(this).apply {
                text = t; textSize = size; setTextColor(tint); setPadding(0, 16, 0, 0)
            }
            history.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(40, 32, 40, 32)
                background = GradientDrawable().apply { cornerRadius = 44f; setColor(0xFFF6E2BD.toInt()) }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 }
                addView(TextView(context).apply {
                    text = label.withIcon(icon); textSize = 13f; setTextColor(0xFFFFF4E0.toInt()); setPadding(28, 10, 32, 10)
                    background = GradientDrawable().apply { cornerRadius = 100f; setColor(color.toInt()) }
                }, LinearLayout.LayoutParams(-2, -2))
                addView(line(h.getString("task"), 16f, BROWN).apply { typeface = Typeface.DEFAULT_BOLD })
                addView(line(status.trimStart('✅', '❌', '⏹', ' '), 14f, BROWN))
                addView(line(time, 12f, 0xFF9C7B65.toInt()))
                setOnClickListener {
                    AlertDialog.Builder(context).setTitle("Steps").setMessage(log)
                        .setPositiveButton("Copy") { _, _ ->
                            getSystemService(ClipboardManager::class.java)
                                .setPrimaryClip(ClipData.newPlainText("log", h.getString("task") + "\n" + log))
                        }.setNegativeButton("Close", null).show()
                }
            })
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
            .setMessage("Last task:\n" + (BotService.instance?.log?.replace(Regex("[✅❌⏹] ?"), "") ?: "Momo is off").takeLast(400))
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
        val key = getSharedPreferences("bot", MODE_PRIVATE).getString("groq", "")!!.trim()
        if (key.isNotEmpty()) {
            if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 3)
                Toast.makeText(this, "Allow the mic, then tap again", Toast.LENGTH_LONG).show()
                return
            }
            whisper(key) { said ->
                if (direct) { finish(); if (said != null) BotService.instance?.run(said) }
                else if (said != null) input.setText(said)
            }
            return
        }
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
    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) {
        if (getSharedPreferences("bot", MODE_PRIVATE).getBoolean("voiceOnly", false)) finish()
    }
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        val said = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (req == 2) { finish(); if (said != null) BotService.instance?.run(said) }
        else if (said != null) input.setText(said)
    }
}
