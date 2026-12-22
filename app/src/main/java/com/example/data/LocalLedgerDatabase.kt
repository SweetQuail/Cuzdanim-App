package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import java.util.Date

@Entity(tableName = "local_transactions")
data class LocalTransactionEntity(
    @PrimaryKey val id: String,
    val type: String,
    val amount: Double,
    val currency: String,
    val category: String,
    val merchant: String,
    val paymentMethod: String,
    val note: String?,
    val deviceLabel: String?,
    val stockTicker: String?,
    val stockQuantity: Double?,
    val stockUnitPrice: Double?,
    val commission: Double?,
    val accountId: String? = null,
    val accountName: String? = null,
    val toAccountId: String? = null,
    val toAccountName: String? = null,
    val installmentGroupId: String? = null,
    val installmentIndex: Int? = null,
    val installmentCount: Int? = null,
    val settlementDateMillis: Long? = null,
    val transactionDateMillis: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
) {
    fun toTransactionRecord(): TransactionRecord = TransactionRecord(
        id = id,
        userId = LOCAL_USER_ID,
        type = type,
        amount = amount,
        currency = currency,
        category = category,
        merchant = merchant,
        paymentMethod = paymentMethod,
        note = note,
        deviceLabel = deviceLabel,
        stockTicker = stockTicker,
        stockQuantity = stockQuantity,
        stockUnitPrice = stockUnitPrice,
        commission = commission,
        accountId = accountId,
        accountName = accountName,
        toAccountId = toAccountId,
        toAccountName = toAccountName,
        installmentGroupId = installmentGroupId,
        installmentIndex = installmentIndex,
        installmentCount = installmentCount,
        settlementDate = settlementDateMillis?.let { Timestamp(Date(it)) },
        transactionDate = Timestamp(Date(transactionDateMillis)),
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis)),
    )
}

@Entity(tableName = "local_accounts")
data class LocalAccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val group: String,
    val initialBalance: Double,
    val currency: String,
    val statementDay: Int? = null,
    val dueDay: Int? = null,
    val allowNegativeBalance: Boolean = false,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
) {
    fun toAccountRecord(): AccountRecord = AccountRecord(
        id = id,
        userId = LOCAL_USER_ID,
        name = name,
        group = group,
        initialBalance = initialBalance,
        currency = currency,
        statementDay = statementDay,
        dueDay = dueDay,
        allowNegativeBalance = allowNegativeBalance,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis)),
    )
}

@Entity(tableName = "local_debts")
data class LocalDebtEntity(
    @PrimaryKey val id: String,
    val personName: String,
    val direction: String,
    val amount: Double,
    val currency: String,
    val note: String?,
    val isSettled: Boolean,
    val linkedTransactionId: String?,
    val dueDateMillis: Long?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
) {
    fun toDebtRecord(): DebtRecord = DebtRecord(
        id = id,
        userId = LOCAL_USER_ID,
        personName = personName,
        direction = direction,
        amount = amount,
        currency = currency,
        note = note,
        isSettled = isSettled,
        linkedTransactionId = linkedTransactionId,
        dueDate = dueDateMillis?.let { Timestamp(Date(it)) },
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis)),
    )
}

@Entity(tableName = "local_categories")
data class LocalCategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val iconKey: String,
    val createdAtMillis: Long,
) {
    fun toCustomCategory(): CustomCategory = CustomCategory(
        id = id,
        userId = LOCAL_USER_ID,
        name = name,
        type = type,
        iconKey = iconKey,
        createdAt = Timestamp(Date(createdAtMillis)),
    )
}

