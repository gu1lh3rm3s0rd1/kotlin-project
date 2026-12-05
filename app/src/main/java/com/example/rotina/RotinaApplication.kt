package com.example.rotina

import android.app.Application
import androidx.room.Room
import com.example.rotina.data.HabitoRepository
import com.example.rotina.data.RotinaDatabase

/**
 * A Application existe uma única vez enquanto o app está aberto.
 * Por isso é um bom lugar para criar o banco e o Repository uma vez só
 * e reaproveitá-los em todas as telas.
 */
class RotinaApplication : Application() {

    val database by lazy {
        Room.databaseBuilder(this, RotinaDatabase::class.java, "rotina.db").build()
    }

    val repository by lazy { HabitoRepository(database.habitoDao()) }
}
