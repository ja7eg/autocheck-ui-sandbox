package com.handleprobe.clicker

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.util.UUID

enum class AutomationStatus {
    IDLE,
    RUNNING,
    PAUSED
}

data class ScreenPoint(
    val x: Int,
    val y: Int
)

data class NotificationPreferences(
    val enabled: Boolean = true,
    val sound: Boolean = true,
    val vibration: Boolean = true,
    val onUsernameFound: Boolean = true,
    val onSearchCompleted: Boolean = true,
    val onUiLost: Boolean = true,
    val onPermissionRevoked: Boolean = true,
    val onNetworkLost: Boolean = true,
    val onRateLimited: Boolean = true,
    val onLowStorage: Boolean = true,
    val onStopped: Boolean = true
)

data class AppPreferences(
    val language: AppLanguage = AppLanguage.fromSystemOrCode(null),
    val theme: AppThemeMode = AppThemeMode.DARK,
    val searchMode: SearchMode = SearchMode.SKIP_CHECKED,
    val speedMode: SpeedMode = SpeedMode.STANDARD,
    val autoResumeOnUiReturn: Boolean = false,
    val overlaySize: OverlaySize = OverlaySize.STANDARD,
    val overlayTransparency: Float = 0.94f,
    val overlayPortraitX: Int = 40,
    val overlayPortraitY: Int = 260,
    val overlayLandscapeX: Int = 40,
    val overlayLandscapeY: Int = 120,
    val notifications: NotificationPreferences = NotificationPreferences()
)

data class AutomationConfig(
    val targetPlatform: TargetPlatform = TargetPlatform.INSTAGRAM,
    val generationMode: GenerationMode = GenerationMode.FIXED_LENGTH,
    val fixedLength: Int = 4,
    val minLength: Int = 4,
    val maxLength: Int = 5,
    val prefix: String = "",
    val suffix: String = "",
    val contains: String = "",
    val patternMask: String = "uzb___",
    val quickPosition: QuickPosition = QuickPosition.BOTH,
    val underscoreAsWildcard: Boolean = true,
    val orderMode: OrderMode = OrderMode.SMART_RANDOM_SHUFFLE,
    val charSetConfig: CharSetConfig = CharSetConfig(),
    val importedList: List<String> = emptyList(),
    val inputSpeedMode: InputSpeedMode = InputSpeedMode.INSTANT_PASTE,
    val pollingIntervalMs: Long = 150L,
    val maxResponseTimeoutMs: Long = 3500L,
    val postCheckCooldownMs: Long = 400L,
    val batchSafetyGuardEnabled: Boolean = true,
    val batchSafetyLimit: Int = 50
)

data class AutomationRuntimeState(
    val status: AutomationStatus = AutomationStatus.IDLE,
    val engineState: EngineState = EngineState.IDLE,
    val overlayServiceRunning: Boolean = false,
    val accessibilityConnected: Boolean = false,
    val targetUiDetected: Boolean = false,
    val targetCalibrationValid: Boolean = true,
    val targetMarkersVisible: Boolean = false,
    val targetInputPoint: ScreenPoint = ScreenPoint(420, 620),
    val targetCheckPoint: ScreenPoint = ScreenPoint(940, 620),
    val targetErrorPoint: ScreenPoint = ScreenPoint(420, 710),
    val currentLength: Int = 4,
    val currentCandidateIndex: Long = 0L,
    val currentImportIndex: Int = 0,
    val shuffleSeed: Long = System.currentTimeMillis(),
    val generatedCount: Int = 0,
    val sessionChecksCount: Int = 0,
    val totalChecksCount: Int = 0,
    val availableCount: Int = 0,
    val takenCount: Int = 0,
    val invalidCount: Int = 0,
    val unknownCount: Int = 0,
    val skippedDuplicatesCount: Int = 0,
    val errorCount: Int = 0,
    val consecutiveTimeouts: Int = 0,
    val checksPerMinute: Int = 0,
    val sessionStartedAtMs: Long = 0L,
    val elapsedMs: Long = 0L,
    val currentCandidate: String = "",
    val activeSessionId: String? = null,
    val lastMessage: String = "Ready"
)

