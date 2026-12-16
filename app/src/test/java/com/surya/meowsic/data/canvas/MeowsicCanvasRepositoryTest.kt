package com.surya.meowsic.data.canvas

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Test

class MeowsicCanvasRepositoryTest {

    private val id = "A".repeat(22)
    private val goodJson = """{"trackId":"$id","videoUrl":"https://canvaz.scdn.co/clip.mp4?x=1&y=2"}"""

    private fun fakeClient(reply: (Request) -> Pair<Int, String>): OkHttpClient =
        canvasHttpClient.newBuilder().addInterceptor { chain ->
            val req = chain.request()
            val (code, body) = reply(req)
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("fixture")
                .header("Retry-After", "23")
                .body(body.toResponseBody())
                .build()
        }.build()

    @Test
    fun preservesThinkIndieReleaseTagFirst() {
        val cases = listOf(
            """Aasa Kooda (From "Think Indie")""",
            """Radhimaa [From "Think Indie"] (feat. Sai Smriti)""",
            """Aeroplane – From "Think Indie"""",
            """Aeroplane - From "Think Indie"""",
        )
        for (raw in cases) {
            val titles = MeowsicCanvasRepository.buildLookupTitles(raw)
            check(titles.first().contains("""- From "Think Indie"""")) {
                "Expected release-preserving title first, got: $titles"
            }
            check(titles.last() != titles.first())
        }
    }

    @Test
    fun keepsBilingualFallbackAfterFullTitle() {
        val titles = MeowsicCanvasRepository.buildLookupTitles("死ぬのがいいわ - Shinunoga E-Wa")
        check(titles.first() == "死ぬのがいいわ - Shinunoga E-Wa")
        check("Shinunoga E-Wa" in titles)
    }

    @Test
    fun sendsCleanEncodedQueryWithNoAuthHeaders() = runBlocking {
        val http = fakeClient { req ->
            check(req.url.host == "artwork.boidu.dev")
            check(req.header("Cookie") == null && req.header("Authorization") == null)
            check(req.url.queryParameter("s") == """Aasa Kooda - From "Think Indie"""")
            check(req.url.queryParameter("a") == "Sai Abhyankkar")
            200 to goodJson
        }
        val res = MeowsicCanvasRepository.lookupSpotifyCanvas(
            titles = MeowsicCanvasRepository.buildLookupTitles("""Aasa Kooda (From "Think Indie")"""),
            artist = "Sai Abhyankkar",
            http = http,
        )
        val hit = res as CanvasLookupResult.Found
        check(hit.media.videoUrl.endsWith("?x=1&y=2"))
    }

    @Test
    fun retriesMissesAndStopsOn429OrBadHost() = runBlocking {
        var calls = 0
        val retryClient = fakeClient {
            calls++
            200 to if (calls == 1) """{"error":"No matching tracks found"}""" else goodJson
        }
        val found = MeowsicCanvasRepository.lookupSpotifyCanvas(
            titles = listOf("""Radhimaa - From "Think Indie"""", "Radhimaa"),
            artist = "Sai Abhyankkar",
            http = retryClient,
        )
        check(found is CanvasLookupResult.Found && calls == 2)

        val blocked = MeowsicCanvasRepository.lookupSpotifyCanvas(
            titles = listOf("Radhimaa"),
            artist = "Sai Abhyankkar",
            http = fakeClient { 429 to "{}" },
        )
        check(blocked == CanvasLookupResult.Failed("http_429", 23L))

        val badHost = MeowsicCanvasRepository.lookupSpotifyCanvas(
            titles = listOf("Radhimaa"),
            artist = "Sai Abhyankkar",
            http = fakeClient { 200 to goodJson.replace("scdn.co", "scdn.co.evil") },
        )
        check(badHost == CanvasLookupResult.Failed("media_url"))
    }
}
