package com.refract.study.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.refract.study.core.RefractApp
import com.refract.study.core.RefractVmFactory
import com.refract.study.core.model.SearchField
import com.refract.study.core.model.BlockKinds
import com.refract.study.designsystem.component.ArchiveDeck
import com.refract.study.designsystem.component.ArchiveDeckItem
import com.refract.study.core.model.Tag
import com.refract.study.designsystem.component.BrandMark
import com.refract.study.designsystem.component.EditorialHeader
import com.refract.study.designsystem.component.GlassIconButton
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.LabCrosshair
import com.refract.study.designsystem.component.LabInfinityLogo
import com.refract.study.designsystem.component.LimeAction
import com.refract.study.designsystem.component.PrismSpinner
import com.refract.study.designsystem.component.SegmentedLens
import com.refract.study.designsystem.component.TagChip
import com.refract.study.designsystem.component.TagTone
import com.refract.study.designsystem.component.labGridBackground
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractMotion
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SearchInk = Color(0xFF0B0C0A)
private val SearchPaper = Color(0xFFF5F4F0)

@Composable
private fun Modifier.searchStagger(
    index: Int = 0,
    stepMs: Int = 50,
    durationMs: Int = 400,
    riseDp: Float = 20f,
): Modifier {
    val motion = Refract.motionEnabled
    val progress = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) {
            progress.snapTo(0f)
            val delayMs = (index.coerceIn(0, 10) * stepMs).toLong()
            if (delayMs > 0L) delay(delayMs)
            progress.animateTo(1f, tween(durationMillis = durationMs, easing = RefractMotion.LabPush))
        } else {
            progress.snapTo(1f)
        }
    }
    val density = LocalDensity.current.density
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * riseDp * density
    }
}

