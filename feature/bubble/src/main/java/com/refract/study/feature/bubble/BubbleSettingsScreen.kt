package com.refract.study.feature.bubble

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.refract.study.core.RefractApp
import com.refract.study.designsystem.component.GlassIconButton
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.LabCodeBadge
import com.refract.study.designsystem.component.LabInfinityLogo
import com.refract.study.designsystem.component.LabSectionRule
import com.refract.study.designsystem.component.LimeAction
import com.refract.study.designsystem.component.TagChip
import com.refract.study.designsystem.component.TagTone
import com.refract.study.designsystem.component.labGridBackground
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractDimens
import com.refract.study.designsystem.theme.RefractMotion
import kotlinx.coroutines.launch

private val BubbleLabBlack = Color(0xFF0B0C0A)
private val BubbleLabPaper = Color(0xFFF5F4F0)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BubbleSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as RefractApp).container }
    val prefs by container.settings.preferences.collectAsStateWithLifecycle(initialValue = com.refract.study.core.model.UserPreferences())
    val c = Refract.colors
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var canDraw by remember { mutableStateOf(BubbleController.canDrawOverlays(context)) }
    var pendingEnable by remember { mutableStateOf(false) }
    var notificationsGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED ||
                android.os.Build.VERSION.SDK_INT < 33,
        )
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsGranted = granted
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canDraw = BubbleController.canDrawOverlays(context)
                notificationsGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED ||
                    android.os.Build.VERSION.SDK_INT < 33
                if (pendingEnable && canDraw) {
                    pendingEnable = false
                    scope.launch {
                        container.settings.setBubbleEnabled(true)
                        BubbleController.sync(context)
                        container.messages.show("速记悬浮球已开启，将在前台与后台常驻显示")
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(onBack = onBack)

    fun requestOverlayPermission() {
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    fun setEnabled(enable: Boolean) {
        if (enable) {
            if (!BubbleController.canDrawOverlays(context)) {
                pendingEnable = true
                requestOverlayPermission()
            } else {
                scope.launch {
                    container.settings.setBubbleEnabled(true)
                    BubbleController.sync(context)
                    container.messages.show("速记悬浮球已开启，将在前台与后台常驻显示")
                }
            }
        } else {
            pendingEnable = false
            scope.launch {
                container.settings.setBubbleEnabled(false)
                container.messages.show("后台速记悬浮球已关闭")
            }
        }
    }

    val motion = Refract.motionEnabled
    val entrance = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) {
            entrance.snapTo(0f)
            entrance.animateTo(1f, tween(RefractMotion.BaseMs, easing = RefractMotion.Emphasized))
        } else {
            entrance.snapTo(1f)
        }
    }
    val active = prefs.bubbleEnabled && canDraw

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "返回设置", onBack)
                Spacer(Modifier.width(12.dp))
                Text("OVERLAY CONTROL", style = Refract.type.label, color = c.inkSecondary, modifier = Modifier.weight(1f))
                Box(Modifier.size(5.dp).background(if (active) c.acid else c.amber))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (active) "已开启" else "未开启",
                    style = Refract.type.monoSmall,
                    color = if (active) c.inkPrimary else c.inkTertiary,
                )
            }
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = entrance.value.coerceIn(0f, 1f)
                            alpha = p
                            translationY = (1f - p) * 16.dp.toPx()
                        }
                        .padding(horizontal = 20.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(5.dp).background(c.acid))
                                Spacer(Modifier.width(7.dp))
                                Text("BUBBLE / 后台速记球", style = Refract.type.label, color = c.inkSecondary)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("悬浮球", style = Refract.type.display.copy(fontSize = 32.sp, lineHeight = 36.sp), color = c.inkPrimary)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "开启后，一枚贴边的速记球会常驻在屏幕边缘（无论折光在前台还是后台）。点按即可速记、多选图片、框选屏幕区域截图，或快捷搜索笔记直接跳转编辑。",
                                style = Refract.type.bodySmall,
                                color = c.inkSecondary,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        LabCodeBadge(code = "OVR", label = "BUBBLE", compact = true, accent = !active)
                    }
                    Spacer(Modifier.height(10.dp))
                    LabSectionRule(label = "OVERLAY CONTROL")
                    Spacer(Modifier.height(14.dp))

                    // visual preview: mini matte stage + black/white UI plate + docked square badge
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        strong = true,
                        radius = RefractDimens.cardRadius,
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(166.dp)
                                .background(c.bgBase.copy(alpha = if (c.isDark) 0.55f else 0.65f))
                                .labGridBackground(gridSize = 22.dp, color = c.inkPrimary)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(vertical = 14.dp)) {
                                Text("PREVIEW / 边缘停靠", style = Refract.type.label, color = c.inkSecondary)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "只露出一点，也随时能写。",
                                    style = Refract.type.heading.copy(fontSize = 21.sp, lineHeight = 26.sp),
                                    color = c.inkPrimary,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "拖动可换边或调整高度；前后台均常驻显示。",
                                    style = Refract.type.bodySmall.copy(fontSize = 12.sp, lineHeight = 18.sp),
                                    color = c.inkSecondary,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Box(
                                Modifier
                                    .width(116.dp)
                                    .fillMaxHeight()
                                    .padding(vertical = 18.dp),
                            ) {
                                // mini host-app window with white plate and black title strip
                                Column(
                                    Modifier
                                        .align(Alignment.CenterStart)
                                        .width(88.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(c.glassFillStrong)
                                        .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp)),
                                ) {
                                    Box(Modifier.fillMaxWidth().height(10.dp).background(BubbleLabBlack))
                                    Spacer(Modifier.height(10.dp))
                                    Box(Modifier.padding(horizontal = 8.dp).fillMaxWidth(0.8f).height(3.dp).background(c.inkPrimary.copy(alpha = 0.24f)))
                                    Spacer(Modifier.height(5.dp))
                                    Box(Modifier.padding(horizontal = 8.dp).fillMaxWidth(0.55f).height(3.dp).background(c.inkPrimary.copy(alpha = 0.16f)))
                                    Spacer(Modifier.height(5.dp))
                                    Box(Modifier.padding(horizontal = 8.dp).fillMaxWidth(0.7f).height(3.dp).background(c.inkPrimary.copy(alpha = 0.16f)))
                                }
                                // screen-edge guide line
                                Box(
                                    Modifier
                                        .align(Alignment.CenterStart)
                                        .offset(x = 87.5.dp)
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(c.inkPrimary.copy(alpha = 0.45f)),
                                )
                                // floating square badge half-docked on the window edge
                                Box(
                                    Modifier
                                        .align(Alignment.CenterStart)
                                        .offset(x = 60.dp)
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(BubbleLabBlack)
                                        .border(1.dp, BubbleLabPaper.copy(alpha = 0.24f), RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    LabInfinityLogo(Modifier.size(width = 34.dp, height = 24.dp), color = BubbleLabPaper)
                                    Box(Modifier.align(Alignment.BottomStart).padding(6.dp).size(5.dp).background(c.acid))
                                    Box(
                                        Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(9.dp)
                                            .clip(RoundedCornerShape(1.dp))
                                            .background(c.amber)
                                            .border(1.dp, BubbleLabBlack, RoundedCornerShape(1.dp)),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    // permissions card
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        strong = true,
                        radius = RefractDimens.cardRadius,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            BubbleSectionHeader(code = "01", title = "权限模块", label = "PERMISSIONS")
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                            Spacer(Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("悬浮窗权限", style = Refract.type.title, color = c.inkPrimary)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        if (canDraw) "已授权，可在其他应用之上显示悬浮球。" else "未授权。需要「显示在其他应用上层」才能显示悬浮球。",
                                        style = Refract.type.bodySmall,
                                        color = if (canDraw) c.inkSecondary else c.warning,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                if (canDraw) {
                                    GrantedSquareBadge()
                                } else {
                                    LimeAction(
                                        text = "去授权",
                                        compact = true,
                                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                                        onClick = { requestOverlayPermission() },
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                            Spacer(Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("通知权限", style = Refract.type.title.copy(fontSize = 17.sp), color = c.inkPrimary)
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        if (notificationsGranted) "已授权。悬浮球在后台运行时需要一条低优先级常驻通知（仅后台出现）。"
                                        else "未授权。建议允许通知，便于了解悬浮球正在后台运行。",
                                        style = Refract.type.bodySmall,
                                        color = c.inkSecondary,
                                    )
                                }
                                if (!notificationsGranted) {
                                    Spacer(Modifier.width(10.dp))
                                    LimeAction(
                                        text = "允许通知",
                                        compact = true,
                                        icon = Icons.Outlined.NotificationsActive,
                                        onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    )
                                } else {
                                    Spacer(Modifier.width(10.dp))
                                    GrantedSquareBadge()
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    // main switch
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        strong = true,
                        radius = RefractDimens.cardRadius,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            BubbleSectionHeader(code = "02", title = "运行控制", label = "OVERLAY SWITCH")
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("后台速记悬浮球", style = Refract.type.title, color = c.inkPrimary)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        when {
                                            pendingEnable -> "等待悬浮窗授权。授权返回后会自动开启。"
                                            prefs.bubbleEnabled && !canDraw -> "系统里的悬浮窗权限已被关闭，悬浮球暂时无法显示。"
                                            prefs.bubbleEnabled -> "已开启。悬浮球将在折光前台与后台常驻显示（专注屏蔽规则除外）。"
                                            else -> "默认关闭。开启后才会在离开折光时显示。"
                                        },
                                        style = Refract.type.bodySmall,
                                        color = if (pendingEnable) c.warning else c.inkSecondary,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                TogglePill(checked = prefs.bubbleEnabled, onCheckedChange = ::setEnabled)
                            }
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("专注期间隐藏", style = Refract.type.title.copy(fontSize = 17.sp), color = c.inkPrimary)
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        "番茄钟处于专注或暂停状态时，不显示悬浮球，以免打断沉浸感。",
                                        style = Refract.type.bodySmall,
                                        color = c.inkSecondary,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                TogglePill(
                                    checked = prefs.bubbleSuppressDuringFocus,
                                    onCheckedChange = { value ->
                                        scope.launch { container.settings.setBubbleSuppressDuringFocus(value) }
                                    },
                                )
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
                            BubbleSectionHeader(code = "03", title = "它是怎样工作的", label = "WORKFLOW")
                            Spacer(Modifier.height(10.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                            Spacer(Modifier.height(8.dp))
                            StepRow("01", "按 Home 离开折光时，悬浮球出现在屏幕边缘，半隐藏在边框里。")
                            StepRow("02", "拖动可换边与调整高度；松手后自动吸附并记住位置。")
                            StepRow("03", "点按悬浮球打开速记面板，保存后回到待整理收件箱，OCR / 转写随后在后台完成。")
                            StepRow("04", "无论从图标、最近任务还是面板里的「打开折光」回到应用，悬浮球都会自动关闭。")
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                TagChip(label = "仅在后台显示", tone = TagTone.NEUTRAL)
                                TagChip(label = "可随时关闭", tone = TagTone.NEUTRAL)
                                TagChip(label = "锁屏自动隐藏", tone = TagTone.NEUTRAL)
                            }
                        }
                    }
                    Spacer(Modifier.height(36.dp))
                }
            }
        }
    }
}

