package com.example.expensetracker.data.backup

import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.AzDates
import com.example.expensetracker.domain.model.BackupSnapshot
import com.example.expensetracker.domain.model.Category
import com.example.expensetracker.domain.model.Money
import com.example.expensetracker.domain.model.Transaction
import com.example.expensetracker.domain.model.TransactionRecord
import com.example.expensetracker.domain.model.TransactionType
import org.json.JSONArray
import org.json.JSONObject
import java.time.ZoneId

/** JSON backup (full restore) and CSV export (for Excel / Google Sheets). */
object BackupSerializer {
    private const val FORMAT = "zenith-backup"
    private const val VERSION = 1

    fun toJson(snapshot: BackupSnapshot, exportedAt: Long): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("version", VERSION)
        root.put("exportedAt", exportedAt)
        root.put("categories", JSONArray().apply {
            snapshot.categories.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("colorSlot", c.colorSlot)
                    put("iconKey", c.iconKey)
                    put("monthlyBudgetMinor", c.monthlyBudgetMinor ?: JSONObject.NULL)
                    put("isSystem", c.isSystem)
                })
            }
        })
        root.put("transactions", JSONArray().apply {
            snapshot.transactions.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("type", t.type.name)
                    put("amountMinor", t.amountMinor)
                    put("account", t.account.name)
                    put("categoryId", t.categoryId ?: JSONObject.NULL)
                    put("timestamp", t.timestamp)
                    put("note", t.note)
                })
            }
        })
        return root.toString(2)
    }

    /** @throws IllegalArgumentException with a user-facing (Azerbaijani) message. */
    fun fromJson(text: String): BackupSnapshot {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw IllegalArgumentException("Fayl oxunmadı: JSON formatında deyil")
        }
        require(root.optString("format") == FORMAT) { "Bu fayl Zenith ehtiyat nüsxəsi deyil" }
        require(root.optInt("version") <= VERSION) { "Bu ehtiyat nüsxə tətbiqin daha yeni versiyası ilə yaradılıb" }

        try {
            val categories = root.getJSONArray("categories").objects().map { o ->
                Category(
                    id = o.getInt("id"),
                    name = o.getString("name"),
                    colorSlot = o.optInt("colorSlot", 0).coerceIn(0, 7),
                    iconKey = o.optString("iconKey", "tag"),
                    monthlyBudgetMinor = if (o.isNull("monthlyBudgetMinor")) null else o.getLong("monthlyBudgetMinor"),
                    isSystem = o.optBoolean("isSystem", false)
                )
            }
            val transactions = root.getJSONArray("transactions").objects().map { o ->
                val typeName = o.getString("type")
                val accountName = o.getString("account")
                TransactionRecord(
                    id = o.getInt("id"),
                    type = TransactionType.values().firstOrNull { it.name == typeName }
                        ?: throw IllegalArgumentException("Naməlum əməliyyat növü: $typeName"),
                    amountMinor = o.getLong("amountMinor"),
                    account = Account.values().firstOrNull { it.name == accountName }
                        ?: throw IllegalArgumentException("Naməlum hesab: $accountName"),
                    categoryId = if (o.isNull("categoryId")) null else o.getInt("categoryId"),
                    timestamp = o.getLong("timestamp"),
                    note = o.optString("note", "")
                )
            }
            require(categories.map { it.id }.toSet().size == categories.size) { "Kateqoriya identifikatorları təkrarlanır" }
            require(transactions.map { it.id }.toSet().size == transactions.size) { "Əməliyyat identifikatorları təkrarlanır" }
            // Only an adjustment carries a sign; a negative or zero income/expense/transfer
            // would silently corrupt every balance and total after the restore.
            require(transactions.all { if (it.type == TransactionType.ADJUSTMENT) it.amountMinor != 0L else it.amountMinor > 0 }) {
                "Ehtiyat nüsxədə yanlış məbləğ var"
            }
            return BackupSnapshot(categories, transactions)
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException(e.message ?: "Ehtiyat nüsxə zədələnib")
        } catch (e: Exception) {
            throw IllegalArgumentException("Ehtiyat nüsxə zədələnib: ${e.message}")
        }
    }

    /** Plain "-1234,50": no grouping, so Excel/Sheets in an az/ru/tr locale read it as a number. */
    fun csvAmount(minor: Long): String {
        val sign = if (minor < 0) "-" else ""
        val abs = kotlin.math.abs(minor)
        return "$sign${abs / 100},${(abs % 100).toString().padStart(2, '0')}"
    }

    /** Semicolon-separated with a UTF-8 BOM so Excel opens Azerbaijani letters and comma decimals correctly. */
    fun toCsv(transactions: List<Transaction>, zone: ZoneId = ZoneId.systemDefault()): String {
        val sb = StringBuilder("﻿")
        sb.append("Tarix;Saat;Növ;Hesab;Kateqoriya;Məbləğ;Qeyd\n")
        transactions.sortedBy { it.timestamp }.forEach { t ->
            val date = AzDates.toDate(t.timestamp, zone)
            val typeLabel = when (t.type) {
                TransactionType.INCOME -> "Gəlir"
                TransactionType.EXPENSE -> "Xərc"
                TransactionType.TRANSFER -> "Köçürmə"
                TransactionType.ADJUSTMENT -> "Düzəliş"
            }
            val account = if (t.type == TransactionType.TRANSFER) {
                "${t.account.title} → ${t.account.other.title}"
            } else {
                t.account.title
            }
            val signed = when (t.type) {
                TransactionType.EXPENSE -> -t.amountMinor
                else -> t.amountMinor
            }
            sb.append(
                listOf(
                    date.toString(),
                    AzDates.time(t.timestamp, zone),
                    typeLabel,
                    account,
                    t.category?.name ?: "",
                    csvAmount(signed),
                    t.note
                ).joinToString(";") { escape(it) }
            )
            sb.append('\n')
        }
        return sb.toString()
    }

    private fun escape(value: String): String =
        if (value.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
}
