package com.example.core

import org.json.JSONArray
import org.json.JSONObject

enum class RecurringType {
    RENT,
    BILL,
    EXPENSE
}

data class RecurringExpenseRule(
    val id: Long,
    val title: String,
    val type: RecurringType,
    val billType: String = "Electricity",
    val providerOrLandlord: String = "",
    val categoryName: String = "Other",
    val amountMinor: Long,
    val currencyCode: String,
    val dayOfMonth: Int = 1,
    val autoPostTransaction: Boolean = false,
    val enabled: Boolean = true,
    val lastGeneratedMonth: String = "",
    val note: String = ""
)

object RecurringExpenseCodec {
    const val SETTINGS_KEY = "recurring_expense_rules_v1"

    fun encode(rules: List<RecurringExpenseRule>): String {
        val arr = JSONArray()
        for (r in rules) {
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("type", r.type.name)
                    put("billType", r.billType)
                    put("providerOrLandlord", r.providerOrLandlord)
                    put("categoryName", r.categoryName)
                    put("amountMinor", r.amountMinor)
                    put("currencyCode", r.currencyCode)
                    put("dayOfMonth", r.dayOfMonth.coerceIn(1, 28))
                    put("autoPostTransaction", r.autoPostTransaction)
                    put("enabled", r.enabled)
                    put("lastGeneratedMonth", r.lastGeneratedMonth)
                    put("note", r.note)
                }
            )
        }
        return arr.toString()
    }

    fun decode(raw: String?): List<RecurringExpenseRule> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val type = runCatching {
                        RecurringType.valueOf(o.optString("type", RecurringType.EXPENSE.name))
                    }.getOrDefault(RecurringType.EXPENSE)
                    val amount = o.optLong("amountMinor", 0L)
                    if (amount <= 0L) continue
                    add(
                        RecurringExpenseRule(
                            id = o.optLong("id", System.currentTimeMillis() + i),
                            title = o.optString("title", "Recurring Expense"),
                            type = type,
                            billType = o.optString("billType", "Other"),
                            providerOrLandlord = o.optString("providerOrLandlord", ""),
                            categoryName = o.optString("categoryName", "Other"),
                            amountMinor = amount,
                            currencyCode = o.optString("currencyCode", "BDT"),
                            dayOfMonth = o.optInt("dayOfMonth", 1).coerceIn(1, 28),
                            autoPostTransaction = o.optBoolean("autoPostTransaction", false),
                            enabled = o.optBoolean("enabled", true),
                            lastGeneratedMonth = o.optString("lastGeneratedMonth", ""),
                            note = o.optString("note", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
