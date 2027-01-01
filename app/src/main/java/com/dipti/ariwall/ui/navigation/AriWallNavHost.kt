package com.dipti.ariwall.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dipti.ariwall.di.AppContainer
import com.dipti.ariwall.domain.model.WallpaperCategory
import com.dipti.ariwall.ui.categories.CategoriesScreen
import com.dipti.ariwall.ui.categories.CategoriesViewModel
import com.dipti.ariwall.ui.categories.CategoryDetailScreen
import com.dipti.ariwall.ui.categories.CategoryDetailViewModel
import com.dipti.ariwall.ui.editor.StudioEditorScreen
import com.dipti.ariwall.ui.editor.StudioEditorViewModel
import com.dipti.ariwall.ui.favorites.FavoritesScreen
import com.dipti.ariwall.ui.favorites.FavoritesViewModel
import com.dipti.ariwall.ui.glass.LocalGlassBackdrop
import com.dipti.ariwall.ui.home.HomeScreen
import com.dipti.ariwall.ui.home.HomeViewModel
import com.dipti.ariwall.ui.preview.PreviewScreen
import com.dipti.ariwall.ui.preview.PreviewViewModel
import com.dipti.ariwall.ui.settings.SettingsScreen
import com.dipti.ariwall.ui.settings.SettingsViewModel
import com.dipti.ariwall.ui.theme.Motion
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

