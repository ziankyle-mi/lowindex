package com.lowindex.ui.saved

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lowindex.core.feedback.LocalTactile
import com.lowindex.data.AppThemeMode
import com.lowindex.data.PackStats
import com.lowindex.data.ReaderPrefs
import com.lowindex.data.ReaderViewMode
import com.lowindex.data.SavedEntry
import com.lowindex.ui.components.LowindexIcons
import com.lowindex.ui.theme.LocalLowindexPalette
import com.lowindex.ui.theme.ReadingScaleSteps
import java.text.NumberFormat
import java.util.Locale

@Composable
fun SavedScreen(
    prefs: ReaderPrefs,
    bookmarks: List<SavedEntry>,
    readLog: List<SavedEntry>,
    stats: PackStats?,
    onBack: () -> Unit,
    onArticleClick: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onUpdatePrefs: (ReaderPrefs) -> Unit,
    onClearReadLog: () -> Unit,
) {
    val palette = LocalLowindexPalette.current
    val tactile = LocalTactile.current
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        // Sticky Swiss Ledger Top Bar (dead-centered title above 3-column counter strip)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 12.dp),
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(role = Role.Button) {
                        tactile?.tick()
                        onBack()
                    }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = LowindexIcons.ArrowBack,
                    contentDescription = "Back to Index",
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Index",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSecondary,
                )
            }
            Text(
                text = "Saved & Settings",
                style = MaterialTheme.typography.titleMedium,
                color = palette.ink,
                modifier = Modifier
                    .align(Alignment.Center)
                    .semantics { heading() },
            )
            Text(
                text = "v${stats?.packVersion ?: "1.0"}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp),
            )
        }

        HorizontalDivider(thickness = 1.dp, color = palette.divider)

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            // 3-Column Read / Saved / Cached Ledger Strip (Option A Swiss Ledger)
            item(key = "counters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CounterCell(
                        value = (stats?.readLogCount ?: readLog.size).toString(),
                        label = "read",
                        modifier = Modifier.weight(1f),
                    )
                    VerticalDivider(thickness = 1.dp, color = palette.divider)
                    CounterCell(
                        value = bookmarks.size.toString(),
                        label = "saved",
                        modifier = Modifier.weight(1f),
                    )
                    VerticalDivider(thickness = 1.dp, color = palette.divider)
                    CounterCell(
                        value = (stats?.cachedArticleCount ?: 0).toString(),
                        label = "cached",
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = palette.divider)
            }

            // Bookmarks Section
            item(key = "bm_header") {
                SectionHeader("BOOKMARKS")
            }
            if (bookmarks.isEmpty()) {
                item(key = "bm_empty") {
                    Text(
                        text = "No saved articles yet. Bookmark any article while reading.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    )
                    HorizontalDivider(thickness = 1.dp, color = palette.divider)
                }
            } else {
                items(bookmarks, key = { "bm_${it.slug}" }) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(role = Role.Button) {
                                tactile?.tick()
                                onArticleClick(entry.slug)
                            }
                            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = entry.category.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clickable(role = Role.Button) {
                                    tactile?.remove()
                                    onRemoveBookmark(entry.slug)
                                }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "remove",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = palette.divider)
                }
            }

            // Reading Preferences (1px hairline rows, understated inline text switches)
            item(key = "prefs_header") {
                SectionHeader("READING PREFERENCES")
            }
            item(key = "prefs_rows") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PrefSwitchRow(label = "Theme") {
                        InlineOption(
                            label = "Void",
                            active = prefs.themeMode == AppThemeMode.DARK_VOID,
                            onClick = {
                                tactile?.click()
                                onUpdatePrefs(prefs.copy(themeMode = AppThemeMode.DARK_VOID))
                            },
                        )
                        InlineOption(
                            label = "Paper",
                            active = prefs.themeMode == AppThemeMode.ARCHIVAL_PAPER,
                            onClick = {
                                tactile?.click()
                                onUpdatePrefs(prefs.copy(themeMode = AppThemeMode.ARCHIVAL_PAPER))
                            },
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = palette.divider)

                    PrefSwitchRow(label = "Body face") {
                        InlineOption(
                            label = "Sans",
                            active = !prefs.serifBody,
                            onClick = {
                                tactile?.click()
                                onUpdatePrefs(prefs.copy(serifBody = false))
                            },
                        )
                        InlineOption(
                            label = "Serif",
                            active = prefs.serifBody,
                            onClick = {
                                tactile?.click()
                                onUpdatePrefs(prefs.copy(serifBody = true))
                            },
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = palette.divider)

                    PrefSwitchRow(label = "Text scale") {
                        ReadingScaleSteps.forEach { (scale, label) ->
                            val isSelected = kotlin.math.abs(prefs.fontScale - scale) < 0.03f
                            InlineOption(
                                label = label,
                                active = isSelected,
                                onClick = {
                                    tactile?.tick()
                                    onUpdatePrefs(prefs.copy(fontScale = scale))
                                },
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = palette.divider)

                    PrefSwitchRow(label = "Open in") {
                        InlineOption(
                            label = "Brief",
                            active = prefs.defaultView == ReaderViewMode.BRIEF,
                            onClick = {
                                tactile?.click()
                                onUpdatePrefs(prefs.copy(defaultView = ReaderViewMode.BRIEF))
                            },
                        )
                        InlineOption(
                            label = "Full",
                            active = prefs.defaultView == ReaderViewMode.FULL,
                            onClick = {
                                tactile?.click()
                                onUpdatePrefs(prefs.copy(defaultView = ReaderViewMode.FULL))
                            },
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = palette.divider)
                }
            }

            // Read Log
            item(key = "log_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(start = 20.dp, end = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "RECENTLY READ",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                    )
                    if (readLog.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clickable(role = Role.Button) {
                                    tactile?.remove()
                                    onClearReadLog()
                                }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "clear",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = palette.divider)
            }
            if (readLog.isEmpty()) {
                item(key = "log_empty") {
                    Text(
                        text = "No reading history yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    )
                    HorizontalDivider(thickness = 1.dp, color = palette.divider)
                }
            } else {
                items(readLog.take(10), key = { "log_${it.slug}_${it.timestampMs}" }) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button) {
                                tactile?.tick()
                                onArticleClick(entry.slug)
                            }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = entry.category.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = palette.divider)
                }
            }

            // Local Databases Ledger
            if (stats != null) {
                item(key = "db_header") {
                    SectionHeader("LOCAL DATABASES")
                }
                item(key = "db_rows") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LedgerRow(
                            left = "pack_core.db",
                            right = "${numberFmt.format(stats.coreArticleCount)} entries · ${formatBytes(stats.coreDbBytes)}",
                            monoLabel = true,
                        )
                        HorizontalDivider(thickness = 1.dp, color = palette.divider)
                        LedgerRow(
                            left = "user_data.db",
                            right = "${numberFmt.format(stats.cachedArticleCount)} cached · ${formatBytes(stats.userDbBytes)}",
                            monoLabel = true,
                        )
                        HorizontalDivider(thickness = 1.dp, color = palette.divider)
                        LedgerRow(
                            left = "Search engine",
                            right = if (stats.fts5Enabled) "SQLite FTS5" else "SQLite LIKE",
                            monoLabel = false,
                        )
                        HorizontalDivider(thickness = 1.dp, color = palette.divider)
                        LedgerRow(
                            left = "Pack built",
                            right = "v${stats.packVersion} · ${stats.builtAt}",
                            monoLabel = false,
                        )
                        HorizontalDivider(thickness = 1.dp, color = palette.divider)
                    }
                }
            }

            // Mandatory Legal & Wikimedia Non-Affiliation Notice
            item(key = "legal") {
                SectionHeader("LEGAL & LICENSING")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "All encyclopedia articles are sourced from Wikipedia and reformatted for offline reading under CC BY-SA 4.0.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                    )
                    Text(
                        text = "lowindex is an independent offline reader and is not affiliated with, sponsored by, or endorsed by the Wikimedia Foundation. Zero AI, zero accounts, zero analytics.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                    )
                }
                Spacer(Modifier.height(36.dp))
            }
        }
    }
}

@Composable
private fun CounterCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLowindexPalette.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = palette.ink,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkSecondary,
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    val palette = LocalLowindexPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkSecondary,
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .semantics { heading() },
        )
        HorizontalDivider(thickness = 1.dp, color = palette.divider)
    }
}

@Composable
private fun PrefSwitchRow(
    label: String,
    content: @Composable () -> Unit,
) {
    val palette = LocalLowindexPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(start = 20.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkSecondary,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun InlineOption(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalLowindexPalette.current
    Column(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(role = Role.Tab) { onClick() }
            .semantics { selected = active }
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) palette.ink else palette.inkSecondary,
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(2.dp)
                .background(if (active) palette.accent else palette.background),
        )
    }
}

@Composable
private fun LedgerRow(left: String, right: String, monoLabel: Boolean = false) {
    val palette = LocalLowindexPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = left,
            style = if (monoLabel) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
            color = palette.ink,
        )
        Text(
            text = right,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkSecondary,
        )
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    return if (kb < 1024.0) {
        String.format(Locale.US, "%.1f KB", kb)
    } else {
        String.format(Locale.US, "%.2f MB", kb / 1024.0)
    }
}
