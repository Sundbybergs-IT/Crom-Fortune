package com.sundbybergsit.cromfortune.feature.notifications

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.sundbybergsit.cromfortune.data.notifications.NotificationsRepositoryImpl

class NotificationsViewModelFactory(private val context: Context) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return NotificationsViewModel(notificationsRepository = NotificationsRepositoryImpl(context = context)) as T
    }

}
