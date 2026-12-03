package com.rusheditz.geminionechat

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64

class MainActivity : AppCompatActivity() {
    private val bg = Color.rgb(16, 17, 26)
    private val panel = Color.rgb(29, 30, 43)
    private val purple = Color.rgb(183, 160, 255)
    private val primaryTextColor = Color.rgb(245, 243, 255)
    private val muted = Color.rgb(170, 168, 188)
    private lateinit var messages: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var send: TextView
    private lateinit var status: TextView
    private lateinit var keyStore: KeyVault
    private val history = JSONArray()
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    private var busy = false
    private val model = "gemini-2.5-flash"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        keyStore = KeyVault(this)
        buildUi()
        if (keyStore.getKeys().isEmpty()) {
            addMessage("assistant", "Hi! I'm your Gemini assistant. Add your Gemini API key using the key button to get started.")
        } else {
            addMessage("assistant", "Welcome back! What would you like to ask?")
        }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(10))
            setBackgroundColor(bg)
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleBox.addView(label("Gemini", 29f, primaryTextColor, true))
        titleBox.addView(label("ONE CHAT  •  AI ASSISTANT", 10f, muted, true))
        top.addView(titleBox, LinearLayout.LayoutParams(0, -2, 1f))
        val keyButton = pillButton("⚙  Keys", panel, purple)
        keyButton.setOnClickListener { showKeyManager() }
        top.addView(keyButton)
        root.addView(top)

        val modelTag = label("Gemini 2.5 Flash  ·  Fast responses", 12f, muted, false)
        modelTag.setPadding(dp(2), dp(12), 0, dp(12))
        root.addView(modelTag)

        scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        messages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, dp(12))
        }
        scroll.addView(messages)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        status = label("Ready", 11f, muted, false)
        status.setPadding(dp(4), dp(5), 0, dp(7))
        root.addView(status)

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(7), dp(7), dp(7))
            background = rounded(panel, 28)
        }
        input = EditText(this).apply {
            hint = "Message Gemini..."
            setHintTextColor(muted)
            setTextColor(primaryTextColor)
            textSize = 15f
            minLines = 1
            maxLines = 4
            setPadding(dp(8), dp(7), dp(8), dp(7))
            background = null
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND
        }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        send = pillButton("↑", purple, Color.rgb(30, 24, 48)).apply {
            textSize = 21f
            gravity = Gravity.CENTER
            minWidth = dp(48)
            setOnClickListener { sendMessage() }
        }
        composer.addView(send, LinearLayout.LayoutParams(dp(48), dp(46)))
        root.addView(composer)
        setContentView(root)

        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND) {
                sendMessage(); true
            } else false
        }
    }

    private fun sendMessage() {
        val prompt = input.text.toString().trim()
        if (prompt.isEmpty() || busy) return
        val keys = keyStore.getKeys()
        if (keys.isEmpty()) {
            showKeyManager()
            status.text = "Add a Gemini API key first"
            return
        }
        input.setText("")
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(input.windowToken, 0)
        addMessage("user", prompt)
        history.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", prompt))))
        busy = true
        send.isEnabled = false
        status.text = "Gemini is thinking…"
        val placeholder = addMessage("assistant", "Thinking…")
        callWithFallback(keys, 0, placeholder)
    }

    private fun callWithFallback(keys: List<String>, start: Int, placeholder: TextView) {
        if (start >= keys.size) {
            runOnUiThread {
                placeholder.text = "I couldn't get a response. Check your API keys, quota and internet connection."
                finishRequest("All saved keys were tried")
            }
            return
        }
        val contents = JSONArray()
        for (i in 0 until history.length()) contents.put(history.getJSONObject(i))
        val body = JSONObject().put("contents", contents)
            .put("generationConfig", JSONObject().put("temperature", 0.7).put("maxOutputTokens", 2048))
            .toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        val request = Request.Builder().url(url)
            .addHeader("x-goog-api-key", keys[start])
            .post(body).build()

        http.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    placeholder.text = "Connection failed: ${e.localizedMessage ?: "Network error"}"
                    finishRequest("Network error")
                }
            }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val raw = it.body?.string().orEmpty()
                    if (it.isSuccessful) {
                        try {
                            val json = JSONObject(raw)
                            val answer = json.getJSONArray("candidates")
                                .getJSONObject(0).getJSONObject("content")
                                .getJSONArray("parts").getJSONObject(0).getString("text")
                            history.put(JSONObject().put("role", "model")
                                .put("parts", JSONArray().put(JSONObject().put("text", answer))))
                            runOnUiThread {
                                placeholder.text = answer
                                finishRequest("Answered using key ${start + 1}")
                            }
                        } catch (_: Exception) {
                            runOnUiThread {
                                placeholder.text = "Gemini returned an unexpected response."
                                finishRequest("Response error")
                            }
                        }
                    } else {
                        val retryable = it.code == 429 || it.code == 503 || it.code == 500 ||
                            (it.code == 403 && (raw.contains("quota", true) ||
                                    raw.contains("rate", true) || raw.contains("RESOURCE_EXHAUSTED", true)))
                        if (retryable && start + 1 < keys.size) {
                            callWithFallback(keys, start + 1, placeholder)
                        } else {
                            val message = try { JSONObject(raw).optJSONObject("error")?.optString("message") } catch (_: Exception) { null }
                            runOnUiThread {
                                placeholder.text = "Gemini error (${it.code}): ${message ?: "Request failed"}"
                                finishRequest(if (retryable) "No remaining keys available" else "Check API key and model")
                            }
                        }
                    }
                }
            }
        })
    }

    private fun finishRequest(message: String) {
        busy = false
        send.isEnabled = true
        status.text = message
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun addMessage(role: String, content: String): TextView {
        val isUser = role == "user"
        val bubble = TextView(this).apply {
            text = content
            textSize = 15f
            setTextColor(primaryTextColor)
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(dp(15), dp(12), dp(15), dp(12))
            background = rounded(if (isUser) Color.rgb(75, 62, 117) else panel, 20)
            setTextIsSelectable(true)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (isUser) Gravity.END else Gravity.START
            setPadding(0, dp(5), 0, dp(5))
        }
        row.addView(bubble, LinearLayout.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.82f).toInt(), -2
        ))
        messages.addView(row)
        bubble.alpha = 0f
        bubble.translationY = dp(8).toFloat()
        bubble.animate().alpha(1f).translationY(0f).setDuration(180).start()
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        return bubble
    }

    private fun showKeyManager() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(4))
        }
        val fields = mutableListOf<EditText>()
        val existing = keyStore.getKeys()
        for (i in 0 until 5) {
            val field = EditText(this).apply {
                hint = "Gemini API key ${i + 1}"
                setSingleLine(true)
                textSize = 14f
                setTextColor(primaryTextColor)
                setHintTextColor(muted)
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = rounded(panel, 12)
                if (i < existing.size) setText(existing[i])
            }
            val lp = LinearLayout.LayoutParams(-1, dp(48))
            lp.bottomMargin = dp(8)
            container.addView(field, lp)
            fields.add(field)
        }
        val note = TextView(this).apply {
            text = "Keys are stored encrypted on this device. When Gemini reports a quota/rate-limit error, the app tries the next saved key."
            setTextColor(muted); textSize = 12f
        }
        container.addView(note)
        val dialog = AlertDialog.Builder(this)
            .setTitle("API key manager")
            .setView(container)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val values = fields.map { it.text.toString().trim() }.filter { it.isNotEmpty() }
                if (values.size > 5) return@setOnClickListener
                keyStore.saveKeys(values)
                dialog.dismiss()
                status.text = "${values.size} API key(s) saved"
            }
        }
        dialog.show()
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun pillButton(value: String, color: Int, foreground: Int): TextView =
        TextView(this).apply {
            text = value; textSize = 13f; gravity = Gravity.CENTER
            setTextColor(foreground); setPadding(dp(15), dp(10), dp(15), dp(10))
            background = rounded(color, 50)
        }

    private fun rounded(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

/** AES/GCM key stored in Android Keystore; only ciphertext is kept in app preferences. */
private class KeyVault(private val context: Context) {
    private val prefs = context.getSharedPreferences("secure_api_keys", Context.MODE_PRIVATE)
    private val alias = "gemini_one_chat_key_v1"

    fun saveKeys(keys: List<String>) {
        try {
            val plain = JSONArray(keys).toString().toByteArray(Charsets.UTF_8)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())
            val encrypted = cipher.doFinal(plain)
            val iv = cipher.iv
            prefs.edit().putString("payload", Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
                    Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
        } catch (_: Exception) { }
    }

    fun getKeys(): List<String> {
        return try {
            val stored = prefs.getString("payload", null) ?: return emptyList()
            val parts = stored.split(":")
            if (parts.size != 2) return emptyList()
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), GCMParameterSpec(128, iv))
            val array = JSONArray(String(cipher.doFinal(data), Charsets.UTF_8))
            (0 until array.length()).map { array.getString(it) }.take(5)
        } catch (_: Exception) { emptyList() }
    }

    private fun getSecretKey(): SecretKey {
        val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getKey(alias, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }
}
