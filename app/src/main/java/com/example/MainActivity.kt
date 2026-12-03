package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.model.UserProfile
import com.example.data.repository.AiRepository
import com.example.data.repository.JobsRepository
import com.example.data.repository.ProfileRepository
import com.example.ui.screens.AtsResultScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CareerAdvisorScreen
import com.example.ui.screens.CreateCvScreen
import com.example.ui.screens.ExperiencePoolScreen
import com.example.ui.screens.ImportCvScreen
import com.example.ui.screens.RecommendedJobsScreen
import com.example.ui.screens.UpdateProfileScreen
import com.example.ui.theme.CVRadarTheme
import com.example.util.ads.RewardedAdManager
import com.example.util.firebase.UiState
import com.example.util.firebase.configureAppCheck
import com.example.util.parser.DocumentTextExtractor
import com.example.viewmodel.CareerAdvisorViewModel
import com.example.viewmodel.CvGeneratorViewModel
import com.example.viewmodel.ImportCvViewModel
import com.example.viewmodel.JobsViewModel
import com.example.viewmodel.ProfileViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

private val Context.settingsDataStore by preferencesDataStore(name = "cvradar_settings")
private val KEY_DARK_THEME = booleanPreferencesKey("dark_theme_enabled")

sealed interface Route {
    @Serializable data object Pool : Route
    @Serializable data object CreateCv : Route
    @Serializable data object Jobs : Route
    @Serializable data object Advisor : Route
    @Serializable data class ImportCv(val initialTab: Int = 0) : Route
    @Serializable data object UpdateProfile : Route
    @Serializable data object AtsResult : Route
}

