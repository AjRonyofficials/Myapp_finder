package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiAiHelper
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class UiState(
    val searchQuery: String = "AjRonyofficials/Myapp_finder",
    val searchResults: List<GitHubRepo> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val selectedRepo: GitHubRepo? = null,
    val repoContents: List<RepoContentItem> = emptyList(),
    val currentPath: String = "",
    val pathStack: List<String> = emptyList(),
    val selectedFileContent: String? = null,
    val selectedFileName: String? = null,
    val localProjects: List<LocalProject> = emptyList(),
    val selectedLocalProject: LocalProject? = null,
    val localFileItems: List<LocalFileItem> = emptyList(),
    val localPathStack: List<String> = emptyList(),
    val selectedLocalFileContent: String? = null,
    val selectedLocalFileName: String? = null,
    val aiSummary: String? = null,
    val aiCodeExplanation: String? = null,
    val isAiLoading: Boolean = false,
    val githubToken: String = TokenManager.DEFAULT_TOKEN
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val tokenManager = TokenManager(application)
    private val localProjectManager = LocalProjectManager(application)
    private val aiHelper = GeminiAiHelper()

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            tokenManager.tokenFlow.collect { token ->
                _uiState.update { it.copy(githubToken = token) }
                // Initial search / load
                searchRepositories("AjRonyofficials/Myapp_finder")
                loadLocalProjects()
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun saveToken(token: String) {
        viewModelScope.launch {
            tokenManager.saveToken(token)
        }
    }

    fun searchRepositories(query: String = _uiState.value.searchQuery) {
        viewModelScope.launch {
            if (query.isBlank()) return@launch
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val token = _uiState.value.githubToken
                val authHeader = if (token.isNotBlank()) "Bearer $token" else null

                // Check if query is owner/repo format
                if (query.contains("/") && !query.contains(" ")) {
                    val parts = query.split("/", limit = 2)
                    if (parts.size == 2) {
                        val resp = ApiClient.githubService.getRepository(authHeader, parts[0], parts[1])
                        if (resp.isSuccessful && resp.body() != null) {
                            val repo = resp.body()!!
                            _uiState.update { it.copy(searchResults = listOf(repo), isLoading = false) }
                            return@launch
                        }
                    }
                }

                val response = ApiClient.githubService.searchRepositories(authHeader, query)
                if (response.isSuccessful && response.body() != null) {
                    val items = response.body()!!.items
                    // Ensure the user's specific repository is prioritized if searching or featured
                    _uiState.update { it.copy(searchResults = items, isLoading = false) }
                } else {
                    _uiState.update { it.copy(isLoading = false, errorMessage = "Failed to search repositories: ${response.message()}") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Error: ${e.localizedMessage}") }
            }
        }
    }

    fun selectRepository(repo: GitHubRepo) {
        _uiState.update { it.copy(selectedRepo = repo, currentPath = "", pathStack = emptyList(), aiSummary = null) }
        loadRepoContents("")
    }

    fun loadRepoContents(path: String) {
        val repo = _uiState.value.selectedRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val token = _uiState.value.githubToken
                val authHeader = if (token.isNotBlank()) "Bearer $token" else null
                val owner = repo.owner?.login ?: repo.fullName.split("/")[0]
                val repoName = repo.name

                val response = ApiClient.githubService.getRepositoryContents(authHeader, owner, repoName, path)
                if (response.isSuccessful && response.body() != null) {
                    val items = response.body()!!
                    _uiState.update { it.copy(repoContents = items, currentPath = path, isLoading = false) }
                } else {
                    _uiState.update { it.copy(isLoading = false, errorMessage = "Failed to load contents: ${response.message()}") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Error: ${e.localizedMessage}") }
            }
        }
    }

    fun navigateIntoFolder(folderName: String) {
        val current = _uiState.value.currentPath
        val newPath = if (current.isEmpty()) folderName else "$current/$folderName"
        val newStack = _uiState.value.pathStack + current
        _uiState.update { it.copy(pathStack = newStack) }
        loadRepoContents(newPath)
    }

    fun navigateBackFolder() {
        val stack = _uiState.value.pathStack
        if (stack.isNotEmpty()) {
            val prevPath = stack.last()
            val newStack = stack.dropLast(1)
            _uiState.update { it.copy(pathStack = newStack) }
            loadRepoContents(prevPath)
        } else {
            _uiState.update { it.copy(currentPath = "", pathStack = emptyList()) }
            loadRepoContents("")
        }
    }

    fun loadFileContent(item: RepoContentItem) {
        val repo = _uiState.value.selectedRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val token = _uiState.value.githubToken
                val authHeader = if (token.isNotBlank()) "Bearer $token" else null
                val owner = repo.owner?.login ?: repo.fullName.split("/")[0]
                val repoName = repo.name

                val response = ApiClient.githubService.getFileContent(authHeader, owner, repoName, item.path)
                if (response.isSuccessful && response.body() != null) {
                    val fileObj = response.body()!!
                    val decoded = if (fileObj.encoding == "base64" && fileObj.content != null) {
                        try {
                            String(android.util.Base64.decode(fileObj.content.replace("\n", ""), android.util.Base64.DEFAULT))
                        } catch (e: Exception) {
                            fileObj.content
                        }
                    } else {
                        fileObj.content ?: "No content available."
                    }
                    _uiState.update { it.copy(selectedFileContent = decoded, selectedFileName = item.name, isLoading = false, aiCodeExplanation = null) }
                } else {
                    _uiState.update { it.copy(isLoading = false, errorMessage = "Failed to load file content.") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Error: ${e.localizedMessage}") }
            }
        }
    }

    fun downloadProjectZip(repo: GitHubRepo) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val token = _uiState.value.githubToken
                val authHeader = if (token.isNotBlank()) "Bearer $token" else null
                val owner = repo.owner?.login ?: repo.fullName.split("/")[0]
                val repoName = repo.name
                val defaultBranch = repo.defaultBranch ?: "main"

                val zipUrl = "https://github.com/$owner/$repoName/archive/refs/heads/$defaultBranch.zip"
                val response = ApiClient.githubService.downloadZipUrl(authHeader, zipUrl)
                if (response.isSuccessful && response.body() != null) {
                    localProjectManager.saveProjectZip(owner, repoName, response.body()!!)
                    loadLocalProjects()
                    _uiState.update { it.copy(isLoading = false, errorMessage = "Successfully downloaded and extracted project ZIP!") }
                } else {
                    // Try master branch if main fails
                    val masterZipUrl = "https://github.com/$owner/$repoName/archive/refs/heads/master.zip"
                    val resp2 = ApiClient.githubService.downloadZipUrl(authHeader, masterZipUrl)
                    if (resp2.isSuccessful && resp2.body() != null) {
                        localProjectManager.saveProjectZip(owner, repoName, resp2.body()!!)
                        loadLocalProjects()
                        _uiState.update { it.copy(isLoading = false, errorMessage = "Successfully downloaded and extracted project ZIP!") }
                    } else {
                        _uiState.update { it.copy(isLoading = false, errorMessage = "Failed to download ZIP archive.") }
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Download Error: ${e.localizedMessage}") }
            }
        }
    }

    fun loadLocalProjects() {
        viewModelScope.launch {
            val list = localProjectManager.getLocalProjects()
            _uiState.update { it.copy(localProjects = list) }
        }
    }

    fun selectLocalProject(project: LocalProject?) {
        _uiState.update { it.copy(selectedLocalProject = project, localPathStack = emptyList(), selectedLocalFileContent = null, selectedLocalFileName = null) }
        if (project != null) {
            loadLocalFolder("")
        } else {
            _uiState.update { it.copy(localFileItems = emptyList()) }
        }
    }

    fun loadLocalFolder(subPath: String) {
        val proj = _uiState.value.selectedLocalProject ?: return
        viewModelScope.launch {
            val files = localProjectManager.getLocalFiles(proj.localPath, subPath)
            _uiState.update { it.copy(localFileItems = files) }
        }
    }

    fun openLocalFile(item: LocalFileItem) {
        viewModelScope.launch {
            val content = localProjectManager.readTextFile(item.absolutePath)
            _uiState.update { it.copy(selectedLocalFileContent = content, selectedLocalFileName = item.name, aiCodeExplanation = null) }
        }
    }

    fun deleteLocalProject(project: LocalProject) {
        viewModelScope.launch {
            localProjectManager.deleteProject(project.owner, project.name)
            loadLocalProjects()
            if (_uiState.value.selectedLocalProject == project) {
                _uiState.update { it.copy(selectedLocalProject = null, localFileItems = emptyList()) }
            }
        }
    }

    fun generateAiSummary() {
        val repo = _uiState.value.selectedRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isAiLoading = true) }
            val fileNames = _uiState.value.repoContents.map { it.path }
            val summary = aiHelper.summarizeRepository(repo.fullName, repo.description, fileNames)
            _uiState.update { it.copy(aiSummary = summary, isAiLoading = false) }
        }
    }

    fun explainCurrentCode(fileName: String, content: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAiLoading = true) }
            val explanation = aiHelper.explainCode(fileName, content)
            _uiState.update { it.copy(aiCodeExplanation = explanation, isAiLoading = false) }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
