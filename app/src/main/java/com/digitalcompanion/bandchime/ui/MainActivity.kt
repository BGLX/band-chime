package com.digitalcompanion.bandchime.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.digitalcompanion.bandchime.R
import com.digitalcompanion.bandchime.core.ScheduleEvaluator
import com.digitalcompanion.bandchime.data.ConfigStore
import com.digitalcompanion.bandchime.model.BandNotifyMode
import com.digitalcompanion.bandchime.model.ChimeConfig
import com.digitalcompanion.bandchime.model.DayTypeOverride
import com.digitalcompanion.bandchime.platform.BluetoothBandPresence
import com.digitalcompanion.bandchime.platform.ChimeExecutor
import com.digitalcompanion.bandchime.platform.ChimeScheduler
import com.digitalcompanion.bandchime.platform.UpdateChecker
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * 干净的一屏控制面板：
 * - 顶部：总开关、下一次报时时间、当前手环连接判断
 * - 中间：工作日 / 非工作日小时格子编辑器（点一下开关该整点）
 * - 底部：今日静音 / 按工作日 / 按休息日、单条 vs 连发3条、测试按钮
 */
class MainActivity : AppCompatActivity() {

    private lateinit var store: ConfigStore
    private lateinit var config: ChimeConfig

    private lateinit var statusText: TextView
    private lateinit var nextTimeText: TextView
    private lateinit var workdayGrid: GridLayout
    private lateinit var restdayGrid: GridLayout
    private lateinit var enabledSwitch: Switch
    private lateinit var dndSwitch: Switch
    private lateinit var fallbackSwitch: Switch
    private lateinit var phoneWithBandSwitch: Switch
    private lateinit var modeButton: Button
    private lateinit var muteTodayButton: Button

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshUi()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ConfigStore(this)
        config = store.load()

