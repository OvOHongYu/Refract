package com.refract.study.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.refract.study.core.RefractApp
import com.refract.study.core.model.AiConfigView
import com.refract.study.core.model.AsrConfigView
import com.refract.study.core.model.UserPreferences
import com.refract.study.designsystem.component.GlassIconButton
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.LabCodeBadge
import com.refract.study.designsystem.component.LabInfinityLogo
import com.refract.study.designsystem.component.LabSectionRule
import com.refract.study.designsystem.component.LimeAction
import com.refract.study.designsystem.component.SegmentedLens
import com.refract.study.designsystem.component.StatusChip
import com.refract.study.designsystem.component.StatusTone
import com.refract.study.designsystem.component.TagChip
import com.refract.study.designsystem.component.TagTone
import com.refract.study.designsystem.component.labGridBackground
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractColors
import com.refract.study.designsystem.theme.RefractDimens
import com.refract.study.designsystem.theme.RefractMotion
import com.refract.study.designsystem.theme.ThemePack
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val LabBlack = Color(0xFF0B0C0A)
private val LabPaper = Color(0xFFF5F4F0)

@Composable
private fun labEntranceProgress(delayMs: Int = 0): Float {
    val motion = Refract.motionEnabled
    val progress = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion, delayMs) {
        if (!motion) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            if (delayMs > 0) delay(delayMs.toLong())
            progress.animateTo(1f, tween(RefractMotion.BaseMs, easing = RefractMotion.Emphasized))
        }
    }
    return progress.value
}

private fun Modifier.labEntrance(progress: Float): Modifier = graphicsLayer {
    val p = progress.coerceIn(0f, 1f)
    alpha = p
    translationY = (1f - p) * 16.dp.toPx()
}

