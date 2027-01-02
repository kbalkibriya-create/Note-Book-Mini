package com.example.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * Itemized product entry attached to a Baki Khata (Due Ledger) loan record.
 * All money values use exact minor-unit Long arithmetic — never floats.
 */
data class BakiProductItem(
    val id: Long,
    val productName: String,
    val quantityDecimal: String = "1",
    val unit: String = "pcs",
    val unitPriceMinor: Long,
    val totalMinor: Long,
    val dateMs: Long = System.currentTimeMillis()
)

object BakiProductCodec {
    const val SETTINGS_KEY = "baki_products_v1"

    fun encode(map: Map<Long, List<BakiProductItem>>): String {
        val root = JSONObject()
        for ((loanId, items) in map) {
            if (items.isEmpty()) continue
            val arr = JSONArray()
            for (it in items) {
                arr.put(
                    JSONObject().apply {
                        put("id", it.id)
                        put("name", it.productName)
                        put("qty", it.quantityDecimal)
                        put("unit", it.unit)
                        put("unitPriceMinor", it.unitPriceMinor)
                        put("totalMinor", it.totalMinor)
                        put("dateMs", it.dateMs)
                    }
                )
            }
            root.put(loanId.toString(), arr)
        }
        return root.toString()
    }

    fun decode(raw: String?): Map<Long, List<BakiProductItem>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<Long, List<BakiProductItem>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val loanId = k.toLongOrNull() ?: continue
                val arr = root.optJSONArray(k) ?: continue
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val name = o.optString("name", "").trim()
                        if (name.isEmpty()) continue
                        add(
                            BakiProductItem(
                                id = o.optLong("id", System.currentTimeMillis() + i),
                                productName = name,
                                quantityDecimal = o.optString("qty", "1").ifBlank { "1" },
                                unit = o.optString("unit", "pcs").ifBlank { "pcs" },
                                unitPriceMinor = o.optLong("unitPriceMinor", 0L).coerceAtLeast(0L),
                                totalMinor = o.optLong("totalMinor", 0L).coerceAtLeast(0L),
                                dateMs = o.optLong("dateMs", System.currentTimeMillis())
                            )
                        )
                    }
                }
                if (list.isNotEmpty()) result[loanId] = list
            }
            result
        }.getOrDefault(emptyMap())
    }
}
