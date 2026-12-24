package com.fabbixmb.app.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class Host(
    val hostId: String,
    val technicalName: String,
    val visibleName: String,
    val enabled: Boolean,
    val availability: HostAvailability,
    val interfaces: List<HostInterface> = emptyList(),
    val groups: List<String> = emptyList(),
    val templates: List<String> = emptyList(),
    val macros: List<HostMacro> = emptyList(),
    /** Proxy name, or null when the Zabbix server monitors the host itself. */
    val proxy: String? = null
) {
    val address: String get() = interfaces.firstOrNull()?.address.orEmpty()
}

@Serializable
data class HostMacro(val macro: String, val value: String)

@Serializable
enum class HostAvailability(val id: Int) {
    UNKNOWN(0), AVAILABLE(1), UNAVAILABLE(2);

    companion object {
        fun fromId(id: Int) = entries.firstOrNull { it.id == id } ?: UNKNOWN

        /** One failing check makes the host unavailable, like the red icon in the Zabbix UI. */
        fun combine(all: List<HostAvailability>) = when {
            UNAVAILABLE in all -> UNAVAILABLE
            AVAILABLE in all -> AVAILABLE
            else -> UNKNOWN
        }
    }
}

@Serializable
data class HostInterface(
    val ip: String,
    val dns: String,
    val port: String = "",
    val type: Int = 0
) {
    val address: String get() = ip.ifEmpty { dns }
    val typeName: String
        get() = when (type) {
            1 -> "Agent"
            2 -> "SNMP"
            3 -> "IPMI"
            4 -> "JMX"
            else -> "IP"
        }
}
