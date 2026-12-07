package com.omdsh.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.omdsh.app.ui.components.OmdshDivider
import com.omdsh.app.ui.theme.OmdshExtraColors
import com.omdsh.app.ui.screens.AuthScreen
import com.omdsh.app.ui.screens.AuthViewModel
import com.omdsh.app.ui.screens.EditorScreen
import com.omdsh.app.ui.screens.EditorViewModel
import com.omdsh.app.ui.screens.MessagesHomeScreen
import com.omdsh.app.ui.screens.NotificationScreen
import com.omdsh.app.ui.screens.NotificationViewModel
import com.omdsh.app.ui.screens.PostDetailScreen
import com.omdsh.app.ui.screens.PostDetailViewModel
import com.omdsh.app.ui.screens.PostListScreen
import com.omdsh.app.ui.screens.PostListViewModel
import com.omdsh.app.ui.screens.PrivateMsgScreen
import com.omdsh.app.ui.screens.PrivateMsgViewModel
import com.omdsh.app.ui.screens.ProfileScreen
import com.omdsh.app.ui.screens.ProfileViewModel
import com.omdsh.app.ui.screens.SettingsScreen
import com.omdsh.app.ui.screens.SettingsViewModel
import com.omdsh.app.ui.screens.TagsScreen

/** 路由表（规格 T10.1）。 */
object Routes {
    const val HOME = "home"
    const val TAGS = "tags"
    const val MESSAGES = "messages"
    const val MINE = "mine"
    const val POST_DETAIL = "post/{pid}"
    const val EDITOR = "editor?pid={pid}"
    const val LOGIN = "login"
    const val USER = "user/{username}"
    const val NOTIFICATION = "notification"
    const val PRIVATE_MSG = "private_msg?peer={peer}"
    const val SETTINGS = "settings"

