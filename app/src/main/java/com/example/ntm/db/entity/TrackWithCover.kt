package com.example.ntm.db.entity

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation

data class TrackWithCover(
    @Embedded val track: TrackEntity,
    @Relation(
        parentColumn = "cover_id",
        entityColumn = "id"
    )
    val cover: CoverEntity?,

    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = TrackArtistEntity::class,
            parentColumn = "track_id",
            entityColumn = "artist_id"
        )
    )
    val artists: List<ArtistEntity> = emptyList()
) {
    val artistsDisplay: String
        get() = artists.joinToString(", ") { it.name }.ifEmpty { "Неизвестный исполнитель" }
}
