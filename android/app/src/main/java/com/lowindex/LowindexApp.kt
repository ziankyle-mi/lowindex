package com.lowindex

import android.app.Application
import com.lowindex.data.LowindexRepository

class LowindexApp : Application() {
    lateinit var repository: LowindexRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = LowindexRepository(applicationContext)
    }
}
