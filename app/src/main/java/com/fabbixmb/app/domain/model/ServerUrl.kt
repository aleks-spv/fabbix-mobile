package com.fabbixmb.app.domain.model

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Accepts what users really type: no scheme, trailing slashes, a pasted API path. Null when it is not a URL. */
fun normalizeServerUrl(raw: String): String? {
    val url = raw.trim().trimEnd('/').removeSuffix("/api_jsonrpc.php").trimEnd('/')
    if (url.isEmpty()) return null
    val withScheme = if ("://" in url) url else "https://$url"
    return withScheme.takeIf { it.toHttpUrlOrNull() != null }
}
