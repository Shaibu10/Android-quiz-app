package com.example.ui

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Category
import com.example.model.Question
import com.example.model.Quiz
import com.example.model.Score
import com.example.model.User
import com.example.viewmodel.QuizViewModel
import com.example.repository.QuizRepository
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun QuizApp(viewModel: QuizViewModel) {
    val context = LocalContext.current
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val isDeactivated by viewModel.isDeactivated.collectAsStateWithLifecycle()
    val authErrorMsg by viewModel.authErrorDialogMessage.collectAsStateWithLifecycle()

    val isQuizInProgress by viewModel.isQuizInProgress.collectAsStateWithLifecycle()
    val activeQuiz by viewModel.activeQuiz.collectAsStateWithLifecycle()
    val lastResult by viewModel.lastQuizResult.collectAsStateWithLifecycle()
    val editingQuiz by viewModel.editingQuiz.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf("browse") } // "browse", "leaderboard", "admin"
    var showLoginDialog by remember { mutableStateOf(false) }
    var pendingQuizToPlay by remember { mutableStateOf<Quiz?>(null) }

    LaunchedEffect(currentUser) {
        val user = currentUser
        if (user != null) {
            if (user.role == "admin" || user.uid == QuizRepository.DESIGNATED_ADMIN_UID) {
                activeTab = "admin"
            } else {
                activeTab = "browse"
            }
            pendingQuizToPlay?.let { quiz ->
                viewModel.selectQuizForPlay(quiz)
                pendingQuizToPlay = null
            }
        }
    }

    // If deactivated error occurs, show custom overlay blocking user actions
    if (isDeactivated) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFFAFAFB))
                .padding(24.dp)
                .testTag("deactivated_screen"),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFFFCDD2)),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(4.dp, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Deactivated Banner",
                        tint = Color(0xFFC62828),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "ACCOUNT DEACTIVATED",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF121212)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Access has been suspended by an administrator. Please contact operations support at desk@digitalhome.com.",
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        color = Color(0xFF5A5A5C)
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = { viewModel.logout() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF121212)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Log Out", color = Color.White)
                    }
                }
            }
        }
        return
    }

    // Auth graceful Exception Dialogue (Anonymous/Google)
    if (authErrorMsg != null) {
        Dialog(onDismissRequest = { viewModel.clearAuthError() }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE5E5EA)),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Auth Provider Setup Required",
                        tint = Color(0xFFD84315),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Firebase Auth Provider Config Required",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color(0xFF121212),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Anonymous sign-in is disabled in your Firebase configurations. Proceed as Guest locally.\n\nTo make online real-time database functions persistent, go to: Firebase Console > Build > Authentication > Sign-in method > Enable Anonymous / Google Providers.",
                        fontSize = 13.sp,
                        color = Color(0xFF5A5A5C),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = { viewModel.clearAuthError() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF121212)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Acknowledge & Sync", color = Color.White)
                    }
                }
            }
        }
    }

    // MAIN SHELL COMPONENT
    if (showLoginDialog) {
        val classrooms by viewModel.classrooms.collectAsStateWithLifecycle()
        Dialog(
            onDismissRequest = {
                showLoginDialog = false
                pendingQuizToPlay = null
            }
        ) {
            LoginScreen(
                classrooms = classrooms,
                onGoogleLogin = { email, cls ->
                    viewModel.loginWithGoogle(email, cls)
                    showLoginDialog = false
                },
                onGuestLogin = { nickname, cls ->
                    if (nickname.isBlank()) {
                        Toast.makeText(context, "Please provide a nickname", Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.loginAnonymously(nickname, cls)
                        showLoginDialog = false
                    }
                },
                onDismiss = {
                    showLoginDialog = false
                    pendingQuizToPlay = null
                }
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Digital Home Quiz",
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            letterSpacing = (-0.5).sp
                        )
                    }
                },
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        val user = currentUser
                        if (user != null) {
                            Surface(
                                color = if (user.role == "admin") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.padding(end = 8.dp)
                            ) {
                                Text(
                                    text = user.displayName ?: "User",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            IconButton(onClick = { viewModel.logout() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = "Logout",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Button(
                                onClick = { showLoginDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.AccountCircle, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sign In", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (activeQuiz == null && editingQuiz == null) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = activeTab == "browse",
                        onClick = { activeTab = "browse" },
                        icon = { Icon(Icons.AutoMirrored.Filled.List, "Quizzes") },
                        label = { Text("Quizzes", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            selectedTextColor = Color(0xFF121212),
                            indicatorColor = Color(0xFF121212),
                            unselectedIconColor = Color(0xFF5A5A5C),
                            unselectedTextColor = Color(0xFF5A5A5C)
                        )
                    )
                    NavigationBarItem(
                        selected = activeTab == "leaderboard",
                        onClick = { activeTab = "leaderboard" },
                        icon = { Icon(Icons.Default.Star, "Ranks") },
                        label = { Text("Leaderboards", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            selectedTextColor = Color(0xFF121212),
                            indicatorColor = Color(0xFF121212),
                            unselectedIconColor = Color(0xFF5A5A5C),
                            unselectedTextColor = Color(0xFF5A5A5C)
                        ),
                        modifier = Modifier.testTag("leaderboard_tab")
                    )
                    // Admin desk option strictly locked behind admin role permissions!
                    if (currentUser?.role == "admin" || currentUser?.uid == QuizRepository.DESIGNATED_ADMIN_UID) {
                        NavigationBarItem(
                            selected = activeTab == "admin",
                            onClick = { activeTab = "admin" },
                            icon = { Icon(Icons.Default.Settings, "Admin") },
                            label = { Text("Admin Panel", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = Color(0xFF121212),
                                indicatorColor = Color(0xFF121212),
                                unselectedIconColor = Color(0xFF5A5A5C),
                                unselectedTextColor = Color(0xFF5A5A5C)
                            ),
                            modifier = Modifier.testTag("admin_desk_tab")
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when {
                activeQuiz != null -> {
                    QuizPlayModule(viewModel)
                }
                editingQuiz != null -> {
                    QuizCreatorScreen(viewModel)
                }
                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        when (activeTab) {
                            "browse" -> BrowseQuizzesScreen(
                                viewModel = viewModel,
                                onShowLogin = { showLoginDialog = true },
                                onPlayQuiz = { quiz ->
                                    if (currentUser == null) {
                                        pendingQuizToPlay = quiz
                                        showLoginDialog = true
                                    } else {
                                        viewModel.selectQuizForPlay(quiz)
                                    }
                                }
                            )
                            "leaderboard" -> LeaderboardsScreen(viewModel)
                            "admin" -> AdminPanelScreen(viewModel)
                        }

                        if (activeTab == "browse") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.Transparent)
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "© 2026 Digital Home. All rights reserved",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color(0xFF2C2C2E)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BrowseQuizzesScreen(
    viewModel: QuizViewModel,
    onShowLogin: () -> Unit = {},
    onPlayQuiz: (Quiz) -> Unit = { viewModel.selectQuizForPlay(it) }
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val filteredQuizzes by viewModel.filteredQuizzes.collectAsStateWithLifecycle()
    val selectedCat by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()

    val classrooms by viewModel.classrooms.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    var classMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        if (currentUser != null) {
            // Classroom affiliation Selector Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Current School Class",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (currentUser?.className.isNullOrBlank()) "Everyone (No Assigned Class)" else currentUser?.className ?: "",
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box {
                        Button(
                            onClick = { classMenuExpanded = true },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Switch", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(16.dp))
                        }

                        DropdownMenu(
                            expanded = classMenuExpanded,
                            onDismissRequest = { classMenuExpanded = false },
                            modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Everyone / No Class", color = MaterialTheme.colorScheme.onSurface) },
                                onClick = {
                                    viewModel.updateUserClass("")
                                    classMenuExpanded = false
                                }
                            )
                            classrooms.forEach { cls ->
                                DropdownMenuItem(
                                    text = { Text(cls.name, color = MaterialTheme.colorScheme.onSurface) },
                                    onClick = {
                                        viewModel.updateUserClass(cls.name)
                                        classMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Guest Card inviting them to log in
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Guest Access Mode",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Sign in to access assigned class quizzes & track leaderboard ranks",
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = onShowLogin,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.AccountCircle, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign In", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { viewModel.updateSearchQuery(it) },
            placeholder = { Text("Search elegant quizzes...", fontSize = 14.sp, color = Color(0xFF444446)) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            leadingIcon = { Icon(Icons.Default.Search, null, tint = Color(0xFF121212)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color(0xFF121212),
                unfocusedTextColor = Color(0xFF121212),
                focusedBorderColor = Color(0xFF121212),
                unfocusedBorderColor = Color(0xFFD1D1D6),
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedLabelColor = Color(0xFF121212),
                unfocusedLabelColor = Color(0xFF444446),
                focusedPlaceholderColor = Color(0xFF444446),
                unfocusedPlaceholderColor = Color(0xFF444446)
            )
        )

        Text(
            text = "BROWSING CATEGORIES",
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF121212),
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 20.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedCat == "All",
                    onClick = { viewModel.selectCategoryFilter("All") },
                    label = { Text("All", fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF121212),
                        selectedLabelColor = Color.White,
                        containerColor = Color.White,
                        labelColor = Color(0xFF121212)
                    )
                )
            }
            items(categories) { category ->
                FilterChip(
                    selected = selectedCat == category.name,
                    onClick = { viewModel.selectCategoryFilter(category.name) },
                    label = { Text(category.name, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF121212),
                        selectedLabelColor = Color.White,
                        containerColor = Color.White,
                        labelColor = Color(0xFF121212)
                    )
                )
            }
        }

        Text(
            text = "AVAILABLE PAPERS",
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF121212),
            modifier = Modifier.padding(bottom = 12.dp)
        )

        if (filteredQuizzes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color.White, RoundedCornerShape(16.dp))
                    .border(1.dp, Color(0xFFD1D1D6), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Info, null, modifier = Modifier.size(48.dp), tint = Color(0xFF2C2C2E))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("No quizzes match your status/filters", fontSize = 14.sp, color = Color(0xFF121212), fontWeight = FontWeight.Bold)
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                val chunks = mutableListOf<List<Quiz>>()
                var i = 0
                while (i < filteredQuizzes.size) {
                    if (i % 3 == 0) {
                        chunks.add(listOf(filteredQuizzes[i]))
                        i += 1
                    } else {
                        val pair = filteredQuizzes.subList(i, minOf(filteredQuizzes.size, i + 2))
                        chunks.add(pair)
                        i += 2
                    }
                }

                items(chunks) { chunk ->
                    if (chunk.size == 1) {
                        BentoCard(quiz = chunk[0], fullWidth = true, onSelect = { onPlayQuiz(it) })
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(modifier = Modifier.weight(1f)) {
                                BentoCard(quiz = chunk[0], fullWidth = false, onSelect = { onPlayQuiz(it) })
                            }
                            if (chunk.size > 1) {
                                Box(modifier = Modifier.weight(1f)) {
                                    BentoCard(quiz = chunk[1], fullWidth = false, onSelect = { onPlayQuiz(it) })
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BentoCard(quiz: Quiz, fullWidth: Boolean, onSelect: (Quiz) -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE5E5EA)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(14.dp))
            .clickable { onSelect(quiz) }
            .testTag("quiz_grid_item_${quiz.id}"),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (fullWidth) 20.dp else 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color(0xFFF2F2F7),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        quiz.category,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF121212),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (!quiz.isActive) {
                    Surface(
                        color = Color(0xFFFBE9E7),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            "DRAFT (ADMIN)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFD84315),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (quiz.sponsorImageUrl.isNotBlank()) {
                Row(
                    modifier = Modifier.padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AsyncImage(
                        model = quiz.sponsorImageUrl,
                        contentDescription = "Sponsor Logo",
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(6.dp)),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                    Column {
                        Text(
                            text = "SPONSORED",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                        if (quiz.sponsorDescription.isNotBlank()) {
                            Text(
                                text = quiz.sponsorDescription,
                                fontSize = 10.sp,
                                color = Color(0xFF5A5A5C),
                                fontWeight = FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = "Brought to you by sponsor",
                                fontSize = 10.sp,
                                color = Color(0xFF5A5A5C),
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }
                }
            }

            Text(
                text = quiz.title,
                fontSize = if (fullWidth) 20.sp else 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF121212),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = quiz.description,
                fontSize = 14.sp,
                color = Color(0xFF2C2C2E),
                maxLines = if (fullWidth) 3 else 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = Color(0xFF2C2C2E),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${quiz.timeLimit}s (${quiz.timeLimit / 60} min)",
                    fontSize = 13.sp,
                    color = Color(0xFF2C2C2E),
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(16.dp))
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = Color(0xFF2C2C2E),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${quiz.questions.size} Tasks",
                    fontSize = 13.sp,
                    color = Color(0xFF2C2C2E),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun QuizPlayModule(viewModel: QuizViewModel) {
    val quiz by viewModel.activeQuiz.collectAsStateWithLifecycle()
    val currentIndex by viewModel.currentQuestionIndex.collectAsStateWithLifecycle()
    val answers by viewModel.selectedAnswers.collectAsStateWithLifecycle()
    val remainingSeconds by viewModel.secondsRemaining.collectAsStateWithLifecycle()
    val lastResult by viewModel.lastQuizResult.collectAsStateWithLifecycle()
    val isQuizInProgress by viewModel.isQuizInProgress.collectAsStateWithLifecycle()

    val welcomeScrollState = rememberScrollState()
    val resultScrollState = rememberScrollState()
    val questionScrollState = rememberScrollState()

    val currentQuiz = quiz
    if (currentQuiz != null) {
        val question = currentQuiz.questions.getOrNull(currentIndex)

        if (!isQuizInProgress && lastResult == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(welcomeScrollState)
                    .padding(24.dp)
            ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(6.dp, RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { viewModel.closeQuizEngine() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to Hub", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        Text(
                            text = "OFFICIAL INVITATION",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.5.sp
                        )
                        Spacer(modifier = Modifier.width(48.dp))
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = currentQuiz.category,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = currentQuiz.title,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = currentQuiz.description.ifBlank { "No description set for this challenge." },
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    Spacer(modifier = Modifier.height(24.dp))

                    if (currentQuiz.sponsorImageUrl.isNotBlank() || currentQuiz.sponsorDescription.isNotBlank()) {
                        Text(
                            text = "OFFICIAL SPONSOR",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.secondary,
                            letterSpacing = 1.5.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        if (currentQuiz.sponsorImageUrl.isNotBlank()) {
                            AsyncImage(
                                model = currentQuiz.sponsorImageUrl,
                                contentDescription = "Quiz Sponsor Image",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        if (currentQuiz.sponsorDescription.isNotBlank()) {
                            Text(
                                text = currentQuiz.sponsorDescription,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(24.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Standard Challenge",
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Standard Independent Challenge",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.PlayArrow, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("${currentQuiz.timeLimit}s", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text("Time Limit", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("${currentQuiz.questions.size}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text("Questions", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))

                    Button(
                        onClick = { viewModel.startActiveQuizTimer() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("start_quiz_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Start Quiz",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    TextButton(
                        onClick = { viewModel.closeQuizEngine() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Quit & Return",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    } else if (lastResult != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE5E5EA)),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(4.dp, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Success Score Badge",
                        tint = Color(0xFF2E7D32),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "EXAMINATION COMPLETED",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF121212)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = currentQuiz.title,
                        fontSize = 15.sp,
                        color = Color(0xFF2C2C2E),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "${lastResult?.score} / ${lastResult?.totalQuestions}",
                        fontSize = 54.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF121212)
                    )
                    Text(
                        text = "Score Achieved",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF121212)
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${lastResult?.timeTaken}s", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Color(0xFF121212))
                            Text("Time Taken", fontSize = 12.sp, color = Color(0xFF444446), fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val acc = if (lastResult!!.totalQuestions > 0) (lastResult!!.score * 100 / lastResult!!.totalQuestions) else 0
                            Text("$acc%", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Color(0xFF121212))
                            Text("Accuracy", fontSize = 12.sp, color = Color(0xFF444446), fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider(color = Color(0xFFE5E5EA))
                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "DETAILED EXPLANATIONS",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF121212),
                        modifier = Modifier.align(Alignment.Start)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    currentQuiz.questions.forEachIndexed { qIdx, q ->
                        val selectedChoice = answers[qIdx]
                        val isCorrect = selectedChoice == q.correctAnswerIndex

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .background(Color(0xFFFAFAFB), RoundedCornerShape(10.dp))
                                .border(1.2.dp, if (isCorrect) Color(0xFF2E7D32) else Color(0xFFC62828), RoundedCornerShape(10.dp))
                                .padding(14.dp)
                        ) {
                            Text(
                                "Task ${qIdx + 1}: ${q.text}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF121212)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Your Choice: ${if (selectedChoice != null) q.choices.getOrNull(selectedChoice) ?: "None" else "No answer"}",
                                fontSize = 13.sp,
                                color = if (isCorrect) Color(0xFF2E7D32) else Color(0xFFC62828),
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                "Correct Choice: ${q.choices.getOrNull(q.correctAnswerIndex)}",
                                fontSize = 13.sp,
                                color = Color(0xFF2E7D32),
                                fontWeight = FontWeight.Bold
                            )
                            if (q.explanation.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "Rationale: ${q.explanation}",
                                    fontSize = 12.sp,
                                    color = Color(0xFF121212),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = { viewModel.closeQuizEngine() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF121212)),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Return to Hub", color = Color.White)
                    }
                }
            }
        }
    } else if (question != null) {
        Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, Color(0xFFE5E5EA)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                .shadow(1.dp, RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "TASK ${currentIndex + 1} OF ${currentQuiz.questions.size}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF444446)
                    )
                    Text(
                        text = currentQuiz.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF121212),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = if (remainingSeconds < 60) Color(0xFFFFEBEE) else Color(0xFFF2F2F7),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Remaining Countdown Limit",
                            tint = if (remainingSeconds < 60) Color(0xFFC62828) else Color(0xFF121212),
                            modifier = Modifier
                                .size(16.dp)
                                .testTag("timer_countdown")
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        val minutes = remainingSeconds / 60
                        val seconds = remainingSeconds % 60
                        Text(
                            text = String.format("%02d:%02d", minutes, seconds),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (remainingSeconds < 60) Color(0xFFC62828) else Color(0xFF121212)
                        )
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, Color(0xFFE5E5EA)),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .shadow(2.dp, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .verticalScroll(questionScrollState)
            ) {
                Text(
                    text = question.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF121212)
                )

                Spacer(modifier = Modifier.height(20.dp))

                question.choices.forEachIndexed { cIdx, choice ->
                    val isSelected = answers[currentIndex] == cIdx
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) Color(0xFFF2F2F7) else Color.Transparent)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color(0xFF121212) else Color(0xFFD1D1D6),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { viewModel.answerQuestion(currentIndex, cIdx) }
                            .padding(16.dp)
                            .testTag("choice_item_$cIdx"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { viewModel.answerQuestion(currentIndex, cIdx) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = Color(0xFF121212),
                                unselectedColor = Color(0xFF444446)
                            )
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = choice,
                            fontSize = 15.sp,
                            color = Color(0xFF121212),
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { viewModel.navigateQuestion(-1) },
                enabled = currentIndex > 0,
                modifier = Modifier
                    .background(
                        if (currentIndex > 0) Color.White else Color(0xFFF2F2F7),
                        RoundedCornerShape(12.dp)
                    )
                    .border(1.dp, Color(0xFFE5E5EA), RoundedCornerShape(12.dp))
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = if (currentIndex > 0) Color(0xFF121212) else Color(0xFF8E8E93))
            }

            if (currentIndex == currentQuiz.questions.size - 1) {
                Button(
                    onClick = { viewModel.submitCompletedQuiz() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF121212)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("submit_quiz_button")
                ) {
                    Text("Submit Output", color = Color.White)
                }
            } else {
                IconButton(
                    onClick = { viewModel.navigateQuestion(1) },
                    modifier = Modifier
                        .background(Color.White, RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFFE5E5EA), RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, "Next", tint = Color(0xFF121212))
                }
            }
        }
    }
}
}
}

@Composable
fun LeaderboardsScreen(viewModel: QuizViewModel) {
    val context = LocalContext.current
    val quizzes by viewModel.filteredQuizzes.collectAsStateWithLifecycle()
    val selectedLeaderboardQuizId by viewModel.selectedLeaderboardQuizId.collectAsStateWithLifecycle()
    val scores by viewModel.leaderboardScores.collectAsStateWithLifecycle()

    var showQuizFilterMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "STANDINGS & TIE-BREAKERS",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF121212)
                )
                Text(
                    text = "Compound Real-time Ranks",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF121212)
                )
                val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
                val userClass = currentUser?.className ?: ""
                Text(
                    text = if (currentUser?.role == "admin") "Admin View: Global Standings" 
                           else if (userClass.isNotBlank()) "Filter: Locked to Class $userClass" 
                           else "Filter: General / Unassigned class users",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Button(
                onClick = {
                    val matchingTitle = if (selectedLeaderboardQuizId == "All") "All Quizzes Global Overview" else quizzes.find { it.id == selectedLeaderboardQuizId }?.title ?: "Quiz standing"
                    viewModel.exportScoresOverview(context, scores, matchingTitle)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE5E5EA)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("export_results_button")
            ) {
                Icon(Icons.Default.Share, "Export Results Overview", tint = Color(0xFF121212), modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export", color = Color(0xFF121212), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { showQuizFilterMenu = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFE5E5EA))
            ) {
                val currentSelectTitle = if (selectedLeaderboardQuizId == "All") "All Quizzes Global" else quizzes.find { it.id == selectedLeaderboardQuizId }?.title ?: "Select quiz"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(currentSelectTitle, color = Color(0xFF121212), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Default.ArrowDropDown, null, tint = Color(0xFF121212))
                }
            }

            DropdownMenu(
                expanded = showQuizFilterMenu,
                onDismissRequest = { showQuizFilterMenu = false },
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .background(Color.White)
            ) {
                DropdownMenuItem(
                    text = { Text("All Quizzes Global Board") },
                    onClick = {
                        viewModel.selectLeaderboardQuiz("All")
                        showQuizFilterMenu = false
                    }
                )
                quizzes.forEach { q ->
                    DropdownMenuItem(
                        text = { Text(q.title) },
                        onClick = {
                            viewModel.selectLeaderboardQuiz(q.id)
                            showQuizFilterMenu = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, Color(0xFFE5E5EA)),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .shadow(1.dp, RoundedCornerShape(14.dp))
        ) {
            if (scores.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Star, null, modifier = Modifier.size(48.dp), tint = Color(0xFF2C2C2E))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No standings recorded yet", fontSize = 14.sp, color = Color(0xFF121212), fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(scores) { idx, score ->
                        val rankNum = idx + 1
                        val format = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                        val submissionDateString = format.format(Date(score.createdAt))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .background(if (rankNum <= 3) Color(0xFFFAFAFB) else Color.Transparent)
                                .clip(RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .background(
                                        when (rankNum) {
                                            1 -> Color(0xFFFFD700)
                                            2 -> Color(0xFFC0C0C0)
                                            3 -> Color(0xFFCD7F32)
                                            else -> Color(0xFFF2F2F7)
                                        },
                                        shape = RoundedCornerShape(14.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$rankNum",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (rankNum <= 3) Color(0xFF121212) else Color(0xFF5A5A5C)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (score.userClassName.isNotBlank()) "${score.userDisplayName} • ${score.userClassName}" else score.userDisplayName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF121212)
                                )
                                Text(
                                    text = "Submitted: $submissionDateString",
                                    fontSize = 12.sp,
                                    color = Color(0xFF444446),
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${score.score} / ${score.totalQuestions}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF121212)
                                )
                                Text(
                                    text = "Time: ${score.timeTaken}s",
                                    fontSize = 12.sp,
                                    color = Color(0xFF121212),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (idx < scores.size - 1) {
                            HorizontalDivider(color = Color(0xFFF2F2F7), modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }
        }
    }
}
@Composable
fun AdminPanelScreen(viewModel: QuizViewModel) {
    val context = LocalContext.current
    val quizzes by viewModel.filteredQuizzes.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val users by viewModel.usersList.collectAsStateWithLifecycle()
    val allScores by viewModel.allScores.collectAsStateWithLifecycle()

    var activeAdminSubTab by remember { mutableStateOf("quiz_mgmt") } // "quiz_mgmt", "user_mgmt", "leaderboard_mgmt"
    var quizMgmtSubSection by remember { mutableStateOf("quizzes") } // "quizzes", "categories"

    var newCategoryInputText by remember { mutableStateOf("") }
    var showCategoryDialog by remember { mutableStateOf(false) }

    // User Management search & filter
    var userSearchQuery by remember { mutableStateOf("") }
    val filteredUsers = remember(users, userSearchQuery) {
        users.filter { 
            it.displayName.contains(userSearchQuery, ignoreCase = true) || 
            it.uid.contains(userSearchQuery, ignoreCase = true) 
        }
    }

    // Leaderboard Management filters
    var scoreSearchQuery by remember { mutableStateOf("") }
    var scoreQuizFilter by remember { mutableStateOf("All") }
    val filteredScores = remember(allScores, scoreSearchQuery, scoreQuizFilter) {
        allScores.filter { score ->
            val nameMatch = score.userDisplayName.contains(scoreSearchQuery, ignoreCase = true)
            val quizMatch = scoreQuizFilter == "All" || score.quizId == scoreQuizFilter
            nameMatch && quizMatch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "ADMINISTRATIVE ENGINE",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Digital Desk Configuration",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(16.dp))

        ScrollableTabRow(
            selectedTabIndex = when (activeAdminSubTab) {
                "quiz_mgmt" -> 0
                "user_mgmt" -> 1
                else -> 2
            },
            containerColor = Color.Transparent,
            edgePadding = 0.dp,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[when (activeAdminSubTab) {
                        "quiz_mgmt" -> 0
                        "user_mgmt" -> 1
                        else -> 2
                    }]),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        ) {
            Tab(
                selected = activeAdminSubTab == "quiz_mgmt",
                onClick = { activeAdminSubTab = "quiz_mgmt" },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Text("Quiz Management", modifier = Modifier.padding(vertical = 12.dp), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Tab(
                selected = activeAdminSubTab == "user_mgmt",
                onClick = { activeAdminSubTab = "user_mgmt" },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Text("User Management", modifier = Modifier.padding(vertical = 12.dp), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Tab(
                selected = activeAdminSubTab == "leaderboard_mgmt",
                onClick = { activeAdminSubTab = "leaderboard_mgmt" },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Text("Leaderboard Management", modifier = Modifier.padding(vertical = 12.dp), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when (activeAdminSubTab) {
            "quiz_mgmt" -> {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isQuizzesSelected = quizMgmtSubSection == "quizzes"
                        Surface(
                            onClick = { quizMgmtSubSection = "quizzes" },
                            color = if (isQuizzesSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.testTag("quiz_mgmt_sub_quizzes")
                        ) {
                            Text(
                                text = "Quizzes",
                                color = if (isQuizzesSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                        val isCategoriesSelected = quizMgmtSubSection == "categories"
                        Surface(
                            onClick = { quizMgmtSubSection = "categories" },
                            color = if (isCategoriesSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.testTag("quiz_mgmt_sub_categories")
                        ) {
                            Text(
                                text = "Topics & Categories",
                                color = if (isCategoriesSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                        val isClassroomsSelected = quizMgmtSubSection == "classrooms"
                        Surface(
                            onClick = { quizMgmtSubSection = "classrooms" },
                            color = if (isClassroomsSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.testTag("quiz_mgmt_sub_classrooms")
                        ) {
                            Text(
                                text = "School Classes",
                                color = if (isClassroomsSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    if (quizMgmtSubSection == "quizzes") {
                        Box(modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Registered Quizzes", 
                                        fontWeight = FontWeight.Bold, 
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Button(
                                        onClick = { viewModel.startEditingQuiz(null) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Create quiz paper",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("New Quiz", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(quizzes) { quiz ->
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = quiz.title, 
                                                            fontWeight = FontWeight.Bold, 
                                                            fontSize = 14.sp, 
                                                            maxLines = 1,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Surface(
                                                            color = if (quiz.isActive) Color(0xFFE8F5E9) else Color(0xFFFBE9E7),
                                                            shape = RoundedCornerShape(4.dp)
                                                        ) {
                                                            Text(
                                                                text = if (quiz.isActive) "Active" else "Draft",
                                                                fontSize = 10.sp,
                                                                color = if (quiz.isActive) Color(0xFF2E7D32) else Color(0xFFD84315),
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = "${quiz.category} • ${quiz.questions.size} tasks",
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                Row {
                                                    IconButton(onClick = { viewModel.startEditingQuiz(quiz) }) {
                                                        Icon(Icons.Default.Edit, "Edit info", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    IconButton(onClick = { viewModel.deleteAdminQuiz(quiz.id) }) {
                                                        Icon(Icons.Default.Delete, "Delete info", tint = Color(0xFFC62828))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (quizMgmtSubSection == "categories") {
                        Box(modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Manage Topics", 
                                        fontWeight = FontWeight.Bold, 
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    OutlinedButton(
                                        onClick = { showCategoryDialog = true },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("New Category", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(categories) { cat ->
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = cat.name, 
                                                        fontWeight = FontWeight.SemiBold, 
                                                        fontSize = 14.sp,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = if (cat.isDefault) "Default category (everyone can do)" else "Assigned by Class constraint", 
                                                        fontSize = 11.sp,
                                                        color = if (cat.isDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(onClick = { viewModel.toggleCategoryDefault(cat) }) {
                                                        Icon(
                                                            imageVector = Icons.Default.Star,
                                                            contentDescription = "Toggle default visibility status",
                                                            tint = if (cat.isDefault) Color(0xFFFBC02D) else Color.LightGray
                                                        )
                                                    }
                                                    IconButton(onClick = { viewModel.deleteCategory(cat.id) }) {
                                                        Icon(Icons.Default.Delete, "Remove topic", tint = Color(0xFFC62828))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val classrooms by viewModel.classrooms.collectAsStateWithLifecycle()
                        var showClassroomDialog by remember { mutableStateOf(false) }
                        var newClassroomInputText by remember { mutableStateOf("") }

                        Box(modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Manage Classrooms", 
                                        fontWeight = FontWeight.Bold, 
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    OutlinedButton(
                                        onClick = { showClassroomDialog = true },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("New Class", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(classrooms) { cls ->
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = cls.name, 
                                                    fontWeight = FontWeight.SemiBold, 
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                IconButton(onClick = { viewModel.deleteClassroom(cls.id) }) {
                                                    Icon(Icons.Default.Delete, "Remove classroom", tint = Color(0xFFC62828))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (showClassroomDialog) {
                            Dialog(onDismissRequest = { showClassroomDialog = false }) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "Add New Classroom", 
                                            fontWeight = FontWeight.Bold, 
                                            fontSize = 16.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        OutlinedTextField(
                                            value = newClassroomInputText,
                                            onValueChange = { newClassroomInputText = it },
                                            placeholder = { Text("Classroom title (e.g. Grade 5)", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)) },
                                            modifier = Modifier.fillMaxWidth(),
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                            )
                                        )
                                        Spacer(modifier = Modifier.height(20.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(onClick = { showClassroomDialog = false }) {
                                                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Button(
                                                onClick = {
                                                    if (newClassroomInputText.isNotBlank()) {
                                                        viewModel.createClassroom(newClassroomInputText)
                                                        newClassroomInputText = ""
                                                        showClassroomDialog = false
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                )
                                            ) {
                                                Text("Create", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            "user_mgmt" -> {
                Box(modifier = Modifier.weight(1f)) {
                    var selectedUserUids by remember { mutableStateOf(setOf<String>()) }
                    
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "User Desk Control", 
                                fontWeight = FontWeight.Bold, 
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (filteredUsers.isNotEmpty()) {
                                    val allSelected = filteredUsers.all { selectedUserUids.contains(it.uid) }
                                    TextButton(
                                        onClick = {
                                            selectedUserUids = if (allSelected) {
                                                selectedUserUids - filteredUsers.map { it.uid }.toSet()
                                            } else {
                                                selectedUserUids + filteredUsers.map { it.uid }.toSet()
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = if (allSelected) "Deselect All" else "Select All",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                
                                IconButton(onClick = { viewModel.fetchUsers() }) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh, 
                                        contentDescription = "Re-fetch participant states",
                                        tint = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = userSearchQuery,
                            onValueChange = { userSearchQuery = it },
                            placeholder = { Text("Search participants by name or UID...", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            )
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        if (selectedUserUids.isNotEmpty()) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${selectedUserUids.size} user(s) selected",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        TextButton(onClick = { selectedUserUids = emptySet() }) {
                                            Text("Clear", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    
                                    val localClassrooms by viewModel.classrooms.collectAsStateWithLifecycle()
                                    var showBulkClassDropdown by remember { mutableStateOf(false) }
                                    
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // 1. Bulk Class Assign
                                        Box {
                                            Button(
                                                onClick = { showBulkClassDropdown = true },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier.height(34.dp)
                                            ) {
                                                Icon(Icons.Default.Home, null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Assign Class", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            DropdownMenu(
                                                expanded = showBulkClassDropdown,
                                                onDismissRequest = { showBulkClassDropdown = false },
                                                modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("None (Everyone)", color = MaterialTheme.colorScheme.onSurface) },
                                                    onClick = {
                                                        viewModel.bulkUpdateUsersClass(selectedUserUids.toList(), "")
                                                        selectedUserUids = emptySet()
                                                        showBulkClassDropdown = false
                                                    }
                                                )
                                                localClassrooms.forEach { cls ->
                                                    DropdownMenuItem(
                                                        text = { Text(cls.name, color = MaterialTheme.colorScheme.onSurface) },
                                                        onClick = {
                                                            viewModel.bulkUpdateUsersClass(selectedUserUids.toList(), cls.name)
                                                            selectedUserUids = emptySet()
                                                            showBulkClassDropdown = false
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        // 2. Bulk De-assign Class
                                        Button(
                                            onClick = {
                                                viewModel.bulkUpdateUsersClass(selectedUserUids.toList(), "")
                                                selectedUserUids = emptySet()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) {
                                            Icon(Icons.Default.Clear, null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Remove Class", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }

                                        // 3. Bulk Activate
                                        Button(
                                            onClick = {
                                                viewModel.bulkUpdateUsersStatus(selectedUserUids.toList(), "active")
                                                selectedUserUids = emptySet()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) {
                                            Icon(Icons.Default.Check, null, modifier = Modifier.size(14.dp), tint = Color.White)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Activate", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        }

                                        // 4. Bulk Deactivate
                                        Button(
                                            onClick = {
                                                viewModel.bulkUpdateUsersStatus(selectedUserUids.toList(), "deactivated")
                                                selectedUserUids = emptySet()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE65100)),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) {
                                            Icon(Icons.Default.Warning, null, modifier = Modifier.size(14.dp), tint = Color.White)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Deactivate", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        }

                                        // 5. Bulk Delete
                                        Button(
                                            onClick = {
                                                viewModel.bulkDeleteUsers(selectedUserUids.toList())
                                                selectedUserUids = emptySet()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Delete", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(filteredUsers) { user ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth().testTag("user_row_${user.uid}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val isUserSelected = selectedUserUids.contains(user.uid)
                                            Box(
                                                modifier = Modifier
                                                    .padding(end = 12.dp)
                                                    .size(24.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(if (isUserSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                                    .border(1.5.dp, if (isUserSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                                                    .clickable {
                                                        selectedUserUids = if (isUserSelected) {
                                                            selectedUserUids - user.uid
                                                        } else {
                                                            selectedUserUids + user.uid
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isUserSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = "Selected",
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }

                                            Column {
                                                Text(
                                                    text = user.displayName, 
                                                    fontWeight = FontWeight.Bold, 
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Class: ${user.className.ifBlank { "None (Everyone)" }}",
                                                    fontSize = 11.sp, 
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                var showUserClassDropdown by remember { mutableStateOf(false) }
                                                val classrooms by viewModel.classrooms.collectAsStateWithLifecycle()
                                                Box {
                                                    Text(
                                                        text = "Change Class",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.clickable { showUserClassDropdown = true }.padding(vertical = 4.dp)
                                                    )
                                                    DropdownMenu(
                                                        expanded = showUserClassDropdown,
                                                        onDismissRequest = { showUserClassDropdown = false },
                                                        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                                                    ) {
                                                        DropdownMenuItem(
                                                            text = { Text("None (Everyone)", color = MaterialTheme.colorScheme.onSurface) },
                                                            onClick = {
                                                                viewModel.updateUserClass(user.uid, "")
                                                                showUserClassDropdown = false
                                                            }
                                                        )
                                                        classrooms.forEach { cls ->
                                                            DropdownMenuItem(
                                                                text = { Text(cls.name, color = MaterialTheme.colorScheme.onSurface) },
                                                                onClick = {
                                                                    viewModel.updateUserClass(user.uid, cls.name)
                                                                    showUserClassDropdown = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                                Surface(
                                                    color = if (user.role == "admin") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text(
                                                        text = user.role.uppercase(),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (user.role == "admin") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        val isActive = user.status == "active"
                                        Button(
                                            onClick = { viewModel.toggleUserDeactivation(user) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isActive) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                                                contentColor = if (isActive) Color.White else MaterialTheme.colorScheme.onError
                                            ),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.height(36.dp)
                                        ) {
                                            Text(
                                                text = if (isActive) "Active" else "Deactivated",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            "leaderboard_mgmt" -> {
                Box(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = "Score & Record Moderation", 
                            fontWeight = FontWeight.Bold, 
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = scoreSearchQuery,
                                onValueChange = { scoreSearchQuery = it },
                                placeholder = { Text("Search by name...", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )

                            var expandedQuizFilterMenu by remember { mutableStateOf(false) }
                            Box {
                                OutlinedButton(
                                    onClick = { expandedQuizFilterMenu = true },
                                    modifier = Modifier.height(56.dp),
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Text(
                                        text = if (scoreQuizFilter == "All") "All Quizzes" else quizzes.find { it.id == scoreQuizFilter }?.title ?: "Filtered",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(Icons.Default.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurface)
                                }
                                DropdownMenu(
                                    expanded = expandedQuizFilterMenu,
                                    onDismissRequest = { expandedQuizFilterMenu = false },
                                    modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("All Quizzes", color = MaterialTheme.colorScheme.onSurface) },
                                        onClick = {
                                            scoreQuizFilter = "All"
                                            expandedQuizFilterMenu = false
                                        }
                                    )
                                    quizzes.forEach { q ->
                                        DropdownMenuItem(
                                            text = { Text(q.title, color = MaterialTheme.colorScheme.onSurface) },
                                            onClick = {
                                                scoreQuizFilter = q.id
                                                expandedQuizFilterMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Global Sweeper Action", 
                                        fontWeight = FontWeight.Bold, 
                                        fontSize = 13.sp, 
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = "Deletes all recorded user standings in database.", 
                                        fontSize = 10.sp, 
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Button(
                                    onClick = {
                                        viewModel.sweepScores("All", null)
                                        Toast.makeText(context, "Leaderboards swept globally", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text("Clear All", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            if (filteredScores.isEmpty()) {
                                item {
                                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Text("No performance score records found.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            } else {
                                items(filteredScores) { score ->
                                    val formattedDate = try {
                                        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                                            .format(java.util.Date(score.createdAt))
                                    } catch (e: Exception) {
                                        "Recently"
                                    }
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = score.userDisplayName,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 15.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Quiz: ${score.quizTitle}", fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "Time taken: ${score.timeTaken}s • $formattedDate", fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                                )
                                            }

                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = "${score.score} / ${score.totalQuestions}",
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 15.sp,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "${if (score.totalQuestions > 0) (score.score * 100 / score.totalQuestions) else 0}% accuracy",
                                                        fontSize = 12.sp,
                                                        color = Color(0xFF2E7D32),
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                IconButton(onClick = { 
                                                    viewModel.deleteScore(score.id)
                                                    Toast.makeText(context, "Score deleted", Toast.LENGTH_SHORT).show()
                                                }) {
                                                    Icon(Icons.Default.Delete, "Remove Score", tint = Color(0xFFC62828), modifier = Modifier.size(20.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCategoryDialog) {
        Dialog(onDismissRequest = { showCategoryDialog = false }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Add New Topic Category", 
                        fontWeight = FontWeight.Bold, 
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = newCategoryInputText,
                        onValueChange = { newCategoryInputText = it },
                        placeholder = { Text("Category name", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showCategoryDialog = false }) {
                            Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = {
                                if (newCategoryInputText.isNotBlank()) {
                                    viewModel.createCategory(newCategoryInputText)
                                    newCategoryInputText = ""
                                    showCategoryDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Create", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizCreatorScreen(viewModel: QuizViewModel) {
    val quiz by viewModel.editingQuiz.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    var dropdownExpanded by remember { mutableStateOf(false) }
    var isCsvImportExpanded by remember { mutableStateOf(false) }
    var csvText by remember { mutableStateOf("") }
    var csvImportError by remember { mutableStateOf<String?>(null) }
    var csvImportSuccess by remember { mutableStateOf<String?>(null) }

    val imageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            viewModel.uploadSponsorImage(uri)
        }
    }

    val currentQuiz = quiz
    if (currentQuiz != null) {
        Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Modify Quiz Paper", 
                fontWeight = FontWeight.Bold, 
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row {
                TextButton(onClick = { viewModel.discardEditingQuiz() }) {
                    Text("Cancel", color = Color(0xFFC62828))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { viewModel.saveEditingQuiz() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                OutlinedTextField(
                    value = currentQuiz.title,
                    onValueChange = { t -> viewModel.updateEditingQuiz { it.copy(title = t) } },
                    label = { Text("Quiz Title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            item {
                OutlinedTextField(
                    value = currentQuiz.description,
                    onValueChange = { d -> viewModel.updateEditingQuiz { it.copy(description = d) } },
                    label = { Text("Quiz Description") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = currentQuiz.timeLimit.toString(),
                        onValueChange = { sec ->
                            viewModel.updateEditingQuiz { it.copy(timeLimit = sec.toLongOrNull() ?: 600) }
                        },
                        label = { Text("Duration (secs)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { viewModel.updateEditingQuiz { it.copy(isActive = !it.isActive) } },
                        color = if (currentQuiz.isActive) Color(0xFFE8F5E9) else Color(0xFFFBE9E7)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (currentQuiz.isActive) "State: Active" else "State: Draft",
                                fontWeight = FontWeight.Bold,
                                color = if (currentQuiz.isActive) Color(0xFF2E7D32) else Color(0xFFD84315),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { dropdownExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = currentQuiz.category.ifBlank { "Select Category Topic" }, 
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(Icons.Default.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurface)
                        }
                    }

                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false },
                        modifier = Modifier.fillMaxWidth(0.9f).background(MaterialTheme.colorScheme.surface)
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name, color = MaterialTheme.colorScheme.onSurface) },
                                onClick = {
                                    viewModel.updateEditingQuiz { it.copy(category = cat.name) }
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            item {
                var classExpanded by remember { mutableStateOf(false) }
                val classrooms by viewModel.classrooms.collectAsStateWithLifecycle()
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { classExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (currentQuiz.targetClass.isBlank()) "Class Target: Everyone / General" else "Class Target: ${currentQuiz.targetClass}", 
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(Icons.Default.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurface)
                        }
                    }

                    DropdownMenu(
                        expanded = classExpanded,
                        onDismissRequest = { classExpanded = false },
                        modifier = Modifier.fillMaxWidth(0.9f).background(MaterialTheme.colorScheme.surface)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Everyone / General", color = MaterialTheme.colorScheme.onSurface) },
                            onClick = {
                                viewModel.updateEditingQuiz { it.copy(targetClass = "") }
                                classExpanded = false
                            }
                        )
                        classrooms.forEach { cls ->
                            DropdownMenuItem(
                                text = { Text(cls.name, color = MaterialTheme.colorScheme.onSurface) },
                                onClick = {
                                    viewModel.updateEditingQuiz { it.copy(targetClass = cls.name) }
                                    classExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Optional Quiz Sponsor",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (currentQuiz.sponsorImageUrl.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = currentQuiz.sponsorImageUrl,
                                    contentDescription = "Sponsor Image Preview",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                                )
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { imageLauncher.launch("image/*") },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("Change", fontSize = 11.sp, color = Color.White)
                                    }
                                    Button(
                                        onClick = { viewModel.removeSponsorImage() },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("Remove", fontSize = 11.sp, color = Color.White)
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                    .clickable { imageLauncher.launch("image/*") },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(12.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Upload Image Icon",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Upload Sponsor Logo / Image",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Tap to choose from gallery",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = currentQuiz.sponsorDescription,
                            onValueChange = { desc -> viewModel.updateEditingQuiz { it.copy(sponsorDescription = desc) } },
                            label = { Text("Sponsor Description") },
                            placeholder = { Text("e.g. Sponsored by our design research labs...") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isCsvImportExpanded = !isCsvImportExpanded }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.List,
                                    contentDescription = "CSV icon",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Bulk Import via CSV",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = if (isCsvImportExpanded) "Hide" else "Show Console",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        if (isCsvImportExpanded) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Paste CSV formatted questions. Format per line:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Question text, Choice A, Choice B, Choice C, Choice D, Correct Answer Index (0 to 3), Optional Explanation\n\n" +
                                        "Example:\n" +
                                        "\"What is Android's language?\",Kotlin,Java,Swift,Python,0,Kotlin is the preferred language.\n" +
                                        "\"Is Compose modern?\",Yes,No,Maybe,None,0,Compose is Jetpack's modern toolkit.",
                                fontSize = 10.sp,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 14.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = csvText,
                                onValueChange = { 
                                    csvText = it
                                    csvImportError = null
                                    csvImportSuccess = null
                                },
                                placeholder = {
                                    Text("Paste CSV lines here...", fontSize = 12.sp)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )

                            if (csvImportError != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = csvImportError ?: "",
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (csvImportSuccess != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = csvImportSuccess ?: "",
                                    color = Color(0xFF2E7D32),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    if (csvText.isBlank()) {
                                        csvImportError = "Please enter some CSV text to import."
                                        return@Button
                                    }
                                    try {
                                        val lines = csvText.split("\n")
                                        val parsedQuestions = mutableListOf<Question>()
                                        var successCount = 0
                                        var skipCount = 0

                                        lines.forEach { line ->
                                            val trimmedLine = line.trim()
                                            if (trimmedLine.isNotBlank()) {
                                                // Parser function to handle quotes/commas safely
                                                fun parseLine(l: String): List<String> {
                                                    val res = mutableListOf<String>()
                                                    var cur = StringBuilder()
                                                    var inQ = false
                                                    var i = 0
                                                    while (i < l.length) {
                                                        val char = l[i]
                                                        if (char == '\"') {
                                                            inQ = !inQ
                                                        } else if (char == ',' && !inQ) {
                                                            res.add(cur.toString().trim())
                                                            cur = StringBuilder()
                                                        } else {
                                                            cur.append(char)
                                                        }
                                                        i++
                                                    }
                                                    res.add(cur.toString().trim())
                                                    return res.map { it.removeSurrounding("\"").trim() }
                                                }

                                                val parts = parseLine(trimmedLine)
                                                if (parts.size >= 6) {
                                                    val qText = parts[0]
                                                    val c0 = parts[1]
                                                    val c1 = parts[2]
                                                    val c2 = parts[3]
                                                    val c3 = parts[4]
                                                    val correctIdx = parts[5].toIntOrNull() ?: 0
                                                    val expl = if (parts.size >= 7) parts[6] else ""

                                                    if (qText.isNotBlank()) {
                                                        parsedQuestions.add(
                                                            Question(
                                                                id = java.util.UUID.randomUUID().toString(),
                                                                text = qText,
                                                                choices = listOf(c0, c1, c2, c3),
                                                                correctAnswerIndex = correctIdx.coerceIn(0, 3),
                                                                explanation = expl
                                                            )
                                                        )
                                                        successCount++
                                                    } else {
                                                        skipCount++
                                                    }
                                                } else {
                                                    skipCount++
                                                }
                                            }
                                        }

                                        if (parsedQuestions.isNotEmpty()) {
                                            viewModel.updateEditingQuiz { q ->
                                                q.copy(questions = q.questions + parsedQuestions)
                                            }
                                            csvImportSuccess = "Successfully imported $successCount questions!"
                                            if (skipCount > 0) {
                                                csvImportSuccess += " (skipped $skipCount invalid line[s])"
                                            }
                                            csvText = ""
                                            csvImportError = null
                                        } else {
                                            csvImportError = "No valid questions were parsed. Double check comma count (requires at least 6 fields)."
                                        }
                                    } catch (e: Exception) {
                                        csvImportError = "Error parsing CSV: ${e.localizedMessage}"
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Import CSV Questions", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            item {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quiz Questions (${currentQuiz.questions.size})", 
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Button(
                        onClick = {
                            viewModel.updateEditingQuiz { q ->
                                q.copy(questions = q.questions + Question(id = java.util.UUID.randomUUID().toString(), text = "New Question", choices = listOf("Choice A", "Choice B", "Choice C", "Choice D")))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Add Task", fontWeight = FontWeight.Bold)
                    }
                }
            }

            itemsIndexed(currentQuiz.questions) { index, question ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Task ${index + 1}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            IconButton(
                                onClick = {
                                    viewModel.updateEditingQuiz { q ->
                                        q.copy(questions = q.questions.filterIndexed { idx, _ -> idx != index })
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Delete, "Remove task", tint = Color(0xFFC62828), modifier = Modifier.size(18.dp))
                            }
                        }

                        OutlinedTextField(
                            value = question.text,
                            onValueChange = { text ->
                                viewModel.updateEditingQuiz { q ->
                                    val mapped = q.questions.mapIndexed { idx, item ->
                                        if (idx == index) item.copy(text = text) else item
                                    }
                                    q.copy(questions = mapped)
                                }
                            },
                            label = { Text("Task Description") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text("Response Choices", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        question.choices.forEachIndexed { cIdx, choice ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = question.correctAnswerIndex == cIdx,
                                    onClick = {
                                        viewModel.updateEditingQuiz { q ->
                                            val mapped = q.questions.mapIndexed { idx, item ->
                                                if (idx == index) item.copy(correctAnswerIndex = cIdx) else item
                                            }
                                            q.copy(questions = mapped)
                                        }
                                    },
                                    colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                                )
                                OutlinedTextField(
                                    value = choice,
                                    onValueChange = { valTxt ->
                                        viewModel.updateEditingQuiz { q ->
                                            val mapped = q.questions.mapIndexed { idx, item ->
                                                if (idx == index) {
                                                    val choicesMapped = item.choices.mapIndexed { cIndex, c ->
                                                        if (cIndex == cIdx) valTxt else c
                                                    }
                                                    item.copy(choices = choicesMapped)
                                                } else item
                                            }
                                            q.copy(questions = mapped)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = question.explanation,
                            onValueChange = { expl ->
                                viewModel.updateEditingQuiz { q ->
                                    val mapped = q.questions.mapIndexed { idx, item ->
                                        if (idx == index) item.copy(explanation = expl) else item
                                    }
                                    q.copy(questions = mapped)
                                }
                            },
                            label = { Text("Accessibility explanation / rationale") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        viewModel.updateEditingQuiz { q ->
                            q.copy(questions = q.questions + Question(id = java.util.UUID.randomUUID().toString(), text = "New Question", choices = listOf("Choice A", "Choice B", "Choice C", "Choice D")))
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add task dynamic bottom",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add Task / Question", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
}

@Composable
fun LoginScreen(
    classrooms: List<com.example.model.Classroom>,
    onGoogleLogin: (String, String) -> Unit,
    onGuestLogin: (String, String) -> Unit,
    onDismiss: (() -> Unit)? = null
) {
    var guestNickname by remember { mutableStateOf("") }
    var selectedClassName by remember { mutableStateOf("") }
    var expandedGoogleMockDialog by remember { mutableStateOf(false) }

    var isSigningIn by remember { mutableStateOf(false) }
    var selectedSigningEmail by remember { mutableStateOf("") }
    var isCustomEmailInputVisible by remember { mutableStateOf(false) }
    var customEmailInput by remember { mutableStateOf("") }

    LaunchedEffect(isSigningIn) {
        if (isSigningIn) {
            kotlinx.coroutines.delay(1500)
            onGoogleLogin(selectedSigningEmail, selectedClassName)
            isSigningIn = false
            expandedGoogleMockDialog = false
            isCustomEmailInputVisible = false
        }
    }

    Box(
        modifier = if (onDismiss == null) {
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp)
        } else {
            Modifier
                .wrapContentSize()
                .padding(16.dp)
        },
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (onDismiss == null) 4.dp else 16.dp,
                    shape = RoundedCornerShape(24.dp)
                )
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Dismiss Button (Top Right corner)
                if (onDismiss != null) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .testTag("dismiss_login_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Login Screen",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Modern styled logo badge
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                    )
                                ),
                                RoundedCornerShape(18.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Done,
                            contentDescription = "Logo",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "Digital Home Quiz Tool",
                        fontWeight = FontWeight.Black,
                        fontSize = 24.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        letterSpacing = (-0.5).sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Access live evaluations and track your class scoreboard ranks",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    // Classroom selector
                    var dropdownExpanded by remember { mutableStateOf(false) }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = "Assigned Class (Optional)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
                                .clickable { dropdownExpanded = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Home,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = selectedClassName.ifBlank { "Select Classroom (Everyone/None)" },
                                        fontSize = 13.sp,
                                        color = if (selectedClassName.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "Expand classes menu",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = dropdownExpanded,
                                onDismissRequest = { dropdownExpanded = false },
                                modifier = Modifier
                                    .fillMaxWidth(0.85f)
                                    .background(MaterialTheme.colorScheme.surface)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Everyone (No Specific Class)", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium) },
                                    leadingIcon = { Icon(Icons.Default.Star, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) },
                                    onClick = {
                                        selectedClassName = ""
                                        dropdownExpanded = false
                                    }
                                )
                                classrooms.forEach { cls ->
                                    DropdownMenuItem(
                                        text = { Text(cls.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium) },
                                        leadingIcon = { Icon(Icons.Default.Home, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) },
                                        onClick = {
                                            selectedClassName = cls.name
                                            dropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Professional styled Google Login Button
                    Button(
                        onClick = { expandedGoogleMockDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("login_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp, pressedElevation = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBox,
                            contentDescription = "Security Keys Sign In",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Sign in with Google SSO",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )
                        Text(
                            text = "OR ENTER QUICK AS GUEST",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(horizontal = 14.dp),
                            letterSpacing = 0.5.sp
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Guest interactive text field
                    OutlinedTextField(
                        value = guestNickname,
                        onValueChange = { guestNickname = it },
                        placeholder = {
                            Text(
                                text = "Choose a display name",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.1f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.1f)
                        )
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Secondary outline Button
                    OutlinedButton(
                        onClick = { onGuestLogin(guestNickname, selectedClassName) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("guest_login_button"),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Start Browsing as Guest",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    if (expandedGoogleMockDialog) {
        Dialog(
            onDismissRequest = { 
                if (!isSigningIn) expandedGoogleMockDialog = false 
            }
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .shadow(16.dp, RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isSigningIn) {
                        // Secure Loading connection view
                        Spacer(modifier = Modifier.height(24.dp))
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("G", color = Color(0xFF4285F4), fontWeight = FontWeight.Black, fontSize = 24.sp)
                            Text("o", color = Color(0xFFEA4335), fontWeight = FontWeight.Black, fontSize = 24.sp)
                            Text("o", color = Color(0xFFFBBC05), fontWeight = FontWeight.Black, fontSize = 24.sp)
                            Text("g", color = Color(0xFF4285F4), fontWeight = FontWeight.Black, fontSize = 24.sp)
                            Text("l", color = Color(0xFF34A853), fontWeight = FontWeight.Black, fontSize = 24.sp)
                            Text("e", color = Color(0xFFEA4335), fontWeight = FontWeight.Black, fontSize = 24.sp)
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 3.5.dp,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "Securing OAuth connection...",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Signing in as $selectedSigningEmail",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Verified secure session",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    } else {
                        // Google Brand Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("G", color = Color(0xFF4285F4), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                                Text("o", color = Color(0xFFEA4335), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                                Text("o", color = Color(0xFFFBBC05), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                                Text("g", color = Color(0xFF4285F4), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                                Text("l", color = Color(0xFF34A853), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                                Text("e", color = Color(0xFFEA4335), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                            }
                            
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Verified Identity Service",
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                text = "Choose an account",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 22.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                letterSpacing = (-0.5).sp
                            )
                            Text(
                                text = "to continue to Digital Home Quiz App",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        if (!isCustomEmailInputVisible) {
                            // Primary User Account option (Dynamic Gmail account of the prompt environment)
                            Surface(
                                onClick = {
                                    selectedSigningEmail = "shaibu5278@gmail.com"
                                    isSigningIn = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Custom user letter avatar badge
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .background(Color(0xFFE2F0D9), RoundedCornerShape(20.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "S",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp,
                                            color = Color(0xFF385723)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Shaibu",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "shaibu5278@gmail.com",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Icon(
                                        imageVector = Icons.Default.Done,
                                        contentDescription = "Active user credential",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Secondary Account Selector for testing purposes or other profiles
                            Surface(
                                onClick = {
                                    isCustomEmailInputVisible = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                                color = Color.Transparent,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Text(
                                        text = "Use another test account",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        } else {
                            // Expandable interactive type-in field (So they can login with administrative override "admin@gmail.com")
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Enter Google testing email",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )

                                OutlinedTextField(
                                    value = customEmailInput,
                                    onValueChange = { customEmailInput = it },
                                    placeholder = { 
                                        Text(
                                            text = "e.g., admin@digitalhome.com",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                            fontSize = 13.sp
                                        ) 
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.1f),
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.1f)
                                    )
                                )

                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Tip: Type 'admin' anywhere to gain full global privileges",
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { isCustomEmailInputVisible = false }
                                    ) {
                                        Text("Back", fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            selectedSigningEmail = customEmailInput.ifBlank { "testuser@gmail.com" }
                                            isSigningIn = true
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                    ) {
                                        Text("Continue", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // Professional terms footer
                        Text(
                            text = "To continue, Google will share your name, email address, profile picture preference, and language selection with Digital Home. See our Privacy Policy and Terms of Services.",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            textAlign = TextAlign.Start,
                            lineHeight = 14.sp
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { expandedGoogleMockDialog = false },
                            ) {
                                Text(
                                    text = "Cancel",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }
}
