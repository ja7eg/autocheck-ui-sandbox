package com.handleprobe.clicker

import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class FloatingClickerService : Service() {

    companion object {
        private const val NOTIFICATION_ID = 4041
        const val ACTION_STOP_OVERLAY = "com.handleprobe.clicker.ACTION_STOP_OVERLAY"

        @Volatile
        private var activeInstance: FloatingClickerService? = null

        @Volatile
        private var touchShieldPassThroughRequested: Boolean = false

        private val mainHandler = Handler(Looper.getMainLooper())

        fun start(context: Context) {
            val intent = Intent(context, FloatingClickerService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingClickerService::class.java)
            context.stopService(intent)
        }

        fun setTouchShieldPassThrough(passThrough: Boolean) {
            touchShieldPassThroughRequested = passThrough
            val instance = activeInstance ?: return
            if (Looper.myLooper() == Looper.getMainLooper()) {
                instance.applyTouchShieldWindowState()
            } else {
                mainHandler.post { activeInstance?.applyTouchShieldWindowState() }
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager

    private var touchShieldView: TouchShieldOverlayView? = null
    private lateinit var touchShieldParams: WindowManager.LayoutParams
    private var isTouchShieldLocked = false

    private var barView: LinearLayout? = null
    private var barExpandedContainer: LinearLayout? = null
    private var bubbleView: TextView? = null
    private lateinit var barParams: WindowManager.LayoutParams
    private var isMinimized = false

    private var uiStatusBadge: TextView? = null
    private var statsStripText: TextView? = null
    private var playPauseBtn: TextView? = null
    private var stopBtn: TextView? = null
    private var restartBtn: TextView? = null
    private var targetBtn: TextView? = null
    private var filterBtn: TextView? = null
    private var foundBadgeBtn: TextView? = null
    private var minimizeBtn: TextView? = null
    private var closeServiceBtn: TextView? = null

    private var marker1View: CrosshairMarkerView? = null
    private lateinit var marker1Params: WindowManager.LayoutParams
    private var marker2View: CrosshairMarkerView? = null
    private lateinit var marker2Params: WindowManager.LayoutParams
    private var marker3View: CrosshairMarkerView? = null
    private lateinit var marker3Params: WindowManager.LayoutParams

    private var popupView: LinearLayout? = null
    private var popupListContainer: LinearLayout? = null
    private var popupTitleView: TextView? = null
    private lateinit var popupParams: WindowManager.LayoutParams
    private var isPopupOpen = false

    private var filterView: LinearLayout? = null
    private lateinit var filterParams: WindowManager.LayoutParams
    private var isFilterOpen = false
    private var filterPreviewText: TextView? = null
    private var filterPatternInput: EditText? = null
    private var suppressPatternWatcher = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        SessionRepository.ensureInitialized(applicationContext)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        // Single-instance cleanup guard
        activeInstance?.removeAllOverlays()
        activeInstance = this
        touchShieldPassThroughRequested = false

        startAsForeground()
        createTouchShieldOverlay()
        createCrosshairMarkers()
        createFloatingControlBar()
        SessionRepository.setOverlayServiceRunning(true)
        checkTargetCalibrationValidity()

        observeStateUpdates()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_OVERLAY) {
            SessionRepository.resetSession(manualUserAction = true)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        checkTargetCalibrationValidity()
        restoreSavedOverlayPosition()
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        touchShieldPassThroughRequested = false
        SessionRepository.setOverlayServiceRunning(false)
        removeAllOverlays()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun checkTargetCalibrationValidity() {
        val db = HandleProbeDatabase(applicationContext)
        val saved = db.loadTargetCalibration(SessionRepository.config.value.targetPlatform)
        val valid = TargetManager.isCalibrationValid(saved, TargetManager.currentDisplaySignature(this))
        SessionRepository.setTargetCalibrationValid(valid)
        db.close()
    }

    private fun startAsForeground() {
        val strings = AppStrings.forLanguage(SessionRepository.preferences.value.language)
        val notification = NotificationHelper.buildOverlayNotification(this, strings)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun observeStateUpdates() {
        serviceScope.launch {
            combine(
                SessionRepository.runtime,
                SessionRepository.foundHandles,
                SessionRepository.config,
                SessionRepository.preferences
            ) { runtime, found, config, prefs ->
                listOf(runtime, found, config, prefs)
            }.collect { tuple ->
                @Suppress("UNCHECKED_CAST")
                val runtime = tuple[0] as AutomationRuntimeState
                @Suppress("UNCHECKED_CAST")
                val found = tuple[1] as List<AvailableUsernameRecord>
                val config = tuple[2] as AutomationConfig
                val prefs = tuple[3] as AppPreferences
                val strings = AppStrings.forLanguage(prefs.language)

                val uiReady = runtime.accessibilityConnected && runtime.targetUiDetected
                val platformTag = if (config.targetPlatform == TargetPlatform.TELEGRAM) "TG" else "IG"
                val isRunning = runtime.status == AutomationStatus.RUNNING

                barView?.alpha = prefs.overlayTransparency.coerceIn(0.5f, 1.0f)
                val scale = when (prefs.overlaySize) {
                    OverlaySize.COMPACT -> 0.88f
                    OverlaySize.STANDARD -> 1.0f
                    OverlaySize.LARGE -> 1.14f
                }
                barView?.scaleX = scale
                barView?.scaleY = scale

                uiStatusBadge?.apply {
                    when {
                        runtime.engineState == EngineState.RATE_LIMITED -> {
                            text = "⛔ ${runtime.engineState.name}"
                            setTextColor(Color.parseColor("#FDBA74"))
                            background = pillDrawable("#431407", "#EA580C", 8f)
                        }
                        runtime.engineState == EngineState.NETWORK_ERROR ||
                            runtime.engineState == EngineState.ERROR -> {
                            text = "✕ ${runtime.engineState.name}"
                            setTextColor(Color.parseColor("#FCA5A5"))
                            background = pillDrawable("#450A0A", "#DC2626", 8f)
                        }
                        runtime.engineState == EngineState.PAUSED -> {
                            text = "⏸ ${strings.overlayBtnPause}"
                            setTextColor(Color.parseColor("#93C5FD"))
                            background = pillDrawable("#172554", "#3B82F6", 8f)
                        }
                        uiReady -> {
                            text = String.format(strings.uiDetectedFormat, platformTag)
                            setTextColor(Color.parseColor("#4ADE80"))
                            background = pillDrawable("#052E16", "#22C55E", 8f)
                        }
                        else -> {
                            text = String.format(strings.uiWaitingFormat, platformTag)
                            setTextColor(Color.parseColor("#FCD34D"))
                            background = pillDrawable("#451A03", "#F59E0B", 8f)
                        }
                    }
                }

                val elapsedSec = runtime.elapsedMs / 1000L
                val curHandle = runtime.currentCandidate.ifEmpty { "-" }
                statsStripText?.text =
                    "G:${runtime.generatedCount} C:${runtime.sessionChecksCount} " +
                    "A:${runtime.availableCount} T:${runtime.takenCount} " +
                    "I:${runtime.invalidCount} U:${runtime.unknownCount} " +
                    "S:${runtime.skippedDuplicatesCount} E:${runtime.errorCount} · " +
                    "${runtime.checksPerMinute}/m · ${elapsedSec}s · @$curHandle"

                playPauseBtn?.apply {
                    text = when {
                        isRunning -> "⏸ ${strings.overlayBtnPause}"
                        runtime.status == AutomationStatus.PAUSED -> "▶ ${strings.overlayBtnResume}"
                        else -> "▶ ${strings.overlayBtnStart}"
                    }
                    val playUnlocked = uiReady || isRunning
                    alpha = if (playUnlocked) 1.0f else 0.5f
                    background = when {
                        isRunning -> pillDrawable("#1E3A8A", "#60A5FA", 8f)
                        uiReady -> pillDrawable("#14532D", "#22C55E", 8f)
                        else -> pillDrawable("#1E293B", "#334155", 8f)
                    }
                }
                stopBtn?.text = "⏹ ${strings.overlayBtnStop}"
                restartBtn?.text = "↺ ${strings.overlayBtnRestart}"
                targetBtn?.text = "◎ ${strings.overlayBtnTargets}"
                filterBtn?.text = "⚙ ${strings.overlayBtnSettings}"
                foundBadgeBtn?.text = "▤ ${found.size}"
                minimizeBtn?.text = "–"
                closeServiceBtn?.text = "✕"

                bubbleView?.apply {
                    text = "HP ${found.size}"
                    background = pillDrawable(
                        fillColor = if (isRunning) "#14532D" else if (uiReady) "#1E3A8A" else "#0F172A",
                        strokeColor = if (isRunning) "#22C55E" else if (uiReady) "#60A5FA" else "#475569",
                        radiusDp = 22f
                    )
                }

                val showMarkers = runtime.targetMarkersVisible && !isRunning && !isMinimized
                marker1View?.visibility = if (showMarkers) View.VISIBLE else View.GONE
                marker2View?.visibility = if (showMarkers) View.VISIBLE else View.GONE
                marker3View?.visibility = if (showMarkers) View.VISIBLE else View.GONE

                isTouchShieldLocked = isRunning && !isPopupOpen && !isFilterOpen && !isMinimized
                applyTouchShieldWindowState()

                if (isPopupOpen) refreshPopupList(found, strings)
                if (isFilterOpen) updateFilterPreview(config)
            }
        }
    }

    private fun createTouchShieldOverlay() {
        touchShieldParams = WindowManager.LayoutParams(
            0,
            0,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        val shield = TouchShieldOverlayView(this).apply {
            visibility = View.GONE
            isClickable = true
            isFocusable = false
        }
        touchShieldView = shield
        windowManager.addView(shield, touchShieldParams)
    }

    private fun applyTouchShieldWindowState() {
        val shield = touchShieldView ?: return
        if (isTouchShieldLocked) {
            touchShieldParams.width = WindowManager.LayoutParams.MATCH_PARENT
            touchShieldParams.height = WindowManager.LayoutParams.MATCH_PARENT
            touchShieldParams.flags = if (touchShieldPassThroughRequested) {
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            } else {
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            }
            if (shield.visibility != View.VISIBLE) shield.visibility = View.VISIBLE
        } else {
            touchShieldParams.width = 0
            touchShieldParams.height = 0
            touchShieldParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            if (shield.visibility != View.GONE) shield.visibility = View.GONE
        }
        runCatching { windowManager.updateViewLayout(shield, touchShieldParams) }
    }

    private fun createFloatingControlBar() {
        val prefs = SessionRepository.preferences.value
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        barParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (isLandscape) prefs.overlayLandscapeX else prefs.overlayPortraitX
            y = if (isLandscape) prefs.overlayLandscapeY else prefs.overlayPortraitY
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = pillDrawable("#0F172A", "#334155", 14f)
            elevation = dp(10).toFloat()
        }

        val expanded = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(4))
        }

        val dragHandle = TextView(this).apply {
            text = "⋮⋮"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(dp(4), dp(2), dp(6), dp(2))
        }
        attachDragListener(dragHandle, barParams) { root }

        val badge = TextView(this).apply {
            text = "⚠ UI"
            setTextColor(Color.parseColor("#FCD34D"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            paint.isFakeBoldText = true
            setPadding(dp(8), dp(3), dp(8), dp(3))
            background = pillDrawable("#451A03", "#F59E0B", 8f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        attachDragListener(badge, barParams) { root }
        uiStatusBadge = badge

        val minBtn = createBarButton("–") { setMinimized(true) }
        val closeBtn = createBarButton("✕") {
            SessionRepository.resetSession(manualUserAction = true)
            stopSelf()
        }
        minimizeBtn = minBtn
        closeServiceBtn = closeBtn

        headerRow.addView(dragHandle)
        headerRow.addView(badge)
        headerRow.addView(minBtn, marginParams(dp(2)))
        headerRow.addView(closeBtn, marginParams(dp(2)))

        val statsText = TextView(this).apply {
            text = "G:0 C:0 A:0 T:0 I:0 U:0 S:0 E:0"
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setPadding(dp(2), dp(1), dp(2), dp(5))
        }
        statsStripText = statsText

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val playBtn = createBarButton("▶ Start") { handlePlayPauseTap() }
        val stopButton = createBarButton("⏹ Stop") {
            isTouchShieldLocked = false
            applyTouchShieldWindowState()
            SessionRepository.transitionEngine(EngineState.STOPPED, "Stopped from overlay", manualUserAction = true)
            Toast.makeText(this, "Stopped", Toast.LENGTH_SHORT).show()
        }
        val restartButton = createBarButton("↺") {
            isTouchShieldLocked = false
            applyTouchShieldWindowState()
            SessionRepository.resetSession(manualUserAction = true)
            Toast.makeText(this, "Restarted from 0", Toast.LENGTH_SHORT).show()
        }
        playPauseBtn = playBtn
        stopBtn = stopButton
        restartBtn = restartButton

        row1.addView(playBtn, marginParams(dp(2)))
        row1.addView(stopButton, marginParams(dp(2)))
        row1.addView(restartButton, marginParams(dp(2)))

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, 0)
        }
        val targetButton = createBarButton("◎ Targets") {
            SessionRepository.toggleTargetMarkersVisible()
        }
        val filterButton = createBarButton("⚙ Filter") {
            toggleFilterPopover()
        }
        val foundButton = createBarButton("▤ 0") {
            toggleFoundPopup()
        }
        targetBtn = targetButton
        filterBtn = filterButton
        foundBadgeBtn = foundButton

        row2.addView(targetButton, marginParams(dp(2)))
        row2.addView(filterButton, marginParams(dp(2)))
        row2.addView(foundButton, marginParams(dp(2)))

        expanded.addView(headerRow)
        expanded.addView(statsText)
        expanded.addView(row1)
        expanded.addView(row2)

        val compactBubble = TextView(this).apply {
            text = "HP 0"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            paint.isFakeBoldText = true
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = pillDrawable("#0F172A", "#475569", 22f)
            visibility = View.GONE
            setOnClickListener { setMinimized(false) }
        }
        attachDragListener(compactBubble, barParams, allowTapThrough = true) { root }

        barExpandedContainer = expanded
        bubbleView = compactBubble
        root.addView(expanded)
        root.addView(compactBubble)

        barView = root
        windowManager.addView(root, barParams)
        clampParamsToDisplay(barParams)
        runCatching { windowManager.updateViewLayout(root, barParams) }
    }

    private fun setMinimized(minimized: Boolean) {
        isMinimized = minimized
        if (minimized) {
            closeFoundPopup()
            closeFilterPopover()
            barExpandedContainer?.visibility = View.GONE
            bubbleView?.visibility = View.VISIBLE
        } else {
            bubbleView?.visibility = View.GONE
            barExpandedContainer?.visibility = View.VISIBLE
        }
        isTouchShieldLocked = SessionRepository.runtime.value.status == AutomationStatus.RUNNING &&
            !isPopupOpen && !isFilterOpen && !isMinimized
        applyTouchShieldWindowState()
    }

    private fun handlePlayPauseTap() {
        val runtime = SessionRepository.runtime.value
        val config = SessionRepository.config.value
        val prefs = SessionRepository.preferences.value
        val strings = AppStrings.forLanguage(prefs.language)

        if (!runtime.accessibilityConnected) {
            Toast.makeText(this, strings.accessibilityPermDesc, Toast.LENGTH_SHORT).show()
            return
        }

        if (runtime.status == AutomationStatus.RUNNING) {
            isTouchShieldLocked = false
            applyTouchShieldWindowState()
            SessionRepository.transitionEngine(EngineState.PAUSED, strings.overlayBtnPause, manualUserAction = true)
            return
        }

        if (!runtime.targetUiDetected) {
            Toast.makeText(
                this,
                String.format(strings.uiWaitingFormat, config.targetPlatform.name),
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (!runtime.targetCalibrationValid) {
            Toast.makeText(this, strings.targetInvalidatedWarning, Toast.LENGTH_SHORT).show()
        }

        if (isPopupOpen) closeFoundPopup()
        if (isFilterOpen) closeFilterPopover()

        if (config.batchSafetyGuardEnabled &&
            runtime.sessionChecksCount >= config.batchSafetyLimit
        ) {
            SessionRepository.resetBatchCounterForResume()
        }

        if (runtime.engineState == EngineState.IDLE ||
            runtime.engineState == EngineState.STOPPED ||
            runtime.engineState == EngineState.COMPLETED
        ) {
            SessionRepository.transitionEngine(EngineState.INITIALIZING, "Initializing", manualUserAction = true)
            SessionRepository.transitionEngine(EngineState.READY, "Target UI verified", manualUserAction = true)
        }
        SessionRepository.transitionEngine(EngineState.RUNNING, "Running", manualUserAction = true)
    }

    private fun restoreSavedOverlayPosition() {
        val prefs = SessionRepository.preferences.value
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        barParams.x = if (isLandscape) prefs.overlayLandscapeX else prefs.overlayPortraitX
        barParams.y = if (isLandscape) prefs.overlayLandscapeY else prefs.overlayPortraitY
        clampParamsToDisplay(barParams)
        barView?.let { runCatching { windowManager.updateViewLayout(it, barParams) } }
    }

    private fun clampParamsToDisplay(params: WindowManager.LayoutParams) {
        val dm = resources.displayMetrics
        val maxX = (dm.widthPixels - dp(80)).coerceAtLeast(0)
        val maxY = (dm.heightPixels - dp(80)).coerceAtLeast(0)
        params.x = params.x.coerceIn(0, maxX)
        params.y = params.y.coerceIn(0, maxY)
    }

    private fun persistOverlayPosition(x: Int, y: Int) {
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        SessionRepository.updatePreferences { prefs ->
            if (isLandscape) {
                prefs.copy(overlayLandscapeX = x, overlayLandscapeY = y)
            } else {
                prefs.copy(overlayPortraitX = x, overlayPortraitY = y)
            }
        }
    }

    private fun createCrosshairMarkers() {
        val runtime = SessionRepository.runtime.value
        val markerSize = dp(64)
        val half = markerSize / 2

        marker1Params = WindowManager.LayoutParams(
            markerSize,
            markerSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = runtime.targetInputPoint.x - half
            y = runtime.targetInputPoint.y - half
        }

        marker2Params = WindowManager.LayoutParams(
            markerSize,
            markerSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = runtime.targetCheckPoint.x - half
            y = runtime.targetCheckPoint.y - half
        }

        marker3Params = WindowManager.LayoutParams(
            markerSize,
            markerSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = runtime.targetErrorPoint.x - half
            y = runtime.targetErrorPoint.y - half
        }

        val m1 = CrosshairMarkerView(this, "1: Input", Color.parseColor("#3B82F6")).apply {
            visibility = View.GONE
        }
        val m2 = CrosshairMarkerView(this, "2: Green", Color.parseColor("#22C55E")).apply {
            visibility = View.GONE
        }
        val m3 = CrosshairMarkerView(this, "3: Red", Color.parseColor("#EF4444")).apply {
            visibility = View.GONE
        }

        attachMarkerDragListener(m1, marker1Params) { cx, cy ->
            val sig = TargetManager.currentDisplaySignature(this)
            SessionRepository.saveTargetPoints(
                platform = SessionRepository.config.value.targetPlatform,
                inputPt = ScreenPoint(cx, cy),
                screenWidth = sig.widthPx,
                screenHeight = sig.heightPx,
                densityDpi = sig.densityDpi,
                orientation = sig.orientation
            )
        }
        attachMarkerDragListener(m2, marker2Params) { cx, cy ->
            val sig = TargetManager.currentDisplaySignature(this)
            SessionRepository.saveTargetPoints(
                platform = SessionRepository.config.value.targetPlatform,
                checkPt = ScreenPoint(cx, cy),
                screenWidth = sig.widthPx,
                screenHeight = sig.heightPx,
                densityDpi = sig.densityDpi,
                orientation = sig.orientation
            )
        }
        attachMarkerDragListener(m3, marker3Params) { cx, cy ->
            val sig = TargetManager.currentDisplaySignature(this)
            SessionRepository.saveTargetPoints(
                platform = SessionRepository.config.value.targetPlatform,
                errorPt = ScreenPoint(cx, cy),
                screenWidth = sig.widthPx,
                screenHeight = sig.heightPx,
                densityDpi = sig.densityDpi,
                orientation = sig.orientation
            )
        }

        marker1View = m1
        marker2View = m2
        marker3View = m3
        windowManager.addView(m1, marker1Params)
        windowManager.addView(m2, marker2Params)
        windowManager.addView(m3, marker3Params)
    }

    private fun toggleFoundPopup() {
        if (isPopupOpen) {
            closeFoundPopup()
            return
        }
        if (isFilterOpen) closeFilterPopover()

        isTouchShieldLocked = false
        applyTouchShieldWindowState()
        if (SessionRepository.runtime.value.status == AutomationStatus.RUNNING) {
            SessionRepository.transitionEngine(EngineState.PAUSED, "Viewing results", manualUserAction = true)
        }

        val strings = AppStrings.forLanguage(SessionRepository.preferences.value.language)
        popupParams = WindowManager.LayoutParams(
            dp(292),
            dp(340),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = pillDrawable("#0F172A", "#334155", 14f)
            elevation = dp(12).toFloat()
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(this).apply {
            text = "${strings.tabResults} (${SessionRepository.foundHandles.value.size})"
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            paint.isFakeBoldText = true
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        popupTitleView = title

        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(dp(10), dp(4), dp(6), dp(4))
            setOnClickListener { closeFoundPopup() }
        }
        header.addView(title)
        header.addView(closeBtn)

        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply {
                topMargin = dp(10)
            }
        }
        val listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        popupListContainer = listContainer
        scrollView.addView(listContainer)

        root.addView(header)
        root.addView(scrollView)

        popupView = root
        isPopupOpen = true
        windowManager.addView(root, popupParams)
        refreshPopupList(SessionRepository.foundHandles.value, strings)
    }

    private fun refreshPopupList(found: List<AvailableUsernameRecord>, strings: AppStringSet) {
        val container = popupListContainer ?: return
        popupTitleView?.text = "${strings.tabResults} (${found.size})"
        container.removeAllViews()

        if (found.isEmpty()) {
            val emptyView = TextView(this).apply {
                text = strings.resultsEmptyTitle
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(dp(4), dp(16), dp(4), dp(16))
            }
            container.addView(emptyView)
            return
        }

        for (item in found.take(60)) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(8))
                background = pillDrawable("#1E293B", "#334155", 10f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }

            val labelCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val handleView = TextView(this).apply {
                text = "@${item.username}"
                setTextColor(Color.parseColor("#4ADE80"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                paint.isFakeBoldText = true
            }
            val catView = TextView(this).apply {
                text = "${item.platform.name} · ${item.patternTag}"
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            }
            labelCol.addView(handleView)
            labelCol.addView(catView)

            val copyBtn = Button(this).apply {
                text = "Copy"
                isAllCaps = false
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                background = pillDrawable("#2563EB", "#3B82F6", 8f)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                minimumHeight = dp(32)
                minWidth = dp(56)
                setOnClickListener { copyToClipboard(item.username) }
            }
            row.addView(labelCol)
            row.addView(copyBtn)
            container.addView(row)
        }
    }

    private fun closeFoundPopup() {
        popupView?.let { runCatching { windowManager.removeView(it) } }
        popupView = null
        popupListContainer = null
        popupTitleView = null
        isPopupOpen = false
    }

    private fun toggleFilterPopover() {
        if (isFilterOpen) {
            closeFilterPopover()
            return
        }
        if (isPopupOpen) closeFoundPopup()

        isTouchShieldLocked = false
        applyTouchShieldWindowState()
        if (SessionRepository.runtime.value.status == AutomationStatus.RUNNING) {
            SessionRepository.transitionEngine(EngineState.PAUSED, "Editing filter", manualUserAction = true)
        }

        val strings = AppStrings.forLanguage(SessionRepository.preferences.value.language)
        filterParams = WindowManager.LayoutParams(
            dp(316),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = pillDrawable("#0F172A", "#3B82F6", 14f)
            elevation = dp(14).toFloat()
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = strings.overlayBtnSettings
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            paint.isFakeBoldText = true
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(dp(10), dp(4), dp(6), dp(4))
            setOnClickListener { closeFilterPopover() }
        }
        header.addView(title)
        header.addView(closeBtn)
        root.addView(header)

        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(320)
            ).apply { topMargin = dp(8) }
        }

        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val platformRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        lateinit var igBtn: TextView
        lateinit var tgBtn: TextView
        lateinit var pureLengthBtn: TextView
        lateinit var patternModeBtn: TextView
        lateinit var patternSection: LinearLayout
        lateinit var lengthRow: LinearLayout
        lateinit var chkDot: CheckBox
        val lengthButtons = mutableMapOf<Int, TextView>()
        val orderButtons = mutableMapOf<OrderMode, TextView>()

        fun styleToggle(btn: TextView, active: Boolean) {
            btn.background = pillDrawable(
                fillColor = if (active) "#2563EB" else "#1E293B",
                strokeColor = if (active) "#60A5FA" else "#334155",
                radiusDp = 8f
            )
            btn.setTextColor(Color.parseColor(if (active) "#FFFFFF" else "#CBD5E1"))
        }

        lateinit var rebuildLengthButtons: () -> Unit

        fun refreshFilterButtons() {
            val cfg = SessionRepository.config.value
            styleToggle(igBtn, cfg.targetPlatform == TargetPlatform.INSTAGRAM)
            styleToggle(tgBtn, cfg.targetPlatform == TargetPlatform.TELEGRAM)
            styleToggle(pureLengthBtn, cfg.generationMode == GenerationMode.FIXED_LENGTH)
            styleToggle(patternModeBtn, cfg.generationMode == GenerationMode.WILDCARD_PATTERN)
            patternSection.visibility =
                if (cfg.generationMode == GenerationMode.WILDCARD_PATTERN) View.VISIBLE else View.GONE
            chkDot.visibility =
                if (cfg.targetPlatform == TargetPlatform.TELEGRAM) View.GONE else View.VISIBLE
            lengthButtons.forEach { (len, btn) -> styleToggle(btn, cfg.fixedLength == len) }
            orderButtons.forEach { (order, btn) -> styleToggle(btn, cfg.orderMode == order) }
            updateFilterPreview(cfg)
        }

        igBtn = createFilterChip("Instagram (4+)") {
            SessionRepository.switchPlatform(TargetPlatform.INSTAGRAM)
            suppressPatternWatcher = true
            filterPatternInput?.setText(SessionRepository.config.value.patternMask)
            suppressPatternWatcher = false
            rebuildLengthButtons()
            refreshFilterButtons()
        }
        tgBtn = createFilterChip("Telegram (5+)") {
            SessionRepository.switchPlatform(TargetPlatform.TELEGRAM)
            suppressPatternWatcher = true
            filterPatternInput?.setText(SessionRepository.config.value.patternMask)
            suppressPatternWatcher = false
            rebuildLengthButtons()
            refreshFilterButtons()
        }
        platformRow.addView(igBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(4) })
        platformRow.addView(tgBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(4) })
        body.addView(platformRow)

        val modeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        pureLengthBtn = createFilterChip("Length") {
            SessionRepository.updateConfig { it.copy(generationMode = GenerationMode.FIXED_LENGTH) }
            refreshFilterButtons()
        }
        patternModeBtn = createFilterChip("Pattern") {
            SessionRepository.updateConfig { it.copy(generationMode = GenerationMode.WILDCARD_PATTERN) }
            refreshFilterButtons()
        }
        modeRow.addView(pureLengthBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(4) })
        modeRow.addView(patternModeBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(4) })
        body.addView(modeRow)

        lengthRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        rebuildLengthButtons = {
            lengthRow.removeAllViews()
            lengthButtons.clear()
            val lengths = CandidateGenerator.allowedLengthsForPlatform(SessionRepository.config.value.targetPlatform)
            lengths.forEachIndexed { idx, len ->
                val btn = createFilterChip("${len}-Char") {
                    SessionRepository.updateConfig {
                        it.copy(fixedLength = len, minLength = len, maxLength = len)
                    }
                    refreshFilterButtons()
                }
                lengthButtons[len] = btn
                lengthRow.addView(
                    btn,
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (idx > 0) leftMargin = dp(4)
                        if (idx < lengths.lastIndex) rightMargin = dp(4)
                    }
                )
            }
        }
        rebuildLengthButtons()
        body.addView(lengthRow)

        patternSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        val initialConfig = SessionRepository.config.value
        val maskInput = EditText(this).apply {
            setText(initialConfig.patternMask)
            hint = "uzb___ / *uzb*"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isSingleLine = true
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = pillDrawable("#1E293B", "#475569", 8f)
        }
        filterPatternInput = maskInput
        maskInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (suppressPatternWatcher) return
                val raw = s?.toString().orEmpty()
                val sanitized = CandidateGenerator.sanitizePatternInput(raw, SessionRepository.config.value.targetPlatform)
                if (sanitized != raw) {
                    suppressPatternWatcher = true
                    maskInput.setText(sanitized)
                    maskInput.setSelection(sanitized.length)
                    suppressPatternWatcher = false
                }
                SessionRepository.updateConfig { it.copy(patternMask = sanitized) }
                updateFilterPreview(SessionRepository.config.value)
            }
        })
        patternSection.addView(maskInput)
        body.addView(patternSection)

        val orderRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        val randBtn = createFilterChip("Random") {
            SessionRepository.updateConfig { it.copy(orderMode = OrderMode.SMART_RANDOM_SHUFFLE) }
            refreshFilterButtons()
        }
        val seqBtn = createFilterChip("Sequential") {
            SessionRepository.updateConfig { it.copy(orderMode = OrderMode.SEQUENTIAL) }
            refreshFilterButtons()
        }
        orderButtons[OrderMode.SMART_RANDOM_SHUFFLE] = randBtn
        orderButtons[OrderMode.SEQUENTIAL] = seqBtn
        orderRow.addView(randBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(4) })
        orderRow.addView(seqBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(4) })
        body.addView(orderRow)

        val charsetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        val chkAz = CheckBox(this).apply {
            text = "a-z"
            isChecked = initialConfig.charSetConfig.includeLowercase
            setTextColor(Color.parseColor("#F1F5F9"))
            setOnCheckedChangeListener { _, c ->
                SessionRepository.updateConfig { it.copy(charSetConfig = it.charSetConfig.copy(includeLowercase = c)) }
                updateFilterPreview(SessionRepository.config.value)
            }
        }
        val chk09 = CheckBox(this).apply {
            text = "0-9"
            isChecked = initialConfig.charSetConfig.includeDigits
            setTextColor(Color.parseColor("#F1F5F9"))
            setOnCheckedChangeListener { _, c ->
                SessionRepository.updateConfig { it.copy(charSetConfig = it.charSetConfig.copy(includeDigits = c)) }
                updateFilterPreview(SessionRepository.config.value)
            }
        }
        val chkUnd = CheckBox(this).apply {
            text = "_"
            isChecked = initialConfig.charSetConfig.includeUnderscore
            setTextColor(Color.parseColor("#F1F5F9"))
            setOnCheckedChangeListener { _, c ->
                SessionRepository.updateConfig { it.copy(charSetConfig = it.charSetConfig.copy(includeUnderscore = c)) }
                updateFilterPreview(SessionRepository.config.value)
            }
        }
        chkDot = CheckBox(this).apply {
            text = "."
            isChecked = initialConfig.charSetConfig.includeDot
            setTextColor(Color.parseColor("#F1F5F9"))
            setOnCheckedChangeListener { _, c ->
                SessionRepository.updateConfig { it.copy(charSetConfig = it.charSetConfig.copy(includeDot = c)) }
                updateFilterPreview(SessionRepository.config.value)
            }
        }
        charsetRow.addView(chkAz, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        charsetRow.addView(chk09, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        charsetRow.addView(chkUnd, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        charsetRow.addView(chkDot, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        body.addView(charsetRow)

        val previewBox = TextView(this).apply {
            setTextColor(Color.parseColor("#4ADE80"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            paint.isFakeBoldText = true
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = pillDrawable("#052E16", "#166534", 8f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        filterPreviewText = previewBox
        body.addView(previewBox)

        scrollView.addView(body)
        root.addView(scrollView)

        val doneBtn = Button(this).apply {
            text = strings.confirmAction
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = pillDrawable("#16A34A", "#22C55E", 10f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
            setOnClickListener { closeFilterPopover() }
        }
        root.addView(doneBtn)

        filterView = root
        isFilterOpen = true
        windowManager.addView(root, filterParams)
        refreshFilterButtons()
    }

    private fun updateFilterPreview(config: AutomationConfig) {
        val preview = CandidateGenerator.formatVariantPreview(
            mode = config.generationMode,
            fixedLength = config.fixedLength,
            patternMask = config.patternMask,
            charsetSize = config.charSetConfig.buildCharset(config.targetPlatform).length,
            quickPosition = config.quickPosition,
            underscoreAsWildcard = config.underscoreAsWildcard,
            platform = config.targetPlatform,
            minLength = config.minLength,
            maxLength = config.maxLength,
            prefix = config.prefix,
            suffix = config.suffix,
            importedListSize = config.importedList.size
        )
        filterPreviewText?.text = preview
    }

    private fun createFilterChip(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            paint.isFakeBoldText = true
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(7), dp(8), dp(7))
            background = pillDrawable("#1E293B", "#334155", 8f)
            setOnClickListener { onClick() }
        }
    }

    private fun closeFilterPopover() {
        filterView?.let { runCatching { windowManager.removeView(it) } }
        filterView = null
        filterPreviewText = null
        filterPatternInput = null
        isFilterOpen = false
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("HandleProbe", text))
        Toast.makeText(this, "Copied: $text", Toast.LENGTH_SHORT).show()
    }

    private fun createBarButton(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
            minimumWidth = dp(36)
            minimumHeight = dp(36)
            background = pillDrawable("#1E293B", "#334155", 8f)
            setOnClickListener { onClick() }
        }
    }

    private fun attachDragListener(
        handleView: View,
        params: WindowManager.LayoutParams,
        allowTapThrough: Boolean = false,
        targetRootProvider: () -> View
    ) {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        handleView.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    !allowTapThrough
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (kotlin.math.abs(dx) > 6 || kotlin.math.abs(dy) > 6) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    clampParamsToDisplay(params)
                    runCatching { windowManager.updateViewLayout(targetRootProvider(), params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    persistOverlayPosition(params.x, params.y)
                    if (allowTapThrough && !moved) {
                        handleView.performClick()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun attachMarkerDragListener(
        marker: CrosshairMarkerView,
        params: WindowManager.LayoutParams,
        onCoordinatesUpdated: (Int, Int) -> Unit
    ) {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f

        marker.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - touchX).toInt()
                    params.y = initialY + (event.rawY - touchY).toInt()
                    runCatching { windowManager.updateViewLayout(v, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val loc = IntArray(2)
                    v.getLocationOnScreen(loc)
                    onCoordinatesUpdated(loc[0] + v.width / 2, loc[1] + v.height / 2)
                    true
                }
                else -> false
            }
        }
    }

    private fun removeAllOverlays() {
        closeFoundPopup()
        closeFilterPopover()
        touchShieldView?.let { runCatching { windowManager.removeView(it) } }
        barView?.let { runCatching { windowManager.removeView(it) } }
        marker1View?.let { runCatching { windowManager.removeView(it) } }
        marker2View?.let { runCatching { windowManager.removeView(it) } }
        marker3View?.let { runCatching { windowManager.removeView(it) } }
        touchShieldView = null
        barView = null
        barExpandedContainer = null
        bubbleView = null
        uiStatusBadge = null
        statsStripText = null
        playPauseBtn = null
        stopBtn = null
        restartBtn = null
        targetBtn = null
        filterBtn = null
        foundBadgeBtn = null
        minimizeBtn = null
        closeServiceBtn = null
        marker1View = null
        marker2View = null
        marker3View = null
    }

    private fun pillDrawable(fillColor: String, strokeColor: String, radiusDp: Float): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpF(radiusDp)
            setColor(Color.parseColor(fillColor))
            setStroke(dp(1), Color.parseColor(strokeColor))
        }
    }

    private fun marginParams(horizontalMargin: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            leftMargin = horizontalMargin
            rightMargin = horizontalMargin
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun dpF(value: Float): Float {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics
        )
    }

    private class CrosshairMarkerView(
        context: Context,
        private val badgeLabel: String,
        private val accentColor: Int
    ) : View(context) {
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = accentColor
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(45, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = accentColor
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val radius = (minOf(width, height) / 2f) - 10f
            canvas.drawCircle(cx, cy, radius, fillPaint)
            canvas.drawCircle(cx, cy, radius, ringPaint)

            val gap = 12f
            canvas.drawLine(cx - radius, cy, cx - gap, cy, ringPaint)
            canvas.drawLine(cx + gap, cy, cx + radius, cy, ringPaint)
            canvas.drawLine(cx, cy - radius, cx, cy - gap, ringPaint)
            canvas.drawLine(cx, cy + gap, cx, cy + radius, ringPaint)

            val tagWidth = textPaint.measureText(badgeLabel) + 18f
            val left = (cx - tagWidth / 2f).coerceAtLeast(2f)
            val right = (cx + tagWidth / 2f).coerceAtMost(width - 2f)
            canvas.drawRoundRect(left, 2f, right, 32f, 8f, 8f, badgePaint)
            canvas.drawText(badgeLabel, cx, 24f, textPaint)
        }
    }

    private class TouchShieldOverlayView(context: Context) : View(context) {
        private fun dpF(value: Float): Float {
            return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)
        }

        private val crispBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpF(2f)
            color = Color.argb(215, 34, 197, 94)
        }
        private val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(210, 15, 23, 42)
        }
        private val pillStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpF(1f)
            color = Color.argb(200, 34, 197, 94)
        }
        private val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4ADE80")
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10.5f, resources.displayMetrics)
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
            return true
        }

        override fun performClick(): Boolean {
            super.performClick()
            return true
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (width <= 0 || height <= 0) return
            val inset = dpF(1f)
            val corner = dpF(18f)
            canvas.drawRoundRect(inset, inset, width - inset, height - inset, corner, corner, crispBorderPaint)

            val label = "TOUCH LOCKED"
            val pillW = pillTextPaint.measureText(label) + dpF(20f)
            val pillH = dpF(20f)
            val cx = width / 2f
            val top = dpF(40f)
            val left = cx - pillW / 2f
            val right = cx + pillW / 2f
            val bottom = top + pillH

            canvas.drawRoundRect(left, top, right, bottom, pillH / 2f, pillH / 2f, pillBgPaint)
            canvas.drawRoundRect(left, top, right, bottom, pillH / 2f, pillH / 2f, pillStrokePaint)
            val baseline = top + (pillH / 2f) - ((pillTextPaint.descent() + pillTextPaint.ascent()) / 2f)
            canvas.drawText(label, cx, baseline, pillTextPaint)
        }
    }
}
