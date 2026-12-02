package com.example.ntm.server

import android.content.Context
import com.example.ntm.db.AppDatabase
import io.ktor.http.*
import io.ktor.serialization.gson.*
import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import java.io.File
import java.io.RandomAccessFile

class MusicStreamServer(private val context: Context, private val port: Int = 8080) {
    private var server: EmbeddedServer<*, *>? = null
    private val database = AppDatabase.getDatabase(context)

    fun start() {
        if (server != null) return

        server = embeddedServer(CIO, port = port) {
            install(ContentNegotiation) {
                gson()
            }
            install(CORS) {
                anyHost()
                allowHeader(HttpHeaders.ContentType)
                allowHeader(HttpHeaders.Range)
                allowMethod(HttpMethod.Get)
            }

            routing {
                route("/api") {
                    get("/tracks") {
                        val tracks = database.trackDao().getAllTracksList()
                        call.respond(tracks)
                    }

                    get("/tracks/{id}") {
                        val id = call.parameters["id"]?.toLongOrNull()
                        if (id == null) {
                            call.respond(HttpStatusCode.BadRequest, "Invalid track ID")
                            return@get
                        }
                        val track = database.trackDao().getTrackById(id)
                        if (track == null) {
                            call.respond(HttpStatusCode.NotFound, "Track not found")
                        } else {
                            call.respond(track)
                        }
                    }

                    // Stream audio file with full HTTP Range (seeking) support
                    get("/tracks/{id}/stream") {
                        val id = call.parameters["id"]?.toLongOrNull()
                        if (id == null) {
                            call.respond(HttpStatusCode.BadRequest, "Invalid track ID")
                            return@get
                        }
                        val track = database.trackDao().getTrackById(id)
                        if (track == null) {
                            call.respond(HttpStatusCode.NotFound, "Track not found")
                            return@get
                        }

                        val filePath = track.path
                        val file = File(filePath)
                        if (!file.exists() || !file.isFile) {
                            call.respond(HttpStatusCode.NotFound, "Audio file not found on device storage")
                            return@get
                        }

                        val fileLength = file.length()
                        val rangeHeader = call.request.headers[HttpHeaders.Range]

                        // Inform client that range requests are supported
                        call.response.headers.append(HttpHeaders.AcceptRanges, "bytes")

                        val mimeType = track.mime_type ?: when (file.extension.lowercase()) {
                            "mp3" -> "audio/mpeg"
                            "flac" -> "audio/flac"
                            "m4a", "mp4" -> "audio/mp4"
                            "wav" -> "audio/wav"
                            "ogg" -> "audio/ogg"
                            else -> "audio/mpeg"
                        }

                        if (rangeHeader == null) {
                            call.response.headers.append(HttpHeaders.ContentLength, fileLength.toString())
                            call.respondFile(file)
                        } else {
                            val rangeValue = rangeHeader.removePrefix("bytes=").trim()
                            val parts = rangeValue.split("-")
                            val start = parts[0].toLongOrNull() ?: 0L
                            val end = if (parts.size > 1 && parts[1].isNotEmpty()) {
                                parts[1].toLongOrNull() ?: (fileLength - 1)
                            } else {

                                fileLength - 1
                            }

                            if (start >= fileLength || start > end) {
                                call.respond(HttpStatusCode.RequestedRangeNotSatisfiable)
                                return@get
                            }

                            val contentLength = end - start + 1

                            call.response.headers.append(HttpHeaders.ContentRange, "bytes $start-$end/$fileLength")
                            call.response.headers.append(HttpHeaders.ContentLength, contentLength.toString())
                            call.respondOutputStream(
                                status = HttpStatusCode.PartialContent,
                                contentType = ContentType.parse(mimeType)
                            ) {
                                RandomAccessFile(file, "r").use { raf ->
                                    raf.seek(start)
                                    val buffer = ByteArray(8192)
                                    var bytesLeft = contentLength
                                    while (bytesLeft > 0) {
                                        val read = raf.read(buffer, 0, minOf(buffer.size.toLong(), bytesLeft).toInt())
                                        if (read == -1) break
                                        write(buffer, 0, read)
                                        bytesLeft -= read
                                    }
                                }
                            }
                        }
                    }

                    get("/albums") {
                        val albums = database.albumDao().getAllAlbumsList()
                        call.respond(albums)
                    }

                    get("/artists") {
                        val artists = database.artistDao().getAllArtistsList()
                        call.respond(artists)
                    }
                }

                get("/") {
                    call.respondText("Natal Local Music Streaming Server is running!")
                }
            }
        }.start(wait = false)
    }

    fun stop() {
        server?.stop(1000L, 2000L)
        server = null
    }
}