    fun postDetail(pid: String) = "post/$pid"
    fun editor(pid: String? = null) = if (pid.isNullOrBlank()) "editor?pid=" else "editor?pid=$pid"
    fun user(username: String) = "user/$username"
    /** 打开私信页；带 peer 时直接进入该用户的会话。 */
    fun privateMsg(peer: String? = null): String =
        if (peer.isNullOrBlank()) "private_msg?peer=" else "private_msg?peer=$peer"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

private val bottomTabs = listOf(
    BottomTab(Routes.HOME, "首页", Icons.Filled.Home),
    BottomTab(Routes.TAGS, "标签", Icons.Filled.Label),
    BottomTab(Routes.MESSAGES, "消息", Icons.Filled.Notifications),
    BottomTab(Routes.MINE, "我的", Icons.Filled.AccountCircle),
)

/**
 * 应用主导航（规格 T10.1 / T10.2）。
 *
 * 底部 4 个 Tab：首页 / 标签 / 消息 / 我的。
 * 「消息」Tab 内再分「通知 / 私信」两个入口。
 */
@Composable
fun OmdshNavHost(appViewModel: AppViewModel) {
    val navController: NavHostController = rememberNavController()
    val isLoggedIn by appViewModel.session.isLoggedIn.collectAsStateWithLifecycle()
    val currentUser by appViewModel.currentUser.collectAsStateWithLifecycle()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in bottomTabs.map { it.route }

    Scaffold(
        // 顶部 inset 由各页面自己的 TopAppBar 处理，这里不能再加一次，
        // 否则状态栏高度会被算两遍（标题下方出现大片空白）。
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                Column {
                    OmdshDivider(startOffset = 0.dp)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                    bottomTabs.forEach { tab ->
                        val selected = backStackEntry?.destination?.hierarchy
                            ?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                if (tab.route == Routes.MESSAGES && (currentUser?.unRead ?: 0) > 0) {
                                    BadgedBox(
                                        badge = { Badge { Text("${currentUser?.unRead}") } },
                                    ) {
                                        Icon(tab.icon, contentDescription = tab.label)
                                    }
                                } else {
                                    Icon(tab.icon, contentDescription = tab.label)
                                }
                            },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                // 选中态用品牌主色（#0369A1），indicator 透明。
                                // 之前用 onPrimaryContainer 深藏青 + 大色块，
                                // 视觉上像"被选中的是背景块"，而不是品牌色高亮。
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = Color.Transparent,
                                unselectedIconColor = OmdshExtraColors.current.MetaFaint,
                                unselectedTextColor = OmdshExtraColors.current.MetaFaint,
                            ),
                        )
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding),
        ) {
            // ---------- 首页：帖子列表 ----------
            composable(Routes.HOME) {
                val vm: PostListViewModel = viewModel(
                    factory = PostListViewModel.factory(appViewModel.container),
                )
                PostListScreen(
                    viewModel = vm,
                    onPostClick = { navController.navigate(Routes.postDetail(it)) },
                    onCreatePost = {
                        if (isLoggedIn) {
                            navController.navigate(Routes.editor())
                        } else {
                            navController.navigate(Routes.LOGIN)
                        }
                    },
                )
            }

            // ---------- 标签 ----------
            composable(Routes.TAGS) {
                TagsScreen(
                    container = appViewModel.container,
                    onTagClick = { tag ->
                        navController.navigate(Routes.HOME) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                    onUserClick = { navController.navigate(Routes.user(it)) },
                )
            }

            // ---------- 消息（通知 / 私信入口） ----------
            composable(Routes.MESSAGES) {
                MessagesHomeScreen(
                    isLoggedIn = isLoggedIn,
                    onLoginRequired = { navController.navigate(Routes.LOGIN) },
                    onOpenNotification = { navController.navigate(Routes.NOTIFICATION) },
                    onOpenPrivateMsg = { navController.navigate(Routes.privateMsg()) },
                )
            }

            // ---------- 我的 ----------
            composable(Routes.MINE) {
                if (!isLoggedIn) {
                    val authVm: AuthViewModel = viewModel(
                        factory = AuthViewModel.factory(appViewModel.container),
                    )
                    AuthScreen(
                        vm = authVm,
                        onLoggedIn = {
                            appViewModel.refreshProfile()
                            navController.navigate(Routes.MINE) { launchSingleTop = true }
                        },
                    )
                } else {
                    val profileVm: ProfileViewModel = viewModel(
                        factory = ProfileViewModel.factory(appViewModel.container, ""),
                    )
                    ProfileScreen(
                        vm = profileVm,
                        isSelf = true,
                        onPostClick = { navController.navigate(Routes.postDetail(it)) },
                        onUserClick = { navController.navigate(Routes.user(it)) },
                        onSettings = { navController.navigate(Routes.SETTINGS) },
                        onEditPost = { navController.navigate(Routes.editor(it)) },
                    )
                }
            }

            // ---------- 帖子详情 ----------
            composable(
                route = Routes.POST_DETAIL,
                arguments = listOf(navArgument("pid") { type = NavType.StringType }),
            ) { entry ->
                val pid = entry.arguments?.getString("pid").orEmpty()
                val vm: PostDetailViewModel = viewModel(
                    factory = PostDetailViewModel.factory(
                        appViewModel.api,
                        appViewModel.container.userSearch,
                    ),
                )
                PostDetailScreen(
                    postId = pid,
                    viewModel = vm,
                    isLoggedIn = isLoggedIn,
                    onBack = { navController.popBackStack() },
                    onLoginRequired = { navController.navigate(Routes.LOGIN) },
                    onUserClick = { navController.navigate(Routes.user(it)) },
                )
            }

            // ---------- 发帖 / 编辑 ----------
            composable(
                route = Routes.EDITOR,
                arguments = listOf(
                    navArgument("pid") {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                ),
            ) { entry ->
                if (!isLoggedIn) {
                    LaunchedEffect(Unit) { navController.navigate(Routes.LOGIN) }
                    return@composable
                }
                val pid = entry.arguments?.getString("pid").orEmpty()
                val vm: EditorViewModel = viewModel(
                    factory = EditorViewModel.factory(appViewModel.container, pid),
                )
                EditorScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onSaved = { newPid ->
                        navController.popBackStack()
                        if (newPid.isNotBlank()) {
                            navController.navigate(Routes.postDetail(newPid))
                        }
                    },
                )
            }

            // ---------- 登录 / 注册 ----------
            composable(Routes.LOGIN) {
                val authVm: AuthViewModel = viewModel(
                    factory = AuthViewModel.factory(appViewModel.container),
                )
                AuthScreen(
                    vm = authVm,
                    onLoggedIn = {
                        appViewModel.refreshProfile()
                        navController.popBackStack()
                    },
                    onOpenForgot = { navController.navigate(Routes.LOGIN + "?forgot=1") },
                )
            }

            // ---------- 用户主页 ----------
            composable(
                route = Routes.USER,
                arguments = listOf(navArgument("username") { type = NavType.StringType }),
            ) { entry ->
                val username = entry.arguments?.getString("username").orEmpty()
                val vm: ProfileViewModel = viewModel(
                    factory = ProfileViewModel.factory(appViewModel.container, username),
                )
                ProfileScreen(
                    vm = vm,
                    isSelf = false,
                    onPostClick = { navController.navigate(Routes.postDetail(it)) },
                    onUserClick = { navController.navigate(Routes.user(it)) },
                    onSendMessage = { target ->
                        if (isLoggedIn) {
                            navController.navigate(Routes.privateMsg(target))
                        } else {
                            navController.navigate(Routes.LOGIN)
                        }
                    },
                )
            }

            // ---------- 通知 ----------
            composable(Routes.NOTIFICATION) {
                if (!isLoggedIn) {
                    LaunchedEffect(Unit) { navController.navigate(Routes.LOGIN) }
                    return@composable
                }
                val vm: NotificationViewModel = viewModel(
                    factory = NotificationViewModel.factory(appViewModel.container),
                )
                NotificationScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onPostClick = { navController.navigate(Routes.postDetail(it)) },
                )
            }

            // ---------- 私信 ----------
            composable(
                route = Routes.PRIVATE_MSG,
                arguments = listOf(
                    navArgument("peer") {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                ),
            ) { entry ->
                if (!isLoggedIn) {
                    LaunchedEffect(Unit) { navController.navigate(Routes.LOGIN) }
                    return@composable
                }
                val peer = entry.arguments?.getString("peer").orEmpty()
                val myName = currentUser?.username.orEmpty()
                val vm: PrivateMsgViewModel = viewModel(
                    factory = PrivateMsgViewModel.factory(appViewModel.container, myName),
                )
                // 从用户主页点「发私信」进来时，直接打开和该用户的会话
                LaunchedEffect(peer) {
                    if (peer.isNotBlank()) vm.openConversation(peer)
                }
                PrivateMsgScreen(
                    vm = vm,
                    myUsername = myName,
                    onBack = { navController.popBackStack() },
                    onUserClick = { navController.navigate(Routes.user(it)) },
                )
            }

            // ---------- 设置 ----------
            composable(Routes.SETTINGS) {
                if (!isLoggedIn) {
                    LaunchedEffect(Unit) { navController.navigate(Routes.LOGIN) }
                    return@composable
                }
                val vm: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.factory(appViewModel.container),
                )
                SettingsScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onRelogin = {
                        appViewModel.logout()
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(Routes.MINE)
                        }
                    },
                )
            }
        }
    }
}
