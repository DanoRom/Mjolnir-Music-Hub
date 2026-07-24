package com.mjolnir.musicplayer.di

import com.mjolnir.musicplayer.data.albumart.MusicBrainzApi
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.Interceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    // MusicBrainz requires a descriptive, contactable User-Agent.
    private const val USER_AGENT = "MjolnirMusicPlayer/1.0.0 ( https://github.com/danorom/mj-lnir_music-player )"
    private const val MUSICBRAINZ_BASE = "https://musicbrainz.org/"

    @Provides
    @Singleton
    fun provideOkHttp(): OkHttpClient {
        val uaInterceptor = Interceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", USER_AGENT)
                .build()
            chain.proceed(request)
        }
        return OkHttpClient.Builder()
            .addInterceptor(uaInterceptor)
            .build()
    }

    @Provides
    @Singleton
    fun provideMoshi(): Moshi =
        Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

    @Provides
    @Singleton
    fun provideMusicBrainzApi(client: OkHttpClient, moshi: Moshi): MusicBrainzApi =
        Retrofit.Builder()
            .baseUrl(MUSICBRAINZ_BASE)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(MusicBrainzApi::class.java)
}