@Entity(tableName = "local_settings")
data class LocalSettingsEntity(
    @PrimaryKey val id: String = "preferences",
    val currency: String = CurrencyOption.TRY.code,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 21,
    val reminderMinute: Int = 0,
    val monthlyBudget: Double = 0.0,
    val categoryBudgetsJson: String = "{}",
    val expenseCategoryOrderJson: String = "[]",
    val incomeCategoryOrderJson: String = "[]",
    val accountGroupOrderJson: String = "[]",
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    fun toUserSettings(): UserSettings = UserSettings(
        id = id,
        userId = LOCAL_USER_ID,
        currency = currency,
        reminderEnabled = reminderEnabled,
        reminderHour = reminderHour,
        reminderMinute = reminderMinute,
        monthlyBudget = monthlyBudget,
        categoryBudgets = decodeCategoryBudgets(categoryBudgetsJson),
        expenseCategoryOrder = decodeStringList(expenseCategoryOrderJson),
        incomeCategoryOrder = decodeStringList(incomeCategoryOrderJson),
        accountGroupOrder = decodeStringList(accountGroupOrderJson),
    )
}

fun encodeStringList(list: List<String>): String {
    val arr = org.json.JSONArray()
    list.map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .take(60)
        .forEach { arr.put(it.take(50)) }
    return arr.toString()
}

fun decodeStringList(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = org.json.JSONArray(raw)
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val item = arr.optString(i, "").trim()
            if (item.isNotEmpty()) out.add(item)
        }
        out.toList()
    }.getOrDefault(emptyList())
}

fun encodeCategoryBudgets(map: Map<String, Double>): String {
    val obj = org.json.JSONObject()
    map.entries
        .filter { it.key.isNotBlank() && it.value > 0.0 && it.value.isFinite() }
        .take(30)
        .forEach { (k, v) -> obj.put(k.trim().take(50), v) }
    return obj.toString()
}

fun decodeCategoryBudgets(raw: String?): Map<String, Double> {
    if (raw.isNullOrBlank()) return emptyMap()
    return runCatching {
        val obj = org.json.JSONObject(raw)
        val out = linkedMapOf<String, Double>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optDouble(k, 0.0)
            if (k.isNotBlank() && v > 0.0 && v.isFinite()) {
                out[k] = v
            }
        }
        out.toMap()
    }.getOrDefault(emptyMap())
}

@Entity(tableName = "local_recurring")
data class LocalRecurringEntity(
    @PrimaryKey val id: String,
    val type: String,
    val amount: Double,
    val currency: String,
    val category: String,
    val merchant: String,
    val paymentMethod: String,
    val note: String?,
    val accountId: String?,
    val accountName: String?,
    val period: String,
    val customIntervalValue: Int? = null,
    val customIntervalUnit: String? = null,
    val nextRunAtMillis: Long,
    val lastGeneratedAtMillis: Long?,
    val isActive: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
) {
    fun toRecurringRuleRecord(): RecurringRuleRecord = RecurringRuleRecord(
        id = id,
        userId = LOCAL_USER_ID,
        type = type,
        amount = amount,
        currency = currency,
        category = category,
        merchant = merchant,
        paymentMethod = paymentMethod,
        note = note,
        accountId = accountId,
        accountName = accountName,
        period = period,
        customIntervalValue = customIntervalValue,
        customIntervalUnit = customIntervalUnit,
        nextRunAt = Timestamp(Date(nextRunAtMillis)),
        lastGeneratedAt = lastGeneratedAtMillis?.let { Timestamp(Date(it)) },
        isActive = isActive,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis)),
    )
}

@Entity(tableName = "local_opening_holdings")
data class LocalOpeningHoldingEntity(
    @PrimaryKey val id: String,
    val ticker: String,
    val lots: Double,
    val avgCostPerLotTry: Double,
    val accountId: String? = null,
    val accountName: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
) {
    fun toBistOpeningHolding(): BistOpeningHolding = BistOpeningHolding(
        id = id,
        userId = LOCAL_USER_ID,
        ticker = ticker,
        lots = lots,
        avgCostPerLotTry = avgCostPerLotTry,
        accountId = accountId,
        accountName = accountName,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis)),
    )
}

@Dao
interface LocalLedgerDao {
    @Query("SELECT * FROM local_transactions ORDER BY transactionDateMillis DESC, createdAtMillis DESC")
    fun observeTransactions(): Flow<List<LocalTransactionEntity>>

