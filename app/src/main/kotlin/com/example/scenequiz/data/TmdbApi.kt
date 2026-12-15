package com.example.scenequiz.data

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class MoviePage(
  val page: Int = 1,
  val results: List<MovieSummary> = emptyList(),
  @SerialName("total_pages") val totalPages: Int = 1,
)

@Serializable
data class MovieSummary(
  val id: Int,
  val title: String = "",
  @SerialName("release_date") val releaseDate: String? = null,
  @SerialName("backdrop_path") val backdropPath: String? = null,
) {
  val year: String?
    get() = releaseDate?.take(4)?.takeIf { it.length == 4 }

  val displayTitle: String
    get() = year?.let { "$title ($it)" } ?: title
}

@Serializable
data class MovieImages(val backdrops: List<ImageInfo> = emptyList())

@Serializable
data class ImageInfo(
  @SerialName("file_path") val filePath: String,
  @SerialName("iso_639_1") val language: String? = null,
)

class TmdbException(val code: Int, message: String) : Exception(message)

/**
 * Minimal TMDB v3 client. [credential] is either a v3 API key (sent as `api_key`) or a v4 read
 * access token (a JWT starting with "eyJ", sent as a Bearer header).
 */
class TmdbApi(private val credential: String) {
  private val json = Json { ignoreUnknownKeys = true }
  private val isBearer = credential.startsWith("eyJ")

  suspend fun discoverPopular(page: Int): MoviePage =
    json.decodeFromString(
      get(
        "discover/movie",
        mapOf(
          "sort_by" to "vote_count.desc",
          "include_adult" to "false",
          "language" to "en-US",
          "page" to page.toString(),
        ),
      )
    )

  /** Backdrops with no language: these are plain stills without title text on them. */
  suspend fun images(movieId: Int): MovieImages =
    json.decodeFromString(get("movie/$movieId/images", mapOf("include_image_language" to "null")))

  suspend fun search(query: String): MoviePage =
    json.decodeFromString(
      get("search/movie", mapOf("query" to query, "include_adult" to "false", "language" to "en-US"))
    )

  private suspend fun get(path: String, params: Map<String, String>): String =
    withContext(Dispatchers.IO) {
      val query =
        buildList {
            params.forEach { (k, v) -> add("$k=${URLEncoder.encode(v, "UTF-8")}") }
            if (!isBearer) add("api_key=${URLEncoder.encode(credential, "UTF-8")}")
          }
          .joinToString("&")
      val conn = URL("$BASE_URL$path?$query").openConnection() as HttpURLConnection
      try {
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("Accept", "application/json")
        if (isBearer) conn.setRequestProperty("Authorization", "Bearer $credential")
        val code = conn.responseCode
        if (code !in 200..299) {
          val reason = if (code == 401) "TMDB rejected the API key (401)" else "TMDB request failed ($code)"
          throw TmdbException(code, reason)
        }
        conn.inputStream.bufferedReader().use { it.readText() }
      } finally {
        conn.disconnect()
      }
    }

  companion object {
    private const val BASE_URL = "https://api.themoviedb.org/3/"

    fun imageUrl(path: String, size: String = "w1280"): String = "https://image.tmdb.org/t/p/$size$path"
  }
}