object SessionRepository {

    @Volatile
    private var initialized = false
    private lateinit var appContext: Context
    private lateinit var database: HandleProbeDatabase
    val stateMachine = AppStateMachine()

    private val recentCheckTimestamps = ArrayDeque<Long>()

    private val _config = MutableStateFlow(AutomationConfig())
    val config: StateFlow<AutomationConfig> = _config.asStateFlow()

    private val _preferences = MutableStateFlow(AppPreferences())
    val preferences: StateFlow<AppPreferences> = _preferences.asStateFlow()

    private val _runtime = MutableStateFlow(AutomationRuntimeState())
    val runtime: StateFlow<AutomationRuntimeState> = _runtime.asStateFlow()

    private val _foundHandles = MutableStateFlow<List<AvailableUsernameRecord>>(emptyList())
    val foundHandles: StateFlow<List<AvailableUsernameRecord>> = _foundHandles.asStateFlow()

    private val _totalResultsCount = MutableStateFlow(0)
    val totalResultsCount: StateFlow<Int> = _totalResultsCount.asStateFlow()

    private val _totalCheckedCount = MutableStateFlow(0)
    val totalCheckedCount: StateFlow<Int> = _totalCheckedCount.asStateFlow()

    private val _sessions = MutableStateFlow<List<SearchSessionRecord>>(emptyList())
    val sessions: StateFlow<List<SearchSessionRecord>> = _sessions.asStateFlow()

    private val _checkedHistory = MutableStateFlow<List<CheckedUsernameRecord>>(emptyList())
    val checkedHistory: StateFlow<List<CheckedUsernameRecord>> = _checkedHistory.asStateFlow()

    private val _errorLogs = MutableStateFlow<List<ErrorLogRecord>>(emptyList())
    val errorLogs: StateFlow<List<ErrorLogRecord>> = _errorLogs.asStateFlow()

    private val _storageStatus = MutableStateFlow(StorageStatus(0L, 0L, false))
    val storageStatus: StateFlow<StorageStatus> = _storageStatus.asStateFlow()

    @Synchronized
    fun ensureInitialized(context: Context) {
        if (initialized) return
        appContext = context.applicationContext
        database = HandleProbeDatabase(appContext)
        loadFromDatabase()
        initialized = true
    }

