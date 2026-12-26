package app.nanalu.presentation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.nanalu.AppContainer
import app.nanalu.R
import app.nanalu.domain.settings.AppSettings
import app.nanalu.presentation.components.LocalTimeFormat
import app.nanalu.presentation.content.ArticleScreen
import app.nanalu.presentation.content.ContentRoute
import app.nanalu.presentation.content.ContentViewModel
import app.nanalu.presentation.history.EpisodeFormRoute
import app.nanalu.presentation.history.EpisodeFormViewModel
import app.nanalu.presentation.history.HistoryRoute
import app.nanalu.presentation.history.HistoryViewModel
import app.nanalu.presentation.home.HomeRoute
import app.nanalu.presentation.home.HomeViewModel
import app.nanalu.presentation.navigation.Routes
import app.nanalu.presentation.navigation.TopLevelDestination
import app.nanalu.presentation.profile.ProfileFormRoute
import app.nanalu.presentation.profile.ProfileFormViewModel
import app.nanalu.presentation.profile.ProfileRoute
import app.nanalu.presentation.profile.ProfileViewModel
import app.nanalu.presentation.settings.AboutScreen
import app.nanalu.presentation.settings.PreferencesScreen
import app.nanalu.presentation.settings.PrivacyScreen
import app.nanalu.presentation.settings.PrivacyViewModel
import app.nanalu.presentation.settings.SettingsViewModel
import app.nanalu.presentation.stats.StatsRoute
import app.nanalu.presentation.stats.StatsViewModel
import app.nanalu.presentation.theme.NanaluTheme
import kotlinx.coroutines.launch

private inline fun <reified T : ViewModel> vmFactory(crossinline create: () -> T): ViewModelProvider.Factory =
    viewModelFactory { initializer { create() } }

