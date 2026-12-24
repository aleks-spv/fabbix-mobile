@file:Suppress("DEPRECATION")

package com.fabbixmb.app.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.Lazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.crypto.AEADBadTagException
import javax.inject.Inject
import javax.inject.Singleton

/** Passwords and API tokens. Keystore crypto is slow, so every access leaves the main thread. */
@Singleton
class SecurePreferences @Inject constructor(private val prefs: Lazy<SharedPreferences>) {

    suspend fun getPassword(serverId: Int): String? = io { getString("pwd_$serverId", null) }

    suspend fun savePassword(serverId: Int, password: String) =
        io { edit { putString("pwd_$serverId", password) } }

    suspend fun clearPassword(serverId: Int) = io { edit { remove("pwd_$serverId") } }

    suspend fun getToken(serverId: Int): String? = io { getString("token_$serverId", null) }

    suspend fun saveToken(serverId: Int, token: String) =
        io { edit { putString("token_$serverId", token) } }

    suspend fun clearToken(serverId: Int) = io { edit { remove("token_$serverId") } }

    private suspend fun <T> io(block: SharedPreferences.() -> T): T =
        withContext(Dispatchers.IO) { prefs.get().block() }
}

// shortcut: EncryptedSharedPreferences is deprecated but holds users' saved passwords;
// replace it together with a migration that re-encrypts them.
fun openEncryptedPreferences(context: Context): SharedPreferences {
    fun open() = EncryptedSharedPreferences.create(
        context,
        SECURE_PREFS,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
    return try {
        open()
    } catch (_: AEADBadTagException) {
        // The file came from another device and its key did not: nobody can decrypt it any more.
        context.deleteSharedPreferences(SECURE_PREFS)
        open()
    }
}

private const val SECURE_PREFS = "secure_prefs"