    private fun loadFromDatabase() {
        database.loadAppSettingsJson()?.let { raw ->
            runCatching {
                val obj = JSONObject(raw)
                val notifObj = obj.optJSONObject("notifications")
                val prefs = AppPreferences(
                    language = AppLanguage.valueOf(obj.optString("language", AppLanguage.UZ.name)),
                    theme = AppThemeMode.valueOf(obj.optString("theme", AppThemeMode.DARK.name)),
                    searchMode = SearchMode.valueOf(obj.optString("searchMode", SearchMode.SKIP_CHECKED.name)),
                    speedMode = SpeedMode.valueOf(obj.optString("speedMode", SpeedMode.STANDARD.name)),
                    autoResumeOnUiReturn = obj.optBoolean("autoResumeOnUiReturn", false),
                    overlaySize = OverlaySize.valueOf(obj.optString("overlaySize", OverlaySize.STANDARD.name)),
                    overlayTransparency = obj.optDouble("overlayTransparency", 0.94).toFloat().coerceIn(0.5f, 1.0f),
                    overlayPortraitX = obj.optInt("overlayPortraitX", 40),
                    overlayPortraitY = obj.optInt("overlayPortraitY", 260),
                    overlayLandscapeX = obj.optInt("overlayLandscapeX", 40),
                    overlayLandscapeY = obj.optInt("overlayLandscapeY", 120),
                    notifications = if (notifObj != null) {
                        NotificationPreferences(
                            enabled = notifObj.optBoolean("enabled", true),
                            sound = notifObj.optBoolean("sound", true),
                            vibration = notifObj.optBoolean("vibration", true),
                            onUsernameFound = notifObj.optBoolean("onUsernameFound", true),
                            onSearchCompleted = notifObj.optBoolean("onSearchCompleted", true),
                            onUiLost = notifObj.optBoolean("onUiLost", true),
                            onPermissionRevoked = notifObj.optBoolean("onPermissionRevoked", true),
                            onNetworkLost = notifObj.optBoolean("onNetworkLost", true),
                            onRateLimited = notifObj.optBoolean("onRateLimited", true),
                            onLowStorage = notifObj.optBoolean("onLowStorage", true),
                            onStopped = notifObj.optBoolean("onStopped", true)
                        )
                    } else {
                        NotificationPreferences()
                    }
                )
                _preferences.value = prefs

                obj.optJSONObject("generatorConfig")?.let { g ->
                    val platform = TargetPlatform.valueOf(g.optString("targetPlatform", TargetPlatform.INSTAGRAM.name))
                    val imported = ArrayList<String>()
                    g.optJSONArray("importedList")?.let { arr ->
                        for (i in 0 until arr.length()) imported.add(arr.optString(i))
                    }
                    _config.value = AutomationConfig(
                        targetPlatform = platform,
                        generationMode = GenerationMode.valueOf(g.optString("generationMode", GenerationMode.FIXED_LENGTH.name)),
                        fixedLength = CandidateGenerator.clampLengthForPlatform(g.optInt("fixedLength", 4), platform),
                        minLength = CandidateGenerator.clampLengthForPlatform(g.optInt("minLength", 4), platform),
                        maxLength = CandidateGenerator.clampLengthForPlatform(g.optInt("maxLength", 5), platform),
                        prefix = g.optString("prefix", ""),
                        suffix = g.optString("suffix", ""),
                        contains = g.optString("contains", ""),
                        patternMask = g.optString("patternMask", "uzb___"),
                        quickPosition = QuickPosition.valueOf(g.optString("quickPosition", QuickPosition.BOTH.name)),
                        underscoreAsWildcard = g.optBoolean("underscoreAsWildcard", true),
                        orderMode = OrderMode.valueOf(g.optString("orderMode", OrderMode.SMART_RANDOM_SHUFFLE.name)),
                        charSetConfig = CharSetConfig(
                            includeLowercase = g.optBoolean("includeLowercase", true),
                            includeDigits = g.optBoolean("includeDigits", true),
                            includeUnderscore = g.optBoolean("includeUnderscore", false),
                            includeDot = platform != TargetPlatform.TELEGRAM && g.optBoolean("includeDot", false),
                            excludeChars = g.optString("excludeChars", "")
                        ),
                        importedList = imported,
                        inputSpeedMode = InputSpeedMode.valueOf(g.optString("inputSpeedMode", InputSpeedMode.INSTANT_PASTE.name)),
                        maxResponseTimeoutMs = g.optLong("maxResponseTimeoutMs", 3500L).coerceIn(2000L, 6000L),
                        postCheckCooldownMs = g.optLong("postCheckCooldownMs", 400L).coerceIn(200L, 5000L),
                        batchSafetyGuardEnabled = g.optBoolean("batchSafetyGuardEnabled", true),
                        batchSafetyLimit = g.optInt("batchSafetyLimit", 50).coerceIn(10, 500)
                    )
                }
            }
        }

        val activePlatform = _config.value.targetPlatform
        val cp = database.loadCheckpoint(activePlatform)
        val target = database.loadTargetCalibration(activePlatform)
        _runtime.update {
            it.copy(
                currentLength = cp.currentLength,
                currentCandidateIndex = cp.cursorIndex.toLongOrNull() ?: 0L,
                currentImportIndex = cp.importIndex,
                shuffleSeed = cp.shuffleSeed.toLongOrNull() ?: System.currentTimeMillis(),
                generatedCount = cp.generatedCount,
                targetInputPoint = target?.let { t -> ScreenPoint(t.inputX, t.inputY) } ?: it.targetInputPoint,
                targetCheckPoint = target?.let { t -> ScreenPoint(t.checkX, t.checkY) } ?: it.targetCheckPoint,
                targetErrorPoint = target?.let { t -> ScreenPoint(t.errorX, t.errorY) } ?: it.targetErrorPoint
            )
        }
        refreshDatabaseViews()
    }

