package app.nanalu.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v1 → v2: adiciona a modalidade de entrada. Os episódios existentes (nenhum era criado pela interface
 * na v1) recebem LIVE; os dados originais são preservados.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sleep_episode ADD COLUMN entryMode TEXT NOT NULL DEFAULT 'LIVE'")
    }
}