        setContentView(buildContentView())
        requestNeededPermissionsIfMissing()
        refreshUi()
        ChimeScheduler.reschedule(this, config)
    }

    override fun onResume() {
        super.onResume()
        config = store.load()
        refreshUi()
    }

    private fun buildContentView(): ScrollView {
        val pad = dp(16)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad * 2)
            setBackgroundColor(getColor(R.color.bg_page))
        }

        // 标题
        root.addView(TextView(this).apply {
            text = "小米手环 10 整点报时"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(getColor(R.color.text_primary))
            setPadding(0, 0, 0, dp(4))
        })
        root.addView(TextView(this).apply {
            val ver = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrDefault("1.1")
            text = "v$ver · 保留官方小米运动健康 · 纯本地零联网"
            textSize = 13f
            setTextColor(getColor(R.color.text_secondary))
            setPadding(0, 0, 0, dp(12))
        })

        // 状态卡
        val statusCard = createCard()
        nextTimeText = TextView(this).apply {
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(getColor(R.color.text_primary))
        }
        statusText = TextView(this).apply {
            textSize = 13f
            setTextColor(getColor(R.color.text_secondary))
            setPadding(0, dp(4), 0, dp(8))
        }
        enabledSwitch = Switch(this).apply {
            text = "启用整点报时"
            isChecked = config.enabled
            setOnCheckedChangeListener { _, checked ->
                updateConfig { it.copy(enabled = checked) }
            }
        }
        statusCard.addView(nextTimeText)
        statusCard.addView(statusText)
        statusCard.addView(enabledSwitch)
        root.addView(statusCard)

        // 工作日时段卡
        val workdayCard = createCard()
        workdayCard.addView(sectionTitle("工作日时段（含首尾，点击格子开关）"))
        workdayGrid = GridLayout(this).apply {
            columnCount = 6
            useDefaultMargins = true
        }
        workdayCard.addView(workdayGrid)
        root.addView(workdayCard)

        // 非工作日时段卡
        val restdayCard = createCard()
        restdayCard.addView(sectionTitle("非工作日时段（含首尾，点击格子开关）"))
        restdayGrid = GridLayout(this).apply {
            columnCount = 6
            useDefaultMargins = true
        }
        restdayCard.addView(restdayGrid)
        root.addView(restdayCard)

        // 策略与快捷操作卡
        val optionCard = createCard()
        optionCard.addView(sectionTitle("兜底策略与今日覆盖"))

        dndSwitch = Switch(this).apply {
            text = "手机勿扰/睡眠模式时跳过报时"
            isChecked = config.respectDnd
            setOnCheckedChangeListener { _, checked ->
                updateConfig { it.copy(respectDnd = checked) }
            }
        }
        phoneWithBandSwitch = Switch(this).apply {
            text = "戴手环时，手机也同步振 9 下"
            isChecked = config.vibratePhoneWithBand
            setOnCheckedChangeListener { _, checked ->
                updateConfig { it.copy(vibratePhoneWithBand = checked) }
            }
        }
        fallbackSwitch = Switch(this).apply {
            text = "未连接手环时，手机节奏振 9 下（3组×3下）"
            isChecked = config.fallbackToPhone
            setOnCheckedChangeListener { _, checked ->
                updateConfig { it.copy(fallbackToPhone = checked) }
            }
        }
        modeButton = Button(this).apply {
            setOnClickListener {
                val nextMode = if (config.bandNotifyMode == BandNotifyMode.SINGLE) {
                    BandNotifyMode.BURST_3
                } else {
                    BandNotifyMode.SINGLE
                }
                updateConfig { it.copy(bandNotifyMode = nextMode) }
            }
        }
        muteTodayButton = Button(this).apply {
            setOnClickListener {
                val today = LocalDate.now().toString()
                val nextMute = if (config.muteDate == today) "" else today
                updateConfig { it.copy(muteDate = nextMute) }
            }
        }
        val dayOverrideRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(Button(this@MainActivity).apply {
                text = "今天按工作日"
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    updateConfig {
                        it.copy(
                            dayOverrideDate = LocalDate.now().toString(),
                            dayOverrideType = DayTypeOverride.FORCE_WORKDAY
                        )
                    }
                }
            })
            addView(Button(this@MainActivity).apply {
                text = "今天按休息日"
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    updateConfig {
                        it.copy(
                            dayOverrideDate = LocalDate.now().toString(),
                            dayOverrideType = DayTypeOverride.FORCE_RESTDAY
                        )
                    }
                }
            })
        }

        optionCard.addView(dndSwitch)
        optionCard.addView(phoneWithBandSwitch)
        optionCard.addView(fallbackSwitch)
        optionCard.addView(modeButton)
        optionCard.addView(muteTodayButton)
        optionCard.addView(dayOverrideRow)
        root.addView(optionCard)

        // 测试与权限卡
        val testCard = createCard()
        testCard.addView(sectionTitle("测试与系统设置"))
        val testRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(Button(this@MainActivity).apply {
                text = "测手环1条"
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    ChimeExecutor(this@MainActivity).testBand(ZonedDateTime.now().hour, config)
                    toast("已发送 1 条手环测试通知")
                }
            })
            addView(Button(this@MainActivity).apply {
                text = "测手环3振"
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    ChimeExecutor(this@MainActivity).testBandBurst3(ZonedDateTime.now().hour, config)
                    toast("已发送 3 条手环测试通知（间隔 ${config.burstIntervalMs} ms）")
                }
            })
            addView(Button(this@MainActivity).apply {
                text = "测手机9振"
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    ChimeExecutor(this@MainActivity).testPhone(ZonedDateTime.now().hour, config)
                    toast("已触发手机 9 振（3组×3下）")
                }
            })
        }
        val alarmPermButton = Button(this).apply {
            text = "检查精确闹钟权限"
            setOnClickListener { openExactAlarmSettingsIfNeeded() }
        }
        val checkUpdateButton = Button(this).apply {
            text = "检查更新（GitHub Releases）"
            setOnClickListener {
                isEnabled = false
                text = "正在检查更新..."
                UpdateChecker.checkAsync(this@MainActivity) { result ->
                    runOnUiThread {
                        isEnabled = true
                        text = "检查更新（GitHub Releases）"
                        when (result) {
                            is UpdateChecker.CheckResult.UpdateAvailable -> {
                                AlertDialog.Builder(this@MainActivity)
                                    .setTitle("发现新版本")
                                    .setMessage("当前：v${result.currentVersionName}\n最新：v${result.remoteVersionName}\n\n点击下载后可直接覆盖安装。")
                                    .setPositiveButton("去下载") { _, _ ->
                                        openUrl(result.downloadUrl)
                                    }
                                    .setNegativeButton("稍后", null)
                                    .show()
                            }
                            is UpdateChecker.CheckResult.UpToDate -> {
                                toast("已是最新版本（v${result.currentVersionName}）")
                            }
                            is UpdateChecker.CheckResult.Failed -> {
                                AlertDialog.Builder(this@MainActivity)
                                    .setTitle("检查更新失败")
                                    .setMessage("${result.message}\n\n可直接打开 Releases 页面手动下载。")
                                    .setPositiveButton("打开网页") { _, _ ->
                                        openUrl(UpdateChecker.RELEASES_PAGE_URL)
                                    }
                                    .setNegativeButton("关闭", null)
                                    .show()
                            }
                        }
                    }
                }
            }
        }
        testCard.addView(testRow)
        testCard.addView(alarmPermButton)
        testCard.addView(checkUpdateButton)
        root.addView(testCard)

        return ScrollView(this).apply { addView(root) }
    }

    private fun updateConfig(transform: (ChimeConfig) -> ChimeConfig) {
        config = transform(config)
        store.save(config)
        ChimeScheduler.reschedule(this, config)
        refreshUi()
    }

    private fun refreshUi() {
        val now = ZonedDateTime.now()
        val today = now.toLocalDate()
        val next = ScheduleEvaluator.nextChimeTime(now, config)
        val fmt = DateTimeFormatter.ofPattern("MM-dd HH:mm")
        nextTimeText.text = when {
            !config.enabled -> "已关闭整点报时"
            next == null -> "当前无有效报时时段"
            else -> "下次报时：${next.format(fmt)}"
        }

        val dayLabel = when {
            config.dayOverrideDate == today.toString() && config.dayOverrideType == DayTypeOverride.FORCE_WORKDAY -> "工作日（手动覆盖）"
            config.dayOverrideDate == today.toString() && config.dayOverrideType == DayTypeOverride.FORCE_RESTDAY -> "非工作日（手动覆盖）"
            com.digitalcompanion.bandchime.core.ChinaHolidayCalendar.lookup(today.toString()) == true -> "工作日（调休上班）"
            com.digitalcompanion.bandchime.core.ChinaHolidayCalendar.lookup(today.toString()) == false -> "非工作日（法定节假日）"
            ScheduleEvaluator.isWorkday(today, config) -> "工作日"
            else -> "非工作日"
        }
        val muteLabel = if (ScheduleEvaluator.isMutedOn(today, config)) " · 今日已静音" else ""
        val presence = BluetoothBandPresence(this).checkPresence(config)
        val routeLabel = when {
            presence.connected && presence.worn != false && config.vibratePhoneWithBand -> "手环 + 手机同步振"
            presence.connected && presence.worn != false -> "走手环通知（手机不振）"
            config.fallbackToPhone -> "走手机三振"
            else -> "手环未连接，且已关闭手机兜底"
        }
        statusText.text = "今天：$dayLabel$muteLabel\n手环：${presence.label} → $routeLabel"

        enabledSwitch.isChecked = config.enabled
        dndSwitch.isChecked = config.respectDnd
        fallbackSwitch.isChecked = config.fallbackToPhone
        phoneWithBandSwitch.isChecked = config.vibratePhoneWithBand

        modeButton.text = if (config.bandNotifyMode == BandNotifyMode.SINGLE) {
            "手环通知模式：单条通知（点此切换连发 3 条）"
        } else {
            "手环通知模式：连发 3 条（间隔 ${config.burstIntervalMs} ms）"
        }

        val isMutedToday = ScheduleEvaluator.isMutedOn(today, config)
        muteTodayButton.text = if (isMutedToday) "取消今日静音" else "今天临时静音"

        renderHourGrid(workdayGrid, config.workdayHours) { hour ->
            updateConfig {
                val nextSet = it.workdayHours.toMutableSet()
                if (!nextSet.add(hour)) nextSet.remove(hour)
                it.copy(workdayHours = nextSet)
            }
        }
        renderHourGrid(restdayGrid, config.restdayHours) { hour ->
            updateConfig {
                val nextSet = it.restdayHours.toMutableSet()
                if (!nextSet.add(hour)) nextSet.remove(hour)
                it.copy(restdayHours = nextSet)
            }
        }
    }

    private fun renderHourGrid(
        grid: GridLayout,
        activeHours: Set<Int>,
        onToggle: (Int) -> Unit
    ) {
        grid.removeAllViews()
        for (hour in 0..23) {
            val active = hour in activeHours
            val cell = TextView(this).apply {
                text = "%02d".format(hour)
                gravity = Gravity.CENTER
                textSize = 13f
                setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (active) Color.WHITE else getColor(R.color.text_primary))
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(getColor(if (active) R.color.hour_active else R.color.hour_inactive))
                }
                layoutParams = GridLayout.LayoutParams().apply {
                    width = dp(46)
                    height = dp(36)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                setOnClickListener { onToggle(hour) }
            }
            grid.addView(cell)
        }
    }

    private fun requestNeededPermissionsIfMissing() {
        val missing = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            missing.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            missing.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun openExactAlarmSettingsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
            } else {
                toast("精确闹钟权限已开启")
            }
        } else {
            toast("当前系统无需额外授权精确闹钟")
        }
    }

    private fun createCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = dp(14)
            setPadding(p, p, p, p)
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(getColor(R.color.bg_card))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
        }
    }

    private fun sectionTitle(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(getColor(R.color.text_primary))
            setPadding(0, 0, 0, dp(8))
        }
    }

    private fun openUrl(url: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            toast("无法打开浏览器：$url")
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
