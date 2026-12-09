package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DownloadEntity
import com.example.data.local.DownloadStatus
import com.example.data.local.MediaType
import com.example.network.PlatformKind
import com.example.network.SearchOption
import com.example.network.SearchUiState
import com.example.ui.components.MultiPlatformSearchCard
import com.example.ui.components.PlatformBrandIcon
import com.example.ui.components.formatBytes
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.EmeraldSuccess

data class QuickPlatformItem(
    val kind: PlatformKind,
    val name: String,
    val url: String,
)

private val HOME_PLATFORMS_ROW_1 = listOf(
    QuickPlatformItem(PlatformKind.YOUTUBE, "يوتيوب", "https://m.youtube.com"),
    QuickPlatformItem(PlatformKind.TIKTOK, "تيك توك", "https://www.tiktok.com"),
    QuickPlatformItem(PlatformKind.INSTAGRAM, "إنستغرام", "https://www.instagram.com"),
    QuickPlatformItem(PlatformKind.FACEBOOK, "فيسبوك", "https://m.facebook.com"),
)

private val HOME_PLATFORMS_ROW_2 = listOf(
    QuickPlatformItem(PlatformKind.TWITTER, "تويتر", "https://x.com"),
    QuickPlatformItem(PlatformKind.TELEGRAM, "تليجرام", "https://web.telegram.org"),
    QuickPlatformItem(PlatformKind.WHATSAPP, "واتساب", "whatsapp://statuses"),
    QuickPlatformItem(PlatformKind.WEB, "المواقع", "https://www.google.com"),
)

private val TEXT_SEARCH_MODIFIERS = listOf(
    "HD 1080p",
    "ترجمة عربية SRT",
    "صوت MP3",
    "بدون حقوق",
    "كامل",
)