// ---------------------------------------------------------------------------- settings hub

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onOpenAi: () -> Unit,
    onOpenAsr: () -> Unit,
    onOpenBubble: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as RefractApp).container }
    val c = Refract.colors
    val prefs by container.settings.preferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val ai by container.settings.aiConfig.collectAsStateWithLifecycle(initialValue = AiConfigView("", "deepseek-chat", false, "", false))
    val asr by container.settings.asrConfig.collectAsStateWithLifecycle(initialValue = AsrConfigView("", "whisper-1", false, "", "auto", 20L * 1024 * 1024))
    val themePack = runCatching { ThemePack.valueOf(prefs.themePack) }.getOrDefault(ThemePack.MIST)
    val headerProgress = labEntranceProgress()
    val bodyProgress = labEntranceProgress(delayMs = 50)

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 980.dp)
                .fillMaxWidth()
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Column(Modifier.labEntrance(headerProgress)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(5.dp).background(c.acid))
                    Spacer(Modifier.width(8.dp))
                    Text("SYSTEM / CONFIG", style = Refract.type.label, color = c.inkSecondary)
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(5.dp).background(c.amber))
                    Spacer(Modifier.width(6.dp))
                    Text("LOCAL STORAGE", style = Refract.type.monoSmall, color = c.inkTertiary)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("设置", style = Refract.type.display, color = c.inkPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "把识别、整理与专注调成你习惯的样子。所有设置与密钥只保存在本机。",
                            style = Refract.type.bodySmall,
                            color = c.inkSecondary,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    LabCodeBadge(code = "SYS", label = "CONFIG", compact = true, accent = true)
                }
                Spacer(Modifier.height(12.dp))
                LabSectionRule(label = "REFRACT LAB / ANALYSIS OS")
            }
            Spacer(Modifier.height(14.dp))

            Column(Modifier.labEntrance(bodyProgress)) {
                SettingsSectionLabel("INTELLIGENCE / 智能与识别")
                SettingsCardRow(
                    index = "01",
                    icon = Icons.Outlined.AutoAwesome,
                    title = "AI 整理与润色",
                    subtitle = when {
                        ai.ready -> "已连接 · ${ai.model} · 密钥 ${ai.keyHint}"
                        !ai.hasKey -> "未配置 DeepSeek API Key，一键整理与润色暂不可用"
                        !ai.consent -> "已保存密钥，等待同意发送笔记文本"
                        else -> "接口地址或模型名称未填写完整"
                    },
                    statusText = if (ai.ready) "可用" else "待配置",
                    statusTone = if (ai.ready) StatusTone.SUCCESS else StatusTone.WARNING,
                    onClick = onOpenAi,
                )
                Spacer(Modifier.height(8.dp))
                SettingsCardRow(
                    index = "02",
                    icon = Icons.Outlined.GraphicEq,
                    title = "音频转写",
                    subtitle = when {
                        asr.ready -> "已连接 · ${asr.model} · ${languageLabel(asr.language)}"
                        !asr.hasKey -> "未配置转写服务（OpenAI 兼容接口），录音仍可保存与播放"
                        else -> "接口地址或模型名称未填写完整"
                    },
                    statusText = if (asr.ready) "可用" else "可选",
                    statusTone = if (asr.ready) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                    onClick = onOpenAsr,
                )

                Spacer(Modifier.height(20.dp))
                SettingsSectionLabel("CAPTURE / 记录与外观")
                SettingsCardRow(
                    index = "03",
                    icon = Icons.Outlined.TouchApp,
                    title = "后台速记悬浮球",
                    subtitle = if (prefs.bubbleEnabled) "已开启 · 前后台常驻贴边显示；支持速记、框选截图与搜索跳转" else "未开启 · 开启后悬浮球将在前台与后台常驻显示",
                    statusText = if (prefs.bubbleEnabled) "已开启" else "未开启",
                    statusTone = if (prefs.bubbleEnabled) StatusTone.ACCENT else StatusTone.NEUTRAL,
                    onClick = onOpenBubble,
                )
                Spacer(Modifier.height(8.dp))
                SettingsCardRow(
                    index = "04",
                    icon = Icons.Outlined.Palette,
                    title = "外观与动态效果",
                    subtitle = "当前主题：${themePack.label} / ${themePack.english}${if (prefs.reduceMotion) " · 已减少动态效果" else ""}",
                    statusText = themePack.label,
                    statusTone = StatusTone.NEUTRAL,
                    onClick = onOpenAppearance,
                )
                Spacer(Modifier.height(8.dp))
                SettingsCardRow(
                    index = "05",
                    icon = Icons.Outlined.History,
                    title = "AI 整理记录",
                    subtitle = "查看每一次整理，并恢复分类与标签到整理之前",
                    statusText = "查看",
                    statusTone = StatusTone.NEUTRAL,
                    onClick = onOpenHistory,
                )

                Spacer(Modifier.height(20.dp))
                SettingsSectionLabel("ABOUT / 关于折光")
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    strong = true,
                    radius = RefractDimens.cardRadius,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(LabBlack)
                                    .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                LabInfinityLogo(Modifier.size(width = 28.dp, height = 18.dp), color = LabPaper)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("折光 Refract", style = Refract.type.title, color = c.inkPrimary)
                                Text("VER 1.0.0 · LOCAL-FIRST ANALYSIS OS", style = Refract.type.monoSmall, color = c.inkTertiary)
                            }
                            Box(Modifier.size(6.dp).background(c.amber))
                        }
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "笔记、图片、音频与导入的场景默认只保存在这台设备上。图片文字识别在端侧完成；DeepSeek 只负责你主动触发的整理与润色，音频转写使用你配置的兼容接口。应用不做账号、云同步与遥测。",
                            style = Refract.type.bodySmall.copy(lineHeight = 21.sp),
                            color = c.inkSecondary,
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            TagChip(label = "本地优先", tone = TagTone.SELECTED)
                            TagChip(label = "自带密钥", tone = TagTone.NEUTRAL)
                            TagChip(label = "无云同步", tone = TagTone.NEUTRAL)
                        }
                    }
                }
            }
            Spacer(Modifier.height(36.dp))
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    LabSectionRule(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        label = text,
    )
}

@Composable
private fun SettingsCardRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    statusText: String,
    statusTone: StatusTone,
    onClick: () -> Unit,
    index: String = "",
) {
    val c = Refract.colors
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    GlassPanel(
        modifier = Modifier.fillMaxWidth().clip(shape).clickable(role = Role.Button, onClick = onClick),
        strong = true,
        radius = RefractDimens.cardRadius,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(LabBlack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = LabPaper, modifier = Modifier.size(21.dp))
                Box(Modifier.align(Alignment.BottomStart).padding(3.dp).size(4.dp).background(c.acid))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (index.isNotBlank()) {
                        Text(index, style = Refract.type.monoSmall, color = c.amber)
                        Spacer(Modifier.width(7.dp))
                    }
                    Text(title, style = Refract.type.title.copy(fontSize = 17.sp, lineHeight = 22.sp), color = c.inkPrimary)
                }
                Spacer(Modifier.height(3.dp))
                Text(subtitle, style = Refract.type.bodySmall, color = c.inkSecondary)
            }
            Spacer(Modifier.width(8.dp))
            StatusChip(text = statusText, tone = statusTone)
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "进入",
                tint = c.inkSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------- shared sub-screen helpers

