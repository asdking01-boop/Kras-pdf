package com.example.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Home
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import com.example.ui.icons.KrasIcons

object KrasRoutes {
    const val HOME = "home"
    const val TOOLS = "tools"
    const val SPACES = "spaces"
    const val FILES = "files"
    const val SETTINGS = "settings"
    const val READER = "reader/{documentId}?page={page}&tool={tool}&readAloud={readAloud}"

    fun readerRoute(
        documentId: Long,
        page: Int = -1,
        tool: String = "NONE",
        readAloud: Boolean = false
    ): String = "reader/$documentId?page=$page&tool=$tool&readAloud=$readAloud"
}

/**
 * Clean 4-tab Acrobat-style bottom navigation (Home, Create/Tools, Spaces, Files).
 * Settings is accessed directly via the top-right profile/settings button on all main screens.
 */
enum class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(
        route = KrasRoutes.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    TOOLS(
        route = KrasRoutes.TOOLS,
        labelRes = R.string.nav_create,
        selectedIcon = KrasIcons.NoteAdd,
        unselectedIcon = KrasIcons.NoteAdd,
        testTag = "nav_tools"
    ),
    SPACES(
        route = KrasRoutes.SPACES,
        labelRes = R.string.nav_spaces,
        selectedIcon = KrasIcons.Spaces,
        unselectedIcon = KrasIcons.Spaces,
        testTag = "nav_favorites"
    ),
    FILES(
        route = KrasRoutes.FILES,
        labelRes = R.string.nav_files,
        selectedIcon = KrasIcons.DescriptionFilled,
        unselectedIcon = KrasIcons.DescriptionOutlined,
        testTag = "nav_files"
    )
}
