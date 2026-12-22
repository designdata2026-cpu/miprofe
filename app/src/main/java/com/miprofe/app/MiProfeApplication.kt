package com.miprofe.app

import android.app.Application
import com.google.firebase.FirebaseApp
import com.miprofe.app.domain.catalog.StudentQuestions
import org.osmdroid.config.Configuration

class MiProfeApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        Configuration.getInstance().userAgentValue = packageName
        if (BuildConfig.DEBUG) StudentQuestions.selfCheck()
        container = AppContainer()
    }
}
