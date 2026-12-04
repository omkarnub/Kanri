package com.omkarnub.kanri.data.db

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class DatabaseMigration13To14Test {

    @Test
    fun `MIGRATION_13_14 has correct version bounds and creates expected indexes`() {
        val migration = KanriDatabase.MIGRATION_13_14
        assertEquals(13, migration.startVersion)
        assertEquals(14, migration.endVersion)

        val executedSql = mutableListOf<String>()
        val fakeDb = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                executedSql.add(args[0] as String)
            }
            null
        } as SupportSQLiteDatabase

        migration.migrate(fakeDb)

        assertTrue(
            "Expected ref_no index creation",
            executedSql.any { it.contains("CREATE INDEX IF NOT EXISTS index_transactions_ref_no ON transactions (ref_no)") }
        )
        assertTrue(
            "Expected transfer_to_wallet index creation",
            executedSql.any { it.contains("CREATE INDEX IF NOT EXISTS index_transactions_transfer_to_wallet ON transactions (transfer_to_wallet)") }
        )
    }
}
