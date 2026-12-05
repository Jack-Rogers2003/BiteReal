package com.example.myapplication.ui.screens.auth

object AuthValidator {
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val usernameRegex = Regex("^[A-Za-z0-9_]{3,20}$")

    fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        return when {
            trimmed.isBlank() -> "Email address is required."
            !emailRegex.matches(trimmed) -> "Please enter a valid email address."
            else -> null
        }
    }

    fun validateSignIn(
        email: String,
        password: String,
    ): String? =
        validateEmail(email)
            ?: if (password.isBlank()) "Password is required." else null

    fun validateSignUp(
        email: String,
        password: String,
        username: String,
    ): String? {
        val emailError = validateEmail(email)
        if (emailError != null) return emailError

        val cleanUsername = username.trim().removePrefix("@")
        if (cleanUsername.isBlank()) {
            return "Username is required."
        }
        if (!usernameRegex.matches(cleanUsername)) {
            return "Username must be 3-20 characters (letters, numbers, or underscores)."
        }

        if (password.length < 6) {
            return "Password must be at least 6 characters."
        }
        return null
    }
}
