package io.github.payne10.mypolar.ui.timeline

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import io.github.payne10.mypolar.data.MoodDatabase
import io.github.payne10.mypolar.data.MoodEntry
import kotlinx.coroutines.flow.Flow

class TimelineViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = MoodDatabase.get(application).moodDao()

    val entries: Flow<List<MoodEntry>> = dao.observeAll()
}
