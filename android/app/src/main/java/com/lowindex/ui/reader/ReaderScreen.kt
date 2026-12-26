package com.lowindex.ui.reader

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lowindex.core.feedback.LocalTactile
import com.lowindex.data.Article
import com.lowindex.data.ReaderViewMode
import com.lowindex.ui.components.LowindexIcons
import com.lowindex.ui.theme.LocalLowindexPalette
import com.lowindex.ui.theme.LocalReducedMotion
import com.lowindex.ui.theme.LowindexMotion
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@Composable
fun ReaderScreen(
    article: Article,
    viewMode: ReaderViewMode,
    isLoadingFullText: Boolean,
    isBookmarked: Boolean,
    jumpMenuOpen: Boolean,
    onJumpMenuToggle: () -> Unit,
    onJumpMenuClose: () -> Unit,
    onBack: () -> Unit,
    onViewModeChange: (ReaderViewMode) -> Unit,
    onToggleBookmark: () -> Unit,
) {
    val palette = LocalLowindexPalette.current
    val reducedMotion = LocalReducedMotion.current
    val tactile = LocalTactile.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    // Default first outline item expanded for immediate scanability
    var expandedOutlines by remember(article.slug) {
        mutableStateOf<Set<Int>>(if (article.outline.isNotEmpty()) setOf(0) else emptySet())
    }
    var showAllFacts by remember(article.slug) { mutableStateOf(false) }

    LaunchedEffect(article.slug, viewMode) {
        listState.scrollToItem(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        // Sticky Swiss Ledger Top Bar (dead-centered Brief/Full switcher, flush bottom underline)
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

            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ModeSwitchTab(
                    label = "Brief",
                    active = viewMode == ReaderViewMode.BRIEF,
                    onClick = {
                        tactile?.click()
                        onJumpMenuClose()
                        onViewModeChange(ReaderViewMode.BRIEF)
                    },
                )
                ModeSwitchTab(
                    label = "Full",
                    active = viewMode == ReaderViewMode.FULL,
                    onClick = {
                        tactile?.click()
                        onViewModeChange(ReaderViewMode.FULL)
                    },
                )
            }

            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (viewMode == ReaderViewMode.FULL && article.fullSections.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clickable(role = Role.Button) {
                                tactile?.tick()
                                onJumpMenuToggle()
                            }
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Jump",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (jumpMenuOpen) palette.accent else palette.inkSecondary,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable(role = Role.Button) {
                            if (isBookmarked) tactile?.remove() else tactile?.confirm()
                            onToggleBookmark()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isBookmarked) {
                            LowindexIcons.BookmarkFilled
                        } else {
                            LowindexIcons.BookmarkOutline
                        },
                        contentDescription = if (isBookmarked) "Remove bookmark" else "Save bookmark",
                        tint = if (isBookmarked) palette.accent else palette.ink,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = palette.divider)

        // Inline Hairline Section Jump Menu (Full Text View only — zero floating modals)
        AnimatedVisibility(
            visible = viewMode == ReaderViewMode.FULL && jumpMenuOpen && article.fullSections.isNotEmpty(),
            enter = if (reducedMotion) fadeIn(tween(1)) else expandVertically(
                tween(LowindexMotion.SettleMs, easing = LowindexMotion.EaseOut),
            ) + fadeIn(tween(LowindexMotion.MicroMs)),
            exit = if (reducedMotion) fadeOut(tween(1)) else shrinkVertically(
                tween(LowindexMotion.MicroMs, easing = LowindexMotion.EaseOut),
            ) + fadeOut(tween(LowindexMotion.MicroMs)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "JUMP TO SECTION · ${article.fullSections.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                    )
                    if (article.fullSections.size > 5) {
                        Text(
                            text = "SCROLL ↕",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = palette.divider)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp),
                ) {
                    itemsIndexed(article.fullSections, key = { idx, s -> "jump_${idx}_${s.heading}" }) { idx, sec ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(47.dp)
                                    .clickable(role = Role.Button) {
                                        tactile?.tick()
                                        onJumpMenuClose()
                                        scope.launch {
                                            listState.animateScrollToItem(idx + 1)
                                        }
                                    }
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = (idx + 1).toString().padStart(2, '0'),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent,
                                    modifier = Modifier.width(28.dp),
                                )
                                Text(
                                    text = sec.heading,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (idx < article.fullSections.lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = palette.divider)
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = palette.divider)
            }
        }

        // Main Article Content
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
        ) {
            // Title Header
            item(key = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                ) {
                    Text(
                        text = buildString {
                            append(article.category.uppercase())
                            append(" · ")
                            append(numberFmt.format(article.wordCount))
                            append(" WORDS · ")
                            append(if (article.isCachedOnline) "USER_DATA.DB" else "PACK_CORE.DB")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.displayLarge,
                        color = palette.ink,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (article.shortDesc.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = article.shortDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary,
                        )
                    }
                }
            }

            if (viewMode == ReaderViewMode.BRIEF) {
                // 1px-Ruled Infobox (capped cleanly at 5 rows initially so Lead Summary stays above the fold)
                if (article.infobox.isNotEmpty()) {
                    val visibleFacts = if (showAllFacts) article.infobox else article.infobox.take(5)
                    item(key = "infobox_top_rule") {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = palette.divider,
                            modifier = Modifier.padding(horizontal = 22.dp),
                        )
                    }
                    items(visibleFacts, key = { "ib_${it.label}_${it.value.hashCode()}" }) { row ->
                        Column(modifier = Modifier.padding(horizontal = 22.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = row.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.inkSecondary,
                                    modifier = Modifier.weight(0.38f),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = row.value,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.ink,
                                    modifier = Modifier.weight(0.62f),
                                )
                            }
                            HorizontalDivider(thickness = 1.dp, color = palette.divider)
                        }
                    }
                    if (article.infobox.size > 5) {
                        item(key = "infobox_expand") {
                            Column(modifier = Modifier.padding(horizontal = 22.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .clickable(role = Role.Button) {
                                            tactile?.tick()
                                            showAllFacts = !showAllFacts
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = if (showAllFacts) {
                                            "Show fewer facts"
                                        } else {
                                            "Show all ${article.infobox.size} facts"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary,
                                    )
                                    Text(
                                        text = if (showAllFacts) "−" else "+",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.inkSecondary,
                                    )
                                }
                                HorizontalDivider(thickness = 1.dp, color = palette.divider)
                            }
                        }
                    }
                }

                // Lead Summary
                item(key = "lead_summary") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 22.dp),
                    ) {
                        article.leadSummary.split("\n\n").forEachIndexed { idx, para ->
                            if (idx > 0) Spacer(Modifier.height(14.dp))
                            Text(
                                text = para,
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.ink,
                            )
                        }
                    }
                }

                // Collapsible Section Outlines
                if (article.outline.isNotEmpty()) {
                    item(key = "outline_header") {
                        Text(
                            text = "SECTION OUTLINES",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                        )
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = palette.divider,
                            modifier = Modifier.padding(horizontal = 22.dp),
                        )
                    }
                    itemsIndexed(article.outline, key = { idx, it -> "out_${idx}_${it.heading}" }) { idx, item ->
                        val isOpen = idx in expandedOutlines
                        Column(modifier = Modifier.padding(horizontal = 22.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable(role = Role.Button) {
                                        tactile?.tick()
                                        expandedOutlines = if (isOpen) {
                                            expandedOutlines - idx
                                        } else {
                                            expandedOutlines + idx
                                        }
                                    }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = (idx + 1).toString().padStart(2, '0'),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary,
                                        modifier = Modifier.width(28.dp),
                                    )
                                    Text(
                                        text = item.heading,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.ink,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = if (isOpen) "−" else "+",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isOpen) palette.accent else palette.inkSecondary,
                                )
                            }

                            AnimatedVisibility(
                                visible = isOpen && item.first_sentence.isNotBlank(),
                                enter = if (reducedMotion) fadeIn(tween(1)) else expandVertically(
                                    tween(LowindexMotion.MicroMs, easing = LowindexMotion.EaseOut),
                                ) + fadeIn(tween(LowindexMotion.MicroMs)),
                                exit = if (reducedMotion) fadeOut(tween(1)) else shrinkVertically(
                                    tween(LowindexMotion.MicroMs, easing = LowindexMotion.EaseOut),
                                ) + fadeOut(tween(LowindexMotion.MicroMs)),
                            ) {
                                Text(
                                    text = item.first_sentence,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkSecondary,
                                    modifier = Modifier.padding(start = 28.dp, bottom = 14.dp),
                                )
                            }
                            HorizontalDivider(thickness = 1.dp, color = palette.divider)
                        }
                    }
                }

                // Switch to Full Text CTA
                item(key = "decompress_cta") {
                    Spacer(Modifier.height(22.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp)
                            .heightIn(min = 48.dp)
                            .border(1.dp, palette.divider)
                            .background(palette.surface)
                            .clickable(role = Role.Button) {
                                tactile?.click()
                                onViewModeChange(ReaderViewMode.FULL)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Decompress full text (${numberFmt.format(article.wordCount)} words)",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.ink,
                        )
                        Text(
                            text = "→",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary,
                        )
                    }
                }
            } else {
                // Full Text View (on-demand zlib decompression)
                if (isLoadingFullText) {
                    item(key = "loading_full") {
                        Text(
                            text = "Decompressing full article…",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 24.dp),
                        )
                    }
                } else {
                    itemsIndexed(article.fullSections, key = { idx, sec -> "sec_${idx}_${sec.heading}" }) { idx, section ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp),
                        ) {
                            HorizontalDivider(thickness = 1.dp, color = palette.divider)
                            Spacer(Modifier.height(20.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.semantics { heading() },
                            ) {
                                Text(
                                    text = (idx + 1).toString().padStart(2, '0'),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary,
                                    modifier = Modifier.width(28.dp),
                                )
                                Text(
                                    text = section.heading,
                                    style = if (section.level == 2) {
                                        MaterialTheme.typography.headlineMedium
                                    } else {
                                        MaterialTheme.typography.titleMedium
                                    },
                                    color = palette.ink,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            section.body.split("\n\n").forEachIndexed { pIdx, para ->
                                if (pIdx > 0) Spacer(Modifier.height(12.dp))
                                Text(
                                    text = para,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.ink,
                                )
                            }
                            Spacer(Modifier.height(22.dp))
                        }
                    }
                }
            }

            // Mandatory CC BY-SA 4.0 Attribution Footer
            item(key = "attribution_footer") {
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(thickness = 1.dp, color = palette.divider)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                ) {
                    Text(
                        text = "Source: Wikipedia · Reformatted under CC BY-SA 4.0",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(role = Role.Button) {
                                tactile?.tick()
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(article.wikiUrl))
                                runCatching { context.startActivity(intent) }
                            },
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = "${article.wikiUrl} ↗",
                            style = MaterialTheme.typography.labelMedium.copy(
                                textDecoration = TextDecoration.Underline,
                            ),
                            color = palette.ink,
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun ModeSwitchTab(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalLowindexPalette.current
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .defaultMinSize(minWidth = 52.dp)
            .clickable(role = Role.Tab) { onClick() }
            .semantics { selected = active },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) palette.ink else palette.inkSecondary,
        )
        if (active) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .width(28.dp)
                    .height(2.dp)
                    .background(palette.accent),
            )
        }
    }
}
