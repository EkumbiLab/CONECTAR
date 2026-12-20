package com.ekumbilab.conectar.memory

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(entities = [ContactEntity::class, MessageEntity::class], version = 1, exportSchema = true)
abstract class ConectarDatabase : RoomDatabase() {
    abstract fun dao(): MemoryDao

    companion object {
        @Volatile private var instance: ConectarDatabase? = null

        /** Base de dados cifrada com SQLCipher; a senha está protegida pelo Android Keystore. */
        fun get(context: Context): ConectarDatabase = instance ?: synchronized(this) {
            instance ?: build(context.applicationContext).also { instance = it }
        }

        private fun build(context: Context): ConectarDatabase {
            System.loadLibrary("sqlcipher")
            val passphrase = DbKeyManager(context).passphrase()
            return Room.databaseBuilder(context, ConectarDatabase::class.java, "conectar.db")
                .openHelperFactory(SupportOpenHelperFactory(passphrase))
                .build()
        }
    }
}
