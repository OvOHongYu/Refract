package com.refract.study.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.refract.study.core.AppContainer
import com.refract.study.designsystem.component.AmbientField
import com.refract.study.designsystem.component.WarpTransitionOverlay
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractMotion
import com.refract.study.feature.bubble.BubbleSettingsScreen
import com.refract.study.feature.editor.EditorScreen
import com.refract.study.feature.organize.OrganizeHistoryScreen
import com.refract.study.feature.organize.OrganizeScreen
import com.refract.study.feature.pomodoro.PomodoroScreen
import com.refract.study.feature.search.SearchScreen
import com.refract.study.feature.settings.AiSettingsScreen
import com.refract.study.feature.settings.AppearanceScreen
import com.refract.study.feature.settings.AsrSettingsScreen
import com.refract.study.feature.settings.SettingsScreen

private val RootBlack = Color(0xFF0B0C0A)
private val RootPaper = Color(0xFFF5F4F0)

private fun editorRoute(noteId: Long, focusBlockId: String? = null, record: Boolean = false): String =
    "editor?noteId=$noteId&record=$record&focus=${Uri.encode(focusBlockId.orEmpty())}"

private fun organizeRoute(ids: List<Long>, previewOnly: Boolean): String =
    "organize?ids=${ids.joinToString(",")}&preview=$previewOnly"

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isZoomRoute(route: String?): Boolean =
    route?.startsWith("focus") == true || route?.startsWith("editor") == true

