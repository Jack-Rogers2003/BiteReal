package com.example.myapplication.ui.navigation

sealed class Screen(
    val route: String,
) {
    data object Auth : Screen("auth")

    data object Privacy : Screen("privacy")

    data object Feed : Screen("feed")

    data object Create : Screen("create")

    data object Memories : Screen("memories")

    data object Friends : Screen("friends")
}