@Composable
private fun SubScreenScaffold(
    overline: String,
    title: String,
    ghost: String,
    subtitle: String,
    onBack: () -> Unit,
    code: String = "CFG",
    content: @Composable () -> Unit,
) {
    val c = Refract.colors
    val headerProgress = labEntranceProgress()
    val contentProgress = labEntranceProgress(delayMs = 40)
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 880.dp)
                .fillMaxWidth()
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "返回设置", onBack)
                Spacer(Modifier.width(12.dp))
                Text("SYSTEM / CONFIG", style = Refract.type.label, color = c.inkSecondary, modifier = Modifier.weight(1f))
                Box(Modifier.size(5.dp).background(c.amber))
                Spacer(Modifier.width(6.dp))
                Text("仅保存在本机", style = Refract.type.monoSmall, color = c.inkTertiary)
            }
            Column(Modifier.labEntrance(headerProgress)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    LabCodeBadge(code = code, label = ghost, compact = true)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(overline.uppercase(), style = Refract.type.label, color = c.inkSecondary, maxLines = 2)
                        Spacer(Modifier.height(5.dp))
                        Text(title, style = Refract.type.display.copy(fontSize = 30.sp, lineHeight = 34.sp), color = c.inkPrimary)
                        Spacer(Modifier.height(7.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.width(34.dp).height(2.dp).background(c.inkPrimary))
                            Box(Modifier.width(7.dp).height(2.dp).background(c.acid))
                            Box(Modifier.weight(1f).height(1.dp).background(c.glassStroke))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(subtitle, style = Refract.type.bodySmall.copy(lineHeight = 20.sp), color = c.inkSecondary)
                Spacer(Modifier.height(8.dp))
                LabSectionRule(label = null)
            }
            Spacer(Modifier.height(12.dp))
            Column(Modifier.labEntrance(contentProgress)) {
                content()
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun ModuleCardHeader(code: String, title: String, label: String) {
    val c = Refract.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .clip(RoundedCornerShape(2.dp))
                .background(LabBlack)
                .padding(horizontal = 9.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(code, style = Refract.type.mono.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp), color = LabPaper)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Refract.type.title, color = c.inkPrimary)
            Text(label.uppercase(), style = Refract.type.monoSmall, color = c.inkTertiary)
        }
        Box(Modifier.size(5.dp).background(c.acid))
    }
}

@Composable
private fun SettingsToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val targetOffset = if (checked) 20.dp else 0.dp
    val animatedOffset by animateDpAsState(
        targetValue = targetOffset,
        animationSpec = tween(if (motion) RefractMotion.FastMs else 0, easing = RefractMotion.Snap),
        label = "settings-square-toggle",
    )
    val thumbOffset = if (motion) animatedOffset else targetOffset
    val trackShape = RoundedCornerShape(2.dp)
    Box(
        Modifier
            .alpha(if (enabled) 1f else 0.45f)
            .width(48.dp)
            .height(28.dp)
            .clip(trackShape)
            .background(if (checked) LabBlack else c.glassFillStrong)
            .border(1.dp, if (checked) LabBlack else c.glassStroke, trackShape)
            .clickable(enabled = enabled, role = Role.Switch) { onCheckedChange(!checked) },
    ) {
        Box(
            Modifier
                .offset(x = 3.dp + thumbOffset, y = 3.dp)
                .size(20.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(if (checked) c.acid else c.inkTertiary),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Box(Modifier.size(5.dp).background(LabBlack))
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    Row(modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Refract.type.title.copy(fontSize = 16.sp, lineHeight = 21.sp), color = c.inkPrimary)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, style = Refract.type.bodySmall, color = c.inkSecondary)
        }
        Spacer(Modifier.width(14.dp))
        SettingsToggle(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    password: Boolean = false,
    numeric: Boolean = false,
    singleLine: Boolean = true,
    supporting: String? = null,
) {
    val c = Refract.colors
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(4.dp).background(c.inkPrimary))
            Spacer(Modifier.width(6.dp))
            Text(label.uppercase(), style = Refract.type.label, color = c.inkSecondary)
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            textStyle = Refract.type.mono.copy(fontSize = 13.sp, lineHeight = 19.sp, color = c.inkPrimary),
            singleLine = singleLine,
            shape = RoundedCornerShape(2.dp),
            placeholder = { Text(placeholder, style = Refract.type.bodySmall, color = c.inkTertiary) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = c.inkPrimary,
                unfocusedTextColor = c.inkPrimary,
                cursorColor = c.amber,
                focusedBorderColor = c.inkPrimary,
                unfocusedBorderColor = c.glassStroke,
                focusedContainerColor = c.glassFill,
                unfocusedContainerColor = c.glassFill,
            ),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else if (numeric) KeyboardType.Number else KeyboardType.Uri),
            supportingText = supporting?.let { { Text(it, style = Refract.type.monoSmall.copy(fontSize = 10.sp, lineHeight = 15.sp), color = c.inkTertiary) } },
        )
    }
}

