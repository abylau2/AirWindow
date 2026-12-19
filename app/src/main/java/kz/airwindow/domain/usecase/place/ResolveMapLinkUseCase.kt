package kz.airwindow.domain.usecase.place

import kz.airwindow.domain.model.Coordinates
import kz.airwindow.domain.repository.MapLinkResolver
import javax.inject.Inject

class ResolveMapLinkUseCase @Inject constructor(
    private val resolver: MapLinkResolver,
) {
    suspend operator fun invoke(text: String): Result<Coordinates> {
        val trimmed = text.trim()
        MapLinkParser.parse(trimmed)?.let { return Result.success(it) }
        val url = extractUrl(trimmed)
            ?: return Result.failure(IllegalArgumentException("unsupported link"))
        val expanded = resolver.expand(url).getOrElse { return Result.failure(it) }
        val coords = MapLinkParser.parse(expanded)
            ?: return Result.failure(IllegalArgumentException("unsupported link"))
        return Result.success(coords)
    }

    private fun extractUrl(text: String): String? {
        val m = Regex("""https?://\S+""", RegexOption.IGNORE_CASE).find(text)?.value
        if (m != null) return m
        val lower = text.lowercase()
        val short = listOf("go.2gis.com", "2gis.kz/", "maps.app.goo.gl", "goo.gl/maps", "yandex.")
        return if (!text.contains(' ') && short.any { it in lower }) "https://$text" else null
    }
}
