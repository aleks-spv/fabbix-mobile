package com.fabbixmb.app.domain.model

enum class CacheKind { PROBLEMS, HOSTS }

/** Last known server data; [updatedAt] is epoch millis of the sync that fetched it. */
data class Cached<T>(val items: List<T>, val updatedAt: Long)
