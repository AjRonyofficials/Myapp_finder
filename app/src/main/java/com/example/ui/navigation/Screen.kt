package com.example.ui.navigation

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object RepoDetail : Screen("repo_detail")
    object FileViewer : Screen("file_viewer")
    object LocalProjects : Screen("local_projects")
    object LocalFileViewer : Screen("local_file_viewer")
    object Settings : Screen("settings")
}
