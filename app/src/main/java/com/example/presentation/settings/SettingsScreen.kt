package com.example.presentation.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.FileFormatters
import com.example.domain.model.LanguagePreference
import com.example.domain.model.ReaderViewMode
import com.example.domain.model.ReadingColorFilter
import com.example.domain.model.ThemePreference
import com.example.domain.model.ZoomPreference
import com.example.presentation.workspace.WorkspaceUiState
import com.example.ui.icons.KrasIcons
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: WorkspaceUiState,
    onNavigateBack: () -> Unit = {},
    onSelectTheme: (ThemePreference) -> Unit,
    onSelectLanguage: (LanguagePreference) -> Unit,
    onSelectDefaultViewMode: (ReaderViewMode) -> Unit,
    onSelectDefaultZoom: (ZoomPreference) -> Unit,
    onSelectReadingFilter: (ReadingColorFilter) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = uiState.preferences

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "settings_title") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("settings_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = context.getString(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = context.getString(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            item(key = "settings_appearance") {
                SettingsSectionCard(
                    icon = KrasIcons.DarkMode,
                    title = context.getString(R.string.settings_appearance)
                ) {
                    val options = listOf(
                        ThemePreference.SYSTEM to R.string.settings_theme_system,
                        ThemePreference.LIGHT to R.string.settings_theme_light,
                        ThemePreference.DARK to R.string.settings_theme_dark
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        options.forEachIndexed { idx, (pref, labelRes) ->
                            SegmentedButton(
                                selected = prefs.theme == pref,
                                onClick = { onSelectTheme(pref) },
                                shape = SegmentedButtonDefaults.itemShape(idx, options.size),
                                modifier = Modifier.testTag("theme_${pref.name.lowercase()}")
                            ) {
                                Text(
                                    text = context.getString(labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item(key = "settings_language") {
                SettingsSectionCard(
                    icon = KrasIcons.Language,
                    title = context.getString(R.string.settings_language)
                ) {
                    val languages = listOf(
                        LanguagePreference.SYSTEM to R.string.settings_lang_system,
                        LanguagePreference.ENGLISH to R.string.settings_lang_en,
                        LanguagePreference.ARABIC to R.string.settings_lang_ar
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        languages.forEachIndexed { idx, (pref, labelRes) ->
                            SegmentedButton(
                                selected = prefs.language == pref,
                                onClick = { onSelectLanguage(pref) },
                                shape = SegmentedButtonDefaults.itemShape(idx, languages.size),
                                modifier = Modifier.testTag("lang_${pref.name.lowercase()}")
                            ) {
                                Text(
                                    text = context.getString(labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item(key = "settings_reading") {
                SettingsSectionCard(
                    icon = KrasIcons.MenuBook,
                    title = context.getString(R.string.settings_reading)
                ) {
                    Text(
                        text = context.getString(R.string.settings_default_view),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = prefs.defaultViewMode == ReaderViewMode.CONTINUOUS,
                            onClick = { onSelectDefaultViewMode(ReaderViewMode.CONTINUOUS) },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) {
                            Text(context.getString(R.string.reader_mode_continuous), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        SegmentedButton(
                            selected = prefs.defaultViewMode == ReaderViewMode.SINGLE_PAGE,
                            onClick = { onSelectDefaultViewMode(ReaderViewMode.SINGLE_PAGE) },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) {
                            Text(context.getString(R.string.reader_mode_single), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = context.getString(R.string.settings_default_zoom),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = prefs.defaultZoom == ZoomPreference.FIT_WIDTH,
                            onClick = { onSelectDefaultZoom(ZoomPreference.FIT_WIDTH) },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) {
                            Text(context.getString(R.string.reader_zoom_fit_width), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        SegmentedButton(
                            selected = prefs.defaultZoom == ZoomPreference.FIT_PAGE,
                            onClick = { onSelectDefaultZoom(ZoomPreference.FIT_PAGE) },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) {
                            Text(context.getString(R.string.reader_zoom_fit_page), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = context.getString(R.string.settings_reading_filter),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val filters = listOf(
                        ReadingColorFilter.NORMAL to R.string.reader_filter_normal,
                        ReadingColorFilter.SEPIA to R.string.reader_filter_sepia,
                        ReadingColorFilter.NIGHT to R.string.reader_filter_night
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        filters.forEachIndexed { idx, (filter, labelRes) ->
                            SegmentedButton(
                                selected = prefs.readingFilter == filter,
                                onClick = { onSelectReadingFilter(filter) },
                                shape = SegmentedButtonDefaults.itemShape(idx, filters.size)
                            ) {
                                Text(
                                    text = context.getString(labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = context.getString(R.string.settings_keep_screen_on),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = prefs.keepScreenOn,
                            onCheckedChange = onToggleKeepScreenOn,
                            modifier = Modifier.testTag("settings_keep_screen_switch")
                        )
                    }
                }
            }

            item(key = "settings_storage") {
                SettingsSectionCard(
                    icon = KrasIcons.CleaningServices,
                    title = context.getString(R.string.settings_storage)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = context.getString(R.string.home_storage_docs_count, uiState.storageOverview.documentCount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = FileFormatters.formatFileSize(uiState.storageOverview.totalBytes),
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = context.getString(
                            R.string.home_storage_cache,
                            FileFormatters.formatFileSize(uiState.storageOverview.cacheBytes)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onClearCache,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_clear_cache_btn")
                    ) {
                        Icon(KrasIcons.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(context.getString(R.string.settings_clear_cache))
                    }
                }
            }

            item(key = "settings_about") {
                SettingsSectionCard(
                    icon = KrasIcons.Shield,
                    title = context.getString(R.string.settings_privacy_about)
                ) {
                    Text(
                        text = context.getString(R.string.settings_privacy_statement),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = context.getString(R.string.settings_engine_statement),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = context.getString(R.string.settings_version),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "settings_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}
