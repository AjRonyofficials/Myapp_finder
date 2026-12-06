package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

class LocalProjectManager(private val context: Context) {

    private val projectsDir: File
        get() = File(context.filesDir, "downloaded_projects").apply {
            if (!exists()) mkdirs()
        }

    suspend fun saveProjectZip(owner: String, repo: String, body: ResponseBody): LocalProject = withContext(Dispatchers.IO) {
        val repoFolder = File(projectsDir, "${owner}_$repo").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }

        val zipFile = File(repoFolder, "$repo.zip")
        FileOutputStream(zipFile).use { output ->
            body.byteStream().use { input ->
                input.copyTo(output)
            }
        }

        // Unzip the repository
        try {
            ZipInputStream(zipFile.inputStream()).use { zis ->
                var ze = zis.nextEntry
                while (ze != null) {
                    val fileName = ze.name
                    val newFile = File(repoFolder, fileName)
                    if (ze.isDirectory) {
                        newFile.mkdirs()
                    } else {
                        newFile.parentFile?.mkdirs()
                        FileOutputStream(newFile).use { fos ->
                            zis.copyTo(fos)
                        }
                    }
                    zis.closeEntry()
                    ze = zis.nextEntry
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Compute total size
        val totalSize = repoFolder.walkTopDown().sumOf { if (it.isFile) it.length() else 0L }

        LocalProject(
            owner = owner,
            name = repo,
            localPath = repoFolder.absolutePath,
            downloadedAt = System.currentTimeMillis(),
            fileSize = totalSize
        )
    }

    suspend fun getLocalProjects(): List<LocalProject> = withContext(Dispatchers.IO) {
        val list = mutableListOf<LocalProject>()
        val dirs = projectsDir.listFiles { file -> file.isDirectory }
        dirs?.forEach { dir ->
            val parts = dir.name.split("_", limit = 2)
            if (parts.size == 2) {
                val owner = parts[0]
                val repo = parts[1]
                val size = dir.walkTopDown().sumOf { if (it.isFile) it.length() else 0L }
                list.add(
                    LocalProject(
                        owner = owner,
                        name = repo,
                        localPath = dir.absolutePath,
                        downloadedAt = dir.lastModified(),
                        fileSize = size
                    )
                )
            }
        }
        list.sortedByDescending { it.downloadedAt }
    }

    suspend fun deleteProject(owner: String, repo: String) = withContext(Dispatchers.IO) {
        val repoFolder = File(projectsDir, "${owner}_$repo")
        if (repoFolder.exists()) {
            repoFolder.deleteRecursively()
        }
    }

    suspend fun getLocalFiles(localPath: String, subPath: String = ""): List<LocalFileItem> = withContext(Dispatchers.IO) {
        val root = File(localPath)
        val target = if (subPath.isEmpty()) root else File(root, subPath)
        val files = mutableListOf<LocalFileItem>()
        target.listFiles()?.forEach { file ->
            val relPath = file.absolutePath.removePrefix(root.absolutePath).removePrefix("/")
            files.add(
                LocalFileItem(
                    name = file.name,
                    path = relPath,
                    isDirectory = file.isDirectory,
                    size = if (file.isFile) file.length() else 0L,
                    absolutePath = file.absolutePath
                )
            )
        }
        files.sortedWith(compareBy({ !it.isDirectory }, { it.name }))
    }

    suspend fun readTextFile(absolutePath: String): String = withContext(Dispatchers.IO) {
        val file = File(absolutePath)
        if (file.exists() && file.isFile) {
            file.readText()
        } else {
            "File not found or is binary."
        }
    }
}

data class LocalFileItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val absolutePath: String
)
