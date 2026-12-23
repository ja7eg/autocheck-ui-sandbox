package com.handleprobe.clicker

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.BufferedWriter
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

enum class UsernameStatus {
    AVAILABLE,
    TAKEN,
    RESERVED,
    INVALID,
    UNKNOWN,
    TIMEOUT,
    NETWORK_ERROR,
    RATE_LIMITED
}

enum class ExportFormat {
    TXT,
    CSV,
    JSON
}

enum class ResultsSortOrder {
    NEWEST,
    ALPHABETICAL,
    LENGTH
}

data class SearchSessionRecord(
    val id: String,
    val platform: TargetPlatform,
    val searchMode: SearchMode,
    val speedMode: SpeedMode,
    val state: EngineState,
    val startedAtMs: Long,
    val updatedAtMs: Long,
    val endedAtMs: Long?,
    val generatedCount: Int,
    val checkedCount: Int,
    val availableCount: Int,
    val takenCount: Int,
    val invalidCount: Int,
    val unknownCount: Int,
    val skippedDuplicatesCount: Int,
    val errorCount: Int,
    val currentUsername: String,
    val configSnapshotJson: String
)

data class CheckedUsernameRecord(
    val platform: TargetPlatform,
    val normalizedUsername: String,
    val username: String,
    val status: UsernameStatus,
    val sessionId: String,
    val checkedAtMs: Long,
    val source: String
)

data class AvailableUsernameRecord(
    val platform: TargetPlatform,
    val normalizedUsername: String,
    val username: String,
    val length: Int,
    val status: UsernameStatus,
    val isFavorite: Boolean,
    val sessionId: String,
    val patternTag: String,
    val verifiedAtMs: Long,
    val notes: String = ""
) {
    val key: String
        get() = "${platform.name}:$normalizedUsername"
}

data class GeneratorCheckpointRecord(
    val platform: TargetPlatform,
    val sessionId: String,
    val currentLength: Int,
    val cursorIndex: String,
    val shuffleSeed: String,
    val importIndex: Int,
    val generatedCount: Int,
    val updatedAtMs: Long
)

data class RetryQueueRecord(
    val id: String,
    val platform: TargetPlatform,
    val normalizedUsername: String,
    val reason: UsernameStatus,
    val attempts: Int,
    val nextRetryAtMs: Long,
    val createdAtMs: Long
)

data class ErrorLogRecord(
    val id: String,
    val sessionId: String,
    val platform: TargetPlatform,
    val code: String,
    val message: String,
    val createdAtMs: Long
)

data class TargetCalibrationRecord(
    val platform: TargetPlatform,
    val inputX: Int,
    val inputY: Int,
    val checkX: Int,
    val checkY: Int,
    val errorX: Int,
    val errorY: Int,
    val screenWidth: Int,
    val screenHeight: Int,
    val densityDpi: Int,
    val orientation: String,
    val updatedAtMs: Long
)

class HandleProbeDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "handleprobe_offline.db"
        private const val DB_VERSION = 1

        const val TABLE_SESSIONS = "SearchSessions"
        const val TABLE_CHECKED = "CheckedUsernames"
        const val TABLE_AVAILABLE = "AvailableUsernames"
        const val TABLE_CONFIGS = "SearchConfigurations"
        const val TABLE_CHECKPOINTS = "GeneratorCheckpoints"
        const val TABLE_RETRY = "RetryQueue"
        const val TABLE_ERRORS = "ErrorLogs"
        const val TABLE_SETTINGS = "AppSettings"
        const val TABLE_TARGETS = "TargetConfigurations"
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_SESSIONS (
                id TEXT PRIMARY KEY,
                platform TEXT NOT NULL,
                search_mode TEXT NOT NULL,
                speed_mode TEXT NOT NULL,
                state TEXT NOT NULL,
                started_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                ended_at INTEGER,
                generated_count INTEGER NOT NULL,
                checked_count INTEGER NOT NULL,
                available_count INTEGER NOT NULL,
                taken_count INTEGER NOT NULL,
                invalid_count INTEGER NOT NULL,
                unknown_count INTEGER NOT NULL,
                skipped_duplicates_count INTEGER NOT NULL,
                error_count INTEGER NOT NULL,
                current_username TEXT NOT NULL,
                config_snapshot_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sessions_started ON $TABLE_SESSIONS(started_at DESC)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_CHECKED (
                platform TEXT NOT NULL,
                normalized_username TEXT NOT NULL,
                username TEXT NOT NULL,
                status TEXT NOT NULL,
                session_id TEXT NOT NULL,
                checked_at INTEGER NOT NULL,
                source TEXT NOT NULL,
                PRIMARY KEY (platform, normalized_username)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_checked_platform_time ON $TABLE_CHECKED(platform, checked_at DESC)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_AVAILABLE (
                platform TEXT NOT NULL,
                normalized_username TEXT NOT NULL,
                username TEXT NOT NULL,
                length INTEGER NOT NULL,
                status TEXT NOT NULL,
                is_favorite INTEGER NOT NULL DEFAULT 0,
                session_id TEXT NOT NULL,
                pattern_tag TEXT NOT NULL,
                verified_at INTEGER NOT NULL,
                notes TEXT NOT NULL DEFAULT '',
                PRIMARY KEY (platform, normalized_username)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_available_platform_time ON $TABLE_AVAILABLE(platform, verified_at DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_available_status ON $TABLE_AVAILABLE(status)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_available_length ON $TABLE_AVAILABLE(length)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_CONFIGS (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                platform TEXT NOT NULL,
                config_json TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_CHECKPOINTS (
                platform TEXT PRIMARY KEY,
                session_id TEXT NOT NULL,
                current_length INTEGER NOT NULL,
                cursor_index TEXT NOT NULL,
                shuffle_seed TEXT NOT NULL,
                import_index INTEGER NOT NULL,
                generated_count INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_RETRY (
                id TEXT PRIMARY KEY,
                platform TEXT NOT NULL,
                normalized_username TEXT NOT NULL,
                reason TEXT NOT NULL,
                attempts INTEGER NOT NULL,
                next_retry_at INTEGER NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_retry_platform_handle ON $TABLE_RETRY(platform, normalized_username)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_ERRORS (
                id TEXT PRIMARY KEY,
                session_id TEXT NOT NULL,
                platform TEXT NOT NULL,
                code TEXT NOT NULL,
                message TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_errors_created ON $TABLE_ERRORS(created_at DESC)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_SETTINGS (
                id TEXT PRIMARY KEY,
                settings_json TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_TARGETS (
                platform TEXT PRIMARY KEY,
                input_x INTEGER NOT NULL,
                input_y INTEGER NOT NULL,
                check_x INTEGER NOT NULL,
                check_y INTEGER NOT NULL,
                error_x INTEGER NOT NULL,
                error_y INTEGER NOT NULL,
                screen_width INTEGER NOT NULL,
                screen_height INTEGER NOT NULL,
                density_dpi INTEGER NOT NULL,
                orientation TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    fun upsertSession(session: SearchSessionRecord) {
        val cv = ContentValues().apply {
            put("id", session.id)
            put("platform", session.platform.name)
            put("search_mode", session.searchMode.name)
            put("speed_mode", session.speedMode.name)
            put("state", session.state.name)
            put("started_at", session.startedAtMs)
            put("updated_at", session.updatedAtMs)
            if (session.endedAtMs != null) put("ended_at", session.endedAtMs) else putNull("ended_at")
            put("generated_count", session.generatedCount)
            put("checked_count", session.checkedCount)
            put("available_count", session.availableCount)
            put("taken_count", session.takenCount)
            put("invalid_count", session.invalidCount)
            put("unknown_count", session.unknownCount)
            put("skipped_duplicates_count", session.skippedDuplicatesCount)
            put("error_count", session.errorCount)
            put("current_username", session.currentUsername)
            put("config_snapshot_json", session.configSnapshotJson)
        }
        writableDatabase.insertWithOnConflict(TABLE_SESSIONS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun listSessions(limit: Int = 100, offset: Int = 0): List<SearchSessionRecord> {
        val out = ArrayList<SearchSessionRecord>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_SESSIONS ORDER BY started_at DESC LIMIT ? OFFSET ?",
            arrayOf(limit.toString(), offset.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    SearchSessionRecord(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        platform = TargetPlatform.valueOf(c.getString(c.getColumnIndexOrThrow("platform"))),
                        searchMode = SearchMode.valueOf(c.getString(c.getColumnIndexOrThrow("search_mode"))),
                        speedMode = SpeedMode.valueOf(c.getString(c.getColumnIndexOrThrow("speed_mode"))),
                        state = EngineState.valueOf(c.getString(c.getColumnIndexOrThrow("state"))),
                        startedAtMs = c.getLong(c.getColumnIndexOrThrow("started_at")),
                        updatedAtMs = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                        endedAtMs = if (c.isNull(c.getColumnIndexOrThrow("ended_at"))) null else c.getLong(c.getColumnIndexOrThrow("ended_at")),
                        generatedCount = c.getInt(c.getColumnIndexOrThrow("generated_count")),
                        checkedCount = c.getInt(c.getColumnIndexOrThrow("checked_count")),
                        availableCount = c.getInt(c.getColumnIndexOrThrow("available_count")),
                        takenCount = c.getInt(c.getColumnIndexOrThrow("taken_count")),
                        invalidCount = c.getInt(c.getColumnIndexOrThrow("invalid_count")),
                        unknownCount = c.getInt(c.getColumnIndexOrThrow("unknown_count")),
                        skippedDuplicatesCount = c.getInt(c.getColumnIndexOrThrow("skipped_duplicates_count")),
                        errorCount = c.getInt(c.getColumnIndexOrThrow("error_count")),
                        currentUsername = c.getString(c.getColumnIndexOrThrow("current_username")),
                        configSnapshotJson = c.getString(c.getColumnIndexOrThrow("config_snapshot_json"))
                    )
                )
            }
        }
        return out
    }

    fun upsertCheckedUsername(record: CheckedUsernameRecord) {
        val cv = ContentValues().apply {
            put("platform", record.platform.name)
            put("normalized_username", record.normalizedUsername)
            put("username", record.username)
            put("status", record.status.name)
            put("session_id", record.sessionId)
            put("checked_at", record.checkedAtMs)
            put("source", record.source)
        }
        writableDatabase.insertWithOnConflict(TABLE_CHECKED, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun isHandleChecked(platform: TargetPlatform, normalizedUsername: String): Boolean {
        readableDatabase.rawQuery(
            "SELECT 1 FROM $TABLE_CHECKED WHERE platform = ? AND normalized_username = ? LIMIT 1",
            arrayOf(platform.name, normalizedUsername)
        ).use { c ->
            return c.moveToFirst()
        }
    }

    fun countChecked(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_CHECKED", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun listCheckedPage(platform: TargetPlatform? = null, limit: Int = 50, offset: Int = 0): List<CheckedUsernameRecord> {
        val out = ArrayList<CheckedUsernameRecord>()
        val sql = if (platform != null) {
            "SELECT * FROM $TABLE_CHECKED WHERE platform = ? ORDER BY checked_at DESC LIMIT ? OFFSET ?"
        } else {
            "SELECT * FROM $TABLE_CHECKED ORDER BY checked_at DESC LIMIT ? OFFSET ?"
        }
        val args = if (platform != null) {
            arrayOf(platform.name, limit.toString(), offset.toString())
        } else {
            arrayOf(limit.toString(), offset.toString())
        }
        readableDatabase.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                out.add(
                    CheckedUsernameRecord(
                        platform = TargetPlatform.valueOf(c.getString(c.getColumnIndexOrThrow("platform"))),
                        normalizedUsername = c.getString(c.getColumnIndexOrThrow("normalized_username")),
                        username = c.getString(c.getColumnIndexOrThrow("username")),
                        status = UsernameStatus.valueOf(c.getString(c.getColumnIndexOrThrow("status"))),
                        sessionId = c.getString(c.getColumnIndexOrThrow("session_id")),
                        checkedAtMs = c.getLong(c.getColumnIndexOrThrow("checked_at")),
                        source = c.getString(c.getColumnIndexOrThrow("source"))
                    )
                )
            }
        }
        return out
    }

    fun upsertAvailableResult(record: AvailableUsernameRecord) {
        val cv = ContentValues().apply {
            put("platform", record.platform.name)
            put("normalized_username", record.normalizedUsername)
            put("username", record.username)
            put("length", record.length)
            put("status", record.status.name)
            put("is_favorite", if (record.isFavorite) 1 else 0)
            put("session_id", record.sessionId)
            put("pattern_tag", record.patternTag)
            put("verified_at", record.verifiedAtMs)
            put("notes", record.notes)
        }
        writableDatabase.insertWithOnConflict(TABLE_AVAILABLE, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun countAvailableResults(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_AVAILABLE", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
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
        val where = ArrayList<String>()
        val args = ArrayList<String>()
        if (search.isNotBlank()) {
            where.add("(normalized_username LIKE ? OR pattern_tag LIKE ?)")
            val q = "%${search.trim().lowercase(Locale.US)}%"
            args.add(q)
            args.add(q)
        }
        if (platform != null) {
            where.add("platform = ?")
            args.add(platform.name)
        }
        if (lengthFilter != null) {
            if (lengthFilter >= 6) {
                where.add("length >= 6")
            } else {
                where.add("length = ?")
                args.add(lengthFilter.toString())
            }
        }
        if (statusFilter != null) {
            where.add("status = ?")
            args.add(statusFilter.name)
        }
        if (favoritesOnly) {
            where.add("is_favorite = 1")
        }

        val whereClause = if (where.isEmpty()) "" else "WHERE ${where.joinToString(" AND ")}"
        val orderClause = when (sortOrder) {
            ResultsSortOrder.NEWEST -> "ORDER BY verified_at DESC"
            ResultsSortOrder.ALPHABETICAL -> "ORDER BY normalized_username ASC"
            ResultsSortOrder.LENGTH -> "ORDER BY length ASC, normalized_username ASC"
        }
        args.add(limit.toString())
        args.add(offset.toString())

        val out = ArrayList<AvailableUsernameRecord>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_AVAILABLE $whereClause $orderClause LIMIT ? OFFSET ?",
            args.toTypedArray()
        ).use { c ->
            while (c.moveToNext()) {
                out.add(readAvailableRow(c))
            }
        }
        return out
    }

    fun toggleFavoriteResult(platform: TargetPlatform, normalizedUsername: String) {
        writableDatabase.execSQL(
            "UPDATE $TABLE_AVAILABLE SET is_favorite = CASE WHEN is_favorite = 1 THEN 0 ELSE 1 END WHERE platform = ? AND normalized_username = ?",
            arrayOf(platform.name, normalizedUsername)
        )
    }

    fun deleteAvailableResult(platform: TargetPlatform, normalizedUsername: String) {
        writableDatabase.delete(
            TABLE_AVAILABLE,
            "platform = ? AND normalized_username = ?",
            arrayOf(platform.name, normalizedUsername)
        )
    }

    fun streamExportResults(
        outputStream: OutputStream,
        format: ExportFormat,
        platform: TargetPlatform? = null,
        favoritesOnly: Boolean = false
    ): Int {
        val where = ArrayList<String>()
        val args = ArrayList<String>()
        if (platform != null) {
            where.add("platform = ?")
            args.add(platform.name)
        }
        if (favoritesOnly) {
            where.add("is_favorite = 1")
        }
        val whereClause = if (where.isEmpty()) "" else "WHERE ${where.joinToString(" AND ")}"
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        var count = 0

        BufferedWriter(OutputStreamWriter(outputStream, Charsets.UTF_8)).use { writer ->
            when (format) {
                ExportFormat.CSV -> writer.write("username,platform,length,status,favorite,pattern_tag,verified_at\n")
                ExportFormat.JSON -> writer.write("{\"records\":[\n")
                ExportFormat.TXT -> {}
            }

            readableDatabase.rawQuery(
                "SELECT * FROM $TABLE_AVAILABLE $whereClause ORDER BY verified_at DESC",
                args.toTypedArray()
            ).use { c ->
                while (c.moveToNext()) {
                    val row = readAvailableRow(c)
                    when (format) {
                        ExportFormat.TXT -> {
                            writer.write(
                                "${row.username} | ${row.platform.name} | ${row.status.name} | ${row.patternTag} | ${dateFormat.format(Date(row.verifiedAtMs))}\n"
                            )
                        }
                        ExportFormat.CSV -> {
                            writer.write(
                                "${escapeCsv(row.username)},${row.platform.name},${row.length},${row.status.name},${row.isFavorite},${escapeCsv(row.patternTag)},${dateFormat.format(Date(row.verifiedAtMs))}\n"
                            )
                        }
                        ExportFormat.JSON -> {
                            if (count > 0) writer.write(",\n")
                            val obj = JSONObject().apply {
                                put("username", row.username)
                                put("platform", row.platform.name.lowercase(Locale.US))
                                put("length", row.length)
                                put("status", row.status.name)
                                put("isFavorite", row.isFavorite)
                                put("patternTag", row.patternTag)
                                put("verifiedAt", row.verifiedAtMs)
                            }
                            writer.write(obj.toString())
                        }
                    }
                    count++
                }
            }

            if (format == ExportFormat.TXT && count == 0) {
                writer.write("# HandleProbe — No saved results\n")
            }
            if (format == ExportFormat.JSON) {
                writer.write("\n],\"total\":$count}\n")
            }
            writer.flush()
        }
        return count
    }

    private fun escapeCsv(v: String): String {
        return if (v.contains(',') || v.contains('"') || v.contains('\n')) {
            "\"${v.replace("\"", "\"\"")}\""
        } else {
            v
        }
    }

    private fun readAvailableRow(c: android.database.Cursor): AvailableUsernameRecord {
        return AvailableUsernameRecord(
            platform = TargetPlatform.valueOf(c.getString(c.getColumnIndexOrThrow("platform"))),
            normalizedUsername = c.getString(c.getColumnIndexOrThrow("normalized_username")),
            username = c.getString(c.getColumnIndexOrThrow("username")),
            length = c.getInt(c.getColumnIndexOrThrow("length")),
            status = UsernameStatus.valueOf(c.getString(c.getColumnIndexOrThrow("status"))),
            isFavorite = c.getInt(c.getColumnIndexOrThrow("is_favorite")) == 1,
            sessionId = c.getString(c.getColumnIndexOrThrow("session_id")),
            patternTag = c.getString(c.getColumnIndexOrThrow("pattern_tag")),
            verifiedAtMs = c.getLong(c.getColumnIndexOrThrow("verified_at")),
            notes = c.getString(c.getColumnIndexOrThrow("notes"))
        )
    }

    fun saveCheckpoint(cp: GeneratorCheckpointRecord) {
        val cv = ContentValues().apply {
            put("platform", cp.platform.name)
            put("session_id", cp.sessionId)
            put("current_length", cp.currentLength)
            put("cursor_index", cp.cursorIndex)
            put("shuffle_seed", cp.shuffleSeed)
            put("import_index", cp.importIndex)
            put("generated_count", cp.generatedCount)
            put("updated_at", cp.updatedAtMs)
        }
        writableDatabase.insertWithOnConflict(TABLE_CHECKPOINTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadCheckpoint(platform: TargetPlatform): GeneratorCheckpointRecord {
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_CHECKPOINTS WHERE platform = ? LIMIT 1",
            arrayOf(platform.name)
        ).use { c ->
            if (c.moveToFirst()) {
                return GeneratorCheckpointRecord(
                    platform = platform,
                    sessionId = c.getString(c.getColumnIndexOrThrow("session_id")),
                    currentLength = c.getInt(c.getColumnIndexOrThrow("current_length")),
                    cursorIndex = c.getString(c.getColumnIndexOrThrow("cursor_index")),
                    shuffleSeed = c.getString(c.getColumnIndexOrThrow("shuffle_seed")),
                    importIndex = c.getInt(c.getColumnIndexOrThrow("import_index")),
                    generatedCount = c.getInt(c.getColumnIndexOrThrow("generated_count")),
                    updatedAtMs = c.getLong(c.getColumnIndexOrThrow("updated_at"))
                )
            }
        }
        return GeneratorCheckpointRecord(
            platform = platform,
            sessionId = "",
            currentLength = CandidateGenerator.minLengthForPlatform(platform),
            cursorIndex = "0",
            shuffleSeed = System.currentTimeMillis().toString(),
            importIndex = 0,
            generatedCount = 0,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    fun enqueueRetry(record: RetryQueueRecord) {
        val cv = ContentValues().apply {
            put("id", record.id)
            put("platform", record.platform.name)
            put("normalized_username", record.normalizedUsername)
            put("reason", record.reason.name)
            put("attempts", record.attempts)
            put("next_retry_at", record.nextRetryAtMs)
            put("created_at", record.createdAtMs)
        }
        writableDatabase.insertWithOnConflict(TABLE_RETRY, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun popDueRetry(platform: TargetPlatform, nowMs: Long = System.currentTimeMillis()): RetryQueueRecord? {
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_RETRY WHERE platform = ? AND next_retry_at <= ? ORDER BY next_retry_at ASC LIMIT 1",
            arrayOf(platform.name, nowMs.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                val rec = RetryQueueRecord(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    platform = TargetPlatform.valueOf(c.getString(c.getColumnIndexOrThrow("platform"))),
                    normalizedUsername = c.getString(c.getColumnIndexOrThrow("normalized_username")),
                    reason = UsernameStatus.valueOf(c.getString(c.getColumnIndexOrThrow("reason"))),
                    attempts = c.getInt(c.getColumnIndexOrThrow("attempts")),
                    nextRetryAtMs = c.getLong(c.getColumnIndexOrThrow("next_retry_at")),
                    createdAtMs = c.getLong(c.getColumnIndexOrThrow("created_at"))
                )
                writableDatabase.delete(TABLE_RETRY, "id = ?", arrayOf(rec.id))
                return rec
            }
        }
        return null
    }

    fun appendErrorLog(log: ErrorLogRecord) {
        val cv = ContentValues().apply {
            put("id", log.id)
            put("session_id", log.sessionId)
            put("platform", log.platform.name)
            put("code", log.code)
            put("message", log.message)
            put("created_at", log.createdAtMs)
        }
        writableDatabase.insertWithOnConflict(TABLE_ERRORS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun listErrorLogs(limit: Int = 100, offset: Int = 0): List<ErrorLogRecord> {
        val out = ArrayList<ErrorLogRecord>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_ERRORS ORDER BY created_at DESC LIMIT ? OFFSET ?",
            arrayOf(limit.toString(), offset.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    ErrorLogRecord(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        sessionId = c.getString(c.getColumnIndexOrThrow("session_id")),
                        platform = TargetPlatform.valueOf(c.getString(c.getColumnIndexOrThrow("platform"))),
                        code = c.getString(c.getColumnIndexOrThrow("code")),
                        message = c.getString(c.getColumnIndexOrThrow("message")),
                        createdAtMs = c.getLong(c.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return out
    }

    fun saveAppSettingsJson(json: String) {
        val cv = ContentValues().apply {
            put("id", "global")
            put("settings_json", json)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict(TABLE_SETTINGS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadAppSettingsJson(): String? {
        readableDatabase.rawQuery(
            "SELECT settings_json FROM $TABLE_SETTINGS WHERE id = 'global' LIMIT 1",
            null
        ).use { c ->
            if (c.moveToFirst()) return c.getString(0)
        }
        return null
    }

    fun saveNamedSearchConfig(id: String, name: String, platform: TargetPlatform, json: String) {
        val cv = ContentValues().apply {
            put("id", id)
            put("name", name)
            put("platform", platform.name)
            put("config_json", json)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict(TABLE_CONFIGS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun saveTargetCalibration(target: TargetCalibrationRecord) {
        val cv = ContentValues().apply {
            put("platform", target.platform.name)
            put("input_x", target.inputX)
            put("input_y", target.inputY)
            put("check_x", target.checkX)
            put("check_y", target.checkY)
            put("error_x", target.errorX)
            put("error_y", target.errorY)
            put("screen_width", target.screenWidth)
            put("screen_height", target.screenHeight)
            put("density_dpi", target.densityDpi)
            put("orientation", target.orientation)
            put("updated_at", target.updatedAtMs)
        }
        writableDatabase.insertWithOnConflict(TABLE_TARGETS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadTargetCalibration(platform: TargetPlatform): TargetCalibrationRecord? {
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_TARGETS WHERE platform = ? LIMIT 1",
            arrayOf(platform.name)
        ).use { c ->
            if (c.moveToFirst()) {
                return TargetCalibrationRecord(
                    platform = platform,
                    inputX = c.getInt(c.getColumnIndexOrThrow("input_x")),
                    inputY = c.getInt(c.getColumnIndexOrThrow("input_y")),
                    checkX = c.getInt(c.getColumnIndexOrThrow("check_x")),
                    checkY = c.getInt(c.getColumnIndexOrThrow("check_y")),
                    errorX = c.getInt(c.getColumnIndexOrThrow("error_x")),
                    errorY = c.getInt(c.getColumnIndexOrThrow("error_y")),
                    screenWidth = c.getInt(c.getColumnIndexOrThrow("screen_width")),
                    screenHeight = c.getInt(c.getColumnIndexOrThrow("screen_height")),
                    densityDpi = c.getInt(c.getColumnIndexOrThrow("density_dpi")),
                    orientation = c.getString(c.getColumnIndexOrThrow("orientation")),
                    updatedAtMs = c.getLong(c.getColumnIndexOrThrow("updated_at"))
                )
            }
        }
        return null
    }

    fun clearHistoryOnly() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_CHECKED, null, null)
            db.delete(TABLE_SESSIONS, null, null)
            db.delete(TABLE_CHECKPOINTS, null, null)
            db.delete(TABLE_RETRY, null, null)
            db.delete(TABLE_ERRORS, null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clearResultsOnly() {
        writableDatabase.delete(TABLE_AVAILABLE, null, null)
    }
}
