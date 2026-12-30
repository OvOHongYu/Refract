package com.refract.study.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.refract.study.designsystem.component.BrandMark
import com.refract.study.designsystem.component.LabCrosshair
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractMotion

private data class NavItem(val route: String, val label: String, val code: String, val icon: ImageVector)

private val NAV_ITEMS = listOf(
    NavItem("library", "笔记库", "LIB", Icons.AutoMirrored.Outlined.Article),
    NavItem("focus", "专注", "FOC", Icons.Outlined.Timer),
    NavItem("settings", "设置", "SYS", Icons.Outlined.Settings),
)

private val ShellBlack = Color(0xFF0B0C0A)
private val ShellPaper = Color(0xFFF5F4F0)

@Composable
fun AdaptiveShell(
    navController: NavHostController,
    currentRoute: String?,
    onNavigate: (String, () -> Unit) -> Unit = { _, action -> action() },
    content: @Composable () -> Unit,
) {
    val c = Refract.colors
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val immersive = currentRoute?.startsWith("focus") == true || currentRoute?.startsWith("editor") == true
    if (immersive) {
        Box(Modifier.fillMaxSize()) { content() }
        return
    }
    val showChrome = currentRoute == "library" || currentRoute == "settings"

    fun go(item: NavItem) {
        if (item.route == "focus") {
            if (currentRoute != "focus") {
                onNavigate(item.route) { navController.navigate("focus") { launchSingleTop = true } }
            }
            return
        }
        if (currentRoute == item.route) return
        onNavigate(item.route) {
            navController.navigate(item.route) {
                popUpTo("library") { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    if (wide) {
        Row(Modifier.fillMaxSize()) {
            if (showChrome) {
                Box(
                    Modifier
                        .width(88.dp)
                        .fillMaxHeight()
                        .background(c.glassFillStrong)
                        .border(width = 1.dp, color = c.glassStroke)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        BrandMark(size = 40.dp)
                        Spacer(Modifier.height(5.dp))
                        Text("ANALYSIS OS", style = Refract.type.monoSmall.copy(fontSize = 8.sp, letterSpacing = 0.6.sp), color = c.inkSecondary)
                        Spacer(Modifier.height(26.dp))
                        Box(Modifier.width(1.dp).height(18.dp).background(c.inkPrimary.copy(alpha = 0.3f)))
                        Spacer(Modifier.height(10.dp))
                        NAV_ITEMS.forEach { item ->
                            RailItem(item = item, selected = currentRoute == item.route, onClick = { go(item) })
                            Spacer(Modifier.height(10.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        LabCrosshair(size = 14.dp)
                        Spacer(Modifier.height(8.dp))
                        Text("RL/", style = Refract.type.monoSmall, color = c.inkTertiary)
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight()) { content() }
        }
    } else {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().padding(bottom = if (showChrome) 80.dp else 0.dp)) {
                content()
            }
            if (showChrome) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .shadow(elevation = 8.dp, shape = RoundedCornerShape(4.dp), ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.14f))
                            .clip(RoundedCornerShape(4.dp))
                            .background(c.glassFillStrong)
                            .border(1.dp, c.glassStroke, RoundedCornerShape(4.dp))
                            .padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NAV_ITEMS.forEachIndexed { index, item ->
                            if (index > 0) Box(Modifier.width(1.dp).height(24.dp).background(c.glassStroke))
                            Box(Modifier.weight(1f)) {
                                BottomItem(item = item, selected = currentRoute == item.route, onClick = { go(item) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RailItem(item: NavItem, selected: Boolean, onClick: () -> Unit) {
    val c = Refract.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(if (pressed) 0.94f else 1f, label = "rail-scale")
    val bg by animateColorAsState(if (selected) ShellBlack else Color.Transparent, tween(RefractMotion.FastMs), label = "rail-bg")
    val fg by animateColorAsState(if (selected) ShellPaper else c.inkSecondary, tween(RefractMotion.FastMs), label = "rail-fg")
    Column(
        modifier = Modifier
            .width(68.dp)
            .height(64.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(2.dp))
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (selected) Box(Modifier.size(4.dp).background(c.acid))
            Icon(item.icon, contentDescription = item.label, tint = fg, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(
            item.label,
            style = Refract.type.monoSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun BottomItem(item: NavItem, selected: Boolean, onClick: () -> Unit) {
    val c = Refract.colors
    val bg by animateColorAsState(if (selected) ShellBlack else Color.Transparent, tween(RefractMotion.FastMs), label = "bottom-bg")
    val fg by animateColorAsState(if (selected) ShellPaper else c.inkSecondary, tween(RefractMotion.FastMs), label = "bottom-fg")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(2.dp))
            .background(bg)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (selected) {
            Box(Modifier.size(5.dp).background(c.acid))
            Spacer(Modifier.width(6.dp))
        }
        Icon(item.icon, contentDescription = item.label, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            item.label,
            style = Refract.type.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1,
        )
    }
}