@Composable
private fun SquareTextAction(
    text: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    danger: Boolean = false,
) {
    val c = Refract.colors
    val accent = if (danger) c.danger else c.inkPrimary
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(accent.copy(alpha = if (danger) 0.07f else 0.04f))
            .border(1.dp, accent.copy(alpha = if (danger) 0.42f else 0.22f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
        } else {
            Box(Modifier.size(4.dp).background(accent))
        }
        Text(text, style = Refract.type.monoSmall.copy(fontSize = 10.sp), color = accent)
    }
}

// ---------------------------------------------------------------------------- AI settings

@Composable
fun AiSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as RefractApp).container }
    val c = Refract.colors
    val scope = rememberCoroutineScope()
    val config by container.settings.aiConfig.collectAsStateWithLifecycle(initialValue = null)
    var baseUrl by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf("") }
    var apiKey by rememberSaveable { mutableStateOf("") }
    var consent by rememberSaveable { mutableStateOf(false) }
    var loaded by rememberSaveable { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testOk by remember { mutableStateOf<Boolean?>(null) }
    var testMessage by remember { mutableStateOf("") }

    LaunchedEffect(config) {
        val current = config ?: return@LaunchedEffect
        if (!loaded) {
            baseUrl = current.baseUrl
            model = current.model
            consent = current.consent
            loaded = true
        }
    }

    SubScreenScaffold(
        overline = "DEEPSEEK / TEXT MODELS ONLY",
        title = "AI 整理与润色",
        ghost = "MODEL",
        subtitle = "DeepSeek 负责「一键整理」与「一键润色」，只接收完成文本任务所需的标题、正文节选与标签。图片与音频文件不会发送给它。",
        onBack = onBack,
        code = "AI",
    ) {
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            strong = true,
            radius = RefractDimens.cardRadius,
            contentPadding = PaddingValues(16.dp),
        ) {
            Column(Modifier.fillMaxWidth()) {
                ModuleCardHeader(code = "01", title = "连接配置", label = "ENDPOINT / CREDENTIALS")
                Spacer(Modifier.height(8.dp))
                Text("使用你自己的 DeepSeek API Key。密钥会由 Android Keystore 加密后保存在本机，不会写入日志或备份，也不会显示完整内容。", style = Refract.type.bodySmall, color = c.inkSecondary)
                Spacer(Modifier.height(14.dp))
                FormField(
                    label = "BASE URL",
                    value = baseUrl,
                    onValueChange = { baseUrl = it.trim() },
                    placeholder = "https://api.deepseek.com",
                    supporting = "默认 https://api.deepseek.com；仅允许 HTTPS（本机调试除外）",
                )
                Spacer(Modifier.height(10.dp))
                FormField(
                    label = "模型名称",
                    value = model,
                    onValueChange = { model = it.trim().take(60) },
                    placeholder = "deepseek-chat",
                    supporting = "默认 deepseek-chat；整理与润色需要支持 JSON 输出的对话模型",
                )
                Spacer(Modifier.height(10.dp))
                val keySaved = config?.hasKey == true
                FormField(
                    label = "API KEY",
                    value = apiKey,
                    onValueChange = { apiKey = it.trim() },
                    placeholder = if (keySaved) "已保存 ${config?.keyHint.orEmpty()} · 留空保持不变" else "sk-…",
                    password = true,
                    supporting = if (keySaved) "当前密钥：${config?.keyHint.orEmpty()}（加密保存）" else "尚未保存密钥",
                )
                if (keySaved) {
                    Spacer(Modifier.height(4.dp))
                    SquareTextAction(
                        text = "清除已保存的 API Key",
                        icon = Icons.Outlined.DeleteOutline,
                        danger = true,
                        onClick = {
                            scope.launch {
                                container.settings.clearAiKey()
                                testOk = null
                                testMessage = ""
                                container.messages.show("已清除 DeepSeek API Key")
                            }
                        },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                ToggleRow(
                    title = "允许将笔记文本发送给 AI 服务",
                    subtitle = "开启后，整理与润色才会真正向 DeepSeek 发送请求。每次发送只包含完成任务所需的文本。",
                    checked = consent,
                    onCheckedChange = { consent = it },
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LimeAction(
                        text = "保存设置",
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.Check,
                        enabled = baseUrl.isNotBlank() && model.isNotBlank(),
                        onClick = {
                            scope.launch {
                                container.settings.saveAiSettings(
                                    baseUrl = baseUrl,
                                    model = model,
                                    apiKey = apiKey.takeIf { it.isNotBlank() },
                                    consent = consent,
                                )
                                apiKey = ""
                                testOk = null
                                testMessage = ""
                                container.messages.show("AI 设置已保存")
                            }
                        },
                    )
                    LimeAction(
                        text = if (testing) "测试中…" else "测试连接",
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.Refresh,
                        loading = testing,
                        enabled = baseUrl.isNotBlank() && model.isNotBlank() && !testing,
                        onClick = {
                            testing = true
                            testOk = null
                            testMessage = ""
                            scope.launch {
                                val result = container.aiRepository.testAiConnection(
                                    baseUrl = baseUrl,
                                    model = model,
                                    apiKeyInput = apiKey.takeIf { it.isNotBlank() },
                                    consent = consent,
                                )
                                result.fold(
                                    onSuccess = {
                                        testOk = true
                                        testMessage = "连接成功，模型返回了有效的 JSON。别忘了保存设置。"
                                    },
                                    onFailure = { error ->
                                        testOk = false
                                        testMessage = error.message ?: "连接失败，请检查地址、模型与密钥"
                                    },
                                )
                                testing = false
                            }
                        },
                    )
                }
                if (testMessage.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    val ok = testOk == true
                    val signalColor = if (ok) c.success else c.danger
                    val resultShape = RoundedCornerShape(2.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(resultShape)
                            .background(signalColor.copy(alpha = 0.08f))
                            .border(1.dp, signalColor.copy(alpha = 0.42f), resultShape)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(6.dp).background(if (ok) c.acid else c.danger))
                        Spacer(Modifier.width(8.dp))
                        StatusChip(text = if (ok) "OK" else "ERROR", tone = if (ok) StatusTone.SUCCESS else StatusTone.ERROR)
                        Spacer(Modifier.width(10.dp))
                        Text(testMessage, style = Refract.type.bodySmall, color = c.inkPrimary, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            strong = true,
            radius = RefractDimens.cardRadius,
            contentPadding = PaddingValues(16.dp),
        ) {
            Column(Modifier.fillMaxWidth()) {
                ModuleCardHeader(code = "02", title = "工作方式与隐私", label = "DATA BOUNDARY")
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                Spacer(Modifier.height(6.dp))
                InfoLine("一键整理", "每条笔记只发送标题、正文前 1150 字与末尾 380 字、当前文件夹路径和标签；每批最多 8 条。", c)
                InfoLine("一键润色", "只发送选中的文本块（块 ID、类型与文本），网络返回对照稿后由你确认才写入。", c)
                InfoLine("本地识别", "图片 OCR 在设备端完成，不经过 DeepSeek；音频转写在「音频转写」中单独配置。", c)
                InfoLine("提示注入防护", "笔记正文被定界为数据，模型只被允许输出白名单 ID 与枚举动作；未知 ID 会被丢弃。", c)
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, text: String, c: RefractColors) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Row(Modifier.width(94.dp).padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(4.dp).background(c.amber))
            Spacer(Modifier.width(6.dp))
            Text(label, style = Refract.type.bodySmall.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp), color = c.inkPrimary)
        }
        Spacer(Modifier.width(6.dp))
        Box(Modifier.width(1.dp).fillMaxHeight().background(c.glassStroke))
        Spacer(Modifier.width(10.dp))
        Text(text, style = Refract.type.bodySmall.copy(lineHeight = 20.sp), color = c.inkSecondary, modifier = Modifier.weight(1f))
    }
}

// ---------------------------------------------------------------------------- ASR settings

@Composable
fun AsrSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as RefractApp).container }
    val c = Refract.colors
    val scope = rememberCoroutineScope()
    val config by container.settings.asrConfig.collectAsStateWithLifecycle(initialValue = null)
    var baseUrl by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf("") }
    var apiKey by rememberSaveable { mutableStateOf("") }
    var language by rememberSaveable { mutableStateOf("auto") }
    var maxMbText by rememberSaveable { mutableStateOf("20") }
    var loaded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(config) {
        val current = config ?: return@LaunchedEffect
        if (!loaded) {
            baseUrl = current.baseUrl
            model = current.model
            language = current.language
            maxMbText = (current.maxBytes / (1024L * 1024L)).coerceAtLeast(1L).toString()
            loaded = true
        }
    }

    SubScreenScaffold(
        overline = "OPENAI-COMPATIBLE / AUDIO TRANSCRIPTION",
        title = "音频转写",
        ghost = "VOICE",
        subtitle = "录音与导入的音频会自动排队转写。DeepSeek 文本模型不提供语音识别，因此这里使用可配置的 OpenAI 兼容转写接口。",
        onBack = onBack,
        code = "ASR",
    ) {
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            strong = true,
            radius = RefractDimens.cardRadius,
            contentPadding = PaddingValues(16.dp),
        ) {
            Column(Modifier.fillMaxWidth()) {
                ModuleCardHeader(code = "01", title = "转写服务", label = "AUDIO TRANSCRIPTION")
                Spacer(Modifier.height(8.dp))
                Text("调用 POST {Base URL}/audio/transcriptions，使用 multipart 上传 file、model、language 与 response_format=json，读取返回的 text 字段。", style = Refract.type.bodySmall, color = c.inkSecondary)
                Spacer(Modifier.height(14.dp))
                FormField(
                    label = "BASE URL（请包含版本段）",
                    value = baseUrl,
                    onValueChange = { baseUrl = it.trim() },
                    placeholder = "https://api.example.com/v1",
                    supporting = "示例：https://api.example.com/v1；应用会拼接 /audio/transcriptions",
                )
                Spacer(Modifier.height(10.dp))
                FormField(
                    label = "模型名称",
                    value = model,
                    onValueChange = { model = it.trim().take(60) },
                    placeholder = "whisper-1",
                    supporting = "填写你的服务商提供的音频转写模型名称",
                )
                Spacer(Modifier.height(10.dp))
                val keySaved = config?.hasKey == true
                FormField(
                    label = "API KEY",
                    value = apiKey,
                    onValueChange = { apiKey = it.trim() },
                    placeholder = if (keySaved) "已保存 ${config?.keyHint.orEmpty()} · 留空保持不变" else "服务商 API Key",
                    password = true,
                    supporting = if (keySaved) "当前密钥：${config?.keyHint.orEmpty()}（加密保存）" else "尚未保存密钥",
                )
                if (keySaved) {
                    Spacer(Modifier.height(4.dp))
                    SquareTextAction(
                        text = "清除已保存的转写密钥",
                        icon = Icons.Outlined.DeleteOutline,
                        danger = true,
                        onClick = {
                            scope.launch {
                                container.settings.clearAsrKey()
                                container.messages.show("已清除音频转写 API Key")
                            }
                        },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(4.dp).background(c.inkPrimary))
                    Spacer(Modifier.width(6.dp))
                    Text("识别语言", style = Refract.type.label, color = c.inkSecondary)
                }
                Spacer(Modifier.height(8.dp))
                SegmentedLens(
                    options = listOf("auto", "zh", "en"),
                    selected = language,
                    label = { code -> when (code) { "zh" -> "中文"; "en" -> "English"; else -> "自动检测" } },
                    onSelect = { language = it },
                )
                Spacer(Modifier.height(12.dp))
                FormField(
                    label = "单个音频大小上限（MB）",
                    value = maxMbText,
                    onValueChange = { input -> maxMbText = input.filter { it.isDigit() }.take(3) },
                    placeholder = "20",
                    numeric = true,
                    supporting = "默认 20 MB。超过上限的音频会保留可播放，但转写会提示压缩文件或调大上限；录音本身较小，通常不会触发。",
                )
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LimeAction(
                        text = "保存设置",
                        icon = Icons.Outlined.Check,
                        enabled = baseUrl.isNotBlank() && model.isNotBlank() && maxMbText.isNotBlank(),
                        onClick = {
                            val mb = maxMbText.toLongOrNull()?.coerceIn(1L, 200L) ?: 20L
                            scope.launch {
                                container.settings.saveAsrSettings(
                                    baseUrl = baseUrl,
                                    model = model,
                                    apiKey = apiKey.takeIf { it.isNotBlank() },
                                    language = language,
                                    maxBytes = mb * 1024L * 1024L,
                                )
                                apiKey = ""
                                container.messages.show("音频转写设置已保存")
                            }
                        },
                    )
                    Spacer(Modifier.weight(1f))
                    StatusChip(
                        text = if (config?.ready == true) "READY" else "STANDBY",
                        tone = if (config?.ready == true) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (config?.ready == true) "当前状态：已配置，新的录音会自动转写" else "当前状态：未配置，录音会保留并标记「未配置转写」",
                    style = Refract.type.bodySmall,
                    color = if (config?.ready == true) c.inkPrimary else c.inkSecondary,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            strong = true,
            radius = RefractDimens.cardRadius,
            contentPadding = PaddingValues(16.dp),
        ) {
            Column(Modifier.fillMaxWidth()) {
                ModuleCardHeader(code = "02", title = "转写流水线", label = "PIPELINE / RETRY")
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                Spacer(Modifier.height(6.dp))
                InfoLine("录音", "AAC / M4A，16 kHz 单声道，约 64 kbps；保存后立即播放，转写在联网时后台进行。", c)
                InfoLine("失败重试", "网络错误、429 与 5xx 会自动指数退避重试（最多 3 次）；401 / 403 会直接提示检查密钥。", c)
                InfoLine("隐私", "音频只发送给你配置的转写服务；不发送给 DeepSeek，也不经过任何中转服务器。", c)
            }
        }
    }
}

