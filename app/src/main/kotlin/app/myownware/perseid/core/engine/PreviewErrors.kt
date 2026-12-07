package app.myownware.perseid.core.engine

internal fun classifyPreviewError(
    message: String,
    host: String? = null,
): PreviewError {
    val text = message.lowercase()
    val signIn = listOf("private", "sign in", "log in", "logged-in", "login required", "members-only")
    return when {
        listOf(
            "name resolution",
            "no route to host",
            "network is unreachable",
            "unable to resolve host",
            "no internet",
            "nodename nor servname",
            "no address associated with hostname",
        ).any(text::contains) -> PreviewError.Offline

        listOf("unsupported url", "no suitable extractor").any(text::contains) -> PreviewError.Unsupported

        signIn.any(text::contains) -> if (isInstagram(host)) PreviewError.InstagramSignIn else PreviewError.SignIn

        // yt-dlp adds this to errors it did not expect, which usually means the site changed.
        "please report this issue" in text -> PreviewError.SiteChanged

        listOf("404", "not found", "has been removed", "no longer available", "video unavailable")
            .any(text::contains) -> PreviewError.NotFound

        else -> PreviewError.Unknown
    }
}

private fun isInstagram(host: String?): Boolean {
    val domain = host?.lowercase()
    return domain == "instagram.com" || domain?.endsWith(".instagram.com") == true || domain == "instagr.am"
}
