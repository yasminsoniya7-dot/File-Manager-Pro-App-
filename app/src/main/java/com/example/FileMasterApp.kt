package com.example

import android.app.Application
import com.example.data.local.FileMasterDatabase
import com.example.data.local.PreferencesManager
import com.example.data.repository.FileRepository

class FileMasterApp : Application() {

    lateinit var database: FileMasterDatabase
        private set

    lateinit var preferencesManager: PreferencesManager
        private set

    lateinit var repository: FileRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = FileMasterDatabase.getInstance(this)
        preferencesManager = PreferencesManager(this)
        repository = FileRepository(
            context = applicationContext,
            database = database,
            preferencesManager = preferencesManager
        )
    }
}
