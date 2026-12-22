package com.example.core

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Resources
import java.util.Locale

/**
 * Unwraps nested [ContextWrapper] instances to retrieve the underlying [Activity], if present.
 * Ensures PrintManager, Window flags, and Activity-scoped operations continue working even when
 * LocalContext is wrapped with an in-app locale override.
 */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Returns the active primary [Locale] configured on this context's resources.
 */
fun Context.currentLocale(): Locale {
    val locales = resources.configuration.locales
    return if (!locales.isEmpty) locales[0] else Locale.getDefault()
}

/**
 * Wraps the base (Activity) context while delegating resource lookups to a configuration context
 * created for the user's selected in-app language. Preserves the Activity chain for [findActivity].
 */
class LocalizedContextWrapper(
    base: Context,
    private val localizedResourcesContext: Context
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResourcesContext.resources
    override fun getAssets(): AssetManager = localizedResourcesContext.assets
}
