package com.example.chineselearningapp.core.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.chineselearningapp.feature.dictionary.*
import com.example.chineselearningapp.feature.vocabulary.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.chineselearningapp.feature.dictionary.handwriting.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import com.example.chineselearningapp.R
import com.example.chineselearningapp.core.designsystem.*
import com.example.chineselearningapp.feature.auth.*
import com.example.chineselearningapp.feature.home.HomeScreen
import com.example.chineselearningapp.feature.home.HomeUiState
import com.example.chineselearningapp.feature.home.HomeViewModel
import com.example.chineselearningapp.feature.home.StreakIncrementOverlay
import com.example.chineselearningapp.feature.lesson.*
import com.example.chineselearningapp.feature.roadmap.*
import com.example.chineselearningapp.feature.review.*
import com.example.chineselearningapp.feature.profile.AvatarPickerScreen
import com.example.chineselearningapp.feature.profile.ProfileScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProtectedGraph(state: SessionState, actions: SessionActions,
    connectivity: ConnectivityState, retryConnection: () -> Unit, lessonViewModel: LessonPlayerViewModel?, dictionaryRepository: com.example.chineselearningapp.domain.repository.DictionaryRepository? = null,
    handwritingFactory: (() -> HandwritingRecognizer)? = null,
    wordbookRepository: com.example.chineselearningapp.domain.repository.PersonalVocabularyRepository? = null,
    reviewRepository: com.example.chineselearningapp.domain.repository.ReviewRepository? = null,
    roadmapRepository: com.example.chineselearningapp.domain.repository.RoadmapRepository? = null,
    homeViewModel: HomeViewModel? = null,
    streakRepository: com.example.chineselearningapp.domain.repository.StreakRepository? = null,
    levelRepository: com.example.chineselearningapp.domain.repository.LevelRepository? = null,
    mascotRepository: com.example.chineselearningapp.domain.repository.MascotRepository? = null) {
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val appPreferences = remember(context) { com.example.chineselearningapp.core.datastore.AppPreferences(context) }
    val currentMascot by (mascotRepository?.current
        ?: remember(appPreferences) {
            kotlinx.coroutines.flow.flow {
                appPreferences.selectedMascotId.collect {
                    emit(com.example.chineselearningapp.domain.model.MascotCharacter.fromWire(it))
                }
            }
        }).collectAsStateWithLifecycle(initialValue = com.example.chineselearningapp.domain.model.MascotCharacter.TIGER)
    CompositionLocalProvider(LocalMascot provides currentMascot) {
    val controller = rememberNavController()
    val entry by controller.currentBackStackEntryAsState()
    val destination = Destination.entries.firstOrNull { it.name == entry?.destination?.route }
    val topLevel = destination in mainDestinations
    val playerOpen = entry?.destination?.route == "player"
    val reviewModel: ReviewViewModel? = reviewRepository?.let { repo ->
        viewModel(
            key = "review_${state.account?.id}",
            factory = viewModelFactory {
                initializer {
                    ReviewViewModel(repo, createSavedStateHandle(), checkNotNull(state.account).id, streakRepository = streakRepository)
                }
            }
        )
    }
    val roadmapModel: RoadmapViewModel? = roadmapRepository?.let { repo ->
        viewModel(
            key = "roadmap_${state.account?.id}",
            factory = viewModelFactory {
                initializer {
                    RoadmapViewModel(repo, createSavedStateHandle(), checkNotNull(state.account).id, handwritingFactory?.invoke(), streakRepository, levelRepository)
                }
            }
        )
    }
    val learnedRepo = remember(state.account?.id, wordbookRepository, reviewRepository) {
        wordbookRepository?.let { repo ->
            com.example.chineselearningapp.feature.vocabulary.data.DefaultLearnedWordsRepository(
                repo,
                reviewRepository
            )
        }
    }
    val homeState = homeViewModel?.state?.collectAsStateWithLifecycle()?.value
    val roadmapState = roadmapModel?.state?.collectAsStateWithLifecycle()?.value
    val reviewState = reviewModel?.state?.collectAsStateWithLifecycle()?.value
    val learnedWords by (learnedRepo?.observeAll() ?: remember { kotlinx.coroutines.flow.flowOf(emptyList()) })
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val latestLearnedWords by rememberUpdatedState(learnedWords)
    val freePracticeModel: com.example.chineselearningapp.feature.review.FreePracticeViewModel? =
        if (state.account != null && learnedRepo != null) {
            val freeRepo = remember(learnedRepo) {
                com.example.chineselearningapp.feature.review.DefaultFreePracticeRepository(
                    learnedWordsProvider = { latestLearnedWords }
                )
            }
            viewModel(
                key = "free_practice_${state.account?.id}",
                factory = viewModelFactory {
                    initializer {
                        com.example.chineselearningapp.feature.review.FreePracticeViewModel(
                            freePracticeRepository = freeRepo,
                            learnedWordsProvider = { latestLearnedWords },
                            appPreferences = appPreferences,
                            streakRepository = streakRepository,
                            recognizer = handwritingFactory?.invoke()
                        )
                    }
                }
            )
        } else null
    val freePracticeState = freePracticeModel?.state?.collectAsStateWithLifecycle()?.value
    LaunchedEffect(learnedWords, freePracticeModel) {
        freePracticeModel?.refreshPool()
    }
    val dueReviewCount = reviewState?.dashboard?.due ?: 0
    val homeBadgeDot = homeState != null && !homeState.isCheckedInToday
    val reviewSessionOpen = destination == Destination.Review && reviewState?.sessionOpen == true
    val freePracticeSessionOpen = destination == Destination.Review && freePracticeState?.sessionOpen == true
    var roadmapInLesson by remember { mutableStateOf(false) }
    var pendingVocabularyLevelFilter by rememberSaveable { mutableStateOf<Int?>(null) }
    val navScope = rememberCoroutineScope()
    LaunchedEffect(destination) {
        if (destination != Destination.Learning && destination != Destination.Roadmap) {
            roadmapInLesson = false
        }
        if (destination == Destination.Home || destination == Destination.Review) {
            reviewModel?.refresh()
        }
        if (destination == Destination.Home || destination == Destination.Profile) {
            homeViewModel?.refresh()
        }
        if ((destination == Destination.Profile || destination == Destination.Review) && learnedRepo != null) {
            runCatching { learnedRepo.refresh() }
        }
    }
    val showBottomBar = topLevel && !playerOpen && !reviewSessionOpen && !freePracticeSessionOpen && !roadmapInLesson
    val open: (Destination) -> Unit = { target ->
        if (target in mainDestinations) controller.openMainDestination(target)
        else controller.navigate(target.name) { launchSingleTop = true }
    }
    var pendingStreakEvent by remember { mutableStateOf<com.example.chineselearningapp.domain.model.StreakIncrementEvent?>(null) }
    LaunchedEffect(streakRepository) {
        streakRepository?.incrementEvents?.collect { event ->
            pendingStreakEvent = event
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0f),
        bottomBar = { if (showBottomBar) MainBottomBar(destination, open, dueReviewCount, homeBadgeDot) },
        topBar = {
            if (!topLevel && !playerOpen && destination != null && destination != Destination.Roadmap) {
                TopAppBar(title = { Text(stringResource(destination.title)) }, navigationIcon = {
                    TextButton(onClick = { controller.popBackStack() }) { Text(stringResource(R.string.screen_back)) }
                }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0f)))
            }
        }) { padding ->
        NavHost(controller, startDestination = Destination.Home.name, modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(180)) }, exitTransition = { fadeOut(tween(120)) }) {
            composable(Destination.Home.name) {
                HomeScreen(
                    state = state,
                    openLessons = { open(Destination.Lessons) },
                    openRoadmap = { open(Destination.Learning) },
                    openVocabulary = { open(Destination.Vocabulary) },
                    openReview = {
                        reviewModel?.start()
                        open(Destination.Review)
                    },
                    openProfile = { open(Destination.Profile) },
                    reload = actions.reload,
                    homeState = homeState ?: HomeUiState(),
                    checkInEvents = homeViewModel?.checkInEvents,
                    onCheckInToday = { homeViewModel?.checkInToday() },
                    roadmapState = roadmapState,
                    onOpenNextLesson = { node ->
                        roadmapModel?.open(node)
                        open(Destination.Roadmap)
                    },
                    reviewDashboard = reviewState?.dashboard,
                    onOpenCheckInCalendar = { controller.navigate("check_in_calendar") { launchSingleTop = true } },
                )
            }
            composable("check_in_calendar") {
                if (homeViewModel != null) {
                    com.example.chineselearningapp.feature.home.CheckInCalendarScreen(
                        homeViewModel = homeViewModel,
                        homeState = homeState ?: HomeUiState(),
                        checkInEvents = homeViewModel.checkInEvents,
                        onBack = { controller.popBackStack() },
                    )
                }
            }
            composable(Destination.Lessons.name) {
                PreviewLessonsScreen(state, { version ->
                    if (lessonViewModel == null) actions.start(version) else {
                        lessonViewModel.open(version)
                        controller.navigate("player") { launchSingleTop = true }
                    }
                }, { run ->
                    if (lessonViewModel == null) actions.resume(run) else {
                        lessonViewModel.open(null, run)
                        controller.navigate("player") { launchSingleTop = true }
                    }
                }, actions.checkpoint, actions.reload)
            }
            composable("player") {
                if (lessonViewModel != null) {
                    val player by lessonViewModel.state.collectAsStateWithLifecycle()
                    LaunchedEffect(player.loading, player.bundle, player.error) {
                        // A process restart may restore this route without its in-memory run.
                        if (!player.loading && player.bundle == null && player.error == null) controller.popBackStack()
                    }
                    LaunchedEffect(player.closed, player.expired) {
                        if (player.expired) actions.reload()
                        else if (player.closed) { controller.popBackStack(); actions.reload() }
                    }
                    LessonPlayerScreen(player, lessonViewModel::move, lessonViewModel::exit,
                        lessonViewModel::retry, lessonViewModel::persist, lessonViewModel::ink, lessonViewModel::loadMedia)
                }
            }
            composable(Destination.Roadmap.name) {
                if (roadmapModel != null && roadmapState != null) {
                    LaunchedEffect(roadmapState.expired) { if (roadmapState.expired) actions.reload() }
                    LaunchedEffect(roadmapState.lesson != null) { roadmapInLesson = roadmapState.lesson != null }
                    VocabularyRoadmapScreen(
                        state = roadmapState,
                        model = roadmapModel,
                        showBack = true,
                        back = { controller.popBackStack() },
                        learnedWords = learnedWords,
                        streakRepository = streakRepository,
                        levelRepository = levelRepository,
                        onOpenWordDetail = { wordId ->
                            controller.navigate(dictionaryDetailRoute(wordId)) { launchSingleTop = true }
                        },
                        onReviewSessionOpenChange = { open ->
                            roadmapInLesson = open || roadmapState.lesson != null
                        }
                    )
                } else RoadmapEmpty()
            }
            composable(Destination.Learning.name) {
                if (roadmapModel != null && roadmapState != null) {
                    LaunchedEffect(roadmapState.expired) { if (roadmapState.expired) actions.reload() }
                    LaunchedEffect(roadmapState.lesson != null) { roadmapInLesson = roadmapState.lesson != null }
                    VocabularyRoadmapScreen(
                        state = roadmapState,
                        model = roadmapModel,
                        showBack = false,
                        learnedWords = learnedWords,
                        streakRepository = streakRepository,
                        levelRepository = levelRepository,
                        onOpenWordDetail = { wordId ->
                            controller.navigate(dictionaryDetailRoute(wordId)) { launchSingleTop = true }
                        },
                        onReviewSessionOpenChange = { open ->
                            roadmapInLesson = open || roadmapState.lesson != null
                        }
                    )
                } else RoadmapEmpty()
            }
            composable(DICTIONARY_SEARCH_ROUTE) { backStackEntry ->
                if (dictionaryRepository != null) {
                    val model: DictionarySearchViewModel = viewModel(viewModelStoreOwner = backStackEntry,
                        factory = viewModelFactory { initializer {
                            DictionarySearchViewModel(dictionaryRepository, createSavedStateHandle())
                        } })
                    val search by model.state.collectAsStateWithLifecycle()
                    val handwriting: HandwritingViewModel? = if (handwritingFactory == null) null else
                        viewModel(viewModelStoreOwner = backStackEntry, factory = viewModelFactory {
                            initializer { HandwritingViewModel(handwritingFactory()) }
                        })
                    LaunchedEffect(search.phase) { if (search.phase == DictionaryPhase.Expired) actions.reload() }
                    DictionarySearchScreen(
                        state = search,
                        edit = model::edit,
                        retry = model::retry,
                        loadMore = model::loadMore,
                        open = {
                            controller.navigate(dictionaryDetailRoute(it)) { launchSingleTop = true }
                        },
                        back = { controller.popBackStack() },
                        handwriting = handwriting,
                        learnedWordsRepository = learnedRepo,
                        onSessionExpired = actions.reload
                    )
                }
            }
            composable(DICTIONARY_DETAIL_ROUTE, arguments = listOf(navArgument("entryId") { type = NavType.StringType })) { backStackEntry ->
                if (dictionaryRepository != null) {
                    val model: DictionaryDetailViewModel = viewModel(viewModelStoreOwner = backStackEntry,
                        factory = viewModelFactory { initializer {
                            DictionaryDetailViewModel(dictionaryRepository, createSavedStateHandle())
                        } })
                    val detail by model.state.collectAsStateWithLifecycle()
                    LaunchedEffect(detail.phase) { if (detail.phase == DictionaryPhase.Expired) actions.reload() }
                    val savedModel: SavedEntryViewModel? = if (learnedRepo != null || wordbookRepository == null) null else {
                        viewModel(viewModelStoreOwner = backStackEntry, factory = viewModelFactory { initializer {
                            SavedEntryViewModel(wordbookRepository, checkNotNull(backStackEntry.arguments?.getString("entryId")))
                        } })
                    }
                    val saved = savedModel?.state?.collectAsStateWithLifecycle()?.value
                    LaunchedEffect(saved?.expired) { if (saved?.expired == true) actions.reload() }
                    DictionaryDetailScreen(
                        state = detail,
                        retry = model::retry,
                        back = { controller.popBackStack() },
                        learnedWordsRepository = learnedRepo,
                        onSessionExpired = actions.reload
                    ) {
                        if (saved != null) SavedVocabularyAction(saved, savedModel::save, savedModel::refresh)
                    }
                }
            }
            composable(Destination.Review.name) { backStackEntry ->
                if (reviewModel != null && reviewState != null) {
                    val reviewOwner = remember(backStackEntry) { controller.getBackStackEntry(controller.graph.id) }
                    LaunchedEffect(reviewState.signedOut) { if (reviewState.signedOut) actions.reload() }
                    DisposableEffect(backStackEntry, reviewModel) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) reviewModel.onResume()
                        }
                        backStackEntry.lifecycle.addObserver(observer)
                        onDispose { backStackEntry.lifecycle.removeObserver(observer) }
                    }
                    val ink: ReviewHandwritingViewModel? = if (handwritingFactory == null) null else
                        viewModel(viewModelStoreOwner = reviewOwner, factory = viewModelFactory { initializer {
                            ReviewHandwritingViewModel(handwritingFactory(), createSavedStateHandle(), checkNotNull(state.account).id)
                        } })
                    ReviewScreen(
                        state = reviewState,
                        model = reviewModel,
                        ink = ink,
                        onLearnNewWords = { open(Destination.Learning) },
                        learnedWords = learnedWords,
                        onOpenVocabularyLevel = { level ->
                            pendingVocabularyLevelFilter = level
                            open(Destination.Vocabulary)
                        },
                        onRefresh = {
                            reviewModel.refresh()
                            if (learnedRepo != null) {
                                navScope.launch { runCatching { learnedRepo.refresh() } }
                            }
                        },
                        freePracticeModel = freePracticeModel,
                        freePracticeState = freePracticeState,
                        onOpenWord = { controller.navigate(dictionaryDetailRoute(it)) { launchSingleTop = true } }
                    )
                }
            }
            composable(Destination.Profile.name) {
                ProfileScreen(
                    state = state,
                    logout = actions.logout,
                    openConnectivity = { open(Destination.Connectivity) },
                    homeState = homeState ?: HomeUiState(),
                    learnedWordsCount = learnedWords.size,
                    openAvatarPicker = { controller.navigate("avatar_picker") { launchSingleTop = true } },
                    syncBeforeLogout = { mascotRepository?.flushPendingSync() ?: true },
                    forceLogout = actions.forceLogout,
                    clearLocalUserData = {
                        mascotRepository?.clearLocal() ?: appPreferences.clearUserPreferences()
                    },
                )
            }
            composable("avatar_picker") {
                AvatarPickerScreen(
                    onBack = { controller.popBackStack() },
                    onConfirmCharacter = { character ->
                        if (mascotRepository != null) {
                            mascotRepository.select(character)
                        } else {
                            appPreferences.setSelectedMascotId(character.name)
                        }
                    },
                )
            }
            composable(Destination.Connectivity.name) {
                RoadmapScreen(connectivity, retryConnection)
            }
            composable(Destination.Vocabulary.name) { backStackEntry ->
                if (learnedRepo != null) {
                    val model: VocabularyViewModel = viewModel(
                        viewModelStoreOwner = backStackEntry,
                        factory = viewModelFactory {
                            initializer {
                                VocabularyViewModel(learnedRepo, createSavedStateHandle())
                            }
                        }
                    )
                    val vocabState by model.state.collectAsStateWithLifecycle()
                    LaunchedEffect(pendingVocabularyLevelFilter) {
                        val level = pendingVocabularyLevelFilter
                        if (level != null) {
                            model.onLevelFilterChange(level)
                            pendingVocabularyLevelFilter = null
                        }
                    }
                    LaunchedEffect(vocabState.expired) { if (vocabState.expired) actions.reload() }
                    DisposableEffect(backStackEntry, model) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) model.refresh()
                        }
                        backStackEntry.lifecycle.addObserver(observer)
                        onDispose { backStackEntry.lifecycle.removeObserver(observer) }
                    }
                    VocabularyScreen(
                        state = vocabState,
                        onQueryChange = model::onQueryChange,
                        onFilterChange = model::onFilterChange,
                        onSortChange = model::onSortChange,
                        onClearFilters = model::clearFilters,
                        onRefresh = model::refresh,
                        onOpenWord = { controller.navigate(dictionaryDetailRoute(it)) { launchSingleTop = true } },
                        onOpenDictionary = { controller.navigate(DICTIONARY_SEARCH_ROUTE) { launchSingleTop = true } },
                        levelFilter = vocabState.levelFilter,
                        onClearLevelFilter = { model.onLevelFilterChange(null) }
                    )
                }
            }
        }
    }
    StreakIncrementOverlay(
        event = pendingStreakEvent,
        onDismiss = { pendingStreakEvent = null },
    )
    }
    }
}
