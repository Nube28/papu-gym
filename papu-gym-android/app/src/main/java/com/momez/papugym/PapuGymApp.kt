package com.momez.papugym

import android.app.Application
import com.momez.papugym.di.AppContainer

class PapuGymApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
