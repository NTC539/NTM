package com.example.ntm.db.dao

import androidx.room.*
import com.example.ntm.db.entity.LyricEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LyricDao {
    @Query("SELECT * FROM lyrics WHERE track_id = :trackId LIMIT 1")
    fun getLyricsForTrack(trackId: Long): Flow<LyricEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLyrics(lyrics: LyricEntity): Long

    @Query("DELETE FROM lyrics WHERE track_id = :trackId")
    suspend fun deleteLyricsForTrack(trackId: Long)
}
