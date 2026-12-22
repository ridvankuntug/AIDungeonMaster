package com.example.data.ai

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AiUsageSnapshot(
    val todayKey: String = "",
    val monthKey: String = "",
    val requestsToday: Int = 0,
    val requestsThisMonth: Int = 0,
    val requestsTotal: Int = 0,
    val requestsLastMinute: Int = 0,
    val tokensToday: Long = 0L,
    val promptTokensToday: Long = 0L,
    val outputTokensToday: Long = 0L,
    val tokensThisMonth: Long = 0L,
    val tokensTotal: Long = 0L,
    val primaryCallsToday: Int = 0,
    val fallbackCallsToday: Int = 0,
    val quotaErrorsToday: Int = 0,
    val lastModelUsed: String = "",
    val lastRequestTimeMs: Long = 0L,
    val lastQuotaErrorTimeMs: Long = 0L,
    val lastQuotaErrorMessage: String = "",
    val hasTokenMetadata: Boolean = false
)

class AiUsageTracker(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val lock = Any()
    private val _usageFlow = MutableStateFlow(readSnapshotLocked(System.currentTimeMillis()))
    val usageFlow: StateFlow<AiUsageSnapshot> = _usageFlow.asStateFlow()

    fun refresh() {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            ensureRolloverLocked(now)
            _usageFlow.value = readSnapshotLocked(now)
        }
    }

    fun recordSuccess(
        modelName: String,
        usedFallback: Boolean,
        promptTokens: Int?,
        outputTokens: Int?,
        totalTokens: Int?
    ) {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            ensureRolloverLocked(now)

            val prevTimestamps = readMinuteTimestampsLocked(now)
            prevTimestamps.add(now)

            val safePrompt = (promptTokens ?: 0).coerceAtLeast(0).toLong()
            val safeOutput = (outputTokens ?: 0).coerceAtLeast(0).toLong()
            val safeTotal = when {
                totalTokens != null && totalTokens > 0 -> totalTokens.toLong()
                safePrompt + safeOutput > 0L -> safePrompt + safeOutput
                else -> 0L
            }
            val gotMetadata = safeTotal > 0L || safePrompt > 0L || safeOutput > 0L

            prefs.edit()
                .putInt(KEY_REQ_TODAY, prefs.getInt(KEY_REQ_TODAY, 0) + 1)
                .putInt(KEY_REQ_MONTH, prefs.getInt(KEY_REQ_MONTH, 0) + 1)
                .putInt(KEY_REQ_TOTAL, prefs.getInt(KEY_REQ_TOTAL, 0) + 1)
                .putLong(KEY_TOK_TODAY, prefs.getLong(KEY_TOK_TODAY, 0L) + safeTotal)
                .putLong(KEY_PROMPT_TOK_TODAY, prefs.getLong(KEY_PROMPT_TOK_TODAY, 0L) + safePrompt)
                .putLong(KEY_OUTPUT_TOK_TODAY, prefs.getLong(KEY_OUTPUT_TOK_TODAY, 0L) + safeOutput)
                .putLong(KEY_TOK_MONTH, prefs.getLong(KEY_TOK_MONTH, 0L) + safeTotal)
                .putLong(KEY_TOK_TOTAL, prefs.getLong(KEY_TOK_TOTAL, 0L) + safeTotal)
                .putInt(
                    if (usedFallback) KEY_FALLBACK_TODAY else KEY_PRIMARY_TODAY,
                    prefs.getInt(if (usedFallback) KEY_FALLBACK_TODAY else KEY_PRIMARY_TODAY, 0) + 1
                )
                .putString(KEY_LAST_MODEL, modelName)
                .putLong(KEY_LAST_REQ_MS, now)
                .putString(KEY_MINUTE_TIMESTAMPS, prevTimestamps.joinToString(","))
                .putBoolean(KEY_HAS_TOKEN_META, prefs.getBoolean(KEY_HAS_TOKEN_META, false) || gotMetadata)
                .apply()

            _usageFlow.value = readSnapshotLocked(now)
        }
    }

    fun recordQuotaError(rawMessage: String) {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            ensureRolloverLocked(now)
            prefs.edit()
                .putInt(KEY_QUOTA_ERR_TODAY, prefs.getInt(KEY_QUOTA_ERR_TODAY, 0) + 1)
                .putLong(KEY_LAST_QUOTA_ERR_MS, now)
                .putString(KEY_LAST_QUOTA_ERR_MSG, rawMessage.take(180))
                .apply()
            _usageFlow.value = readSnapshotLocked(now)
        }
    }

    fun resetAllStats() {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            prefs.edit()
                .clear()
                .putString(KEY_TODAY, dayKey(now))
                .putString(KEY_MONTH, monthKey(now))
                .apply()
            _usageFlow.value = readSnapshotLocked(now)
        }
    }

    private fun ensureRolloverLocked(now: Long) {
        val currentDay = dayKey(now)
        val currentMonth = monthKey(now)
        val savedDay = prefs.getString(KEY_TODAY, null)
        val savedMonth = prefs.getString(KEY_MONTH, null)
        val editor = prefs.edit()
        var changed = false

        if (savedDay != currentDay) {
            editor.putString(KEY_TODAY, currentDay)
                .putInt(KEY_REQ_TODAY, 0)
                .putLong(KEY_TOK_TODAY, 0L)
                .putLong(KEY_PROMPT_TOK_TODAY, 0L)
                .putLong(KEY_OUTPUT_TOK_TODAY, 0L)
                .putInt(KEY_PRIMARY_TODAY, 0)
                .putInt(KEY_FALLBACK_TODAY, 0)
                .putInt(KEY_QUOTA_ERR_TODAY, 0)
                .putString(KEY_LAST_QUOTA_ERR_MSG, "")
                .putLong(KEY_LAST_QUOTA_ERR_MS, 0L)
            changed = true
        }
        if (savedMonth != currentMonth) {
            editor.putString(KEY_MONTH, currentMonth)
                .putInt(KEY_REQ_MONTH, 0)
                .putLong(KEY_TOK_MONTH, 0L)
            changed = true
        }
        val pruned = readMinuteTimestampsLocked(now)
        editor.putString(KEY_MINUTE_TIMESTAMPS, pruned.joinToString(","))
        if (changed) editor.apply() else editor.apply()
    }

    private fun readMinuteTimestampsLocked(now: Long): MutableList<Long> {
        val cutoff = now - ONE_MINUTE_MS
        val raw = prefs.getString(KEY_MINUTE_TIMESTAMPS, "").orEmpty()
        if (raw.isBlank()) return mutableListOf()
        return raw.split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it >= cutoff }
            .toMutableList()
    }

    private fun readSnapshotLocked(now: Long): AiUsageSnapshot {
        val recent = readMinuteTimestampsLocked(now)
        return AiUsageSnapshot(
            todayKey = prefs.getString(KEY_TODAY, dayKey(now)).orEmpty(),
            monthKey = prefs.getString(KEY_MONTH, monthKey(now)).orEmpty(),
            requestsToday = prefs.getInt(KEY_REQ_TODAY, 0),
            requestsThisMonth = prefs.getInt(KEY_REQ_MONTH, 0),
            requestsTotal = prefs.getInt(KEY_REQ_TOTAL, 0),
            requestsLastMinute = recent.size,
            tokensToday = prefs.getLong(KEY_TOK_TODAY, 0L),
            promptTokensToday = prefs.getLong(KEY_PROMPT_TOK_TODAY, 0L),
            outputTokensToday = prefs.getLong(KEY_OUTPUT_TOK_TODAY, 0L),
            tokensThisMonth = prefs.getLong(KEY_TOK_MONTH, 0L),
            tokensTotal = prefs.getLong(KEY_TOK_TOTAL, 0L),
            primaryCallsToday = prefs.getInt(KEY_PRIMARY_TODAY, 0),
            fallbackCallsToday = prefs.getInt(KEY_FALLBACK_TODAY, 0),
            quotaErrorsToday = prefs.getInt(KEY_QUOTA_ERR_TODAY, 0),
            lastModelUsed = prefs.getString(KEY_LAST_MODEL, "").orEmpty(),
            lastRequestTimeMs = prefs.getLong(KEY_LAST_REQ_MS, 0L),
            lastQuotaErrorTimeMs = prefs.getLong(KEY_LAST_QUOTA_ERR_MS, 0L),
            lastQuotaErrorMessage = prefs.getString(KEY_LAST_QUOTA_ERR_MSG, "").orEmpty(),
            hasTokenMetadata = prefs.getBoolean(KEY_HAS_TOKEN_META, false)
        )
    }

    private fun dayKey(timeMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timeMs))

    private fun monthKey(timeMs: Long): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date(timeMs))

    private companion object {
        const val PREFS_NAME = "kadim_zar_ai_usage"
        const val ONE_MINUTE_MS = 60_000L

        const val KEY_TODAY = "today_key"
        const val KEY_MONTH = "month_key"
        const val KEY_REQ_TODAY = "req_today"
        const val KEY_REQ_MONTH = "req_month"
        const val KEY_REQ_TOTAL = "req_total"
        const val KEY_TOK_TODAY = "tok_today"
        const val KEY_PROMPT_TOK_TODAY = "prompt_tok_today"
        const val KEY_OUTPUT_TOK_TODAY = "output_tok_today"
        const val KEY_TOK_MONTH = "tok_month"
        const val KEY_TOK_TOTAL = "tok_total"
        const val KEY_PRIMARY_TODAY = "primary_today"
        const val KEY_FALLBACK_TODAY = "fallback_today"
        const val KEY_QUOTA_ERR_TODAY = "quota_err_today"
        const val KEY_LAST_MODEL = "last_model"
        const val KEY_LAST_REQ_MS = "last_req_ms"
        const val KEY_LAST_QUOTA_ERR_MS = "last_quota_err_ms"
        const val KEY_LAST_QUOTA_ERR_MSG = "last_quota_err_msg"
        const val KEY_MINUTE_TIMESTAMPS = "minute_timestamps"
        const val KEY_HAS_TOKEN_META = "has_token_meta"
    }
}