    fun refreshDatabaseViews() {
        if (!initialized) return
        _foundHandles.value = database.queryResultsPage(limit = 200, offset = 0)
        _totalResultsCount.value = database.countAvailableResults()
        _totalCheckedCount.value = database.countChecked()
        _sessions.value = database.listSessions(limit = 100, offset = 0)
        _checkedHistory.value = database.listCheckedPage(limit = 200, offset = 0)
        _errorLogs.value = database.listErrorLogs(limit = 100, offset = 0)
        _storageStatus.value = StorageMonitor.checkInternalStorage(appContext)
    }

    fun queryResultsPage(
        search: String = "",
        platform: TargetPlatform? = null,
        lengthFilter: Int? = null,
        statusFilter: UsernameStatus? = null,
        favoritesOnly: Boolean = false,
        sortOrder: ResultsSortOrder = ResultsSortOrder.NEWEST,
        limit: Int = 50,
        offset: Int = 0
    ): List<AvailableUsernameRecord> {
        if (!initialized) return emptyList()
        return database.queryResultsPage(
            search = search,
            platform = platform,
            lengthFilter = lengthFilter,
            statusFilter = statusFilter,
            favoritesOnly = favoritesOnly,
            sortOrder = sortOrder,
            limit = limit,
            offset = offset
        )
    }

