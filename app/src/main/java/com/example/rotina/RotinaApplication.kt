package com.example.rotina

import android.app.Application
import androidx.room.Room
import com.example.rotina.data.HabitoRepository
import com.example.rotina.data.RotinaDatabase
import com.example.rotina.data.backup.ArquivosBackupAndroid
import com.example.rotina.data.backup.BackupRepository

/**
 * A Application existe uma única vez enquanto o app está aberto.
 * Por isso é um bom lugar para criar o banco e os Repositories uma vez só
 * e reaproveitá-los em todas as telas.
 */
class RotinaApplication : Application() {

    val database by lazy {
        Room.databaseBuilder(this, RotinaDatabase::class.java, "rotina.db").build()
    }

    val repository by lazy { HabitoRepository(database.habitoDao()) }

    val backupRepository by lazy {
        BackupRepository(database.habitoDao(), ArquivosBackupAndroid(contentResolver))
    }
}
