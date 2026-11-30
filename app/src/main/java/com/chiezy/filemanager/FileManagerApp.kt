package com.chiezy.filemanager

import android.app.Application
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder
import com.chiezy.filemanager.data.billing.BillingManager
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.ui.theme.syncSystemNightMode

class FileManagerApp : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        syncSystemNightMode(this, ThemePreferences.getInstance(this).getCachedThemeConfig().themeMode)
        BillingManager.initialize(this)
    }

    override fun newImageLoader(context: android.content.Context): ImageLoader {
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("coil_thumb_cache"))
                    .maxSizeBytes(64L * 1024 * 1024)
                    .build()
            }
            .crossfade(false)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .build()
    }
}
