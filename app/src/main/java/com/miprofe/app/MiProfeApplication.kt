package com.miprofe.app

import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.catalog.BodyMeasures
import android.app.Application
import com.google.firebase.FirebaseApp
import com.miprofe.app.domain.catalog.Bmi
import com.miprofe.app.domain.catalog.Pills
import com.miprofe.app.domain.catalog.StudentQuestions
import com.miprofe.app.domain.matching.NextSession
import com.miprofe.app.domain.matching.Schedule
import com.miprofe.app.domain.matching.ScheduleFit
import com.miprofe.app.domain.matching.Suggestions
import org.osmdroid.config.Configuration
import com.miprofe.app.ui.theme.loadThemeMode

class MiProfeApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        loadThemeMode()
        FirebaseApp.initializeApp(this)
        Configuration.getInstance().userAgentValue = packageName
        if (BuildConfig.DEBUG) {
            StudentQuestions.selfCheck()
            Bmi.selfCheck()
            com.miprofe.app.domain.catalog.Reports.selfCheck()
            com.miprofe.app.domain.catalog.AdminBoard.selfCheck()
            com.miprofe.app.domain.matching.CoachVisibility.selfCheck()
            com.miprofe.app.domain.matching.CoachTextSearch.selfCheck()
            com.miprofe.app.domain.matching.Notices.selfCheck()
            Suggestions.selfCheck()
            Pills.selfCheck()
            ScheduleFit.selfCheck()
            com.miprofe.app.domain.matching.CoachWeek.selfCheck()
            Schedule.selfCheck()
            NextSession.selfCheck()
            BodyMeasures.selfCheck()
            MatchingEngine.selfCheck()
            com.miprofe.app.domain.model.CoachRates.selfCheck()
            com.miprofe.app.domain.matching.Publication.selfCheck()
            AvatarStyle.selfCheck()
            com.miprofe.app.ui.components.slotsSelfCheck()
            com.miprofe.app.ui.navigation.BarScroll.selfCheck()
            com.miprofe.app.ui.screens.student.compareSelfCheck()
            com.miprofe.app.ui.screens.onboarding.tourSelfCheck()
        }
        container = AppContainer(this)
    }
}
