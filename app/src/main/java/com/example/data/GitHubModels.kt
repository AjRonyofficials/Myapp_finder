package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GitHubUser(
    val login: String,
    @Json(name = "avatar_url") val avatarUrl: String?,
    @Json(name = "html_url") val htmlUrl: String?
)

@JsonClass(generateAdapter = true)
data class GitHubRepo(
    val id: Long,
    val name: String,
    @Json(name = "full_name") val fullName: String,
    val description: String?,
    @Json(name = "html_url") val htmlUrl: String?,
    @Json(name = "stargazers_count") val stargazersCount: Int?,
    @Json(name = "forks_count") val forksCount: Int?,
    val language: String?,
    @Json(name = "default_branch") val defaultBranch: String?,
    val owner: GitHubUser?,
    @Json(name = "archive_url") val archiveUrl: String?
)

@JsonClass(generateAdapter = true)
data class RepoSearchResponse(
    @Json(name = "total_count") val totalCount: Int,
    val items: List<GitHubRepo>
)

@JsonClass(generateAdapter = true)
data class RepoContentItem(
    val name: String,
    val path: String,
    val sha: String,
    val size: Long,
    val url: String,
    @Json(name = "html_url") val htmlUrl: String?,
    @Json(name = "download_url") val downloadUrl: String?,
    val type: String, // "file" or "dir"
    val content: String?,
    val encoding: String?
)

data class LocalProject(
    val owner: String,
    val name: String,
    val localPath: String,
    val downloadedAt: Long,
    val fileSize: Long
)
