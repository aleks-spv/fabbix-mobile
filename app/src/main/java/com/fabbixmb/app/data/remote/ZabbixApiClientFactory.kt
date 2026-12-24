package com.fabbixmb.app.data.remote

import android.annotation.SuppressLint
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

@Singleton
class ZabbixApiClientFactory @Inject constructor(private val json: Json) {
    private val services = ConcurrentHashMap<Pair<String, Boolean>, ZabbixApiService>()

    private val strictClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    // Used only for servers where the user ticked "Ignore SSL"; shares the pool and threads of the strict one.
    private val trustAllClient by lazy {
        val trustAll = TrustAllManager()
        val ssl = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustAll), SecureRandom()) }
        strictClient.newBuilder()
            .sslSocketFactory(ssl.socketFactory, trustAll)
            .hostnameVerifier { _, _ -> true }
            .build()
    }

    fun createService(baseUrl: String, ignoreSsl: Boolean): ZabbixApiService =
        services.getOrPut(baseUrl to ignoreSsl) {
            Retrofit.Builder()
                .client(if (ignoreSsl) trustAllClient else strictClient)
                .baseUrl(baseUrl.trimEnd('/') + "/")
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(ZabbixApiService::class.java)
        }
}

@SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
private class TrustAllManager : X509TrustManager {
    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}
