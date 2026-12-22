package com.example.data

import android.content.Context
import com.example.R
import com.example.util.CsvImportRow
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.Date
import java.util.UUID

class LedgerRepository(
    private val db: FirebaseFirestore,
    private val localDao: LocalLedgerDao,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDao = LocalLedgerDatabase.getInstance(context).ledgerDao(),
    )

    private fun isLocalMode(userId: String): Boolean = userId == LOCAL_USER_ID

    private fun requireCloudUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Bulut senkronizasyonu için Google hesabı ile giriş yapmalısınız.")
    }

    private fun transactionsCol(uid: String) =
        db.collection("users").document(uid).collection("transactions")

    private fun accountsCol(uid: String) =
        db.collection("users").document(uid).collection("accounts")

    private fun debtsCol(uid: String) =
        db.collection("users").document(uid).collection("debts")

    private fun settingsDoc(uid: String) =
        db.collection("users").document(uid).collection("settings").document(PREFERENCES_DOC_ID)

    private fun categoriesCol(uid: String) =
        db.collection("users").document(uid).collection("categories")

    private fun recurringCol(uid: String) =
        db.collection("users").document(uid).collection("recurring")

    private fun openingHoldingsCol(uid: String) =
        db.collection("users").document(uid).collection("openingHoldings")

    fun observeTransactions(
        userId: String,
        pageLimit: Int = DEFAULT_TRANSACTION_PAGE_SIZE,
    ): Flow<PagedTransactions> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val safeLimit = pageLimit.coerceAtLeast(1)
        if (isLocalMode(userId)) {
            emitAll(
                localDao.observeTransactionsPaged(safeLimit + 1).map { list ->
                    val hasMore = list.size > safeLimit
                    PagedTransactions(
                        records = list.take(safeLimit).map { it.toTransactionRecord() },
                        hasPendingWrites = false,
                        hasMore = hasMore,
                    )
                }
            )
            return@flow
        }

        val path = "users/$userId/transactions"
        emitAll(
            transactionsCol(userId)
                .orderBy("transactionDate", Query.Direction.DESCENDING)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit((safeLimit + 1).toLong())
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val hasPendingWrites = snapshot.metadata.hasPendingWrites()
                    val records = snapshot.toObjects(
                        TransactionRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    val hasMore = records.size > safeLimit
                    PagedTransactions(
                        records = records.take(safeLimit),
                        hasPendingWrites = hasPendingWrites,
                        hasMore = hasMore,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAccounts(userId: String): Flow<List<AccountRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        if (isLocalMode(userId)) {
            emitAll(
                localDao.observeAccounts().map { list ->
                    list.map { it.toAccountRecord() }
                }
            )
            return@flow
        }

        val path = "users/$userId/accounts"
        emitAll(
            accountsCol(userId)
                .orderBy("group", Query.Direction.ASCENDING)
                .orderBy("name", Query.Direction.ASCENDING)
                .limit(MAX_AUX_COLLECTION_LIMIT.toLong())
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AccountRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeOpeningHoldings(userId: String): Flow<List<BistOpeningHolding>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        if (isLocalMode(userId)) {
            emitAll(
                localDao.observeOpeningHoldings().map { list ->
                    list.map { it.toBistOpeningHolding() }
                }
            )
            return@flow
        }

        val path = "users/$userId/openingHoldings"
        emitAll(
            openingHoldingsCol(userId)
                .limit(MAX_AUX_COLLECTION_LIMIT.toLong())
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BistOpeningHolding::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.ticker.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDebts(userId: String): Flow<List<DebtRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        if (isLocalMode(userId)) {
            emitAll(
                localDao.observeDebts().map { list ->
                    list.map { it.toDebtRecord() }
                }
            )
            return@flow
        }

        val path = "users/$userId/debts"
        emitAll(
            debtsCol(userId)
                .orderBy("isSettled", Query.Direction.ASCENDING)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(MAX_AUX_COLLECTION_LIMIT.toLong())
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DebtRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(userId: String): Flow<UserSettings> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        if (isLocalMode(userId)) {
            emitAll(
                localDao.observeSettings().map { local ->
                    local?.toUserSettings() ?: UserSettings(userId = LOCAL_USER_ID)
                }
            )
            return@flow
        }

        val path = "users/$userId/settings/$PREFERENCES_DOC_ID"
        emitAll(
            settingsDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: UserSettings(userId = userId)
                    } else {
                        UserSettings(userId = userId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCategories(userId: String): Flow<List<CustomCategory>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        if (isLocalMode(userId)) {
            emitAll(
                localDao.observeCategories().map { list ->
                    list.map { it.toCustomCategory() }
                }
            )
            return@flow
        }

        val path = "users/$userId/categories"
        emitAll(
            categoriesCol(userId)
                .orderBy("name", Query.Direction.ASCENDING)
                .limit(MAX_AUX_COLLECTION_LIMIT.toLong())
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomCategory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRecurringRules(userId: String): Flow<List<RecurringRuleRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        if (isLocalMode(userId)) {
            emitAll(
                localDao.observeRecurringRules().map { list ->
                    list.map { it.toRecurringRuleRecord() }
                }
            )
            return@flow
        }

        val path = "users/$userId/recurring"
        emitAll(
            recurringCol(userId)
                .orderBy("isActive", Query.Direction.DESCENDING)
                .orderBy("nextRunAt", Query.Direction.ASCENDING)
                .limit(MAX_AUX_COLLECTION_LIMIT.toLong())
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RecurringRuleRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Migrates any offline/guest Room data created before signing in into the user's Firestore account.
     */
    suspend fun migrateLocalDataToCloud(expectedUserId: String): Result<Int> {
        if (isLocalMode(expectedUserId)) return Result.success(0)
        return try {
            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti." }

            val localTx = localDao.getAllTransactions()
            val localAccounts = localDao.getAllAccounts()
            val localDebts = localDao.getAllDebts()
            val localCats = localDao.getAllCategories()
            val localRecurring = localDao.getAllRecurringRules()
            val localOpeningHoldings = localDao.getAllOpeningHoldings()
            val localSettings = localDao.getSettings()
            val totalCount = localTx.size + localAccounts.size + localDebts.size + localCats.size +
                localRecurring.size + localOpeningHoldings.size + if (localSettings != null) 1 else 0
            if (totalCount == 0) return Result.success(0)

            val writes = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

            localTx.forEach { tx ->
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("type", tx.type)
                    put("amount", tx.amount)
                    put("currency", tx.currency)
                    put("category", tx.category)
                    put("merchant", tx.merchant)
                    put("paymentMethod", tx.paymentMethod)
                    tx.note?.takeIf { it.isNotBlank() }?.let { put("note", it) }
                    tx.deviceLabel?.takeIf { it.isNotBlank() }?.let { put("deviceLabel", it) }
                    tx.stockTicker?.takeIf { it.isNotBlank() }?.let { put("stockTicker", it) }
                    tx.stockQuantity?.takeIf { it >= 0.0 }?.let { put("stockQuantity", it) }
                    tx.stockUnitPrice?.takeIf { it >= 0.0 }?.let { put("stockUnitPrice", it) }
                    tx.commission?.takeIf { it >= 0.0 }?.let { put("commission", it) }
                    tx.accountId?.takeIf { it.isNotBlank() }?.let { put("accountId", it) }
                    tx.accountName?.takeIf { it.isNotBlank() }?.let { put("accountName", it) }
                    tx.toAccountId?.takeIf { it.isNotBlank() }?.let { put("toAccountId", it) }
                    tx.toAccountName?.takeIf { it.isNotBlank() }?.let { put("toAccountName", it) }
                    tx.installmentGroupId?.takeIf { it.isNotBlank() }?.let { put("installmentGroupId", it) }
                    tx.installmentIndex?.takeIf { it in 1..36 }?.let { put("installmentIndex", it) }
                    tx.installmentCount?.takeIf { it in 2..36 }?.let { put("installmentCount", it) }
                    put("transactionDate", Timestamp(Date(tx.transactionDateMillis)))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                writes += transactionsCol(uid).document(tx.id) to payload
            }

            localAccounts.forEach { acc ->
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("name", acc.name)
                    put("group", acc.group)
                    put("initialBalance", acc.initialBalance)
                    put("currency", acc.currency)
                    acc.statementDay?.takeIf { it in 1..31 }?.let { put("statementDay", it) }
                    acc.dueDay?.takeIf { it in 1..31 }?.let { put("dueDay", it) }
                    put("allowNegativeBalance", acc.allowNegativeBalance)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                writes += accountsCol(uid).document(acc.id) to payload
            }

            localDebts.forEach { debt ->
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("personName", debt.personName)
                    put("direction", debt.direction)
                    put("amount", debt.amount)
                    put("currency", debt.currency)
                    debt.note?.takeIf { it.isNotBlank() }?.let { put("note", it) }
                    put("isSettled", debt.isSettled)
                    debt.linkedTransactionId?.takeIf { it.isNotBlank() }?.let { put("linkedTransactionId", it) }
                    debt.dueDateMillis?.let { put("dueDate", Timestamp(Date(it))) }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                writes += debtsCol(uid).document(debt.id) to payload
            }

            localCats.forEach { cat ->
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cat.name,
                    "type" to cat.type,
                    "iconKey" to cat.iconKey,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                writes += categoriesCol(uid).document(cat.id) to payload
            }

            if (localSettings != null) {
                val cloudSettingsSnap = runCatching { settingsDoc(uid).get().await() }.getOrNull()
                if (cloudSettingsSnap == null || !cloudSettingsSnap.exists()) {
                    val decodedBudgets = decodeCategoryBudgets(localSettings.categoryBudgetsJson)
                    val decodedExpOrder = decodeStringList(localSettings.expenseCategoryOrderJson)
                    val decodedIncOrder = decodeStringList(localSettings.incomeCategoryOrderJson)
                    val decodedAccGroupOrder = decodeStringList(localSettings.accountGroupOrderJson)
                    val payload = buildMap<String, Any> {
                        put("userId", uid)
                        put("currency", localSettings.currency)
                        put("reminderEnabled", localSettings.reminderEnabled)
                        put("reminderHour", localSettings.reminderHour)
                        put("reminderMinute", localSettings.reminderMinute)
                        put("monthlyBudget", localSettings.monthlyBudget)
                        if (decodedBudgets.isNotEmpty()) put("categoryBudgets", decodedBudgets)
                        if (decodedExpOrder.isNotEmpty()) put("expenseCategoryOrder", decodedExpOrder)
                        if (decodedIncOrder.isNotEmpty()) put("incomeCategoryOrder", decodedIncOrder)
                        if (decodedAccGroupOrder.isNotEmpty()) put("accountGroupOrder", decodedAccGroupOrder)
                        put("createdAt", FieldValue.serverTimestamp())
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    writes += settingsDoc(uid) to payload
                }
            }

            localRecurring.forEach { rule ->
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("type", rule.type)
                    put("amount", rule.amount)
                    put("currency", rule.currency)
                    put("category", rule.category)
                    put("merchant", rule.merchant)
                    put("paymentMethod", rule.paymentMethod)
                    rule.note?.takeIf { it.isNotBlank() }?.let { put("note", it) }
                    rule.accountId?.takeIf { it.isNotBlank() }?.let { put("accountId", it) }
                    rule.accountName?.takeIf { it.isNotBlank() }?.let { put("accountName", it) }
                    put("period", rule.period)
                    if (rule.period == RecurrencePeriod.CUSTOM.code) {
                        put("customIntervalValue", (rule.customIntervalValue ?: 1).coerceIn(1, 365))
                        put(
                            "customIntervalUnit",
                            rule.customIntervalUnit?.takeIf { it.isNotBlank() } ?: RecurrenceUnit.MONTH.code,
                        )
                    }
                    put("nextRunAt", Timestamp(Date(rule.nextRunAtMillis)))
                    rule.lastGeneratedAtMillis?.let { put("lastGeneratedAt", Timestamp(Date(it))) }
                    put("isActive", rule.isActive)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                writes += recurringCol(uid).document(rule.id) to payload
            }

            localOpeningHoldings.forEach { hold ->
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("ticker", hold.ticker)
                    put("lots", hold.lots)
                    put("avgCostPerLotTry", hold.avgCostPerLotTry)
                    hold.accountId?.takeIf { it.isNotBlank() }?.let { put("accountId", it) }
                    hold.accountName?.takeIf { it.isNotBlank() }?.let { put("accountName", it) }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                writes += openingHoldingsCol(uid).document(hold.id) to payload
            }

            writes.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, payload) -> batch.set(ref, payload) }
                batch.commit().await()
            }

            localDao.clearTransactions()
            localDao.clearAccounts()
            localDao.clearDebts()
            localDao.clearCategories()
            localDao.clearRecurringRules()
            localDao.clearOpeningHoldings()
            localDao.clearSettings()

            Result.success(
                localTx.size + localAccounts.size + localDebts.size +
                    localCats.size + localRecurring.size + localOpeningHoldings.size
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Manual sync trigger: flushes pending offline writes and verifies server connectivity
     * with a single lightweight document check instead of re-reading entire collections.
     */
    suspend fun forceSync(expectedUserId: String): Result<Unit> {
        if (isLocalMode(expectedUserId)) {
            return Result.failure(IllegalStateException("Senkronizasyon için Google hesabı ile giriş yapın."))
        }
        val path = "users/$expectedUserId/settings/$PREFERENCES_DOC_ID"
        return try {
            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti." }
            withTimeout(12_000L) {
                db.waitForPendingWrites().await()
                settingsDoc(uid).get(Source.SERVER).await()
            }
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Sunucuya ulaşılamadı. Çevrimdışı veriler kullanılıyor.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically creates a transaction along with any linked debt record and/or recurring rule
     * in a single Firestore WriteBatch (or Room @Transaction in local mode).
     */
    suspend fun saveTransactionWithRelated(
        expectedUserId: String,
        type: TransactionType,
        amount: Double,
        currency: CurrencyOption,
        category: String,
        merchant: String,
        paymentMethod: String,
        note: String?,
        deviceLabel: String,
        transactionDate: Timestamp,
        stockTicker: String? = null,
        stockQuantity: Double? = null,
        stockUnitPrice: Double? = null,
        commission: Double? = null,
        accountId: String? = null,
        accountName: String? = null,
        toAccountId: String? = null,
        toAccountName: String? = null,
        debtDirection: DebtDirection? = null,
        debtDueDate: Timestamp? = null,
        recurrencePeriod: RecurrencePeriod = RecurrencePeriod.NONE,
        customIntervalValue: Int? = null,
        customIntervalUnit: RecurrenceUnit? = null,
        installmentCount: Int? = null,
        settlementDate: Timestamp? = null,
    ): Result<String> {
        var docPath = "users/$expectedUserId/transactions"
        return try {
            val trimmedCategory = category.trim()
            val trimmedMerchant = merchant.trim()
            val trimmedMethod = paymentMethod.trim()
            val trimmedNote = note?.trim()?.take(MAX_NOTE_LEN)?.takeIf { it.isNotEmpty() }
            val trimmedDevice = deviceLabel.trim().take(40).ifEmpty { "Telefon" }
            val trimmedTicker = stockTicker?.trim()?.uppercase()?.take(15)?.takeIf { it.isNotEmpty() }
            val trimmedAccountId = accountId?.trim()?.take(128)?.takeIf { it.isNotEmpty() }
            val trimmedAccountName = accountName?.trim()?.take(50)?.takeIf { it.isNotEmpty() }
            val trimmedToAccountId = toAccountId?.trim()?.take(128)?.takeIf { it.isNotEmpty() }
            val trimmedToAccountName = toAccountName?.trim()?.take(50)?.takeIf { it.isNotEmpty() }

            require(amount > 0.0 && amount <= MAX_AMOUNT) { "Geçersiz tutar." }
            require(trimmedCategory.length in 1..50) { "Kategori 1-50 karakter olmalıdır." }
            require(trimmedMerchant.length in 1..100) { "Yer/kaynak 1-100 karakter olmalıdır." }
            require(trimmedMethod.length in 1..40) { "Ödeme yöntemi 1-40 karakter olmalıdır." }

            val createDebt = trimmedCategory.equals(CATEGORY_DEBT, ignoreCase = true) && type != TransactionType.TRANSFER
            val resolvedDebtDirection = if (createDebt) {
                debtDirection ?: if (type == TransactionType.EXPENSE) DebtDirection.OWED_TO_ME else DebtDirection.MY_DEBT
            } else null
            val resolvedPerson = trimmedMerchant.take(80).ifEmpty { "Kişi" }
            val debtNote = trimmedNote?.take(300)

            val createRecurring = recurrencePeriod != RecurrencePeriod.NONE && type != TransactionType.TRANSFER
            val resolvedCustomValue = if (createRecurring && recurrencePeriod == RecurrencePeriod.CUSTOM) {
                (customIntervalValue ?: 1).coerceIn(1, 365)
            } else null
            val resolvedCustomUnit = if (createRecurring && recurrencePeriod == RecurrencePeriod.CUSTOM) {
                customIntervalUnit ?: RecurrenceUnit.MONTH
            } else null
            val firstOccMillis = transactionDate.toDate().time
            val nextRunMillis = if (createRecurring) {
                recurrencePeriod.nextOccurrenceMillis(
                    fromMillis = firstOccMillis,
                    customValue = resolvedCustomValue ?: 1,
                    customUnit = resolvedCustomUnit ?: RecurrenceUnit.MONTH,
                )
            } else 0L

            val effectiveInstallments = if (type == TransactionType.EXPENSE && installmentCount != null && installmentCount in 2..36) {
                installmentCount
            } else {
                1
            }
            val splitAmounts = InstallmentHelper.splitAmounts(amount, effectiveInstallments)
            val installmentGroupId = if (effectiveInstallments > 1) UUID.randomUUID().toString() else null

            if (isLocalMode(expectedUserId)) {
                val now = System.currentTimeMillis()
                val firstTxId = UUID.randomUUID().toString()
                val txEntities = splitAmounts.mapIndexed { idx, partAmount ->
                    val txId = if (idx == 0) firstTxId else UUID.randomUUID().toString()
                    val occMillis = InstallmentHelper.installmentDateMillis(firstOccMillis, idx)
                    LocalTransactionEntity(
                        id = txId,
                        type = type.name,
                        amount = partAmount,
                        currency = currency.code,
                        category = trimmedCategory,
                        merchant = trimmedMerchant,
                        paymentMethod = trimmedMethod,
                        note = trimmedNote,
                        deviceLabel = trimmedDevice,
                        stockTicker = trimmedTicker,
                        stockQuantity = stockQuantity?.takeIf { it >= 0.0 },
                        stockUnitPrice = stockUnitPrice?.takeIf { it >= 0.0 },
                        commission = if (idx == 0) commission?.takeIf { it >= 0.0 } else null,
                        accountId = trimmedAccountId,
                        accountName = trimmedAccountName,
                        toAccountId = trimmedToAccountId,
                        toAccountName = trimmedToAccountName,
                        installmentGroupId = installmentGroupId,
                        installmentIndex = if (effectiveInstallments > 1) idx + 1 else null,
                        installmentCount = if (effectiveInstallments > 1) effectiveInstallments else null,
                        settlementDateMillis = if (idx == 0) settlementDate?.toDate()?.time else null,
                        transactionDateMillis = occMillis,
                        createdAtMillis = now + idx,
                        updatedAtMillis = now + idx,
                    )
                }
                val localTxId = firstTxId
                val debtEntity = resolvedDebtDirection?.let { dir ->
                    LocalDebtEntity(
                        id = UUID.randomUUID().toString(),
                        personName = resolvedPerson,
                        direction = dir.name,
                        amount = amount,
                        currency = currency.code,
                        note = debtNote,
                        isSettled = false,
                        linkedTransactionId = localTxId,
                        dueDateMillis = debtDueDate?.toDate()?.time,
                        createdAtMillis = now,
                        updatedAtMillis = now,
                    )
                }
                val recurringEntity = if (createRecurring) {
                    LocalRecurringEntity(
                        id = UUID.randomUUID().toString(),
                        type = type.name,
                        amount = amount,
                        currency = currency.code,
                        category = trimmedCategory,
                        merchant = trimmedMerchant,
                        paymentMethod = trimmedMethod,
                        note = trimmedNote,
                        accountId = trimmedAccountId,
                        accountName = trimmedAccountName,
                        period = recurrencePeriod.code,
                        customIntervalValue = resolvedCustomValue,
                        customIntervalUnit = resolvedCustomUnit?.code,
                        nextRunAtMillis = nextRunMillis,
                        lastGeneratedAtMillis = firstOccMillis,
                        isActive = true,
                        createdAtMillis = now,
                        updatedAtMillis = now,
                    )
                } else null

                localDao.upsertTransactionWithRelated(txEntities, debtEntity, recurringEntity)
                return Result.success(localTxId)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }

            val txRef = transactionsCol(uid).document()
            docPath = txRef.path

            val batch = db.batch()
            splitAmounts.forEachIndexed { idx, partAmount ->
                val targetRef = if (idx == 0) txRef else transactionsCol(uid).document()
                val occTimestamp = if (idx == 0) {
                    transactionDate
                } else {
                    Timestamp(Date(InstallmentHelper.installmentDateMillis(firstOccMillis, idx)))
                }
                val txPayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("type", type.name)
                    put("amount", partAmount)
                    put("currency", currency.code)
                    put("category", trimmedCategory)
                    put("merchant", trimmedMerchant)
                    put("paymentMethod", trimmedMethod)
                    trimmedNote?.let { put("note", it) }
                    put("deviceLabel", trimmedDevice)
                    trimmedTicker?.let { put("stockTicker", it) }
                    stockQuantity?.takeIf { it >= 0.0 }?.let { put("stockQuantity", it) }
                    stockUnitPrice?.takeIf { it >= 0.0 }?.let { put("stockUnitPrice", it) }
                    if (idx == 0) commission?.takeIf { it >= 0.0 }?.let { put("commission", it) }
                    trimmedAccountId?.let { put("accountId", it) }
                    trimmedAccountName?.let { put("accountName", it) }
                    trimmedToAccountId?.let { put("toAccountId", it) }
                    trimmedToAccountName?.let { put("toAccountName", it) }
                    if (effectiveInstallments > 1 && installmentGroupId != null) {
                        put("installmentGroupId", installmentGroupId)
                        put("installmentIndex", idx + 1)
                        put("installmentCount", effectiveInstallments)
                    }
                    if (idx == 0) settlementDate?.let { put("settlementDate", it) }
                    put("transactionDate", occTimestamp)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(targetRef, txPayload)
            }

            if (resolvedDebtDirection != null) {
                val debtRef = debtsCol(uid).document()
                val debtPayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("personName", resolvedPerson)
                    put("direction", resolvedDebtDirection.name)
                    put("amount", amount)
                    put("currency", currency.code)
                    debtNote?.let { put("note", it) }
                    put("isSettled", false)
                    put("linkedTransactionId", txRef.id)
                    debtDueDate?.let { put("dueDate", it) }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(debtRef, debtPayload)
            }

            if (createRecurring) {
                val recRef = recurringCol(uid).document()
                val recPayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("type", type.name)
                    put("amount", amount)
                    put("currency", currency.code)
                    put("category", trimmedCategory)
                    put("merchant", trimmedMerchant)
                    put("paymentMethod", trimmedMethod)
                    trimmedNote?.let { put("note", it) }
                    trimmedAccountId?.let { put("accountId", it) }
                    trimmedAccountName?.let { put("accountName", it) }
                    put("period", recurrencePeriod.code)
                    resolvedCustomValue?.let { put("customIntervalValue", it) }
                    resolvedCustomUnit?.let { put("customIntervalUnit", it.code) }
                    put("nextRunAt", Timestamp(Date(nextRunMillis)))
                    put("lastGeneratedAt", Timestamp(Date(firstOccMillis)))
                    put("isActive", true)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(recRef, recPayload)
            }

            batch.commit().await()
            Result.success(txRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.WRITE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun addTransaction(
        expectedUserId: String,
        type: TransactionType,
        amount: Double,
        currency: CurrencyOption,
        category: String,
        merchant: String,
        paymentMethod: String,
        note: String?,
        deviceLabel: String,
        transactionDate: Timestamp,
        stockTicker: String? = null,
        stockQuantity: Double? = null,
        stockUnitPrice: Double? = null,
        commission: Double? = null,
        accountId: String? = null,
        accountName: String? = null,
        toAccountId: String? = null,
        toAccountName: String? = null,
    ): Result<String> = saveTransactionWithRelated(
        expectedUserId = expectedUserId,
        type = type,
        amount = amount,
        currency = currency,
        category = category,
        merchant = merchant,
        paymentMethod = paymentMethod,
        note = note,
        deviceLabel = deviceLabel,
        transactionDate = transactionDate,
        stockTicker = stockTicker,
        stockQuantity = stockQuantity,
        stockUnitPrice = stockUnitPrice,
        commission = commission,
        accountId = accountId,
        accountName = accountName,
        toAccountId = toAccountId,
        toAccountName = toAccountName,
    )

    suspend fun updateTransaction(
        expectedUserId: String,
        transactionId: String,
        type: TransactionType,
        amount: Double,
        currency: CurrencyOption,
        category: String,
        merchant: String,
        paymentMethod: String,
        note: String?,
        deviceLabel: String,
        transactionDate: Timestamp,
        stockTicker: String? = null,
        stockQuantity: Double? = null,
        stockUnitPrice: Double? = null,
        commission: Double? = null,
        accountId: String? = null,
        accountName: String? = null,
        toAccountId: String? = null,
        toAccountName: String? = null,
        settlementDate: Timestamp? = null,
    ): Result<Unit> {
        var docPath = "users/$expectedUserId/transactions/$transactionId"
        return try {
            require(transactionId.isNotBlank()) { "Kayıt kimliği boş olamaz." }
            val trimmedCategory = category.trim()
            val trimmedMerchant = merchant.trim()
            val trimmedMethod = paymentMethod.trim()
            val trimmedNote = note?.trim()?.take(MAX_NOTE_LEN) ?: ""
            val trimmedDevice = deviceLabel.trim().take(40).ifEmpty { "Telefon" }
            val trimmedTicker = stockTicker?.trim()?.uppercase()?.take(15) ?: ""
            val trimmedAccountId = accountId?.trim()?.take(128) ?: ""
            val trimmedAccountName = accountName?.trim()?.take(50) ?: ""
            val trimmedToAccountId = toAccountId?.trim()?.take(128) ?: ""
            val trimmedToAccountName = toAccountName?.trim()?.take(50) ?: ""

            require(amount > 0.0 && amount <= MAX_AMOUNT) { "Geçersiz tutar." }
            require(trimmedCategory.length in 1..50) { "Kategori 1-50 karakter olmalıdır." }
            require(trimmedMerchant.length in 1..100) { "Yer/kaynak 1-100 karakter olmalıdır." }
            require(trimmedMethod.length in 1..40) { "Ödeme yöntemi 1-40 karakter olmalıdır." }

            if (isLocalMode(expectedUserId)) {
                val now = System.currentTimeMillis()
                localDao.upsertTransaction(
                    LocalTransactionEntity(
                        id = transactionId,
                        type = type.name,
                        amount = amount,
                        currency = currency.code,
                        category = trimmedCategory,
                        merchant = trimmedMerchant,
                        paymentMethod = trimmedMethod,
                        note = trimmedNote.takeIf { it.isNotEmpty() },
                        deviceLabel = trimmedDevice,
                        stockTicker = trimmedTicker.takeIf { it.isNotEmpty() },
                        stockQuantity = stockQuantity?.coerceAtLeast(0.0),
                        stockUnitPrice = stockUnitPrice?.coerceAtLeast(0.0),
                        commission = commission?.coerceAtLeast(0.0),
                        accountId = trimmedAccountId.takeIf { it.isNotEmpty() },
                        accountName = trimmedAccountName.takeIf { it.isNotEmpty() },
                        toAccountId = trimmedToAccountId.takeIf { it.isNotEmpty() },
                        toAccountName = trimmedToAccountName.takeIf { it.isNotEmpty() },
                        settlementDateMillis = settlementDate?.toDate()?.time,
                        transactionDateMillis = transactionDate.toDate().time,
                        createdAtMillis = now,
                        updatedAtMillis = now,
                    )
                )
                return Result.success(Unit)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }

            val docRef = transactionsCol(uid).document(transactionId)
            docPath = docRef.path

            val payload = buildMap<String, Any> {
                put("type", type.name)
                put("amount", amount)
                put("currency", currency.code)
                put("category", trimmedCategory)
                put("merchant", trimmedMerchant)
                put("paymentMethod", trimmedMethod)
                put("note", trimmedNote)
                put("deviceLabel", trimmedDevice)
                put("stockTicker", trimmedTicker)
                put("stockQuantity", stockQuantity?.coerceAtLeast(0.0) ?: 0.0)
                put("stockUnitPrice", stockUnitPrice?.coerceAtLeast(0.0) ?: 0.0)
                put("commission", commission?.coerceAtLeast(0.0) ?: 0.0)
                put("accountId", trimmedAccountId)
                put("accountName", trimmedAccountName)
                put("toAccountId", trimmedToAccountId)
                put("toAccountName", trimmedToAccountName)
                settlementDate?.let { put("settlementDate", it) }
                put("transactionDate", transactionDate)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun batchImportTransactions(
        expectedUserId: String,
        rows: List<CsvImportRow>,
        existingAccounts: List<AccountRecord>,
    ): Result<Int> {
        if (rows.isEmpty()) return Result.success(0)
        val path = "users/$expectedUserId/transactions"
        return try {
            val accountByName = existingAccounts.associateBy { it.name.trim().lowercase() }
            if (isLocalMode(expectedUserId)) {
                val now = System.currentTimeMillis()
                val entities = rows.map { row ->
                    val acc = row.accountName?.let { accountByName[it.lowercase()] }
                    val toAcc = row.toAccountName?.let { accountByName[it.lowercase()] }
                    LocalTransactionEntity(
                        id = UUID.randomUUID().toString(),
                        type = row.type.name,
                        amount = row.amount.coerceAtMost(MAX_AMOUNT),
                        currency = row.currency.code,
                        category = row.category.take(50),
                        merchant = row.merchant.take(100),
                        paymentMethod = row.paymentMethod.take(40),
                        note = row.note?.take(MAX_NOTE_LEN),
                        deviceLabel = row.deviceLabel.take(40),
                        stockTicker = null,
                        stockQuantity = null,
                        stockUnitPrice = null,
                        commission = row.commission,
                        accountId = acc?.id,
                        accountName = row.accountName ?: acc?.name,
                        toAccountId = toAcc?.id,
                        toAccountName = row.toAccountName ?: toAcc?.name,
                        transactionDateMillis = row.date.toDate().time,
                        createdAtMillis = now,
                        updatedAtMillis = now,
                    )
                }
                localDao.upsertTransactions(entities)
                return Result.success(entities.size)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }

            val writes = rows.map { row ->
                val acc = row.accountName?.let { accountByName[it.lowercase()] }
                val toAcc = row.toAccountName?.let { accountByName[it.lowercase()] }
                val ref = transactionsCol(uid).document()
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("type", row.type.name)
                    put("amount", row.amount.coerceAtMost(MAX_AMOUNT))
                    put("currency", row.currency.code)
                    put("category", row.category.take(50))
                    put("merchant", row.merchant.take(100))
                    put("paymentMethod", row.paymentMethod.take(40))
                    row.note?.take(MAX_NOTE_LEN)?.let { put("note", it) }
                    put("deviceLabel", row.deviceLabel.take(40))
                    row.commission?.takeIf { it > 0.0 }?.let { put("commission", it) }
                    acc?.id?.let { put("accountId", it) }
                    (row.accountName ?: acc?.name)?.let { put("accountName", it.take(50)) }
                    toAcc?.id?.let { put("toAccountId", it) }
                    (row.toAccountName ?: toAcc?.name)?.let { put("toAccountName", it.take(50)) }
                    put("transactionDate", row.date)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref to payload
            }

            writes.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, payload) -> batch.set(ref, payload) }
                batch.commit().await()
            }
            Result.success(rows.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.WRITE, path)
            }
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(expectedUserId: String, transactionId: String): Result<Unit> {
        var docPath = "users/$expectedUserId/transactions/$transactionId"
        return try {
            require(transactionId.isNotBlank()) { "Kayıt kimliği boş olamaz." }
            if (isLocalMode(expectedUserId)) {
                localDao.deleteTransaction(transactionId)
                return Result.success(Unit)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val docRef = transactionsCol(uid).document(transactionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.DELETE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun addAccount(
        expectedUserId: String,
        name: String,
        group: AccountGroup,
        initialBalance: Double,
        currency: CurrencyOption,
        statementDay: Int? = null,
        dueDay: Int? = null,
        allowNegativeBalance: Boolean = false,
    ): Result<String> {
        var docPath = "users/$expectedUserId/accounts"
        return try {
            val trimmedName = name.trim().take(50)
            require(trimmedName.isNotEmpty()) { "Hesap adı boş olamaz." }
            require(initialBalance in -MAX_AMOUNT..MAX_AMOUNT) { "Geçersiz başlangıç bakiyesi." }
            val validStatementDay = if (group == AccountGroup.CREDIT_CARD) statementDay?.coerceIn(1, 31) else null
            val validDueDay = if (group == AccountGroup.CREDIT_CARD) dueDay?.coerceIn(1, 31) else null

            if (isLocalMode(expectedUserId)) {
                val now = System.currentTimeMillis()
                val localId = UUID.randomUUID().toString()
                localDao.upsertAccount(
                    LocalAccountEntity(
                        id = localId,
                        name = trimmedName,
                        group = group.name,
                        initialBalance = initialBalance,
                        currency = currency.code,
                        statementDay = validStatementDay,
                        dueDay = validDueDay,
                        allowNegativeBalance = allowNegativeBalance,
                        createdAtMillis = now,
                        updatedAtMillis = now,
                    )
                )
                return Result.success(localId)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val docRef = accountsCol(uid).document()
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("name", trimmedName)
                put("group", group.name)
                put("initialBalance", initialBalance)
                put("currency", currency.code)
                validStatementDay?.let { put("statementDay", it) }
                validDueDay?.let { put("dueDay", it) }
                put("allowNegativeBalance", allowNegativeBalance)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.CREATE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun updateAccount(
        expectedUserId: String,
        accountId: String,
        name: String,
        group: AccountGroup,
        initialBalance: Double,
        currency: CurrencyOption,
        statementDay: Int? = null,
        dueDay: Int? = null,
        allowNegativeBalance: Boolean = false,
    ): Result<Unit> {
        var docPath = "users/$expectedUserId/accounts/$accountId"
        return try {
            require(accountId.isNotBlank()) { "Hesap kimliği boş olamaz." }
            val trimmedName = name.trim().take(50)
            require(trimmedName.isNotEmpty()) { "Hesap adı boş olamaz." }
            require(initialBalance in -MAX_AMOUNT..MAX_AMOUNT) { "Geçersiz bakiye." }
            val validStatementDay = if (group == AccountGroup.CREDIT_CARD) statementDay?.coerceIn(1, 31) else null
            val validDueDay = if (group == AccountGroup.CREDIT_CARD) dueDay?.coerceIn(1, 31) else null

            if (isLocalMode(expectedUserId)) {
                val existing = localDao.getAllAccounts().firstOrNull { it.id == accountId }
                val now = System.currentTimeMillis()
                localDao.upsertAccount(
                    LocalAccountEntity(
                        id = accountId,
                        name = trimmedName,
                        group = group.name,
                        initialBalance = initialBalance,
                        currency = currency.code,
                        statementDay = validStatementDay,
                        dueDay = validDueDay,
                        allowNegativeBalance = allowNegativeBalance,
                        createdAtMillis = existing?.createdAtMillis ?: now,
                        updatedAtMillis = now,
                    )
                )
                return Result.success(Unit)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val docRef = accountsCol(uid).document(accountId)
            docPath = docRef.path
            val updatePayload = buildMap<String, Any> {
                put("name", trimmedName)
                put("group", group.name)
                put("initialBalance", initialBalance)
                put("currency", currency.code)
                put("statementDay", validStatementDay ?: FieldValue.delete())
                put("dueDay", validDueDay ?: FieldValue.delete())
                put("allowNegativeBalance", allowNegativeBalance)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updatePayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun upsertOpeningHolding(
        expectedUserId: String,
        holdingId: String?,
        ticker: String,
        lots: Double,
        avgCostPerLotTry: Double,
        accountId: String? = null,
        accountName: String? = null,
    ): Result<String> {
        val cleanTicker = ticker.trim().uppercase().removePrefix("BIST:").removeSuffix(".IS").take(15)
        var docPath = "users/$expectedUserId/openingHoldings"
        return try {
            require(cleanTicker.isNotEmpty()) { "Hisse kodu boş olamaz." }
            require(lots > 0.0 && lots <= 10_000_000.0) { "Lot adedi 0’dan büyük olmalıdır." }
            require(avgCostPerLotTry >= 0.0 && avgCostPerLotTry <= 10_000_000.0) { "Geçersiz maliyet." }
            val trimmedAccId = accountId?.trim()?.take(128)?.takeIf { it.isNotEmpty() }
            val trimmedAccName = accountName?.trim()?.take(50)?.takeIf { it.isNotEmpty() }
            val resolvedId = holdingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()

            if (isLocalMode(expectedUserId)) {
                val now = System.currentTimeMillis()
                val existing = localDao.getAllOpeningHoldings().firstOrNull { it.id == resolvedId }
                localDao.upsertOpeningHolding(
                    LocalOpeningHoldingEntity(
                        id = resolvedId,
                        ticker = cleanTicker,
                        lots = lots,
                        avgCostPerLotTry = avgCostPerLotTry,
                        accountId = trimmedAccId,
                        accountName = trimmedAccName,
                        createdAtMillis = existing?.createdAtMillis ?: now,
                        updatedAtMillis = now,
                    )
                )
                return Result.success(resolvedId)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val docRef = openingHoldingsCol(uid).document(resolvedId)
            docPath = docRef.path
            if (holdingId.isNullOrBlank()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("ticker", cleanTicker)
                    put("lots", lots)
                    put("avgCostPerLotTry", avgCostPerLotTry)
                    trimmedAccId?.let { put("accountId", it) }
                    trimmedAccName?.let { put("accountName", it) }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("ticker", cleanTicker)
                    put("lots", lots)
                    put("avgCostPerLotTry", avgCostPerLotTry)
                    put("accountId", trimmedAccId ?: FieldValue.delete())
                    put("accountName", trimmedAccName ?: FieldValue.delete())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(payload).await()
            }
            Result.success(resolvedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.WRITE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun deleteOpeningHolding(expectedUserId: String, holdingId: String): Result<Unit> {
        var docPath = "users/$expectedUserId/openingHoldings/$holdingId"
        return try {
            require(holdingId.isNotBlank()) { "Kayıt kimliği boş olamaz." }
            if (isLocalMode(expectedUserId)) {
                localDao.deleteOpeningHolding(holdingId)
                return Result.success(Unit)
            }
            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val docRef = openingHoldingsCol(uid).document(holdingId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.DELETE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(expectedUserId: String, accountId: String): Result<Unit> {
        var docPath = "users/$expectedUserId/accounts/$accountId"
        return try {
            require(accountId.isNotBlank()) { "Hesap kimliği boş olamaz." }
            if (isLocalMode(expectedUserId)) {
                localDao.deleteAccount(accountId)
                return Result.success(Unit)
            }
            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val docRef = accountsCol(uid).document(accountId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.DELETE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun addDebt(
        expectedUserId: String,
        personName: String,
        direction: DebtDirection,
        amount: Double,
        currency: CurrencyOption,
        note: String? = null,
        linkedTransactionId: String? = null,
        dueDate: Timestamp? = null,
    ): Result<String> {
        var docPath = "users/$expectedUserId/debts"
        return try {
            val trimmedPerson = personName.trim().take(80)
            val trimmedNote = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
            val trimmedLinkedTx = linkedTransactionId?.trim()?.take(128)?.takeIf { it.isNotEmpty() }
            require(trimmedPerson.isNotEmpty()) { "Kişi veya kurum adı boş olamaz." }
            require(amount > 0.0 && amount <= MAX_AMOUNT) { "Geçersiz borç tutarı." }

            if (isLocalMode(expectedUserId)) {
                val now = System.currentTimeMillis()
                val localId = UUID.randomUUID().toString()
                localDao.upsertDebt(
                    LocalDebtEntity(
                        id = localId,
                        personName = trimmedPerson,
                        direction = direction.name,
                        amount = amount,
                        currency = currency.code,
                        note = trimmedNote,
                        isSettled = false,
                        linkedTransactionId = trimmedLinkedTx,
                        dueDateMillis = dueDate?.toDate()?.time,
                        createdAtMillis = now,
                        updatedAtMillis = now,
                    )
                )
                return Result.success(localId)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val docRef = debtsCol(uid).document()
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("personName", trimmedPerson)
                put("direction", direction.name)
                put("amount", amount)
                put("currency", currency.code)
                trimmedNote?.let { put("note", it) }
                put("isSettled", false)
                trimmedLinkedTx?.let { put("linkedTransactionId", it) }
                dueDate?.let { put("dueDate", it) }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.CREATE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun updateDebt(
        expectedUserId: String,
        debtId: String,
        personName: String,
        direction: DebtDirection,
        amount: Double,
        currency: CurrencyOption,
        note: String? = null,
        dueDate: Timestamp? = null,
    ): Result<Unit> {
        var docPath = "users/$expectedUserId/debts/$debtId"
        return try {
            require(debtId.isNotBlank()) { "Borç kimliği boş olamaz." }
            val trimmedPerson = personName.trim().take(80)
            val trimmedNote = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
            require(trimmedPerson.isNotEmpty()) { "Kişi veya kurum adı boş olamaz." }
            require(amount > 0.0 && amount <= MAX_AMOUNT) { "Geçersiz borç tutarı." }

            if (isLocalMode(expectedUserId)) {
                val existing = localDao.getAllDebts().firstOrNull { it.id == debtId }
                    ?: return Result.failure(IllegalArgumentException("Borç kaydı bulunamadı."))
                localDao.upsertDebt(
                    existing.copy(
                        personName = trimmedPerson,
                        direction = direction.name,
                        amount = amount,
                        currency = currency.code,
                        note = trimmedNote,
                        dueDateMillis = dueDate?.toDate()?.time,
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                )
                return Result.success(Unit)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val docRef = debtsCol(uid).document(debtId)
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("personName", trimmedPerson)
                put("direction", direction.name)
                put("amount", amount)
                put("currency", currency.code)
                put("note", trimmedNote ?: FieldValue.delete())
                put("dueDate", dueDate ?: FieldValue.delete())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun setDebtSettled(
        expectedUserId: String,
        debtId: String,
        settled: Boolean,
    ): Result<Unit> {
        var docPath = "users/$expectedUserId/debts/$debtId"
        return try {
            require(debtId.isNotBlank()) { "Borç kimliği boş olamaz." }
            if (isLocalMode(expectedUserId)) {
                val existing = localDao.getAllDebts().firstOrNull { it.id == debtId }
                    ?: return Result.failure(IllegalArgumentException("Borç kaydı bulunamadı."))
                localDao.upsertDebt(
                    existing.copy(
                        isSettled = settled,
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                )
                return Result.success(Unit)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val docRef = debtsCol(uid).document(debtId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "isSettled" to settled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun deleteDebt(expectedUserId: String, debtId: String): Result<Unit> {
        var docPath = "users/$expectedUserId/debts/$debtId"
        return try {
            require(debtId.isNotBlank()) { "Borç kimliği boş olamaz." }
            if (isLocalMode(expectedUserId)) {
                localDao.deleteDebt(debtId)
                return Result.success(Unit)
            }
            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val docRef = debtsCol(uid).document(debtId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.DELETE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun saveSettings(
        expectedUserId: String,
        currency: CurrencyOption,
        reminderEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int,
        monthlyBudget: Double,
        categoryBudgets: Map<String, Double> = emptyMap(),
        expenseCategoryOrder: List<String> = emptyList(),
        incomeCategoryOrder: List<String> = emptyList(),
        accountGroupOrder: List<String> = emptyList(),
        hasExistingDocument: Boolean? = null,
    ): Result<Unit> {
        val docPath = "users/$expectedUserId/settings/$PREFERENCES_DOC_ID"
        return try {
            val clampedHour = reminderHour.coerceIn(0, 23)
            val clampedMinute = reminderMinute.coerceIn(0, 59)
            val clampedBudget = monthlyBudget.coerceIn(0.0, MAX_AMOUNT)
            val sanitizedCategoryBudgets = categoryBudgets.entries
                .filter { it.key.isNotBlank() && it.value > 0.0 && it.value.isFinite() }
                .take(30)
                .associate { it.key.trim().take(50) to it.value.coerceAtMost(MAX_AMOUNT) }
            val sanitizedExpOrder = expenseCategoryOrder.map { it.trim().take(50) }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(60)
            val sanitizedIncOrder = incomeCategoryOrder.map { it.trim().take(50) }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(60)
            val sanitizedAccGroupOrder = accountGroupOrder.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct().take(10)

            if (isLocalMode(expectedUserId)) {
                localDao.upsertSettings(
                    LocalSettingsEntity(
                        id = PREFERENCES_DOC_ID,
                        currency = currency.code,
                        reminderEnabled = reminderEnabled,
                        reminderHour = clampedHour,
                        reminderMinute = clampedMinute,
                        monthlyBudget = clampedBudget,
                        categoryBudgetsJson = encodeCategoryBudgets(sanitizedCategoryBudgets),
                        expenseCategoryOrderJson = encodeStringList(sanitizedExpOrder),
                        incomeCategoryOrderJson = encodeStringList(sanitizedIncOrder),
                        accountGroupOrderJson = encodeStringList(sanitizedAccGroupOrder),
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                )
                return Result.success(Unit)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }

            val docRef = settingsDoc(uid)
            val createPayload = mapOf(
                "userId" to uid,
                "currency" to currency.code,
                "reminderEnabled" to reminderEnabled,
                "reminderHour" to clampedHour,
                "reminderMinute" to clampedMinute,
                "monthlyBudget" to clampedBudget,
                "categoryBudgets" to sanitizedCategoryBudgets,
                "expenseCategoryOrder" to sanitizedExpOrder,
                "incomeCategoryOrder" to sanitizedIncOrder,
                "accountGroupOrder" to sanitizedAccGroupOrder,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (hasExistingDocument == false) {
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "currency" to currency.code,
                    "reminderEnabled" to reminderEnabled,
                    "reminderHour" to clampedHour,
                    "reminderMinute" to clampedMinute,
                    "monthlyBudget" to clampedBudget,
                    "categoryBudgets" to sanitizedCategoryBudgets,
                    "expenseCategoryOrder" to sanitizedExpOrder,
                    "incomeCategoryOrder" to sanitizedIncOrder,
                    "accountGroupOrder" to sanitizedAccGroupOrder,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                try {
                    docRef.update(updatePayload).await()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(createPayload).await()
                    } else {
                        throw e
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.WRITE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun addCustomCategory(
        expectedUserId: String,
        name: String,
        type: TransactionType,
        iconKey: String,
    ): Result<Unit> {
        var docPath = "users/$expectedUserId/categories"
        return try {
            val trimmedName = name.trim()
            val trimmedIcon = iconKey.trim().take(30).ifEmpty { "category" }
            require(trimmedName.length in 1..40) { "Kategori adı 1-40 karakter olmalıdır." }

            if (isLocalMode(expectedUserId)) {
                localDao.upsertCategory(
                    LocalCategoryEntity(
                        id = UUID.randomUUID().toString(),
                        name = trimmedName,
                        type = type.name,
                        iconKey = trimmedIcon,
                        createdAtMillis = System.currentTimeMillis(),
                    )
                )
                return Result.success(Unit)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }

            val docRef = categoriesCol(uid).document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to trimmedName,
                    "type" to type.name,
                    "iconKey" to trimmedIcon,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.CREATE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun deleteCustomCategory(expectedUserId: String, categoryId: String): Result<Unit> {
        var docPath = "users/$expectedUserId/categories/$categoryId"
        return try {
            require(categoryId.isNotBlank()) { "Kategori kimliği boş olamaz." }
            if (isLocalMode(expectedUserId)) {
                localDao.deleteCategory(categoryId)
                return Result.success(Unit)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val docRef = categoriesCol(uid).document(categoryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.DELETE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun upsertCategory(
        expectedUserId: String,
        categoryId: String,
        name: String,
        type: TransactionType,
        iconKey: String,
    ): Result<Unit> {
        var docPath = "users/$expectedUserId/categories/$categoryId"
        return try {
            val trimmedId = categoryId.trim()
            val trimmedName = name.trim()
            val trimmedIcon = iconKey.trim().take(30).ifEmpty { "category" }
            require(trimmedId.isNotBlank()) { "Kategori kimliği boş olamaz." }
            require(trimmedName.length in 1..40) { "Kategori adı 1-40 karakter olmalıdır." }

            if (isLocalMode(expectedUserId)) {
                localDao.upsertCategory(
                    LocalCategoryEntity(
                        id = trimmedId,
                        name = trimmedName,
                        type = type.name,
                        iconKey = trimmedIcon,
                        createdAtMillis = System.currentTimeMillis(),
                    )
                )
                return Result.success(Unit)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }

            val docRef = categoriesCol(uid).document(trimmedId)
            docPath = docRef.path
            try {
                docRef.update(
                    mapOf(
                        "name" to trimmedName,
                        "type" to type.name,
                        "iconKey" to trimmedIcon,
                    )
                ).await()
            } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
                if (e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND) {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "name" to trimmedName,
                            "type" to type.name,
                            "iconKey" to trimmedIcon,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.WRITE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun setCloudNetworkEnabled(enabled: Boolean) {
        try {
            if (enabled) {
                db.enableNetwork().await()
            } else {
                db.disableNetwork().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort network state toggle
        }
    }

    suspend fun batchAddTransactions(
        expectedUserId: String,
        drafts: List<VoiceDraftTransaction>,
        deviceLabel: String,
    ): Result<Int> {
        if (drafts.isEmpty()) return Result.success(0)
        val path = "users/$expectedUserId/transactions"
        return try {
            val trimmedDevice = deviceLabel.trim().take(40).ifEmpty { "Telefon" }
            if (isLocalMode(expectedUserId)) {
                val now = System.currentTimeMillis()
                val entities = drafts.map { d ->
                    val amount = d.amount.coerceIn(0.01, MAX_AMOUNT)
                    LocalTransactionEntity(
                        id = UUID.randomUUID().toString(),
                        type = d.type.name,
                        amount = amount,
                        currency = d.currency.code,
                        category = d.category.trim().take(50).ifEmpty {
                            if (d.type == TransactionType.INCOME) "Diğer Gelir"
                            else if (d.type == TransactionType.TRANSFER) CATEGORY_TRANSFER
                            else "Diğer Gider"
                        },
                        merchant = d.merchant.trim().take(100).ifEmpty {
                            if (d.type == TransactionType.TRANSFER) "Hesap Transferi" else "Sesli Kayıt"
                        },
                        paymentMethod = d.paymentMethod.trim().take(40).ifEmpty { PaymentMethod.CASH.label },
                        note = d.note?.trim()?.take(MAX_NOTE_LEN)?.takeIf { it.isNotEmpty() },
                        deviceLabel = trimmedDevice,
                        stockTicker = d.stockTicker?.trim()?.uppercase()?.take(15)?.takeIf { it.isNotEmpty() },
                        stockQuantity = d.stockQuantity?.takeIf { it >= 0.0 },
                        stockUnitPrice = d.stockUnitPrice?.takeIf { it >= 0.0 },
                        commission = d.commission?.takeIf { it >= 0.0 },
                        accountId = d.accountId?.trim()?.take(128)?.takeIf { it.isNotEmpty() },
                        accountName = d.accountName?.trim()?.take(50)?.takeIf { it.isNotEmpty() },
                        toAccountId = d.toAccountId?.trim()?.take(128)?.takeIf { it.isNotEmpty() },
                        toAccountName = d.toAccountName?.trim()?.take(50)?.takeIf { it.isNotEmpty() },
                        transactionDateMillis = d.dateTimeMillis,
                        createdAtMillis = now,
                        updatedAtMillis = now,
                    )
                }
                localDao.upsertTransactions(entities)
                return Result.success(entities.size)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }

            val writes = drafts.map { d ->
                val ref = transactionsCol(uid).document()
                val amount = d.amount.coerceIn(0.01, MAX_AMOUNT)
                val cat = d.category.trim().take(50).ifEmpty {
                    if (d.type == TransactionType.INCOME) "Diğer Gelir"
                    else if (d.type == TransactionType.TRANSFER) CATEGORY_TRANSFER
                    else "Diğer Gider"
                }
                val merch = d.merchant.trim().take(100).ifEmpty {
                    if (d.type == TransactionType.TRANSFER) "Hesap Transferi" else "Sesli Kayıt"
                }
                val method = d.paymentMethod.trim().take(40).ifEmpty { PaymentMethod.CASH.label }
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("type", d.type.name)
                    put("amount", amount)
                    put("currency", d.currency.code)
                    put("category", cat)
                    put("merchant", merch)
                    put("paymentMethod", method)
                    d.note?.trim()?.take(MAX_NOTE_LEN)?.takeIf { it.isNotEmpty() }?.let { put("note", it) }
                    put("deviceLabel", trimmedDevice)
                    d.stockTicker?.trim()?.uppercase()?.take(15)?.takeIf { it.isNotEmpty() }?.let { put("stockTicker", it) }
                    d.stockQuantity?.takeIf { it >= 0.0 }?.let { put("stockQuantity", it) }
                    d.stockUnitPrice?.takeIf { it >= 0.0 }?.let { put("stockUnitPrice", it) }
                    d.commission?.takeIf { it >= 0.0 }?.let { put("commission", it) }
                    d.accountId?.trim()?.take(128)?.takeIf { it.isNotEmpty() }?.let { put("accountId", it) }
                    d.accountName?.trim()?.take(50)?.takeIf { it.isNotEmpty() }?.let { put("accountName", it) }
                    d.toAccountId?.trim()?.take(128)?.takeIf { it.isNotEmpty() }?.let { put("toAccountId", it) }
                    d.toAccountName?.trim()?.take(50)?.takeIf { it.isNotEmpty() }?.let { put("toAccountName", it) }
                    put("transactionDate", Timestamp(Date(d.dateTimeMillis)))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref to payload
            }

            writes.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, payload) -> batch.set(ref, payload) }
                batch.commit().await()
            }
            Result.success(drafts.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.WRITE, path)
            }
            Result.failure(e)
        }
    }

    suspend fun addRecurringRule(
        expectedUserId: String,
        type: TransactionType,
        amount: Double,
        currency: CurrencyOption,
        category: String,
        merchant: String,
        paymentMethod: String,
        note: String?,
        accountId: String?,
        accountName: String?,
        period: RecurrencePeriod,
        firstOccurrenceMillis: Long,
        customIntervalValue: Int? = null,
        customIntervalUnit: RecurrenceUnit? = null,
    ): Result<String> {
        var docPath = "users/$expectedUserId/recurring"
        return try {
            require(period != RecurrencePeriod.NONE) { "Geçerli bir tekrarlama periyodu seçin." }
            require(type == TransactionType.EXPENSE || type == TransactionType.INCOME) { "Yalnızca gelir ve gider tekrarlanabilir." }
            val trimmedCategory = category.trim().take(50)
            val trimmedMerchant = merchant.trim().take(100)
            val trimmedMethod = paymentMethod.trim().take(40)
            val trimmedNote = note?.trim()?.take(MAX_NOTE_LEN)?.takeIf { it.isNotEmpty() }
            val trimmedAccountId = accountId?.trim()?.take(128)?.takeIf { it.isNotEmpty() }
            val trimmedAccountName = accountName?.trim()?.take(50)?.takeIf { it.isNotEmpty() }

            require(amount > 0.0 && amount <= MAX_AMOUNT) { "Geçersiz tutar." }
            require(trimmedCategory.isNotEmpty()) { "Kategori boş olamaz." }
            require(trimmedMerchant.isNotEmpty()) { "Yer/kaynak boş olamaz." }
            require(trimmedMethod.isNotEmpty()) { "Ödeme yöntemi boş olamaz." }

            val resolvedCustomValue = if (period == RecurrencePeriod.CUSTOM) {
                (customIntervalValue ?: 1).coerceIn(1, 365)
            } else null
            val resolvedCustomUnit = if (period == RecurrencePeriod.CUSTOM) {
                customIntervalUnit ?: RecurrenceUnit.MONTH
            } else null

            val nextRunMillis = period.nextOccurrenceMillis(
                fromMillis = firstOccurrenceMillis,
                customValue = resolvedCustomValue ?: 1,
                customUnit = resolvedCustomUnit ?: RecurrenceUnit.MONTH,
            )

            if (isLocalMode(expectedUserId)) {
                val now = System.currentTimeMillis()
                val localId = UUID.randomUUID().toString()
                localDao.upsertRecurringRule(
                    LocalRecurringEntity(
                        id = localId,
                        type = type.name,
                        amount = amount,
                        currency = currency.code,
                        category = trimmedCategory,
                        merchant = trimmedMerchant,
                        paymentMethod = trimmedMethod,
                        note = trimmedNote,
                        accountId = trimmedAccountId,
                        accountName = trimmedAccountName,
                        period = period.code,
                        customIntervalValue = resolvedCustomValue,
                        customIntervalUnit = resolvedCustomUnit?.code,
                        nextRunAtMillis = nextRunMillis,
                        lastGeneratedAtMillis = firstOccurrenceMillis,
                        isActive = true,
                        createdAtMillis = now,
                        updatedAtMillis = now,
                    )
                )
                return Result.success(localId)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }

            val docRef = recurringCol(uid).document()
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("type", type.name)
                put("amount", amount)
                put("currency", currency.code)
                put("category", trimmedCategory)
                put("merchant", trimmedMerchant)
                put("paymentMethod", trimmedMethod)
                trimmedNote?.let { put("note", it) }
                trimmedAccountId?.let { put("accountId", it) }
                trimmedAccountName?.let { put("accountName", it) }
                put("period", period.code)
                resolvedCustomValue?.let { put("customIntervalValue", it) }
                resolvedCustomUnit?.let { put("customIntervalUnit", it.code) }
                put("nextRunAt", Timestamp(Date(nextRunMillis)))
                put("lastGeneratedAt", Timestamp(Date(firstOccurrenceMillis)))
                put("isActive", true)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.CREATE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun setRecurringRuleActive(
        expectedUserId: String,
        ruleId: String,
        isActive: Boolean,
    ): Result<Unit> {
        var docPath = "users/$expectedUserId/recurring/$ruleId"
        return try {
            require(ruleId.isNotBlank()) { "Kural kimliği boş olamaz." }
            if (isLocalMode(expectedUserId)) {
                val existing = localDao.getAllRecurringRules().firstOrNull { it.id == ruleId }
                    ?: return Result.failure(IllegalArgumentException("Tekrarlayan işlem bulunamadı."))
                localDao.upsertRecurringRule(
                    existing.copy(
                        isActive = isActive,
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                )
                return Result.success(Unit)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val docRef = recurringCol(uid).document(ruleId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "isActive" to isActive,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun updateRecurringRule(
        expectedUserId: String,
        ruleId: String,
        type: TransactionType,
        amount: Double,
        currency: CurrencyOption,
        category: String,
        merchant: String,
        paymentMethod: String,
        note: String?,
        accountId: String?,
        accountName: String?,
        period: RecurrencePeriod,
        nextRunAtMillis: Long,
        customIntervalValue: Int? = null,
        customIntervalUnit: RecurrenceUnit? = null,
        isActive: Boolean = true,
    ): Result<Unit> {
        var docPath = "users/$expectedUserId/recurring/$ruleId"
        return try {
            require(ruleId.isNotBlank()) { "Kural kimliği boş olamaz." }
            require(period != RecurrencePeriod.NONE) { "Geçerli bir tekrarlama periyodu seçin." }
            require(type == TransactionType.EXPENSE || type == TransactionType.INCOME) { "Yalnızca gelir ve gider tekrarlanabilir." }
            val trimmedCategory = category.trim().take(50)
            val trimmedMerchant = merchant.trim().take(100)
            val trimmedMethod = paymentMethod.trim().take(40)
            val trimmedNote = note?.trim()?.take(MAX_NOTE_LEN)?.takeIf { it.isNotEmpty() }
            val trimmedAccountId = accountId?.trim()?.take(128)?.takeIf { it.isNotEmpty() }
            val trimmedAccountName = accountName?.trim()?.take(50)?.takeIf { it.isNotEmpty() }

            require(amount > 0.0 && amount <= MAX_AMOUNT) { "Geçersiz tutar." }
            require(trimmedCategory.isNotEmpty()) { "Kategori boş olamaz." }
            require(trimmedMerchant.isNotEmpty()) { "Yer/kaynak boş olamaz." }
            require(trimmedMethod.isNotEmpty()) { "Ödeme yöntemi boş olamaz." }

            val resolvedCustomValue = if (period == RecurrencePeriod.CUSTOM) {
                (customIntervalValue ?: 1).coerceIn(1, 365)
            } else null
            val resolvedCustomUnit = if (period == RecurrencePeriod.CUSTOM) {
                customIntervalUnit ?: RecurrenceUnit.MONTH
            } else null

            if (isLocalMode(expectedUserId)) {
                val existing = localDao.getAllRecurringRules().firstOrNull { it.id == ruleId }
                    ?: return Result.failure(IllegalArgumentException("Düzenli işlem bulunamadı."))
                localDao.upsertRecurringRule(
                    existing.copy(
                        type = type.name,
                        amount = amount,
                        currency = currency.code,
                        category = trimmedCategory,
                        merchant = trimmedMerchant,
                        paymentMethod = trimmedMethod,
                        note = trimmedNote,
                        accountId = trimmedAccountId,
                        accountName = trimmedAccountName,
                        period = period.code,
                        customIntervalValue = resolvedCustomValue,
                        customIntervalUnit = resolvedCustomUnit?.code,
                        nextRunAtMillis = nextRunAtMillis,
                        isActive = isActive,
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                )
                return Result.success(Unit)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val docRef = recurringCol(uid).document(ruleId)
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("type", type.name)
                put("amount", amount)
                put("currency", currency.code)
                put("category", trimmedCategory)
                put("merchant", trimmedMerchant)
                put("paymentMethod", trimmedMethod)
                put("note", trimmedNote ?: FieldValue.delete())
                put("accountId", trimmedAccountId ?: FieldValue.delete())
                put("accountName", trimmedAccountName ?: FieldValue.delete())
                put("period", period.code)
                if (period == RecurrencePeriod.CUSTOM) {
                    put("customIntervalValue", resolvedCustomValue ?: 1)
                    put("customIntervalUnit", (resolvedCustomUnit ?: RecurrenceUnit.MONTH).code)
                } else {
                    put("customIntervalValue", FieldValue.delete())
                    put("customIntervalUnit", FieldValue.delete())
                }
                put("nextRunAt", Timestamp(Date(nextRunAtMillis)))
                put("isActive", isActive)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun deleteRecurringRule(expectedUserId: String, ruleId: String): Result<Unit> {
        var docPath = "users/$expectedUserId/recurring/$ruleId"
        return try {
            require(ruleId.isNotBlank()) { "Kural kimliği boş olamaz." }
            if (isLocalMode(expectedUserId)) {
                localDao.deleteRecurringRule(ruleId)
                return Result.success(Unit)
            }
            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val docRef = recurringCol(uid).document(ruleId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.DELETE, docPath)
            }
            Result.failure(e)
        }
    }

    /**
     * Checks due recurring rules via a server-side indexed range filter and commits all
     * generated occurrences + schedule updates in chunked WriteBatches.
     */
    suspend fun processDueRecurringRules(
        expectedUserId: String,
        deviceLabel: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): Result<Int> {
        return try {
            val rules = if (isLocalMode(expectedUserId)) {
                localDao.getAllRecurringRules()
                    .filter { it.isActive && it.nextRunAtMillis <= nowMillis }
                    .map { it.toRecurringRuleRecord() }
            } else {
                val uid = auth.currentUser?.uid ?: return Result.success(0)
                if (uid != expectedUserId) return Result.success(0)
                recurringCol(uid)
                    .whereEqualTo("isActive", true)
                    .whereLessThanOrEqualTo("nextRunAt", Timestamp(Date(nowMillis)))
                    .get()
                    .await()
                    .toObjects(RecurringRuleRecord::class.java)
            }

            val activeDue = rules.filter { it.isActive && it.parsedPeriod != RecurrencePeriod.NONE }
            if (activeDue.isEmpty()) return Result.success(0)

            var generatedCount = 0
            val trimmedDevice = deviceLabel.trim().take(40).ifEmpty { "Telefon" }

            if (isLocalMode(expectedUserId)) {
                val localById = localDao.getAllRecurringRules().associateBy { it.id }
                val newTxEntities = mutableListOf<LocalTransactionEntity>()
                val updatedRuleEntities = mutableListOf<LocalRecurringEntity>()

                for (rule in activeDue) {
                    val period = rule.parsedPeriod
                    var runAt = rule.nextRunAt?.toDate()?.time ?: continue
                    if (runAt > nowMillis) continue

                    var step = 0
                    var lastRunAt = rule.lastGeneratedAt?.toDate()?.time
                    while (runAt <= nowMillis && step < 24) {
                        val occurrenceId = "rec_${rule.id}_${runAt}"
                        val autoNote = buildString {
                            append("Otomatik tekrar (${rule.displayPeriodLabel})")
                            if (!rule.note.isNullOrBlank()) {
                                append(" • ")
                                append(rule.note.trim())
                            }
                        }.take(MAX_NOTE_LEN)

                        newTxEntities += LocalTransactionEntity(
                            id = occurrenceId,
                            type = rule.type,
                            amount = rule.amount,
                            currency = rule.currency,
                            category = rule.category,
                            merchant = rule.merchant,
                            paymentMethod = rule.paymentMethod,
                            note = autoNote,
                            deviceLabel = trimmedDevice,
                            stockTicker = null,
                            stockQuantity = null,
                            stockUnitPrice = null,
                            commission = null,
                            accountId = rule.accountId,
                            accountName = rule.accountName,
                            toAccountId = null,
                            toAccountName = null,
                            transactionDateMillis = runAt,
                            createdAtMillis = nowMillis,
                            updatedAtMillis = nowMillis,
                        )

                        lastRunAt = runAt
                        runAt = period.nextOccurrenceMillis(
                            fromMillis = runAt,
                            customValue = rule.customIntervalValue ?: 1,
                            customUnit = rule.parsedCustomUnit,
                        )
                        generatedCount++
                        step++
                    }

                    if (step > 0) {
                        localById[rule.id]?.let { existing ->
                            updatedRuleEntities += existing.copy(
                                nextRunAtMillis = runAt,
                                lastGeneratedAtMillis = lastRunAt,
                                updatedAtMillis = nowMillis,
                            )
                        }
                    }
                }

                localDao.applyDueRecurringBatch(newTxEntities, updatedRuleEntities)
                return Result.success(generatedCount)
            }

            val uid = requireCloudUserId()
            val batchOps = mutableListOf<(WriteBatch) -> Unit>()

            for (rule in activeDue) {
                val period = rule.parsedPeriod
                var runAt = rule.nextRunAt?.toDate()?.time ?: continue
                if (runAt > nowMillis) continue

                var step = 0
                var lastRunAt = rule.lastGeneratedAt?.toDate()?.time
                while (runAt <= nowMillis && step < 24) {
                    val occurrenceId = "rec_${rule.id}_${runAt}"
                    val autoNote = buildString {
                        append("Otomatik tekrar (${rule.displayPeriodLabel})")
                        if (!rule.note.isNullOrBlank()) {
                            append(" • ")
                            append(rule.note.trim())
                        }
                    }.take(MAX_NOTE_LEN)

                    val txRef = transactionsCol(uid).document(occurrenceId)
                    val txPayload = buildMap<String, Any> {
                        put("userId", uid)
                        put("type", rule.type)
                        put("amount", rule.amount)
                        put("currency", rule.currency)
                        put("category", rule.category)
                        put("merchant", rule.merchant)
                        put("paymentMethod", rule.paymentMethod)
                        put("note", autoNote)
                        put("deviceLabel", trimmedDevice)
                        rule.accountId?.takeIf { it.isNotBlank() }?.let { put("accountId", it) }
                        rule.accountName?.takeIf { it.isNotBlank() }?.let { put("accountName", it) }
                        put("transactionDate", Timestamp(Date(runAt)))
                        put("createdAt", FieldValue.serverTimestamp())
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    batchOps += { batch -> batch.set(txRef, txPayload) }

                    lastRunAt = runAt
                    runAt = period.nextOccurrenceMillis(
                        fromMillis = runAt,
                        customValue = rule.customIntervalValue ?: 1,
                        customUnit = rule.parsedCustomUnit,
                    )
                    generatedCount++
                    step++
                }

                if (step > 0) {
                    val ruleRef = recurringCol(uid).document(rule.id)
                    val updatePayload = buildMap<String, Any> {
                        put("nextRunAt", Timestamp(Date(runAt)))
                        lastRunAt?.let { put("lastGeneratedAt", Timestamp(Date(it))) }
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    batchOps += { batch -> batch.update(ruleRef, updatePayload) }
                }
            }

            batchOps.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
            }

            Result.success(generatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Executes the next scheduled period of a recurring rule immediately, dated [nowMillis],
     * and advances nextRunAt by one period from its scheduled date (e.g., Jan 22 -> Feb 22).
     */
    suspend fun executeRecurringRuleNow(
        expectedUserId: String,
        rule: RecurringRuleRecord,
        deviceLabel: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): Result<Unit> {
        var docPath = "users/$expectedUserId/recurring/${rule.id}"
        return try {
            require(rule.id.isNotBlank()) { "Kural kimliği boş olamaz." }
            val period = rule.parsedPeriod
            require(period != RecurrencePeriod.NONE) { "Geçersiz tekrar periyodu." }
            val scheduledMillis = rule.nextRunAt?.toDate()?.time ?: nowMillis
            val nextAfterThis = period.nextOccurrenceMillis(
                fromMillis = scheduledMillis,
                customValue = rule.customIntervalValue ?: 1,
                customUnit = rule.parsedCustomUnit,
            )
            val trimmedDevice = deviceLabel.trim().take(40).ifEmpty { "Telefon" }
            val earlyNote = buildString {
                append("Erken işleme alındı (${rule.displayPeriodLabel})")
                if (!rule.note.isNullOrBlank()) {
                    append(" • ")
                    append(rule.note.trim())
                }
            }.take(MAX_NOTE_LEN)
            val txId = "rec_early_${rule.id}_${nowMillis}"

            if (isLocalMode(expectedUserId)) {
                val txEntity = LocalTransactionEntity(
                    id = txId,
                    type = rule.type,
                    amount = rule.amount,
                    currency = rule.currency,
                    category = rule.category,
                    merchant = rule.merchant,
                    paymentMethod = rule.paymentMethod,
                    note = earlyNote,
                    deviceLabel = trimmedDevice,
                    stockTicker = null,
                    stockQuantity = null,
                    stockUnitPrice = null,
                    commission = null,
                    accountId = rule.accountId,
                    accountName = rule.accountName,
                    toAccountId = null,
                    toAccountName = null,
                    transactionDateMillis = nowMillis,
                    createdAtMillis = nowMillis,
                    updatedAtMillis = nowMillis,
                )
                val existingRule = localDao.getAllRecurringRules().firstOrNull { it.id == rule.id }
                val updatedRule = existingRule?.copy(
                    nextRunAtMillis = nextAfterThis,
                    lastGeneratedAtMillis = nowMillis,
                    updatedAtMillis = nowMillis,
                )
                localDao.upsertTransactionWithRelated(listOf(txEntity), null, updatedRule)
                return Result.success(Unit)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val txRef = transactionsCol(uid).document(txId)
            val ruleRef = recurringCol(uid).document(rule.id)
            docPath = ruleRef.path
            val batch = db.batch()
            val txPayload = buildMap<String, Any> {
                put("userId", uid)
                put("type", rule.type)
                put("amount", rule.amount)
                put("currency", rule.currency)
                put("category", rule.category)
                put("merchant", rule.merchant)
                put("paymentMethod", rule.paymentMethod)
                put("note", earlyNote)
                put("deviceLabel", trimmedDevice)
                rule.accountId?.takeIf { it.isNotBlank() }?.let { put("accountId", it) }
                rule.accountName?.takeIf { it.isNotBlank() }?.let { put("accountName", it) }
                put("transactionDate", Timestamp(Date(nowMillis)))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            val ruleUpdate = mapOf(
                "nextRunAt" to Timestamp(Date(nextAfterThis)),
                "lastGeneratedAt" to Timestamp(Date(nowMillis)),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            batch.set(txRef, txPayload)
            batch.update(ruleRef, ruleUpdate)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.WRITE, docPath)
            }
            Result.failure(e)
        }
    }

    /**
     * Marks an upcoming installment transaction as paid right now ([nowMillis]) so it immediately
     * moves to today's ledger and the following installment becomes next in queue.
     */
    suspend fun payInstallmentNow(
        expectedUserId: String,
        installmentTx: TransactionRecord,
        nowMillis: Long = System.currentTimeMillis(),
    ): Result<Unit> {
        var docPath = "users/$expectedUserId/transactions/${installmentTx.id}"
        return try {
            require(installmentTx.id.isNotBlank()) { "Taksit kaydı bulunamadı." }
            val existingNote = installmentTx.note?.trim().orEmpty()
            val updatedNote = when {
                existingNote.isEmpty() -> "Erken taksit ödemesi"
                existingNote.contains("Erken taksit ödemesi", ignoreCase = true) -> existingNote
                else -> "$existingNote • Erken taksit ödemesi"
            }.take(MAX_NOTE_LEN)

            if (isLocalMode(expectedUserId)) {
                val existing = localDao.getAllTransactions().firstOrNull { it.id == installmentTx.id }
                    ?: return Result.failure(IllegalArgumentException("Taksit kaydı bulunamadı."))
                localDao.upsertTransaction(
                    existing.copy(
                        transactionDateMillis = nowMillis,
                        note = updatedNote,
                        updatedAtMillis = nowMillis,
                    )
                )
                return Result.success(Unit)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val txRef = transactionsCol(uid).document(installmentTx.id)
            docPath = txRef.path
            txRef.update(
                mapOf(
                    "transactionDate" to Timestamp(Date(nowMillis)),
                    "note" to updatedNote,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun resetAllUserData(expectedUserId: String): Result<Unit> {
        val basePath = "users/$expectedUserId"
        return try {
            localDao.clearTransactions()
            localDao.clearAccounts()
            localDao.clearDebts()
            localDao.clearCategories()
            localDao.clearRecurringRules()
            localDao.clearOpeningHoldings()
            localDao.clearSettings()

            if (isLocalMode(expectedUserId)) {
                return Result.success(Unit)
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }

            val collectedRefs = coroutineScope {
                listOf(
                    async { transactionsCol(uid).get().await().documents.map { it.reference } },
                    async { accountsCol(uid).get().await().documents.map { it.reference } },
                    async { debtsCol(uid).get().await().documents.map { it.reference } },
                    async { categoriesCol(uid).get().await().documents.map { it.reference } },
                    async { recurringCol(uid).get().await().documents.map { it.reference } },
                    async { openingHoldingsCol(uid).get().await().documents.map { it.reference } },
                ).awaitAll().flatten()
            }

            val refs = collectedRefs + settingsDoc(uid)
            refs.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.DELETE, basePath)
            }
            Result.failure(e)
        }
    }

    suspend fun upsertUserProfile(
        expectedUserId: String,
        email: String,
        displayName: String,
        photoUrl: String? = null,
        deviceLabel: String? = null,
        transactionCount: Int = 0,
        accountCount: Int = 0,
        debtCount: Int = 0,
    ): Result<Unit> {
        if (isLocalMode(expectedUserId)) return Result.success(Unit)
        val docPath = "users/$expectedUserId"
        return try {
            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val safeEmail = email.trim().take(120)
            val safeName = displayName.trim().take(100).ifEmpty {
                safeEmail.substringBefore('@').take(100).ifEmpty { "Kullanıcı" }
            }
            val safePhoto = photoUrl?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
            val safeDevice = deviceLabel?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
            val safeTx = transactionCount.coerceIn(0, 1_000_000)
            val safeAcc = accountCount.coerceIn(0, 10_000)
            val safeDebt = debtCount.coerceIn(0, 10_000)

            val docRef = db.collection("users").document(uid)
            val updatePayload = buildMap<String, Any> {
                put("email", safeEmail)
                put("displayName", safeName)
                safePhoto?.let { put("photoUrl", it) }
                safeDevice?.let { put("lastDevice", it) }
                put("transactionCount", safeTx)
                put("accountCount", safeAcc)
                put("debtCount", safeDebt)
                put("lastSeenAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            try {
                docRef.update(updatePayload).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    val createPayload = updatePayload + mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                    docRef.set(createPayload).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.WRITE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun ensureBorsaAccount(expectedUserId: String): Result<AccountRecord> {
        val docPath = "users/$expectedUserId/accounts/$BORSA_ACCOUNT_ID"
        return try {
            if (isLocalMode(expectedUserId)) {
                val existing = localDao.getAllAccounts()
                    .firstOrNull { it.group == AccountGroup.INVESTMENT.name }
                if (existing != null) {
                    return Result.success(existing.toAccountRecord())
                }
                val now = System.currentTimeMillis()
                val entity = LocalAccountEntity(
                    id = BORSA_ACCOUNT_ID,
                    name = BORSA_ACCOUNT_NAME,
                    group = AccountGroup.INVESTMENT.name,
                    initialBalance = 0.0,
                    currency = CurrencyOption.TRY.code,
                    statementDay = null,
                    dueDay = null,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                )
                localDao.upsertAccount(entity)
                return Result.success(entity.toAccountRecord())
            }

            val uid = requireCloudUserId()
            check(uid == expectedUserId) { "Oturum değişti; işlem reddedildi." }
            val existingSnap = accountsCol(uid).whereEqualTo("group", AccountGroup.INVESTMENT.name).get().await()
            val existingDoc = existingSnap.documents.firstOrNull()
            if (existingDoc != null) {
                val rec = existingDoc.toObject(AccountRecord::class.java)
                if (rec != null) return Result.success(rec)
            }

            val docRef = accountsCol(uid).document(BORSA_ACCOUNT_ID)
            val payload = mapOf(
                "userId" to uid,
                "name" to BORSA_ACCOUNT_NAME,
                "group" to AccountGroup.INVESTMENT.name,
                "initialBalance" to 0.0,
                "currency" to CurrencyOption.TRY.code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(
                AccountRecord(
                    id = BORSA_ACCOUNT_ID,
                    userId = uid,
                    name = BORSA_ACCOUNT_NAME,
                    group = AccountGroup.INVESTMENT.name,
                    initialBalance = 0.0,
                    currency = CurrencyOption.TRY.code,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLocalMode(expectedUserId)) {
                handleFirestoreError(e, OperationType.WRITE, docPath)
            }
            Result.failure(e)
        }
    }

    companion object {
        const val PREFERENCES_DOC_ID = "preferences"
        const val BORSA_ACCOUNT_ID = "borsa_hesabi_default"
        const val BORSA_ACCOUNT_NAME = "Borsa Hesabı"
        const val DEFAULT_TRANSACTION_PAGE_SIZE = 60
        const val TRANSACTION_PAGE_STEP = 50
        const val MAX_AUX_COLLECTION_LIMIT = 150
        const val MAX_AMOUNT = 100_000_000.0
        const val MAX_NOTE_LEN = 1000
    }
}
