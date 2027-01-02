package com.dipti.ariwall.data.remote

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.dipti.ariwall.domain.model.SourceQueryFilter
import com.dipti.ariwall.domain.model.Wallpaper
import java.util.concurrent.ConcurrentHashMap

class UnifiedWallpaperPagingSource(
    private val unifiedRepository: UnifiedWallpaperRepository,
    private val filter: SourceQueryFilter,
) : PagingSource<Int, Wallpaper>() {

    /**
     * Sources shift under us while the user scrolls, so the same wallpaper can come back on a later
     * page. The grid keys items by id and crashes on duplicates, so each id belongs to one page only.
     */
    private val pageById = ConcurrentHashMap<String, Int>()

    override fun getRefreshKey(state: PagingState<Int, Wallpaper>): Int? {
        return state.anchorPosition?.let { anchor ->
            val closest = state.closestPageToPosition(anchor)
            closest?.prevKey?.plus(1) ?: closest?.nextKey?.minus(1)
        }
    }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Wallpaper> {
        val page = params.key ?: 1
        val pageFilter = if (page == 1) filter else filter.copy(forceRefresh = false)
        return unifiedRepository.fetchUnifiedPage(
            page = page,
            pageSize = params.loadSize,
            filter = pageFilter,
        ).fold(
            onSuccess = { result ->
                LoadResult.Page(
                    data = result.items
                        .distinctBy { it.id }
                        .filter { (pageById.putIfAbsent(it.id, page) ?: page) == page },
                    prevKey = if (page <= 1) null else page - 1,
                    nextKey = if (result.items.isEmpty()) null else page + 1,
                )
            },
            onFailure = { error ->
                LoadResult.Error(error)
            },
        )
    }
}