@Composable
private fun BubbleSectionHeader(code: String, title: String, label: String) {
    val c = Refract.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .clip(RoundedCornerShape(2.dp))
                .background(BubbleLabBlack)
                .padding(horizontal = 8.dp, vertical = 5.dp),
        ) {
            Text(code, style = Refract.type.mono.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp), color = BubbleLabPaper)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Refract.type.title.copy(fontSize = 18.sp, lineHeight = 22.sp), color = c.inkPrimary)
            Text(label, style = Refract.type.monoSmall, color = c.inkTertiary)
        }
        Box(Modifier.size(5.dp).background(c.amber))
    }
}

@Composable
private fun GrantedSquareBadge() {
    val c = Refract.colors
    Box(
        Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(BubbleLabBlack),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Check, contentDescription = null, tint = c.acid, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun TogglePill(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val targetOffset = if (checked) 20.dp else 0.dp
    val animatedOffset by animateDpAsState(
        targetValue = targetOffset,
        animationSpec = tween(if (motion) RefractMotion.FastMs else 0, easing = RefractMotion.Snap),
        label = "bubble-square-toggle",
    )
    val thumbOffset = if (motion) animatedOffset else targetOffset
    val shape = RoundedCornerShape(2.dp)
    Box(
        Modifier
            .width(48.dp)
            .height(28.dp)
            .clip(shape)
            .background(if (checked) BubbleLabBlack else c.glassFillStrong)
            .border(1.dp, if (checked) BubbleLabBlack else c.glassStroke, shape)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) },
    ) {
        Box(
            Modifier
                .offset(x = 3.dp + thumbOffset, y = 3.dp)
                .size(20.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(if (checked) c.acid else c.inkTertiary),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Box(Modifier.size(5.dp).background(BubbleLabBlack))
        }
    }
}

@Composable
private fun StepRow(number: String, text: String) {
    val c = Refract.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .width(28.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(BubbleLabBlack),
            contentAlignment = Alignment.Center,
        ) {
            Text(number, style = Refract.type.monoSmall.copy(fontWeight = FontWeight.Bold), color = BubbleLabPaper)
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = Refract.type.bodySmall, color = c.inkSecondary, modifier = Modifier.weight(1f).padding(top = 1.dp))
    }
}
