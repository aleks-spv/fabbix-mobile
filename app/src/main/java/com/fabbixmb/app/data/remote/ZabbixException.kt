package com.fabbixmb.app.data.remote

/** An error the Zabbix API itself returned. */
class ZabbixException(val code: Int, message: String, val detail: String) :
    Exception(detail.ifEmpty { message }) {

    // -32602 means both "bad token" and "bad parameter", and the text is translated by the server.
    // Parameter errors always quote a path such as "/output/1", which tells them apart.
    val isAuthError: Boolean
        get() = AUTH_TEXT.containsMatchIn(detail) || (code == INVALID_PARAMS && "\"/" !in detail)

    private companion object {
        const val INVALID_PARAMS = -32602
        val AUTH_TEXT = Regex("re-login|session terminated|not authori[sz]ed", RegexOption.IGNORE_CASE)
    }
}

/** No valid session and no working saved password: the user has to sign in. */
class AuthRequiredException(message: String? = null) : Exception(message)
