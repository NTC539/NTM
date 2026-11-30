package com.example.ntm.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ntm.db.AppDatabase
import com.example.ntm.db.entity.ArtistEntity
import com.example.ntm.db.entity.TrackWithCover
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*

data class ArtistWithTracks(
    val artist: ArtistEntity,
    val tracks: List<TrackWithCover>
)

class ArtistViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val artistDao = db.artistDao()
    private val trackDao = db.trackDao()

    @OptIn(ExperimentalCoroutinesApi::class)
    val allArtistsWithTracks: StateFlow<List<ArtistWithTracks>> = artistDao.getAllArtists()
        .flatMapLatest { artists ->
            if (artists.isEmpty()) flowOf(emptyList())
            else {
                val flows = artists.map { artist ->
                    trackDao.getTracksWithCoverByArtist(artist.id).map { tracks ->
                        ArtistWithTracks(artist, tracks)
                    }
                }
                combine(flows) { array -> array.toList() }
            }
        }
        .map { list -> list.filter { it.tracks.isNotEmpty() } }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun getArtistDetails(artistId: Long): Flow<ArtistWithTracks?> {
        val artistFlow = artistDao.getArtistByIdFlow(artistId)
        val tracksFlow = trackDao.getTracksWithCoverByArtist(artistId)

        return combine(artistFlow, tracksFlow) { artist, tracks ->
            if (artist != null) ArtistWithTracks(artist, tracks) else null
        }
    }
}
