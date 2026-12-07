package com.rubleplan.app.data

class TransactionRepository(private val dao: TransactionDao) {
    fun observeTransactions() = dao.observeAll()
    suspend fun add(transaction: TransactionEntity) = dao.insert(transaction)
    suspend fun delete(transaction: TransactionEntity) = dao.delete(transaction)
}
