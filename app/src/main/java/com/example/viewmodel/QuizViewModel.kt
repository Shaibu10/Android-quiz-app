package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.Category
import com.example.model.Question
import com.example.model.Quiz
import com.example.model.Score
import com.example.model.User
import com.example.repository.QuizRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class QuizViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = QuizRepository(application)

    // Reactive Auth states
    val currentUser: StateFlow<User?> = repository.currentUser
    val authErrorDialogMessage: StateFlow<String?> = repository.authErrorDialogMessage
    val isDeactivated: StateFlow<Boolean> = repository.isDeactivated

    // Categories
    val categories: StateFlow<List<Category>> = repository.getCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // All registered users (Admins)
    private val _usersList = MutableStateFlow<List<User>>(emptyList())
    val usersList: StateFlow<List<User>> = _usersList.asStateFlow()

    // Quizzes list from repo
    private val rawQuizzes: StateFlow<List<Quiz>> = repository.getQuizzes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Category and search filtering in bento dashboard
    private val _selectedCategoryFilter = MutableStateFlow("All")
    val selectedCategoryFilter: StateFlow<String> = _selectedCategoryFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Filtered list of Quizzes based on role and selection
    val filteredQuizzes: StateFlow<List<Quiz>> = combine(
        rawQuizzes,
        currentUser,
        categories,
        _selectedCategoryFilter,
        _searchQuery
    ) { quizzes, user, cats, categoryFilter, search ->
        val isAdmin = user?.role == "admin"
        val userClass = user?.className ?: ""
        quizzes.filter { quiz ->
            // Ordinary users only view active quizzes. Admins view drafts as well.
            val visibilityPass = quiz.isActive || isAdmin
            val categoryPass = categoryFilter == "All" || quiz.category == categoryFilter
            val searchPass = search.isBlank() || quiz.title.contains(search, ignoreCase = true) || quiz.description.contains(search, ignoreCase = true)

            // Class Filter:
            // Admin can see everything.
            // Ordinary users: sees if the quiz is in a default category OR matches their class name OR has no class assigned.
            val classPass = if (isAdmin) {
                true
            } else {
                val catObj = cats.find { it.name.equals(quiz.category, ignoreCase = true) }
                val isDefaultCat = catObj?.isDefault == true || quiz.category.equals("General Knowledge", ignoreCase = true) || quiz.category.equals("General", ignoreCase = true)
                isDefaultCat || quiz.targetClass.isBlank() || quiz.targetClass.equals(userClass, ignoreCase = true)
            }

            visibilityPass && categoryPass && searchPass && classPass
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Leaderboard State
    private val _selectedLeaderboardQuizId = MutableStateFlow("All")
    val selectedLeaderboardQuizId: StateFlow<String> = _selectedLeaderboardQuizId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val leaderboardScores: StateFlow<List<Score>> = combine(
        _selectedLeaderboardQuizId.flatMapLatest { quizId ->
            repository.getLeaderboard(if (quizId == "All") null else quizId)
        },
        currentUser
    ) { scores, user ->
        val isAdmin = user?.role == "admin"
        if (isAdmin) {
            scores
        } else {
            val userClass = user?.className ?: ""
            scores.filter { it.userClassName == userClass }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allScores: StateFlow<List<Score>> = repository.getAllScoresFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Classrooms Flow
    val classrooms: StateFlow<List<com.example.model.Classroom>> = repository.getClassrooms()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ACTIVE QUIZ RUNTIME ENGINE
    private val _activeQuiz = MutableStateFlow<Quiz?>(null)
    val activeQuiz: StateFlow<Quiz?> = _activeQuiz.asStateFlow()

    private val _isQuizInProgress = MutableStateFlow(false)
    val isQuizInProgress: StateFlow<Boolean> = _isQuizInProgress.asStateFlow()

    private val _currentQuestionIndex = MutableStateFlow(0)
    val currentQuestionIndex: StateFlow<Int> = _currentQuestionIndex.asStateFlow()

    private val _selectedAnswers = MutableStateFlow<Map<Int, Int>>(emptyMap()) // index -> choice
    val selectedAnswers: StateFlow<Map<Int, Int>> = _selectedAnswers.asStateFlow()

    private val _secondsRemaining = MutableStateFlow(600L)
    val secondsRemaining: StateFlow<Long> = _secondsRemaining.asStateFlow()

    private val _lastQuizResult = MutableStateFlow<Score?>(null)
    val lastQuizResult: StateFlow<Score?> = _lastQuizResult.asStateFlow()

    private var timerJob: Job? = null
    private var quizStartTime = 0L

    // ADMIN MANAGEMENT BUFFERS
    private val _editingQuiz = MutableStateFlow<Quiz?>(null)
    val editingQuiz: StateFlow<Quiz?> = _editingQuiz.asStateFlow()

    init {
        fetchUsers()
    }

    fun selectCategoryFilter(category: String) {
        _selectedCategoryFilter.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectLeaderboardQuiz(quizId: String) {
        _selectedLeaderboardQuizId.value = quizId
    }

    // AUTH ACTIONS
    fun loginAnonymously(nickname: String, selectedClass: String = "") {
        viewModelScope.launch {
            repository.loginAnonymously(nickname, selectedClass)
            fetchUsers()
        }
    }

    fun loginWithGoogle(accountName: String, selectedClass: String = "") {
        viewModelScope.launch {
            repository.logInWithGoogleMock(accountName, selectedClass)
            fetchUsers()
        }
    }

    fun logout() {
        repository.logout()
    }

    fun clearAuthError() {
        repository.clearAuthErrorDialog()
    }

    // ACTIVE QUIZ TAKE OPERATIONS
    fun selectQuizForPlay(quiz: Quiz) {
        _activeQuiz.value = quiz
        _currentQuestionIndex.value = 0
        _selectedAnswers.value = emptyMap()
        _lastQuizResult.value = null
        _secondsRemaining.value = quiz.timeLimit
        _isQuizInProgress.value = false
    }

    fun startActiveQuizTimer() {
        val quiz = _activeQuiz.value ?: return
        _isQuizInProgress.value = true
        quizStartTime = System.currentTimeMillis()

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_secondsRemaining.value > 0 && _isQuizInProgress.value) {
                delay(1000)
                _secondsRemaining.value -= 1
            }
            if (_secondsRemaining.value <= 0 && _isQuizInProgress.value) {
                submitCompletedQuiz()
            }
        }
    }

    fun startQuizTaking(quiz: Quiz) {
        selectQuizForPlay(quiz)
        startActiveQuizTimer()
    }

    fun answerQuestion(questionIndex: Int, choiceIndex: Int) {
        val current = _selectedAnswers.value.toMutableMap()
        current[questionIndex] = choiceIndex
        _selectedAnswers.value = current
    }

    fun navigateQuestion(offset: Int) {
        val next = _currentQuestionIndex.value + offset
        val questionsCount = _activeQuiz.value?.questions?.size ?: 0
        if (next in 0 until questionsCount) {
            _currentQuestionIndex.value = next
        }
    }

    fun submitCompletedQuiz() {
        timerJob?.cancel()
        _isQuizInProgress.value = false
        val quiz = _activeQuiz.value ?: return
        val answers = _selectedAnswers.value

        var correctCount = 0
        quiz.questions.forEachIndexed { idx, question ->
            val userAns = answers[idx]
            if (userAns != null && userAns == question.correctAnswerIndex) {
                correctCount++
            }
        }

        val totalTimeLimit = quiz.timeLimit
        val elapsedMillis = System.currentTimeMillis() - quizStartTime
        val timeTakenSeconds = minOf(totalTimeLimit, elapsedMillis / 1000)

        viewModelScope.launch {
            try {
                repository.submitScore(
                    quiz = quiz,
                    scoreValue = correctCount,
                    totalQuestions = quiz.questions.size,
                    timeTaken = timeTakenSeconds
                )

                // Retrieve the saved score to show in results overview
                val myScores = repository.getAllScoresFlow().first()
                val matched = myScores.filter { it.quizId == quiz.id && it.userId == (currentUser.value?.uid ?: "") }
                    .maxByOrNull { it.createdAt }

                _lastQuizResult.value = matched ?: Score(
                    id = "temp",
                    userId = currentUser.value?.uid ?: "guest",
                    userDisplayName = currentUser.value?.displayName ?: "Guest",
                    quizId = quiz.id,
                    quizTitle = quiz.title,
                    score = correctCount,
                    totalQuestions = quiz.questions.size,
                    timeTaken = timeTakenSeconds,
                    createdAt = System.currentTimeMillis()
                )
            } catch (e: Exception) {
                Log.e("QuizViewModel", "Failed score submittal: ${e.message}")
            }
        }
    }

    fun closeQuizEngine() {
        _isQuizInProgress.value = false
        _activeQuiz.value = null
        _lastQuizResult.value = null
    }

    // USER MANAGEMENT
    fun fetchUsers() {
        viewModelScope.launch {
            val users = repository.fetchAllUsersFromFirestore()
            _usersList.value = users
        }
    }

    fun toggleUserDeactivation(user: User) {
        viewModelScope.launch {
            repository.toggleUserStatus(user.uid, user.status)
            fetchUsers()
        }
    }

    fun deleteScore(scoreId: String) {
        viewModelScope.launch {
            repository.deleteScore(scoreId)
        }
    }

    // CATEGORY CRUDS
    fun createCategory(name: String) {
        viewModelScope.launch {
            repository.addCategory(name)
        }
    }

    fun deleteCategory(id: String) {
        viewModelScope.launch {
            repository.deleteCategory(id)
        }
    }

    fun toggleCategoryDefault(category: com.example.model.Category) {
        viewModelScope.launch {
            repository.saveCategory(category.copy(isDefault = !category.isDefault))
        }
    }

    // CLASSROOM CRUDS
    fun createClassroom(name: String) {
        viewModelScope.launch {
            repository.addClassroom(name)
        }
    }

    fun deleteClassroom(id: String) {
        viewModelScope.launch {
            repository.deleteClassroom(id)
        }
    }

    fun updateUserClass(userId: String, className: String) {
        repository.updateUserClass(userId, className)
        fetchUsers()
    }

    fun updateUserClass(className: String) {
        val uid = currentUser.value?.uid ?: return
        repository.updateUserClass(uid, className)
    }

    fun bulkUpdateUsersClass(userIds: List<String>, className: String) {
        viewModelScope.launch {
            repository.bulkUpdateUsersClass(userIds, className)
            fetchUsers()
        }
    }

    fun bulkUpdateUsersStatus(userIds: List<String>, status: String) {
        viewModelScope.launch {
            repository.bulkUpdateUsersStatus(userIds, status)
            fetchUsers()
        }
    }

    fun bulkDeleteUsers(userIds: List<String>) {
        viewModelScope.launch {
            repository.bulkDeleteUsers(userIds)
            fetchUsers()
        }
    }

    // ADMIN QUIZ CRUD BUFFERS
    fun startEditingQuiz(quiz: Quiz?) {
        _editingQuiz.value = quiz ?: Quiz(
            id = java.util.UUID.randomUUID().toString(),
            title = "",
            isActive = true
        )
    }

    fun updateEditingQuiz(block: (Quiz) -> Quiz) {
        val current = _editingQuiz.value ?: return
        _editingQuiz.value = block(current)
    }

    fun saveEditingQuiz() {
        val quiz = _editingQuiz.value ?: return
        if (quiz.title.isBlank()) return
        viewModelScope.launch {
            repository.saveQuiz(quiz)
            _editingQuiz.value = null
        }
    }

    fun deleteAdminQuiz(quizId: String) {
        viewModelScope.launch {
            repository.deleteQuiz(quizId)
        }
    }

    fun discardEditingQuiz() {
        _editingQuiz.value = null
    }

    fun uploadSponsorImage(uri: android.net.Uri) {
        val context = getApplication<Application>()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                if (inputStream != null) {
                    val fileDir = java.io.File(context.filesDir, "sponsor_images")
                    if (!fileDir.exists()) {
                        fileDir.mkdirs()
                    }
                    val targetFile = java.io.File(fileDir, "sponsor_${System.currentTimeMillis()}.png")
                    val outputStream = java.io.FileOutputStream(targetFile)
                    inputStream.use { input ->
                        outputStream.use { output ->
                            input.copyTo(output)
                        }
                    }
                    val filePath = "file://${targetFile.absolutePath}"
                    updateEditingQuiz { it.copy(sponsorImageUrl = filePath) }
                }
            } catch (e: Exception) {
                Log.e("QuizViewModel", "Failed to upload sponsor image: ${e.message}", e)
            }
        }
    }

    fun removeSponsorImage() {
        updateEditingQuiz { it.copy(sponsorImageUrl = "") }
    }

    // LEADERBOARD SWEEPER
    fun sweepScores(quizId: String?, categoryName: String?) {
        viewModelScope.launch {
            repository.clearLeaderboard(quizId, categoryName)
        }
    }

    // NATIVE EXPORT / SHARING SHARING INTENT
    fun exportScoresOverview(context: Context, scores: List<Score>, quizTitle: String) {
        val stringBuilder = StringBuilder()
        stringBuilder.append("=========== DIGITAL HOME QUIZ PLATFORM RESULTS ===========\n")
        stringBuilder.append("Quiz: $quizTitle\n")
        stringBuilder.append("Generated on UTC: 2026-05-28 18:57:00\n")
        stringBuilder.append("----------------------------------------------------------\n")

        scores.forEachIndexed { index, score ->
            val rank = index + 1
            stringBuilder.append("$rank. ${score.userDisplayName} - Score: ${score.score}/${score.totalQuestions} - Duration: ${score.timeTaken}s\n")
        }

        stringBuilder.append("==========================================================\n")
        stringBuilder.append("© 2026 Digital Home. All rights reserved")

        val shareIntent = Intent().apply {
            action = Intent.ACTION_SEND
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Digital Home Quiz Scores Overview")
            putExtra(Intent.EXTRA_TEXT, stringBuilder.toString())
        }

        val chooseIntent = Intent.createChooser(shareIntent, "Export Score Results Overview")
        chooseIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        context.startActivity(chooseIntent)
    }
}