@Composable
private fun Modifier.searchPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.98f,
): Modifier {
    val motion = Refract.motionEnabled
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion && enabled) pressedScale else 1f,
        animationSpec = tween(durationMillis = 200, easing = RefractMotion.Snap),
        label = "search-press-scale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenNote: (Long) -> Unit,
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as RefractApp).container }
    val viewModel: SearchViewModel = viewModel(key = "search", factory = RefractVmFactory(container) { SearchViewModel(it) })
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = Refract.colors
    val focusManager = LocalFocusManager.current
    val p = state.params
    val outcome = state.outcome
    val terms = remember(p.query) { p.query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() } }
    val wideHeader = LocalConfiguration.current.screenWidthDp >= 600
    var showFromPicker by remember { mutableStateOf(false) }
    var showToPicker by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassIconButton(icon = Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", onClick = onBack, size = 38.dp)
                    Spacer(Modifier.width(12.dp))
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(SearchInk),
                        contentAlignment = Alignment.Center,
                    ) {
                        LabInfinityLogo(Modifier.size(width = 20.dp, height = 12.dp), color = SearchPaper)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("SEARCH INDEX // REFRACT", style = Refract.type.label, color = c.inkPrimary, modifier = Modifier.weight(1f), maxLines = 1)
                    if (wideHeader) {
                        Text("名称 · 内容 · 标签 · 时间", style = Refract.type.monoSmall, color = c.inkSecondary)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(2.dp)) {
                    Box(Modifier.width(48.dp).fillMaxHeight().background(SearchInk))
                    Box(Modifier.width(10.dp).fillMaxHeight().background(c.acid))
                    Box(Modifier.weight(1f).fillMaxHeight().background(c.glassStroke))
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(bottom = 56.dp, top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "search-header") {
                    Column(
                        Modifier
                            .widthIn(max = 980.dp)
                            .fillMaxWidth()
                            .searchStagger(index = 0, stepMs = 0, durationMs = 400, riseDp = 14f)
                            .padding(horizontal = 20.dp),
                    ) {
                        EditorialHeader(
                            title = "搜索",
                            overline = "SEARCH INDEX",
                            ghost = "FIND",
                            subtitle = "名称、内容、标签与时间，都可以成为线索。",
                            compact = true,
                            trailing = { BrandMark(size = 36.dp) },
                        )
                        Spacer(Modifier.height(16.dp))
                        GlassPanel(
                            modifier = Modifier.fillMaxWidth(),
                            strong = true,
                            radius = 2.dp,
                            auroraEdge = p.query.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(SearchInk),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Outlined.Search, contentDescription = null, tint = SearchPaper, modifier = Modifier.size(19.dp))
                                    Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(4.dp).background(c.acid))
                                }
                                Spacer(Modifier.width(12.dp))
                                Box(Modifier.weight(1f).padding(vertical = 4.dp)) {
                                    BasicTextField(
                                        value = p.query,
                                        onValueChange = viewModel::setQuery,
                                        enabled = p.field != SearchField.TIME,
                                        singleLine = true,
                                        textStyle = Refract.type.title.copy(fontSize = 19.sp, lineHeight = 26.sp, color = c.inkPrimary),
                                        cursorBrush = SolidColor(c.inkPrimary),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(onSearch = {
                                            viewModel.rememberQuery()
                                            focusManager.clearFocus()
                                        }),
                                        modifier = Modifier.fillMaxWidth(),
                                        decorationBox = { inner ->
                                            Box(contentAlignment = Alignment.CenterStart) {
                                                if (p.query.isEmpty()) {
                                                    Text(
                                                        text = if (p.field == SearchField.TIME) "时间筛选模式：选择下方时间范围即可" else if (p.field == SearchField.TAG) "输入标签名称…" else "搜索名称、内容、标签或时间…",
                                                        style = Refract.type.title.copy(fontSize = 19.sp, lineHeight = 26.sp),
                                                        color = c.inkTertiary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                inner()
                                            }
                                        },
                                    )
                                }
                                if (p.query.isNotEmpty() && p.field != SearchField.TIME) {
                                    GlassIconButton(
                                        icon = Icons.Outlined.Close,
                                        contentDescription = "清空关键词",
                                        onClick = viewModel::clearQuery,
                                        size = 36.dp,
                                    )
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(end = 4.dp),
                                    ) {
                                        Box(Modifier.size(5.dp).background(c.acid))
                                        Box(Modifier.width(9.dp).height(20.dp).background(SearchInk))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(4.dp).background(SearchInk))
                            Spacer(Modifier.width(6.dp))
                            Text("FILTER LENS", style = Refract.type.monoSmall, color = c.inkSecondary)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            SegmentedLens(
                                options = SearchField.values().toList(),
                                selected = p.field,
                                label = { it.label },
                                onSelect = viewModel::setField,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (p.field == SearchField.TIME) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TagChip(
                                    label = "全部时间",
                                    tone = if (p.timePreset == null && p.fromMillis == null && p.toMillis == null) TagTone.SELECTED else TagTone.NEUTRAL,
                                    onClick = { viewModel.setTimePreset(null) },
                                )
                                listOf(TimePreset.TODAY, TimePreset.WEEK, TimePreset.MONTH).forEach { preset ->
                                    TagChip(
                                        label = preset.label,
                                        tone = if (p.timePreset == preset) TagTone.SELECTED else TagTone.NEUTRAL,
                                        onClick = { viewModel.setTimePreset(preset) },
                                    )
                                }
                                TagChip(
                                    label = "自定义范围",
                                    tone = if (p.timePreset == TimePreset.CUSTOM) TagTone.SELECTED else TagTone.NEUTRAL,
                                    onClick = { showFromPicker = true },
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(c.glassFillStrong)
                                    .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(5.dp).background(c.amber))
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = timeRangeLabel(p.fromMillis, p.toMillis),
                                    style = Refract.type.monoSmall,
                                    color = c.inkPrimary,
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(5.dp)
                                    .background(when {
                                        outcome.searching -> c.amber
                                        outcome.searched -> c.acid
                                        else -> SearchInk
                                    }),
                            )
                            Spacer(Modifier.width(8.dp))
                            when {
                                outcome.searching -> {
                                    PrismSpinner(size = 14.dp, lineColor = c.inkPrimary, nodeColor = c.amber)
                                    Spacer(Modifier.width(7.dp))
                                    Text("搜索中…", style = Refract.type.monoSmall, color = c.inkPrimary)
                                }
                                outcome.searched -> {
                                    Text(
                                        "找到 ${outcome.results.size} 条结果 · ${outcome.tookMs}ms",
                                        style = Refract.type.monoSmall,
                                        color = c.inkPrimary,
                                    )
                                }
                                else -> {
                                    Text("等待线索", style = Refract.type.monoSmall, color = c.inkSecondary)
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            if (outcome.searched) {
                                Text("按相关度 · 时间", style = Refract.type.monoSmall, color = c.inkSecondary)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                    }
                }

                if (outcome.searching && outcome.results.isEmpty()) {
                    item(key = "searching") {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .searchStagger(index = 0, stepMs = 0, durationMs = 360)
                                .padding(vertical = 42.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(SearchInk),
                                contentAlignment = Alignment.Center,
                            ) {
                                PrismSpinner(size = 40.dp, lineColor = SearchPaper, nodeColor = c.acid)
                            }
                            Spacer(Modifier.height(16.dp))
                            Text("正在翻阅笔记…", style = Refract.type.mono, color = c.inkPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text("SCANNING // ARCHIVE", style = Refract.type.monoSmall, color = c.inkSecondary)
                        }
                    }
                } else if (outcome.searched && outcome.error != null) {
                    item(key = "search-error") {
                        Box(Modifier.widthIn(max = 980.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
                            GlassPanel(
                                modifier = Modifier.searchStagger(index = 0),
                                strong = true,
                                radius = 2.dp,
                                contentPadding = PaddingValues(20.dp),
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(8.dp).background(c.amber).border(1.dp, SearchInk))
                                        Spacer(Modifier.width(10.dp))
                                        Text("搜索遇到问题", style = Refract.type.heading.copy(fontSize = 22.sp, lineHeight = 28.sp), color = c.inkPrimary)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(outcome.error, style = Refract.type.body, color = c.inkSecondary)
                                }
                            }
                        }
                    }
                } else if (outcome.searched) {
                    if (outcome.results.isEmpty()) {
                        item(key = "search-empty") {
                            Box(Modifier.widthIn(max = 980.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
                                GlassPanel(
                                    modifier = Modifier.searchStagger(index = 0),
                                    strong = true,
                                    radius = 2.dp,
                                    auroraEdge = true,
                                    contentPadding = PaddingValues(22.dp),
                                ) {
                                    Column(Modifier.fillMaxWidth().labGridBackground(gridSize = 32.dp)) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                Modifier
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(SearchInk)
                                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                            ) {
                                                Text("NO MATCH / 0", style = Refract.type.monoSmall, color = SearchPaper)
                                            }
                                            Spacer(Modifier.weight(1f))
                                            LabCrosshair(color = c.inkPrimary, size = 22.dp)
                                        }
                                        Spacer(Modifier.height(14.dp))
                                        Text("没有找到匹配的笔记", style = Refract.type.display.copy(fontSize = 28.sp, lineHeight = 34.sp), color = c.inkPrimary)
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            "试试换一个关键词、放宽字段，或清除时间范围。",
                                            style = Refract.type.body,
                                            color = c.inkSecondary,
                                        )
                                        Spacer(Modifier.height(18.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            LimeAction(text = "放宽筛选条件", compact = true, onClick = viewModel::resetFilters)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "search-archive-deck") {
                            val highlightBg = c.amber.copy(alpha = if (c.isDark) 0.32f else 0.24f)
                            val archiveItems = remember(outcome.results, terms, highlightBg, c.inkPrimary) {
                                outcome.results.map { result ->
                                    ArchiveDeckItem(
                                        id = result.noteId,
                                        code = "X-" + result.noteId.toString().padStart(3, '0'),
                                        stickerCode = "NO." + result.noteId.toString().padStart(3, '0'),
                                        typeCode = when {
                                            result.blockKinds and BlockKinds.AUDIO != 0 -> "AUD"
                                            result.blockKinds and BlockKinds.IMAGE != 0 -> "IMG"
                                            else -> "DOC"
                                        },
                                        typeLabel = when {
                                            result.blockKinds and BlockKinds.AUDIO != 0 -> "音频档案"
                                            result.blockKinds and BlockKinds.IMAGE != 0 -> "图文档案"
                                            else -> "文本档案"
                                        },
                                        title = result.title.ifBlank { "未命名笔记" },
                                        body = highlightTerms(
                                            result.snippet.ifBlank { "匹配命中该档案索引，打开笔记查看完整内容。" },
                                            terms,
                                            highlightBg,
                                            c.inkPrimary,
                                        ),
                                        tags = result.tags.map { it.name },
                                        metaLabel = "MATCH FIELD",
                                        metaValue = result.matchedFields.sortedBy { it.ordinal }.joinToString(" / ") { it.label }.ifBlank { "全文" },
                                        dateLabel = formatResultDate(result.updatedAt),
                                    )
                                }
                            }
                            Box(Modifier.widthIn(max = 1080.dp).fillMaxWidth().fillParentMaxHeight(0.94f).padding(horizontal = 20.dp)) {
                                ArchiveDeck(
                                    items = archiveItems,
                                    modifier = Modifier.fillMaxSize(),
                                    onOpenItem = { noteId ->
                                        viewModel.rememberQuery()
                                        onOpenNote(noteId)
                                    },
                                )
                            }
                        }
                    }
                } else {
                    item(key = "search-discovery") {
                        Box(Modifier.widthIn(max = 980.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
                            DiscoveryPanel(
                                recent = state.recentSearches,
                                tags = state.tags,
                                onUseRecent = viewModel::useRecent,
                                onSearchTag = viewModel::searchTag,
                                onClearRecent = viewModel::clearRecent,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFromPicker || showToPicker) {
        val pickingFrom = showFromPicker
        key(pickingFrom) {
            SearchDatePickerDialog(
                title = if (pickingFrom) "选择起始日期" else "选择结束日期",
                confirmLabel = if (pickingFrom) "下一步" else "应用",
                initialMillis = if (pickingFrom) (p.fromMillis ?: System.currentTimeMillis()) else (p.toMillis ?: p.fromMillis ?: System.currentTimeMillis()),
                onDismiss = {
                    showFromPicker = false
                    showToPicker = false
                },
                onPicked = { picked ->
                    if (pickingFrom) {
                        viewModel.setCustomRange(picked, p.toMillis)
                        showFromPicker = false
                        showToPicker = true
                    } else {
                        viewModel.setCustomRange(p.fromMillis, picked)
                        showFromPicker = false
                        showToPicker = false
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiscoveryPanel(
    recent: List<String>,
    tags: List<Tag>,
    onUseRecent: (String) -> Unit,
    onSearchTag: (Tag) -> Unit,
    onClearRecent: () -> Unit,
) {
    val c = Refract.colors
    val clearInteraction = remember { MutableInteractionSource() }
    GlassPanel(
        modifier = Modifier.searchStagger(index = 0, stepMs = 0, durationMs = 380, riseDp = 14f),
        strong = true,
        radius = 2.dp,
        auroraEdge = true,
        contentPadding = PaddingValues(18.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (recent.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(SearchInk))
                    Spacer(Modifier.width(8.dp))
                    Text("最近搜索", style = Refract.type.title.copy(fontSize = 18.sp), color = c.inkPrimary, modifier = Modifier.weight(1f))
                    Box(
                        Modifier
                            .searchPressScale(clearInteraction)
                            .clip(RoundedCornerShape(2.dp))
                            .background(c.glassFill)
                            .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                            .clickable(interactionSource = clearInteraction, indication = null, role = Role.Button, onClick = onClearRecent)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text("清空", style = Refract.type.monoSmall, color = c.inkPrimary)
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recent.forEachIndexed { idx, query ->
                        TagChip(
                            label = query,
                            tone = TagTone.NEUTRAL,
                            leadingText = String.format(Locale.getDefault(), "%02d", idx + 1),
                            onClick = { onUseRecent(query) },
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                Spacer(Modifier.height(16.dp))
            }
            if (tags.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(c.acid).border(1.dp, SearchInk))
                    Spacer(Modifier.width(8.dp))
                    Text("常用标签", style = Refract.type.title.copy(fontSize = 18.sp), color = c.inkPrimary, modifier = Modifier.weight(1f))
                    Text("TAG INDEX", style = Refract.type.monoSmall, color = c.inkSecondary)
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tags.sortedBy { it.name.lowercase() }.take(14).forEachIndexed { idx, tag ->
                        TagChip(
                            label = tag.name,
                            tone = if (idx < 2) TagTone.DARK else TagTone.NEUTRAL,
                            leadingText = if (idx < 2) null else "#",
                            onClick = { onSearchTag(tag) },
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                Spacer(Modifier.height(16.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(c.amber))
                Spacer(Modifier.width(8.dp))
                Text("可以这样搜", style = Refract.type.title.copy(fontSize = 17.sp, lineHeight = 22.sp), color = c.inkPrimary)
            }
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(2.dp))
                    .background(c.glassFill)
                    .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                    .labGridBackground(gridSize = 28.dp)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HintRow("名称", "输入标题里的词，选择「名称」")
                HintRow("内容", "搜索正文、OCR 提取文字与音频转写")
                HintRow("标签", "输入标签名，例如「期末复习」")
                HintRow("时间", "选择今天 / 本周 / 本月，或自定义日期范围")
            }
        }
    }
}

@Composable
private fun HintRow(label: String, text: String) {
    val c = Refract.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(46.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(SearchInk)
                .padding(vertical = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = Refract.type.bodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = SearchPaper,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = Refract.type.bodySmall, color = c.inkSecondary, modifier = Modifier.weight(1f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchDatePickerDialog(
    title: String,
    confirmLabel: String,
    initialMillis: Long,
    onDismiss: () -> Unit,
    onPicked: (Long) -> Unit,
) {
    val c = Refract.colors
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            LimeAction(
                text = confirmLabel,
                onClick = { pickerState.selectedDateMillis?.let(onPicked) },
                compact = true,
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(2.dp),
            ) { Text("取消", color = c.inkPrimary) }
        },
        shape = RoundedCornerShape(4.dp),
        tonalElevation = 0.dp,
        colors = DatePickerDefaults.colors(
            containerColor = c.glassFillStrong,
        ),
    ) {
        Column {
            Text(title, style = Refract.type.title, color = c.inkPrimary, modifier = Modifier.padding(start = 24.dp, top = 18.dp))
            DatePicker(
                state = pickerState,
                showModeToggle = false,
                colors = DatePickerDefaults.colors(
                    containerColor = c.glassFillStrong,
                    selectedDayContainerColor = Color(0xFF0B0C0A),
                    selectedDayContentColor = Color(0xFFF5F4F0),
                    todayDateBorderColor = c.amber,
                    dividerColor = c.glassStroke,
                ),
            )
        }
    }
}

private fun highlightTerms(text: String, terms: List<String>, background: Color, foreground: Color): AnnotatedString {
    if (terms.isEmpty()) return AnnotatedString(text)
    val builder = AnnotatedString.Builder(text)
    val lower = text.lowercase(Locale.getDefault())
    terms.forEach { raw ->
        val term = raw.trim().lowercase(Locale.getDefault())
        if (term.isEmpty()) return@forEach
        var index = lower.indexOf(term)
        while (index >= 0) {
            builder.addStyle(SpanStyle(background = background, color = foreground, fontWeight = FontWeight.Bold), index, index + term.length)
            index = lower.indexOf(term, index + term.length)
        }
    }
    return builder.toAnnotatedString()
}

private fun timeRangeLabel(from: Long?, to: Long?): String {
    val pattern = "yyyy.MM.dd"
    val fmt = SimpleDateFormat(pattern, Locale.getDefault())
    return when {
        from == null && to == null -> "全部时间 · 不限制修改日期"
        from != null && to != null -> "${fmt.format(Date(from))} — ${fmt.format(Date(to))}"
        from != null -> "${fmt.format(Date(from))} 之后"
        else -> "${fmt.format(Date(to!!))} 之前"
    }
}

private fun formatResultDate(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val sameYear = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(now)) ==
        SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(timestamp))
    return SimpleDateFormat(if (sameYear) "MM.dd HH:mm" else "yyyy.MM.dd", Locale.getDefault()).format(Date(timestamp))
}
