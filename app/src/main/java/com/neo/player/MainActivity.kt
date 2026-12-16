package com.neo.player

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private val blue = Color.rgb(0, 174, 255)
    private val blueDark = Color.rgb(0, 92, 150)
    private val bg = Color.rgb(5, 9, 16)
    private val panel = Color.rgb(15, 23, 35)
    private val panel2 = Color.rgb(21, 33, 49)
    private val muted = Color.rgb(157, 174, 194)
    private val tabs = listOf("TV AO VIVO", "FILMES", "SÉRIES")
    private var tab = "TV AO VIVO"
    private var category = ""
    private lateinit var categories: LinearLayout
    private lateinit var contents: LinearLayout
    private lateinit var status: TextView
    private var connecting = false

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun shape(color: Int, stroke: Int = Color.TRANSPARENT, radius: Int = 12): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
        }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        showSplash()
        val (s, u, p) = XtreamStore.credentials(this)
        if (s.isNotBlank() && u.isNotBlank() && p.isNotBlank()) autoConnect(s, u, p)
        else if (PlaylistStore.items(this).isNotEmpty()) buildHome()
        else connectionDialog()
    }

    private fun showSplash() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(bg)
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.neo_logo)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        box.addView(logo, LinearLayout.LayoutParams(dp(220), dp(150)))
        val caption = TextView(this).apply {
            text = "ENTRETENIMENTO EM UM NOVO NÍVEL"
            textSize = 11f
            letterSpacing = .22f
            gravity = Gravity.CENTER
            setTextColor(muted)
        }
        box.addView(caption, LinearLayout.LayoutParams(-1, dp(34)))
        setContentView(box)
    }

    private fun autoConnect(s: String, u: String, p: String) {
        if (connecting) return
        connecting = true
        XtreamStore.load(this, s, u, p) { ok, msg ->
            runOnUiThread {
                connecting = false
                if (ok) buildHome() else {
                    buildHome()
                    status.text = msg
                    connectionDialog(s, u, p)
                }
            }
        }
    }

    private fun styledText(textValue: String, selected: Boolean = false, size: Float = 15f): TextView =
        TextView(this).apply {
            text = textValue
            textSize = size
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (selected) blue else Color.WHITE)
            background = shape(if (selected) Color.rgb(10, 37, 58) else panel,
                if (selected) blueDark else Color.TRANSPARENT, 12)
            isFocusable = true
            isClickable = true
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnFocusChangeListener { v, focused ->
                v.background = shape(
                    if (focused || selected) Color.rgb(10, 43, 68) else panel,
                    if (focused) blue else if (selected) blueDark else Color.TRANSPARENT, 12
                )
                setTextColor(if (focused || selected) Color.WHITE else muted)
                scaleX = if (focused) 1.025f else 1f
                scaleY = if (focused) 1.025f else 1f
            }
        }

    private fun buildHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(22), dp(14), dp(22), dp(14))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.neo_logo)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        header.addView(logo, LinearLayout.LayoutParams(dp(84), dp(54)))
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), 0, 0, 0)
        }
        val tabViews = mutableListOf<TextView>()
        tabs.forEach { t ->
            val v = styledText(t, t == tab, 14f).apply {
                setOnClickListener { tab = t; category = ""; buildHome() }
            }
            tabViews.add(v)
            nav.addView(v, LinearLayout.LayoutParams(dp(142), dp(44)).apply {
                marginEnd = dp(10)
            })
        }
        header.addView(nav, LinearLayout.LayoutParams(0, dp(58), 1f))
        val settings = styledText("⚙", false, 21f).apply {
            contentDescription = "Configurações"
            setOnClickListener { connectionDialog() }
        }
        header.addView(settings, LinearLayout.LayoutParams(dp(48), dp(44)))
        root.addView(header, LinearLayout.LayoutParams(-1, dp(62)))

        status = TextView(this).apply {
            textSize = 12f
            setTextColor(muted)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, 0, 0)
        }
        root.addView(status, LinearLayout.LayoutParams(-1, dp(34)))

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP or Gravity.START
        }
        val categoryScroll = ScrollView(this).apply { isFillViewport = true }
        categories = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(2), dp(8), dp(2))
        }
        categoryScroll.addView(categories)
        body.addView(categoryScroll, LinearLayout.LayoutParams(dp(218), -1))

        val contentScroll = ScrollView(this).apply { isFillViewport = true }
        contents = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(2), dp(4), dp(2))
        }
        contentScroll.addView(contents)
        // A lista de canais/conteúdo fica deliberadamente mais estreita.
        body.addView(contentScroll, LinearLayout.LayoutParams(dp(360), -1))
        root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        refresh()
        tabViews.firstOrNull { it.text == tab }?.requestFocus()
    }

    private fun refresh() {
        val data = PlaylistStore.items(this)
        val type = when (tab) {
            "TV AO VIVO" -> "TV ao vivo"
            "FILMES" -> "Filmes"
            else -> "Séries"
        }
        val entries = data.filter { it.category == type }
        val groups = entries.map { it.group.ifBlank { "Todos" } }.distinct().sorted()
        if (category !in groups) category = groups.firstOrNull().orEmpty()
        categories.removeAllViews()
        contents.removeAllViews()

        groups.forEach { g ->
            val item = styledText(g, g == category, 14f).apply {
                gravity = Gravity.CENTER_VERTICAL
                setOnClickListener { category = g; refresh() }
            }
            categories.addView(item, LinearLayout.LayoutParams(-1, dp(48)).apply {
                bottomMargin = dp(7)
            })
        }

        val filtered = entries.filter { it.group.ifBlank { "Todos" } == category }
        status.text = if (entries.isEmpty()) "Nenhum conteúdo disponível nesta categoria"
            else "${filtered.size} itens  •  $category"

        filtered.forEach { e ->
            val item = styledText(e.name, false, 14f).apply {
                gravity = Gravity.CENTER_VERTICAL
                maxLines = 2
                setOnClickListener {
                    if (e.url.startsWith("xtream-series://")) openSeries(e)
                    else play(e, data)
                }
            }
            contents.addView(item, LinearLayout.LayoutParams(-1, dp(56)).apply {
                bottomMargin = dp(7)
            })
        }
        if (groups.isNotEmpty()) categories.getChildAt(0)?.requestFocus()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ||
            keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            val current = currentFocus
            if (current == null) {
                findViewById<View>(android.R.id.content)?.requestFocus()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun play(e: MediaEntry, all: List<MediaEntry>) {
        val live = all.filter { it.category == "TV ao vivo" }
        val idx = live.indexOfFirst { it.url == e.url }.coerceAtLeast(0)
        startActivity(Intent(this, PlayerActivity::class.java).apply {
            putExtra("name", e.name)
            putExtra("url", e.url)
            putExtra("category", e.category)
            putExtra("resume", ProgressStore.get(this@MainActivity, e.url))
            putStringArrayListExtra("live_urls", ArrayList(live.map { it.url }))
            putStringArrayListExtra("live_names", ArrayList(live.map { it.name }))
            putExtra("live_index", idx)
        })
    }

    private fun openSeries(e: MediaEntry) {
        status.text = "Carregando episódios..."
        XtreamStore.episodes(this, e.url.substringAfter("xtream-series://")) { ok, eps, msg ->
            runOnUiThread {
                status.text = msg
                if (ok) AlertDialog.Builder(this).setTitle(e.name)
                    .setItems(eps.map { it.name }.toTypedArray()) { _, i ->
                        play(eps[i], PlaylistStore.items(this))
                    }.setNegativeButton("Fechar", null).show()
                else Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun connectionDialog(s0: String = "", u0: String = "", p0: String = "") {
        val (savedS, savedU, savedP) = XtreamStore.credentials(this)
        val s = EditText(this).apply {
            hint = "http://servidor:porta"; setSingleLine()
            setText(s0.ifBlank { savedS.ifBlank { XtreamServerConfig.TEMPORARY_SERVER } })
            inputType = InputType.TYPE_TEXT_VARIATION_URI
        }
        val u = EditText(this).apply { hint = "Usuário"; setSingleLine(); setText(u0.ifBlank { savedU }) }
        val p = EditText(this).apply {
            hint = "Senha"; setSingleLine(); setText(p0.ifBlank { savedP })
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(s); addView(u); addView(p)
        }
        AlertDialog.Builder(this).setTitle("Conectar ao servidor").setView(box)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Conectar") { _, _ ->
                autoConnect(s.text.toString().trim(), u.text.toString().trim(), p.text.toString())
            }.show()
    }
}