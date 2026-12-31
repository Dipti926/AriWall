package com.dipti.ariwall.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface GitHubTreeCacheDao {
    @Query("SELECT * FROM github_repo_tree_cache WHERE repo_id = :repoId LIMIT 1")
    suspend fun getByRepoId(repoId: String): GitHubTreeCacheEntity?

    @Upsert
    suspend fun upsert(entry: GitHubTreeCacheEntity)

    @Query("DELETE FROM github_repo_tree_cache WHERE repo_id = :repoId")
    suspend fun deleteByRepoId(repoId: String)
}