internal const val ROUTE_CATEGORY_DETAIL = "category/{categoryId}"
internal const val ROUTE_PREVIEW = "preview/{wallpaperId}"
internal const val ROUTE_EDITOR = "editor/{wallpaperId}"

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AriWallNavHost(
    container: AppContainer,
    trueOledDark: Boolean = true,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomNav = currentRoute in AriWallTab.entries.map { it.route }

    val favoritesBadgeCount by container.wallpaperRepository.observeFavorites()
        .collectAsState(initial = emptyList())

    val rootBackgroundModifier = if (trueOledDark) {
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    } else {
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.08f),
                        MaterialTheme.colorScheme.background,
                        Color(0xFF0A0A0D),
                    )
                )
            )
    }

    val backdrop = rememberHazeState()
    CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
        Box(modifier = rootBackgroundModifier) {
            SharedTransitionLayout(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(backdrop),
            ) {
                NavHost(
                    navController = navController,
                    startDestination = AriWallTab.HOME.route,
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = {
                        ScreenTransitions.enter(initialState.destination.route, targetState.destination.route)
                    },
                    exitTransition = {
                        ScreenTransitions.exit(initialState.destination.route, targetState.destination.route)
                    },
                    popEnterTransition = {
                        ScreenTransitions.popEnter(initialState.destination.route, targetState.destination.route)
                    },
                    popExitTransition = {
                        ScreenTransitions.popExit(initialState.destination.route, targetState.destination.route)
                    },
                ) {
                    composable(
                        route = AriWallTab.HOME.route,
                    ) {
                        val vm: HomeViewModel = viewModel(
                            factory = HomeViewModel.Factory(
                                wallpaperRepository = container.wallpaperRepository,
                                unifiedWallpaperRepository = container.unifiedWallpaperRepository,
                                preferencesRepository = container.userPreferencesRepository,
                                foregroundAutoSyncController = container.foregroundAutoSyncController,
                                getWallpapersUseCase = container.getWallpapersUseCase,
                                syncAlbumUseCase = container.syncAlbumUseCase,
                                toggleFavoriteUseCase = container.toggleFavoriteUseCase,
                            )
                        )
                        val uiState by vm.uiState.collectAsState()

                        HomeScreen(
                            uiState = uiState,
                            pagedWallpapersFlow = vm.pagedWallpapers,
                            autoSyncEvents = container.foregroundAutoSyncController.events,
                            thumbnailImageLoader = container.imageLoaderFactory.thumbnailImageLoader,
                            onSelectSource = vm::selectSource,
                            onToggleFourK = vm::toggleFourKOnly,
                            onSelectOrientation = vm::selectOrientationMode,
                            onSearchQueryChange = vm::onSearchQueryChange,
                            onToggleSearchExpanded = vm::toggleSearchExpanded,
                            onClearSearch = vm::clearSearch,
                            onSelectAlbum = vm::selectAlbum,
                            onSelectResolutionFilter = vm::selectResolutionFilter,
                            onToggleSortRecent = vm::toggleSortRecent,
                            onResetFilters = vm::resetFilters,
                            onRefresh = vm::refreshAllAlbums,
                            onWallpaperClick = { wallpaperId ->
                                navController.navigate("preview/${Uri.encode(wallpaperId)}")
                            },
                            onToggleFavorite = vm::toggleFavorite,
                            onExpiredLink = vm::onExpiredLink,
                            onThumbnailCached = { wallpaper, key ->
                                container.thumbnailPaletteAnalyzer.enqueueIfNeeded(wallpaper, key)
                            },
                            onDismissError = vm::dismissError,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = this@composable,
                        )
                    }

                    composable(
                        route = AriWallTab.CATEGORIES.route,
                    ) {
                        val vm: CategoriesViewModel = viewModel(
                            factory = CategoriesViewModel.Factory(
                                wallpaperRepository = container.wallpaperRepository,
                                preferencesRepository = container.userPreferencesRepository,
                            )
                        )
                        val uiState by vm.uiState.collectAsState()

                        CategoriesScreen(
                            uiState = uiState,
                            thumbnailImageLoader = container.imageLoaderFactory.thumbnailImageLoader,
                            onSelectSource = vm::selectSource,
                            onCategoryClick = { category ->
                                navController.navigate("category/${Uri.encode(category.id)}")
                            },
                            onThumbnailCached = { wallpaper, key ->
                                container.thumbnailPaletteAnalyzer.enqueueIfNeeded(wallpaper, key)
                            },
                        )
                    }

                    composable(
                        route = ROUTE_CATEGORY_DETAIL,
                        arguments = listOf(
                            navArgument("categoryId") { type = NavType.StringType }
                        ),
                    ) { entry ->
                        val categoryId = Uri.decode(entry.arguments?.getString("categoryId").orEmpty())
                        val category = WallpaperCategory.fromId(categoryId) ?: WallpaperCategory.GENERAL
                        val vm: CategoryDetailViewModel = viewModel(
                            key = "category-${category.id}",
                            factory = CategoryDetailViewModel.Factory(
                                category = category,
                                wallpaperRepository = container.wallpaperRepository,
                                preferencesRepository = container.userPreferencesRepository,
                                getWallpapersUseCase = container.getWallpapersUseCase,
                                toggleFavoriteUseCase = container.toggleFavoriteUseCase,
                            )
                        )
                        val uiState by vm.uiState.collectAsState()

                        CategoryDetailScreen(
                            uiState = uiState,
                            thumbnailImageLoader = container.imageLoaderFactory.thumbnailImageLoader,
                            onBackClick = { navController.popBackStack() },
                            onSearchQueryChange = vm::onSearchQueryChange,
                            onClearSearch = vm::clearSearch,
                            onSelectSource = vm::selectSource,
                            onSelectResolutionFilter = vm::selectResolutionFilter,
                            onToggleSortRecent = vm::toggleSortRecent,
                            onResetFilters = vm::resetFilters,
                            onWallpaperClick = { wallpaperId ->
                                navController.navigate("preview/${Uri.encode(wallpaperId)}")
                            },
                            onToggleFavorite = vm::toggleFavorite,
                            onExpiredLink = vm::onExpiredLink,
                            onThumbnailCached = { wallpaper, key ->
                                container.thumbnailPaletteAnalyzer.enqueueIfNeeded(wallpaper, key)
                            },
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = this@composable,
                        )
                    }

                    composable(
                        route = AriWallTab.FAVORITES.route,
                    ) {
                        val vm: FavoritesViewModel = viewModel(
                            factory = FavoritesViewModel.Factory(
                                wallpaperRepository = container.wallpaperRepository,
                                toggleFavoriteUseCase = container.toggleFavoriteUseCase,
                            )
                        )
                        val favorites by vm.favorites.collectAsState()

                        FavoritesScreen(
                            favorites = favorites,
                            thumbnailImageLoader = container.imageLoaderFactory.thumbnailImageLoader,
                            onWallpaperClick = { wallpaperId ->
                                navController.navigate("preview/${Uri.encode(wallpaperId)}")
                            },
                            onToggleFavorite = vm::toggleFavorite,
                            onExpiredLink = vm::onExpiredLink,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = this@composable,
                        )
                    }

                    composable(
                        route = AriWallTab.SETTINGS.route,
                    ) {
                        val context = LocalContext.current
                        val vm: SettingsViewModel = viewModel(
                            factory = SettingsViewModel.Factory(
                                appContext = context.applicationContext,
                                preferencesRepository = container.userPreferencesRepository,
                                wallpaperRepository = container.wallpaperRepository,
                                syncAlbumUseCase = container.syncAlbumUseCase,
                                clearCacheUseCase = container.clearCacheUseCase,
                                gitHubUpdateChecker = container.gitHubUpdateChecker,
                                tasteRepository = container.tasteRepository,
                                rotationEngine = container.wallpaperRotationEngine,
                            )
                        )
                        val uiState by vm.uiState.collectAsState()

                        SettingsScreen(
                            uiState = uiState,
                            onRefreshAllAlbums = vm::refreshAllAlbums,
                            onToggleAlbumEnabled = vm::toggleAlbumEnabled,
                            onAddAlbum = vm::addAlbum,
                            onEditAlbum = vm::editAlbum,
                            onRemoveAlbum = vm::removeAlbum,
                            onForegroundSyncIntervalChange = vm::setForegroundSyncInterval,
                            onToggleDynamicColor = vm::toggleDynamicColor,
                            onToggleTrueOledDark = vm::toggleTrueOledDark,
                            onToggleDoh = vm::toggleDoh,
                            onToggleSourceEnabled = vm::toggleSourceEnabled,
                            onSaveApiKeys = vm::saveApiKeys,
                            onToggleAutoRotate = vm::toggleAutoRotate,
                            onAutoRotateIntervalChange = vm::setAutoRotateIntervalMinutes,
                            onAutoRotateTargetChange = vm::setAutoRotateTarget,
                            onAutoRotateSourceChange = vm::setAutoRotateSource,
                            onToggleAutoRotateAllowMetered = vm::toggleAutoRotateAllowMetered,
                            onRotateNowClick = vm::rotateNow,
                            onCheckForUpdatesClick = vm::checkForUpdates,
                            onDismissUpdateDialog = vm::dismissUpdateDialog,
                            onInstallUpdateClick = vm::downloadAndInstallUpdate,
                            onClearCacheClick = vm::clearCache,
                            onScreenVisible = vm::onScreenVisible,
                            onToggleLearnTaste = vm::toggleLearnTaste,
                            onResetTaste = vm::resetTaste,
                        )
                    }

                    composable(
                        route = ROUTE_PREVIEW,
                        arguments = listOf(
                            navArgument("wallpaperId") { type = NavType.StringType }
                        ),
                    ) { entry ->
                        val encodedId = entry.arguments?.getString("wallpaperId").orEmpty()
                        val wallpaperId = Uri.decode(encodedId)
                        val vm: PreviewViewModel = viewModel(
                            key = "preview-$wallpaperId",
                            factory = PreviewViewModel.Factory(
                                wallpaperId = wallpaperId,
                                wallpaperRepository = container.wallpaperRepository,
                                unifiedWallpaperRepository = container.unifiedWallpaperRepository,
                                originalImageCache = container.originalImageCache,
                                toggleFavoriteUseCase = container.toggleFavoriteUseCase,
                                applyWallpaperUseCase = container.applyWallpaperUseCase,
                                downloadWallpaperUseCase = container.downloadWallpaperUseCase,
                                shareWallpaperUseCase = container.shareWallpaperUseCase,
                                wallpaperFeedback = container.wallpaperFeedback,
                            )
                        )
                        val uiState by vm.uiState.collectAsState()

                        PreviewScreen(
                            uiState = uiState,
                            events = vm.events,
                            thumbnailImageLoader = container.imageLoaderFactory.thumbnailImageLoader,
                            originalImageLoader = container.imageLoaderFactory.originalImageLoader,
                            onBackClick = { navController.popBackStack() },
                            onSetWallpaperClick = vm::openSetSheet,
                            onSelectTarget = vm::applyWallpaper,
                            onUseAnotherApp = vm::setWithAnotherApp,
                            onDismissSetSheet = vm::dismissSetSheet,
                            onDownloadClick = vm::downloadOriginal,
                            onShareClick = vm::shareOriginal,
                            onFavoriteClick = vm::toggleFavorite,
                            onEditClick = {
                                navController.navigate("editor/${Uri.encode(wallpaperId)}")
                            },
                            onRetryOriginal = vm::retryLoadOriginal,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = this@composable,
                        )
                    }

                    composable(
                        route = ROUTE_EDITOR,
                        arguments = listOf(
                            navArgument("wallpaperId") { type = NavType.StringType }
                        ),
                    ) { entry ->
                        val encodedId = entry.arguments?.getString("wallpaperId").orEmpty()
                        val wallpaperId = Uri.decode(encodedId)
                        val vm: StudioEditorViewModel = viewModel(
                            key = "editor-$wallpaperId",
                            factory = StudioEditorViewModel.Factory(
                                wallpaperId = wallpaperId,
                                editedCacheDir = container.editedWallpapersDir,
                                wallpaperRepository = container.wallpaperRepository,
                                originalImageCache = container.originalImageCache,
                                applyWallpaperUseCase = container.applyWallpaperUseCase,
                                downloadWallpaperUseCase = container.downloadWallpaperUseCase,
                                shareWallpaperUseCase = container.shareWallpaperUseCase,
                                wallpaperFeedback = container.wallpaperFeedback,
                            )
                        )
                        val uiState by vm.uiState.collectAsState()

                        StudioEditorScreen(
                            uiState = uiState,
                            events = vm.events,
                            originalImageLoader = container.imageLoaderFactory.originalImageLoader,
                            onBackClick = { navController.popBackStack() },
                            onBrightnessChange = vm::updateBrightness,
                            onContrastChange = vm::updateContrast,
                            onSaturationChange = vm::updateSaturation,
                            onSelectEffect = vm::selectEffect,
                            onEffectIntensityChange = vm::updateEffectIntensity,
                            onFramingChange = vm::updateFraming,
                            onResetClick = vm::resetEdits,
                            onOpenSetSheet = vm::openSetSheet,
                            onDismissSetSheet = vm::dismissSetSheet,
                            onApplyTarget = vm::applyEdited,
                            onUseAnotherApp = vm::setEditedWithAnotherApp,
                            onDownloadClick = vm::downloadEdited,
                            onShareClick = vm::shareEdited,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showBottomNav,
                enter = fadeIn(tween(220)) + slideInVertically(Motion.screen) { it },
                exit = fadeOut(tween(180)) + slideOutVertically(Motion.screen) { it },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                FloatingNavPill(
                    currentRoute = currentRoute,
                    favoritesCount = favoritesBadgeCount.size,
                    onSelectTab = { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        }
    }
}
