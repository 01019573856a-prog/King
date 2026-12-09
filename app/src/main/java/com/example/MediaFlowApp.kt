package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.AppPreferences
import com.example.data.local.MediaFlowDatabase
import com.example.data.repository.DownloadRepository
import com.example.network.LinkAnalyzer
import com.example.network.WebVideoSearcher
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.io.File
import java.util.concurrent.TimeUnit

class MediaFlowApp : Application(), ImageLoaderFactory {

    val database: MediaFlowDatabase by lazy { MediaFlowDatabase.getInstance(this) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }

    @Volatile
    var isAdBlockEnabledRuntime: Boolean = true

    private val sharedConnectionPool: ConnectionPool by lazy {
        ConnectionPool(16, 5, TimeUnit.MINUTES)
    }

    val okHttpClient: OkHttpClient by lazy {
        val dispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        }
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(sharedConnectionPool)
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .addInterceptor(com.example.network.AdBlockerInterceptor { isAdBlockEnabledRuntime })
            .cache(Cache(File(cacheDir, "http_meta_cache"), 16L * 1024 * 1024))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val downloadOkHttpClient: OkHttpClient by lazy {
        val dispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        }
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(sharedConnectionPool)
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val linkAnalyzer: LinkAnalyzer by lazy { LinkAnalyzer(okHttpClient) }
    val webVideoSearcher: WebVideoSearcher by lazy { WebVideoSearcher(okHttpClient) }

    val repository: DownloadRepository by lazy {
        DownloadRepository(
            context = this,
            downloadDao = database.downloadDao(),
            bookmarkDao = database.bookmarkDao(),
        )
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "image_cache"))
                    .maxSizeBytes(64L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val downloadsChannel = NotificationChannel(
                CHANNEL_DOWNLOADS,
                getString(R.string.notif_channel_downloads),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notif_channel_downloads_desc)
                setShowBadge(false)
            }

            val completedChannel = NotificationChannel(
                CHANNEL_COMPLETED,
                getString(R.string.notif_channel_completed),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = getString(R.string.notif_channel_completed_desc)
            }

            manager.createNotificationChannels(listOf(downloadsChannel, completedChannel))
        }
    }

    companion object {
        const val CHANNEL_DOWNLOADS = "mediaflow_downloads"
        const val CHANNEL_COMPLETED = "mediaflow_completed"
    }
}
