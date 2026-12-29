package com.dipti.ariwall.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dipti.ariwall.di.AppContainer
import com.dipti.ariwall.ui.favorites.FavoritesScreen
import com.dipti.ariwall.ui.favorites.FavoritesViewModel
import com.dipti.ariwall.ui.home.HomeScreen
import com.dipti.ariwall.ui.home.HomeViewModel
import com.dipti.ariwall.ui.preview.PreviewScreen
import com.dipti.ariwall.ui.preview.PreviewViewModel
import com.dipti.ariwall.ui.settings.SettingsScreen
import com.dipti.ariwall.ui.settings.SettingsViewModel

private const val ROUTE_PREVIEW = "preview/{wallpaperId}"

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AriWallNavHost(
    container: AppContainer,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomNav = currentRoute in AriWallTab.entries.map { it.route }

    val favoritesBadgeCount by container.wallpaperRepository.observeFavorites()
        .collectAsState(initial = emptyList())

    Box(
        modifier = Modifier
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
            ),
    ) {
        SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = AriWallTab.HOME.route,
                modifier = Modifier.fillMaxSize(),
            ) {
                composable(
                    route = AriWallTab.HOME.route,
                    enterTransition = { fadeIn(tween(240)) },
                    exitTransition = { fadeOut(tween(180)) },
                ) {
                    val vm: HomeViewModel = viewModel(
                        factory = HomeViewModel.Factory(
                            wallpaperRepository = container.wallpaperRepository,
                            getWallpapersUseCase = container.getWallpapersUseCase,
                            syncAlbumUseCase = container.syncAlbumUseCase,
                            toggleFavoriteUseCase = container.toggleFavoriteUseCase,
                        )
                    )
                    val uiState by vm.uiState.collectAsState()

                    HomeScreen(
                        uiState = uiState,
                        thumbnailImageLoader = container.imageLoaderFactory.thumbnailImageLoader,
                        onSearchQueryChange = vm::onSearchQueryChange,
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
                        onDismissError = vm::dismissError,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@composable,
                    )
                }

                composable(
                    route = AriWallTab.FAVORITES.route,
                    enterTransition = { fadeIn(tween(240)) },
                    exitTransition = { fadeOut(tween(180)) },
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
                    enterTransition = { fadeIn(tween(240)) },
                    exitTransition = { fadeOut(tween(180)) },
                ) {
                    val vm: SettingsViewModel = viewModel(
                        factory = SettingsViewModel.Factory(
                            preferencesRepository = container.userPreferencesRepository,
                            wallpaperRepository = container.wallpaperRepository,
                            syncAlbumUseCase = container.syncAlbumUseCase,
                            clearCacheUseCase = container.clearCacheUseCase,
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
                        onToggleDynamicColor = vm::toggleDynamicColor,
                        onClearCacheClick = vm::clearCache,
                        onScreenVisible = vm::refreshCacheSize,
                    )
                }

                composable(
                    route = ROUTE_PREVIEW,
                    arguments = listOf(
                        navArgument("wallpaperId") { type = NavType.StringType }
                    ),
                    enterTransition = {
                        fadeIn(tween(260)) + scaleIn(initialScale = 0.92f, animationSpec = tween(260))
                    },
                    exitTransition = {
                        fadeOut(tween(220)) + scaleOut(targetScale = 0.94f, animationSpec = tween(220))
                    },
                ) { entry ->
                    val encodedId = entry.arguments?.getString("wallpaperId").orEmpty()
                    val wallpaperId = Uri.decode(encodedId)
                    val vm: PreviewViewModel = viewModel(
                        key = "preview-$wallpaperId",
                        factory = PreviewViewModel.Factory(
                            wallpaperId = wallpaperId,
                            wallpaperRepository = container.wallpaperRepository,
                            originalImageCache = container.originalImageCache,
                            toggleFavoriteUseCase = container.toggleFavoriteUseCase,
                            applyWallpaperUseCase = container.applyWallpaperUseCase,
                            downloadWallpaperUseCase = container.downloadWallpaperUseCase,
                            shareWallpaperUseCase = container.shareWallpaperUseCase,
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
                        onDismissSetSheet = vm::dismissSetSheet,
                        onDownloadClick = vm::downloadOriginal,
                        onShareClick = vm::shareOriginal,
                        onFavoriteClick = vm::toggleFavorite,
                        onRetryOriginal = vm::retryLoadOriginal,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@composable,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showBottomNav,
            enter = fadeIn(tween(220)) + slideInVertically { it },
            exit = fadeOut(tween(180)) + slideOutVertically { it },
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
