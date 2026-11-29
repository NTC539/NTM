package com.example.ntm.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ntm.data.LyricsRepository
import com.example.ntm.db.AppDatabase
import com.example.ntm.db.entity.LyricEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LyricsViewModel(application: Application, geniusToken: String) : AndroidViewModel(application) {
    private val lyricDao = AppDatabase.getDatabase(application).lyricDao()

    // Передаем context в репозиторий
    private val repository = LyricsRepository(application.applicationContext, geniusToken)

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    fun getLyrics(trackId: Long) = lyricDao.getLyricsForTrack(trackId)

    fun loadFromGenius(trackId: Long, artist: String, title: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            try {
                val text = repository.fetchLyrics(artist, title)
                if (text != null) {
                    lyricDao.insertLyrics(
                        LyricEntity(
                            track_id = trackId,
                            text = text,
                            status = "LOADED",
                            fetched_at = System.currentTimeMillis()
                        )
                    )
                } else {
                    _error.value = "Текст песни не найден"
                }
            } catch (e: Exception) {
                _error.value = "Ошибка: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun saveManualLyrics(trackId: Long, text: String) {
        viewModelScope.launch {
            lyricDao.insertLyrics(
                LyricEntity(
                    track_id = trackId,
                    text = text,
                    status = "MANUAL",
                    fetched_at = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteLyrics(trackId: Long) {
        viewModelScope.launch {
            lyricDao.deleteLyricsForTrack(trackId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        repository.close()
    }
}
