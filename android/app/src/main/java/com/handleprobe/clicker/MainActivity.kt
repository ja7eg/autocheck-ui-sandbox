package com.handleprobe.clicker

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val AppDarkColors = darkColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    secondary = Color(0xFF22C55E),
    background = Color(0xFF090D16),
    surface = Color(0xFF111827),
    surfaceVariant = Color(0xFF1E293B),
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF1F2937),
    error = Color(0xFFEF4444)
)

private val AppLightColors = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    secondary = Color(0xFF16A34A),
    background = Color(0xFFF8FAFC),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF1F5F9),
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SessionRepository.ensureInitialized(applicationContext)

        setContent {
            val prefs by SessionRepository.preferences.collectAsStateWithLifecycle()
            val scheme = if (prefs.theme == AppThemeMode.DARK) AppDarkColors else AppLightColors
            MaterialTheme(colorScheme = scheme) {
                HandleProbeApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HandleProbeApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val prefs by SessionRepository.preferences.collectAsStateWithLifecycle()
    val config by SessionRepository.config.collectAsStateWithLifecycle()
    val runtime by SessionRepository.runtime.collectAsStateWithLifecycle()
    val totalResults by SessionRepository.totalResultsCount.collectAsStateWithLifecycle()
    val totalChecked by SessionRepository.totalCheckedCount.collectAsStateWithLifecycle()
    val sessions by SessionRepository.sessions.collectAsStateWithLifecycle()
    val checkedHistory by SessionRepository.checkedHistory.collectAsStateWithLifecycle()
    val errorLogs by SessionRepository.errorLogs.collectAsStateWithLifecycle()
    val storageStatus by SessionRepository.storageStatus.collectAsStateWithLifecycle()

    val strings = AppStrings.forLanguage(prefs.language)
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var pendingExportFormat by remember { mutableStateOf(ExportFormat.TXT) }
    var pendingExportFavoritesOnly by remember { mutableStateOf(false) }

    var perms by remember { mutableStateOf(PermissionMonitor.snapshot(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                perms = PermissionMonitor.snapshot(context)
                SessionRepository.setAccessibilityConnected(perms.accessibilityGranted)
                SessionRepository.refreshDatabaseViews()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        perms = PermissionMonitor.snapshot(context)
        if (perms.overlayGranted) {
            FloatingClickerService.start(context)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    SessionRepository.streamExportResults(
                        outputStream = stream,
                        format = pendingExportFormat,
                        favoritesOnly = pendingExportFavoritesOnly
                    )
                } ?: 0
            }.onSuccess { count ->
                Toast.makeText(context, "Exported $count records", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun launchOrToggleFloatingOverlay() {
        if (!Settings.canDrawOverlays(context)) {
            openOverlayPermissionSettings(context)
            return
        }
        if (runtime.overlayServiceRunning) {
            FloatingClickerService.stop(context)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        FloatingClickerService.start(context)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    Column {
                        Text(
                            text = strings.appName,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.offlineSubtitle,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = { launchOrToggleFloatingOverlay() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (runtime.overlayServiceRunning) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (runtime.overlayServiceRunning) strings.closeOverlay else strings.startOverlay,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                    label = { Text(strings.tabDashboard, fontSize = 10.sp, maxLines = 1) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Tune, contentDescription = null) },
                    label = { Text(strings.tabGenerator, fontSize = 10.sp, maxLines = 1) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.ListAlt, contentDescription = null) },
                    label = { Text("${strings.tabResults} ($totalResults)", fontSize = 10.sp, maxLines = 1) }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.History, contentDescription = null) },
                    label = { Text(strings.tabHistory, fontSize = 10.sp, maxLines = 1) }
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text(strings.tabSettings, fontSize = 10.sp, maxLines = 1) }
                )
            }
        }
    ) { innerPadding ->
        val mod = Modifier.padding(innerPadding)
        when (selectedTab) {
            0 -> DashboardTab(
                modifier = mod,
                strings = strings,
                prefs = prefs,
                config = config,
                runtime = runtime,
                perms = perms,
                totalResults = totalResults,
                totalChecked = totalChecked,
                sessionsCount = sessions.size,
                errorsCount = errorLogs.size,
                storageStatus = storageStatus,
                onRequestOverlay = { openOverlayPermissionSettings(context) },
                onRequestAccessibility = { openAccessibilitySettings(context) },
                onRequestNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            )
            1 -> GeneratorTab(
                modifier = mod,
                strings = strings,
                config = config
            )
            2 -> ResultsTab(
                modifier = mod,
                strings = strings,
                totalResults = totalResults,
                onExport = { fmt, favOnly ->
                    pendingExportFormat = fmt
                    pendingExportFavoritesOnly = favOnly
                    val ext = fmt.name.lowercase(Locale.US)
                    exportLauncher.launch("handleprobe-results.$ext")
                }
            )
            3 -> HistoryTab(
                modifier = mod,
                strings = strings,
                sessions = sessions,
                checkedHistory = checkedHistory,
                errorLogs = errorLogs
            )
            else -> SettingsTab(
                modifier = mod,
                strings = strings,
                prefs = prefs
            )
        }
    }
}

@Composable
private fun DashboardTab(
    modifier: Modifier,
    strings: AppStringSet,
    prefs: AppPreferences,
    config: AutomationConfig,
    runtime: AutomationRuntimeState,
    perms: PermissionSnapshot,
    totalResults: Int,
    totalChecked: Int,
    sessionsCount: Int,
    errorsCount: Int,
    storageStatus: StorageStatus,
    onRequestOverlay: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestNotifications: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (storageStatus.isLowStorage) {
            SectionCard(title = strings.notifLowStorageTitle) {
                Text(
                    text = strings.lowStorageWarning,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp
                )
            }
        }

        SectionCard(title = strings.permissionsTitle) {
            PermissionRow(
                title = strings.overlayPermTitle,
                subtitle = strings.overlayPermDesc,
                granted = perms.overlayGranted,
                buttonLabel = if (perms.overlayGranted) strings.granted else strings.grantAction,
                onClick = onRequestOverlay
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            PermissionRow(
                title = strings.accessibilityPermTitle,
                subtitle = strings.accessibilityPermDesc,
                granted = perms.accessibilityGranted,
                buttonLabel = if (perms.accessibilityGranted) strings.granted else strings.grantAction,
                onClick = onRequestAccessibility
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                PermissionRow(
                    title = strings.notificationPermTitle,
                    subtitle = strings.notificationPermDesc,
                    granted = perms.notificationsGranted,
                    buttonLabel = if (perms.notificationsGranted) strings.granted else strings.grantAction,
                    onClick = onRequestNotifications
                )
            }
        }

        SectionCard(title = strings.stateLabel) {
            Text(
                text = "${runtime.engineState.name} · ${runtime.lastMessage}",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
            Text(
                text = "${strings.statsAvailable}: $totalResults · ${strings.statsChecked}: $totalChecked · ${strings.sessionsTab}: $sessionsCount · ${strings.errorsTab}: $errorsCount",
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "T1(${runtime.targetInputPoint.x},${runtime.targetInputPoint.y}) · T2(${runtime.targetCheckPoint.x},${runtime.targetCheckPoint.y}) · T3(${runtime.targetErrorPoint.x},${runtime.targetErrorPoint.y})",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!runtime.targetCalibrationValid) {
                Text(
                    text = strings.targetInvalidatedWarning,
                    fontSize = 12.sp,
                    color = Color(0xFFF59E0B)
                )
            }
        }

        SectionCard(title = strings.platformTitle) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = config.targetPlatform == TargetPlatform.INSTAGRAM,
                    onClick = { SessionRepository.switchPlatform(TargetPlatform.INSTAGRAM) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) {
                    Text("Instagram (4+)")
                }
                SegmentedButton(
                    selected = config.targetPlatform == TargetPlatform.TELEGRAM,
                    onClick = { SessionRepository.switchPlatform(TargetPlatform.TELEGRAM) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) {
                    Text("Telegram (5+)")
                }
            }

            Text(strings.searchModeTitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SearchMode.entries.forEach { mode ->
                    FilterChip(
                        selected = prefs.searchMode == mode,
                        onClick = { SessionRepository.updatePreferences { it.copy(searchMode = mode) } },
                        label = { Text(mode.name, fontSize = 11.sp) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GeneratorTab(
    modifier: Modifier,
    strings: AppStringSet,
    config: AutomationConfig
) {
    var importBuffer by remember(config.importedList) {
        mutableStateOf(config.importedList.joinToString("\n"))
    }
    val charsetSize = config.charSetConfig.buildCharset(config.targetPlatform).length

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard(title = strings.generatorTitle) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                GenerationMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = config.generationMode == mode,
                        onClick = { SessionRepository.updateConfig { it.copy(generationMode = mode) } },
                        shape = SegmentedButtonDefaults.itemShape(idx, GenerationMode.entries.size)
                    ) {
                        Text(
                            text = when (mode) {
                                GenerationMode.FIXED_LENGTH -> "Length"
                                GenerationMode.WILDCARD_PATTERN -> "Pattern"
                                GenerationMode.CUSTOM_LIST -> "Import"
                            },
                            fontSize = 11.sp
                        )
                    }
                }
            }

            if (config.generationMode == GenerationMode.CUSTOM_LIST) {
                OutlinedTextField(
                    value = importBuffer,
                    onValueChange = { raw ->
                        importBuffer = raw
                        val parsed = CandidateGenerator.parseImportedList(raw)
                        SessionRepository.updateConfig { it.copy(importedList = parsed) }
                    },
                    label = { Text(strings.importListLabel) },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                if (config.generationMode == GenerationMode.FIXED_LENGTH) {
                    val minAllowed = CandidateGenerator.recommendedMinLengthForPlatform(config.targetPlatform)
                    val maxAllowed = CandidateGenerator.maxLengthForPlatform(config.targetPlatform)
                    Text(
                        text = "${strings.minLengthLabel}: ${config.minLength} · ${strings.maxLengthLabel}: ${config.maxLength}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                    Slider(
                        value = config.minLength.toFloat(),
                        onValueChange = { v ->
                            val nextMin = v.roundToInt().coerceIn(minAllowed, maxAllowed)
                            SessionRepository.updateConfig {
                                it.copy(
                                    minLength = nextMin,
                                    maxLength = maxOf(nextMin, it.maxLength),
                                    fixedLength = nextMin
                                )
                            }
                        },
                        valueRange = minAllowed.toFloat()..maxAllowed.toFloat()
                    )
                    Slider(
                        value = config.maxLength.toFloat(),
                        onValueChange = { v ->
                            val nextMax = v.roundToInt().coerceIn(config.minLength, maxAllowed)
                            SessionRepository.updateConfig { it.copy(maxLength = nextMax) }
                        },
                        valueRange = minAllowed.toFloat()..maxAllowed.toFloat()
                    )
                } else {
                    OutlinedTextField(
                        value = config.patternMask,
                        onValueChange = { raw ->
                            val clean = CandidateGenerator.sanitizePatternInput(raw, config.targetPlatform)
                            SessionRepository.updateConfig { it.copy(patternMask = clean) }
                        },
                        label = { Text(strings.patternLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = config.prefix,
                        onValueChange = { raw ->
                            val clean = CandidateGenerator.sanitizeAffixInput(raw, config.targetPlatform)
                            SessionRepository.updateConfig { it.copy(prefix = clean) }
                        },
                        label = { Text(strings.prefixLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = config.suffix,
                        onValueChange = { raw ->
                            val clean = CandidateGenerator.sanitizeAffixInput(raw, config.targetPlatform)
                            SessionRepository.updateConfig { it.copy(suffix = clean) }
                        },
                        label = { Text(strings.suffixLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = config.contains,
                        onValueChange = { raw ->
                            val clean = CandidateGenerator.sanitizeAffixInput(raw, config.targetPlatform)
                            SessionRepository.updateConfig { it.copy(contains = clean) }
                        },
                        label = { Text(strings.containsLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = config.charSetConfig.excludeChars,
                        onValueChange = { raw ->
                            val clean = CandidateGenerator.sanitizeAffixInput(raw, config.targetPlatform)
                            SessionRepository.updateConfig {
                                it.copy(charSetConfig = it.charSetConfig.copy(excludeChars = clean))
                            }
                        },
                        label = { Text(strings.excludeLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                CharSetCheckboxRow("a-z", config.charSetConfig.includeLowercase) { checked ->
                    SessionRepository.updateConfig {
                        it.copy(charSetConfig = it.charSetConfig.copy(includeLowercase = checked))
                    }
                }
                CharSetCheckboxRow("0-9", config.charSetConfig.includeDigits) { checked ->
                    SessionRepository.updateConfig {
                        it.copy(charSetConfig = it.charSetConfig.copy(includeDigits = checked))
                    }
                }
                CharSetCheckboxRow("_", config.charSetConfig.includeUnderscore) { checked ->
                    SessionRepository.updateConfig {
                        it.copy(charSetConfig = it.charSetConfig.copy(includeUnderscore = checked))
                    }
                }
                if (config.targetPlatform == TargetPlatform.INSTAGRAM) {
                    CharSetCheckboxRow(".", config.charSetConfig.includeDot) { checked ->
                        SessionRepository.updateConfig {
                            it.copy(charSetConfig = it.charSetConfig.copy(includeDot = checked))
                        }
                    }
                }
            }

            Text(
                text = CandidateGenerator.formatVariantPreview(
                    mode = config.generationMode,
                    fixedLength = config.fixedLength,
                    patternMask = config.patternMask,
                    charsetSize = charsetSize,
                    quickPosition = config.quickPosition,
                    underscoreAsWildcard = config.underscoreAsWildcard,
                    platform = config.targetPlatform,
                    minLength = config.minLength,
                    maxLength = config.maxLength,
                    prefix = config.prefix,
                    suffix = config.suffix,
                    importedListSize = config.importedList.size
                ),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
private fun ResultsTab(
    modifier: Modifier,
    strings: AppStringSet,
    totalResults: Int,
    onExport: (ExportFormat, Boolean) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var search by rememberSaveable { mutableStateOf("") }
    var platformFilter by rememberSaveable { mutableStateOf<TargetPlatform?>(null) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var sortOrder by rememberSaveable { mutableStateOf(ResultsSortOrder.NEWEST) }
    var page by rememberSaveable { mutableIntStateOf(0) }

    val pageSize = 50
    val itemsPage = remember(search, platformFilter, favoritesOnly, sortOrder, page, totalResults) {
        SessionRepository.queryResultsPage(
            search = search,
            platform = platformFilter,
            favoritesOnly = favoritesOnly,
            sortOrder = sortOrder,
            limit = pageSize,
            offset = page * pageSize
        )
    }
    val formatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = search,
            onValueChange = {
                search = it
                page = 0
            },
            label = { Text(strings.searchPlaceholder) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = platformFilter == null,
                onClick = { platformFilter = null; page = 0 },
                label = { Text("All") }
            )
            FilterChip(
                selected = platformFilter == TargetPlatform.INSTAGRAM,
                onClick = { platformFilter = TargetPlatform.INSTAGRAM; page = 0 },
                label = { Text("IG") }
            )
            FilterChip(
                selected = platformFilter == TargetPlatform.TELEGRAM,
                onClick = { platformFilter = TargetPlatform.TELEGRAM; page = 0 },
                label = { Text("TG") }
            )
            FilterChip(
                selected = favoritesOnly,
                onClick = { favoritesOnly = !favoritesOnly; page = 0 },
                label = { Text(strings.favoritesOnly) }
            )
            FilterChip(
                selected = sortOrder == ResultsSortOrder.ALPHABETICAL,
                onClick = {
                    sortOrder = if (sortOrder == ResultsSortOrder.ALPHABETICAL) {
                        ResultsSortOrder.NEWEST
                    } else {
                        ResultsSortOrder.ALPHABETICAL
                    }
                },
                label = { Text("A-Z") }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = { onExport(ExportFormat.TXT, favoritesOnly) }) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.exportTxt, fontSize = 12.sp)
            }
            OutlinedButton(onClick = { onExport(ExportFormat.CSV, favoritesOnly) }) {
                Text(strings.exportCsv, fontSize = 12.sp)
            }
            OutlinedButton(onClick = { onExport(ExportFormat.JSON, favoritesOnly) }) {
                Text(strings.exportJson, fontSize = 12.sp)
            }
        }

        if (itemsPage.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(strings.resultsEmptyTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(strings.resultsEmptyDesc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(itemsPage, key = { it.key }) { item ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "@${item.username}",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "${item.platform.name} · ${item.status.name} · ${item.patternTag} · ${formatter.format(Date(item.verifiedAtMs))}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        SessionRepository.toggleFavoriteResult(item.platform, item.normalizedUsername)
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (item.isFavorite) Icons.Default.Star else Icons.Default.StarOutline,
                                        contentDescription = "Favorite",
                                        tint = if (item.isFavorite) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(item.username))
                                        Toast.makeText(context, item.username, Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                                }
                                IconButton(
                                    onClick = {
                                        SessionRepository.deleteFoundHandle(item.platform, item.normalizedUsername)
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(enabled = page > 0, onClick = { page-- }) {
                    Text("<")
                }
                Text("Page ${page + 1}", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                OutlinedButton(enabled = itemsPage.size >= pageSize, onClick = { page++ }) {
                    Text(">")
                }
            }
        }
    }
}

@Composable
private fun HistoryTab(
    modifier: Modifier,
    strings: AppStringSet,
    sessions: List<SearchSessionRecord>,
    checkedHistory: List<CheckedUsernameRecord>,
    errorLogs: List<ErrorLogRecord>
) {
    var subTab by rememberSaveable { mutableIntStateOf(0) }
    val formatter = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.US) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 3)
            ) { Text("${strings.sessionsTab} (${sessions.size})", fontSize = 11.sp) }
            SegmentedButton(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 3)
            ) { Text("${strings.checkedTab} (${checkedHistory.size})", fontSize = 11.sp) }
            SegmentedButton(
                selected = subTab == 2,
                onClick = { subTab = 2 },
                shape = SegmentedButtonDefaults.itemShape(2, 3)
            ) { Text("${strings.errorsTab} (${errorLogs.size})", fontSize = 11.sp) }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (subTab) {
                0 -> {
                    if (sessions.isEmpty()) {
                        item { Text(strings.noHistoryYet, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(sessions, key = { it.id }) { s ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(
                                        text = "${s.platform.name} · ${s.state.name} · ${s.searchMode.name}",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "Checked: ${s.checkedCount} · Avail: ${s.availableCount} · ${formatter.format(Date(s.startedAtMs))}",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (checkedHistory.isEmpty()) {
                        item { Text(strings.noHistoryYet, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(checkedHistory, key = { "${it.platform.name}:${it.normalizedUsername}" }) { c ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("@${c.username}", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                                    Text("${c.platform.name} · ${c.status.name}", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (errorLogs.isEmpty()) {
                        item { Text(strings.noHistoryYet, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(errorLogs, key = { it.id }) { e ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text("${e.code} (${e.platform.name})", fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                    Text("${e.message} · ${formatter.format(Date(e.createdAtMs))}", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    modifier: Modifier,
    strings: AppStringSet,
    prefs: AppPreferences
) {
    var confirmClearHistory by remember { mutableStateOf(false) }
    var confirmClearResults by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard(title = strings.languageLabel) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                AppLanguage.entries.forEachIndexed { idx, lang ->
                    SegmentedButton(
                        selected = prefs.language == lang,
                        onClick = { SessionRepository.updatePreferences { it.copy(language = lang) } },
                        shape = SegmentedButtonDefaults.itemShape(idx, AppLanguage.entries.size)
                    ) {
                        Text(lang.displayName, fontSize = 11.sp)
                    }
                }
            }

            Text(strings.themeLabel, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = prefs.theme == AppThemeMode.DARK,
                    onClick = { SessionRepository.updatePreferences { it.copy(theme = AppThemeMode.DARK) } },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text(strings.themeDark) }
                SegmentedButton(
                    selected = prefs.theme == AppThemeMode.LIGHT,
                    onClick = { SessionRepository.updatePreferences { it.copy(theme = AppThemeMode.LIGHT) } },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text(strings.themeLight) }
            }
        }

        SectionCard(title = strings.overlayPrefsTitle) {
            Text(strings.overlaySizeLabel, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                OverlaySize.entries.forEachIndexed { idx, size ->
                    SegmentedButton(
                        selected = prefs.overlaySize == size,
                        onClick = { SessionRepository.updatePreferences { it.copy(overlaySize = size) } },
                        shape = SegmentedButtonDefaults.itemShape(idx, OverlaySize.entries.size)
                    ) { Text(size.name, fontSize = 11.sp) }
                }
            }

            Text(
                "${strings.overlayAlphaLabel}: ${(prefs.overlayTransparency * 100).roundToInt()}%",
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp
            )
            Slider(
                value = prefs.overlayTransparency,
                onValueChange = { v ->
                    SessionRepository.updatePreferences { it.copy(overlayTransparency = v.coerceIn(0.5f, 1.0f)) }
                },
                valueRange = 0.5f..1.0f
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.autoResumeLabel, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = prefs.autoResumeOnUiReturn,
                    onCheckedChange = { c ->
                        SessionRepository.updatePreferences { it.copy(autoResumeOnUiReturn = c) }
                    }
                )
            }
        }

        SectionCard(title = strings.notificationsTitle) {
            CharSetCheckboxRow(strings.soundLabel, prefs.notifications.sound) { c ->
                SessionRepository.updatePreferences {
                    it.copy(notifications = it.notifications.copy(sound = c))
                }
            }
            CharSetCheckboxRow(strings.vibrationLabel, prefs.notifications.vibration) { c ->
                SessionRepository.updatePreferences {
                    it.copy(notifications = it.notifications.copy(vibration = c))
                }
            }
        }

        SectionCard(title = strings.clearHistory) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { confirmClearHistory = true }, modifier = Modifier.weight(1f)) {
                    Text(strings.clearHistory, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { confirmClearResults = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(strings.clearResults, fontSize = 12.sp)
                }
            }
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text(strings.confirmClearHistoryTitle) },
            text = { Text(strings.confirmClearHistoryBody) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearHistory = false
                    SessionRepository.clearHistoryOnly()
                }) { Text(strings.confirmAction) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) { Text(strings.cancelAction) }
            }
        )
    }

    if (confirmClearResults) {
        AlertDialog(
            onDismissRequest = { confirmClearResults = false },
            title = { Text(strings.confirmClearResultsTitle) },
            text = { Text(strings.confirmClearResultsBody) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearResults = false
                    SessionRepository.clearResultsOnly()
                }) { Text(strings.confirmAction, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearResults = false }) { Text(strings.cancelAction) }
            }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                contentDescription = null,
                tint = if (granted) Color(0xFF22C55E) else Color(0xFFF59E0B),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(text = title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(text = subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedButton(onClick = onClick, shape = RoundedCornerShape(8.dp)) {
            Text(text = buttonLabel, fontSize = 12.sp)
        }
    }
}

@Composable
private fun CharSetCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(text = label, fontSize = 13.sp)
    }
}

private fun openOverlayPermissionSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

private fun openAccessibilitySettings(context: Context) {
    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
