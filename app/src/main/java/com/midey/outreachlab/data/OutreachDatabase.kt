package com.midey.outreachlab.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object DatabaseMigrationSql {
    fun upgradeFrom1To2(): List<String> = listOf(
        "ALTER TABLE lead_rows ADD COLUMN email_text TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE lead_rows ADD COLUMN status TEXT NOT NULL DEFAULT 'pending'",
        "UPDATE lead_rows SET email_text = email_lower, status = row_state",
        "CREATE INDEX IF NOT EXISTS idx_rows_campaign_status ON lead_rows (campaign_id, status, row_index)",
        "CREATE INDEX IF NOT EXISTS idx_rows_campaign_email_text ON lead_rows (campaign_id, email_text)"
    )
}

class OutreachDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "outreach_lab.db"
        private const val DB_VERSION = 3

        private const val T_CAMPAIGNS = "campaigns"
        private const val T_LEAD_ROWS = "lead_rows"
        private const val T_SENT_HISTORY = "sent_history"
        private const val T_ANALYTICS = "analytics_events"
        private const val T_OWNER_EMAILS = "owner_emails"
    }

    init {
        setWriteAheadLoggingEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_CAMPAIGNS (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                last_opened_at INTEGER NOT NULL,
                headers_json TEXT NOT NULL,
                target_email_header TEXT NOT NULL,
                domain_header TEXT NOT NULL,
                filters_json TEXT NOT NULL,
                filter_match_mode TEXT NOT NULL,
                filter_strict_mode INTEGER NOT NULL DEFAULT 0,
                queue_order TEXT NOT NULL DEFAULT 'FILE',
                queue_order_column TEXT NOT NULL DEFAULT '',
                queue_order_dir TEXT NOT NULL DEFAULT 'ASC',
                queue_shuffle_seed INTEGER NOT NULL DEFAULT 1,
                restrict_recipients INTEGER NOT NULL DEFAULT 0,
                queue_search TEXT NOT NULL DEFAULT '',
                start_from_filtered_queue INTEGER NOT NULL DEFAULT 1,
                selected_domain_idx INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_LEAD_ROWS (
                campaign_id TEXT NOT NULL,
                row_index INTEGER NOT NULL,
                row_json TEXT NOT NULL,
                row_state TEXT NOT NULL DEFAULT 'pending',
                email_lower TEXT NOT NULL DEFAULT '',
                domain_lower TEXT NOT NULL DEFAULT '',
                validity_status TEXT NOT NULL DEFAULT 'unchecked',
                email_text TEXT NOT NULL DEFAULT '',
                status TEXT NOT NULL DEFAULT 'pending',
                PRIMARY KEY (campaign_id, row_index)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_rows_campaign_state ON $T_LEAD_ROWS (campaign_id, row_state, row_index)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_rows_campaign_email ON $T_LEAD_ROWS (campaign_id, email_lower)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_rows_campaign_domain ON $T_LEAD_ROWS (campaign_id, domain_lower)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_rows_campaign_status ON $T_LEAD_ROWS (campaign_id, status, row_index)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_rows_campaign_email_text ON $T_LEAD_ROWS (campaign_id, email_text)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_SENT_HISTORY (
                email_lower TEXT PRIMARY KEY,
                domain_lower TEXT NOT NULL,
                sent_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_history_domain ON $T_SENT_HISTORY (domain_lower)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_ANALYTICS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                sent_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_analytics_ts ON $T_ANALYTICS (sent_at)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_OWNER_EMAILS (
                email_lower TEXT PRIMARY KEY,
                subject TEXT NOT NULL,
                body TEXT NOT NULL,
                store TEXT NOT NULL DEFAULT '',
                confidence TEXT NOT NULL DEFAULT '',
                flags TEXT NOT NULL DEFAULT '',
                row_state TEXT NOT NULL DEFAULT 'pending',
                imported_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2 && newVersion >= 2) {
            DatabaseMigrationSql.upgradeFrom1To2().forEach(db::execSQL)
        }
        if (oldVersion < 3 && newVersion >= 3) {
            db.execSQL("ALTER TABLE campaigns ADD COLUMN start_from_filtered_queue INTEGER NOT NULL DEFAULT 1")
        }
    }

    // ---------- Campaigns ----------

    suspend fun getAllCampaigns(): List<CampaignSnapshot> = withContext(Dispatchers.IO) {
        val out = mutableListOf<CampaignSnapshot>()
        readableDatabase.rawQuery(
            "SELECT * FROM $T_CAMPAIGNS ORDER BY last_opened_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out.add(readCampaignCursor(c))
            }
        }
        out
    }

    suspend fun upsertCampaign(campaign: CampaignSnapshot) = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply {
            put("id", campaign.id)
            put("name", campaign.name)
            put("created_at", campaign.createdAt)
            put("last_opened_at", campaign.lastOpenedAt)
            put("headers_json", serializeStringList(campaign.headers))
            put("target_email_header", campaign.targetEmailHeader)
            put("domain_header", campaign.domainHeader)
            put("filters_json", serializeFilterRules(campaign.filters))
            put("filter_match_mode", campaign.filterMatchMode)
            put("filter_strict_mode", if (campaign.filterStrictMode) 1 else 0)
            put("queue_order", campaign.queueOrder.name)
            put("queue_order_column", campaign.queueOrderColumn)
            put("queue_order_dir", campaign.queueOrderDir.name)
            put("queue_shuffle_seed", campaign.queueShuffleSeed)
            put("restrict_recipients", if (campaign.restrictRecipientsToFilter) 1 else 0)
            put("queue_search", campaign.queueSearchPersisted)
            put("start_from_filtered_queue", if (campaign.startFromFilteredQueue) 1 else 0)
            if (campaign.selectedDomainIdx != null) put("selected_domain_idx", campaign.selectedDomainIdx)
            else putNull("selected_domain_idx")
        }
        writableDatabase.insertWithOnConflict(T_CAMPAIGNS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    suspend fun deleteCampaign(campaignId: String) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(T_LEAD_ROWS, "campaign_id = ?", arrayOf(campaignId))
            db.delete(T_CAMPAIGNS, "id = ?", arrayOf(campaignId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ---------- Lead Rows (500k+ scalable) ----------

    suspend fun replaceCampaignRows(
        campaignId: String,
        headers: List<String>,
        rows: List<Map<String, String>>,
        emailHeader: String,
        domainHeader: String,
        onProgress: ((Int, Int) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(T_LEAD_ROWS, "campaign_id = ?", arrayOf(campaignId))
            val stmt = db.compileStatement(
                "INSERT INTO $T_LEAD_ROWS (campaign_id, row_index, row_json, row_state, email_lower, domain_lower, validity_status, email_text, status) VALUES (?, ?, ?, 'pending', ?, ?, 'unchecked', ?, 'pending')"
            )
            val total = rows.size
            for (idx in rows.indices) {
                val row = rows[idx]
                val emailVal = (if (emailHeader.isNotEmpty()) row[emailHeader] else null)
                    ?: row.entries.firstOrNull { it.key.contains("email", ignoreCase = true) }?.value
                    ?: ""
                val normEmail = emailVal.trim().lowercase(Locale.ROOT)
                val domVal = (if (domainHeader.isNotEmpty()) row[domainHeader] else null) ?: ""
                val normDom = if (domVal.isNotBlank()) domVal.trim().lowercase(Locale.ROOT)
                else normEmail.substringAfter('@', "")

                stmt.clearBindings()
                stmt.bindString(1, campaignId)
                stmt.bindLong(2, idx.toLong())
                stmt.bindString(3, serializeRowMap(headers, row))
                stmt.bindString(4, normEmail)
                stmt.bindString(5, normDom)
                stmt.bindString(6, normEmail)
                stmt.executeInsert()

                if (idx % 2000 == 0 && idx > 0) {
                    onProgress?.invoke(idx, total)
                }
            }
            onProgress?.invoke(total, total)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    suspend fun insertRowBatch(
        campaignId: String,
        headers: List<String>,
        startIndex: Int,
        batch: List<Map<String, String>>,
        emailHeader: String,
        domainHeader: String
    ) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val stmt = db.compileStatement(
                "INSERT OR REPLACE INTO $T_LEAD_ROWS (campaign_id, row_index, row_json, row_state, email_lower, domain_lower, validity_status, email_text, status) VALUES (?, ?, ?, 'pending', ?, ?, 'unchecked', ?, 'pending')"
            )
            batch.forEachIndexed { offset, row ->
                val idx = startIndex + offset
                val emailVal = (if (emailHeader.isNotEmpty()) row[emailHeader] else null)
                    ?: row.entries.firstOrNull { it.key.contains("email", ignoreCase = true) }?.value
                    ?: ""
                val normEmail = emailVal.trim().lowercase(Locale.ROOT)
                val domVal = (if (domainHeader.isNotEmpty()) row[domainHeader] else null) ?: ""
                val normDom = if (domVal.isNotBlank()) domVal.trim().lowercase(Locale.ROOT)
                else normEmail.substringAfter('@', "")

                stmt.clearBindings()
                stmt.bindString(1, campaignId)
                stmt.bindLong(2, idx.toLong())
                stmt.bindString(3, serializeRowMap(headers, row))
                stmt.bindString(4, normEmail)
                stmt.bindString(5, normDom)
                stmt.bindString(6, normEmail)
                stmt.executeInsert()
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    suspend fun clearCampaignRows(campaignId: String) = withContext(Dispatchers.IO) {
        writableDatabase.delete(T_LEAD_ROWS, "campaign_id = ?", arrayOf(campaignId))
    }

    suspend fun loadCampaignRows(campaignId: String): List<LeadRowItem> = withContext(Dispatchers.IO) {
        val out = mutableListOf<LeadRowItem>()
        val pageSize = 5000
        var lastRowIndex = -1
        while (true) {
            var fetched = 0
            readableDatabase.rawQuery(
                "SELECT row_index, row_json, row_state, validity_status FROM $T_LEAD_ROWS WHERE campaign_id = ? AND row_index > ? ORDER BY row_index ASC LIMIT $pageSize",
                arrayOf(campaignId, lastRowIndex.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    fetched++
                    val idx = c.getInt(0)
                    lastRowIndex = idx
                    val data = deserializeRowMap(c.getString(1))
                    val state = RowState.fromDb(c.getString(2))
                    val validity = c.getString(3) ?: "unchecked"
                    out.add(LeadRowItem(idx, data, state, validity))
                }

            }
            if (fetched < pageSize) break
        }
        out
    }

    suspend fun loadCampaignRowsLight(campaignId: String): List<LeadSummary> = withContext(Dispatchers.IO) {
        val out = mutableListOf<LeadSummary>()
        readableDatabase.rawQuery(
            "SELECT row_index, email_text, status, validity_status FROM $T_LEAD_ROWS WHERE campaign_id = ? ORDER BY row_index ASC",
            arrayOf(campaignId)
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    LeadSummary(
                        rowIndex = c.getInt(0),
                        email = c.getString(1).orEmpty(),
                        state = RowState.fromDb(c.getString(2)),
                        validityStatus = c.getString(3).orEmpty().ifBlank { "unchecked" }
                    )
                )
            }
        }
        out
    }

    suspend fun loadLeadRow(campaignId: String, rowIndex: Int): LeadRowItem? = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery(
            "SELECT row_json, row_state, validity_status FROM $T_LEAD_ROWS WHERE campaign_id = ? AND row_index = ? LIMIT 1",
            arrayOf(campaignId, rowIndex.toString())
        ).use { c ->
            if (!c.moveToFirst()) null
            else LeadRowItem(
                rowIndex = rowIndex,
                data = deserializeRowMap(c.getString(0)),
                state = RowState.fromDb(c.getString(1)),
                validityStatus = c.getString(2).orEmpty().ifBlank { "unchecked" }
            )
        }
    }

    suspend fun getCampaignCounts(campaignId: String): Triple<Int, Int, Int> = withContext(Dispatchers.IO) {
        var total = 0
        var processed = 0
        var skipped = 0
        readableDatabase.rawQuery(
            "SELECT row_state, COUNT(*) FROM $T_LEAD_ROWS WHERE campaign_id = ? GROUP BY row_state",
            arrayOf(campaignId)
        ).use { c ->
            while (c.moveToNext()) {
                val st = c.getString(0)
                val cnt = c.getInt(1)
                total += cnt
                when (st) {
                    "processed" -> processed = cnt
                    "skipped" -> skipped = cnt
                }
            }
        }
        Triple(total, processed, skipped)
    }

    suspend fun updateRowStates(campaignId: String, indices: Collection<Int>, state: RowState) = withContext(Dispatchers.IO) {
        if (indices.isEmpty()) return@withContext
        val db = writableDatabase
        db.beginTransaction()
        try {
            val stmt = db.compileStatement(
                "UPDATE $T_LEAD_ROWS SET row_state = ?, status = ? WHERE campaign_id = ? AND row_index = ?"
            )
            for (idx in indices) {
                stmt.clearBindings()
                stmt.bindString(1, state.dbValue)
                stmt.bindString(2, state.dbValue)
                stmt.bindString(3, campaignId)
                stmt.bindLong(4, idx.toLong())
                stmt.executeUpdateDelete()
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    suspend fun updateRowValidityBatch(campaignId: String, updates: Map<Int, String>) = withContext(Dispatchers.IO) {
        if (updates.isEmpty()) return@withContext
        val db = writableDatabase
        db.beginTransaction()
        try {
            val stmt = db.compileStatement(
                "UPDATE $T_LEAD_ROWS SET validity_status = ? WHERE campaign_id = ? AND row_index = ?"
            )
            for ((idx, status) in updates) {
                stmt.clearBindings()
                stmt.bindString(1, status)
                stmt.bindString(2, campaignId)
                stmt.bindLong(3, idx.toLong())
                stmt.executeUpdateDelete()
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ---------- Cross-Campaign Dedupe History ----------

    suspend fun recordSentEmails(addresses: List<String>, timestamp: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        val normalized = addresses.map { it.trim().lowercase(Locale.ROOT) }.filter { it.contains("@") && it.length > 3 }.distinct()
        if (normalized.isEmpty()) return@withContext
        val db = writableDatabase
        db.beginTransaction()
        try {
            val stmt = db.compileStatement(
                "INSERT OR IGNORE INTO $T_SENT_HISTORY (email_lower, domain_lower, sent_at) VALUES (?, ?, ?)"
            )
            for (email in normalized) {
                val dom = email.substringAfter('@', "")
                stmt.clearBindings()
                stmt.bindString(1, email)
                stmt.bindString(2, dom)
                stmt.bindLong(3, timestamp)
                stmt.executeInsert()
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    suspend fun loadSentHistory(): Pair<Map<String, Long>, Map<String, Long>> = withContext(Dispatchers.IO) {
        val emails = HashMap<String, Long>()
        val domains = HashMap<String, Long>()
        readableDatabase.rawQuery("SELECT email_lower, domain_lower, sent_at FROM $T_SENT_HISTORY", null).use { c ->
            while (c.moveToNext()) {
                val email = c.getString(0)
                val dom = c.getString(1)
                val ts = c.getLong(2)
                emails[email] = ts
                if (dom.isNotEmpty()) {
                    val prev = domains[dom]
                    if (prev == null || ts > prev) domains[dom] = ts
                }
            }
        }
        emails to domains
    }

    suspend fun clearSentHistory() = withContext(Dispatchers.IO) {
        writableDatabase.delete(T_SENT_HISTORY, null, null)
    }

    // ---------- Analytics Events ----------

    suspend fun recordAnalyticsEvents(count: Int = 1, timestamp: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        if (count <= 0) return@withContext
        val db = writableDatabase
        db.beginTransaction()
        try {
            val stmt = db.compileStatement("INSERT INTO $T_ANALYTICS (sent_at) VALUES (?)")
            repeat(count) {
                stmt.clearBindings()
                stmt.bindLong(1, timestamp)
                stmt.executeInsert()
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    suspend fun loadAnalyticsEvents(): List<Long> = withContext(Dispatchers.IO) {
        val out = mutableListOf<Long>()
        readableDatabase.rawQuery("SELECT sent_at FROM $T_ANALYTICS ORDER BY sent_at ASC", null).use { c ->
            while (c.moveToNext()) out.add(c.getLong(0))
        }
        out
    }

    suspend fun adjustAnalyticsDay(dayStartMillis: Long, dayEndMillis: Long, add: Boolean, delta: Int) = withContext(Dispatchers.IO) {
        if (delta <= 0) return@withContext
        val db = writableDatabase
        db.beginTransaction()
        try {
            if (add) {
                val midDay = dayStartMillis + 12 * 3600_000L
                val stmt = db.compileStatement("INSERT INTO $T_ANALYTICS (sent_at) VALUES (?)")
                repeat(delta) {
                    stmt.clearBindings()
                    stmt.bindLong(1, midDay)
                    stmt.executeInsert()
                }
            } else {
                db.execSQL(
                    "DELETE FROM $T_ANALYTICS WHERE id IN (SELECT id FROM $T_ANALYTICS WHERE sent_at >= ? AND sent_at < ? ORDER BY id DESC LIMIT ?)",
                    arrayOf<Any>(dayStartMillis, dayEndMillis, delta)
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    suspend fun clearAnalyticsEvents() = withContext(Dispatchers.IO) {
        writableDatabase.delete(T_ANALYTICS, null, null)
    }

    // ---------- Owner Emails ----------

    suspend fun upsertOwnerEmails(entries: List<DocMailEntry>): Pair<Int, Int> = withContext(Dispatchers.IO) {
        var stored = 0
        var replaced = 0
        val db = writableDatabase
        val existing = HashSet<String>()
        readableDatabase.rawQuery("SELECT email_lower FROM $T_OWNER_EMAILS", null).use { c ->
            while (c.moveToNext()) existing.add(c.getString(0))
        }
        db.beginTransaction()
        try {
            val stmt = db.compileStatement(
                "INSERT OR REPLACE INTO $T_OWNER_EMAILS (email_lower, subject, body, store, confidence, flags, row_state, imported_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
            )
            for (e in entries) {
                val key = e.email.trim().lowercase(Locale.ROOT)
                if (existing.contains(key)) replaced++ else stored++
                stmt.clearBindings()
                stmt.bindString(1, key)
                stmt.bindString(2, e.subject)
                stmt.bindString(3, e.body)
                stmt.bindString(4, e.store)
                stmt.bindString(5, e.confidence)
                stmt.bindString(6, e.flags)
                stmt.bindString(7, e.rowState.dbValue)
                stmt.bindLong(8, e.importedAt)
                stmt.executeInsert()
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        stored to replaced
    }

    suspend fun loadOwnerEmails(): Map<String, DocMailEntry> = withContext(Dispatchers.IO) {
        val out = LinkedHashMap<String, DocMailEntry>()
        readableDatabase.rawQuery(
            "SELECT email_lower, subject, body, store, confidence, flags, row_state, imported_at FROM $T_OWNER_EMAILS ORDER BY imported_at ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val email = c.getString(0)
                out[email] = DocMailEntry(
                    email = email,
                    subject = c.getString(1),
                    body = c.getString(2),
                    store = c.getString(3),
                    confidence = c.getString(4),
                    flags = c.getString(5),
                    rowState = RowState.fromDb(c.getString(6)),
                    importedAt = c.getLong(7)
                )
            }
        }
        out
    }

    suspend fun updateOwnerEmailState(email: String, state: RowState) = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply { put("row_state", state.dbValue) }
        writableDatabase.update(T_OWNER_EMAILS, cv, "email_lower = ?", arrayOf(email.trim().lowercase(Locale.ROOT)))
    }

    suspend fun clearOwnerEmails() = withContext(Dispatchers.IO) {
        writableDatabase.delete(T_OWNER_EMAILS, null, null)
    }

    // ---------- Wipe Workspace Only (Never touches analytics/history) ----------

    suspend fun wipeWorkspaceData() = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(T_LEAD_ROWS, null, null)
            db.delete(T_CAMPAIGNS, null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ---------- Serialization Helpers ----------

    private fun readCampaignCursor(c: android.database.Cursor): CampaignSnapshot {
        val domIdxCol = c.getColumnIndex("selected_domain_idx")
        val selectedDom = if (domIdxCol >= 0 && !c.isNull(domIdxCol)) c.getInt(domIdxCol) else null
        val startFilteredCol = c.getColumnIndex("start_from_filtered_queue")
        val startFiltered = if (startFilteredCol >= 0) c.getInt(startFilteredCol) == 1 else true
        return CampaignSnapshot(
            id = c.getString(c.getColumnIndexOrThrow("id")),
            name = c.getString(c.getColumnIndexOrThrow("name")),
            createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
            lastOpenedAt = c.getLong(c.getColumnIndexOrThrow("last_opened_at")),
            headers = deserializeStringList(c.getString(c.getColumnIndexOrThrow("headers_json"))),
            targetEmailHeader = c.getString(c.getColumnIndexOrThrow("target_email_header")),
            domainHeader = c.getString(c.getColumnIndexOrThrow("domain_header")),
            filters = deserializeFilterRules(c.getString(c.getColumnIndexOrThrow("filters_json"))),
            filterMatchMode = c.getString(c.getColumnIndexOrThrow("filter_match_mode")),
            filterStrictMode = c.getInt(c.getColumnIndexOrThrow("filter_strict_mode")) == 1,
            queueOrder = runCatching {
                QueueOrderMode.valueOf(c.getString(c.getColumnIndexOrThrow("queue_order")))
            }.getOrDefault(QueueOrderMode.FILE),
            queueOrderColumn = c.getString(c.getColumnIndexOrThrow("queue_order_column")),
            queueOrderDir = runCatching {
                QueueOrderDir.valueOf(c.getString(c.getColumnIndexOrThrow("queue_order_dir")))
            }.getOrDefault(QueueOrderDir.ASC),
            queueShuffleSeed = c.getInt(c.getColumnIndexOrThrow("queue_shuffle_seed")),
            restrictRecipientsToFilter = c.getInt(c.getColumnIndexOrThrow("restrict_recipients")) == 1,
            queueSearchPersisted = c.getString(c.getColumnIndexOrThrow("queue_search")),
            startFromFilteredQueue = startFiltered,
            selectedDomainIdx = selectedDom
        )
    }

    private fun serializeStringList(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun deserializeStringList(json: String): List<String> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { arr.optString(it, "") }.filter { it.isNotEmpty() }
        }.getOrDefault(emptyList())
    }

    private fun serializeRowMap(headers: List<String>, row: Map<String, String>): String {
        val obj = JSONObject()
        for (h in headers) {
            val v = row[h]
            if (!v.isNullOrEmpty()) obj.put(h, v)
        }
        for ((k, v) in row) {
            if (v.isNotEmpty() && !obj.has(k)) obj.put(k, v)
        }
        return obj.toString()
    }

    private fun deserializeRowMap(json: String): Map<String, String> {
        if (json.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            val map = LinkedHashMap<String, String>(obj.length())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optString(k, "")
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun serializeFilterRules(rules: List<FilterRule>): String {
        val arr = JSONArray()
        for (r in rules) {
            val obj = JSONObject()
            obj.put("id", r.id)
            obj.put("header", r.header)
            obj.put("matchType", r.matchType.name)
            obj.put("value", r.value)
            obj.put("tagReplacement", r.tagReplacement)
            obj.put("showCommons", r.showCommons)
            val vals = JSONArray()
            r.values.forEach { vals.put(it) }
            obj.put("values", vals)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun deserializeFilterRules(json: String): List<FilterRule> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            val list = mutableListOf<FilterRule>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val valsArr = o.optJSONArray("values")
                val vals = if (valsArr != null) List(valsArr.length()) { valsArr.optString(it, "") }.filter { it.isNotEmpty() } else emptyList()
                list.add(
                    FilterRule(
                        id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        header = o.optString("header", ""),
                        matchType = runCatching { MatchType.valueOf(o.optString("matchType", "CONTAINS")) }.getOrDefault(MatchType.CONTAINS),
                        value = o.optString("value", ""),
                        values = vals,
                        tagReplacement = o.optString("tagReplacement", ""),
                        showCommons = o.optBoolean("showCommons", true)
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}
