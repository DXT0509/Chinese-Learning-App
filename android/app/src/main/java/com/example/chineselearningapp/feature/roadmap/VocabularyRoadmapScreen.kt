package com.example.chineselearningapp.feature.roadmap

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chineselearningapp.R
import com.example.chineselearningapp.core.designsystem.MascotView
import com.example.chineselearningapp.core.designsystem.TextSecondary
import com.example.chineselearningapp.domain.model.*
import com.example.chineselearningapp.domain.repository.LevelRepository
import com.example.chineselearningapp.domain.repository.StreakRepository
import com.example.chineselearningapp.domain.review.ReviewNodePlacement
import com.example.chineselearningapp.domain.review.ReviewPlan
import com.example.chineselearningapp.domain.review.ReviewPlanningNode
import com.example.chineselearningapp.domain.review.ReviewSessionCoordinator
import com.example.chineselearningapp.domain.review.ReviewSessionPlanner
import com.example.chineselearningapp.domain.review.ReviewSessionResult
import com.example.chineselearningapp.domain.review.ReviewWordMetadata
import com.example.chineselearningapp.domain.review.SrsRecorder
import com.example.chineselearningapp.domain.vocabulary.LearnedWord as DomainLearnedWord
import com.example.chineselearningapp.feature.roadmap.data.DataStoreReviewPlanStore
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private sealed interface RoadmapListItem {
    val key: String
    val unitIndex: Int

    data class UnitHeader(
        override val key: String,
        override val unitIndex: Int,
        val unit: RoadmapUnit
    ) : RoadmapListItem

    data class PathNode(
        override val key: String,
        override val unitIndex: Int,
        val node: RoadmapNode,
        val nodeIndex: Int
    ) : RoadmapListItem
}

private data class ActiveGroupReviewSession(
    val node: RoadmapNode,
    val plan: ReviewPlan,
    val wordsById: Map<String, ReviewWordMetadata>,
    val distractorPool: List<Word>,
    val isReplay: Boolean,
    val startedAtMillis: Long,
    val result: ReviewSessionResult? = null,
    val elapsedSeconds: Int = 0
)

