package com.meth.music.dj

import android.content.Context
import com.meth.music.data.Http
import com.meth.music.data.TrackLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Kilex DJ's one door to Google's Gemini, with the listener's own free key ([DjKey]).
 *
 * Small and fast on purpose (docs/reports/Kilex AI DJ design.md): Flash-Lite models with their
 * default "minimal" thinking, a JSON answer in a fixed shape, a hard time limit, and a daily
 * budget kept on the phone, because the free tier allows a few hundred calls a day and resets at
 * midnight Pacific time. Model names change, so they're a list tried in order, and the one that
 * answered is remembered.
 */
object Gemini {
    private const val TAG = "KilexDJ"
    private const val BASE = "https://generativelanguage.googleapis.com/v1beta/"
    private const val PREFS = "kilex_dj"
    private const val KEY_DAY = "budget_day"
    private const val KEY_USED = "budget_used"
    private const val KEY_MODEL = "model"
    private const val KEY_RESTING_DAY = "resting_day"

    /** Newest first; "latest" is Google's own name that follows the current Flash-Lite. */
    private val MODELS = listOf("gemini-flash-lite-latest", "gemini-3.5-flash-lite", "gemini-3.1-flash-lite", "gemini-2.5-flash-lite")

    /** Kilex's own ceiling, under the free tier's daily limit; extras stop at [SOFT_LIMIT]. */
    const val DAILY_LIMIT = 300
    const val SOFT_LIMIT = 210

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val client by lazy {
        Http.client.newBuilder()
            .callTimeout(9, TimeUnit.SECONDS)
            .readTimeout(9, TimeUnit.SECONDS)
            .build()
    }

    /** How the key test went, in words the listener can act on. */
    enum class KeyCheck { OK, WRONG_KEY, LIMIT, COUNTRY, OFFLINE }

    /** A quick check of [key] that uses none of the day's calls: the model list. */
    suspend fun check(key: String): KeyCheck = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(BASE + "models?pageSize=1").header("x-goog-api-key", key).get().build()
        runCatching {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                when {
                    response.isSuccessful -> KeyCheck.OK
                    response.code == 429 -> KeyCheck.LIMIT
                    "location" in text.lowercase() || "region" in text.lowercase() -> KeyCheck.COUNTRY
                    else -> KeyCheck.WRONG_KEY
                }
            }
        }.getOrElse { KeyCheck.OFFLINE }
    }

    /** Why a call didn't give an answer. */
    sealed class Failure(message: String) : Exception(message) {
        class NoKey : Failure("no key")
        class Resting : Failure("daily limit reached")
        class Refused(code: Int, text: String) : Failure("HTTP $code $text")
    }

    /** Whether today's budget still allows the extras (follow-up ideas and lines). */
    fun roomForExtras(context: Context): Boolean = used(context) < SOFT_LIMIT

    /** Whether the DJ is resting until the daily reset (11:00 in Tanzania in November). */
    fun resting(context: Context): Boolean =
        used(context) >= DAILY_LIMIT || prefs(context).getString(KEY_RESTING_DAY, null) == pacificDay()

    /**
     * One call: [prompt] in, the answer's JSON text out, in the [schema] shape. Tries the next
     * model only when one is gone (404); never waits on a busy one (429) — the caller plays radio.
     */
    suspend fun ask(context: Context, prompt: String, schema: String): Result<String> = withContext(Dispatchers.IO) {
        val key = DjKey.get(context) ?: return@withContext Result.failure(Failure.NoKey())
        if (resting(context)) return@withContext Result.failure(Failure.Resting())
        val body = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray { add(buildJsonObject { put("text", prompt) }) })
                })
            })
            putJsonObject("generationConfig") {
                put("responseMimeType", "application/json")
                put("responseSchema", json.parseToJsonElement(schema))
                put("temperature", 0.9)
                put("maxOutputTokens", 900)
            }
        }.toString()
        val known = prefs(context).getString(KEY_MODEL, null)
        val order = listOfNotNull(known) + MODELS.filterNot { it == known }
        var last: Throwable = Failure.Refused(0, "no model answered")
        for (model in order) {
            spend(context)
            val request = Request.Builder()
                .url(BASE + "models/$model:generateContent")
                .header("x-goog-api-key", key)
                .post(body.toRequestBody(jsonType))
                .build()
            val outcome = runCatching {
                client.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    if (!response.isSuccessful) throw Failure.Refused(response.code, text.take(200))
                    answerText(text) ?: throw Failure.Refused(response.code, "empty answer")
                }
            }
            outcome.onSuccess {
                if (model != known) prefs(context).edit().putString(KEY_MODEL, model).apply()
                return@withContext Result.success(it)
            }
            last = outcome.exceptionOrNull() ?: last
            TrackLog.w(TAG, "Kilex DJ: $model: ${last.message}")
            val code = (last as? Failure.Refused)?.message?.removePrefix("HTTP ")?.substringBefore(' ')?.toIntOrNull()
            when (code) {
                // Gone or renamed: the next name on the list.
                404 -> continue
                // Today's free calls are used up: rest until Google's reset.
                429 -> if ("day" in last.message.orEmpty().lowercase() || "quota" in last.message.orEmpty().lowercase()) {
                    prefs(context).edit().putString(KEY_RESTING_DAY, pacificDay()).apply()
                }
                else -> Unit
            }
            break
        }
        Result.failure(last)
    }

    private fun answerText(response: String): String? = runCatching {
        json.parseToJsonElement(response).jsonObject["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject?.get("parts")?.jsonArray
            ?.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull }
            ?.joinToString("")?.takeIf { it.isNotBlank() }
    }.getOrNull()

    // ---- The day's budget ----

    /** Google's free-tier day: it starts at midnight in California. */
    private fun pacificDay(): String = LocalDate.now(ZoneId.of("America/Los_Angeles")).toString()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun used(context: Context): Int {
        val p = prefs(context)
        return if (p.getString(KEY_DAY, null) == pacificDay()) p.getInt(KEY_USED, 0) else 0
    }

    private fun spend(context: Context) {
        prefs(context).edit().putString(KEY_DAY, pacificDay()).putInt(KEY_USED, used(context) + 1).apply()
    }

    /** When today's free calls come back, on this phone's clock ("11:00"). */
    fun resetTime(): String {
        val next = java.time.ZonedDateTime.now(ZoneId.of("America/Los_Angeles")).toLocalDate().plusDays(1)
            .atStartOfDay(ZoneId.of("America/Los_Angeles")).withZoneSameInstant(ZoneId.systemDefault())
        return "%02d:%02d".format(next.hour, next.minute)
    }
}