private fun languageLabel(code: String): String = when (code) {
    "zh" -> "中文"
    "en" -> "英文"
    else -> "自动检测"
}

// ---------------------------------------------------------------------------- appearance

@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as RefractApp).container }
    val c = Refract.colors
    val scope = rememberCoroutineScope()
    val prefs by container.settings.preferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val currentPack = runCatching { ThemePack.valueOf(prefs.themePack) }.getOrDefault(ThemePack.MIST)

    SubScreenScaffold(
        overline = "APPEARANCE MODULE",
        title = "外观与动态效果",
        ghost = "THEME",
        subtitle = "三套主题共享方角细线框、黑底标识与等宽微标体系：分析白、档案纸与黑场监测。切换即时生效。",
        onBack = onBack,
        code = "UI",
    ) {
        LabSectionRule(modifier = Modifier.padding(bottom = 10.dp), label = "THEME PACK / 主题包")
        ThemePack.values().forEachIndexed { index, pack ->
            ThemeCard(
                pack = pack,
                index = index + 1,
                selected = pack == currentPack,
                onClick = {
                    scope.launch {
                        container.settings.setThemePack(pack.name)
                        container.messages.show("已切换主题：${pack.label} / ${pack.english}")
                    }
                },
            )
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(6.dp))
        LabSectionRule(modifier = Modifier.padding(bottom = 10.dp), label = "MOTION & HAPTICS / 动效与触感")
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            strong = true,
            radius = RefractDimens.cardRadius,
            contentPadding = PaddingValues(16.dp),
        ) {
            Column(Modifier.fillMaxWidth()) {
                ModuleCardHeader(code = "M", title = "动效与触感", label = "MOTION & HAPTICS")
                Spacer(Modifier.height(4.dp))
                ToggleRow(
                    title = "转场动画",
                    subtitle = "开启页面切换时的黑场形状变形与转场过渡动画；关闭后页面立即切换。",
                    checked = prefs.transitionEnabled,
                    onCheckedChange = { value ->
                        scope.launch { container.settings.setTransitionEnabled(value) }
                    },
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                ToggleRow(
                    title = "减少动态效果",
                    subtitle = "关闭入场位移、标签擦除与装饰动画；保留即时状态反馈。",
                    checked = prefs.reduceMotion,
                    onCheckedChange = { value ->
                        scope.launch { container.settings.setReduceMotion(value) }
                    },
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                ToggleRow(
                    title = "触感反馈",
                    subtitle = "选择、拖动吸附、保存与整理时给出轻触觉。若系统关闭了触感，这里不会覆盖系统设置。",
                    checked = prefs.haptics,
                    onCheckedChange = { value ->
                        scope.launch { container.settings.setHaptics(value) }
                    },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "开启「减少动态效果」后，入场位移、打字揭示与环境场漂移均立即呈现最终状态。",
                    style = Refract.type.monoSmall.copy(fontSize = 10.sp, lineHeight = 15.sp),
                    color = c.inkTertiary,
                )
            }
        }
    }
}