@Composable
fun HomeScreen(
    urlInput: String,
    searchState: SearchUiState,
    searchOption: SearchOption,
    searchHistory: List<String>,
    adBlockEnabled: Boolean,
    blockedAdsCount: Int,
    darkTheme: Boolean,
    themeStyle: AppThemeStyle,
    recentDownloads: List<DownloadEntity>,
    onUrlChange: (String) -> Unit,
    onSelectSearchOption: (SearchOption) -> Unit,
    onAppendModifier: (String) -> Unit,
    onSelectHistoryQuery: (String) -> Unit,
    onRemoveHistoryQuery: (String) -> Unit,
    onToggleAdBlock: (Boolean) -> Unit,
    onSearchOrAnalyzeClick: () -> Unit,
    onClearSearch: () -> Unit,
    onAnalyzeDirectUrl: (String) -> Unit,
    onOpenPlatformInBrowser: (String) -> Unit,
    onOpenMiniBrowser: (String) -> Unit,
    onOpenWhatsappTab: () -> Unit,
    onOpenDownloadsTab: () -> Unit,
    onPlayMedia: (DownloadEntity) -> Unit,
    onToggleTheme: () -> Unit,
    onSelectThemeStyle: (AppThemeStyle) -> Unit,
    onOpenThemePicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Royal Al-King Lion Cover Hero Banner
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_king_lion_cover_1796848282877),
                            contentDescription = "غلاف تطبيق الكينج",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xE60B1120),
                                            Color(0x990B1120),
                                            Color(0x1A0B1120),
                                        ),
                                    ),
                                ),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_king_lion_foreground_1796848282473),
                                        contentDescription = "أيقونة الأسد",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape),
                                    )
                                    Text(
                                        text = "الكينج",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    )
                                }
                                Text(
                                    text = "تحميل الفيديوهات والترجمات SRT بدون إعلانات",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AmberAccent,
                                )
                                Text(
                                    text = "بحث في كل السيرفرات • يوتيوب • تيك توك • فيسبوك • تليجرام",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE2E8F0),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(
                                    onClick = onOpenThemePicker,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.42f))
                                        .testTag("open_theme_picker_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Palette,
                                        contentDescription = "سمات التطبيق",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }

                                IconButton(
                                    onClick = onToggleTheme,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.42f))
                                        .testTag("toggle_theme_button"),
                                ) {
                                    Icon(
                                        imageVector = if (darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                        contentDescription = "تبديل المظهر",
                                        tint = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Unified Text Search, Modifiers, Best-Available Options & Multi-Server CTA
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = onUrlChange,
                            placeholder = {
                                Text(
                                    text = "ابحث باسم الفيديو، مترجم SRT، أو الصق رابطاً...",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (urlInput.isNotEmpty()) {
                                        IconButton(onClick = {
                                            onUrlChange("")
                                            onClearSearch()
                                        }) {
                                            Icon(Icons.Rounded.Clear, contentDescription = "مسح النص")
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            val pasted = clipboard.getText()?.text.orEmpty()
                                            if (pasted.isNotBlank()) {
                                                onUrlChange(pasted)
                                            }
                                        },
                                        modifier = Modifier.testTag("paste_clipboard_button"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.ContentPaste,
                                            contentDescription = "لصق من الحافظة",
                                            tint = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSearchOrAnalyzeClick() }),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("url_input_field"),
                        )

                        // Quick Text Modifiers
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "إضافات نصية سريعة للبحث:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TEXT_SEARCH_MODIFIERS, key = { it }) { modifierChip ->
                                AssistChip(
                                    onClick = { onAppendModifier(modifierChip) },
                                    label = { Text("+ $modifierChip", style = MaterialTheme.typography.labelMedium) },
                                    modifier = Modifier.testTag("text_modifier_$modifierChip"),
                                )
                            }
                        }

                        // Best-Available & Multi-Server Search Options
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "خيار البحث: ${searchOption.queryHint}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SearchOption.entries, key = { it.name }) { option ->
                                FilterChip(
                                    selected = option == searchOption,
                                    onClick = { onSelectSearchOption(option) },
                                    label = { Text(option.label) },
                                    modifier = Modifier.testTag("search_option_${option.name}"),
                                )
                            }
                        }

                        // Recent Search History Chips
                        if (searchHistory.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(searchHistory, key = { it }) { pastQuery ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("history_chip_$pastQuery"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clickable { onSelectHistoryQuery(pastQuery) }
                                                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.History,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = pastQuery,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                            )
                                            IconButton(
                                                onClick = { onRemoveHistoryQuery(pastQuery) },
                                                modifier = Modifier.size(24.dp),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Close,
                                                    contentDescription = "حذف من السجل",
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = onSearchOrAnalyzeClick,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("search_or_download_button"),
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "بحث في جميع السيرفرات والمواقع",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }

                        FilledTonalButton(
                            onClick = { onOpenMiniBrowser(urlInput) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_mini_browser_button"),
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "المتصفح المصغر لاكتشاف الفيديوهات وتحميلها",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }

            // 3. Ad Blocker Quick Control Strip
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (adBlockEnabled) EmeraldSuccess.copy(alpha = 0.16f)
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = "حالة مانع الإعلانات",
                                    tint = if (adBlockEnabled) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = if (adBlockEnabled) "إيقاف الإعلانات مفعّل" else "مانع الإعلانات متوقف",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = if (blockedAdsCount > 0) {
                                        "تم منع $blockedAdsCount إعلان ونافذة مزعجة في المتصفح"
                                    } else {
                                        "يحجب الإعلانات والنوافذ المنبثقة داخل جميع المواقع"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = adBlockEnabled,
                            onCheckedChange = onToggleAdBlock,
                            modifier = Modifier.testTag("home_adblock_switch"),
                        )
                    }
                }
            }

            // 3.5 Gorgeous Themes Quick Swatch Strip
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "سمات التطبيق: ${themeStyle.arabicName}",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            TextButton(
                                onClick = onOpenThemePicker,
                                modifier = Modifier.testTag("home_all_themes_button"),
                            ) {
                                Text("عرض الكل")
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(AppThemeStyle.entries, key = { it.name }) { style ->
                                val selected = style == themeStyle
                                Surface(
                                    color = if (selected) {
                                        style.previewPrimary.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = if (selected) {
                                        BorderStroke(1.5.dp, style.previewPrimary)
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectThemeStyle(style) }
                                        .testTag("quick_theme_${style.name}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(style.previewPrimary, style.previewSecondary),
                                                    ),
                                                )
                                                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                                        )
                                        Text(
                                            text = style.arabicName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Snaptube-Style 4x2 Brand Icons Grid
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp, horizontal = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        PlatformIconRow(
                            items = HOME_PLATFORMS_ROW_1,
                            onItemClick = { item -> onOpenPlatformInBrowser(item.url) },
                        )
                        PlatformIconRow(
                            items = HOME_PLATFORMS_ROW_2,
                            onItemClick = { item ->
                                if (item.kind == PlatformKind.WHATSAPP) {
                                    onOpenWhatsappTab()
                                } else {
                                    onOpenPlatformInBrowser(item.url)
                                }
                            },
                        )
                    }
                }
            }

            // 5. Unified Multi-Server Search Results Panel
            when (searchState) {
                is SearchUiState.Idle -> Unit
                is SearchUiState.Loading -> {
                    item {
                        MultiPlatformSearchCard(
                            query = searchState.query,
                            activeOption = searchState.option,
                            queriedServersCount = 4,
                            targets = searchState.targets,
                            videos = emptyList(),
                            isLoading = true,
                            onClose = onClearSearch,
                            onOpenPlatformSearch = { target -> onOpenPlatformInBrowser(target.searchUrl) },
                            onOpenVideoPage = { url -> onOpenPlatformInBrowser(url) },
                            onAnalyzeVideo = onAnalyzeDirectUrl,
                        )
                    }
                }
                is SearchUiState.Results -> {
                    item {
                        MultiPlatformSearchCard(
                            query = searchState.query,
                            activeOption = searchState.option,
                            queriedServersCount = searchState.queriedServersCount,
                            targets = searchState.targets,
                            videos = searchState.videos,
                            isLoading = false,
                            onClose = onClearSearch,
                            onOpenPlatformSearch = { target -> onOpenPlatformInBrowser(target.searchUrl) },
                            onOpenVideoPage = { url -> onOpenPlatformInBrowser(url) },
                            onAnalyzeVideo = onAnalyzeDirectUrl,
                        )
                    }
                }
            }

            // 6. Share Sheet Quick Tip
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = "شارك أي فيديو أو ملف ترجمة SRT أو رابط من أي تطبيق إلى الكينج للتحميل الفوري.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 7. Recent Downloads
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "أحدث التنزيلات",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (recentDownloads.isNotEmpty()) {
                        Text(
                            text = "عرض الكل",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenDownloadsTab() }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (recentDownloads.isEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_downloads_1796680468234),
                                contentDescription = "لا توجد تنزيلات حتى الآن",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp),
                            )
                            Text(
                                text = "ابدأ بالبحث أو اختر أي منصة بالأعلى",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
            } else {
                items(recentDownloads.take(4), key = { it.id }) { item ->
                    RecentDownloadCompactCard(
                        item = item,
                        onClick = {
                            if (item.status == DownloadStatus.COMPLETED) {
                                onPlayMedia(item)
                            } else {
                                onOpenDownloadsTab()
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlatformIconRow(
    items: List<QuickPlatformItem>,
    onItemClick: (QuickPlatformItem) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        items.forEach { item ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onItemClick(item) }
                    .padding(vertical = 6.dp, horizontal = 2.dp)
                    .testTag("platform_tile_${item.name}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PlatformBrandIcon(kind = item.kind, size = 50.dp)
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun RecentDownloadCompactCard(
    item: DownloadEntity,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    val icon = when (item.mediaType) {
                        MediaType.AUDIO -> Icons.Rounded.MusicNote
                        MediaType.SUBTITLE -> Icons.Rounded.Subtitles
                        else -> Icons.Rounded.VideoLibrary
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.sourcePlatform} • ${item.qualityLabel} • ${formatBytes(item.totalBytes.takeIf { it > 0 } ?: item.bytesDownloaded)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            if (item.status == DownloadStatus.DOWNLOADING) {
                LinearProgressIndicator(
                    progress = { item.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                )
            }
        }
    }
}
