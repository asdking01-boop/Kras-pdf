package com.example

import android.app.Application
import com.example.core.KrasPdfAppContainer

class KrasPdfApplication : Application() {
    lateinit var appContainer: KrasPdfAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = KrasPdfAppContainer(this)
    }
}
