package io.github.aedev.flow.data.update

import android.app.Application
import com.google.common.truth.Truth.assertThat
import io.github.aedev.flow.data.local.LocalDataManager
import io.mockk.mockk
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class UpdateRepositoryTest {
    @Test
    fun `release endpoint follows the selected channel`() {
        assertThat(releaseApiUrl(isNightly = false)).isEqualTo("https://api.github.com/repos/Masthan008/OpenTube/releases/latest")
        assertThat(releaseApiUrl(isNightly = true)).isEqualTo("https://api.github.com/repos/Masthan008/OpenTube/releases/tags/nightly")
    }

    @Test
    fun `fetch maps a newer release and requests GitHub json`() {
        var request: Request? = null
        val repository =
            repository { received ->
                request = received
                response(received, 200, releaseJson)
            }

        val result = kotlinx.coroutines.runBlocking { repository.fetch() }

        assertThat(request?.url.toString()).isEqualTo(releaseApiUrl(isNightly = false))
        assertThat(request?.header("Accept")).isEqualTo("application/vnd.github+json")
        assertThat(result?.tag).isEqualTo("v999.0.0")
        assertThat(result?.apk?.name).isEqualTo("flow.apk")
        assertThat(repository.latest.value).isEqualTo(result)
    }

    @Test
    fun `fetch exposes the HTTP status when GitHub rejects the request`() {
        val repository = repository { request -> response(request, 403, "{\"message\":\"API rate limit exceeded\"}") }

        val failure = runCatching { kotlinx.coroutines.runBlocking { repository.fetch() } }.exceptionOrNull()

        assertThat(failure).isInstanceOf(java.io.IOException::class.java)
        assertThat(failure?.message).contains("403")
        assertThat(repository.latest.value).isNull()
    }

    @Test
    fun `fetch reports malformed release json as a failure`() {
        val repository = repository { request -> response(request, 200, "not json") }

        val failure = runCatching { kotlinx.coroutines.runBlocking { repository.fetch() } }.exceptionOrNull()

        assertThat(failure).isNotNull()
        assertThat(repository.latest.value).isNull()
    }

    @Test
    fun `a failed launch check can be retried`() {
        var attempts = 0
        val repository =
            repository {
                attempts++
                if (attempts == 1) {
                    response(it, 503, "unavailable")
                } else {
                    response(it, 200, releaseJson)
                }
            }

        val first = kotlinx.coroutines.runBlocking { repository.releaseForLaunch() }
        val second = kotlinx.coroutines.runBlocking { repository.releaseForLaunch() }

        assertThat(first).isNull()
        assertThat(second?.tag).isEqualTo("v999.0.0")
        assertThat(attempts).isEqualTo(2)
    }

    @Test
    fun `a valid release without a compatible apk is not offered as an update`() {
        val repository =
            repository { request ->
                response(request, 200, releaseJson.replace("flow.apk", "flow-foss.apk"))
            }

        val result = kotlinx.coroutines.runBlocking { repository.fetch() }

        assertThat(result?.version).isEqualTo("999.0.0")
        assertThat(result?.apk).isNull()
    }

    private fun repository(respond: (Request) -> Response): UpdateRepository =
        UpdateRepository(
            client = OkHttpClient.Builder().addInterceptor(Interceptor { chain -> respond(chain.request()) }).build(),
            dataManager = mockk(relaxed = true),
        )

    private fun response(
        request: Request,
        status: Int,
        body: String,
    ): Response =
        Response
            .Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message("test")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()

    private companion object {
        val releaseJson =
            """
            {"tag_name":"v999.0.0","body":"Release notes","html_url":"https://github.com/Masthan008/OpenTube/releases/tag/v999.0.0",
             "published_at":"2026-12-01T10:00:00Z",
             "assets":[{"name":"flow.apk","browser_download_url":"https://example.test/flow.apk","size":100}]}
            """.trimIndent()
    }
}
