package com.example

import android.app.Application
import com.example.data.AppDatabase
import com.example.data.MacroRepository

class RokMacroApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val repository: MacroRepository by lazy { MacroRepository(this, database.macroDao()) }
}
