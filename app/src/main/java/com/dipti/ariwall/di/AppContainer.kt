package com.dipti.ariwall.di

import android.content.Context
import com.dipti.ariwall.data.cache.CoilImageLoaderFactory
import com.dipti.ariwall.data.cache.OriginalImageCache
import com.dipti.ariwall.data.cache.ThumbnailPaletteAnalyzer
import com.dipti.ariwall.data.local.AriWallDatabase
import com.dipti.ariwall.data.local.UserPreferencesRepository
import com.dipti.ariwall.data.media.MediaStoreSaver
import com.dipti.ariwall.data.media.WallpaperApplier
import com.dipti.ariwall.data.media.WallpaperShareHelper
import com.dipti.ariwall.data.remote.AlbumScraperRepository
import com.dipti.ariwall.data.remote.GitHubUpdateChecker
import com.dipti.ariwall.data.remote.ToggleableDns
import com.dipti.ariwall.data.remote.UnifiedWallpaperRepository
import com.dipti.ariwall.data.remote.providers.BackieeProvider
import com.dipti.ariwall.data.remote.providers.GitHubRepoProvider
import com.dipti.ariwall.data.remote.providers.GooglePhotosWallpaperProvider
import com.dipti.ariwall.data.remote.providers.PexelsProvider
import com.dipti.ariwall.data.remote.providers.UnsplashProvider
import com.dipti.ariwall.data.remote.providers.WallhavenProvider
import com.dipti.ariwall.data.remote.providers.WallpaperProvider
import com.dipti.ariwall.data.sync.ForegroundAutoSyncController
import com.dipti.ariwall.data.sync.RotationQueue
import com.dipti.ariwall.data.sync.WallpaperRotationEngine
import com.dipti.ariwall.data.taste.TasteRepository
import com.dipti.ariwall.data.taste.WallpaperFeedback
import com.dipti.ariwall.domain.model.WallpaperSource
import com.dipti.ariwall.domain.repository.WallpaperRepository
import com.dipti.ariwall.domain.usecase.ApplyWallpaperUseCase
import com.dipti.ariwall.domain.usecase.ClearCacheUseCase
import com.dipti.ariwall.domain.usecase.DownloadWallpaperUseCase
import com.dipti.ariwall.domain.usecase.GetWallpapersUseCase
import com.dipti.ariwall.domain.usecase.ShareWallpaperUseCase
import com.dipti.ariwall.domain.usecase.SyncAlbumUseCase
import com.dipti.ariwall.domain.usecase.ToggleFavoriteUseCase
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.map
import okhttp3.OkHttpClient

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val toggleableDns: ToggleableDns by lazy {
        ToggleableDns(initiallyEnabled = false)
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(toggleableDns)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    val editedWallpapersDir: File by lazy {
        File(appContext.cacheDir, "edited_wallpapers")
    }

    val database: AriWallDatabase by lazy {
        AriWallDatabase.create(appContext)
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }

    val imageLoaderFactory: CoilImageLoaderFactory by lazy {
        CoilImageLoaderFactory(appContext, okHttpClient)
    }

    val originalImageCache: OriginalImageCache by lazy {
        OriginalImageCache(
            cacheDir = imageLoaderFactory.originalsRawDir,
            okHttpClient = okHttpClient,
        )
    }

    val gitHubUpdateChecker: GitHubUpdateChecker by lazy {
        GitHubUpdateChecker(
            context = appContext,
            okHttpClient = okHttpClient,
        )
    }

    val wallpaperRepository: WallpaperRepository by lazy {
        AlbumScraperRepository(
            okHttpClient = okHttpClient,
            wallpaperDao = database.wallpaperDao(),
            wallpaperAlbumDao = database.wallpaperAlbumDao(),
            preferencesRepository = userPreferencesRepository,
        )
    }

    val wallpaperProviders: List<WallpaperProvider> by lazy {
        listOf(
            GooglePhotosWallpaperProvider(wallpaperRepository),
            WallhavenProvider(okHttpClient),
            UnsplashProvider(okHttpClient),
            PexelsProvider(okHttpClient),
            BackieeProvider(okHttpClient),
            GitHubRepoProvider(
                source = WallpaperSource.GITHUB_DHARMX,
                owner = "dharmx",
                repo = "walls",
                okHttpClient = okHttpClient,
                treeCacheDao = database.gitHubTreeCacheDao(),
            ),
            GitHubRepoProvider(
                source = WallpaperSource.GITHUB_MAKCCR,
                owner = "makccr",
                repo = "wallpapers",
                okHttpClient = okHttpClient,
                treeCacheDao = database.gitHubTreeCacheDao(),
            ),
            GitHubRepoProvider(
                source = WallpaperSource.GITHUB_MILES,
                owner = "MilesCorporate",
                repo = "The-Wallpaper-Collection",
                okHttpClient = okHttpClient,
                treeCacheDao = database.gitHubTreeCacheDao(),
            ),
        )
    }

    val unifiedWallpaperRepository: UnifiedWallpaperRepository by lazy {
        UnifiedWallpaperRepository(
            providers = wallpaperProviders,
            wallpaperDao = database.wallpaperDao(),
            preferencesRepository = userPreferencesRepository,
            okHttpClient = okHttpClient,
        )
    }

    val thumbnailPaletteAnalyzer: ThumbnailPaletteAnalyzer by lazy {
        ThumbnailPaletteAnalyzer(
            appContext = appContext,
            thumbnailImageLoader = imageLoaderFactory.thumbnailImageLoader,
            wallpaperRepository = wallpaperRepository,
        )
    }

    val tasteRepository: TasteRepository by lazy {
        TasteRepository(
            dao = database.tasteDao(),
            isLearningEnabled = { userPreferencesRepository.getCurrentSettings().learnTasteEnabled },
        )
    }

    val wallpaperFeedback: WallpaperFeedback by lazy {
        WallpaperFeedback(
            context = appContext,
            preferences = userPreferencesRepository,
            wallpaperRepository = wallpaperRepository,
            tasteRepository = tasteRepository,
        )
    }

    val wallpaperRotationEngine: WallpaperRotationEngine by lazy {
        WallpaperRotationEngine(
            preferences = userPreferencesRepository,
            wallpaperRepository = wallpaperRepository,
            tasteRepository = tasteRepository,
            originalImageCache = originalImageCache,
            analyzer = thumbnailPaletteAnalyzer,
            applyWallpaper = applyWallpaperUseCase,
            queue = RotationQueue(File(appContext.noBackupFilesDir, "auto_rotate")),
            isPhone = appContext.resources.configuration.smallestScreenWidthDp < 600,
        )
    }

    val foregroundAutoSyncController: ForegroundAutoSyncController by lazy {
        ForegroundAutoSyncController(
            wallpaperRepository = wallpaperRepository,
            intervalMinutesFlow = userPreferencesRepository.settingsFlow.map {
                it.foregroundSyncIntervalMinutes
            },
        )
    }

    private val wallpaperApplier: WallpaperApplier by lazy {
        WallpaperApplier(appContext)
    }

    private val mediaStoreSaver: MediaStoreSaver by lazy {
        MediaStoreSaver(appContext)
    }

    private val wallpaperShareHelper: WallpaperShareHelper by lazy {
        WallpaperShareHelper(
            context = appContext,
            sharedDir = imageLoaderFactory.sharedWallpapersDir,
        )
    }

    val syncAlbumUseCase: SyncAlbumUseCase by lazy { SyncAlbumUseCase(wallpaperRepository) }
    val getWallpapersUseCase: GetWallpapersUseCase by lazy { GetWallpapersUseCase(wallpaperRepository) }
    val toggleFavoriteUseCase: ToggleFavoriteUseCase by lazy { 
        ToggleFavoriteUseCase(wallpaperRepository, onToggled = { wallpaperFeedback.onFavoriteToggled(it) })
    }
    val applyWallpaperUseCase: ApplyWallpaperUseCase by lazy { ApplyWallpaperUseCase(wallpaperApplier) }
    val downloadWallpaperUseCase: DownloadWallpaperUseCase by lazy { DownloadWallpaperUseCase(mediaStoreSaver) }
    val shareWallpaperUseCase: ShareWallpaperUseCase by lazy { ShareWallpaperUseCase(wallpaperShareHelper) }
    val clearCacheUseCase: ClearCacheUseCase by lazy { ClearCacheUseCase(imageLoaderFactory) }
}
