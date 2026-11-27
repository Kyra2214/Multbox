package com.kyra2214.multbox.data.database

import android.content.Context
import androidx.room.Room

object DatabaseProvider {
    @Volatile
    private var instance: MultboxDatabase? = null

    fun get(context: Context): MultboxDatabase {
        return instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                MultboxDatabase::class.java,
                "multbox.db"
            ).build().also { database ->
                instance = database
            }
        }
    }
}
