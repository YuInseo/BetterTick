package com.bettertick.ui.navigation

import com.bettertick.ui.theme.DividerColor
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.plannerSecondary
import com.bettertick.ui.theme.mascotTab
import com.bettertick.ui.theme.tabFill
import com.bettertick.ui.theme.readableOn
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.heightIn
import com.bettertick.ui.theme.TextPrimary
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import com.bettertick.ui.header.HeaderTool
import com.bettertick.ui.header.LocalHeaderShortcuts
import com.bettertick.ui.header.HeaderSettingsScreen
import kotlin.math.roundToInt
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.bettertick.data.model.TaskList
import com.bettertick.ui.components.TickFab
import com.bettertick.ui.screens.auth.AuthViewModel
import com.bettertick.ui.screens.auth.LoginScreen
import com.bettertick.ui.screens.auth.RegisterScreen
import com.bettertick.ui.screens.calendar.CalendarScreen
import com.bettertick.ui.screens.diary.DiaryScreen
import com.bettertick.ui.screens.focus.FocusScreen
import com.bettertick.ui.screens.focus.FocusStatsScreen
import com.bettertick.ui.screens.habits.HabitsScreen
import com.bettertick.ui.screens.more.AccountScreen
import com.bettertick.ui.screens.more.AppearanceScreen
import com.bettertick.ui.screens.more.TabBarViewModel
import com.bettertick.ui.screens.more.tabCatalog
import com.bettertick.ui.screens.lists.AddListScreen
import com.bettertick.ui.screens.matrix.MatrixEditScreen
import com.bettertick.ui.screens.matrix.MatrixQuickAddSheet
import com.bettertick.ui.screens.matrix.MatrixScreen
import com.bettertick.ui.screens.matrix.QuadrantEditScreen
import com.bettertick.ui.screens.more.MoreScreen
import com.bettertick.ui.screens.more.WorkplaceLeaveScreen
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.bettertick.ui.screens.more.SettingsCategory
import com.bettertick.ui.screens.more.SettingsCategoryScreen
import com.bettertick.ui.screens.tags.AddTagScreen
import com.bettertick.ui.screens.tags.TagManagementScreen
import com.bettertick.ui.screens.more.TabBarScreen
import com.bettertick.ui.screens.more.WidgetGalleryScreen
import com.bettertick.ui.screens.tasks.QuickAddViewModel
import com.bettertick.ui.screens.tasks.TaskFilter
import com.bettertick.ui.screens.tasks.showInTaskList
import com.bettertick.ui.screens.tasks.TasksScreen
import com.bettertick.ui.screens.tasks.TasksViewModel
import com.bettertick.ui.screens.tasks.components.DraftQuickAddDialog
import com.bettertick.ui.screens.tasks.components.QuickDraftsScreen
import com.bettertick.ui.theme.DarkBackground
import com.bettertick.ui.theme.DarkSurface
import com.bettertick.ui.theme.DefaultDueDate
import com.bettertick.ui.theme.TextTertiary
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
internal fun CalendarLeaveButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    if (!LeavePrefs.showScheduleButton) return
    val surface = ThemeState.palette.surface
    val accent = ThemeState.accentColor.readableOn(surface)
    Surface(
        onClick = onClick, modifier = modifier.size(48.dp),
        shape = if (ThemeState.styleSkin.isCozy) RoundedCornerShape(18.dp) else CircleShape,
        color = surface, border = BorderStroke(1.dp, accent.copy(alpha = .2f)), shadowElevation = 2.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(androidx.compose.ui.res.painterResource(com.bettertick.R.drawable.ic_schedule_summary),
                contentDescription = "휴가 잔여·사용 내역", modifier = Modifier.size(25.dp), tint = accent)
        }
    }
}

@Composable
internal fun CalendarAddButtons(
    date: java.time.LocalDate?,
    onAdd: () -> Unit,
    onPhotos: (java.time.LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val surface = ThemeState.palette.surface
    val accent = ThemeState.accentColor.readableOn(surface)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            onClick = { onPhotos(date ?: java.time.LocalDate.now()) },
            modifier = Modifier.size(48.dp),
            shape = if (ThemeState.styleSkin.isCozy) RoundedCornerShape(18.dp) else CircleShape,
            color = surface, border = BorderStroke(1.dp, accent.copy(alpha = .2f)), shadowElevation = 2.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.AddPhotoAlternate, "사진 추가 및 관리", Modifier.size(25.dp), tint = accent)
            }
        }
        TickFab(onClick = onAdd, contentDescription = "할 일 추가", size = 48.dp)
    }
}