@Composable
fun VocabularyRoadmapScreen(
    state: RoadmapState,
    model: RoadmapViewModel,
    @Suppress("UNUSED_PARAMETER") showBack: Boolean = false,
    @Suppress("UNUSED_PARAMETER") back: () -> Unit = {},
    learnedWords: List<DomainLearnedWord> = emptyList(),
    streakRepository: StreakRepository? = null,
    levelRepository: LevelRepository? = null,
    onOpenWordDetail: (String) -> Unit = {},
    onReviewSessionOpenChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val planner = remember { ReviewSessionPlanner() }
    val planStore = remember(context) { DataStoreReviewPlanStore(context.applicationContext) }
    val srsRecorder = remember(learnedWords) {
        val levelById = learnedWords.associate { it.wordId to it.level }
        SrsRecorder { wordId, passed ->
            val current = levelById[wordId] ?: 0
            if (passed) (current + 1).coerceAtMost(5) else (current - 1).coerceAtLeast(0)
        }
    }
    val coordinator = remember(planner, planStore, srsRecorder, streakRepository, levelRepository) {
        ReviewSessionCoordinator(
            planner = planner,
            planStore = planStore,
            srsRecorder = srsRecorder,
            streakRepository = streakRepository,
            levelRepository = levelRepository
        )
    }

    var completedReviewNodeIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activeReview by remember { mutableStateOf<ActiveGroupReviewSession?>(null) }

    LaunchedEffect(activeReview != null || state.lesson != null) {
        onReviewSessionOpenChange(activeReview != null || state.lesson != null)
    }

    val placements = remember(state.nodes, completedReviewNodeIds) {
        planner.buildRoadmapWithReviewNodes(state.nodes, completedReviewNodeIds)
    }
    val displayNodes = remember(placements) { placements.map { it.node } }

    LaunchedEffect(state.nodes) {
        val reviewIds = state.nodes
            .filter { it.type == "REVIEW" && it.isPassed }
            .map { it.id }
            .toSet()
        val storedCompleted = placements
            .filter { it.node.type == "REVIEW" && planStore.isNodeCompleted(it.node.id) }
            .map { it.node.id }
            .toSet()
        completedReviewNodeIds = reviewIds + storedCompleted
    }

    // Build metadata & cached tooltip summaries (n, k, m) so counts stay stable while tooltip is open
    val reviewMetadataPool = remember(learnedWords, displayNodes) {
        buildReviewMetadataPool(learnedWords, displayNodes)
    }
    val distractorPool = remember(reviewMetadataPool) {
        reviewMetadataPool.map {
            Word(
                hanzi = it.simplified,
                pinyin = it.pinyin,
                reading = null,
                meaning = it.meaning,
                partOfSpeech = null,
                notes = null,
                audioId = "audio_${it.simplified}",
                audio = "audio_${it.simplified}"
            )
        }
    }
    val cachedSummaries = remember { mutableMapOf<String, ReviewNodeTooltipSummary>() }
    fun getOrComputeReviewSummary(placement: ReviewNodePlacement): ReviewNodeTooltipSummary {
        return cachedSummaries.getOrPut(placement.node.id) {
            val planningNode = buildPlanningNode(placement, reviewMetadataPool)
            val previewPlan = planner.planSession(
                node = planningNode,
                candidates = reviewMetadataPool,
                distractorPool = distractorPool
            )
            if (previewPlan != null) {
                val n = previewPlan.words.size
                val k = previewPlan.words.count { it.isNew }
                ReviewNodeTooltipSummary(totalWords = n, newWords = k, oldWords = n - k)
            } else {
                ReviewNodeTooltipSummary(totalWords = 0, newWords = 0, oldWords = 0)
            }
        }
    }

    fun launchGroupReview(placement: ReviewNodePlacement) {
        scope.launch {
            val node = placement.node
            val planningNode = buildPlanningNode(placement, reviewMetadataPool)
            val plan = coordinator.startOrResume(
                node = planningNode,
                candidates = reviewMetadataPool,
                distractorPool = distractorPool
            ) ?: return@launch
            val n = plan.words.size
            val k = plan.words.count { it.isNew }
            cachedSummaries[node.id] = ReviewNodeTooltipSummary(totalWords = n, newWords = k, oldWords = n - k)
            val isReplay = node.isPassed || planStore.isNodeCompleted(node.id)
            activeReview = ActiveGroupReviewSession(
                node = node,
                plan = plan,
                wordsById = reviewMetadataPool.associateBy { it.wordId },
                distractorPool = distractorPool,
                isReplay = isReplay,
                startedAtMillis = System.currentTimeMillis()
            )
        }
    }

    val currentReviewSession = activeReview
    if (currentReviewSession != null) {
        val result = currentReviewSession.result
        if (result == null) {
            ReviewPlanFlow(
                plan = currentReviewSession.plan,
                wordsById = currentReviewSession.wordsById,
                isReplay = currentReviewSession.isReplay,
                coordinator = coordinator,
                distractorPool = currentReviewSession.distractorPool,
                recognizer = model.handwritingRecognizer,
                onBack = { activeReview = null },
                onFinish = { sessionResult ->
                    val elapsed = ((System.currentTimeMillis() - currentReviewSession.startedAtMillis) / 1000L)
                        .toInt()
                        .coerceAtLeast(1)
                    if (sessionResult != null) {
                        activeReview = currentReviewSession.copy(
                            result = sessionResult,
                            elapsedSeconds = elapsed
                        )
                    } else {
                        activeReview = null
                    }
                }
            )
        } else {
            ReviewSummaryScreen(
                result = result,
                wordsById = currentReviewSession.wordsById,
                elapsedSeconds = currentReviewSession.elapsedSeconds,
                onWordClick = onOpenWordDetail,
                onContinue = {
                    val finishedNodeId = currentReviewSession.node.id
                    completedReviewNodeIds = completedReviewNodeIds + finishedNodeId
                    activeReview = null
                    if (state.lesson?.type == "REVIEW") {
                        if (state.ready && state.completion == null) {
                            model.complete()
                        }
                        model.continuePath()
                    } else {
                        model.jump(state.current)
                    }
                }
            )
        }
        return
    }

    if (state.lesson != null) {
        RoadmapLessonFlow(state, model)
        return
    }

    val list = rememberLazyListState(model.scrollIndex, model.scrollOffset)
    var locked by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val lockedText = stringResource(R.string.roadmap_locked_hint)
    val density = LocalDensity.current

    val effectiveCurrentPosition = remember(displayNodes, state.current) {
        val availableReview = displayNodes.firstOrNull {
            it.type == "REVIEW" && !it.isPassed && it.canOpen
        }
        if (availableReview != null && (state.current == null || availableReview.position <= state.current)) {
            availableReview.position
        } else {
            state.current
        }
    }

    val units = remember(displayNodes, effectiveCurrentPosition, state.selected) {
        buildRoadmapUnits(displayNodes, effectiveCurrentPosition, state.selected)
    }
    val listItems = remember(units) {
        buildList {
            var globalNodeIndex = 0
            units.forEachIndexed { unitIdx, unit ->
                if (unitIdx > 0) {
                    add(
                        RoadmapListItem.UnitHeader(
                            key = "unit_${unitIdx}_${unit.sectionId}",
                            unitIndex = unitIdx,
                            unit = unit
                        )
                    )
                }
                unit.nodes.forEach { node ->
                    add(
                        RoadmapListItem.PathNode(
                            key = node.versionId,
                            unitIndex = unitIdx,
                            node = node,
                            nodeIndex = globalNodeIndex++
                        )
                    )
                }
            }
        }
    }
    val hasEarlier = (state.nodes.firstOrNull()?.position ?: 0) > 0

    val activeUnitIndex by remember(listItems, hasEarlier, list) {
        derivedStateOf {
            if (listItems.isEmpty()) {
                0
            } else {
                val offset = if (hasEarlier) 1 else 0
                val idx = (list.firstVisibleItemIndex - offset).coerceIn(0, listItems.lastIndex)
                listItems[idx].unitIndex
            }
        }
    }
    val activeUnit = units.getOrNull(activeUnitIndex)

    LaunchedEffect(locked) {
        if (locked) {
            snackbar.showSnackbar(lockedText)
            locked = false
        }
    }
    LaunchedEffect(state.scrollTarget, listItems, hasEarlier) {
        val target = state.scrollTarget ?: return@LaunchedEffect
        val itemIdx = listItems.indexOfFirst {
            it is RoadmapListItem.PathNode && it.node.position == target
        }
        if (itemIdx >= 0) {
            val lazyIdx = itemIdx + (if (hasEarlier) 1 else 0)
            val viewportHeight = snapshotFlow { list.layoutInfo.viewportSize.height }
                .first { it > 0 }
            val targetNode = (listItems[itemIdx] as RoadmapListItem.PathNode).node
            val isWordCurrent = targetNode.position == state.current && targetNode.type != "REVIEW"
            val itemHeightPx = with(density) { (if (isWordCurrent) 232.dp else 150.dp).roundToPx() }
            val centerOffset = -(viewportHeight / 2 - itemHeightPx / 2).coerceAtLeast(0)
            list.animateScrollToItem(index = lazyIdx, scrollOffset = centerOffset)
            model.scrolled(target)
        }
    }
    LaunchedEffect(list) {
        snapshotFlow { list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collect { (index, offset) ->
                model.saveScroll(index, offset)
            }
    }
    LaunchedEffect(list, state.next, state.busy, listItems.size) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { index ->
                if (!state.busy && state.next != null && listItems.isNotEmpty() && index >= listItems.size - 4) {
                    model.more()
                }
            }
    }

    Box(Modifier.fillMaxSize()) {
        // Floating sparkles and background gradient
        FloatingSparklesBackground(Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize()) {
            // Sticky UnitBanner pinned at the top of the screen
            if (activeUnit != null) {
                UnitBanner(unit = activeUnit)
            }

            // Catalog switcher chips (if multiple roadmaps exist)
            if (state.catalog.size > 1 || state.catalogNext != null) {
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    state.catalog.forEach { roadmap ->
                        FilterChip(
                            selected = roadmap == state.selected,
                            onClick = { model.select(roadmap) },
                            enabled = !state.busy,
                            label = { Text(roadmap.title) }
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    if (state.catalogNext != null) {
                        TextButton(onClick = model::moreCatalog, enabled = !state.busy) {
                            Text(stringResource(R.string.roadmap_more))
                        }
                    }
                }
            }

            RoadmapError(state.error, model::retry)
            if (state.loading || state.opening) LinearProgressIndicator(Modifier.fillMaxWidth())

            if (!state.loading && state.catalog.isEmpty() && state.error == null) {
                RoadmapEmpty()
            } else {
                val mascotPosition = remember(effectiveCurrentPosition, displayNodes) {
                    if (displayNodes.any { it.position == effectiveCurrentPosition }) {
                        effectiveCurrentPosition
                    } else {
                        displayNodes.firstOrNull()?.position
                    }
                }
                LazyColumn(
                    state = list,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    if (hasEarlier) {
                        item(key = "earlier") {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                TextButton(
                                    onClick = {
                                        model.jump((state.nodes.first().position - 45).coerceAtLeast(0))
                                    },
                                    enabled = !state.busy
                                ) {
                                    Text(stringResource(R.string.roadmap_earlier))
                                }
                            }
                        }
                    }
                    items(listItems, key = { it.key }) { item ->
                        when (item) {
                            is RoadmapListItem.UnitHeader -> {
                                UnitDivider(unit = item.unit)
                            }
                            is RoadmapListItem.PathNode -> {
                                val prev = displayNodes.getOrNull(item.nodeIndex - 1)
                                val next = displayNodes.getOrNull(item.nodeIndex + 1)
                                val placement = placements.getOrNull(item.nodeIndex)
                                val reviewSummary = if (item.node.type == "REVIEW" && placement != null && item.node.canOpen) {
                                    getOrComputeReviewSummary(placement)
                                } else null
                                RoadmapPathNode(
                                    node = item.node,
                                    index = item.nodeIndex,
                                    previousNode = prev,
                                    nextNode = next,
                                    current = item.node.position == effectiveCurrentPosition,
                                    currentPosition = effectiveCurrentPosition,
                                    enabled = !state.busy,
                                    showMascot = item.node.position == mascotPosition,
                                    reviewSummary = reviewSummary
                                ) {
                                    if (!item.node.canOpen) {
                                        locked = true
                                    } else if (item.node.type == "REVIEW" && placement != null) {
                                        launchGroupReview(placement)
                                    } else {
                                        model.open(item.node)
                                    }
                                }
                            }
                        }
                    }
                    item(key = "more") {
                        if (state.next != null) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                TextButton(onClick = model::more, enabled = !state.busy) {
                                    Text(stringResource(R.string.roadmap_more))
                                }
                            }
                        }
                        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
fun RoadmapEmpty() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        MascotView(size = 88.dp)
        Text(
            text = stringResource(R.string.roadmap_empty),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = stringResource(R.string.roadmap_empty_detail),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}

@Composable
internal fun RoadmapError(error: Int?, retry: () -> Unit) {
    if (error != null) Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(error),
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.error
        )
        TextButton(onClick = retry) {
            Text(stringResource(R.string.retry))
        }
    }
}

private fun buildReviewMetadataPool(
    learnedWords: List<DomainLearnedWord>,
    nodes: List<RoadmapNode>
): List<ReviewWordMetadata> {
    if (learnedWords.isNotEmpty()) {
        return learnedWords.map { lw ->
            ReviewWordMetadata(
                learnedWord = lw,
                hasAudio = true
            )
        }
    }
    return nodes
        .filter { it.type != "REVIEW" && it.isPassed }
        .map { node ->
            ReviewWordMetadata(
                learnedWord = DomainLearnedWord(
                    word = VocabularyEntry(
                        id = node.id,
                        simplified = node.title,
                        pinyin = node.pinyin.orEmpty(),
                        vietnameseMeaning = node.shortMeaning.orEmpty()
                    ),
                    level = 1,
                    isDue = true,
                    sources = setOf(com.example.chineselearningapp.domain.vocabulary.LearnedWordSource.ROADMAP),
                    learnedAt = 0L
                ),
                section = node.section,
                lessonId = node.id,
                hasAudio = true
            )
        }
}

private fun buildPlanningNode(
    placement: ReviewNodePlacement,
    candidates: List<ReviewWordMetadata>
): ReviewPlanningNode {
    val covered = placement.coveredLessonIds.toSet()
    val byLesson = candidates.filter { it.lessonId != null && it.lessonId in covered }.map { it.wordId }
    val newWordIds = if (byLesson.isNotEmpty()) {
        byLesson
    } else {
        candidates.takeLast(com.example.chineselearningapp.domain.review.ReviewNodeConfig.lessonsPerReview).map { it.wordId }
    }
    return ReviewPlanningNode(
        nodeId = placement.node.id,
        section = placement.node.section,
        newWordIds = newWordIds
    )
}
