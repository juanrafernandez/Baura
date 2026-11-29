package com.jrlabs.baura.ui.screens.test

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.model.Brand
import com.jrlabs.baura.data.model.Note
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.data.model.Question
import com.jrlabs.baura.data.model.QuestionOption
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.data.model.enums.ProfileType
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.remote.BrandService
import com.jrlabs.baura.data.remote.NotesService
import com.jrlabs.baura.data.remote.ProfileService
import com.jrlabs.baura.data.remote.QuestionService
import com.jrlabs.baura.data.repository.PerfumeRepository
import com.jrlabs.baura.domain.recommendation.UnifiedRecommendationEngine
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Tab sections for test screen
 */
enum class TestTabSection(val displayName: String) {
    PERSONAL_PROFILES("Perfiles Personales"),
    GIFT_SEARCHES("Busquedas de Regalo")
}

/**
 * Test type (personal or gift)
 */
enum class TestType {
    PERSONAL,
    GIFT
}

/**
 * TestViewModel - Manages the olfactory test flow
 * Equivalent to TestOlfativoTabView.swift + UnifiedQuestionFlowViewModel.swift
 */
@HiltViewModel
class TestViewModel @Inject constructor(
    private val questionService: QuestionService,
    private val profileService: ProfileService,
    private val recommendationEngine: UnifiedRecommendationEngine,
    private val perfumeRepository: PerfumeRepository,
    private val notesService: NotesService,
    private val brandService: BrandService,
    private val metadataIndexManager: MetadataIndexManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(TestUiState())
    val uiState: StateFlow<TestUiState> = _uiState.asStateFlow()

    private var allQuestions: List<Question> = emptyList()
    private var currentQuestions: MutableList<Question> = mutableListOf()
    private var allNotes: List<Note> = emptyList()
    private var allBrands: List<Brand> = emptyList()
    private var allPerfumeMetadata: List<PerfumeMetadata> = emptyList()
    // Store answers as map of questionKey -> list of selected option IDs
    private var answerOptionIds: MutableMap<String, List<String>> = mutableMapOf()
    // Store full answer data for profile calculation: questionKey -> Pair(Question, QuestionOption)
    private var answerData: MutableMap<String, Pair<Question, QuestionOption>> = mutableMapOf()
    private var currentTestType: TestType = TestType.PERSONAL
    private var currentFlow: String? = null
    private var questionPrefix: String = ""

    init {
        loadProfiles()
    }

    private fun loadProfiles() {
        viewModelScope.launch {
            try {
                // Load personal profiles
                val personalProfiles = profileService.getProfiles()
                    .filter { it.profileType == "personal" }

                // Load gift profiles
                val giftProfiles = profileService.getProfiles()
                    .filter { it.profileType == "gift" }

                _uiState.update {
                    it.copy(
                        personalProfiles = personalProfiles,
                        giftProfiles = giftProfiles,
                        hasExistingProfile = personalProfiles.isNotEmpty()
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.message) }
            }
        }
    }

    fun selectTab(tab: TestTabSection) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun startTest(testType: TestType) {
        currentTestType = testType
        currentFlow = null
        AppLogger.info("TestViewModel", "Starting test: $testType")
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            // Force reload questions from Firebase to ensure we have the latest
            // TODO: Remove this once cache invalidation is working properly via _metadata.lastUpdatedAt
            questionService.forceReloadAllQuestions()

            // Load questions based on test type
            val flowType = when (testType) {
                TestType.PERSONAL -> "profile"
                TestType.GIFT -> "gift"
            }

            AppLogger.info("TestViewModel", "Loading questions for flowType: $flowType")
            allQuestions = questionService.getQuestions(language = "es", flowType = flowType)
            AppLogger.info("TestViewModel", "Loaded ${allQuestions.size} questions")

            // Debug: log ALL question IDs to understand the structure
            allQuestions.forEach { q ->
                AppLogger.debug("TestViewModel", "Question: id='${q.id}', type='${q.questionType}', order=${q.order}, text='${q.text.take(30)}...'")
            }

            // Pre-load data for autocomplete questions
            allNotes = notesService.getAllNotes()
            AppLogger.info("TestViewModel", "Loaded ${allNotes.size} notes for autocomplete")

            allBrands = brandService.fetchBrands()
            AppLogger.info("TestViewModel", "Loaded ${allBrands.size} brands for autocomplete")

            allPerfumeMetadata = metadataIndexManager.getAllMetadata()
            AppLogger.info("TestViewModel", "Loaded ${allPerfumeMetadata.size} perfumes for autocomplete")

            if (allQuestions.isNotEmpty()) {
                // Determine question prefix from first question ID (use 'id' field, not 'key')
                questionPrefix = when {
                    allQuestions.first().id.startsWith("profile_") -> "profile_"
                    allQuestions.first().id.startsWith("gift_") -> "gift_"
                    else -> ""
                }

                // Load only initial routing questions (00, 01) - like iOS
                currentQuestions = allQuestions.filter { question ->
                    question.id.startsWith("${questionPrefix}00") ||
                    question.id.startsWith("${questionPrefix}01")
                }.sortedBy { it.order }.toMutableList()

                AppLogger.info("TestViewModel", "Initial routing questions: ${currentQuestions.size} (prefix: $questionPrefix)")

                if (currentQuestions.isNotEmpty()) {
                    val firstQuestion = currentQuestions.first()
                    val isFirstNotesQuestion = firstQuestion.dataSource == "notes_database"
                    AppLogger.debug("TestViewModel", ">>> First question: id='${firstQuestion.id}', dataSource='${firstQuestion.dataSource}', isNotesQuestion=$isFirstNotesQuestion")
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isTestInProgress = true,
                            currentQuestionIndex = 0,
                            currentQuestion = firstQuestion,
                            totalQuestions = currentQuestions.size,
                            currentTestType = testType,
                            availableNotes = if (isFirstNotesQuestion) allNotes else emptyList(),
                            filteredNotes = emptyList(),
                            noteSearchQuery = ""
                        )
                    }
                } else {
                    // Fallback: load all questions if no routing structure found
                    currentQuestions = allQuestions.sortedBy { it.order }.toMutableList()
                    val firstQuestion = currentQuestions.first()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isTestInProgress = true,
                            currentQuestionIndex = 0,
                            currentQuestion = firstQuestion,
                            totalQuestions = currentQuestions.size,
                            currentTestType = testType,
                            availableNotes = if (firstQuestion.dataSource == "notes_database") allNotes else emptyList(),
                            filteredNotes = emptyList(),
                            noteSearchQuery = ""
                        )
                    }
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "No se pudieron cargar las preguntas"
                    )
                }
            }
        }
    }

    // Keep existing startTest() for backwards compatibility
    fun startTest() {
        startTest(TestType.PERSONAL)
    }

    fun selectAnswer(optionId: String) {
        val currentQuestion = _uiState.value.currentQuestion ?: return
        val isMultiSelect = currentQuestion.multiSelect ?: false

        _uiState.update { state ->
            val currentAnswers = state.selectedAnswers.toMutableList()

            if (isMultiSelect) {
                if (currentAnswers.contains(optionId)) {
                    currentAnswers.remove(optionId)
                } else {
                    currentAnswers.add(optionId)
                }
            } else {
                currentAnswers.clear()
                currentAnswers.add(optionId)
            }

            state.copy(
                selectedAnswers = currentAnswers,
                // Signal auto-advance for single-select questions
                shouldAutoAdvance = !isMultiSelect
            )
        }

        // For routing questions, immediately load flow questions BEFORE auto-advance checks isLastQuestion
        if (!isMultiSelect && isRoutingQuestion(currentQuestion)) {
            // Save answer first
            answerOptionIds[currentQuestion.id] = listOf(optionId)
            val selectedOption = currentQuestion.options.find { it.id == optionId }
            if (selectedOption != null) {
                answerData[currentQuestion.id] = Pair(currentQuestion, selectedOption)
            }

            // Handle routing to load flow questions
            handleRoutingWithOptionId(currentQuestion, optionId)

            // Update totalQuestions in UI state
            _uiState.update { it.copy(totalQuestions = currentQuestions.size) }
        }
    }

    /**
     * Clear the auto-advance flag after it has been consumed
     */
    fun clearAutoAdvance() {
        _uiState.update { it.copy(shouldAutoAdvance = false) }
    }

    /**
     * Update note search query and filter available notes
     */
    fun updateNoteSearchQuery(query: String) {
        val filtered = if (query.isBlank()) {
            emptyList()
        } else {
            allNotes.filter { note ->
                val noteName = note.getLocalizedName("es")
                noteName.contains(query, ignoreCase = true)
            }.take(10) // Limit suggestions to 10
        }

        _uiState.update {
            it.copy(
                noteSearchQuery = query,
                filteredNotes = filtered
            )
        }
    }

    /**
     * Select a note from the autocomplete suggestions
     */
    fun selectNote(note: Note) {
        val currentQuestion = _uiState.value.currentQuestion ?: return
        val maxSelections = currentQuestion.maxSelections ?: 10

        _uiState.update { state ->
            val currentSelected = state.selectedNotes.toMutableList()

            // Check if already selected
            if (currentSelected.any { it.id == note.id }) {
                // Already selected, do nothing
                return@update state
            }

            // Check max selections
            if (currentSelected.size >= maxSelections) {
                return@update state
            }

            currentSelected.add(note)

            // Also update selectedAnswers with note keys for profile calculation
            val answerIds = currentSelected.map { it.key }

            state.copy(
                selectedNotes = currentSelected,
                selectedAnswers = answerIds,
                noteSearchQuery = "",
                filteredNotes = emptyList()
            )
        }
    }

    /**
     * Remove a selected note
     */
    fun removeNote(note: Note) {
        _uiState.update { state ->
            val currentSelected = state.selectedNotes.toMutableList()
            currentSelected.removeAll { it.id == note.id }

            // Update selectedAnswers
            val answerIds = currentSelected.map { it.key }

            state.copy(
                selectedNotes = currentSelected,
                selectedAnswers = answerIds
            )
        }
    }

    // ========== BRANDS AUTOCOMPLETE ==========

    /**
     * Update brand search query and filter available brands
     */
    fun updateBrandSearchQuery(query: String) {
        val filtered = if (query.isBlank()) {
            emptyList()
        } else {
            val normalizedQuery = query.lowercase().trim()
            allBrands.filter { brand ->
                brand.name.lowercase().contains(normalizedQuery)
            }.sortedWith(compareBy(
                // Priority: starts with query first
                { !it.name.lowercase().startsWith(normalizedQuery) },
                // Then alphabetically
                { it.name.lowercase() }
            )).take(10)
        }

        _uiState.update {
            it.copy(
                brandSearchQuery = query,
                filteredBrands = filtered
            )
        }
    }

    /**
     * Select a brand from the autocomplete suggestions
     */
    fun selectBrand(brand: Brand) {
        val currentQuestion = _uiState.value.currentQuestion ?: return
        val maxSelections = currentQuestion.maxSelections ?: 5

        _uiState.update { state ->
            val currentSelected = state.selectedBrands.toMutableList()

            if (currentSelected.any { it.key == brand.key }) {
                return@update state
            }

            if (currentSelected.size >= maxSelections) {
                return@update state
            }

            currentSelected.add(brand)
            val answerIds = currentSelected.map { it.key }

            state.copy(
                selectedBrands = currentSelected,
                selectedAnswers = answerIds,
                brandSearchQuery = "",
                filteredBrands = emptyList()
            )
        }
    }

    /**
     * Remove a selected brand
     */
    fun removeBrand(brand: Brand) {
        _uiState.update { state ->
            val currentSelected = state.selectedBrands.toMutableList()
            currentSelected.removeAll { it.key == brand.key }
            val answerIds = currentSelected.map { it.key }

            state.copy(
                selectedBrands = currentSelected,
                selectedAnswers = answerIds
            )
        }
    }

    // ========== PERFUMES AUTOCOMPLETE ==========

    /**
     * Update perfume search query and filter available perfumes
     */
    fun updatePerfumeSearchQuery(query: String) {
        val filtered = if (query.isBlank()) {
            emptyList()
        } else {
            val normalizedQuery = query.lowercase().trim()
            allPerfumeMetadata.filter { perfume ->
                perfume.name.lowercase().contains(normalizedQuery) ||
                perfume.brand.lowercase().contains(normalizedQuery)
            }.sortedWith(compareBy(
                // Priority: name starts with query first
                { !it.name.lowercase().startsWith(normalizedQuery) },
                // Then by rating (descending): la nota viva si la hay
                { -(it.currentRating ?: 0.0) },
                // Then alphabetically
                { it.name.lowercase() }
            )).take(15)
        }

        _uiState.update {
            it.copy(
                perfumeSearchQuery = query,
                filteredPerfumes = filtered
            )
        }
    }

    /**
     * Select a perfume from the autocomplete suggestions
     */
    fun selectPerfume(perfume: PerfumeMetadata) {
        val currentQuestion = _uiState.value.currentQuestion ?: return
        val maxSelections = currentQuestion.maxSelections ?: 3

        _uiState.update { state ->
            val currentSelected = state.selectedPerfumes.toMutableList()

            if (currentSelected.any { it.key == perfume.key }) {
                return@update state
            }

            if (currentSelected.size >= maxSelections) {
                return@update state
            }

            currentSelected.add(perfume)
            val answerIds = currentSelected.map { it.key }

            state.copy(
                selectedPerfumes = currentSelected,
                selectedAnswers = answerIds,
                perfumeSearchQuery = "",
                filteredPerfumes = emptyList()
            )
        }
    }

    /**
     * Remove a selected perfume
     */
    fun removePerfume(perfume: PerfumeMetadata) {
        _uiState.update { state ->
            val currentSelected = state.selectedPerfumes.toMutableList()
            currentSelected.removeAll { it.key == perfume.key }
            val answerIds = currentSelected.map { it.key }

            state.copy(
                selectedPerfumes = currentSelected,
                selectedAnswers = answerIds
            )
        }
    }

    fun nextQuestion() {
        val currentQuestion = _uiState.value.currentQuestion ?: return
        val currentIndex = _uiState.value.currentQuestionIndex

        // Save current answers
        saveCurrentAnswers(currentQuestion)

        // Check if this is a routing question - handle flow loading
        if (isRoutingQuestion(currentQuestion)) {
            handleRouting(currentQuestion)
        }

        // Move to next question
        val nextIndex = currentIndex + 1
        if (nextIndex < currentQuestions.size) {
            val nextQuestion = currentQuestions[nextIndex]
            val savedAnswers = answerOptionIds[nextQuestion.id] ?: emptyList()
            val dataSource = nextQuestion.dataSource?.lowercase()
            val isNotesQuestion = dataSource == "notes_database"
            val isBrandsQuestion = dataSource == "brands_database"
            val isPerfumesQuestion = dataSource in listOf("perfume_database", "perfumes_database")

            // Debug: Log question details
            AppLogger.debug("TestViewModel", ">>> Moving to question: id='${nextQuestion.id}', dataSource='$dataSource', text='${nextQuestion.text.take(40)}...'")

            // Restore selected items based on question type
            val savedNotes = if (isNotesQuestion) {
                savedAnswers.mapNotNull { key -> allNotes.find { it.key == key } }
            } else emptyList()

            val savedBrands = if (isBrandsQuestion) {
                savedAnswers.mapNotNull { key -> allBrands.find { it.key == key } }
            } else emptyList()

            val savedPerfumes = if (isPerfumesQuestion) {
                savedAnswers.mapNotNull { key -> allPerfumeMetadata.find { it.key == key } }
            } else emptyList()

            _uiState.update {
                it.copy(
                    currentQuestionIndex = nextIndex,
                    currentQuestion = nextQuestion,
                    selectedAnswers = savedAnswers,
                    totalQuestions = currentQuestions.size,
                    // Notes state
                    availableNotes = if (isNotesQuestion) allNotes else emptyList(),
                    selectedNotes = savedNotes,
                    filteredNotes = emptyList(),
                    noteSearchQuery = "",
                    // Brands state
                    availableBrands = if (isBrandsQuestion) allBrands else emptyList(),
                    selectedBrands = savedBrands,
                    filteredBrands = emptyList(),
                    brandSearchQuery = "",
                    // Perfumes state
                    availablePerfumes = if (isPerfumesQuestion) allPerfumeMetadata else emptyList(),
                    selectedPerfumes = savedPerfumes,
                    filteredPerfumes = emptyList(),
                    perfumeSearchQuery = ""
                )
            }
        }
    }

    /**
     * Check if a question is a routing question
     */
    private fun isRoutingQuestion(question: Question): Boolean {
        return question.questionType == "routing"
    }

    /**
     * Handle routing for a routing question
     * Loads the appropriate flow questions based on the selected option
     */
    private fun handleRouting(question: Question) {
        val selectedOptionIds = _uiState.value.selectedAnswers
        if (selectedOptionIds.isEmpty()) return
        handleRoutingWithOptionId(question, selectedOptionIds.first())
    }

    /**
     * Handle routing with a specific option ID
     * Used for immediate routing when option is selected (before auto-advance)
     */
    private fun handleRoutingWithOptionId(question: Question, optionId: String) {
        val selectedOption = question.options.find { it.id == optionId } ?: return

        // Get route from option (nextFlow or route field)
        val route = selectedOption.nextFlow?.takeIf { it.isNotBlank() }
            ?: selectedOption.route?.takeIf { it.isNotBlank() }
            ?: inferRoute(question.id, selectedOption.value)

        if (route.isBlank()) {
            AppLogger.debug("TestViewModel", "Option '${selectedOption.value}' without route - continue sequentially")
            return
        }

        AppLogger.info("TestViewModel", "Routing: '${selectedOption.value}' → '$route'")
        loadFlowQuestions(route, question.id)
        currentFlow = route
    }

    /**
     * Infer route from question ID and selected value when not explicitly set
     * Equivalent to inferRoute in iOS UnifiedQuestionFlowViewModel
     */
    private fun inferRoute(questionId: String, selectedValue: String): String {
        // gift_01_knowledge_level routing
        if (questionId == "gift_01_knowledge_level") {
            return when (selectedValue) {
                "low_knowledge" -> "flow_A"
                "high_knowledge" -> "flow_B"
                else -> ""
            }
        }

        // gift_B1_reference_type routing (high knowledge)
        if (questionId == "gift_B1_reference_type") {
            return when (selectedValue) {
                "by_brands" -> "flow_C"
                "by_perfume" -> "flow_D"
                "by_aromas" -> "flow_E"
                "no_reference" -> "flow_F"
                else -> ""
            }
        }

        // profile_01_experience routing (personal profile)
        if (questionId == "profile_01_experience" || questionId.contains("experience")) {
            return when (selectedValue) {
                "beginner" -> "flow_A"
                "intermediate" -> "flow_B"
                "expert" -> "flow_C"
                else -> ""
            }
        }

        return ""
    }

    /**
     * Load questions for a specific flow and insert them after current question
     * Equivalent to loadFlowQuestions in iOS
     */
    private fun loadFlowQuestions(route: String, routingQuestionId: String) {
        // Convert route to question prefix
        val prefix: String = if (route.startsWith("profile_") || route.startsWith("gift_")) {
            route
        } else {
            // "flow_X" → "gift_X" or "profile_X"
            val flowLetter = route.replace("flow_", "")
            "$questionPrefix$flowLetter"
        }

        val flowQuestions = allQuestions.filter { it.id.startsWith(prefix) }
            .sortedWith(compareBy({ it.order }, { it.id }))  // Sort by order, then by ID for stable ordering

        AppLogger.info("TestViewModel", "Loading flow '$route' → Prefix: '$prefix', Found: ${flowQuestions.size} questions")
        flowQuestions.forEach { q ->
            AppLogger.debug("TestViewModel", "  Flow question: id='${q.id}', order=${q.order}, text='${q.text.take(40)}...'")
        }

        // Clean up previous flow questions (except routing question) if changing flows
        currentFlow?.let { previousFlow ->
            if (previousFlow != route) {
                val previousPrefix = if (previousFlow.startsWith("profile_") || previousFlow.startsWith("gift_")) {
                    previousFlow
                } else {
                    val previousFlowLetter = previousFlow.replace("flow_", "")
                    "$questionPrefix$previousFlowLetter"
                }

                // Remove previous flow questions except routing question
                currentQuestions.removeAll { q ->
                    q.id.startsWith(previousPrefix) && q.id != routingQuestionId
                }

                // Clean responses from previous flow
                val keysToRemove = answerOptionIds.keys.filter { k ->
                    k.startsWith(previousPrefix) && k != routingQuestionId
                }
                keysToRemove.forEach { answerOptionIds.remove(it) }
                keysToRemove.forEach { answerData.remove(it) }

                AppLogger.debug("TestViewModel", "Cleaned ${keysToRemove.size} responses from previous flow")
            }
        }

        // Check if questions are already loaded
        val currentQuestionIds = currentQuestions.map { it.id }.toSet()
        val newQuestions = flowQuestions.filter { !currentQuestionIds.contains(it.id) }

        if (newQuestions.isEmpty()) {
            AppLogger.warning("TestViewModel", "Questions already loaded for flow $route")
            return
        }

        // Insert new questions after current question
        val currentIndex = _uiState.value.currentQuestionIndex
        val insertIndex = minOf(currentIndex + 1, currentQuestions.size)
        currentQuestions.addAll(insertIndex, newQuestions)

        AppLogger.info("TestViewModel", "Inserted ${newQuestions.size} questions at index $insertIndex. Total: ${currentQuestions.size}")
    }

    fun previousQuestion() {
        val currentQuestion = _uiState.value.currentQuestion ?: return
        val currentIndex = _uiState.value.currentQuestionIndex

        if (currentIndex > 0) {
            // Save current answers
            saveCurrentAnswers(currentQuestion)

            // Move to previous question
            val prevIndex = currentIndex - 1
            val prevQuestion = currentQuestions[prevIndex]
            val savedAnswers = answerOptionIds[prevQuestion.id] ?: emptyList()
            val dataSource = prevQuestion.dataSource?.lowercase()
            val isNotesQuestion = dataSource == "notes_database"
            val isBrandsQuestion = dataSource == "brands_database"
            val isPerfumesQuestion = dataSource in listOf("perfume_database", "perfumes_database")

            // Restore selected items based on question type
            val savedNotes = if (isNotesQuestion) {
                savedAnswers.mapNotNull { key -> allNotes.find { it.key == key } }
            } else emptyList()

            val savedBrands = if (isBrandsQuestion) {
                savedAnswers.mapNotNull { key -> allBrands.find { it.key == key } }
            } else emptyList()

            val savedPerfumes = if (isPerfumesQuestion) {
                savedAnswers.mapNotNull { key -> allPerfumeMetadata.find { it.key == key } }
            } else emptyList()

            _uiState.update {
                it.copy(
                    currentQuestionIndex = prevIndex,
                    currentQuestion = prevQuestion,
                    selectedAnswers = savedAnswers,
                    totalQuestions = currentQuestions.size,
                    // Notes state
                    availableNotes = if (isNotesQuestion) allNotes else emptyList(),
                    selectedNotes = savedNotes,
                    filteredNotes = emptyList(),
                    noteSearchQuery = "",
                    // Brands state
                    availableBrands = if (isBrandsQuestion) allBrands else emptyList(),
                    selectedBrands = savedBrands,
                    filteredBrands = emptyList(),
                    brandSearchQuery = "",
                    // Perfumes state
                    availablePerfumes = if (isPerfumesQuestion) allPerfumeMetadata else emptyList(),
                    selectedPerfumes = savedPerfumes,
                    filteredPerfumes = emptyList(),
                    perfumeSearchQuery = ""
                )
            }
        }
    }

    /**
     * Save current answers for the question
     */
    private fun saveCurrentAnswers(question: Question) {
        val selectedOptionIds = _uiState.value.selectedAnswers
        answerOptionIds[question.id] = selectedOptionIds

        // Store full answer data for profile calculation
        if (selectedOptionIds.isNotEmpty()) {
            // Check if this is an autocomplete question (notes, perfumes, or brands)
            val dataSource = question.dataSource?.lowercase()
            val isAutocompleteQuestion = dataSource in listOf(
                "notes_database", "notes",
                "perfume_database", "perfumes", "perfumes_database",
                "brands_database", "brands"
            )

            if (isAutocompleteQuestion) {
                // Create synthetic option with selected keys as comma-separated value
                val selectedValue = selectedOptionIds.joinToString(",")
                val syntheticOption = QuestionOption(
                    id = "${dataSource}_answer",
                    label = "Selected Items",
                    value = selectedValue
                )
                answerData[question.id] = Pair(question, syntheticOption)
                AppLogger.debug("TestViewModel", "Saved autocomplete ($dataSource) for profile: $selectedValue")
            } else {
                // Standard question - find option from question.options
                val selectedOption = question.options.find { it.id == selectedOptionIds.first() }
                if (selectedOption != null) {
                    answerData[question.id] = Pair(question, selectedOption)
                }
            }
        }
    }

    fun finishTest() {
        val currentQuestion = _uiState.value.currentQuestion ?: return

        // Save final answers
        saveCurrentAnswers(currentQuestion)

        // Calculate profile using QuestionProcessor
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            try {
                val profile = calculateProfile()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isTestInProgress = false,
                        showResults = true,
                        calculatedProfile = profile
                    )
                }
            } catch (e: Exception) {
                AppLogger.error("TestViewModel", "Failed to calculate profile", e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isTestInProgress = false,
                        showResults = true,
                        error = "Error al calcular el perfil: ${e.message}"
                    )
                }
            }
        }
    }

    /**
     * Calculate profile using UnifiedRecommendationEngine
     * Equivalent to generateProfile in iOS
     */
    private suspend fun calculateProfile(): UnifiedProfile {
        val profileType = when (currentTestType) {
            TestType.PERSONAL -> ProfileType.PERSONAL
            TestType.GIFT -> ProfileType.GIFT
        }

        val profileName = when (currentTestType) {
            TestType.PERSONAL -> "Mi Perfil"
            TestType.GIFT -> "Regalo"
        }

        AppLogger.info("TestViewModel", "Calculating profile with ${answerData.size} answers using UnifiedRecommendationEngine")

        // Use UnifiedRecommendationEngine for proper profile calculation
        var profile = recommendationEngine.calculateProfile(
            answers = answerData,
            profileName = profileName,
            profileType = profileType,
            flowType = currentFlow
        )

        AppLogger.info("TestViewModel", "Profile calculated: primaryFamily=${profile.primaryFamily}, gender=${profile.genderPreference}")

        // Get all perfumes for recommendations
        val allPerfumes = perfumeRepository.getPerfumes()
        AppLogger.info("TestViewModel", "Loaded ${allPerfumes.size} perfumes for recommendations")

        // Generate recommendations
        val recommendations = recommendationEngine.getRecommendations(
            profile = profile,
            perfumes = allPerfumes
        )

        AppLogger.info("TestViewModel", "Generated ${recommendations.size} recommendations")

        // Add recommendations to profile
        profile = profile.copy(recommendedPerfumes = recommendations)

        return profile
    }

    fun saveProfile() {
        val profile = _uiState.value.calculatedProfile ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            profileService.createProfile(profile)
                .onSuccess {
                    // Reload profiles
                    loadProfiles()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            profileSaved = true
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = error.message
                        )
                    }
                }
        }
    }

    fun resetTest() {
        allQuestions = emptyList()
        currentQuestions.clear()
        answerOptionIds.clear()
        answerData.clear()
        currentFlow = null
        questionPrefix = ""
        _uiState.update {
            TestUiState(
                selectedTab = it.selectedTab,
                personalProfiles = it.personalProfiles,
                giftProfiles = it.giftProfiles,
                hasExistingProfile = it.hasExistingProfile
            )
        }
    }
}

