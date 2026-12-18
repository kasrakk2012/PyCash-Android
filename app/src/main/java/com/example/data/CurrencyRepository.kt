package com.example.data

import com.example.model.CurrencyCode
import com.example.model.CurrencyRate
import com.example.util.DateUtilsHelper
import com.example.util.NumberFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class CurrencyRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val symbolMap = mapOf(
        "price_dollar_rl" to CurrencyCode.USD,
        "price_eur" to CurrencyCode.EUR,
        "price_gbp" to CurrencyCode.GBP,
        "price_try" to CurrencyCode.TRY,
        "price_cny" to CurrencyCode.CNY,
        "price_aed" to CurrencyCode.AED,
        "price_cad" to CurrencyCode.CAD,
        "price_aud" to CurrencyCode.AUD,
        "price_jpy" to CurrencyCode.JPY,
        "price_chf" to CurrencyCode.CHF,
        "price_rub" to CurrencyCode.RUB,
        "price_inr" to CurrencyCode.INR,
        "price_brl" to CurrencyCode.BRL,
        "price_krw" to CurrencyCode.KRW
    )

    /**
     * Proper integer Toman fallback values (fixes Python BUG #7 where `174.990`
     * was interpreted as float 174.99 instead of 174,990 Toman).
     */
    fun fallbackRates(): Map<CurrencyCode, CurrencyRate> {
        val now = DateUtilsHelper.formatTimestampShort()
        val raw = mapOf(
            CurrencyCode.USD to 174_990L,
            CurrencyCode.EUR to 201_710L,
            CurrencyCode.GBP to 233_410L,
            CurrencyCode.TRY to 3_805L,
            CurrencyCode.CNY to 25_860L,
            CurrencyCode.AED to 47_642L,
            CurrencyCode.CAD to 125_580L,
            CurrencyCode.AUD to 123_220L,
            CurrencyCode.JPY to 1_150L,
            CurrencyCode.CHF to 219_690L,
            CurrencyCode.RUB to 2_392L,
            CurrencyCode.INR to 1_839L,
            CurrencyCode.BRL to 33_880L,
            CurrencyCode.KRW to 119L
        )
        return raw.mapValues { (code, price) ->
            CurrencyRate(code = code, priceToman = price, isLive = false, updatedAtText = now)
        }
    }

    suspend fun fetchLiveRates(): Map<CurrencyCode, CurrencyRate> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("https://www.tgju.org/currency")
                .header("User-Agent", "Mozilla/5.0 (Android) PyCash/3.0")
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "fa,en;q=0.9")
                .build()

            val html = client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext fallbackRates()
                resp.body?.string() ?: return@withContext fallbackRates()
            }

            val parsed = parseTgjuHtml(html)
            if (parsed.size >= 3) {
                val base = fallbackRates().toMutableMap()
                parsed.forEach { (k, v) -> base[k] = v }
                base.toSortedMap(compareBy { it.code })
            } else {
                fallbackRates()
            }
        } catch (_: Exception) {
            fallbackRates()
        }
    }

    internal fun parseTgjuHtml(html: String): Map<CurrencyCode, CurrencyRate> {
        val now = DateUtilsHelper.formatTimestampShort()
        val result = mutableMapOf<CurrencyCode, CurrencyRate>()

        val patterns = listOf(
            Regex("""data-market-row="([^"]+)"[\s\S]{0,500}?price(?:__value)?[^>]*>([^<]+)<"""),
            Regex("""data-market-row="([^"]+)"[\s\S]{0,500}?class="[^"]*price[^"]*"[^>]*>([^<]+)<"""),
            Regex("""(price_[a-z_]+)[\s\S]{0,300}?(?:data-col="last"[^>]*>|class="[^"]*price[^"]*"[^>]*>)([^<]+)<""")
        )

        for (pat in patterns) {
            for (match in pat.findAll(html)) {
                val sym = match.groupValues[1]
                val code = symbolMap[sym] ?: continue
                if (result.containsKey(code)) continue
                val priceRial = parsePriceLong(match.groupValues[2]) ?: continue
                val priceToman = (priceRial / 10L).coerceAtLeast(1L)
                result[code] = CurrencyRate(code = code, priceToman = priceToman, isLive = true, updatedAtText = now)
            }
        }
        return result
    }

    private fun parsePriceLong(raw: String): Long? {
        val digits = NumberFormatter.normalizeDigits(raw).filter { it.isDigit() }
        return digits.toLongOrNull()?.takeIf { it > 0L }
    }
}