private data class BottomTabItem(
    val route: Route,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        RewardedAdManager.initialize(applicationContext)

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val darkThemeEnabled by remember(context) {
                context.settingsDataStore.data.map { prefs -> prefs[KEY_DARK_THEME] ?: false }
            }.collectAsStateWithLifecycle(initialValue = false)

            CVRadarTheme(darkTheme = darkThemeEnabled) {
                CVRadarAppRoot(
                    darkThemeEnabled = darkThemeEnabled,
                    onToggleDarkTheme = { enabled ->
                        scope.launch {
                            context.settingsDataStore.edit { it[KEY_DARK_THEME] = enabled }
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun CVRadarAppRoot(
    darkThemeEnabled: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit,
    auth: FirebaseAuth = Firebase.auth
) {
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            CVRadarAuthenticatedShell(
                currentUserId = user.uid,
                displayName = user.displayName.orEmpty(),
                email = user.email.orEmpty(),
                darkThemeEnabled = darkThemeEnabled,
                onToggleDarkTheme = onToggleDarkTheme
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CVRadarAuthenticatedShell(
    currentUserId: String,
    displayName: String,
    email: String,
    darkThemeEnabled: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit
) {
    val profileViewModel: ProfileViewModel = viewModel(
        key = "profile_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                ProfileViewModel(ProfileRepository(db), currentUserId, displayName, email)
            }
        }
    )

    val importCvViewModel: ImportCvViewModel = viewModel(
        key = "import_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                ImportCvViewModel(
                    aiRepository = AiRepository(),
                    profileRepository = ProfileRepository(db),
                    extractor = DocumentTextExtractor(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val cvGeneratorViewModel: CvGeneratorViewModel = viewModel(
        key = "cvgen_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                CvGeneratorViewModel(
                    aiRepository = AiRepository(),
                    profileRepository = ProfileRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val jobsViewModel: JobsViewModel = viewModel(
        key = "jobs_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                JobsViewModel(
                    jobsRepository = JobsRepository(db, AiRepository()),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val advisorViewModel: CareerAdvisorViewModel = viewModel(
        key = "advisor_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                CareerAdvisorViewModel(
                    aiRepository = AiRepository(),
                    profileRepository = ProfileRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val profileState by profileViewModel.profileState.collectAsStateWithLifecycle()
    val experiencesState by profileViewModel.experiencesState.collectAsStateWithLifecycle()
    val projectsState by profileViewModel.projectsState.collectAsStateWithLifecycle()
    val educationsState by profileViewModel.educationsState.collectAsStateWithLifecycle()
    val cvVersionsState by profileViewModel.cvVersionsState.collectAsStateWithLifecycle()
    val isSavingProfile by profileViewModel.isSaving.collectAsStateWithLifecycle()

    val profileActionMsg by profileViewModel.actionMessage.collectAsStateWithLifecycle()
    val jobsStatusMsg by jobsViewModel.statusMessage.collectAsStateWithLifecycle()
    val advisorStatusMsg by advisorViewModel.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(profileActionMsg) {
        profileActionMsg?.let {
            snackbarHostState.showSnackbar(it)
            profileViewModel.consumeActionMessage()
        }
    }
    LaunchedEffect(jobsStatusMsg) {
        jobsStatusMsg?.let {
            snackbarHostState.showSnackbar(it)
            jobsViewModel.consumeStatusMessage()
        }
    }
    LaunchedEffect(advisorStatusMsg) {
        advisorStatusMsg?.let {
            snackbarHostState.showSnackbar(it)
            advisorViewModel.consumeStatusMessage()
        }
    }

    val currentProfile = (profileState as? UiState.Success)?.data
        ?: UserProfile(userId = currentUserId, fullName = displayName, email = email)
    val experiences = (experiencesState as? UiState.Success)?.data.orEmpty()
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val educations = (educationsState as? UiState.Success)?.data.orEmpty()
    val savedVersions = (cvVersionsState as? UiState.Success)?.data.orEmpty()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val tabs = remember {
        listOf(
            BottomTabItem(
                route = Route.Pool,
                label = "Havuz",
                selectedIcon = Icons.Filled.FolderShared,
                unselectedIcon = Icons.Outlined.FolderShared,
                testTag = "nav_tab_pool"
            ),
            BottomTabItem(
                route = Route.CreateCv,
                label = "CV Üret",
                selectedIcon = Icons.Filled.AutoAwesome,
                unselectedIcon = Icons.Outlined.AutoAwesome,
                testTag = "nav_tab_create_cv"
            ),
            BottomTabItem(
                route = Route.Jobs,
                label = "İşler",
                selectedIcon = Icons.Filled.WorkOutline,
                unselectedIcon = Icons.Outlined.WorkOutline,
                testTag = "nav_tab_jobs"
            ),
            BottomTabItem(
                route = Route.Advisor,
                label = "Danışman",
                selectedIcon = Icons.Filled.Chat,
                unselectedIcon = Icons.Outlined.Chat,
                testTag = "nav_tab_advisor"
            )
        )
    }

    val isTopLevelTab = tabs.any { tab ->
        currentDestination?.hasRoute(tab.route::class) == true
    }

    fun navigateToTab(route: Route) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                if (isTopLevelTab) {
                    CenterAlignedTopAppBar(
                        title = {
                            Row(
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Radar,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "  CVRadar",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { navController.navigate(Route.UpdateProfile) },
                                modifier = Modifier.testTag("topbar_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ManageAccounts,
                                    contentDescription = "Bilgilerimi Güncelle"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                }
            },
            bottomBar = {
                if (isTopLevelTab && !useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevelTab && useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = Route.Pool
                    ) {
                        composable<Route.Pool> {
                            ExperiencePoolScreen(
                                profileState = profileState,
                                experiencesState = experiencesState,
                                projectsState = projectsState,
                                educationsState = educationsState,
                                onOpenImportCv = { initialTab ->
                                    importCvViewModel.resetState()
                                    navController.navigate(Route.ImportCv(initialTab))
                                },
                                onOpenUpdateProfile = {
                                    navController.navigate(Route.UpdateProfile)
                                },
                                onSaveExperience = profileViewModel::saveExperience,
                                onDeleteExperience = profileViewModel::deleteExperience,
                                onSaveProject = profileViewModel::saveProject,
                                onDeleteProject = profileViewModel::deleteProject,
                                onSaveEducation = profileViewModel::saveEducation,
                                onDeleteEducation = profileViewModel::deleteEducation
                            )
                        }

                        composable<Route.CreateCv> {
                            CreateCvScreen(
                                viewModel = cvGeneratorViewModel,
                                profile = currentProfile,
                                experiences = experiences,
                                projects = projects,
                                educations = educations,
                                savedVersions = savedVersions,
                                onOpenResult = { navController.navigate(Route.AtsResult) },
                                onDeleteVersion = profileViewModel::deleteCvVersion
                            )
                        }

                        composable<Route.Jobs> {
                            RecommendedJobsScreen(
                                viewModel = jobsViewModel,
                                profile = currentProfile,
                                experiences = experiences,
                                projects = projects,
                                educations = educations
                            )
                        }

                        composable<Route.Advisor> {
                            CareerAdvisorScreen(
                                viewModel = advisorViewModel,
                                profile = currentProfile,
                                experiences = experiences,
                                projects = projects,
                                educations = educations
                            )
                        }

                        composable<Route.ImportCv> { backStackEntry ->
                            val routeArgs = backStackEntry.toRoute<Route.ImportCv>()
                            ImportCvScreen(
                                viewModel = importCvViewModel,
                                currentProfile = currentProfile,
                                initialTab = routeArgs.initialTab,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable<Route.UpdateProfile> {
                            UpdateProfileScreen(
                                profile = currentProfile,
                                isSaving = isSavingProfile,
                                darkThemeEnabled = darkThemeEnabled,
                                onToggleDarkTheme = onToggleDarkTheme,
                                viewModel = profileViewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable<Route.AtsResult> {
                            AtsResultScreen(
                                viewModel = cvGeneratorViewModel,
                                candidateName = currentProfile.fullName,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
