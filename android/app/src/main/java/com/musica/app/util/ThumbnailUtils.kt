package com.musica.app.util

object ThumbnailUtils {

    /**
     * Upgrades YouTube (i.ytimg.com) and YouTube Music (lh3.googleusercontent.com)
     * thumbnail URLs to high resolution.
     */
    fun toHighRes(url: String?, videoId: String? = null, targetSizePx: Int = 720): String? {
        val raw = url?.trim().orEmpty()

        // 1. YouTube Music square artwork (lh3.googleusercontent.com/...=w120-h120-l90-rj)
        if (raw.contains("googleusercontent.com")) {
            return raw.replace(
                Regex("""=w\d+-h\d+[^&\s]*"""),
                "=w$targetSizePx-h$targetSizePx-l95-rj"
            )
        }

        // 2. Standard YouTube video thumbnails (i.ytimg.com/vi/<id>/default.jpg, mqdefault, hqdefault)
        val extractedId = videoId?.takeIf { it.isNotBlank() }
            ?: Regex("""(?:vi|vi_webp)/([A-Za-z0-9_-]{11})/""").find(raw)?.groupValues?.getOrNull(1)

        if (!extractedId.isNullOrBlank() && (raw.isBlank() || raw.contains("ytimg.com"))) {
            return "https://i.ytimg.com/vi/$extractedId/maxresdefault.jpg"
        }

        return raw.ifBlank { null }
    }

    /**
     * Fallback URL if maxresdefault.jpg returns 404 on older/topic tracks.
     */
    fun fallbackUrl(videoId: String): String {
        return "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
    }
}