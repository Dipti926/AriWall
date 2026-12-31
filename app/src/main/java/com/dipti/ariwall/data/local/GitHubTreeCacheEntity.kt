package com.dipti.ariwall.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "github_repo_tree_cache")
data class GitHubTreeCacheEntity(
    @PrimaryKey
    @ColumnInfo(name = "repo_id")
    val repoId: String,
    @ColumnInfo(name = "default_branch")
    val defaultBranch: String,
    @ColumnInfo(name = "entries_json")
    val entriesJson: String,
    @ColumnInfo(name = "fetched_at_ms")
    val fetchedAtMs: Long,
    @ColumnInfo(name = "item_count")
    val itemCount: Int,
)
