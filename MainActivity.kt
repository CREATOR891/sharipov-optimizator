package com.sharipov.fpsbooster

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {
    private var step = 1
    private var selectedPkg: String? = null
    private var selectedLabel: String? = null

    private lateinit var step1View: LinearLayout
    private lateinit var step2View: LinearLayout
    private lateinit var step3View: LinearLayout
    private lateinit var shizukuStatus: TextView
    private lateinit var overlayStatus: TextView
    private lateinit var selectedGameText: TextView
    private lateinit var backBtn: Button
    private lateinit var nextBtn: Button
    private lateinit var launchBtn: Button

    private lateinit var cbGameMode: CheckBox
    private lateinit var cbKillBg: CheckBox
    private lateinit var cbAnim: CheckBox
    private lateinit var cbCompile: CheckBox

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, _ ->
        refreshStatuses()
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    private fun cardBg(strokeColor: Int = Color.parseColor("#26354D")): GradientDrawable =
        GradientDrawable().apply {
            setColor(Color.parseColor("#141B2D"))
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), strokeColor)
        }

    private fun btnBg(fill: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(12).toFloat()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permListener)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#07090F"))
            setPadding(dp(18), dp(22), dp(18), dp(16))
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg()
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        topBar.addView(TextView(this).apply {
            text = "NOVA FPS OPTIMIZER"
            setTextColor(Color.parseColor("#38BDF8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(Typeface.DEFAULT_BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        topBar.addView(TextView(this).apply {
            text = "SHARIPOV ISO"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(Typeface.DEFAULT_BOLD)
        })
        root.addView(topBar)

        val contentHolder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = dp(14); bottomMargin = dp(12) }
        }

        step1View = buildStep1()
        step2View = buildStep2()
        step3View = buildStep3()

        contentHolder.addView(step1View)
        contentHolder.addView(step2View)
        contentHolder.addView(step3View)
        root.addView(contentHolder)

        val navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        backBtn = makeButton("Назад", Color.parseColor("#1E293B"), Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(8) }
            setOnClickListener {
                if (step > 1) {
                    step--
                    renderStep()
                }
            }
        }
        nextBtn = makeButton("Дальше", Color.parseColor("#38BDF8"), Color.parseColor("#041019")).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
            setOnClickListener {
                if (step < 3) {
                    step++
                    renderStep()
                }
            }
        }
        launchBtn = makeButton("Запустить игру", Color.parseColor("#22C55E"), Color.parseColor("#05160B")).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
            setOnClickListener { applyAndLaunch() }
        }

        navRow.addView(backBtn)
        navRow.addView(nextBtn)
        navRow.addView(launchBtn)
        root.addView(navRow)

        root.addView(TextView(this).apply {
            text = "CREATED BY SHARIPOV ISO"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(Typeface.DEFAULT_BOLD)
            setPadding(0, dp(10), 0, 0)
        })

        setContentView(root)
        refreshStatuses()
        renderStep()
    }

    override fun onResume() {
        super.onResume()
        refreshStatuses()
        renderStep()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener)
        super.onDestroy()
    }

    private fun buildStep1(): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT
            )
        }
        box.addView(titleText("ШАГ 1 — Shizuku и поверх экрана"))
        box.addView(subText("Оба пункта обязательны: без Shizuku и разрешения поверх экрана дальше не пустит."))

        shizukuStatus = statusLine("Shizuku: проверка...")
        overlayStatus = statusLine("Поверх экрана: проверка...")
        box.addView(shizukuStatus)
        box.addView(overlayStatus)

        box.addView(makeButton("Включить Shizuku", Color.parseColor("#38BDF8"), Color.parseColor("#041019")).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)
            ).apply { topMargin = dp(12) }
            setOnClickListener {
                if (Sh.isBinderAlive()) {
                    Sh.requestPermission(1001)
                } else {
                    val launch = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                    if (launch != null) {
                        startActivity(launch)
                    } else {
                        Toast.makeText(this@MainActivity, "Установи и запусти Shizuku", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        })

        box.addView(makeButton("Разрешить поверх экрана", Color.parseColor("#1E293B"), Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)
            ).apply { topMargin = dp(10) }
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                } else {
                    refreshStatuses()
                    renderStep()
                }
            }
        })

        return box
    }

    private fun buildStep2(): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT
            )
        }
        box.addView(titleText("ШАГ 2 — Выберите игру"))
        box.addView(subText("Нажми на приложение из списка."))

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = dp(8) }
        }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val apps = packageManager.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != packageName }
            .sortedByDescending {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    it.category == ApplicationInfo.CATEGORY_GAME
                } else false
            }

        val tiles = ArrayList<LinearLayout>()
        for (app in apps) {
            val label = packageManager.getApplicationLabel(app).toString()
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = cardBg()
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            tile.addView(TextView(this).apply {
                text = label
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setTypeface(Typeface.DEFAULT_BOLD)
            })
            tile.addView(TextView(this).apply {
                text = app.packageName
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            })
            tile.setOnClickListener {
                selectedPkg = app.packageName
                selectedLabel = label
                tiles.forEach { it.background = cardBg() }
                tile.background = cardBg(Color.parseColor("#38BDF8"))
                selectedGameText.text = "Игра: $label"
                renderStep()
            }
            tiles.add(tile)
            list.addView(tile)
        }

        scroll.addView(list)
        box.addView(scroll)
        return box
    }

    private fun buildStep3(): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT
            )
        }
        box.addView(titleText("ШАГ 3 — Что сделать"))
        selectedGameText = subText("Игра: —")
        box.addView(selectedGameText)

        box.addView(makeButton("Включить всё", Color.parseColor("#1E293B"), Color.parseColor("#38BDF8")).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)
            ).apply { bottomMargin = dp(10) }
            setOnClickListener {
                cbGameMode.isChecked = true
                cbKillBg.isChecked = true
                cbAnim.isChecked = true
                cbCompile.isChecked = true
            }
        })

        cbGameMode = makeCheck("Игровой режим Performance", true)
        cbKillBg = makeCheck("Закрыть фоновые процессы", true)
        cbAnim = makeCheck("Ускорить анимации (0.5x)", false)
        cbCompile = makeCheck("Компиляция speed (меньше фризов)", false)

        box.addView(cbGameMode)
        box.addView(cbKillBg)
        box.addView(cbAnim)
        box.addView(cbCompile)

        box.addView(TextView(this).apply {
            text = "Что показывать на плашке:"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dp(12), 0, dp(6))
        })

        val metrics = listOf(
            "m_fps" to ("FPS" to true),
            "m_temp" to ("Температура" to false),
            "m_cpu" to ("CPU" to false),
            "m_ram" to ("RAM" to false),
            "m_bat" to ("Батарея" to false)
        )

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        val mList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for ((key, pair) in metrics) {
            val cb = makeCheck(pair.first, Prefs.getBool(this, key, pair.second))
            cb.setOnCheckedChangeListener { _, checked ->
                Prefs.setBool(this, key, checked)
            }
            mList.addView(cb)
        }
        scroll.addView(mList)
        box.addView(scroll)
        return box
    }

    private fun refreshStatuses() {
        val shOk = Sh.isReady()
        val ovOk = Settings.canDrawOverlays(this)
        shizukuStatus.text = if (shOk) "Shizuku: активен" else "Shizuku: не активен"
        shizukuStatus.setTextColor(Color.parseColor(if (shOk) "#4ADE80" else "#F87171"))
        overlayStatus.text = if (ovOk) "Поверх экрана: разрешено" else "Поверх экрана: не разрешено"
        overlayStatus.setTextColor(Color.parseColor(if (ovOk) "#4ADE80" else "#F87171"))
    }

    private fun renderStep() {
        step1View.visibility = if (step == 1) View.VISIBLE else View.GONE
        step2View.visibility = if (step == 2) View.VISIBLE else View.GONE
        step3View.visibility = if (step == 3) View.VISIBLE else View.GONE

        backBtn.visibility = if (step > 1) View.VISIBLE else View.INVISIBLE
        when (step) {
            1 -> {
                nextBtn.visibility = View.VISIBLE
                launchBtn.visibility = View.GONE
                nextBtn.isEnabled = Sh.isReady() && Settings.canDrawOverlays(this)
            }
            2 -> {
                nextBtn.visibility = View.VISIBLE
                launchBtn.visibility = View.GONE
                nextBtn.isEnabled = selectedPkg != null
            }
            else -> {
                nextBtn.visibility = View.GONE
                launchBtn.visibility = View.VISIBLE
            }
        }
    }

    private fun applyAndLaunch() {
        val pkg = selectedPkg ?: return
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Сначала разреши показ поверх экрана", Toast.LENGTH_SHORT).show()
            step = 1
            renderStep()
            return
        }

        Thread {
            if (cbGameMode.isChecked) {
                Sh.exec("cmd game mode performance $pkg")
            }
            if (cbKillBg.isChecked) {
                Sh.exec("am kill-all")
            }
            if (cbAnim.isChecked) {
                Sh.exec("settings put global window_animation_scale 0.5")
                Sh.exec("settings put global transition_animation_scale 0.5")
                Sh.exec("settings put global animator_duration_scale 0.5")
            }
            if (cbCompile.isChecked) {
                Sh.exec("cmd package compile -m speed -f $pkg")
            }
        }.start()

        val svc = Intent(this, OverlayService::class.java).putExtra("pkg", pkg)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(svc)
        } else {
            startService(svc)
        }

        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null) {
            startActivity(launch)
        } else {
            Toast.makeText(this, "Не удалось открыть $selectedLabel", Toast.LENGTH_SHORT).show()
        }
    }

    private fun titleText(s: String) = TextView(this).apply {
        text = s
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        setTypeface(Typeface.DEFAULT_BOLD)
    }

    private fun subText(s: String) = TextView(this).apply {
        text = s
        setTextColor(Color.parseColor("#94A3B8"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setPadding(0, dp(4), 0, dp(10))
    }

    private fun statusLine(s: String) = TextView(this).apply {
        text = s
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setTypeface(Typeface.DEFAULT_BOLD)
        background = cardBg()
        setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }
    }

    private fun makeCheck(label: String, checked: Boolean) = CheckBox(this).apply {
        text = label
        isChecked = checked
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        background = cardBg()
        setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }
    }

    private fun makeButton(label: String, bg: Int, fg: Int) = Button(this).apply {
        text = label
        isAllCaps = false
        setTextColor(fg)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setTypeface(Typeface.DEFAULT_BOLD)
        background = btnBg(bg)
    }
}
