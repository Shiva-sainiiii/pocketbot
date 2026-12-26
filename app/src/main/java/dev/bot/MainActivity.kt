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

private const val BROWN = 0xFF3E2723.toInt()
private const val ORANGE = 0xFFFF6B1A.toInt()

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
        background = GradientDrawable().apply { cornerRadius = 36f; setColor(Color.WHITE) }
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
            text = if (name == "voiceOnly") "$label\nType karne ki zarurat nahi" else label; isChecked = prefs.getBoolean(name, start)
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
            typeface = Typeface.create(resources.getFont(R.font.inter), Typeface.BOLD)
            setTextColor(0xFFFFF4E0.toInt()); setPadding(32, 40, 32, 40)
            background = GradientDrawable().apply { cornerRadius = radius; setColor(color) }
            setOnClickListener { act() }
        }
        fun row(a: View, b: View) = LinearLayout(this).apply {
            addView(a, LinearLayout.LayoutParams(0, -1, 1f).apply { rightMargin = 12 })
            addView(b, LinearLayout.LayoutParams(0, -1, 1f).apply { leftMargin = 12 })
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 }
        }
        fun field(label: String, e: EditText, icon: Int, secret: Boolean = false) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(context).apply { text = label; textSize = 13f; setTextColor(BROWN); setPadding(8, 0, 0, 8) })
            e.setSingleLine(); if (secret) e.inputType = 129
            addView(card(e).lead(icon))
            if (secret) eye(e)
        }
        fun outline(b: Button) = b.apply {
            isAllCaps = false; stateListAnimator = null; setTextColor(BROWN)
            background = GradientDrawable().apply { cornerRadius = 100f; setColor(Color.WHITE); setStroke(3, BROWN) }
        }
        fun momo(act: (BotService) -> Unit) {
            BotService.instance?.let(act) ?: Toast.makeText(this, "Start Momo first", Toast.LENGTH_SHORT).show()
        }
        fun heading(t: CharSequence, size: Float) = TextView(this).apply {
            text = t; textSize = size; setTextColor(BROWN); setPadding(8, 32, 0, 24)
            typeface = Typeface.create(resources.getFont(R.font.inter), Typeface.BOLD)
        }
        val start = button("".withIcon(R.drawable.ic_play), ORANGE, 100f) {
            val running = BotService.instance
            if (running != null) running.show() else {
                Toast.makeText(this, "Open Downloaded apps, then turn Momo on", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        avatar = ImageView(this).apply { setImageResource(R.drawable.ic_happy) }
        live = TextView(this)
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { isIndeterminate = true }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(48, 48, 48, (100 * resources.displayMetrics.density).toInt())
            addView(heading("Momo", 22f))
            addView(avatar, LinearLayout.LayoutParams(220, 220).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL })
            addView(card(live)); addView(bar)
            addView(row(start, button("".withIcon(R.drawable.ic_moon), BROWN, 100f) {
                AlertDialog.Builder(this@MainActivity).setTitle("Momo ko sula du?")
                    .setPositiveButton("Yes, Sleep") { _, _ -> BotService.instance?.shutdown() }
                    .setNegativeButton("Cancel", null).show()
            }))
            addView(heading("Setup", 20f))
            addView(field("Your Name", name, R.drawable.ic_user)); addView(field("Gemini API Key", key, R.drawable.ic_key, true))
            addView(field("Groq API Key (for Voice)", groq, R.drawable.ic_mic, true)); addView(field("AI Model", model, R.drawable.ic_chip))
            addView(outline(save))
            addView(heading("Personality", 20f))
            addView(toggle("Voice only: tap, speak, go", "voiceOnly", false))
            addView(toggle("Sounds and chatter", "sound", true))
            addView(outline(Button(context).apply { text = "Make cute voice"; setOnClickListener { momo { it.makeVoice() } } }),
                LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = 24 })
            addView(card(usage))
            addView(heading("History".withIcon(R.drawable.ic_chart, BROWN), 20f))
            addView(button("".withIcon(R.drawable.ic_download), BROWN, 100f) {
                startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("text/plain").putExtra(Intent.EXTRA_TITLE, "momo-history.txt"), 9)
            }.apply { contentDescription = "Download history" })
            addView(history)
        }
        save.text = "Save and turn on Momo"
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; setBackgroundColor(0xFFFFF8E7.toInt()); addView(page) })
    }

    private fun eye(e: EditText) {
        val left = e.compoundDrawables[0]
        var shown = false
        fun draw() {
            val d = getDrawable(R.drawable.ic_eye)!!.mutate().apply { setTint(if (shown) ORANGE else 0xFF9C7B65.toInt()); setBounds(0, 0, intrinsicWidth, intrinsicHeight) }
            e.setCompoundDrawables(left, null, d, null)
        }
        draw()
        e.setOnTouchListener { _, m ->
            val hit = m.x > e.width - e.paddingRight - 90
            if (hit && m.action == android.view.MotionEvent.ACTION_UP) {
                shown = !shown; e.inputType = if (shown) 145 else 129; e.setSelection(e.text.length); draw()
            }
            hit
        }
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        val uri = data?.data ?: return
        if (req != 9) return
        val all = JSONArray(prefs.getString("history", "[]"))
        val out = (0 until all.length()).joinToString("\n\n") {
            val h = all.getJSONObject(it)
            "${Date(h.getLong("time"))}\nTask: ${h.getString("task")}\nResult: ${h.getString("status")}\n${h.getString("log")}"
        }
        contentResolver.openOutputStream(uri)?.use { it.write(out.toByteArray()) }
        Toast.makeText(this, "History saved", Toast.LENGTH_SHORT).show()
    }

    private fun String.withIcon(res: Int, color: Int = 0xFFFFF4E0.toInt()): CharSequence {
        val d = getDrawable(res)!!.mutate().apply { setTint(color); setBounds(0, 0, intrinsicWidth, intrinsicHeight) }
        return SpannableString("   $this").apply { setSpan(ImageSpan(d), 0, 1, 0) }
    }

    private fun TextView.lead(res: Int) = apply {
        val d = getDrawable(res)!!.mutate().apply { setTint(ORANGE); setBounds(0, 0, intrinsicWidth, intrinsicHeight) }
        setCompoundDrawables(d, null, null, null); compoundDrawablePadding = 28
    }

    private lateinit var avatar: ImageView
    private lateinit var live: TextView
    private lateinit var bar: ProgressBar
    private val ticker = android.os.Handler(android.os.Looper.getMainLooper())
    private var wasBusy = false

    // har aadhe second mein status card update
    private fun tick() {
        val busy = BotService.instance?.busy == true
        live.visibility = if (busy) View.VISIBLE else View.GONE
        bar.visibility = live.visibility
        live.text = "Momo is working... " + (BotService.instance?.log?.substringAfterLast('\n') ?: "")
        avatar.setImageResource(if (busy) R.drawable.ic_busy else R.drawable.ic_happy)
        if (wasBusy && !busy) { wasBusy = false; recreate(); return }
        wasBusy = busy
        ticker.postDelayed({ tick() }, 500)
    }

    override fun onPause() { super.onPause(); ticker.removeCallbacksAndMessages(null); BotService.instance?.tuck(false) }

    override fun onResume() {
        super.onResume()
        BotService.instance?.tuck(true); tick()
        val calls = org.json.JSONObject(prefs.getString("calls", "{}")!!)
        val today = java.time.LocalDate.now(java.time.ZoneId.of("America/Los_Angeles")).toString()
        var voice = 0; var chat = 0
        if (calls.optString("day") == today) for (k in calls.keys()) if (k != "day") {
            if (k.endsWith("-tts")) voice += calls.getInt(k) else chat += calls.getInt(k)
        }
        usage.text = "Today: ${voice + chat}   ·   Voice: $voice   ·   Chat: $chat"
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
                alpha = 0f; translationY = 60f; animate().alpha(1f).translationY(0f).setStartDelay(i * 40L).setDuration(300)
                orientation = LinearLayout.VERTICAL; setPadding(40, 32, 40, 32)
                background = GradientDrawable().apply { cornerRadius = 20 * resources.displayMetrics.density; setColor(Color.WHITE) }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 }
                addView(TextView(context).apply {
                    text = "".withIcon(icon, color.toInt()); contentDescription = label; setPadding(24, 6, 24, 6)
                    background = GradientDrawable().apply { cornerRadius = 100f; setColor((color.toInt() and 0x00FFFFFF) or 0x33000000) }
                }, LinearLayout.LayoutParams(-2, -2).apply { gravity = android.view.Gravity.END })
                val title = line(h.getString("task"), 16f, BROWN).apply { typeface = Typeface.create(resources.getFont(R.font.inter), Typeface.BOLD); maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }
                val answer = line(status.trimStart('✅', '❌', '⏹', ' '), 14f, 0xFF757575.toInt()).apply { maxLines = 3; ellipsize = android.text.TextUtils.TruncateAt.END }
                addView(title); addView(answer)
                addView(line(time, 12f, 0xFF9C7B65.toInt()))
                setOnClickListener {
                    AlertDialog.Builder(context).setTitle(h.getString("task")).setMessage(status.trimStart('✅', '❌', '⏹', ' '))
                        .setPositiveButton("Copy log") { _, _ ->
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
            background = GradientDrawable().apply { cornerRadius = 36f; setColor(Color.WHITE); setStroke(3, BROWN) }
        }
        val box = LinearLayout(this).apply { setPadding(48, 24, 48, 0); gravity = android.view.Gravity.CENTER_VERTICAL; addView(input, LinearLayout.LayoutParams(0, -2, 1f)) }
        if (voiceOnly) { if (b == null) listen(true); return }
        val past = JSONArray(getSharedPreferences("bot", MODE_PRIVATE).getString("history", "[]"))
        val last = past.optJSONObject(0)
        val state = last?.getString("status") ?: ""
        val lastLine = if (last == null) "No task yet" else "Last task: ${last.getString("task")} - " +
            (if (state.startsWith("✅")) "Done" else if (state.startsWith("⏹")) "Stopped" else "Failed")
        val d = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
            .setTitle(if (BotService.instance?.busy == true) "What should I change?" else "What should I do?")
            .setMessage(lastLine)
            .setView(box)
            .setPositiveButton(" ") { _, _ ->
                val task = input.text.toString().trim()
                if (task.isNotEmpty()) BotService.instance?.run(task)
            }
            .setNeutralButton(" ", null)
            .setNegativeButton(" ", null)
            .setOnDismissListener { finish() }
            .create()
        if (last != null) box.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_retry); contentDescription = "Retry last task"
            background = GradientDrawable().apply { cornerRadius = 100f; setColor(BROWN) }
            setOnClickListener { BotService.instance?.run(last.getString("task")); d.dismiss() }
        }, LinearLayout.LayoutParams(120, 120).apply { leftMargin = 16 })
        d.show()
        d.window?.setBackgroundDrawable(GradientDrawable().apply { cornerRadius = 48f; setColor(0xFFFFF4E0.toInt()) })
        fun iconOnly(which: Int, res: Int, tint: Int, label: String) = d.getButton(which).apply {
            val icon = getDrawable(res).let { it!!.mutate() }.apply { setTint(tint); setBounds(0, 0, 60, 60) }
            text = ""; contentDescription = label; setCompoundDrawables(icon, null, null, null)
        }
        iconOnly(AlertDialog.BUTTON_POSITIVE, R.drawable.ic_send, 0xFFFFF4E0.toInt(), "Run").solidBg()
        iconOnly(AlertDialog.BUTTON_NEGATIVE, R.drawable.ic_cross, BROWN, "Close")
        iconOnly(AlertDialog.BUTTON_NEUTRAL, R.drawable.ic_mic, 0xFFFFF4E0.toInt(), "Speak").apply { solidBg(); setOnClickListener { listen(false) } }
    }

    private fun View.solidBg() { background = GradientDrawable().apply { cornerRadius = 100f; setColor(ORANGE) } }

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
