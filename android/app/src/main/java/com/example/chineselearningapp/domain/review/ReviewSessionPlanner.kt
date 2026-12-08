package com.example.chineselearningapp.domain.review

import com.example.chineselearningapp.domain.model.DefaultExerciseSelector
import com.example.chineselearningapp.domain.model.ExerciseSelector
import com.example.chineselearningapp.domain.model.LearnerContext
import com.example.chineselearningapp.domain.model.Lesson
import com.example.chineselearningapp.domain.model.RoadmapNode
import com.example.chineselearningapp.domain.model.Word
import com.example.chineselearningapp.domain.vocabulary.LearnedWordSource
import kotlin.random.Random

/**
 * Plans group review nodes on the roadmap, selects words for a review session,
 * assigns level-appropriate eligible exercises, and orders steps from easy to hard.
 */
class ReviewSessionPlanner(
    private val exerciseSelector: ExerciseSelector = DefaultExerciseSelector()
) {

    // ---------------------------------------------------------------------------------------------
    // 1. Roadmap Review Node Placement
    // ---------------------------------------------------------------------------------------------

    fun buildRoadmapWithReviewNodes(
        nodes: List<RoadmapNode>,
        completedReviewNodeIds: Set<String> = emptySet(),
        lessonsPerReview: Int = ReviewNodeConfig.lessonsPerReview
    ): List<ReviewNodePlacement> {
        if (nodes.isEmpty()) return emptyList()
        require(lessonsPerReview > 0) { "lessonsPerReview must be > 0" }

        val result = mutableListOf<ReviewNodePlacement>()
        var nextPosition = 0
        var reviewCounterInSection = 0
        var currentSection: String? = null
        val pendingLessons = mutableListOf<RoadmapNode>()

        fun emitEndOfSectionReviewIfNeeded(section: String) {
            if (pendingLessons.isEmpty()) return
            reviewCounterInSection++
            val reviewNode = createReviewNode(
                section = section,
                indexInSection = reviewCounterInSection,
                position = nextPosition++,
                precedingLessons = pendingLessons,
                completedReviewNodeIds = completedReviewNodeIds
            )
            result.add(
                ReviewNodePlacement(
                    node = reviewNode,
                    coveredLessonIds = pendingLessons.map { it.id }
                )
            )
            pendingLessons.clear()
        }

        for (index in nodes.indices) {
            val node = nodes[index]
            if (currentSection != null && node.section != currentSection) {
                emitEndOfSectionReviewIfNeeded(currentSection)
                reviewCounterInSection = 0
            }
            currentSection = node.section

            if (node.type == REVIEW_NODE_TYPE) {
                if (pendingLessons.isEmpty()) {
                    // Prevent empty or consecutive duplicate review nodes
                    continue
                }
                reviewCounterInSection++
                val unlocked = pendingLessons.all { it.isPassed }
                val completed = node.isPassed || node.id in completedReviewNodeIds
                val updatedNode = node.copy(
                    position = nextPosition++,
                    available = unlocked,
                    status = when {
                        completed -> "COMPLETED"
                        unlocked -> "AVAILABLE"
                        else -> "LOCKED"
                    }
                )
                result.add(
                    ReviewNodePlacement(
                        node = updatedNode,
                        coveredLessonIds = pendingLessons.map { it.id }
                    )
                )
                pendingLessons.clear()
            } else {
                result.add(
                    ReviewNodePlacement(
                        node = node.copy(position = nextPosition++)
                    )
                )
                pendingLessons.add(node)

                if (pendingLessons.size >= lessonsPerReview) {
                    val nextNode = nodes.getOrNull(index + 1)
                    val nextIsExistingReviewInSameSection =
                        nextNode != null && nextNode.section == node.section && nextNode.type == REVIEW_NODE_TYPE
                    if (!nextIsExistingReviewInSameSection) {
                        reviewCounterInSection++
                        val reviewNode = createReviewNode(
                            section = node.section,
                            indexInSection = reviewCounterInSection,
                            position = nextPosition++,
                            precedingLessons = pendingLessons,
                            completedReviewNodeIds = completedReviewNodeIds
                        )
                        result.add(
                            ReviewNodePlacement(
                                node = reviewNode,
                                coveredLessonIds = pendingLessons.map { it.id }
                            )
                        )
                        pendingLessons.clear()
                    }
                }
            }
        }

        if (currentSection != null) {
            emitEndOfSectionReviewIfNeeded(currentSection)
        }

        return result
    }

    private fun createReviewNode(
        section: String,
        indexInSection: Int,
        position: Int,
        precedingLessons: List<RoadmapNode>,
        completedReviewNodeIds: Set<String>
    ): RoadmapNode {
        val nodeId = "review_${section}_$indexInSection"
        val unlocked = precedingLessons.isNotEmpty() && precedingLessons.all { it.isPassed }
        val completed = nodeId in completedReviewNodeIds
        return RoadmapNode(
            id = nodeId,
            versionId = nodeId,
            position = position,
            type = REVIEW_NODE_TYPE,
            title = "Ôn tập nhóm",
            section = section,
            status = when {
                completed -> "COMPLETED"
                unlocked -> "AVAILABLE"
                else -> "LOCKED"
            },
            available = unlocked
        )
    }

    // ---------------------------------------------------------------------------------------------
    // 2. Word Selection
    // ---------------------------------------------------------------------------------------------

    fun planWords(
        node: ReviewPlanningNode,
        candidates: List<ReviewWordMetadata>,
        lastReviewSessionWordIds: Set<String> = emptySet(),
        sessionSize: Int = ReviewNodeConfig.sessionSize,
        minSessionSize: Int = ReviewNodeConfig.minSessionSize
    ): List<ReviewWord> {
        val uniqueCandidates = candidates.distinctBy { it.wordId }
        val byId = uniqueCandidates.associateBy { it.wordId }

        // 2a. Mandatory new words for this node
        val newWordMeta = node.newWordIds
            .distinct()
            .mapNotNull { byId[it] }

        val selected = mutableListOf<ReviewWord>()
        val selectedIds = mutableSetOf<String>()
        val sectionCounts = mutableMapOf<String, Int>()

        for (meta in newWordMeta) {
            selected.add(
                ReviewWord(
                    word = meta.learnedWord,
                    isNew = true,
                    levelBefore = meta.level
                )
            )
            selectedIds.add(meta.wordId)
            meta.section?.let { sec ->
                sectionCounts[sec] = (sectionCounts[sec] ?: 0) + 1
            }
        }

        var remaining = (sessionSize - selected.size).coerceAtLeast(0)

        // 2b. Old roadmap words (isDue desc -> level asc -> lastReviewedAt asc), spread across sections,
        // avoiding lastReviewSessionWordIds when possible
        if (remaining > 0) {
            val oldRoadmapPool = uniqueCandidates.filter { meta ->
                meta.wordId !in selectedIds &&
                    LearnedWordSource.ROADMAP in meta.learnedWord.sources
            }
            val preferredOld = oldRoadmapPool.filter { it.wordId !in lastReviewSessionWordIds }
            val fallbackOld = oldRoadmapPool.filter { it.wordId in lastReviewSessionWordIds }

            val pickedOld = selectSpreadWords(
                pool = preferredOld,
                limit = remaining,
                sectionCounts = sectionCounts
            ).toMutableList()

            if (pickedOld.size < remaining && fallbackOld.isNotEmpty()) {
                pickedOld += selectSpreadWords(
                    pool = fallbackOld,
                    limit = remaining - pickedOld.size,
                    sectionCounts = sectionCounts
                )
            }

            for (meta in pickedOld) {
                selected.add(
                    ReviewWord(
                        word = meta.learnedWord,
                        isNew = false,
                        levelBefore = meta.level
                    )
                )
                selectedIds.add(meta.wordId)
            }
            remaining = (sessionSize - selected.size).coerceAtLeast(0)
        }

        // 2c. Supplement with saved words (lowest mastery first) if roadmap words are insufficient
        if (remaining > 0) {
            val savedPool = uniqueCandidates.filter { meta ->
                meta.wordId !in selectedIds &&
                    LearnedWordSource.SAVED in meta.learnedWord.sources
            }
            val savedComparator = compareBy<ReviewWordMetadata> { it.level }
                .thenByDescending { it.isDue }
                .thenBy { it.lastReviewedAt ?: Long.MIN_VALUE }

            val preferredSaved = savedPool
                .filter { it.wordId !in lastReviewSessionWordIds }
                .sortedWith(savedComparator)
            val fallbackSaved = savedPool
                .filter { it.wordId in lastReviewSessionWordIds }
                .sortedWith(savedComparator)

            val pickedSaved = (preferredSaved + fallbackSaved).take(remaining)
            for (meta in pickedSaved) {
                selected.add(
                    ReviewWord(
                        word = meta.learnedWord,
                        isNew = false,
                        levelBefore = meta.level
                    )
                )
                selectedIds.add(meta.wordId)
            }
        }

        return if (selected.size < minSessionSize) emptyList() else selected
    }

    private fun selectSpreadWords(
        pool: List<ReviewWordMetadata>,
        limit: Int,
        sectionCounts: MutableMap<String, Int>
    ): List<ReviewWordMetadata> {
        if (pool.isEmpty() || limit <= 0) return emptyList()

        val remaining = pool.toMutableList()
        val picked = mutableListOf<ReviewWordMetadata>()

        // Precompute age rank (0.0 = newest, 100.0 = oldest / never reviewed)
        val sortedByAge = remaining.sortedBy { it.lastReviewedAt ?: Long.MIN_VALUE }
        val total = sortedByAge.size.coerceAtLeast(1)
        val ageScoreById = sortedByAge.mapIndexed { index, meta ->
            val score = ((total - index).toDouble() / total.toDouble()) * 100.0
            meta.wordId to score
        }.toMap()

        while (picked.size < limit && remaining.isNotEmpty()) {
            val best = remaining.maxWithOrNull(
                compareBy<ReviewWordMetadata> { meta ->
                    val dueScore = if (meta.isDue) 10_000.0 else 0.0
                    val levelScore = (5 - meta.level.coerceIn(0, 5)) * 1_000.0
                    val ageScore = ageScoreById[meta.wordId] ?: 0.0
                    val sectionCount = meta.section?.let { sectionCounts[it] ?: 0 } ?: 0
                    val sectionPenalty = sectionCount * 1_500.0
                    dueScore + levelScore + ageScore - sectionPenalty
                }.thenByDescending { it.isDue }
                    .thenBy { -(it.level) }
            ) ?: break

            remaining.remove(best)
            picked.add(best)
            best.section?.let { sec ->
                sectionCounts[sec] = (sectionCounts[sec] ?: 0) + 1
            }
        }

        return picked
    }

    // ---------------------------------------------------------------------------------------------
    // 3 & 4. Full Session Planning (Exercise Assignment, Constraints, Ordering)
    // ---------------------------------------------------------------------------------------------

    fun planSession(
        node: ReviewPlanningNode,
        candidates: List<ReviewWordMetadata>,
        allLearnedWords: Set<String> = candidates.flatMap { listOf(it.wordId, it.simplified) }.toSet(),
        hasMicPermission: Boolean = true,
        lastReviewSessionWordIds: Set<String> = emptySet(),
        lastExerciseTypes: Map<String, ExerciseType> = emptyMap(),
        distractorPool: List<Word> = emptyList(),
        random: Random = Random.Default
    ): ReviewPlan? {
        val plannedWords = planWords(
            node = node,
            candidates = candidates,
            lastReviewSessionWordIds = lastReviewSessionWordIds
        )
        if (plannedWords.isEmpty()) return null

        val metaById = candidates.associateBy { it.wordId }
        val allCatalogWords = buildCatalogWords(candidates, distractorPool)
        val learnerContext = buildLearnerContext(candidates, allCatalogWords)

        val steps = mutableListOf<ReviewStep>()
        val usedTypesPerWord = mutableMapOf<String, MutableSet<ExerciseType>>()

        // 3a. MatchPairs rounds (1 or 2 rounds, 4 words each or 5 if session >= 10 words)
        val matchPairRounds = buildMatchPairsRounds(
            plannedWords = plannedWords,
            metaById = metaById,
            random = random
        )
        val wordsInMatchPairs = mutableSetOf<String>()
        for (round in matchPairRounds) {
            steps.add(round)
            round.wordIds.forEach { id ->
                wordsInMatchPairs.add(id)
                usedTypesPerWord.getOrPut(id) { mutableSetOf() }.add(ExerciseType.MATCH_PAIRS)
            }
        }

        // 3b. Primary exercise for each word NOT in MatchPairs
        val nonMatchPairWords = plannedWords.filter { it.word.wordId !in wordsInMatchPairs }
        for (rw in nonMatchPairWords) {
            val meta = metaById[rw.word.wordId] ?: continue
            val lastType = lastExerciseTypes[meta.wordId] ?: meta.lastExerciseType
            val chosenType = selectExerciseTypeForWord(
                meta = meta,
                allLearnedWords = allLearnedWords,
                hasMicPermission = hasMicPermission,
                excludedTypes = listOfNotNull(lastType).toSet(),
                random = random
            )
            val step = buildStepForWord(
                type = chosenType,
                meta = meta,
                allLearnedWords = allLearnedWords,
                learnerContext = learnerContext,
                allCatalogWords = allCatalogWords,
                random = random
            )
            steps.add(step)
            usedTypesPerWord.getOrPut(meta.wordId) { mutableSetOf() }.add(chosenType)
        }

        // 4a. Pad to at least minSteps (10) if needed, preferring non-MatchPairs words first
        val reinforcementOrder = (nonMatchPairWords + plannedWords.filter { it.word.wordId in wordsInMatchPairs })
            .distinctBy { it.word.wordId }

        var safety = 0
        while (steps.size < ReviewNodeConfig.minSteps && safety < 50) {
            safety++
            var addedInPass = false
            for (rw in reinforcementOrder) {
                if (steps.size >= ReviewNodeConfig.minSteps) break
                val meta = metaById[rw.word.wordId] ?: continue
                val alreadyUsed = usedTypesPerWord[meta.wordId].orEmpty()
                val nextType = selectReinforcementTypeForWord(
                    meta = meta,
                    allLearnedWords = allLearnedWords,
                    hasMicPermission = hasMicPermission,
                    alreadyUsedTypes = alreadyUsed,
                    random = random
                ) ?: continue

                steps.add(
                    buildStepForWord(
                        type = nextType,
                        meta = meta,
                        allLearnedWords = allLearnedWords,
                        learnerContext = learnerContext,
                        allCatalogWords = allCatalogWords,
                        random = random
                    )
                )
                usedTypesPerWord.getOrPut(meta.wordId) { mutableSetOf() }.add(nextType)
                addedInPass = true
            }
            if (!addedInPass) break
        }

        // Cap at maxSteps (14)
        val boundedSteps = if (steps.size > ReviewNodeConfig.maxSteps) {
            steps.take(ReviewNodeConfig.maxSteps)
        } else {
            steps
        }

        // 4b. Order Easy -> Hard, interleave skills, no 3 consecutive same ExerciseType
        val orderedSteps = orderStepsEasyToHard(boundedSteps)

        return ReviewPlan(
            nodeId = node.nodeId,
            words = plannedWords,
            steps = orderedSteps
        )
    }

    // ---------------------------------------------------------------------------------------------
    // 4c. Retry Round
    // ---------------------------------------------------------------------------------------------

    fun buildRetrySteps(
        failedWordIds: List<String>,
        wordsById: Map<String, ReviewWordMetadata>,
        distractorPool: List<Word> = emptyList(),
        random: Random = Random.Default
    ): List<ReviewStep> {
        val uniqueFailed = failedWordIds
            .distinct()
            .take(ReviewNodeConfig.maxRetryWords)

        if (uniqueFailed.isEmpty()) return emptyList()

        val allCandidates = wordsById.values.toList()
        val allCatalogWords = buildCatalogWords(allCandidates, distractorPool)
        val learnerContext = buildLearnerContext(allCandidates, allCatalogWords)

        return uniqueFailed.mapIndexedNotNull { index, wordId ->
            val meta = wordsById[wordId] ?: return@mapIndexedNotNull null
            val useListening = meta.hasAudio && (index % 2 == 0 || meta.meaning.isBlank())
            val type = if (useListening) ExerciseType.LISTENING_CHOICE else ExerciseType.MEANING_CHOICE
            buildStepForWord(
                type = type,
                meta = meta,
                allLearnedWords = emptySet(),
                learnerContext = learnerContext,
                allCatalogWords = allCatalogWords,
                random = random,
                isRetry = true
            )
        }
    }

    // ---------------------------------------------------------------------------------------------
    // MatchPairs Grouping
    // ---------------------------------------------------------------------------------------------

    private fun buildMatchPairsRounds(
        plannedWords: List<ReviewWord>,
        metaById: Map<String, ReviewWordMetadata>,
        random: Random
    ): List<ReviewStep> {
        val roundSize = if (plannedWords.size >= 10) 5 else 4
        if (plannedWords.size < roundSize) return emptyList()

        val maxRounds = if (plannedWords.size >= 10) 2 else 1
        val sortedByLowestLevel = plannedWords
            .sortedWith(compareBy<ReviewWord> { it.levelBefore }.thenBy { it.isNew })
            .mapNotNull { metaById[it.word.wordId] }
            .toMutableList()

        val rounds = mutableListOf<ReviewStep>()
        repeat(maxRounds) {
            if (sortedByLowestLevel.size < roundSize) return@repeat
            val picked = mutableListOf<ReviewWordMetadata>()
            val usedMeanings = mutableSetOf<String>()

            for (candidate in sortedByLowestLevel) {
                val normMeaning = candidate.meaning.trim().lowercase()
                if (normMeaning.isNotBlank() && normMeaning !in usedMeanings) {
                    picked.add(candidate)
                    usedMeanings.add(normMeaning)
                    if (picked.size == roundSize) break
                }
            }

            if (picked.size < roundSize) return@repeat
            sortedByLowestLevel.removeAll(picked.toSet())

            val maxLevelInRound = picked.maxOf { it.level }
            val allHaveAudio = picked.all { it.hasAudio }
            val mode = when {
                maxLevelInRound <= 1 -> MatchPairsMode.HANZI_MEANING
                allHaveAudio && random.nextBoolean() -> MatchPairsMode.AUDIO_HANZI
                else -> MatchPairsMode.HANZI_PINYIN
            }

            val items = picked.map { meta ->
                MatchPairItem(
                    wordId = meta.wordId,
                    hanzi = meta.simplified,
                    pinyin = meta.pinyin,
                    meaning = meta.meaning
                )
            }

            rounds.add(
                ReviewStep(
                    type = ExerciseType.MATCH_PAIRS,
                    wordIds = picked.map { it.wordId },
                    payload = ReviewStepPayload.MatchPairs(mode = mode, pairs = items)
                )
            )
        }

        return rounds
    }

    // ---------------------------------------------------------------------------------------------
    // Exercise Eligibility & Weighted Selection
    // ---------------------------------------------------------------------------------------------

    internal fun eligibleTypesForLevelGroup(
        meta: ReviewWordMetadata,
        allLearnedWords: Set<String>,
        hasMicPermission: Boolean
    ): List<Pair<ExerciseType, Int>> {
        val level = meta.level.coerceIn(0, 5)
        val weighted = when (level) {
            in 0..1 -> listOf(
                ExerciseType.LISTENING_CHOICE to 3,
                ExerciseType.MEANING_CHOICE to 4
            )
            in 2..3 -> listOf(
                ExerciseType.PINYIN_INPUT to 4,
                ExerciseType.TONE_CHOICE to 4
            )
            else -> listOf(
                ExerciseType.WRITING_MEMORY to 3,
                ExerciseType.PRONUNCIATION to 3,
                ExerciseType.FILL_BLANK to 3,
                ExerciseType.SENTENCE_ORDER to 3
            )
        }
        return weighted.filter { (type, _) ->
            isTypeEligible(type, meta, allLearnedWords, hasMicPermission)
        }
    }

    internal fun isTypeEligible(
        type: ExerciseType,
        meta: ReviewWordMetadata,
        allLearnedWords: Set<String>,
        hasMicPermission: Boolean
    ): Boolean = when (type) {
        ExerciseType.LISTENING_CHOICE -> meta.hasAudio
        ExerciseType.MEANING_CHOICE -> meta.meaning.isNotBlank() && meta.simplified.isNotBlank()
        ExerciseType.MATCH_PAIRS -> meta.meaning.isNotBlank() && meta.simplified.isNotBlank()
        ExerciseType.PINYIN_INPUT -> meta.pinyin.isNotBlank()
        ExerciseType.TONE_CHOICE -> meta.hasAudio &&
            PinyinToneInspector.extractSingleSyllableTone(meta.simplified, meta.pinyin) != null
        ExerciseType.WRITING_MEMORY -> meta.simplified.isNotBlank()
        ExerciseType.PRONUNCIATION -> meta.hasAudio && hasMicPermission && meta.simplified.isNotBlank()
        ExerciseType.FILL_BLANK, ExerciseType.SENTENCE_ORDER ->
            meta.examples.any { it.isEligibleFor(allLearnedWords) }
    }

    private fun selectExerciseTypeForWord(
        meta: ReviewWordMetadata,
        allLearnedWords: Set<String>,
        hasMicPermission: Boolean,
        excludedTypes: Set<ExerciseType>,
        random: Random
    ): ExerciseType {
        val primaryEligible = eligibleTypesForLevelGroup(meta, allLearnedWords, hasMicPermission)
        val filteredPrimary = primaryEligible.filter { it.first !in excludedTypes }
        val pool = when {
            filteredPrimary.isNotEmpty() -> filteredPrimary
            primaryEligible.isNotEmpty() -> primaryEligible
            else -> fallbackEligibleTypes(meta, allLearnedWords, hasMicPermission, excludedTypes)
        }
        return weightedPick(pool, random)
    }

    private fun selectReinforcementTypeForWord(
        meta: ReviewWordMetadata,
        allLearnedWords: Set<String>,
        hasMicPermission: Boolean,
        alreadyUsedTypes: Set<ExerciseType>,
        random: Random
    ): ExerciseType? {
        val primary = eligibleTypesForLevelGroup(meta, allLearnedWords, hasMicPermission)
            .filter { it.first !in alreadyUsedTypes }
        if (primary.isNotEmpty()) return weightedPick(primary, random)

        val fallback = fallbackEligibleTypes(meta, allLearnedWords, hasMicPermission, alreadyUsedTypes)
            .filter { it.first !in alreadyUsedTypes }
        return if (fallback.isNotEmpty()) weightedPick(fallback, random) else null
    }

    private fun fallbackEligibleTypes(
        meta: ReviewWordMetadata,
        allLearnedWords: Set<String>,
        hasMicPermission: Boolean,
        excludedTypes: Set<ExerciseType>
    ): List<Pair<ExerciseType, Int>> {
        val all = listOf(
            ExerciseType.MEANING_CHOICE to 4,
            ExerciseType.LISTENING_CHOICE to 3,
            ExerciseType.PINYIN_INPUT to 3,
            ExerciseType.TONE_CHOICE to 2,
            ExerciseType.WRITING_MEMORY to 2,
            ExerciseType.PRONUNCIATION to 2,
            ExerciseType.FILL_BLANK to 2,
            ExerciseType.SENTENCE_ORDER to 2
        ).filter { (type, _) -> isTypeEligible(type, meta, allLearnedWords, hasMicPermission) }

        val nonExcluded = all.filter { it.first !in excludedTypes }
        return when {
            nonExcluded.isNotEmpty() -> nonExcluded
            all.isNotEmpty() -> all
            else -> listOf(ExerciseType.MEANING_CHOICE to 1)
        }
    }

    private fun weightedPick(options: List<Pair<ExerciseType, Int>>, random: Random): ExerciseType {
        val totalWeight = options.sumOf { it.second.coerceAtLeast(1) }
        var target = random.nextInt(totalWeight)
        for ((type, weight) in options) {
            target -= weight.coerceAtLeast(1)
            if (target < 0) return type
        }
        return options.last().first
    }

    // ---------------------------------------------------------------------------------------------
    // Step Payload Builders (reusing ExerciseSelector for 4-option choices)
    // ---------------------------------------------------------------------------------------------

    private fun buildStepForWord(
        type: ExerciseType,
        meta: ReviewWordMetadata,
        allLearnedWords: Set<String>,
        learnerContext: LearnerContext,
        allCatalogWords: List<Word>,
        random: Random,
        isRetry: Boolean = false
    ): ReviewStep {
        val targetWord = meta.toDomainWord()
        val payload: ReviewStepPayload = when (type) {
            ExerciseType.LISTENING_CHOICE -> {
                val lesson = Lesson(
                    id = "review_${meta.wordId}",
                    targetWord = targetWord,
                    words = listOf(targetWord),
                    attemptIndex = random.nextInt(10_000)
                )
                val questions = exerciseSelector.selectListening(lesson, learnerContext)
                val options = questions.firstOrNull()?.options
                    ?: buildFourOptions(targetWord, allCatalogWords, random)
                ReviewStepPayload.ListeningChoice(
                    answerWordId = meta.wordId,
                    options = options
                )
            }

            ExerciseType.MEANING_CHOICE -> {
                val direction = if (random.nextBoolean()) {
                    MeaningChoiceDirection.HANZI_TO_MEANING
                } else {
                    MeaningChoiceDirection.MEANING_TO_HANZI
                }
                val options = buildFourOptions(targetWord, allCatalogWords, random)
                ReviewStepPayload.MeaningChoice(
                    answerWordId = meta.wordId,
                    direction = direction,
                    options = options
                )
            }

            ExerciseType.MATCH_PAIRS -> {
                ReviewStepPayload.MatchPairs(
                    mode = MatchPairsMode.HANZI_MEANING,
                    pairs = listOf(MatchPairItem(meta.wordId, meta.simplified, meta.pinyin, meta.meaning))
                )
            }

            ExerciseType.PINYIN_INPUT -> {
                ReviewStepPayload.PinyinInput(
                    wordId = meta.wordId,
                    expectedPinyin = meta.pinyin
                )
            }

            ExerciseType.TONE_CHOICE -> {
                val tone = PinyinToneInspector.extractSingleSyllableTone(meta.simplified, meta.pinyin) ?: 1
                ReviewStepPayload.ToneChoice(
                    wordId = meta.wordId,
                    syllable = meta.pinyin,
                    correctTone = tone
                )
            }

            ExerciseType.WRITING_MEMORY -> {
                ReviewStepPayload.WritingMemory(
                    wordId = meta.wordId,
                    targetHanzi = meta.simplified
                )
            }

            ExerciseType.PRONUNCIATION -> {
                ReviewStepPayload.Pronunciation(
                    wordId = meta.wordId,
                    targetHanzi = meta.simplified,
                    expectedPinyin = meta.pinyin
                )
            }

            ExerciseType.FILL_BLANK -> {
                val example = meta.examples.firstOrNull { it.isEligibleFor(allLearnedWords) }
                val sentence = example?.simplified ?: meta.simplified
                val blanked = sentence.replaceFirst(meta.simplified, "____")
                val distractors = allCatalogWords
                    .mapNotNull { it.hanzi }
                    .filter { it.isNotBlank() && it != meta.simplified }
                    .distinct()
                    .shuffled(random)
                    .take(3)
                val options = (distractors + meta.simplified).shuffled(random)
                ReviewStepPayload.FillBlank(
                    wordId = meta.wordId,
                    sentence = sentence,
                    blankedSentence = blanked,
                    pinyin = example?.pinyin ?: meta.pinyin,
                    vietnamese = example?.vietnamese ?: meta.meaning,
                    options = options
                )
            }

            ExerciseType.SENTENCE_ORDER -> {
                val example = meta.examples.firstOrNull { it.isEligibleFor(allLearnedWords) }
                val tokens = example?.constituentWords?.takeIf { it.isNotEmpty() }
                    ?: listOf(meta.simplified)
                val shuffled = if (tokens.size > 1) {
                    val s = tokens.shuffled(random)
                    if (s == tokens) tokens.reversed() else s
                } else {
                    tokens
                }
                ReviewStepPayload.SentenceOrder(
                    wordId = meta.wordId,
                    sentence = example?.simplified ?: meta.simplified,
                    pinyin = example?.pinyin ?: meta.pinyin,
                    vietnamese = example?.vietnamese ?: meta.meaning,
                    shuffledTokens = shuffled
                )
            }
        }

        return ReviewStep(
            type = type,
            wordIds = listOf(meta.wordId),
            payload = payload,
            isRetry = isRetry
        )
    }

    private fun buildFourOptions(
        answer: Word,
        catalogWords: List<Word>,
        random: Random
    ): List<Word> {
        val distractors = catalogWords
            .filter {
                !it.hanzi.isNullOrBlank() &&
                    it.hanzi != answer.hanzi &&
                    !it.meaning.isNullOrBlank() &&
                    it.meaning != answer.meaning
            }
            .distinctBy { it.hanzi }
            .shuffled(random)
            .take(3)
        return (distractors + answer).shuffled(random)
    }

    // ---------------------------------------------------------------------------------------------
    // 4b. Step Ordering: Easy -> Hard, Interleave Skills, No 3 Consecutive Same Type
    // ---------------------------------------------------------------------------------------------

    internal fun orderStepsEasyToHard(steps: List<ReviewStep>): List<ReviewStep> {
        if (steps.size <= 2) return steps

        val tier1 = steps.filter { difficultyTier(it.type) == 1 }.toMutableList()
        val tier2 = steps.filter { difficultyTier(it.type) == 2 }.toMutableList()
        val tier3 = steps.filter { difficultyTier(it.type) == 3 }.toMutableList()

        val ordered = mutableListOf<ReviewStep>()
        for (tier in listOf(tier1, tier2, tier3)) {
            while (tier.isNotEmpty()) {
                val last1 = ordered.lastOrNull()
                val last2 = ordered.getOrNull(ordered.lastIndex - 1)
                val forbiddenType = if (last1 != null && last2 != null && last1.type == last2.type) {
                    last1.type
                } else {
                    null
                }

                val candidate = tier.firstOrNull { step ->
                    step.type != forbiddenType &&
                        step.type != last1?.type &&
                        skillOf(step.type) != last1?.let { skillOf(it.type) }
                } ?: tier.firstOrNull { step ->
                    step.type != forbiddenType && step.type != last1?.type
                } ?: tier.firstOrNull { step ->
                    step.type != forbiddenType
                } ?: tier.first()

                tier.remove(candidate)
                ordered.add(candidate)
            }
        }

        return ordered
    }

    private fun difficultyTier(type: ExerciseType): Int = when (type) {
        ExerciseType.LISTENING_CHOICE,
        ExerciseType.MEANING_CHOICE,
        ExerciseType.MATCH_PAIRS -> 1

        ExerciseType.PINYIN_INPUT,
        ExerciseType.TONE_CHOICE -> 2

        ExerciseType.WRITING_MEMORY,
        ExerciseType.PRONUNCIATION,
        ExerciseType.FILL_BLANK,
        ExerciseType.SENTENCE_ORDER -> 3
    }

    private enum class Skill { VISUAL, LISTENING, WRITING, SPEAKING }

    private fun skillOf(type: ExerciseType): Skill = when (type) {
        ExerciseType.MEANING_CHOICE,
        ExerciseType.MATCH_PAIRS,
        ExerciseType.FILL_BLANK,
        ExerciseType.SENTENCE_ORDER -> Skill.VISUAL

        ExerciseType.LISTENING_CHOICE,
        ExerciseType.TONE_CHOICE -> Skill.LISTENING

        ExerciseType.PINYIN_INPUT,
        ExerciseType.WRITING_MEMORY -> Skill.WRITING

        ExerciseType.PRONUNCIATION -> Skill.SPEAKING
    }

    // ---------------------------------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------------------------------

    private fun ReviewExampleSentence.isEligibleFor(allLearnedWords: Set<String>): Boolean =
        constituentWords.isNotEmpty() && constituentWords.all { it in allLearnedWords }

    private fun ReviewWordMetadata.toDomainWord(): Word = Word(
        hanzi = simplified,
        pinyin = pinyin,
        reading = null,
        meaning = meaning,
        partOfSpeech = null,
        notes = null,
        audioId = if (hasAudio) "audio_$simplified" else null,
        audio = if (hasAudio) "audio_$simplified" else null
    )

    private fun buildCatalogWords(
        candidates: List<ReviewWordMetadata>,
        distractorPool: List<Word>
    ): List<Word> = (candidates.map { it.toDomainWord() } + distractorPool)
        .filter { !it.hanzi.isNullOrBlank() }
        .distinctBy { it.hanzi }

    private fun buildLearnerContext(
        candidates: List<ReviewWordMetadata>,
        catalogWords: List<Word>
    ): LearnerContext = LearnerContext(
        learnedRoadmapWords = candidates.map { meta ->
            com.example.chineselearningapp.domain.model.LearnedWord(
                word = meta.toDomainWord(),
                masteryLevel = meta.level,
                isDueForReview = meta.isDue,
                learnedAt = meta.learnedWord.learnedAt
            )
        },
        databaseWords = catalogWords
    )

    private companion object {
        const val REVIEW_NODE_TYPE = "REVIEW"
    }
}