/**
 * Test screen UI state
 */
data class TestUiState(
    // Tab state
    val selectedTab: TestTabSection = TestTabSection.PERSONAL_PROFILES,
    val personalProfiles: List<UnifiedProfile> = emptyList(),
    val giftProfiles: List<UnifiedProfile> = emptyList(),

    // Test flow state
    val isLoading: Boolean = false,
    val isTestInProgress: Boolean = false,
    val showResults: Boolean = false,
    val hasExistingProfile: Boolean = false,
    val currentTestType: TestType = TestType.PERSONAL,
    val currentQuestionIndex: Int = 0,
    val totalQuestions: Int = 0,
    val currentQuestion: Question? = null,
    val selectedAnswers: List<String> = emptyList(),
    val shouldAutoAdvance: Boolean = false,
    val calculatedProfile: UnifiedProfile? = null,
    val profileSaved: Boolean = false,
    val error: String? = null,

    // Notes autocomplete state
    val availableNotes: List<Note> = emptyList(),
    val filteredNotes: List<Note> = emptyList(),
    val selectedNotes: List<Note> = emptyList(),
    val noteSearchQuery: String = "",

    // Brands autocomplete state
    val availableBrands: List<Brand> = emptyList(),
    val filteredBrands: List<Brand> = emptyList(),
    val selectedBrands: List<Brand> = emptyList(),
    val brandSearchQuery: String = "",

    // Perfumes autocomplete state
    val availablePerfumes: List<PerfumeMetadata> = emptyList(),
    val filteredPerfumes: List<PerfumeMetadata> = emptyList(),
    val selectedPerfumes: List<PerfumeMetadata> = emptyList(),
    val perfumeSearchQuery: String = ""
) {
    val progress: Float
        get() = if (totalQuestions > 0) (currentQuestionIndex + 1).toFloat() / totalQuestions else 0f

    val isLastQuestion: Boolean
        get() = currentQuestionIndex == totalQuestions - 1

    val canGoBack: Boolean
        get() = currentQuestionIndex > 0

    val isMultiSelect: Boolean
        get() = currentQuestion?.multiSelect ?: false

    val isNotesQuestion: Boolean
        get() = currentQuestion?.dataSource == "notes_database"

    val isBrandsQuestion: Boolean
        get() = currentQuestion?.dataSource == "brands_database"

    val isPerfumesQuestion: Boolean
        get() = currentQuestion?.dataSource in listOf("perfume_database", "perfumes_database")

    val isAutocompleteQuestion: Boolean
        get() = isNotesQuestion || isBrandsQuestion || isPerfumesQuestion
}
