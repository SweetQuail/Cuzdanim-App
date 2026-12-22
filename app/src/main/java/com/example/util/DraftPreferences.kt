package com.example.util

import android.content.Context
import com.example.data.AccountGroup
import com.example.data.BistSettlementMode
import com.example.data.CurrencyOption
import com.example.data.TransactionType
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class BistTradeDraftItem(
    val id: String = UUID.randomUUID().toString(),
    val stockTicker: String = "",
    val stockQuantity: String = "",
    val stockUnitPrice: String = "",
    val stockCommission: String = "",
    val stockSettlementMode: BistSettlementMode = BistSettlementMode.T_PLUS_2,
    val selectedBistAccountId: String? = null,
    val selectedFundingAccountId: String? = null,
)

data class EntryDraft(
    val id: String = UUID.randomUUID().toString(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val isBorsaMode: Boolean = false,
    val type: TransactionType = TransactionType.EXPENSE,
    val amountInput: String = "",
    val currency: CurrencyOption = CurrencyOption.TRY,
    val category: String = "",
    val merchant: String = "",
    val note: String = "",
    val selectedGroup: AccountGroup? = null,
    val selectedAccountId: String? = null,
    val selectedToAccountId: String? = null,
    val eftCommissionInput: String = "",
    val dateTimeMillis: Long = System.currentTimeMillis(),
    val bistTrades: List<BistTradeDraftItem> = emptyList(),
)

object DraftPreferences {
    private const val PREFS_NAME = "cuzdanim_entry_drafts"
    private const val KEY_DRAFTS = "drafts_json"

    fun loadDrafts(context: Context): List<EntryDraft> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DRAFTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val result = mutableListOf<EntryDraft>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val tradesArr = obj.optJSONArray("bistTrades") ?: JSONArray()
                val trades = mutableListOf<BistTradeDraftItem>()
                for (j in 0 until tradesArr.length()) {
                    val tObj = tradesArr.optJSONObject(j) ?: continue
                    trades += BistTradeDraftItem(
                        id = tObj.optString("id").ifBlank { UUID.randomUUID().toString() },
                        stockTicker = tObj.optString("stockTicker"),
                        stockQuantity = tObj.optString("stockQuantity"),
                        stockUnitPrice = tObj.optString("stockUnitPrice"),
                        stockCommission = tObj.optString("stockCommission"),
                        stockSettlementMode = runCatching {
                            BistSettlementMode.valueOf(tObj.optString("stockSettlementMode"))
                        }.getOrDefault(BistSettlementMode.T_PLUS_2),
                        selectedBistAccountId = tObj.optString("selectedBistAccountId").ifBlank { null },
                        selectedFundingAccountId = tObj.optString("selectedFundingAccountId").ifBlank { null },
                    )
                }
                result += EntryDraft(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis()),
                    isBorsaMode = obj.optBoolean("isBorsaMode", false),
                    type = TransactionType.fromRaw(obj.optString("type")),
                    amountInput = obj.optString("amountInput"),
                    currency = CurrencyOption.fromCode(obj.optString("currency")),
                    category = obj.optString("category"),
                    merchant = obj.optString("merchant"),
                    note = obj.optString("note"),
                    selectedGroup = obj.optString("selectedGroup").takeIf { it.isNotBlank() }?.let { AccountGroup.fromRaw(it) },
                    selectedAccountId = obj.optString("selectedAccountId").ifBlank { null },
                    selectedToAccountId = obj.optString("selectedToAccountId").ifBlank { null },
                    eftCommissionInput = obj.optString("eftCommissionInput"),
                    dateTimeMillis = obj.optLong("dateTimeMillis", System.currentTimeMillis()),
                    bistTrades = trades,
                )
            }
            result.sortedByDescending { it.updatedAtMillis }
        }.getOrDefault(emptyList())
    }

    fun saveDraft(context: Context, draft: EntryDraft): List<EntryDraft> {
        val current = loadDrafts(context).toMutableList()
        current.removeAll { it.id == draft.id }
        current.add(0, draft.copy(updatedAtMillis = System.currentTimeMillis()))
        val trimmed = current.take(25)
        persist(context, trimmed)
        return trimmed
    }

    fun deleteDraft(context: Context, draftId: String): List<EntryDraft> {
        val updated = loadDrafts(context).filterNot { it.id == draftId }
        persist(context, updated)
        return updated
    }

    private fun persist(context: Context, drafts: List<EntryDraft>) {
        val arr = JSONArray()
        drafts.forEach { d ->
            val obj = JSONObject().apply {
                put("id", d.id)
                put("updatedAtMillis", d.updatedAtMillis)
                put("isBorsaMode", d.isBorsaMode)
                put("type", d.type.name)
                put("amountInput", d.amountInput)
                put("currency", d.currency.code)
                put("category", d.category)
                put("merchant", d.merchant)
                put("note", d.note)
                put("selectedGroup", d.selectedGroup?.name ?: "")
                put("selectedAccountId", d.selectedAccountId ?: "")
                put("selectedToAccountId", d.selectedToAccountId ?: "")
                put("eftCommissionInput", d.eftCommissionInput)
                put("dateTimeMillis", d.dateTimeMillis)
                val tArr = JSONArray()
                d.bistTrades.forEach { t ->
                    tArr.put(
                        JSONObject().apply {
                            put("id", t.id)
                            put("stockTicker", t.stockTicker)
                            put("stockQuantity", t.stockQuantity)
                            put("stockUnitPrice", t.stockUnitPrice)
                            put("stockCommission", t.stockCommission)
                            put("stockSettlementMode", t.stockSettlementMode.name)
                            put("selectedBistAccountId", t.selectedBistAccountId ?: "")
                            put("selectedFundingAccountId", t.selectedFundingAccountId ?: "")
                        }
                    )
                }
                put("bistTrades", tArr)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DRAFTS, arr.toString())
            .apply()
    }
}