    @Query("SELECT * FROM local_transactions ORDER BY transactionDateMillis DESC, createdAtMillis DESC LIMIT :limit")
    fun observeTransactionsPaged(limit: Int): Flow<List<LocalTransactionEntity>>

    @Query("SELECT * FROM local_transactions")
    suspend fun getAllTransactions(): List<LocalTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(entity: LocalTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(entities: List<LocalTransactionEntity>)

    @Query("DELETE FROM local_transactions WHERE id = :id")
    suspend fun deleteTransaction(id: String)

    @Query("DELETE FROM local_transactions")
    suspend fun clearTransactions()

    @Query("SELECT * FROM local_accounts ORDER BY `group` ASC, LOWER(name) ASC")
    fun observeAccounts(): Flow<List<LocalAccountEntity>>

    @Query("SELECT * FROM local_accounts")
    suspend fun getAllAccounts(): List<LocalAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(entity: LocalAccountEntity)

    @Query("DELETE FROM local_accounts WHERE id = :id")
    suspend fun deleteAccount(id: String)

    @Query("DELETE FROM local_accounts")
    suspend fun clearAccounts()

    @Query("SELECT * FROM local_debts ORDER BY isSettled ASC, createdAtMillis DESC")
    fun observeDebts(): Flow<List<LocalDebtEntity>>

    @Query("SELECT * FROM local_debts")
    suspend fun getAllDebts(): List<LocalDebtEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDebt(entity: LocalDebtEntity)

    @Query("DELETE FROM local_debts WHERE id = :id")
    suspend fun deleteDebt(id: String)

    @Query("DELETE FROM local_debts")
    suspend fun clearDebts()

    @Query("SELECT * FROM local_categories ORDER BY LOWER(name) ASC")
    fun observeCategories(): Flow<List<LocalCategoryEntity>>

    @Query("SELECT * FROM local_categories")
    suspend fun getAllCategories(): List<LocalCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(entity: LocalCategoryEntity)

    @Query("DELETE FROM local_categories WHERE id = :id")
    suspend fun deleteCategory(id: String)

    @Query("DELETE FROM local_categories")
    suspend fun clearCategories()

    @Query("SELECT * FROM local_settings WHERE id = 'preferences' LIMIT 1")
    fun observeSettings(): Flow<LocalSettingsEntity?>

    @Query("SELECT * FROM local_settings WHERE id = 'preferences' LIMIT 1")
    suspend fun getSettings(): LocalSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(entity: LocalSettingsEntity)

    @Query("DELETE FROM local_settings")
    suspend fun clearSettings()

    @Query("SELECT * FROM local_recurring ORDER BY isActive DESC, nextRunAtMillis ASC")
    fun observeRecurringRules(): Flow<List<LocalRecurringEntity>>

    @Query("SELECT * FROM local_recurring")
    suspend fun getAllRecurringRules(): List<LocalRecurringEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecurringRule(entity: LocalRecurringEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecurringRules(entities: List<LocalRecurringEntity>)

    @Query("DELETE FROM local_recurring WHERE id = :id")
    suspend fun deleteRecurringRule(id: String)

    @Query("DELETE FROM local_recurring")
    suspend fun clearRecurringRules()

    @Query("SELECT * FROM local_opening_holdings ORDER BY LOWER(ticker) ASC")
    fun observeOpeningHoldings(): Flow<List<LocalOpeningHoldingEntity>>

    @Query("SELECT * FROM local_opening_holdings")
    suspend fun getAllOpeningHoldings(): List<LocalOpeningHoldingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOpeningHolding(entity: LocalOpeningHoldingEntity)

    @Query("DELETE FROM local_opening_holdings WHERE id = :id")
    suspend fun deleteOpeningHolding(id: String)

    @Query("DELETE FROM local_opening_holdings")
    suspend fun clearOpeningHoldings()

    @Transaction
    suspend fun upsertTransactionWithRelated(
        txs: List<LocalTransactionEntity>,
        debt: LocalDebtEntity?,
        recurring: LocalRecurringEntity?,
    ) {
        if (txs.isNotEmpty()) upsertTransactions(txs)
        if (debt != null) upsertDebt(debt)
        if (recurring != null) upsertRecurringRule(recurring)
    }

    @Transaction
    suspend fun applyDueRecurringBatch(
        txs: List<LocalTransactionEntity>,
        updatedRules: List<LocalRecurringEntity>,
    ) {
        if (txs.isNotEmpty()) upsertTransactions(txs)
        if (updatedRules.isNotEmpty()) upsertRecurringRules(updatedRules)
    }
}

@Database(
    entities = [
        LocalTransactionEntity::class,
        LocalAccountEntity::class,
        LocalDebtEntity::class,
        LocalCategoryEntity::class,
        LocalSettingsEntity::class,
        LocalRecurringEntity::class,
        LocalOpeningHoldingEntity::class,
    ],
    version = 8,
    exportSchema = false,
)
abstract class LocalLedgerDatabase : RoomDatabase() {
    abstract fun ledgerDao(): LocalLedgerDao

    companion object {
        @Volatile
        private var INSTANCE: LocalLedgerDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_transactions ADD COLUMN accountId TEXT")
                db.execSQL("ALTER TABLE local_transactions ADD COLUMN accountName TEXT")
                db.execSQL("ALTER TABLE local_transactions ADD COLUMN toAccountId TEXT")
                db.execSQL("ALTER TABLE local_transactions ADD COLUMN toAccountName TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_accounts (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        `group` TEXT NOT NULL,
                        initialBalance REAL NOT NULL,
                        currency TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_debts (
                        id TEXT NOT NULL PRIMARY KEY,
                        personName TEXT NOT NULL,
                        direction TEXT NOT NULL,
                        amount REAL NOT NULL,
                        currency TEXT NOT NULL,
                        note TEXT,
                        isSettled INTEGER NOT NULL,
                        linkedTransactionId TEXT,
                        dueDateMillis INTEGER,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_recurring (
                        id TEXT NOT NULL PRIMARY KEY,
                        type TEXT NOT NULL,
                        amount REAL NOT NULL,
                        currency TEXT NOT NULL,
                        category TEXT NOT NULL,
                        merchant TEXT NOT NULL,
                        paymentMethod TEXT NOT NULL,
                        note TEXT,
                        accountId TEXT,
                        accountName TEXT,
                        period TEXT NOT NULL,
                        nextRunAtMillis INTEGER NOT NULL,
                        lastGeneratedAtMillis INTEGER,
                        isActive INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_recurring ADD COLUMN customIntervalValue INTEGER")
                db.execSQL("ALTER TABLE local_recurring ADD COLUMN customIntervalUnit TEXT")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_transactions ADD COLUMN installmentGroupId TEXT")
                db.execSQL("ALTER TABLE local_transactions ADD COLUMN installmentIndex INTEGER")
                db.execSQL("ALTER TABLE local_transactions ADD COLUMN installmentCount INTEGER")
                db.execSQL("ALTER TABLE local_accounts ADD COLUMN statementDay INTEGER")
                db.execSQL("ALTER TABLE local_accounts ADD COLUMN dueDay INTEGER")
                db.execSQL("ALTER TABLE local_settings ADD COLUMN categoryBudgetsJson TEXT NOT NULL DEFAULT '{}'")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_settings ADD COLUMN expenseCategoryOrderJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE local_settings ADD COLUMN incomeCategoryOrderJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_transactions ADD COLUMN settlementDateMillis INTEGER")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_accounts ADD COLUMN allowNegativeBalance INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE local_settings ADD COLUMN accountGroupOrderJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_opening_holdings (
                        id TEXT NOT NULL PRIMARY KEY,
                        ticker TEXT NOT NULL,
                        lots REAL NOT NULL,
                        avgCostPerLotTry REAL NOT NULL,
                        accountId TEXT,
                        accountName TEXT,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): LocalLedgerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalLedgerDatabase::class.java,
                    "cuzdanim_local_ledger.db",
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

const val LOCAL_USER_ID = "__local__"
