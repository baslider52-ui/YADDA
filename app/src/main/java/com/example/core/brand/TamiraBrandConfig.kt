package com.example.core.brand

import android.content.Context
import com.example.R

/**
 * Centralized branding and runtime configuration so app name, tagline, default
 * currency, timezone, and GitHub update repository can be customized in one place.
 */
object TamiraBrandConfig {
    const val DEFAULT_CURRENCY = "TRY"
    const val DEFAULT_TIMEZONE = "Europe/Istanbul"
    const val FCM_UPDATES_TOPIC = "app_updates"
    const val FIXED_GITHUB_REPO = "baslider52-ui/YADDA"

    fun appName(context: Context): String = context.getString(R.string.app_name)

    fun appTagline(context: Context): String = context.getString(R.string.app_tagline)

    fun defaultGithubRepo(context: Context): String =
        context.getString(R.string.github_repo).trim().ifEmpty { FIXED_GITHUB_REPO }
}