@Composable
fun NanaluApp(container: AppContainer) {
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    NanaluTheme {
        CompositionLocalProvider(LocalTimeFormat provides settings.timeFormat) {
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route
            val showBottomBar = TopLevelDestination.entries.any { it.route == currentRoute }

            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            val showMessage: (String) -> Unit = { message -> scope.launch { snackbarHostState.showSnackbar(message) } }
            val createdMessage = stringResource(R.string.message_profile_created)
            val updatedMessage = stringResource(R.string.message_profile_updated)
            val episodeCreated = stringResource(R.string.message_episode_created)
            val episodeUpdated = stringResource(R.string.message_episode_updated)
            val episodeDeleted = stringResource(R.string.message_episode_deleted)
            val openForm = { edit: Boolean -> navController.navigate(Routes.profileForm(edit)) }
            val profiles = container.childProfileRepository
            val sleep = container.sleepEpisodeRepository

            // Cada tela cuida do próprio inset superior para o céu da Início poder ir até a borda.
            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showBottomBar) NavigationBar {
                        TopLevelDestination.entries.forEach { destination ->
                            NavigationBarItem(
                                selected = currentRoute == destination.route,
                                onClick = {
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(destination.icon, contentDescription = null) },
                                label = { Text(stringResource(destination.labelRes)) },
                            )
                        }
                    }
                },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = TopLevelDestination.HOME.route,
                    modifier = Modifier.padding(innerPadding),
                ) {
                    composable(TopLevelDestination.HOME.route) {
                        val viewModel: HomeViewModel = viewModel(factory = vmFactory { HomeViewModel(profiles, sleep) })
                        HomeRoute(viewModel, onCreateProfile = { openForm(false) }, onMessage = showMessage)
                    }
                    composable(TopLevelDestination.HISTORY.route) {
                        val viewModel: HistoryViewModel = viewModel(factory = vmFactory { HistoryViewModel(profiles, sleep) })
                        HistoryRoute(
                            viewModel = viewModel,
                            onOpenEpisode = { navController.navigate(Routes.episodeForm(it)) },
                            onAddEpisode = { navController.navigate(Routes.episodeForm(null)) },
                            onRegisterChild = { openForm(false) },
                        )
                    }
                    composable(TopLevelDestination.STATS.route) {
                        val viewModel: StatsViewModel = viewModel(factory = vmFactory { StatsViewModel(profiles, sleep) })
                        StatsRoute(viewModel)
                    }
                    composable(TopLevelDestination.CONTENT.route) {
                        val viewModel: ContentViewModel = viewModel(factory = vmFactory { ContentViewModel(profiles) })
                        ContentRoute(viewModel, onOpenArticle = { navController.navigate(Routes.article(it)) })
                    }
                    composable(TopLevelDestination.PROFILE.route) {
                        val viewModel: ProfileViewModel = viewModel(factory = vmFactory { ProfileViewModel(profiles) })
                        ProfileRoute(
                            viewModel = viewModel,
                            onCreate = { openForm(false) },
                            onEdit = { openForm(true) },
                            onMessage = showMessage,
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            onOpenPrivacy = { navController.navigate(Routes.PRIVACY) },
                            onOpenAbout = { navController.navigate(Routes.ABOUT) },
                        )
                    }
                    composable(
                        route = Routes.PROFILE_FORM_PATTERN,
                        arguments = listOf(navArgument(Routes.EDIT_ARG) { type = NavType.BoolType; defaultValue = false }),
                    ) { entry ->
                        val editing = entry.arguments?.getBoolean(Routes.EDIT_ARG) ?: false
                        val viewModel: ProfileFormViewModel = viewModel(factory = vmFactory { ProfileFormViewModel(profiles, editing) })
                        ProfileFormRoute(
                            viewModel = viewModel,
                            onClose = { navController.popBackStack() },
                            onSaved = { wasEditing ->
                                navController.popBackStack()
                                showMessage(if (wasEditing) updatedMessage else createdMessage)
                            },
                        )
                    }
                    composable(
                        route = Routes.EPISODE_FORM_PATTERN,
                        arguments = listOf(navArgument(Routes.EPISODE_ID_ARG) { type = NavType.StringType; nullable = true; defaultValue = null }),
                    ) { entry ->
                        val episodeId = entry.arguments?.getString(Routes.EPISODE_ID_ARG)
                        val viewModel: EpisodeFormViewModel = viewModel(factory = vmFactory { EpisodeFormViewModel(profiles, sleep, episodeId) })
                        EpisodeFormRoute(
                            viewModel = viewModel,
                            onClose = { navController.popBackStack() },
                            onSaved = { wasEditing ->
                                navController.popBackStack()
                                showMessage(if (wasEditing) episodeUpdated else episodeCreated)
                            },
                            onDeleted = {
                                navController.popBackStack()
                                showMessage(episodeDeleted)
                            },
                        )
                    }
                    composable(
                        route = Routes.ARTICLE_PATTERN,
                        arguments = listOf(navArgument(Routes.ARTICLE_ID_ARG) { type = NavType.StringType }),
                    ) { entry ->
                        ArticleScreen(entry.arguments?.getString(Routes.ARTICLE_ID_ARG).orEmpty(), onBack = { navController.popBackStack() })
                    }
                    composable(Routes.SETTINGS) {
                        val viewModel: SettingsViewModel = viewModel(factory = vmFactory { SettingsViewModel(container.settingsRepository) })
                        PreferencesScreen(viewModel, onBack = { navController.popBackStack() })
                    }
                    composable(Routes.PRIVACY) {
                        val viewModel: PrivacyViewModel = viewModel(factory = vmFactory { PrivacyViewModel(profiles, container.settingsRepository) })
                        PrivacyScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onDeleted = { navController.popBackStack() },
                            onMessage = showMessage,
                        )
                    }
                    composable(Routes.ABOUT) {
                        AboutScreen(onBack = { navController.popBackStack() }, onOpenArticle = { navController.navigate(Routes.article(it)) })
                    }
                }
            }
        }
    }
}