    private fun persistSettingsAndConfig() {
        if (!initialized) return
        val prefs = _preferences.value
        val cfg = _config.value
        val obj = JSONObject().apply {
            put("language", prefs.language.name)
            put("theme", prefs.theme.name)
            put("searchMode", prefs.searchMode.name)
            put("speedMode", prefs.speedMode.name)
            put("autoResumeOnUiReturn", prefs.autoResumeOnUiReturn)
            put("overlaySize", prefs.overlaySize.name)
            put("overlayTransparency", prefs.overlayTransparency.toDouble())
            put("overlayPortraitX", prefs.overlayPortraitX)
            put("overlayPortraitY", prefs.overlayPortraitY)
            put("overlayLandscapeX", prefs.overlayLandscapeX)
            put("overlayLandscapeY", prefs.overlayLandscapeY)
            put("notifications", JSONObject().apply {
                put("enabled", prefs.notifications.enabled)
                put("sound", prefs.notifications.sound)
                put("vibration", prefs.notifications.vibration)
                put("onUsernameFound", prefs.notifications.onUsernameFound)
                put("onSearchCompleted", prefs.notifications.onSearchCompleted)
                put("onUiLost", prefs.notifications.onUiLost)
                put("onPermissionRevoked", prefs.notifications.onPermissionRevoked)
                put("onNetworkLost", prefs.notifications.onNetworkLost)
                put("onRateLimited", prefs.notifications.onRateLimited)
                put("onLowStorage", prefs.notifications.onLowStorage)
                put("onStopped", prefs.notifications.onStopped)
            })
            put("generatorConfig", JSONObject().apply {
                put("targetPlatform", cfg.targetPlatform.name)
                put("generationMode", cfg.generationMode.name)
                put("fixedLength", cfg.fixedLength)
                put("minLength", cfg.minLength)
                put("maxLength", cfg.maxLength)
                put("prefix", cfg.prefix)
                put("suffix", cfg.suffix)
                put("contains", cfg.contains)
                put("patternMask", cfg.patternMask)
                put("quickPosition", cfg.quickPosition.name)
                put("underscoreAsWildcard", cfg.underscoreAsWildcard)
                put("orderMode", cfg.orderMode.name)
                put("includeLowercase", cfg.charSetConfig.includeLowercase)
                put("includeDigits", cfg.charSetConfig.includeDigits)
                put("includeUnderscore", cfg.charSetConfig.includeUnderscore)
                put("includeDot", cfg.charSetConfig.includeDot)
                put("excludeChars", cfg.charSetConfig.excludeChars)
                put("importedList", JSONArray(cfg.importedList))
                put("inputSpeedMode", cfg.inputSpeedMode.name)
                put("maxResponseTimeoutMs", cfg.maxResponseTimeoutMs)
                put("postCheckCooldownMs", cfg.postCheckCooldownMs)
                put("batchSafetyGuardEnabled", cfg.batchSafetyGuardEnabled)
                put("batchSafetyLimit", cfg.batchSafetyLimit)
            })
        }
        database.saveAppSettingsJson(obj.toString())
    }

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        _preferences.update(transform)
        persistSettingsAndConfig()
    }

    fun updateConfig(transform: (AutomationConfig) -> AutomationConfig) {
        _config.update(transform)
        persistSettingsAndConfig()
    }

    fun switchPlatform(platform: TargetPlatform) {
        updateConfig { cfg ->
            val minSafe = maxOf(CandidateGenerator.recommendedMinLengthForPlatform(platform), cfg.minLength)
            val maxSafe = maxOf(minSafe, cfg.maxLength.coerceAtMost(CandidateGenerator.maxLengthForPlatform(platform)))
            cfg.copy(
                targetPlatform = platform,
                fixedLength = CandidateGenerator.clampLengthForPlatform(cfg.fixedLength, platform),
                minLength = minSafe,
                maxLength = maxSafe,
                patternMask = CandidateGenerator.sanitizePatternInput(cfg.patternMask, platform),
                charSetConfig = if (platform == TargetPlatform.TELEGRAM) {
                    cfg.charSetConfig.copy(includeDot = false)
                } else {
                    cfg.charSetConfig
                }
            )
        }
        if (initialized) {
            val cp = database.loadCheckpoint(platform)
            val target = database.loadTargetCalibration(platform)
            _runtime.update {
                it.copy(
                    currentLength = cp.currentLength,
                    currentCandidateIndex = cp.cursorIndex.toLongOrNull() ?: 0L,
                    currentImportIndex = cp.importIndex,
                    shuffleSeed = cp.shuffleSeed.toLongOrNull() ?: System.currentTimeMillis(),
                    targetInputPoint = target?.let { t -> ScreenPoint(t.inputX, t.inputY) } ?: it.targetInputPoint,
                    targetCheckPoint = target?.let { t -> ScreenPoint(t.checkX, t.checkY) } ?: it.targetCheckPoint,
                    targetErrorPoint = target?.let { t -> ScreenPoint(t.errorX, t.errorY) } ?: it.targetErrorPoint
                )
            }
        }
    }

    fun setOverlayServiceRunning(running: Boolean) {
        _runtime.update { it.copy(overlayServiceRunning = running) }
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _runtime.update {
            it.copy(
                accessibilityConnected = connected,
                targetUiDetected = if (connected) it.targetUiDetected else false
            )
        }
        if (!connected && _runtime.value.status == AutomationStatus.RUNNING) {
            transitionEngine(
                target = EngineState.WAITING_FOR_PERMISSION,
                reason = "Accessibility permission lost",
                manualUserAction = false
            )
        }
    }

    fun setTargetUiDetected(detected: Boolean) {
        _runtime.update {
            if (it.targetUiDetected == detected) it else it.copy(targetUiDetected = detected)
        }
    }

    fun setTargetCalibrationValid(valid: Boolean) {
        _runtime.update { it.copy(targetCalibrationValid = valid) }
    }

    fun toggleTargetMarkersVisible() {
        _runtime.update { it.copy(targetMarkersVisible = !it.targetMarkersVisible) }
    }

    fun saveTargetPoints(
        platform: TargetPlatform,
        inputPt: ScreenPoint? = null,
        checkPt: ScreenPoint? = null,
        errorPt: ScreenPoint? = null,
        screenWidth: Int,
        screenHeight: Int,
        densityDpi: Int,
        orientation: String
    ) {
        val current = _runtime.value
        val nextIn = inputPt ?: current.targetInputPoint
        val nextChk = checkPt ?: current.targetCheckPoint
        val nextErr = errorPt ?: current.targetErrorPoint
        _runtime.update {
            it.copy(
                targetInputPoint = nextIn,
                targetCheckPoint = nextChk,
                targetErrorPoint = nextErr,
                targetCalibrationValid = true
            )
        }
        if (initialized) {
            database.saveTargetCalibration(
                TargetCalibrationRecord(
                    platform = platform,
                    inputX = nextIn.x,
                    inputY = nextIn.y,
                    checkX = nextChk.x,
                    checkY = nextChk.y,
                    errorX = nextErr.x,
                    errorY = nextErr.y,
                    screenWidth = screenWidth,
                    screenHeight = screenHeight,
                    densityDpi = densityDpi,
                    orientation = orientation,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun transitionEngine(
        target: EngineState,
        reason: String,
        manualUserAction: Boolean = false
    ): Boolean {
        val sessionId = if (target == EngineState.INITIALIZING || target == EngineState.RUNNING) {
            _runtime.value.activeSessionId ?: "sess-${UUID.randomUUID().toString().take(8)}"
        } else {
            null
        }
        val res = stateMachine.transitionTo(
            target = target,
            reason = reason,
            sessionId = sessionId,
            clearSessionId = target == EngineState.STOPPED || target == EngineState.IDLE,
            manualUserAction = manualUserAction
        )
        if (!res.ok) return false

        val compatStatus = when (target) {
            EngineState.RUNNING, EngineState.VERIFYING, EngineState.SAVING -> AutomationStatus.RUNNING
            EngineState.PAUSED, EngineState.UI_LOST, EngineState.RATE_LIMITED,
            EngineState.NETWORK_ERROR, EngineState.WAITING_FOR_PERMISSION, EngineState.RECOVERING -> AutomationStatus.PAUSED
            else -> AutomationStatus.IDLE
        }

        val now = System.currentTimeMillis()
        val startedAt = if (target == EngineState.RUNNING && _runtime.value.sessionStartedAtMs == 0L) {
            now
        } else if (target == EngineState.IDLE || target == EngineState.STOPPED) {
            0L
        } else {
            _runtime.value.sessionStartedAtMs
        }

        _runtime.update {
            it.copy(
                status = compatStatus,
                engineState = target,
                activeSessionId = res.snapshot.activeSessionId,
                targetMarkersVisible = if (compatStatus == AutomationStatus.RUNNING) false else it.targetMarkersVisible,
                sessionStartedAtMs = startedAt,
                lastMessage = reason
            )
        }

        if (initialized && res.snapshot.activeSessionId != null) {
            persistCurrentSessionRecord(ended = target == EngineState.COMPLETED || target == EngineState.STOPPED)
        }
        return true
    }

    fun setStatus(status: AutomationStatus, message: String? = null, manualUserAction: Boolean = false) {
        val mapped = when (status) {
            AutomationStatus.RUNNING -> EngineState.RUNNING
            AutomationStatus.PAUSED -> EngineState.PAUSED
            AutomationStatus.IDLE -> EngineState.IDLE
        }
        transitionEngine(mapped, message ?: mapped.name, manualUserAction = manualUserAction)
    }

    fun isAlreadyChecked(platform: TargetPlatform, candidate: String): Boolean {
        if (!initialized) return false
        return database.isHandleChecked(platform, CandidateGenerator.normalizeUsername(candidate))
    }

    fun recordSkippedDuplicate() {
        _runtime.update { it.copy(skippedDuplicatesCount = it.skippedDuplicatesCount + 1) }
    }

    fun recordOutcome(
        platform: TargetPlatform,
        candidate: String,
        categoryTag: String,
        status: UsernameStatus,
        candidateIndex: Long,
        candidateLength: Int,
        importIndex: Int = 0,
        message: String
    ) {
        val now = System.currentTimeMillis()
        recentCheckTimestamps.addLast(now)
        while (recentCheckTimestamps.isNotEmpty() && now - recentCheckTimestamps.first() > 60_000L) {
            recentCheckTimestamps.removeFirst()
        }
        val cpm = recentCheckTimestamps.size
        val sessionId = _runtime.value.activeSessionId ?: "manual"
        val norm = CandidateGenerator.normalizeUsername(candidate)

        if (initialized) {
            database.upsertCheckedUsername(
                CheckedUsernameRecord(
                    platform = platform,
                    normalizedUsername = norm,
                    username = candidate,
                    status = status,
                    sessionId = sessionId,
                    checkedAtMs = now,
                    source = if (_config.value.generationMode == GenerationMode.CUSTOM_LIST) "import" else "generator"
                )
            )
            if (status == UsernameStatus.AVAILABLE) {
                database.upsertAvailableResult(
                    AvailableUsernameRecord(
                        platform = platform,
                        normalizedUsername = norm,
                        username = candidate,
                        length = candidate.length,
                        status = status,
                        isFavorite = false,
                        sessionId = sessionId,
                        patternTag = categoryTag,
                        verifiedAtMs = now
                    )
                )
            } else if (status == UsernameStatus.TIMEOUT || status == UsernameStatus.NETWORK_ERROR) {
                database.enqueueRetry(
                    RetryQueueRecord(
                        id = UUID.randomUUID().toString(),
                        platform = platform,
                        normalizedUsername = norm,
                        reason = status,
                        attempts = 1,
                        nextRetryAtMs = now + 5_000L,
                        createdAtMs = now
                    )
                )
            }

            database.saveCheckpoint(
                GeneratorCheckpointRecord(
                    platform = platform,
                    sessionId = sessionId,
                    currentLength = candidateLength,
                    cursorIndex = candidateIndex.toString(),
                    shuffleSeed = _runtime.value.shuffleSeed.toString(),
                    importIndex = importIndex,
                    generatedCount = _runtime.value.generatedCount + 1,
                    updatedAtMs = now
                )
            )
        }

        _runtime.update { r ->
            val started = if (r.sessionStartedAtMs > 0L) r.sessionStartedAtMs else now
            r.copy(
                currentLength = candidateLength,
                currentCandidateIndex = candidateIndex,
                currentImportIndex = importIndex,
                currentCandidate = candidate,
                generatedCount = r.generatedCount + 1,
                sessionChecksCount = r.sessionChecksCount + 1,
                totalChecksCount = r.totalChecksCount + 1,
                availableCount = r.availableCount + if (status == UsernameStatus.AVAILABLE) 1 else 0,
                takenCount = r.takenCount + if (status == UsernameStatus.TAKEN) 1 else 0,
                invalidCount = r.invalidCount + if (status == UsernameStatus.INVALID) 1 else 0,
                unknownCount = r.unknownCount + if (status == UsernameStatus.UNKNOWN) 1 else 0,
                errorCount = r.errorCount + if (status == UsernameStatus.TIMEOUT || status == UsernameStatus.NETWORK_ERROR || status == UsernameStatus.RATE_LIMITED) 1 else 0,
                consecutiveTimeouts = if (status == UsernameStatus.TIMEOUT) r.consecutiveTimeouts + 1 else 0,
                checksPerMinute = cpm,
                elapsedMs = now - started,
                lastMessage = message
            )
        }

        if (initialized) {
            persistCurrentSessionRecord(ended = false)
            refreshDatabaseViews()
        }
    }

    fun logError(platform: TargetPlatform, code: String, message: String) {
        if (!initialized) return
        database.appendErrorLog(
            ErrorLogRecord(
                id = UUID.randomUUID().toString(),
                sessionId = _runtime.value.activeSessionId ?: "global",
                platform = platform,
                code = code,
                message = message,
                createdAtMs = System.currentTimeMillis()
            )
        )
        _errorLogs.value = database.listErrorLogs(limit = 100, offset = 0)
    }

    private fun persistCurrentSessionRecord(ended: Boolean) {
        val r = _runtime.value
        val cfg = _config.value
        val prefs = _preferences.value
        val sid = r.activeSessionId ?: return
        val now = System.currentTimeMillis()
        database.upsertSession(
            SearchSessionRecord(
                id = sid,
                platform = cfg.targetPlatform,
                searchMode = prefs.searchMode,
                speedMode = prefs.speedMode,
                state = r.engineState,
                startedAtMs = if (r.sessionStartedAtMs > 0L) r.sessionStartedAtMs else now,
                updatedAtMs = now,
                endedAtMs = if (ended) now else null,
                generatedCount = r.generatedCount,
                checkedCount = r.sessionChecksCount,
                availableCount = r.availableCount,
                takenCount = r.takenCount,
                invalidCount = r.invalidCount,
                unknownCount = r.unknownCount,
                skippedDuplicatesCount = r.skippedDuplicatesCount,
                errorCount = r.errorCount,
                currentUsername = r.currentCandidate,
                configSnapshotJson = "{}"
            )
        )
    }

    fun popDueRetry(platform: TargetPlatform): RetryQueueRecord? {
        if (!initialized) return null
        return database.popDueRetry(platform)
    }

    fun resetBatchCounterForResume() {
        _runtime.update { it.copy(sessionChecksCount = 0, consecutiveTimeouts = 0) }
    }

    fun resetSession(manualUserAction: Boolean = false) {
        val platform = _config.value.targetPlatform
        stateMachine.transitionTo(
            target = EngineState.STOPPED,
            reason = "Stopped",
            clearSessionId = true,
            manualUserAction = manualUserAction
        )
        stateMachine.transitionTo(EngineState.IDLE, reason = "Reset", clearSessionId = true)
        recentCheckTimestamps.clear()
        val seed = System.currentTimeMillis()
        val minLen = CandidateGenerator.clampLengthForPlatform(_config.value.minLength, platform)
        if (initialized) {
            database.saveCheckpoint(
                GeneratorCheckpointRecord(
                    platform = platform,
                    sessionId = "",
                    currentLength = minLen,
                    cursorIndex = "0",
                    shuffleSeed = seed.toString(),
                    importIndex = 0,
                    generatedCount = 0,
                    updatedAtMs = seed
                )
            )
        }
        _runtime.update {
            it.copy(
                status = AutomationStatus.IDLE,
                engineState = EngineState.IDLE,
                activeSessionId = null,
                currentLength = minLen,
                currentCandidateIndex = 0L,
                currentImportIndex = 0,
                shuffleSeed = seed,
                generatedCount = 0,
                sessionChecksCount = 0,
                availableCount = 0,
                takenCount = 0,
                invalidCount = 0,
                unknownCount = 0,
                skippedDuplicatesCount = 0,
                errorCount = 0,
                consecutiveTimeouts = 0,
                checksPerMinute = 0,
                sessionStartedAtMs = 0L,
                elapsedMs = 0L,
                currentCandidate = "",
                lastMessage = "Session reset"
            )
        }
    }

    fun toggleFavoriteResult(platform: TargetPlatform, normalizedUsername: String) {
        if (!initialized) return
        database.toggleFavoriteResult(platform, normalizedUsername)
        refreshDatabaseViews()
    }

    fun deleteFoundHandle(platform: TargetPlatform, normalizedUsername: String) {
        if (!initialized) return
        database.deleteAvailableResult(platform, normalizedUsername)
        refreshDatabaseViews()
    }

    fun clearHistoryOnly() {
        if (!initialized) return
        database.clearHistoryOnly()
        refreshDatabaseViews()
    }

    fun clearResultsOnly() {
        if (!initialized) return
        database.clearResultsOnly()
        refreshDatabaseViews()
    }

    fun streamExportResults(
        outputStream: OutputStream,
        format: ExportFormat,
        platform: TargetPlatform? = null,
        favoritesOnly: Boolean = false
    ): Int {
        if (!initialized) return 0
        return database.streamExportResults(outputStream, format, platform, favoritesOnly)
    }
}
