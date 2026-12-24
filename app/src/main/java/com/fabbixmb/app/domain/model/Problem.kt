package com.fabbixmb.app.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
data class ProblemTag(val tag: String, val value: String = "")

@Serializable
data class ProblemHost(
    val hostId: String,
    val name: String,
    val address: String = "",
    val availability: HostAvailability = HostAvailability.UNKNOWN,
    val groups: List<String> = emptyList()
)

@Immutable
@Serializable
data class Problem(
    val eventId: String,
    val name: String,
    val severity: Severity,
    val acknowledged: Boolean,
    val clock: Long,
    val opdata: String = "",
    val hosts: List<ProblemHost> = emptyList(),
    val tags: List<ProblemTag> = emptyList()
)
