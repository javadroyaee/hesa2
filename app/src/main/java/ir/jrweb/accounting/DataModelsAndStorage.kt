package ir.jrweb.accounting

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.util.UUID

enum class EntryType {
    INCOME,  // ورودی پول
    EXPENSE  // پرداختی
}

data class LedgerEntry(
    val id: String = UUID.randomUUID().toString(),
    val date: String,               // YYYY/MM/DD Jalali
    val type: EntryType,
    val title: String,              // نام کالا/خدمات یا نام پرداختی
    val amount: Long,               // مبلغ کل
    val profit: Long = 0L,          // سود (فقط برای ورودی)
    val paymentMethod: String,      // پوز، کارت، نقد، نسیه
    val customerName: String = "",  // نام بدهکار (برای حساب دفتری)
    val customerPhone: String = "", // شماره تماس بدهکار
    val isSettled: Boolean = true,  // آیا تسویه شده؟ (false = بدهکار در حساب دفتری)
    val settledDate: String = "",   // تاریخ تسویه
    val createdAt: Long = System.currentTimeMillis()
)

data class BackupPayload(
    val app: String = "JRwebAccounting",
    val version: Int = 2,
    val exportedAt: String,
    val entries: List<LedgerEntry>
)

object LedgerRepository {
    private const val FILE_NAME = "jrweb_ledger_data.json"
    private val gson = Gson()

    fun loadEntries(context: Context): List<LedgerEntry> {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        return try {
            val json = file.readText(Charsets.UTF_8)
            val type = object : TypeToken<List<LedgerEntry>>() {}.type
            val rawList = gson.fromJson<List<LedgerEntry>>(json, type) ?: emptyList()
            rawList.map { item ->
                if (item.paymentMethod == "نسیه") item else item.copy(isSettled = true)
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveEntries(context: Context, entries: List<LedgerEntry>) {
        val file = File(context.filesDir, FILE_NAME)
        file.writeText(gson.toJson(entries), Charsets.UTF_8)
    }

    fun exportToJsonString(entries: List<LedgerEntry>): String {
        val payload = BackupPayload(
            exportedAt = JalaliCalendarUtil.today().format(),
            entries = entries
        )
        return gson.toJson(payload)
    }

    fun exportToCsvString(entries: List<LedgerEntry>): String {
        val sb = StringBuilder()
        sb.append("\uFEFF")
        sb.append("تاریخ,نوع تراکنش,بابت / نام,مبلغ (تومان),سود (تومان),روش پرداخت,نام مشتری,شماره تماس,وضعیت تسویه\n")
        for (item in entries.sortedByDescending { it.date }) {
            val typeLabel = if (item.type == EntryType.INCOME) "ورودی پول" else "پرداختی"
            val safeTitle = item.title.replace(",", " ")
            val safeCust = item.customerName.replace(",", " ")
            val statusStr = if (item.isSettled) "تسویه شده" else "بدهکار (نسیه)"
            sb.append(",,,,,,,,\n")
        }
        return sb.toString()
    }

    fun importFromJsonString(jsonStr: String): List<LedgerEntry>? {
        return try {
            val trimmed = jsonStr.trim()
            if (trimmed.startsWith("{")) {
                val payload = gson.fromJson(trimmed, BackupPayload::class.java)
                payload?.entries
            } else {
                val type = object : TypeToken<List<LedgerEntry>>() {}.type
                gson.fromJson<List<LedgerEntry>>(trimmed, type)
            }
        } catch (e: Exception) {
            null
        }
    }
}