// Geometric push/scale transitions only — no alpha cross-dissolve between screens (shutter morph covers the cut).
private fun AnimatedContentTransitionScope<NavBackStackEntry>.labEnter(): EnterTransition =
    if (isZoomRoute(targetState.destination.route)) {
        scaleIn(
            initialScale = 0.90f,
            animationSpec = androidx.compose.animation.core.tween(RefractMotion.BaseMs, easing = RefractMotion.LabPush),
        )
    } else {
        slideInHorizontally(
            initialOffsetX = { it },
            animationSpec = androidx.compose.animation.core.tween(RefractMotion.PushMs, easing = RefractMotion.LabPush),
        )
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.labExit(): ExitTransition =
    if (isZoomRoute(targetState.destination.route) || isZoomRoute(initialState.destination.route)) {
        scaleOut(
            targetScale = 1.04f,
            animationSpec = androidx.compose.animation.core.tween(RefractMotion.BaseMs, easing = RefractMotion.LabPush),
        )
    } else {
        slideOutHorizontally(
            targetOffsetX = { -it / 4 },
            animationSpec = androidx.compose.animation.core.tween(RefractMotion.PushMs, easing = RefractMotion.LabPush),
        )
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.labPopEnter(): EnterTransition =
    if (isZoomRoute(initialState.destination.route) || isZoomRoute(targetState.destination.route)) {
        scaleIn(
            initialScale = 0.95f,
            animationSpec = androidx.compose.animation.core.tween(RefractMotion.BaseMs, easing = RefractMotion.LabPush),
        )
    } else {
        slideInHorizontally(
            initialOffsetX = { -it / 4 },
            animationSpec = androidx.compose.animation.core.tween(RefractMotion.PushMs, easing = RefractMotion.LabPush),
        )
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.labPopExit(): ExitTransition =
    if (isZoomRoute(initialState.destination.route) || isZoomRoute(targetState.destination.route)) {
        scaleOut(
            targetScale = 0.92f,
            animationSpec = androidx.compose.animation.core.tween(RefractMotion.BaseMs, easing = RefractMotion.LabPush),
        )
    } else {
        slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = androidx.compose.animation.core.tween(RefractMotion.PushMs, easing = RefractMotion.LabPush),
        )
    }

private fun routeCode(route: String?): String = when {
    route == null -> "RL"
    route.startsWith("library") -> "LIB"
    route.startsWith("editor") -> "DOC"
    route.startsWith("search") -> "IDX"
    route.startsWith("organize") -> "STR"
    route.startsWith("focus") -> "FOC"
    else -> "SYS"
}

@Composable
fun RefractRoot(
    container: AppContainer,
    pendingOpenNoteId: Long? = null,
    onConsumeOpenNote: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val isFocus = route?.startsWith("focus") == true
    val snackbarHostState = remember { SnackbarHostState() }
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val prefs by container.settings.preferences.collectAsState(initial = com.refract.study.core.model.UserPreferences())
    val transitionAnim = motion && prefs.transitionEnabled

    LaunchedEffect(container) {
        container.messages.messages.collect { message ->
            val result = snackbarHostState.showSnackbar(
                message = message.text,
                actionLabel = message.actionLabel,
                withDismissAction = false,
                duration = if (message.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            val undoOpId = message.undoOpId
            if (result == SnackbarResult.ActionPerformed && undoOpId != null) {
                val undo = container.aiRepository.undo(undoOpId)
                undo.fold(
                    onSuccess = { container.messages.show("已撤销整理，分类与标签已恢复") },
                    onFailure = { container.messages.show(it.message ?: "撤销失败，请稍后重试") },
                )
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (!isFocus) AmbientField(Modifier.matchParentSize())

        // Route switching is gated by the black morph overlay: navigation runs ONLY inside onCovered.
        var overlayToken by remember { mutableStateOf("idle") }
        var overlayCode by remember { mutableStateOf("RL") }
        var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
        var overlaySeq by remember { mutableStateOf(0) }
        val skipBootForDeepNote = remember { pendingOpenNoteId != null }

        val performTransition: (String, () -> Unit) -> Unit = { targetKey, action ->
            if (!transitionAnim) {
                action()
            } else {
                pendingAction = action
                overlayCode = routeCode(targetKey)
                overlaySeq += 1
                overlayToken = "route-${overlaySeq}"
            }
        }

        LaunchedEffect(transitionAnim) {
            if (!transitionAnim) {
                val queued = pendingAction
                pendingAction = null
                queued?.invoke()
            }
        }

        LaunchedEffect(pendingOpenNoteId) {
            val noteId = pendingOpenNoteId ?: return@LaunchedEffect
            if (noteId > 0L) {
                performTransition("editor") { navController.navigate(editorRoute(noteId)) }
            }
            onConsumeOpenNote()
        }

        AdaptiveShell(navController = navController, currentRoute = route, onNavigate = performTransition) {
            NavHost(
                navController = navController,
                startDestination = "library",
                modifier = Modifier.fillMaxSize(),
                enterTransition = { if (transitionAnim) labEnter() else EnterTransition.None },
                exitTransition = { if (transitionAnim) labExit() else ExitTransition.None },
                popEnterTransition = { if (transitionAnim) labPopEnter() else EnterTransition.None },
                popExitTransition = { if (transitionAnim) labPopExit() else ExitTransition.None },
            ) {
                composable("library") {
                    LibraryHubScreen(
                        onOpenNote = { id, blockId ->
                            if (route == "library") performTransition("editor") { navController.navigate(editorRoute(id, blockId)) }
                        },
                        onOpenNewNote = { record ->
                            if (route == "library") performTransition("editor") { navController.navigate(editorRoute(0L, null, record)) }
                        },
                        onOpenSearch = { performTransition("search") { navController.navigate("search") } },
                        onOrganize = { ids, previewOnly ->
                            if (ids.isNotEmpty()) performTransition("organize") { navController.navigate(organizeRoute(ids, previewOnly)) }
                        },
                        onOpenHistory = { performTransition("organize/history") { navController.navigate("organize/history") } },
                    )
                }

                composable(
                    route = "editor?noteId={noteId}&record={record}&focus={focus}",
                    arguments = listOf(
                        navArgument("noteId") { type = NavType.LongType; defaultValue = 0L },
                        navArgument("record") { type = NavType.BoolType; defaultValue = false },
                        navArgument("focus") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { entry ->
                    val noteId = entry.arguments?.getLong("noteId") ?: 0L
                    val record = entry.arguments?.getBoolean("record") ?: false
                    val focus = entry.arguments?.getString("focus").orEmpty().takeIf { it.isNotBlank() }
                    EditorScreen(
                        noteId = noteId,
                        startRecording = record,
                        focusBlockId = focus,
                        onBack = { performTransition("back") { navController.popBackStack() } },
                        onOpenAsrSettings = { performTransition("settings/asr") { navController.navigate("settings/asr") } },
                    )
                }

                composable("search") {
                    SearchScreen(
                        onBack = { performTransition("back") { navController.popBackStack() } },
                        onOpenNote = { id -> performTransition("editor") { navController.navigate(editorRoute(id)) } },
                    )
                }

                composable(
                    route = "organize?ids={ids}&preview={preview}",
                    arguments = listOf(
                        navArgument("ids") { type = NavType.StringType; defaultValue = "" },
                        navArgument("preview") { type = NavType.BoolType; defaultValue = false },
                    ),
                ) { entry ->
                    val ids = entry.arguments?.getString("ids").orEmpty().split(',').mapNotNull { it.trim().toLongOrNull() }
                    val previewOnly = entry.arguments?.getBoolean("preview") ?: false
                    OrganizeScreen(
                        noteIds = ids,
                        previewOnly = previewOnly,
                        onBack = { performTransition("back") { navController.popBackStack() } },
                        onDone = { navController.popBackStack() },
                        onOpenAiSettings = { performTransition("settings/ai") { navController.navigate("settings/ai") } },
                        onOpenHistory = { performTransition("organize/history") { navController.navigate("organize/history") } },
                    )
                }

                composable("organize/history") {
                    OrganizeHistoryScreen(onBack = { performTransition("back") { navController.popBackStack() } })
                }

                composable("focus") {
                    PomodoroScreen(onBack = { performTransition("back") { navController.popBackStack() } })
                }

                composable("settings") {
                    SettingsScreen(
                        onOpenAi = { performTransition("settings/ai") { navController.navigate("settings/ai") } },
                        onOpenAsr = { performTransition("settings/asr") { navController.navigate("settings/asr") } },
                        onOpenBubble = { performTransition("settings/bubble") { navController.navigate("settings/bubble") } },
                        onOpenAppearance = { performTransition("settings/appearance") { navController.navigate("settings/appearance") } },
                        onOpenHistory = { performTransition("organize/history") { navController.navigate("organize/history") } },
                    )
                }
                composable("settings/ai") { AiSettingsScreen(onBack = { performTransition("back") { navController.popBackStack() } }) }
                composable("settings/asr") { AsrSettingsScreen(onBack = { performTransition("back") { navController.popBackStack() } }) }
                composable("settings/bubble") { BubbleSettingsScreen(onBack = { performTransition("back") { navController.popBackStack() } }) }
                composable("settings/appearance") { AppearanceScreen(onBack = { performTransition("back") { navController.popBackStack() } }) }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 84.dp),
        ) { data ->
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(RootBlack)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(5.dp).background(c.acid))
                Spacer(Modifier.width(10.dp))
                Text(
                    data.visuals.message,
                    style = Refract.type.bodySmall.copy(color = RootPaper, fontSize = 13.sp),
                    color = RootPaper,
                    modifier = Modifier.weight(1f, fill = false),
                )
                val actionLabel = data.visuals.actionLabel
                if (actionLabel != null) {
                    Spacer(Modifier.width(14.dp))
                    Text(
                        actionLabel,
                        style = Refract.type.body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        color = c.acid,
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .clickable { data.performAction() }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        WarpTransitionOverlay(
            triggerKey = overlayToken,
            enabled = transitionAnim,
            code = overlayCode,
            onCovered = {
                val action = pendingAction
                pendingAction = null
                action?.invoke()
            },
        )
        AnalysisBootOverlay(enabled = motion && !skipBootForDeepNote)
    }
}
