package com.lowindex.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lowindex.core.feedback.LocalTactile
import com.lowindex.data.ArticleSummary
import com.lowindex.data.SavedEntry
import com.lowindex.ui.components.LowindexIcons
import com.lowindex.ui.theme.LocalLowindexPalette
import com.lowindex.ui.theme.LowindexMark
import java.text.NumberFormat
import java.util.Locale

@Composable
fun IndexScreen(
    query: String,
    selectedCategory: String,
    categories: List<String>,
    articles: List<ArticleSummary>,
    recentReads: List<SavedEntry>,
    bookmarkCount: Int,
    onlineMatches: List<String>,
    isSearchingOnline: Boolean,
    onlineStatus: String?,
    onQueryChange: (String) -> Unit,
    onCategorySelect: (String) -> Unit,
    onArticleClick: (String) -> Unit,
    onRandomClick: () -> Unit,
    onSavedClick: () -> Unit,
    onSearchOnline: () -> Unit,
    onFetchOnlineTitle: (String) -> Unit,
) {
    val palette = LocalLowindexPalette.current
    val tactile = LocalTactile.current
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    var searchFocused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        // Swiss Ledger Masthead (top-only navigation, generous 48dp touch targets)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics { heading() },
            ) {
                LowindexMark(size = 18.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "lowindex",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable(role = Role.Button) {
                            tactile?.tick()
                            onRandomClick()
                        }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Random",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.ink,
                    )
                }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable(role = Role.Button) {
                            tactile?.tick()
                            onSavedClick()
                        }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Saved",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.ink,
                        )
                        if (bookmarkCount > 0) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "($bookmarkCount)",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = palette.divider)

        // Hairline Search Input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = LowindexIcons.Search,
                contentDescription = null,
                tint = if (searchFocused) palette.ink else palette.inkSecondary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search offline index…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.inkSecondary,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.ink),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        if (query.isNotBlank() && articles.isEmpty()) {
                            tactile?.click()
                            onSearchOnline()
                        }
                    }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { searchFocused = it.isFocused }
                        .semantics { contentDescription = "Search offline encyclopedia" },
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable(role = Role.Button) {
                            tactile?.tick()
                            onQueryChange("")
                        },
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(
                        imageVector = LowindexIcons.Close,
                        contentDescription = "Clear search",
                        tint = palette.inkSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = if (searchFocused || query.isNotEmpty()) palette.ink else palette.divider,
        )

        // Category Strip (pure text + flush 2dp vermilion underline, edge-to-edge scroll)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Spacer(Modifier.width(0.dp))
            categories.forEach { cat ->
                val active = cat == selectedCategory
                Column(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Tab) {
                            tactile?.tick()
                            onCategorySelect(cat)
                        }
                        .semantics { selected = active },
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.Start,
                ) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = cat,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) palette.ink else palette.inkSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(if (active) 2.dp else 0.dp)
                            .background(if (active) palette.accent else palette.background),
                    )
                }
            }
            Spacer(Modifier.width(0.dp))
        }

        HorizontalDivider(thickness = 1.dp, color = palette.divider)

        // Main Scroll Ledger
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            // Recent Reads (compact hairline ledger, only on clean Index)
            if (query.isBlank() && selectedCategory == "All" && recentReads.isNotEmpty()) {
                item(key = "recent_block") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "RECENT",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        )
                        HorizontalDivider(thickness = 1.dp, color = palette.divider)
                        recentReads.take(3).forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable(role = Role.Button) {
                                        tactile?.tick()
                                        onArticleClick(entry.slug)
                                    }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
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
                }
            }

            // Index Ledger Header
            item(key = "index_meta") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = when {
                            query.isNotBlank() -> "LOCAL MATCHES"
                            selectedCategory != "All" -> selectedCategory.uppercase()
                            else -> "INDEX"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                    )
                    Text(
                        text = "${numberFmt.format(articles.size)} ${if (articles.size == 1) "ENTRY" else "ENTRIES"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = palette.divider)
            }

            // Offline Articles
            items(articles, key = { it.slug }) { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) {
                            tactile?.tick()
                            onArticleClick(item.slug)
                        }
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (item.isCachedOnline) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent),
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = if (item.isCachedOnline) "CACHED" else item.category.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = item.shortDesc.ifBlank { item.leadSnippet },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = palette.divider)
            }

            // Inline Niche Wikipedia Fallback (grow-as-you-search, zero floating modals)
            if (query.isNotBlank()) {
                item(key = "wiki_fallback") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                    ) {
                        if (articles.isEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "NOT IN PACK_CORE.DB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "\"$query\" isn't in your offline index yet. Fetch it once from Wikipedia and store it in user_data.db for offline reading.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.ink,
                            )
                            Spacer(Modifier.height(14.dp))
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .border(1.dp, if (articles.isEmpty()) palette.ink else palette.divider)
                                .background(palette.surface)
                                .clickable(enabled = !isSearchingOnline, role = Role.Button) {
                                    tactile?.click()
                                    onSearchOnline()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (isSearchingOnline) {
                                    "Querying Wikipedia…"
                                } else {
                                    "Search Wikipedia & save offline"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.ink,
                            )
                            Text(
                                text = "→",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.inkSecondary,
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Text-only · Zero AI · Saved permanently in user_data.db",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                        )

                        if (!onlineStatus.isNullOrBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = onlineStatus,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.ink,
                            )
                        }

                        if (onlineMatches.isNotEmpty()) {
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = "WIKIPEDIA MATCHES · TAP TO SAVE OFFLINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                            )
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(thickness = 1.dp, color = palette.divider)
                            onlineMatches.forEach { title ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable(enabled = !isSearchingOnline, role = Role.Button) {
                                            tactile?.click()
                                            onFetchOnlineTitle(title)
                                        }
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.ink,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = "SAVE →",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary,
                                    )
                                }
                                HorizontalDivider(thickness = 1.dp, color = palette.divider)
                            }
                        }
                    }
                }
            }

            item(key = "bottom_space") {
                Spacer(Modifier.height(36.dp))
            }
        }
    }
}
