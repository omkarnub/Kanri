package com.omkarnub.kanri.data.db

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File
import java.io.FileInputStream
import java.nio.charset.StandardCharsets

import androidx.room.migration.Migration

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        CounterpartyCategoryMapEntity::class,
        BudgetEntity::class,
        LendingEntity::class,
        LendingRepaymentEntity::class,
        RecurringPaymentEntity::class,
        SavingsGoalEntity::class,
        SavingsGoalContributionEntity::class,
        WalletBalanceEntity::class,
        BankAccountEntity::class
    ],
    version = 16,
    exportSchema = false
)
abstract class KanriDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun budgetDao(): BudgetDao
    abstract fun lendingDao(): LendingDao
    abstract fun recurringPaymentDao(): RecurringPaymentDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun bankAccountDao(): BankAccountDao

    companion object {
        @Volatile
        private var INSTANCE: KanriDatabase? = null

        private val hasSeededThisProcess = AtomicBoolean(false)

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN needs_review INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN review_reason TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN notes TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN is_custom INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE lending_records ADD COLUMN original_amount REAL DEFAULT NULL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS lending_repayments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        lending_id INTEGER NOT NULL,
                        amount REAL NOT NULL,
                        paid_at INTEGER NOT NULL,
                        note TEXT,
                        FOREIGN KEY(lending_id) REFERENCES lending_records(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lending_repayments_lending_id ON lending_repayments (lending_id)")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS savings_goal_contributions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        goal_id INTEGER NOT NULL,
                        amount REAL NOT NULL,
                        timestamp INTEGER NOT NULL,
                        note TEXT,
                        source_transaction_id INTEGER,
                        FOREIGN KEY(goal_id) REFERENCES savings_goals(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_savings_goal_contributions_goal_id ON savings_goal_contributions (goal_id)")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS wallet_balances (
                        wallet_id TEXT PRIMARY KEY NOT NULL,
                        opening_amount REAL NOT NULL,
                        opening_timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE transactions ADD COLUMN wallet TEXT NOT NULL DEFAULT 'ONLINE'")
                db.execSQL("ALTER TABLE transactions ADD COLUMN transfer_to_wallet TEXT DEFAULT NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_wallet ON transactions (wallet)")

                // Backfill existing data
                db.execSQL("UPDATE transactions SET wallet = 'CASH' WHERE source_type = 'CASH'")
                db.execSQL("UPDATE transactions SET wallet = 'ONLINE' WHERE source_type != 'CASH'")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN display_order INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE categories SET display_order = id WHERE display_order = 0")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_timestamp ON transactions (timestamp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_category_id ON transactions (category_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_is_duplicate ON transactions (is_duplicate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_needs_review ON transactions (needs_review)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_counterparty ON transactions (counterparty)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_type_timestamp ON transactions (type, timestamp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lending_records_is_settled ON lending_records (is_settled)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lending_records_linked_transaction_id ON lending_records (linked_transaction_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lending_records_person_name ON lending_records (person_name)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lending_records_date ON lending_records (date)")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_ref_no ON transactions (ref_no)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_transfer_to_wallet ON transactions (transfer_to_wallet)")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bank_accounts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        bank_name TEXT NOT NULL,
                        account_mask TEXT NOT NULL,
                        nickname TEXT,
                        opening_balance REAL NOT NULL DEFAULT 0.0,
                        opening_timestamp INTEGER NOT NULL,
                        is_default INTEGER NOT NULL DEFAULT 0,
                        color_hex TEXT NOT NULL DEFAULT '#3B82F6',
                        is_archived INTEGER NOT NULL DEFAULT 0,
                        is_confirmed INTEGER NOT NULL DEFAULT 1
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_bank_accounts_bank_name_account_mask ON bank_accounts (bank_name, account_mask)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_accounts_is_confirmed_is_archived ON bank_accounts (is_confirmed, is_archived)")
                db.execSQL("ALTER TABLE transactions ADD COLUMN account_id INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE transactions ADD COLUMN transfer_to_account_id INTEGER DEFAULT NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_account_id ON transactions (account_id)")
                db.execSQL("ALTER TABLE savings_goals ADD COLUMN linked_wallet_id TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bank_accounts ADD COLUMN alias_masks TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bank_accounts ADD COLUMN is_ignored INTEGER NOT NULL DEFAULT 0")
            }
        }

        val DEFAULT_CATEGORIES = listOf(
            CategoryEntity(name = "Auto / Taxi Fare", colorHex = "#F59E0B", iconName = "taxi", displayOrder = 1),
            CategoryEntity(name = "Food & Dining", colorHex = "#FF7043", iconName = "restaurant", displayOrder = 2),
            CategoryEntity(name = "Train & Metro", colorHex = "#0284C7", iconName = "train", displayOrder = 3),
            CategoryEntity(name = "Other", colorHex = "#8D6E63", iconName = "category", displayOrder = 4),
            CategoryEntity(name = "Groceries", colorHex = "#4CAF50", iconName = "shopping_cart", displayOrder = 5),
            CategoryEntity(name = "Shopping", colorHex = "#AB47BC", iconName = "shopping_bag", displayOrder = 6),
            CategoryEntity(name = "Bills & Utilities", colorHex = "#FFA726", iconName = "receipt", displayOrder = 7),
            CategoryEntity(name = "Transport & Fuel", colorHex = "#29B6F6", iconName = "directions_car", displayOrder = 8),
            CategoryEntity(name = "Entertainment", colorHex = "#EC4899", iconName = "sports_esports", displayOrder = 9),
            CategoryEntity(name = "Health & Medical", colorHex = "#EF5350", iconName = "local_hospital", displayOrder = 10),
            CategoryEntity(name = "Salary & Income", colorHex = "#26A69A", iconName = "payments", displayOrder = 11),
            CategoryEntity(name = "Investment & Savings", colorHex = "#10B981", iconName = "trending_up", displayOrder = 12),
            CategoryEntity(name = "Education", colorHex = "#8B5CF6", iconName = "school", displayOrder = 13),
            CategoryEntity(name = "Cash & ATM", colorHex = "#78909C", iconName = "local_atm", displayOrder = 14),
            CategoryEntity(name = "Rent & Maintenance", colorHex = "#6366F1", iconName = "home", displayOrder = 15),
            CategoryEntity(name = "Personal Care", colorHex = "#F43F5E", iconName = "fitness", displayOrder = 16),
            CategoryEntity(name = "Gifts & Donations", colorHex = "#D946EF", iconName = "gift", displayOrder = 17),
            CategoryEntity(name = "Travel & Vacation", colorHex = "#06B6D4", iconName = "flight", displayOrder = 18),
            CategoryEntity(name = "Lend & Borrow", colorHex = "#30A46C", iconName = "payments", displayOrder = 19)
        )

        fun getDatabase(context: Context): KanriDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE?.let { return it }
                val appContext = context.applicationContext
                val instance = Room.databaseBuilder(
                    appContext,
                    KanriDatabase::class.java,
                    "kanri_database"
                )
                    .addMigrations(MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16)
                    .openHelperFactory(LazySqlCipherOpenHelperFactory(appContext))
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            seedDefaultCategories(appContext)
                        }

                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            seedDefaultCategories(appContext)
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        /**
         * Defers SQLCipher native loading, keystore passphrase retrieval, plaintext DB migration,
         * and PBKDF2 key derivation until the first background query/open, avoiding main-thread I/O
         * and eliminating duplicate SQLCipher key derivations on cold startup.
         */
        private class LazySqlCipherOpenHelperFactory(
            private val appContext: Context
        ) : SupportSQLiteOpenHelper.Factory {
            override fun create(
                configuration: SupportSQLiteOpenHelper.Configuration
            ): SupportSQLiteOpenHelper {
                return LazySqlCipherOpenHelper(appContext, configuration)
            }
        }

        private class LazySqlCipherOpenHelper(
            private val appContext: Context,
            private val configuration: SupportSQLiteOpenHelper.Configuration
        ) : SupportSQLiteOpenHelper {

            private val lock = Any()
            @Volatile
            private var delegateHelper: SupportSQLiteOpenHelper? = null
            @Volatile
            private var writeAheadLoggingEnabled: Boolean? = null

            override val databaseName: String?
                get() = configuration.name

            override fun setWriteAheadLoggingEnabled(enabled: Boolean) {
                writeAheadLoggingEnabled = enabled
                delegateHelper?.setWriteAheadLoggingEnabled(enabled)
            }

            override val writableDatabase: SupportSQLiteDatabase
                get() = openWithRecovery { it.writableDatabase }

            override val readableDatabase: SupportSQLiteDatabase
                get() = openWithRecovery { it.readableDatabase }

            override fun close() {
                synchronized(lock) {
                    delegateHelper?.close()
                    delegateHelper = null
                }
            }

            private fun getOrCreateDelegate(): SupportSQLiteOpenHelper {
                delegateHelper?.let { return it }
                return synchronized(lock) {
                    delegateHelper?.let { return it }
                    val dbName = configuration.name ?: "kanri_database"
                    val dbFile = appContext.getDatabasePath(dbName)
                    migrateUnencryptedDatabaseIfPresent(appContext, dbFile)

                    val passphrase = DatabaseKeyManager.getOrCreatePassphrase(appContext)
                    val helper = try {
                        System.loadLibrary("sqlcipher")
                        SupportOpenHelperFactory(passphrase).create(configuration)
                    } catch (e: Throwable) {
                        Log.e("KanriDatabase", "SQLCipher native factory initialization failed", e)
                        throw IllegalStateException(
                            "Failed to initialize encrypted database engine: ${e.message}",
                            e
                        )
                    }
                    writeAheadLoggingEnabled?.let { helper.setWriteAheadLoggingEnabled(it) }
                    delegateHelper = helper
                    helper
                }
            }

            private inline fun openWithRecovery(
                access: (SupportSQLiteOpenHelper) -> SupportSQLiteDatabase
            ): SupportSQLiteDatabase {
                val helper = getOrCreateDelegate()
                return try {
                    access(helper)
                } catch (e: Throwable) {
                    val msg = e.message ?: ""
                    val isEncryptionOrCorruptError = msg.contains("file is not a database") ||
                        msg.contains("code 26") ||
                        msg.contains("passphrase") ||
                        msg.contains("corrupt")
                    if (!isEncryptionOrCorruptError) {
                        throw e
                    }
                    Log.w(
                        "KanriDatabase",
                        "Database exists but cannot be decrypted with current key ($msg). Wiping unopenable files."
                    )
                    synchronized(lock) {
                        runCatching { helper.close() }
                        delegateHelper = null
                        val dbName = configuration.name ?: "kanri_database"
                        wipeDatabaseFiles(appContext, appContext.getDatabasePath(dbName))
                        val freshHelper = getOrCreateDelegate()
                        access(freshHelper)
                    }
                }
            }
        }

        private fun wipeDatabaseFiles(context: Context, dbFile: File) {
            try {
                dbFile.delete()
                val parent = dbFile.parentFile
                if (parent != null) {
                    File(parent, "${dbFile.name}-wal").delete()
                    File(parent, "${dbFile.name}-shm").delete()
                    File(parent, "${dbFile.name}-journal").delete()
                }
                context.deleteDatabase(dbFile.name)
            } catch (delEx: Throwable) {
                Log.e("KanriDatabase", "Failed to delete corrupted database file", delEx)
            }
        }

        fun ensureDatabaseCanBeOpened(context: Context, dbFile: File, passphrase: ByteArray) {
            if (!dbFile.exists() || dbFile.length() == 0L) return
            try {
                System.loadLibrary("sqlcipher")
                val db = net.zetetic.database.sqlcipher.SQLiteDatabase.openDatabase(
                    dbFile.absolutePath,
                    passphrase,
                    null,
                    net.zetetic.database.sqlcipher.SQLiteDatabase.OPEN_READONLY,
                    null
                )
                try {
                    val cursor = db.rawQuery("SELECT count(*) FROM sqlite_schema", null)
                    cursor.close()
                } finally {
                    db.close()
                }
            } catch (e: Throwable) {
                val msg = e.message ?: ""
                val isEncryptionOrCorruptError = msg.contains("file is not a database") ||
                        msg.contains("code 26") ||
                        msg.contains("passphrase") ||
                        msg.contains("corrupt")
                if (isEncryptionOrCorruptError) {
                    Log.w("KanriDatabase", "Database exists but cannot be decrypted with current key ($msg). Wiping unopenable files.")
                    try {
                        dbFile.delete()
                        val parent = dbFile.parentFile
                        if (parent != null) {
                            File(parent, "${dbFile.name}-wal").delete()
                            File(parent, "${dbFile.name}-shm").delete()
                            File(parent, "${dbFile.name}-journal").delete()
                        }
                        context.deleteDatabase(dbFile.name)
                    } catch (delEx: Throwable) {
                        Log.e("KanriDatabase", "Failed to delete corrupted database file", delEx)
                    }
                } else {
                    Log.w("KanriDatabase", "ensureDatabaseCanBeOpened encountered non-fatal check issue: $msg")
                }
            }
        }

        fun resetDatabase(context: Context) {
            synchronized(this) {
                try {
                    INSTANCE?.close()
                } catch (e: Throwable) {
                    Log.e("KanriDatabase", "Error closing database during reset", e)
                }
                INSTANCE = null
                hasSeededThisProcess.set(false)
                val dbFile = context.getDatabasePath("kanri_database")
                try {
                    if (dbFile.exists()) dbFile.delete()
                    val parent = dbFile.parentFile
                    if (parent != null) {
                        File(parent, "kanri_database-wal").delete()
                        File(parent, "kanri_database-shm").delete()
                        File(parent, "kanri_database-journal").delete()
                        File(parent, "kanri_database_plain.db").delete()
                        File(parent, "kanri_database_plain.db-wal").delete()
                        File(parent, "kanri_database_plain.db-shm").delete()
                        File(parent, "kanri_database_plain.db-journal").delete()
                    }
                } catch (_: Throwable) {}
                context.deleteDatabase("kanri_database")
                context.deleteDatabase("kanri_database_plain.db")
                try {
                    context.getSharedPreferences("kanri_smart_rules_seed", Context.MODE_PRIVATE).edit().clear().apply()
                } catch (_: Throwable) {}
            }
        }

        fun isDatabaseUnencrypted(dbFile: File): Boolean {
            if (!dbFile.exists() || dbFile.length() < 16) return false
            val header = ByteArray(16)
            return try {
                FileInputStream(dbFile).use { it.read(header) }
                String(header, StandardCharsets.US_ASCII).startsWith("SQLite format 3")
            } catch (e: Exception) {
                false
            }
        }

        fun migrateUnencryptedDatabaseIfPresent(context: Context, dbFile: File) {
            val plainDbFile = File(dbFile.parentFile, "kanri_database_plain.db")
            // If previous run crashed midway, recover file
            if (plainDbFile.exists() && !dbFile.exists()) {
                plainDbFile.renameTo(dbFile)
            } else if (plainDbFile.exists() && dbFile.exists()) {
                plainDbFile.delete()
            }

            if (!isDatabaseUnencrypted(dbFile)) return

            try {
                if (plainDbFile.exists()) {
                    plainDbFile.delete()
                }
                dbFile.renameTo(plainDbFile)

                File(dbFile.parentFile, "kanri_database-wal").delete()
                File(dbFile.parentFile, "kanri_database-shm").delete()

                val passphrase = DatabaseKeyManager.getOrCreatePassphrase(context)
                val factory = SupportOpenHelperFactory(passphrase)

                val encryptedDb = Room.databaseBuilder(
                    context,
                    KanriDatabase::class.java,
                    "kanri_database"
                )
                    .openHelperFactory(factory)
                    .addMigrations(MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16)
                    .build()

                encryptedDb.openHelper.writableDatabase.let { db ->
                    val plainPath = plainDbFile.absolutePath.replace("'", "''")
                    db.execSQL("ATTACH DATABASE '$plainPath' AS plaintext KEY ''")
                    val tables = listOf(
                        "categories",
                        "transactions",
                        "counterparty_category_map",
                        "budgets",
                        "lending_records",
                        "lending_repayments",
                        "recurring_payments",
                        "savings_goals",
                        "savings_goal_contributions",
                        "wallet_balances",
                        "bank_accounts"
                    )
                    for (table in tables) {
                        try {
                            db.execSQL("INSERT OR REPLACE INTO $table SELECT * FROM plaintext.$table")
                        } catch (e: Exception) {
                            // Table may not exist in earlier DB version, ignore
                        }
                    }
                    db.execSQL("DETACH DATABASE plaintext")
                }
                encryptedDb.close()
                plainDbFile.delete()
            } catch (e: Exception) {
                Log.e("KanriDatabase", "Migration of unencrypted database failed", e)
                // Restore original file if migration threw so no data is lost or plaintext left lingering
                if (plainDbFile.exists() && !dbFile.exists()) {
                    plainDbFile.renameTo(dbFile)
                }
            } finally {
                if (dbFile.exists() && plainDbFile.exists()) {
                    plainDbFile.delete()
                }
            }
        }

        private fun seedDefaultCategories(context: Context) {
            if (!hasSeededThisProcess.compareAndSet(false, true)) return
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val db = getDatabase(context)
                    val catDao = db.categoryDao()
                    val allCats = catDao.getAllCategoriesSync()

                    db.runInTransaction {
                        val wdb = db.openHelper.writableDatabase
                        fun mergeCategory(fromId: Long, toId: Long) {
                            wdb.execSQL("UPDATE transactions SET category_id = ? WHERE category_id = ?", arrayOf<Any>(toId, fromId))
                            wdb.execSQL("UPDATE counterparty_category_map SET category_id = ? WHERE category_id = ?", arrayOf<Any>(toId, fromId))
                            wdb.execSQL("UPDATE recurring_payments SET category_id = ? WHERE category_id = ?", arrayOf<Any>(toId, fromId))
                            wdb.execSQL("DELETE FROM categories WHERE id = ?", arrayOf<Any>(fromId))
                        }

                        // 1. Merge "Others" into "Other" atomically without leaving orphaned rows
                        val otherCat = allCats.find { it.name.equals("Other", ignoreCase = true) }
                        val othersCat = allCats.find { it.name.equals("Others", ignoreCase = true) }
                        if (otherCat != null && othersCat != null && otherCat.id != othersCat.id) {
                            mergeCategory(othersCat.id, otherCat.id)
                        } else if (otherCat == null && othersCat != null) {
                            wdb.execSQL("UPDATE categories SET name = 'Other' WHERE id = ?", arrayOf<Any>(othersCat.id))
                        }

                        // 2. Merge "Transport" into "Transport & Fuel" atomically
                        val transportCat = allCats.find { it.name.equals("Transport", ignoreCase = true) }
                        val transportFuelCat = allCats.find { it.name.equals("Transport & Fuel", ignoreCase = true) }
                        if (transportCat != null && transportFuelCat != null && transportCat.id != transportFuelCat.id) {
                            mergeCategory(transportCat.id, transportFuelCat.id)
                        }

                        // 3. Reassign and remove any remaining duplicate categories by lowercase name
                        val seenIds = mutableMapOf<String, Long>()
                        for (cat in allCats) {
                            val key = cat.name.trim().lowercase()
                            val canonicalId = seenIds[key]
                            if (canonicalId != null && canonicalId != cat.id) {
                                mergeCategory(cat.id, canonicalId)
                            } else {
                                seenIds[key] = cat.id
                            }
                        }
                    }

                    // 4. Insert missing default categories
                    val finalCats = catDao.getAllCategoriesSync()
                    val finalNames = finalCats.map { it.name.lowercase().trim() }.toSet()
                    val toInsert = DEFAULT_CATEGORIES.filter { it.name.lowercase().trim() !in finalNames }
                    if (toInsert.isNotEmpty()) {
                        catDao.insertCategories(toInsert)
                    }

                    // 5. Seed expanded smart merchant auto-categorization rules
                    seedPreseededSmartRules(context, catDao)
                } catch (e: Throwable) {
                    Log.e("KanriDatabase", "Error seeding/cleaning categories", e)
                }
            }
        }

        private suspend fun seedPreseededSmartRules(context: Context, catDao: CategoryDao) {
            try {
                val prefs = context.getSharedPreferences("kanri_smart_rules_seed", Context.MODE_PRIVATE)
                val currentVersion = 1
                if (prefs.getInt("rules_seed_version", 0) < currentVersion) {
                    val allCats = catDao.getAllCategoriesSync().associateBy { it.name.lowercase().trim() }
                    val existingRules = catDao.getAllMappings().map { it.counterparty.lowercase().trim() }.toSet()
                    val rulesToInsert = mutableListOf<CounterpartyCategoryMapEntity>()

                    for ((keyword, targetCatName) in com.omkarnub.kanri.data.category.PreseededSmartRules.RULES) {
                        val cleanKeyword = keyword.trim()
                        if (cleanKeyword.lowercase() !in existingRules) {
                            val cat = allCats[targetCatName.lowercase().trim()]
                            if (cat != null) {
                                rulesToInsert.add(
                                    CounterpartyCategoryMapEntity(
                                        counterparty = cleanKeyword,
                                        categoryId = cat.id
                                    )
                                )
                            }
                        }
                    }

                    if (rulesToInsert.isNotEmpty()) {
                        catDao.insertMappings(rulesToInsert)
                    }
                    prefs.edit().putInt("rules_seed_version", currentVersion).apply()
                }
            } catch (e: Throwable) {
                Log.e("KanriDatabase", "Error seeding pre-seeded smart rules", e)
            }
        }
    }
}
