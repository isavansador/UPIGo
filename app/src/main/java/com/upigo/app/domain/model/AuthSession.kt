package com.upigo.app.domain.model

data class AuthSession(
    val isLoggedIn: Boolean,
    val userId: String,
    val email: String,
    val isLocalMode: Boolean,
    val isCloudConfigured: Boolean
)
