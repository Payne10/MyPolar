package com.example.mypolar.ui.timeline

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.mypolar.data.MoodDatabase
import com.example.mypolar.data.MoodEntry
import kotlinx.coroutines.flow.Flow

class TimelineViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = MoodDatabase.get(application).moodDao()

    val entries: Flow<List<MoodEntry>> = dao.observeAll()
}
