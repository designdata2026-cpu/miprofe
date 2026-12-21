package com.miprofe.app

import android.app.Application
import com.google.firebase.FirebaseApp
import org.osmdroid.config.Configuration

class MiProfeApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        Configuration.getInstance().userAgentValue = packageName
        container = AppContainer()
    }
}
