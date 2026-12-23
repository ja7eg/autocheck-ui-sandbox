package com.handleprobe.clicker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.random.Random

class SmartClickerAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loopJob: Job? = null
    private var lastUiCheckAtMs = 0L
    private lateinit var networkMonitor: NetworkMonitor

    override fun onServiceConnected() {
        super.onServiceConnected()
        SessionRepository.ensureInitialized(applicationContext)
        networkMonitor = NetworkMonitor(applicationContext)
        networkMonitor.startListening { connected ->
            if (!connected && SessionRepository.stateMachine.isActiveExecutionState()) {
                stopLoop()
                val prefs = SessionRepository.preferences.value
                val strings = AppStrings.forLanguage(prefs.language)
                SessionRepository.transitionEngine(
                    target = EngineState.NETWORK_ERROR,
                    reason = strings.notifNetworkLostTitle
                )
                SessionRepository.logError(
                    platform = SessionRepository.config.value.targetPlatform,
                    code = "NETWORK_LOST",
                    message = strings.notifNetworkLostTitle
                )
                NotificationHelper.notifyEvent(
                    context = applicationContext,
                    id = 5004,
                    title = strings.notifNetworkLostTitle,
                    body = strings.offlineSubtitle,
                    prefs = prefs.notifications,
                    isAllowedByToggle = prefs.notifications.onNetworkLost
                )
            }
        }

        SessionRepository.setAccessibilityConnected(true)
        inspectActiveTargetUi(force = true)

        serviceScope.launch {
            SessionRepository.runtime
                .map { it.engineState }
                .distinctUntilChanged()
                .collect { state ->
                    when (state) {
                        EngineState.RUNNING -> startLoopIfNeeded()
                        EngineState.PAUSED,
                        EngineState.UI_LOST,
                        EngineState.NETWORK_ERROR,
                        EngineState.RATE_LIMITED,
                        EngineState.WAITING_FOR_PERMISSION,
                        EngineState.COMPLETED,
                        EngineState.STOPPED,
                        EngineState.ERROR,
                        EngineState.IDLE -> stopLoop()
                        else -> {}
                    }
                }
        }

        serviceScope.launch {
            SessionRepository.config
                .map { it.targetPlatform }
                .distinctUntilChanged()
                .collect {
                    inspectActiveTargetUi(force = true)
                }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val type = event?.eventType ?: return
        val isWindowChange = (type and AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) != 0
        val isContentOrFocus = (type and (
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_FOCUSED or
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
            )) != 0
        if (!isWindowChange && !isContentOrFocus) return

        val snap = inspectActiveTargetUi(force = isWindowChange)
        val runtime = SessionRepository.runtime.value
        val prefs = SessionRepository.preferences.value
        val strings = AppStrings.forLanguage(prefs.language)

        if (!snap.detected && SessionRepository.stateMachine.isActiveExecutionState()) {
            stopLoop()
            SessionRepository.transitionEngine(EngineState.UI_LOST, strings.notifUiLostTitle)
            NotificationHelper.notifyEvent(
                context = applicationContext,
                id = 5003,
                title = strings.notifUiLostTitle,
                body = SessionRepository.config.value.targetPlatform.name,
                prefs = prefs.notifications,
                isAllowedByToggle = prefs.notifications.onUiLost
            )
        } else if (snap.detected &&
            runtime.engineState == EngineState.UI_LOST &&
            prefs.autoResumeOnUiReturn &&
            !SessionRepository.stateMachine.snapshot.value.pausedByUser &&
            !SessionRepository.stateMachine.snapshot.value.stoppedByUser
        ) {
            SessionRepository.transitionEngine(EngineState.RECOVERING, "Target UI restored")
            SessionRepository.transitionEngine(EngineState.RUNNING, "Resumed after UI return")
        }
    }

    override fun onInterrupt() {
        stopLoop()
        SessionRepository.transitionEngine(EngineState.PAUSED, "Accessibility interrupted")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        stopLoop()
        SessionRepository.setTargetUiDetected(false)
        SessionRepository.setAccessibilityConnected(false)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        stopLoop()
        if (::networkMonitor.isInitialized) {
            networkMonitor.stopListening()
        }
        SessionRepository.setTargetUiDetected(false)
        SessionRepository.setAccessibilityConnected(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startLoopIfNeeded() {
        if (loopJob?.isActive == true) return
        loopJob = serviceScope.launch {
            runAutomationLoop()
        }
    }

    private fun stopLoop() {
        loopJob?.cancel()
        loopJob = null
    }

    private fun inspectActiveTargetUi(force: Boolean = false): UiInspectionSnapshot {
        val now = System.currentTimeMillis()
        if (!force && now - lastUiCheckAtMs < 110L) {
            return UiInspectionSnapshot(
                detected = SessionRepository.runtime.value.targetUiDetected,
                packageName = "",
                hasEditableInput = false,
                observedInputText = "",
                visibleTexts = emptyList()
            )
        }
        lastUiCheckAtMs = now

        val ownPackage = applicationContext.packageName
        val platform = SessionRepository.config.value.targetPlatform
        val adapter = PlatformUiAdapterRegistry.forPlatform(platform)

        val candidateRoots = buildList {
            rootInActiveWindow?.let { add(it) }
            for (window in windows) {
                val winRoot = window.root ?: continue
                if (winRoot.packageName?.toString() != ownPackage) {
                    add(winRoot)
                }
            }
        }

        for (root in candidateRoots) {
            val pkg = root.packageName?.toString()
            if (pkg == ownPackage) continue
            val snap = adapter.inspect(root)
            if (snap.detected) {
                SessionRepository.setTargetUiDetected(true)
                return snap
            }
        }
        SessionRepository.setTargetUiDetected(false)
        return UiInspectionSnapshot(false, "", false, "", emptyList())
    }

    private suspend fun runAutomationLoop() {
        val cfg = SessionRepository.config.value
        val prefs = SessionRepository.preferences.value
        val strings = AppStrings.forLanguage(prefs.language)
        val runtime = SessionRepository.runtime.value

        if (!inspectActiveTargetUi(force = true).detected) {
            SessionRepository.transitionEngine(EngineState.UI_LOST, strings.notifUiLostTitle)
            return
        }

        val storage = StorageMonitor.checkInternalStorage(applicationContext)
        if (storage.isLowStorage) {
            NotificationHelper.notifyEvent(
                context = applicationContext,
                id = 5007,
                title = strings.notifLowStorageTitle,
                body = strings.lowStorageWarning,
                prefs = prefs.notifications,
                isAllowedByToggle = prefs.notifications.onLowStorage
            )
        }

        val startIdx = if (prefs.searchMode == SearchMode.RESTART_FROM_ZERO) 0L else runtime.currentCandidateIndex
        val startLen = if (prefs.searchMode == SearchMode.RESTART_FROM_ZERO) cfg.minLength else runtime.currentLength
        val startImport = if (prefs.searchMode == SearchMode.RESTART_FROM_ZERO) 0 else runtime.currentImportIndex

        val sequence = CandidateGenerator.createSequence(
            mode = cfg.generationMode,
            fixedLength = cfg.fixedLength,
            patternMask = cfg.patternMask,
            charSetConfig = cfg.charSetConfig,
            orderMode = cfg.orderMode,
            shuffleSeed = runtime.shuffleSeed,
            startIndex = startIdx,
            quickPosition = cfg.quickPosition,
            underscoreAsWildcard = cfg.underscoreAsWildcard,
            platform = cfg.targetPlatform,
            minLength = cfg.minLength,
            maxLength = cfg.maxLength,
            startLength = startLen,
            prefix = cfg.prefix,
            suffix = cfg.suffix,
            contains = cfg.contains,
            importedList = cfg.importedList,
            startImportIndex = startImport
        )
        val iterator = sequence.iterator()

        while (coroutineContextActive() && SessionRepository.stateMachine.isActiveExecutionState()) {
            val liveConfig = SessionRepository.config.value
            val livePrefs = SessionRepository.preferences.value
            val liveStrings = AppStrings.forLanguage(livePrefs.language)
            val liveRuntime = SessionRepository.runtime.value

            if (!networkMonitor.isConnected()) {
                SessionRepository.transitionEngine(EngineState.NETWORK_ERROR, liveStrings.notifNetworkLostTitle)
                SessionRepository.logError(liveConfig.targetPlatform, "OFFLINE", liveStrings.notifNetworkLostTitle)
                NotificationHelper.notifyEvent(
                    applicationContext, 5004, liveStrings.notifNetworkLostTitle,
                    liveStrings.offlineSubtitle, livePrefs.notifications, livePrefs.notifications.onNetworkLost
                )
                break
            }

            if (!inspectActiveTargetUi(force = true).detected) {
                SessionRepository.transitionEngine(EngineState.UI_LOST, liveStrings.notifUiLostTitle)
                NotificationHelper.notifyEvent(
                    applicationContext, 5003, liveStrings.notifUiLostTitle,
                    liveConfig.targetPlatform.name, livePrefs.notifications, livePrefs.notifications.onUiLost
                )
                break
            }

            val dueRetry = SessionRepository.popDueRetry(liveConfig.targetPlatform)
            val candidate = if (dueRetry != null) {
                IndexedCandidate(
                    index = liveRuntime.currentCandidateIndex,
                    length = dueRetry.normalizedUsername.length,
                    value = dueRetry.normalizedUsername,
                    categoryTag = "Retry"
                )
            } else {
                var nextItem: IndexedCandidate? = null
                while (iterator.hasNext()) {
                    val item = iterator.next()
                    if (livePrefs.searchMode == SearchMode.SKIP_CHECKED &&
                        SessionRepository.isAlreadyChecked(liveConfig.targetPlatform, item.value)
                    ) {
                        SessionRepository.recordSkippedDuplicate()
                        continue
                    }
                    nextItem = item
                    break
                }
                nextItem
            }

            if (candidate == null) {
                SessionRepository.transitionEngine(EngineState.COMPLETED, liveStrings.notifCompletedTitle)
                NotificationHelper.notifyEvent(
                    applicationContext, 5002, liveStrings.notifCompletedTitle,
                    liveConfig.targetPlatform.name, livePrefs.notifications, livePrefs.notifications.onSearchCompleted
                )
                break
            }

            // Step 1: Locate & focus input field without clicking Done/Save
            val inputPt = liveRuntime.targetInputPoint
            var inputNode = findTargetEditableNode(inputPt.x, inputPt.y)
            if (inputNode == null) {
                dispatchTapWithShieldPassThrough(inputPt.x.toFloat(), inputPt.y.toFloat())
                delay(150L)
                if (!SessionRepository.stateMachine.isActiveExecutionState()) break
                inputNode = findTargetEditableNode(inputPt.x, inputPt.y)
            }

            if (inputNode == null) {
                SessionRepository.transitionEngine(EngineState.PAUSED, "Target input field not found")
                SessionRepository.logError(liveConfig.targetPlatform, "INPUT_NOT_FOUND", "Target editable node missing")
                break
            }

            setNodeText(inputNode, "")
            delay(35L)

            val activeNode = findTargetEditableNode(inputPt.x, inputPt.y) ?: inputNode
            enterCandidateText(activeNode, candidate.value, liveConfig.inputSpeedMode)

            // Step 2: Multi-signal polling & verification
            SessionRepository.transitionEngine(EngineState.VERIFYING, "Verifying ${candidate.value}")
            val validated = pollAndValidate(
                platform = liveConfig.targetPlatform,
                candidate = candidate.value,
                greenPt = liveRuntime.targetCheckPoint,
                redPt = liveRuntime.targetErrorPoint,
                pollIntervalMs = liveConfig.pollingIntervalMs,
                maxTimeoutMs = liveConfig.maxResponseTimeoutMs
            )

            if (!SessionRepository.stateMachine.isActiveExecutionState()) break

            // Step 3: Persist checked + available outcomes
            SessionRepository.transitionEngine(EngineState.SAVING, "Saving ${candidate.value}")
            val nextIdx = if (dueRetry != null) liveRuntime.currentCandidateIndex else candidate.index + 1L
            SessionRepository.recordOutcome(
                platform = liveConfig.targetPlatform,
                candidate = candidate.value,
                categoryTag = candidate.categoryTag,
                status = validated.status,
                candidateIndex = nextIdx,
                candidateLength = candidate.length,
                importIndex = candidate.importIndex,
                message = "${validated.status.name}: ${candidate.value}"
            )

            when (validated.status) {
                UsernameStatus.AVAILABLE -> {
                    NotificationHelper.notifyEvent(
                        applicationContext,
                        5001,
                        liveStrings.notifAvailableTitle,
                        "@${candidate.value} (${liveConfig.targetPlatform.name})",
                        livePrefs.notifications,
                        livePrefs.notifications.onUsernameFound
                    )
                }
                UsernameStatus.RATE_LIMITED -> {
                    SessionRepository.logError(liveConfig.targetPlatform, "RATE_LIMITED", validated.reason)
                    SessionRepository.transitionEngine(EngineState.RATE_LIMITED, liveStrings.notifRateLimitedTitle)
                    NotificationHelper.notifyEvent(
                        applicationContext, 5005, liveStrings.notifRateLimitedTitle,
                        validated.reason, livePrefs.notifications, livePrefs.notifications.onRateLimited
                    )
                    break
                }
                UsernameStatus.NETWORK_ERROR -> {
                    SessionRepository.logError(liveConfig.targetPlatform, "NETWORK_ERROR", validated.reason)
                    SessionRepository.transitionEngine(EngineState.NETWORK_ERROR, liveStrings.notifNetworkLostTitle)
                    break
                }
                UsernameStatus.TIMEOUT -> {
                    if (SessionRepository.runtime.value.consecutiveTimeouts >= 3) {
                        SessionRepository.transitionEngine(EngineState.PAUSED, "3 consecutive timeouts")
                        break
                    }
                }
                else -> {}
            }

            val afterRuntime = SessionRepository.runtime.value
            if (liveConfig.batchSafetyGuardEnabled &&
                afterRuntime.sessionChecksCount >= liveConfig.batchSafetyLimit
            ) {
                SessionRepository.transitionEngine(
                    EngineState.PAUSED,
                    "Batch guard limit (${liveConfig.batchSafetyLimit}) reached"
                )
                break
            }

            SessionRepository.transitionEngine(EngineState.RUNNING, "Next handle")
            val cooldown = if (livePrefs.speedMode == SpeedMode.ADAPTIVE) {
                liveConfig.postCheckCooldownMs + 250L
            } else {
                liveConfig.postCheckCooldownMs
            }
            delay(cooldown)
        }
    }

    private suspend fun coroutineContextActive(): Boolean {
        return kotlinx.coroutines.currentCoroutineContext().isActive
    }

    private suspend fun enterCandidateText(
        node: AccessibilityNodeInfo,
        text: String,
        speedMode: InputSpeedMode
    ) {
        when (speedMode) {
            InputSpeedMode.INSTANT_PASTE -> {
                if (text.length > 1) {
                    setNodeText(node, text.dropLast(1))
                    delay(18L)
                } else {
                    setNodeText(node, "")
                    delay(12L)
                }
                setNodeText(node, text)
                delay(25L)
            }
            InputSpeedMode.ULTRA_FAST_KEYSTROKES -> {
                for (i in text.indices) {
                    if (!SessionRepository.stateMachine.isActiveExecutionState()) return
                    setNodeText(node, text.substring(0, i + 1))
                    delay(Random.nextLong(50L, 81L))
                }
            }
        }
    }

    private suspend fun pollAndValidate(
        platform: TargetPlatform,
        candidate: String,
        greenPt: ScreenPoint,
        redPt: ScreenPoint,
        pollIntervalMs: Long,
        maxTimeoutMs: Long
    ): ValidatedOutcome {
        val startMs = System.currentTimeMillis()
        while (coroutineContextActive() && SessionRepository.stateMachine.isActiveExecutionState()) {
            val snap = inspectActiveTargetUi(force = true)
            val (hasGreen, hasRed) = sampleDualPoints(greenPt, redPt)

            val candidateOutcome = ResultValidator.validate(
                SignalValidationInput(
                    platform = platform,
                    checkedUsername = candidate,
                    observedInputText = snap.observedInputText,
                    accessibilityTexts = snap.visibleTexts,
                    hasGreenIndicatorPixel = hasGreen,
                    hasRedIndicatorPixel = hasRed,
                    timedOut = false,
                    networkDisconnected = !networkMonitor.isConnected()
                )
            )

            if (candidateOutcome.status == UsernameStatus.AVAILABLE ||
                candidateOutcome.status == UsernameStatus.TAKEN ||
                candidateOutcome.status == UsernameStatus.RESERVED ||
                candidateOutcome.status == UsernameStatus.INVALID ||
                candidateOutcome.status == UsernameStatus.RATE_LIMITED ||
                candidateOutcome.status == UsernameStatus.NETWORK_ERROR
            ) {
                return candidateOutcome
            }

            if (System.currentTimeMillis() - startMs >= maxTimeoutMs) {
                return ResultValidator.validate(
                    SignalValidationInput(
                        platform = platform,
                        checkedUsername = candidate,
                        observedInputText = snap.observedInputText,
                        accessibilityTexts = snap.visibleTexts,
                        hasGreenIndicatorPixel = hasGreen,
                        hasRedIndicatorPixel = hasRed,
                        timedOut = true,
                        networkDisconnected = !networkMonitor.isConnected()
                    )
                )
            }
            delay(pollIntervalMs)
        }
        return ValidatedOutcome(UsernameStatus.UNKNOWN, "Stopped", false)
    }

    private suspend fun sampleDualPoints(
        greenPt: ScreenPoint,
        redPt: ScreenPoint
    ): Pair<Boolean, Boolean> {
        return try {
            val bitmap = captureScreenSoftwareBitmap() ?: return false to false
            withContext(Dispatchers.Default) {
                try {
                    val green = hasColorMatchInCross(bitmap, greenPt.x, greenPt.y, checkGreen = true)
                    val red = hasColorMatchInCross(bitmap, redPt.x, redPt.y, checkGreen = false)
                    green to red
                } finally {
                    if (!bitmap.isRecycled) {
                        bitmap.recycle()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            false to false
        }
    }

    private fun hasColorMatchInCross(
        bitmap: Bitmap,
        centerX: Int,
        centerY: Int,
        checkGreen: Boolean
    ): Boolean {
        if (bitmap.width <= 0 || bitmap.height <= 0) return false
        val cx = centerX.coerceIn(0, bitmap.width - 1)
        val cy = centerY.coerceIn(0, bitmap.height - 1)

        val offsets = arrayOf(
            0 to 0, -2 to 0, 2 to 0, 0 to -2, 0 to 2, 0 to -3, 0 to 3
        )
        val hsv = FloatArray(3)
        for ((dx, dy) in offsets) {
            val px = (cx + dx).coerceIn(0, bitmap.width - 1)
            val py = (cy + dy).coerceIn(0, bitmap.height - 1)
            val pixel = bitmap.getPixel(px, py)
            Color.RGBToHSV(Color.red(pixel), Color.green(pixel), Color.blue(pixel), hsv)
            if (hsv[1] <= 0.35f || hsv[2] <= 0.35f) continue
            if (checkGreen && hsv[0] in 90f..160f) return true
            if (!checkGreen && (hsv[0] in 0f..20f || hsv[0] in 340f..360f)) return true
        }
        return false
    }

    private suspend fun captureScreenSoftwareBitmap(): Bitmap? =
        suspendCancellableCoroutine { continuation ->
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        val buffer = screenshot.hardwareBuffer
                        var hwBitmap: Bitmap? = null
                        var swBitmap: Bitmap? = null
                        try {
                            hwBitmap = Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace)
                            swBitmap = hwBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                        } finally {
                            hwBitmap?.recycle()
                            buffer.close()
                        }
                        if (continuation.isActive) {
                            continuation.resume(swBitmap)
                        } else {
                            swBitmap?.recycle()
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
            )
        }

    private suspend fun dispatchTapWithShieldPassThrough(x: Float, y: Float): Boolean {
        withContext(Dispatchers.Main.immediate) {
            FloatingClickerService.setTouchShieldPassThrough(true)
        }
        delay(25L)
        return try {
            dispatchTap(x, y)
        } finally {
            withContext(NonCancellable + Dispatchers.Main.immediate) {
                FloatingClickerService.setTouchShieldPassThrough(false)
            }
        }
    }

    private suspend fun dispatchTap(x: Float, y: Float): Boolean =
        suspendCancellableCoroutine { continuation ->
            val path = Path().apply { moveTo(x.coerceAtLeast(1f), y.coerceAtLeast(1f)) }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 45L)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()

            val dispatched = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (continuation.isActive) continuation.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (continuation.isActive) continuation.resume(false)
                    }
                },
                null
            )
            if (!dispatched && continuation.isActive) continuation.resume(false)
        }

    private fun setNodeText(node: AccessibilityNodeInfo, text: String): Boolean {
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findTargetEditableNode(targetX: Int, targetY: Int): AccessibilityNodeInfo? {
        val root = rootInActiveWindow
        if (root != null) {
            val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (focused != null && focused.isEditable) return focused
            val match = findBestEditableAtPoint(root, targetX, targetY)
            if (match != null) return match
        }
        for (window in windows) {
            val winRoot = window.root ?: continue
            val match = findBestEditableAtPoint(winRoot, targetX, targetY)
            if (match != null) return match
        }
        return null
    }

    private fun findBestEditableAtPoint(
        root: AccessibilityNodeInfo,
        x: Int,
        y: Int
    ): AccessibilityNodeInfo? {
        var bestNode: AccessibilityNodeInfo? = null
        var bestArea = Long.MAX_VALUE
        val rect = Rect()

        fun traverse(node: AccessibilityNodeInfo) {
            if (node.isVisibleToUser && node.isEditable) {
                node.getBoundsInScreen(rect)
                if (rect.contains(x, y)) {
                    val area = rect.width().toLong() * rect.height().toLong()
                    if (area in 1 until bestArea) {
                        bestArea = area
                        bestNode = node
                    }
                }
            }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                traverse(child)
            }
        }

        traverse(root)
        return bestNode
    }
}
