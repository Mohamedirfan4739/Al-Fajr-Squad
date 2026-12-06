package com.fajrchampions

import android.app.Application
import com.fajrchampions.data.local.LanguagePreferences
import com.fajrchampions.notifications.NotificationHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class FajrChampionsApp : Application() {

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannel(this)

        // Ensure Tamil ("ta") is applied as the default language immediately on startup
        val prefs = LanguagePreferences(this)
        val savedLanguage = runBlocking { prefs.languageFlow.first() }
        prefs.applyLocale(savedLanguage)
    }
}
