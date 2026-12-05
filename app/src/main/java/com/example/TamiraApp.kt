package com.example

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import com.example.notifications.NotificationHelper
import com.example.notifications.ReminderWorker
import com.example.notifications.TamiraMessagingService

class TamiraApp : Application(), Configuration.Provider {

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannels(this)
        ReminderWorker.schedulePeriodic(this)
        TamiraMessagingService.subscribeToUpdateTopic()
    }
}