@Composable
private fun ThemeCard(pack: ThemePack, selected: Boolean, onClick: () -> Unit, index: Int = 1) {
    val c = Refract.colors
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    val (swatchBg, swatchSurface, swatchAccent) = when (pack) {
        ThemePack.MIST -> Triple(Color(0xFFE5E3DF), Color(0xFFF5F4F0), Color(0xFF0B0C0A))
        ThemePack.PAPER -> Triple(Color(0xFFECEAE5), Color(0xFFF9F7F2), Color(0xFFE47E19))
        ThemePack.OBSIDIAN -> Triple(Color(0xFF111210), Color(0xFFECEAE4), Color(0xFFC0E332))
    }
    val swatchInk = if (pack == ThemePack.OBSIDIAN) Color(0xFFECEAE4) else Color(0xFF0B0C0A)
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(role = Role.RadioButton, onClick = onClick),
        strong = true,
        radius = RefractDimens.cardRadius,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(120.dp)
                    .height(92.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(swatchBg)
                    .labGridBackground(gridSize = 18.dp, color = swatchInk)
                    .border(1.dp, swatchInk.copy(alpha = 0.28f), RoundedCornerShape(2.dp)),
            ) {
                Column(
                    Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth(0.78f)
                        .clip(RoundedCornerShape(2.dp))
                        .background(swatchSurface)
                        .border(1.dp, swatchInk.copy(alpha = 0.25f), RoundedCornerShape(2.dp))
                        .padding(7.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(18.dp).clip(RoundedCornerShape(1.dp)).background(LabBlack),
                            contentAlignment = Alignment.Center,
                        ) {
                            LabInfinityLogo(Modifier.size(width = 12.dp, height = 8.dp), color = LabPaper)
                        }
                        Spacer(Modifier.width(5.dp))
                        Box(Modifier.weight(1f).height(3.dp).background(swatchInk.copy(alpha = 0.28f)))
                        Spacer(Modifier.width(5.dp))
                        Box(Modifier.size(5.dp).background(swatchAccent))
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth(0.84f).height(2.dp).background(swatchInk.copy(alpha = 0.20f)))
                    Spacer(Modifier.height(3.dp))
                    Box(Modifier.fillMaxWidth(0.56f).height(2.dp).background(swatchInk.copy(alpha = 0.14f)))
                }
                Text(
                    "0$index",
                    style = Refract.type.monoSmall.copy(fontSize = 8.sp),
                    color = swatchInk.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(pack.label, style = Refract.type.title.copy(fontSize = 18.sp), color = c.inkPrimary, modifier = Modifier.weight(1f))
                    Box(
                        Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (selected) LabBlack else Color.Transparent)
                            .border(1.dp, if (selected) LabBlack else c.glassStroke, RoundedCornerShape(2.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Box(Modifier.size(6.dp).background(c.acid))
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(pack.english, style = Refract.type.monoSmall, color = c.inkSecondary)
                Spacer(Modifier.height(6.dp))
                Text(
                    when (pack) {
                        ThemePack.MIST -> "暖雾白底、细黑网格与黑底标识，信号黄绿与琥珀橙只做定位点。"
                        ThemePack.PAPER -> "暖象牙档案纸与黑字标签，适合长时间阅读与批注。"
                        ThemePack.OBSIDIAN -> "反相黑场终端与白色细线框，保留同款方角与几何标记。"
                    },
                    style = Refract.type.bodySmall.copy(lineHeight = 19.sp),
                    color = c.inkSecondary,
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(4.dp).background(if (selected) c.acid else c.inkTertiary))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (selected) "ACTIVE / 使用中" else "点击切换",
                        style = Refract.type.monoSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) c.inkPrimary else c.inkTertiary,
                    )
                }
            }
        }
    }
}