@Composable
internal fun TaskUndoBar(message: String, onUndo: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(com.bettertick.ui.theme.DarkSurfaceVariant)
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(message, color = TextPrimary, fontSize = 14.sp, maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f))
        androidx.compose.material3.TextButton(onClick = onUndo) {
            Text("실행 취소", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun BottomNavTab(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val palette = ThemeState.palette
    val skin = ThemeState.styleSkin
    val cozy = skin.isCozy
    val bar = if (cozy) palette.surface else palette.background
    val badge = if (cozy && selected) palette.tabFill(accent) else bar
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val activeTint = accent.readableOn(bar)
    val tint = when {
        !selected && (hovered || pressed || focused) -> activeTint
        !selected -> palette.plannerSecondary
        cozy -> (palette.focusAccent ?: accent).readableOn(bar).readableOn(badge)
        else -> activeTint
    }
    val name = if (label == "아이젠하워 매트릭스") "매트릭스" else label
    Column(
        modifier = modifier
            .heightIn(min = if (cozy) 56.dp else 52.dp)
            .selectable(
                selected = selected, role = Role.Tab, onClick = onClick,
                interactionSource = interactions, indication = null
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(width = 48.dp, height = if (cozy) 32.dp else 34.dp)
                .then(if (cozy && selected) Modifier.mascotTab(skin, badge, tint) else Modifier)
                .then(if (focused) Modifier.border(1.5.dp, tint, CircleShape) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = if (cozy) null else name,
                tint = tint, modifier = Modifier.padding(top = if (cozy) 4.dp else 0.dp)
                    .size(if (cozy) 22.dp else 24.dp))
        }
        if (cozy) {
            Text(name, fontSize = 11.sp, lineHeight = 14.sp, color = tint,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Map a tab-catalog id (as stored in the user's [TabBarConfig]) to the
 *  nav route it should drive. Ids without a known route yet (dday/search)
 *  return null so the bottom nav can drop them silently. */
internal fun tabRouteFor(tabId: String): String? = when (tabId) {
    "tasks" -> BottomNavItem.Tasks.route
    "calendar" -> BottomNavItem.Calendar.route
    "eisenhower" -> BottomNavItem.Matrix.route
    "pomodoro" -> BottomNavItem.Focus.route
    "habits" -> BottomNavItem.Habits.route
    "diary" -> BottomNavItem.Diary.route
    "pages" -> BottomNavItem.Pages.route
    "money" -> BottomNavItem.Money.route
    "more" -> BottomNavItem.More.route
    else -> if (tabId.startsWith(com.bettertick.ui.screens.custom.CustomTabsPrefs.ID_PREFIX) &&
        com.bettertick.ui.screens.custom.CustomTabsPrefs.tab(tabId) != null) "custom/$tabId" else null
}

/** Route pattern of the user-made tabs (내 탭). */
internal const val CUSTOM_TAB_ROUTE = "custom/{id}"

/** Is [route] (a concrete tab route) the screen this back-stack entry shows? */
private fun androidx.navigation.NavBackStackEntry?.shows(route: String): Boolean {
    val entry = this ?: return false
    if (route.startsWith("custom/")) {
        return entry.destination.route == CUSTOM_TAB_ROUTE && "custom/" + entry.arguments?.getString("id") == route
    }
    return entry.destination.hierarchy.any { it.route == route }
}

internal fun androidx.navigation.NavHostController.openMainTab(route: String) {
    if (currentBackStackEntry.shows(route)) return
    // Tasks is the graph root. Restoring it after saveState can restore the tab
    // just popped (e.g. Settings) instead of revealing the existing Tasks entry.
    if (route == BottomNavItem.Tasks.route) {
        popBackStack(route, inclusive = false, saveState = true)
        return
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

internal data class QuickAddContext(val listId: String, val column: String, val date: LocalDate?)

internal fun quickAddContext(
    route: String?, filter: TaskFilter, lists: List<TaskList>, selectedColumn: String,
    calendarDate: LocalDate?, defaultDate: DefaultDueDate, today: LocalDate = LocalDate.now()
): QuickAddContext {
    // The tasks filter outlives the tab. Only its own + button targets that list.
    val listId = if (route == BottomNavItem.Tasks.route) (filter as? TaskFilter.ByList)?.listId.orEmpty() else ""
    val board = if (listId.isEmpty()) null else lists.firstOrNull { it.id == listId && it.viewType == "kanban" }
    val column = selectedColumn.takeIf { it in board?.kanbanColumns.orEmpty() }.orEmpty()
    val date = when {
        route == BottomNavItem.Calendar.route -> calendarDate ?: today
        board != null -> null
        else -> when (defaultDate) {
            DefaultDueDate.TODAY -> today
            DefaultDueDate.TOMORROW -> today.plusDays(1)
            DefaultDueDate.NONE -> null
        }
    }
    return QuickAddContext(listId, column, date)
}

@Composable
fun BetterTickNavHost(openQuickAdd: MutableState<Boolean> = remember { mutableStateOf(false) }) {
    val authViewModel: AuthViewModel = hiltViewModel()
    val isLoggedIn by authViewModel.isLoggedIn.collectAsState()

    when (isLoggedIn) {
        null -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DarkBackground)
            )
        }
        false -> {
            AuthContent(
                onLoginSuccess = { authViewModel.refreshAuthState() },
                onRegisterSuccess = { authViewModel.refreshAuthState() }
            )
        }
        true -> {
            MainContent(authViewModel = authViewModel, openQuickAdd = openQuickAdd)
        }
    }
}

@Composable
private fun AuthContent(
    onLoginSuccess: () -> Unit,
    onRegisterSuccess: () -> Unit
) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "login") {
        composable("login") {
            LoginScreen(
                onNavigateToRegister = { navController.navigate("register") },
                onLoginSuccess = onLoginSuccess
            )
        }
        composable("register") {
            RegisterScreen(
                onNavigateToLogin = { navController.popBackStack() },
                onRegisterSuccess = onRegisterSuccess
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainContent(
    authViewModel: AuthViewModel,
    openQuickAdd: MutableState<Boolean>
) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val quickAddViewModel: QuickAddViewModel = hiltViewModel()
    val tasksViewModel: TasksViewModel = hiltViewModel()
    val allTasks by tasksViewModel.allTasks.collectAsState()
    val lists by tasksViewModel.lists.collectAsState()
    val tags by tasksViewModel.tags.collectAsState()
    val currentFilter by tasksViewModel.currentFilter.collectAsState()
    val tabBarViewModel: TabBarViewModel = hiltViewModel()
    val tabBarConfig by tabBarViewModel.config.collectAsState()
    var showTaskInput by remember { mutableStateOf(false) }
    var requestedDraftId by remember { mutableStateOf<String?>(null) }
    var fromHeader by remember { mutableStateOf(false) }
    var showOverflowSheet by remember { mutableStateOf(false) }
    var calendarSelectedDate by remember { mutableStateOf<java.time.LocalDate?>(null) }
    var galleryVisible by remember { mutableStateOf(false) }
    var editingPage by remember { mutableStateOf(false) }
    val calendarPhotoRequests = remember {
        kotlinx.coroutines.flow.MutableSharedFlow<java.time.LocalDate>(extraBufferCapacity = 1)
    }
    val accent = MaterialTheme.colorScheme.primary

    LaunchedEffect(openQuickAdd.value) {
        if (openQuickAdd.value) {
            showTaskInput = true
            openQuickAdd.value = false
        }
    }

    // 가계부 탭이 생겼을 때 한 번: 직접 고른 탭 구성에 '가계부'를 넣는다 (설정 앞).
    LaunchedEffect(tabBarConfig) {
        val cfg = tabBarConfig
        if (cfg !== com.bettertick.data.model.defaultTabBarConfig &&
            "money" !in cfg.enabledIds &&
            com.bettertick.ui.screens.tasks.SalaryPrefs.claimMoneyTabMigration()
        ) {
            val ids = cfg.enabledIds.toMutableList()
            val at = ids.indexOf("more").takeIf { it >= 0 } ?: ids.size
            ids.add(at, "money")
            tabBarViewModel.saveConfig(cfg.copy(enabledIds = ids))
        }
    }

    // 설정 > 일반 > 시작 화면: open the chosen tab once on launch.
    LaunchedEffect(Unit) {
        val start = com.bettertick.ui.theme.AppPrefs.startTab
        if (start != BottomNavItem.Tasks.route) {
            navController.navigate(start) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isTabRoute = currentRoute == null || currentRoute == CUSTOM_TAB_ROUTE ||
            BottomNavItem.items.any { it.route == currentRoute }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            TaskDrawerSheet {
                val drawerDay = remember(drawerState.isOpen) { java.time.LocalDate.now() }
                val showRotation = com.bettertick.ui.screens.calendar.CalendarPrefs.showTaskRotation
                val smartCounts = remember(allTasks, lists, drawerDay, showRotation) {
                    com.bettertick.ui.screens.tasks.SmartList.entries.associateWith { sl ->
                        com.bettertick.ui.screens.tasks.smartListCount(sl, allTasks, lists, drawerDay, showRotation)
                    }
                }
                val drawerTasks = remember(allTasks, drawerDay, showRotation) {
                    if (showRotation) allTasks else allTasks.filter { it.showInTaskList(drawerDay, showRotation) }
                }
                val taskCountByList = remember(drawerTasks) {
                    drawerTasks.asSequence()
                        .filter { !it.isCompleted && !it.isAbandoned }
                        .groupingBy { it.listId }
                        .eachCount()
                }
                val taskCountByTag = remember(drawerTasks) {
                    val counts = mutableMapOf<String, Int>()
                    drawerTasks.forEach { task ->
                        if (task.isCompleted || task.isAbandoned) return@forEach
                        task.tagIds.forEach { id ->
                            counts[id] = (counts[id] ?: 0) + 1
                        }
                    }
                    counts
                }
                val selectedFilterId = currentFilter.key
                DrawerContent(
                    userName = authViewModel.userName,
                    userPhotoUrl = authViewModel.userPhotoUrl,
                    smartCounts = smartCounts,
                    today = drawerDay,
                    lists = lists,
                    tags = tags,
                    taskCountByList = taskCountByList,
                    taskCountByTag = taskCountByTag,
                    selectedFilter = selectedFilterId,
                    onSmartListClick = { sl ->
                        tasksViewModel.setFilter(com.bettertick.ui.screens.tasks.toFilterOf(sl))
                        navController.openMainTab(BottomNavItem.Tasks.route)
                        scope.launch { drawerState.close() }
                    },
                    onAccountClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("account")
                    },
                    onSmartSettingsClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("smartlists")
                    },
                    onSearchClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("search")
                    },
                    onPagesClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate(BottomNavItem.Pages.route) { launchSingleTop = true }
                    },
                    onSettingsClick = {
                        scope.launch { drawerState.close() }
                        navController.openMainTab(BottomNavItem.More.route)
                    },
                    onListClick = { list ->
                        tasksViewModel.setFilter(TaskFilter.ByList(list.id, list.name))
                        navController.openMainTab(BottomNavItem.Tasks.route)
                        scope.launch { drawerState.close() }
                    },
                    onTagClick = { tag ->
                        tasksViewModel.setFilter(TaskFilter.ByTag(tag.id, tag.name))
                        navController.openMainTab(BottomNavItem.Tasks.route)
                        scope.launch { drawerState.close() }
                    },
                    onAddListClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("addlist")
                    },
                    onAddTagClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("addtag")
                    },
                    onEditTagsClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("tags")
                    },
                    onEditListClick = { list ->
                        scope.launch { drawerState.close() }
                        navController.navigate("editlist/${list.id}")
                    },
                    onTogglePin = { list ->
                        tasksViewModel.togglePinned(list.id, !list.isPinned)
                    },
                    onDeleteList = { list ->
                        tasksViewModel.deleteList(list.id)
                    }
                )
            }
        }
    ) {
        Scaffold(
            containerColor = DarkBackground,
            bottomBar = {
                if (isTabRoute && !(currentRoute == BottomNavItem.Pages.route && editingPage)) {
                    val accent = MaterialTheme.colorScheme.primary
                    val catalog = remember(com.bettertick.ui.screens.custom.CustomTabsPrefs.tabs) { tabCatalog() }
                    val allUserItems = remember(tabBarConfig, catalog) {
                        tabBarConfig.enabledIds
                            .filter { it != "more" }
                            .mapNotNull { id ->
                                val routed = tabRouteFor(id) ?: return@mapNotNull null
                                val tab = catalog.firstOrNull { it.id == id }
                                    ?: return@mapNotNull null
                                Triple(id, tab, routed)
                            }
                    }
                    val userCap = (tabBarConfig.maxTabs - 1).coerceAtLeast(0)
                    val visibleUserItems = allUserItems.take(userCap)
                    val overflowItems = allUserItems.drop(userCap)
                    val hasOverflow = overflowItems.isNotEmpty()
                    val moreTab = catalog.firstOrNull { it.id == "more" }
                    val moreRoute = BottomNavItem.More.route

                    val allNavItems = buildList {
                        addAll(visibleUserItems)
                        if (hasOverflow) {
                            moreTab?.let { add(Triple("__overflow__", it, moreRoute)) }
                        } else {
                            moreTab?.let { add(Triple("more", it, moreRoute)) }
                        }
                    }
                    val currentDestination = navBackStackEntry?.destination

                    Surface(
                        color = if (com.bettertick.ui.theme.ThemeState.styleSkin.isCozy) DarkSurface else DarkBackground,
                        shape = if (com.bettertick.ui.theme.ThemeState.styleSkin.isCozy)
                            RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp) else androidx.compose.ui.graphics.RectangleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            allNavItems.forEach { (id, tab, route) ->
                                if (id == "__overflow__") {
                                    val overflowSelected = overflowItems.any { (_, _, r) ->
                                        navBackStackEntry.shows(r)
                                    } || currentDestination?.hierarchy?.any { it.route == moreRoute } == true
                                    BottomNavTab(
                                        modifier = Modifier.weight(1f),
                                        icon = Icons.Outlined.MoreHoriz,
                                        label = "더보기",
                                        selected = overflowSelected,
                                        accent = accent,
                                        onClick = { showOverflowSheet = true }
                                    )
                                } else {
                                    val selected = navBackStackEntry.shows(route)
                                    BottomNavTab(
                                        modifier = Modifier.weight(1f),
                                        icon = tab.icon,
                                        label = tab.name,
                                        selected = selected,
                                        accent = accent,
                                        onClick = {
                                            navController.openMainTab(route)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { paddingValues ->
            Box(Modifier.fillMaxSize()) {
            val shortcuts = remember(navController) {
                fun open(route: String) = navController.navigate(route) { launchSingleTop = true }
                mapOf<HeaderTool, () -> Unit>(
                    HeaderTool.QUICK_TASK to { fromHeader = true; showTaskInput = true },
                    HeaderTool.SEARCH to { open("search") },
                    HeaderTool.DRAFTS to { open("quick_drafts") },
                    HeaderTool.MEMOS to { open(BottomNavItem.Pages.route) },
                    HeaderTool.CALENDAR to { open(BottomNavItem.Calendar.route) },
                    HeaderTool.SETTINGS to { open(BottomNavItem.More.route) },
                    HeaderTool.HEADER_SETTINGS to { open("header_settings") }
                )
            }
            CompositionLocalProvider(LocalHeaderShortcuts provides shortcuts) {
            NavHost(
                navController = navController,
                startDestination = BottomNavItem.Tasks.route,
                // Mark the bars as handled — otherwise each screen's top bar
                // adds the status-bar height a second time.
                modifier = Modifier
                    .padding(paddingValues)
                    .consumeWindowInsets(paddingValues)
            ) {
                composable(BottomNavItem.Tasks.route) {
                    TasksScreen(
                        onOpenDrawer = {
                            scope.launch { drawerState.open() }
                        },
                        onOpenHabits = {
                            navController.navigate(BottomNavItem.Habits.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                            }
                        },
                        viewModel = tasksViewModel
                    )
                }
                composable(BottomNavItem.Calendar.route) {
                    CalendarScreen(
                        onSelectedDateChanged = { calendarSelectedDate = it },
                        photoRequests = calendarPhotoRequests,
                        onGalleryVisible = { galleryVisible = it },
                        onOpenViewOptions = { navController.navigate("calendar_options") }
                    )
                }
                // 캘린더 ⋮ > 옵션 보기 and its sub pages (full screen, no tab bar).
                composable("search") {
                    com.bettertick.ui.screens.tasks.SearchScreen(
                        viewModel = tasksViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("leave_balance/{date}") { entry ->
                    val today = LocalDate.now()
                    val anchor = entry.arguments?.getString("date")?.let { LocalDate.parse(it) } ?: today
                    val workplace = LeavePrefs.workplaceOn(anchor) ?: LeavePrefs.currentWorkplace
                    WorkplaceLeaveScreen(workplace, allTasks, today,
                        onBack = { navController.popBackStack() }, anchor = anchor)
                }
                composable("settings_datetime") {
                    com.bettertick.ui.screens.more.DateTimeSettingsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenTimeZone = { navController.navigate("calendar_timezone") }
                    )
                }
                composable("settings_sounds") {
                    com.bettertick.ui.screens.more.SoundSettingsScreen(onBack = { navController.popBackStack() })
                }
                composable("settings_general") {
                    val exportContext = androidx.compose.ui.platform.LocalContext.current
                    com.bettertick.ui.screens.more.GeneralSettingsScreen(
                        onOpenCategory = { navController.navigate(it.route) },
                        onBack = { navController.popBackStack() },
                        onExportTasks = {
                            com.bettertick.ui.screens.more.shareTasksCsv(
                                exportContext,
                                com.bettertick.ui.screens.more.buildTasksCsv(allTasks, lists, tags)
                            )
                        },
                        onImportTasks = { csv ->
                            val imported = com.bettertick.ui.screens.more.parseTasksCsv(csv, lists, tags, allTasks)
                            quickAddViewModel.importTasks(imported)
                            imported.size
                        }
                    )
                }
                // Old back stacks/shortcuts may still point at retired settings.
                composable("leave_settings/{type}/{day}") {
                    androidx.compose.runtime.LaunchedEffect(Unit) {
                        if (!navController.popBackStack()) navController.navigate(BottomNavItem.More.route)
                    }
                }
                SettingsCategory.entries.forEach { category ->
                    composable(category.route) {
                        if (category.availableInPlanner) {
                            SettingsCategoryScreen(category = category, onBack = { navController.popBackStack() },
                                workplaceTasks = if (category == SettingsCategory.WORKPLACES) allTasks else emptyList(),
                                onRegisterWorkplaceShifts = tasksViewModel::registerWorkplaceShifts)
                        } else {
                            androidx.compose.runtime.LaunchedEffect(category) {
                                if (!navController.popBackStack()) navController.navigate(BottomNavItem.More.route)
                            }
                        }
                    }
                }
                composable("smartlists") {
                    com.bettertick.ui.screens.more.SmartListSettingsScreen(onBack = { navController.popBackStack() })
                }
                composable("calendar_options") {
                    com.bettertick.ui.screens.calendar.CalendarViewOptionsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenColors = { navController.navigate("calendar_colors") },
                        onOpenStyle = { navController.navigate("calendar_style") },
                        onOpenTimeZone = { navController.navigate("calendar_timezone") }
                    )
                }
                composable("calendar_colors") {
                    com.bettertick.ui.screens.calendar.CalendarColorsScreen(onBack = { navController.popBackStack() })
                }
                composable("calendar_style") {
                    com.bettertick.ui.screens.calendar.CalendarStyleScreen(onBack = { navController.popBackStack() })
                }
                composable("calendar_timezone") {
                    com.bettertick.ui.screens.calendar.CalendarTimeZoneScreen(onBack = { navController.popBackStack() })
                }
                composable(BottomNavItem.Matrix.route) {
                    MatrixScreen(
                        onEdit = { navController.navigate("matrixedit") }
                    )
                }
                composable("matrixedit") {
                    MatrixEditScreen(
                        onBack = { navController.popBackStack() },
                        onEditQuadrant = { id -> navController.navigate("quadrantedit/$id") }
                    )
                }
                composable(
                    route = "quadrantedit/{quadrantId}",
                    arguments = listOf(androidx.navigation.navArgument("quadrantId") {
                        type = androidx.navigation.NavType.StringType
                    })
                ) { entry ->
                    val id = entry.arguments?.getString("quadrantId") ?: "I"
                    QuadrantEditScreen(
                        quadrantId = id,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(BottomNavItem.Focus.route) {
                    FocusScreen(
                        onOpenStats = { navController.navigate("focusstats") },
                        onOpenSettings = { navController.navigate("focus_settings") }
                    )
                }
                composable("focus_settings") {
                    com.bettertick.ui.screens.focus.FocusSettingsScreen(onBack = { navController.popBackStack() })
                }
                composable("focusstats") {
                    FocusStatsScreen(onBack = { navController.popBackStack() })
                }
                composable(BottomNavItem.Habits.route) {
                    HabitsScreen()
                }
                composable(BottomNavItem.Diary.route) {
                    DiaryScreen(
                        onPages = { navController.navigate(BottomNavItem.Pages.route) { launchSingleTop = true } },
                        onQuickAdd = { showTaskInput = true }
                    )
                }
                composable(BottomNavItem.Pages.route) {
                    authViewModel.userId?.let { owner ->
                        androidx.compose.runtime.key(owner) {
                            com.bettertick.ui.screens.pages.MemoPagesScreen(
                                ownerId = owner,
                                onBack = { navController.popBackStack() },
                                onEditing = { editingPage = it }
                            )
                        }
                    }
                }
                composable(CUSTOM_TAB_ROUTE) { entry ->
                    com.bettertick.ui.screens.custom.CustomTabScreen(
                        tabId = entry.arguments?.getString("id").orEmpty(),
                        onBalances = { day ->
                            val route = if (LeavePrefs.workplaceOn(day)?.covers(day) == true)
                                "leave_balance/$day" else SettingsCategory.WORKPLACES.route
                            navController.navigate(route) { launchSingleTop = true }
                        },
                        onNavigate = { target ->
                            val route = tabRouteFor(target) ?: return@CustomTabScreen
                            navController.openMainTab(route)
                        },
                        onDeleted = { navController.openMainTab(BottomNavItem.Tasks.route) }
                    )
                }
                composable(BottomNavItem.Money.route) {
                    com.bettertick.ui.screens.money.MoneyScreen(
                        onSettings = { navController.navigate(SettingsCategory.PAY.route) }
                    )
                }
                composable(BottomNavItem.More.route) {
                    MoreScreen(
                        userName = authViewModel.userName,
                        userPhotoUrl = authViewModel.userPhotoUrl,
                        onSignOut = { authViewModel.signOut() },
                        onNavigateToAppearance = { navController.navigate("appearance") },
                        onNavigateToTabBar = { navController.navigate("tabbar") },
                        onNavigateToHeader = { navController.navigate("header_settings") },
                        onNavigateToDrafts = { navController.navigate("quick_drafts") },
                        onNavigateToWidgets = { navController.navigate("widgets") },
                        onNavigateToAccount = { navController.navigate("account") },
                        onNavigateToSmartLists = { navController.navigate("smartlists") },
                        onNavigateToDateTime = { navController.navigate("settings_datetime") },
                        onNavigateToSounds = { navController.navigate("settings_sounds") },
                        onNavigateToGeneral = { navController.navigate("settings_general") },
                        onOpenCategory = { navController.navigate(it.route) }
                    )
                }
                composable("header_settings") {
                    HeaderSettingsScreen(onBack = { navController.popBackStack() })
                }
                composable("quick_drafts") {
                    authViewModel.userId?.let { owner ->
                        QuickDraftsScreen(owner, onPick = {
                            requestedDraftId = it
                            showTaskInput = true
                        }, onBack = { navController.popBackStack() })
                    }
                }
                composable("appearance") {
                    AppearanceScreen(
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("tabbar") {
                    TabBarScreen(
                        onBack = { navController.popBackStack() },
                        onOpenCustomTab = { id ->
                            navController.navigate("custom/$id") {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }
                composable("widgets") {
                    WidgetGalleryScreen(
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("account") {
                    val userId = authViewModel.userId
                    val taskSync = if (userId == null) null else {
                        val status = remember(userId) { quickAddViewModel.taskSyncStatus(userId) }
                        status.collectAsState(initial = com.bettertick.data.model.TaskSyncStatus(
                            com.bettertick.data.model.TaskSyncPhase.CHECKING)).value
                    }
                    AccountScreen(
                        displayName = authViewModel.userDisplayName,
                        email = authViewModel.userEmail,
                        photoUrl = authViewModel.userPhotoUrl,
                        taskSync = taskSync,
                        isGoogleUser = authViewModel.isGoogleUser,
                        onBack = { navController.popBackStack() },
                        onRename = { authViewModel.updateDisplayName(it) },
                        onSignOutAll = {
                            authViewModel.signOutOfAllDevices()
                            authViewModel.refreshAuthState()
                        },
                        onDeleteAccount = {
                            authViewModel.deleteAccount().also { if (it == null) authViewModel.refreshAuthState() }
                        }
                    )
                }
                composable("addlist") {
                    AddListScreen(onBack = { navController.popBackStack() })
                }
                composable(
                    route = "editlist/{listId}",
                    arguments = listOf(androidx.navigation.navArgument("listId") {
                        type = androidx.navigation.NavType.StringType
                    })
                ) { entry ->
                    val listId = entry.arguments?.getString("listId")
                    val target = lists.firstOrNull { it.id == listId }
                    AddListScreen(
                        onBack = { navController.popBackStack() },
                        initialList = target,
                        onDelete = {
                            if (target != null) tasksViewModel.deleteList(target.id)
                            navController.popBackStack()
                        }
                    )
                }
                composable("addtag") {
                    AddTagScreen(onBack = { navController.popBackStack() })
                }
                composable(
                    route = "edittag/{tagId}",
                    arguments = listOf(androidx.navigation.navArgument("tagId") {
                        type = androidx.navigation.NavType.StringType
                    })
                ) { entry ->
                    val tagId = entry.arguments?.getString("tagId")
                    val target = tags.firstOrNull { it.id == tagId }
                    AddTagScreen(
                        onBack = { navController.popBackStack() },
                        initialTag = target
                    )
                }
                composable("tags") {
                    TagManagementScreen(
                        onBack = { navController.popBackStack() },
                        onAddTag = { navController.navigate("addtag") },
                        onEditTag = { id -> navController.navigate("edittag/$id") }
                    )
                }
                // Compatibility only: restore an old saved back stack safely.
                // No location UI, permissions, service or repository remains.
                composable("location") {
                    LaunchedEffect(Unit) {
                        navController.navigate(BottomNavItem.Tasks.route) {
                            popUpTo("location") { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            }

            }
            // 설정(more) 화면에선 할일 추가 + 버튼을 띄우지 않는다.
            // 습관 탭은 자체 '습관 추가' 플로팅 버튼이 같은 자리에 있어 제외.
            // 오른쪽 아래, 하단 네비게이션 바 바로 위에 떠 있는 플로팅 버튼.
            if (isTabRoute && currentRoute != "more" &&
                currentRoute != BottomNavItem.Pages.route &&
                !(currentRoute == BottomNavItem.Calendar.route && galleryVisible) &&
                currentRoute != BottomNavItem.Habits.route &&
                !(currentRoute == BottomNavItem.Diary.route && com.bettertick.ui.theme.ThemeState.styleSkin.isCozy) &&
                currentRoute != BottomNavItem.Money.route &&
                !com.bettertick.ui.screens.calendar.CalendarPrefs.arrangePanelOpen &&
                !com.bettertick.ui.screens.tasks.TaskListPrefs.selectionActive
            ) {
                // Soft fade from the page color behind the floating buttons,
                // so busy content (the month grid) doesn't read through them.
                // The calendar owns the bottom strip between its two buttons.
                if (currentRoute != BottomNavItem.Calendar.route) Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(88.dp)
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.55f to DarkBackground.copy(alpha = 0.85f),
                                    1f to DarkBackground
                                )
                            )
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    if (currentRoute == BottomNavItem.Calendar.route) {
                        CalendarLeaveButton(Modifier.align(Alignment.BottomStart)) {
                            val day = calendarSelectedDate ?: LocalDate.now()
                            navController.navigate("leave_balance/$day") { launchSingleTop = true }
                        }
                        CalendarAddButtons(
                            date = calendarSelectedDate,
                            onAdd = { showTaskInput = true },
                            onPhotos = { calendarPhotoRequests.tryEmit(it) }
                        )
                    } else TickFab(onClick = { showTaskInput = true }, size = 48.dp)
                }
            }

            val deleted by quickAddViewModel.recentlyDeleted.collectAsState()
            val occurrence by quickAddViewModel.recentOccurrence.collectAsState()
            deleted?.let { (task, at) ->
                androidx.compose.runtime.LaunchedEffect(task.id, at) {
                    val left = 6000L - (System.currentTimeMillis() - at)
                    if (left > 0) kotlinx.coroutines.delay(left)
                    quickAddViewModel.dismissDeleted()
                }
            }
            occurrence?.let { ticket ->
                androidx.compose.runtime.LaunchedEffect(ticket) {
                    val left = 8000L - (System.currentTimeMillis() - ticket.startedAt)
                    if (left > 0) kotlinx.coroutines.delay(left)
                    quickAddViewModel.dismissOccurrence(ticket)
                }
            }
            val newestOccurrence = occurrence?.takeIf { it.startedAt >= (deleted?.second ?: 0L) }
            val deleteTitle = deleted?.first?.title?.ifBlank { "할 일" }
            if (newestOccurrence != null || deleteTitle != null) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(paddingValues)
                        .padding(start = 16.dp, end = 16.dp, bottom = 84.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    TaskUndoBar(
                        message = newestOccurrence?.message ?: "'$deleteTitle' 삭제됨",
                        onUndo = if (newestOccurrence != null) {
                            { quickAddViewModel.undoOccurrence(newestOccurrence) }
                        } else ({ quickAddViewModel.undoDelete() })
                    )
                }
            }
            }
        }
    }

    androidx.activity.compose.BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    if (showOverflowSheet) {
        val catalog = remember(com.bettertick.ui.screens.custom.CustomTabsPrefs.tabs) { tabCatalog() }
        val allUserItems = remember(tabBarConfig, catalog) {
            tabBarConfig.enabledIds
                .filter { it != "more" }
                .mapNotNull { id ->
                    val routed = tabRouteFor(id) ?: return@mapNotNull null
                    val tab = catalog.firstOrNull { it.id == id } ?: return@mapNotNull null
                    Triple(id, tab, routed)
                }
        }
        val userCap = (tabBarConfig.maxTabs - 1).coerceAtLeast(0)
        val overflowItems = allUserItems.drop(userCap)
        val moreTab = catalog.firstOrNull { it.id == "more" }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showOverflowSheet = false },
            sheetState = sheetState,
            containerColor = DarkSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "더보기",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
                val entries = overflowItems + listOfNotNull(
                    moreTab?.let { Triple("more", it, BottomNavItem.More.route) }
                )
                entries.forEach { (_, tab, route) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showOverflowSheet = false
                                navController.openMainTab(route)
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.name,
                            tint = TextTertiary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = tab.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                    }
                }
            }
        }
    }

    if (showTaskInput) {
        fun closeInput() {
            requestedDraftId = null
            fromHeader = false
            showTaskInput = false
        }
        if (currentRoute == BottomNavItem.Matrix.route && !fromHeader) {
            QuickAddDialog(onDismiss = ::closeInput) {
                MatrixQuickAddSheet(onDismiss = ::closeInput)
            }
        } else authViewModel.userId?.let { owner ->
            androidx.compose.runtime.key(owner) {
                val selectedKanbanColumn by tasksViewModel.selectedKanbanColumn.collectAsState()
                val target = quickAddContext(currentRoute, currentFilter, lists, selectedKanbanColumn,
                    calendarSelectedDate, com.bettertick.ui.theme.AppPrefs.defaultDueDate)
                val qaLists by quickAddViewModel.lists.collectAsState()
                val qaTags by quickAddViewModel.tags.collectAsState()
                DraftQuickAddDialog(
                    ownerId = owner, initialDate = target.date, contextListId = target.listId,
                    kanbanColumn = target.column, lists = qaLists, tags = qaTags,
                    viewModel = quickAddViewModel, draftId = requestedDraftId, onClose = ::closeInput
                )
            }
        }
    }
}

@Composable
internal fun QuickAddDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val dismiss by rememberUpdatedState(onDismiss)
    val threshold = with(LocalDensity.current) { 44.dp.toPx() }
    var distance by remember { mutableFloatStateOf(0f) }
    val drag = rememberDraggableState { delta -> distance = (distance + delta).coerceAtLeast(0f) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(Modifier.matchParentSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null, onClickLabel = "입력창 닫기", onClick = onDismiss
            ))
            Surface(
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = DarkSurface,
                modifier = Modifier.fillMaxWidth().offset { IntOffset(0, distance.roundToInt()) }
            ) {
                Column {
                    // Only the handle owns vertical drags. Long notes scroll inside the editor.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .testTag("quick-add-handle")
                            .semantics { contentDescription = "입력창 닫기" }
                            .draggable(drag, Orientation.Vertical, onDragStopped = {
                                val close = distance >= threshold
                                distance = 0f
                                if (close) dismiss()
                            })
                            .clickable(role = Role.Button, onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(TextPrimary.copy(alpha = 0.18f))
                        )
                    }
                    content()
                }
            }
        }
    }
}
