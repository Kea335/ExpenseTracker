package com.example.expensetracker.data.repository

import com.example.expensetracker.data.local.DefaultCategories
import com.example.expensetracker.data.local.dao.FinanceDao
import com.example.expensetracker.data.local.entity.CategoryEntity
import com.example.expensetracker.data.local.entity.TransactionEntity
import com.example.expensetracker.data.local.entity.TransactionWithCategory
import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.BackupSnapshot
import com.example.expensetracker.domain.model.Category
import com.example.expensetracker.domain.model.Transaction
import com.example.expensetracker.domain.model.TransactionInput
import com.example.expensetracker.domain.model.TransactionRecord
import com.example.expensetracker.domain.model.TransactionType
import com.example.expensetracker.domain.repository.FinanceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class FinanceRepositoryImpl(private val dao: FinanceDao) : FinanceRepository {

    override val transactions: Flow<List<Transaction>> = dao.observeTransactions()
        .map { rows -> rows.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)

    override val categories: Flow<List<Category>> = dao.observeCategories()
        .map { rows -> rows.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)

    override suspend fun getTransaction(id: Int): Transaction? = dao.getTransaction(id)?.toDomain()

    override suspend fun saveTransaction(input: TransactionInput): Int {
        val entity = TransactionEntity(
            id = input.id ?: 0,
            type = input.type.name,
            amountMinor = input.amountMinor,
            account = input.account.name,
            categoryId = when (input.type) {
                TransactionType.INCOME, TransactionType.EXPENSE -> input.categoryId
                TransactionType.TRANSFER, TransactionType.ADJUSTMENT -> null
            },
            timestamp = input.timestamp,
            note = input.note.trim()
        )
        return if (input.id == null) {
            dao.insertTransaction(entity).toInt()
        } else {
            dao.updateTransaction(entity)
            input.id
        }
    }

    override suspend fun deleteTransaction(id: Int) = dao.deleteTransaction(id)

    override suspend fun restoreTransaction(transaction: Transaction) {
        dao.upsertTransaction(
            TransactionEntity(
                id = transaction.id,
                type = transaction.type.name,
                amountMinor = transaction.amountMinor,
                account = transaction.account.name,
                categoryId = transaction.category?.id,
                timestamp = transaction.timestamp,
                note = transaction.note
            )
        )
    }

    override suspend fun saveCategory(category: Category): Int {
        val entity = category.toEntity()
        return if (category.id == 0) {
            dao.insertCategory(entity).toInt()
        } else {
            dao.updateCategory(entity)
            category.id
        }
    }

    override suspend fun deleteCategory(id: Int) {
        val fallback = dao.getSystemCategory() ?: error("“${DefaultCategories.SYSTEM_NAME}” kateqoriyası tapılmadı")
        require(fallback.id != id) { "Bu kateqoriya silinə bilməz" }
        dao.deleteCategoryKeepingTransactions(id, fallback.id)
    }

    override suspend fun exportSnapshot(): BackupSnapshot = BackupSnapshot(
        categories = dao.getCategories().map { it.toDomain() },
        transactions = dao.getAllTransactions().map {
            TransactionRecord(
                id = it.id,
                type = TransactionType.valueOf(it.type),
                amountMinor = it.amountMinor,
                account = Account.valueOf(it.account),
                categoryId = it.categoryId,
                timestamp = it.timestamp,
                note = it.note
            )
        }
    )

    override suspend fun importSnapshot(snapshot: BackupSnapshot) {
        val categories = snapshot.categories.map { it.toEntity() }.toMutableList()
        if (categories.none { it.isSystem }) {
            val nextId = (categories.maxOfOrNull { it.id } ?: 0) + 1
            categories += CategoryEntity(nextId, DefaultCategories.SYSTEM_NAME, 7, "other", null, true)
        }
        val validIds = categories.map { it.id }.toSet()
        val systemId = categories.first { it.isSystem }.id
        val transactions = snapshot.transactions.map { r ->
            val needsCategory = r.type == TransactionType.INCOME || r.type == TransactionType.EXPENSE
            val categoryId = when {
                !needsCategory -> null
                r.categoryId != null && r.categoryId in validIds -> r.categoryId
                else -> systemId
            }
            TransactionEntity(r.id, r.type.name, r.amountMinor, r.account.name, categoryId, r.timestamp, r.note)
        }
        dao.replaceAll(categories, transactions)
    }

    override suspend fun resetAll() {
        val defaults = DefaultCategories.all.mapIndexed { index, seed ->
            CategoryEntity(index + 1, seed.name, seed.colorSlot, seed.iconKey, null, seed.isSystem)
        }
        // One database transaction: either everything is reset or nothing is.
        dao.replaceAll(defaults, emptyList())
    }
}

private fun CategoryEntity.toDomain() = Category(
    id = id,
    name = name,
    colorSlot = colorSlot,
    iconKey = iconKey,
    monthlyBudgetMinor = monthlyBudgetMinor,
    isSystem = isSystem
)

private fun Category.toEntity() = CategoryEntity(
    id = id,
    name = name.trim(),
    colorSlot = colorSlot,
    iconKey = iconKey,
    monthlyBudgetMinor = monthlyBudgetMinor?.takeIf { it > 0 },
    isSystem = isSystem
)

private fun TransactionWithCategory.toDomain() = Transaction(
    id = transaction.id,
    type = runCatching { TransactionType.valueOf(transaction.type) }.getOrDefault(TransactionType.EXPENSE),
    amountMinor = transaction.amountMinor,
    account = runCatching { Account.valueOf(transaction.account) }.getOrDefault(Account.MAIN),
    category = category?.toDomain(),
    timestamp = transaction.timestamp,
    note = transaction.note
)
