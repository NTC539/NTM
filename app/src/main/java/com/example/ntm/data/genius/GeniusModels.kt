package com.example.ntm.data.genius

import com.google.gson.annotations.SerializedName

data class GeniusSearchResponse(
    @SerializedName("response") val response: GeniusResponseBody
)

data class GeniusResponseBody(
    @SerializedName("hits") val hits: List<GeniusHit>
)

data class GeniusHit(
    @SerializedName("result") val result: GeniusSong
)

data class GeniusSong(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String,
    @SerializedName("url") val url: String,
    @SerializedName("primary_artist") val primaryArtist: GeniusArtist
)

data class GeniusArtist(
    @SerializedName("name") val name: String
)