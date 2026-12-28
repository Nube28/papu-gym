package com.momez.papugym.data.remote

import com.momez.papugym.BuildConfig
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClientFactory {

    fun create(configStore: ServerConfigStore): PapuGymApi {
        val dynamicHostAndAuthInterceptor = Interceptor { chain ->
            val original = chain.request()
            val targetBase = configStore.getBaseUrl().toHttpUrlOrNull()

            val updatedUrl = if (targetBase != null) {
                original.url.newBuilder()
                    .scheme(targetBase.scheme)
                    .host(targetBase.host)
                    .port(targetBase.port)
                    .build()
            } else {
                original.url
            }

            val request = original.newBuilder()
                .url(updatedUrl)
                .header("X-API-Key", configStore.getApiKey())
                .build()

            chain.proceed(request)
        }

        val clientBuilder = OkHttpClient.Builder()
            .addInterceptor(dynamicHostAndAuthInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)

        if (BuildConfig.DEBUG) {
            clientBuilder.addInterceptor(
                HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                }
            )
        }

        return Retrofit.Builder()
            .baseUrl("https://placeholder.local/")
            .client(clientBuilder.build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(PapuGymApi::class.java)
    }
}
