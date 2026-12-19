package kz.airwindow.data.platform

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kz.airwindow.di.IoDispatcher
import kz.airwindow.domain.repository.MapLinkResolver
import kz.airwindow.domain.usecase.place.MapLinkParser
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OkHttpMapLinkResolver @Inject constructor(
    okHttpClient: OkHttpClient,
    @IoDispatcher private val io: CoroutineDispatcher,
) : MapLinkResolver {

    private val client: OkHttpClient = okHttpClient.newBuilder()
        .followRedirects(true)
        .followSslRedirects(true)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    override suspend fun expand(url: String): Result<String> = withContext(io) {
        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "AirWindow/1.0 (Android)")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val finalUrl = response.request.url.toString()
                if (MapLinkParser.parse(finalUrl) != null) return@use finalUrl
                val body = runCatching {
                    val peek = response.body?.source()?.peek() ?: return@runCatching ""
                    peek.request(BODY_LIMIT)
                    peek.buffer.readUtf8(minOf(BODY_LIMIT, peek.buffer.size))
                }.getOrNull().orEmpty()
                AT_REGEX.find(body)?.value
                    ?: M_REGEX.find(body)?.value?.let { "https://2gis.kz/?$it" }
                    ?: finalUrl
            }
        }
    }

    private companion object {
        const val BODY_LIMIT = 200L * 1024
        val AT_REGEX = Regex("""@-?\d+\.\d+,-?\d+\.\d+""")
        val M_REGEX = Regex("""m=-?\d+\.\d+(?:%2C|,)-?\d+\.\d+""", RegexOption.IGNORE_CASE)
    }
}
