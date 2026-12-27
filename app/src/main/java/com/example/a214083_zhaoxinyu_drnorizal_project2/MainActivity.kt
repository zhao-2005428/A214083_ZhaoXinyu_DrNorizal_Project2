package com.example.a214083_zhaoxinyu_drnorizal_project2

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// ⚠️ 记得导入你的 Theme，例如：
import com.example.a214083_zhaoxinyu_drnorizal_project2.ui.theme.Lab3Theme
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.text.insert

// ==========================================
// 1. ViewModel & Data Class
// ==========================================
data class StudyCardItem(val title: String, val subject: String, val hours: Int, val notes: String)

class LearnSphereViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: StudyCardRepository

    // 从 Room 数据库持续监听数据流，并转换为 StateFlow 供原有 UI 使用
    val cardList: StateFlow<List<StudyCardEntity>>

    init {
        val dao = LearnSphereDatabase.getDatabase(application).studyCardDao()
        repository = StudyCardRepository(dao)
        cardList = repository.allCards.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
    }

    // 通过协程向 Room 数据库写入新卡片
    fun addCard(title: String, subject: String, hours: Int, notes: String) {
        viewModelScope.launch {
            repository.insert(
                StudyCardEntity(
                    title = title,
                    subject = subject,
                    hours = hours,
                    notes = notes
                )
            )
        }
    }

    // ===== Project 2 新增：Firebase Cloud & Web API =====
    private val cloudRepository = CloudRepository()

    private val _communityCards = kotlinx.coroutines.flow.MutableStateFlow<List<CommunityCard>>(emptyList())
    val communityCards: kotlinx.coroutines.flow.StateFlow<List<CommunityCard>> = _communityCards

    private val _dictionaryResult = kotlinx.coroutines.flow.MutableStateFlow<DictionaryEntry?>(null)
    val dictionaryResult: kotlinx.coroutines.flow.StateFlow<DictionaryEntry?> = _dictionaryResult

    private val _isApiLoading = kotlinx.coroutines.flow.MutableStateFlow(false)
    val isApiLoading: kotlinx.coroutines.flow.StateFlow<Boolean> = _isApiLoading

    private val _apiError = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val apiError: kotlinx.coroutines.flow.StateFlow<String?> = _apiError

    private val _cloudStatus = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val cloudStatus: kotlinx.coroutines.flow.StateFlow<String?> = _cloudStatus

    init {
        cloudRepository.listenToCommunityCards { cards ->
            _communityCards.value = cards
        }
    }

    fun searchWordOnline(word: String) {
        viewModelScope.launch {
            _isApiLoading.value = true
            _apiError.value = null
            _cloudStatus.value = null
            try {
                val response = DictionaryRetrofit.api.getWordDefinition(word)
                _dictionaryResult.value = response.firstOrNull()
            } catch (e: Exception) {
                _dictionaryResult.value = null
                _apiError.value = "Word not found or network error: ${e.message}"
            } finally {
                _isApiLoading.value = false
            }
        }
    }

    fun shareCardToCloud(title: String, subject: String, hours: Int, notes: String) {
        val card = CommunityCard(
            title = title,
            subject = subject,
            hours = hours,
            notes = notes
        )
        cloudRepository.uploadCard(
            card = card,
            onSuccess = { _cloudStatus.value = "Synced '$title' to Firebase Firestore!" },
            onError = { err -> _cloudStatus.value = "Cloud error: $err" }
        )
    }

    fun setStatusMessage(msg: String) {
        _cloudStatus.value = msg
    }
}

// ==========================================
// 2. MainActivity 入口
// ==========================================
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Lab3Theme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    LearnSphereProject1App()
                }
            }
        }
    }
}

// ==========================================
// 3. 全局导航与 Scaffold
// ==========================================
@Composable
fun LearnSphereProject1App(
    viewModel: LearnSphereViewModel = viewModel(),
    navController: NavHostController = rememberNavController()
) {
    // 统一的平级页面跳转逻辑：避免页面互相叠加，实现直接切换
    val navigateToTopLevel = { route: String ->
        navController.navigate(route) {
            popUpTo("home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = { GlobalBottomNavigationBar(navController, navigateToTopLevel) }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("home") { HomeScreen(navController, navigateToTopLevel) } // 传入同样的导航逻辑
            composable("create") { CreateCardScreen(navController, viewModel) }
            composable("library") { LibraryListScreen(navController, viewModel) }
            composable("stats") { StudyStatsScreen(navController, viewModel) }
            composable("detail/{title}/{subject}/{hours}/{notes}") { backStackEntry ->
                val title = backStackEntry.arguments?.getString("title") ?: ""
                val subject = backStackEntry.arguments?.getString("subject") ?: ""
                val hours = backStackEntry.arguments?.getString("hours") ?: "0"
                val notes = backStackEntry.arguments?.getString("notes") ?: ""
                CardDetailScreen(navController, title, subject, hours, notes)
            }

            composable("dictionary") {
                DictionaryScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("community") {
                CommunitySensorScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

// ==========================================
// 4. 全局底部导航栏 (带状态高亮)
// ==========================================
@Composable
fun GlobalBottomNavigationBar(navController: NavHostController, onNavigateTopLevel: (String) -> Unit) {
    // 监听当前的路由状态
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    // 获取当前的路由名（如果是 detail 这种带参数的，截取斜杠前面的部分）
    val currentRoute = navBackStackEntry?.destination?.route?.substringBefore("/") ?: "home"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavButton(
            iconResId = R.drawable.outline_home_26,
            label = "Home",
            isSelected = currentRoute == "home", // 判断是否高亮
            modifier = Modifier.weight(1f)
        ) { onNavigateTopLevel("home") }

        NavButton(
            iconResId = R.drawable.office_idea_bulb_solution_business_2_svgrepo_com,
            label = "Stats",
            isSelected = currentRoute == "stats",
            modifier = Modifier.weight(1f)
        ) { onNavigateTopLevel("stats") }

        NavButton(
            iconResId = R.drawable.outline_post_add_27,
            label = "Add",
            isSelected = currentRoute == "create",
            modifier = Modifier.weight(1f)
        ) { onNavigateTopLevel("create") }

        NavButton(
            iconResId = R.drawable.outline_local_library_29,
            label = "Library",
            isSelected = currentRoute == "library" || currentRoute == "detail", // 在详情页也高亮 Library
            modifier = Modifier.weight(1f)
        ) { onNavigateTopLevel("library") }

        // Profile 目前挂载到 stats 页面做占位，实际中可独立
        NavButton(
            iconResId = R.drawable.outline_person_25,
            label = "Profile",
            isSelected = false,
            modifier = Modifier.weight(1f)
        ) { onNavigateTopLevel("stats") }
    }
}

// ==========================================
// 页面 1: Home Menu (修复卡片跳转)
// ==========================================
@Composable
fun HomeScreen(navController: NavHostController, onNavigateTopLevel: (String) -> Unit) {
    var searchQuery by remember { mutableStateOf("") }
    var submittedQuery by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("LearnSphere", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text("Matric: A214083", fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                }
                Image(painter = painterResource(id = R.drawable.baseline_circle_notifications_28), contentDescription = "Notification", modifier = Modifier.size(24.dp), colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary))
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextField(
                    value = searchQuery, onValueChange = { searchQuery = it },
                    placeholder = { Text("Search flashcards...", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), fontSize = 14.sp) },
                    modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(12.dp),
                    colors = TextFieldDefaults.colors(focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                    singleLine = true
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { if (searchQuery.isBlank()) { errorMessage = "Please enter something!"; submittedQuery = "" } else { errorMessage = ""; submittedQuery = searchQuery } },
                    modifier = Modifier.height(52.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) { Text("Search", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold) }
            }
            if (errorMessage.isNotEmpty()) Text(text = errorMessage, color = MaterialTheme.colorScheme.error, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            else if (submittedQuery.isNotEmpty()) Text(text = "Showing results for: $submittedQuery", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
        }

        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f).padding(16.dp)) {
            item {
                Text("Getting Started", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(bottom = 12.dp))
                // ⚠️ 这里修改了跳转，直接调用平级切换逻辑 onNavigateTopLevel
                WideActionCard("Create Vocabulary Card", "Build your own learning deck. Tap 'Go' to start adding!", R.drawable.create_svgrepo_com) { onNavigateTopLevel("create") }
                Spacer(modifier = Modifier.height(8.dp))
                // ⚠️ 这里修改了跳转，直接调用平级切换逻辑 onNavigateTopLevel
                WideActionCard("View Study Library", "Review all your saved flashcards and check details.", R.drawable.outline_search_24) { onNavigateTopLevel("library") }
                Spacer(modifier = Modifier.height(20.dp))
                Text("Browse by Subject", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(bottom = 12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GridSubjectCard("Literacy", R.drawable.literacy_3_svgrepo_com, Modifier.weight(1f))
                    GridSubjectCard("Science", R.drawable.science_book_open_book_svgrepo_com, Modifier.weight(1f))
                    GridSubjectCard("Arts", R.drawable.arts_and_crafts_svgrepo_com, Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GridSubjectCard("Math", R.drawable.maths_technology_svgrepo_com, Modifier.weight(1f))
                    GridSubjectCard("Social", R.drawable.social_sciences_faculty_svgrepo_com, Modifier.weight(1f))
                    Box(modifier = Modifier.weight(1f))
                }

                Button(
                    onClick = { navController.navigate("dictionary") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Live Dictionary (Web API)")
                }

                OutlinedButton(
                    onClick = { navController.navigate("community") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Community Hub & Shake Sensor")
                }
            }
        }
    }
}

// ==========================================
// 页面 2: Form Input
// ==========================================
@Composable
fun CreateCardScreen(navController: NavHostController, viewModel: LearnSphereViewModel) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Create New Flashcard", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Topic Title") }, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject (e.g. Math, Science)") }, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = hours, onValueChange = { hours = it }, label = { Text("Target Study Hours (Number)") }, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Key Notes / Definition") }, modifier = Modifier.fillMaxWidth())

        Spacer(modifier = Modifier.height(24.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = { navController.popBackStack() }) { Text("Cancel") }
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val h = hours.toIntOrNull() ?: 1
                        viewModel.addCard(title, subject.ifBlank { "General" }, h, notes.ifBlank { "No notes provided." })
                        // 提交后清除返回栈回到 library，不再叠层
                        navController.navigate("library") {
                            popUpTo("home")
                            launchSingleTop = true
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("Save Flashcard", color = MaterialTheme.colorScheme.onPrimary) }
        }
    }
}

// ==========================================
// 页面 3: Summary List
// ==========================================
@Composable
fun LibraryListScreen(navController: NavHostController, viewModel: LearnSphereViewModel) {
    val cardList by viewModel.cardList.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("My Flashcard Library", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text("Tap any card to view full details", fontSize = 14.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(cardList) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable {
                        navController.navigate("detail/${item.title}/${item.subject}/${item.hours}/${item.notes}")
                    },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(item.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text("Subject: ${item.subject}  |  Goal: ${item.hours} hrs", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ==========================================
// 页面 4: Calculation / Processing
// ==========================================
@Composable
fun StudyStatsScreen(navController: NavHostController, viewModel: LearnSphereViewModel) {
    val cardList by viewModel.cardList.collectAsState()
    val totalCards = cardList.size
    val totalHours = cardList.sumOf { it.hours }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("SDG 4 Learning Progress", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(24.dp))
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Total Flashcards Created: $totalCards", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(12.dp))
                Text("Total Planned Study Hours: $totalHours hrs", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

// ==========================================
// 页面 5: Item Detail
// ==========================================
@Composable
fun CardDetailScreen(navController: NavHostController, title: String, subject: String, hours: String, notes: String) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Flashcard Details", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(24.dp))
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Category: $subject", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Planned Duration: $hours hours", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Divider(modifier = Modifier.padding(vertical = 12.dp))
                Text("Study Notes:", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(notes, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = { navController.popBackStack() }, modifier = Modifier.fillMaxWidth()) {
            Text("Back to Library")
        }
    }
}

// ==========================================
// UI 组件
// ==========================================
@Composable
fun WideActionCard(title: String, details: String, iconResId: Int, onActionClick: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }.animateContentSize(),
        shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painter = painterResource(id = iconResId), contentDescription = null, modifier = Modifier.size(32.dp), colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary))
                Spacer(modifier = Modifier.width(16.dp))
                Text(text = title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                TextButton(onClick = onActionClick) { Text("Open", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
            }
            if (expanded) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = details, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
fun GridSubjectCard(title: String, iconResId: Int, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Image(painter = painterResource(id = iconResId), contentDescription = title, modifier = Modifier.size(36.dp), colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurfaceVariant))
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ⚠️ 添加了 isSelected 参数，用于控制选中高亮状态
@Composable
fun NavButton(iconResId: Int, label: String, isSelected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // 选中时为 Primary 亮色，未选中时为灰暗色
    val color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)

    Column(modifier = modifier.clickable { onClick() }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Image(painter = painterResource(id = iconResId), contentDescription = label, modifier = Modifier.size(24.dp), contentScale = ContentScale.Fit, colorFilter = ColorFilter.tint(color))
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            color = color,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal // 选中时文字加粗
        )
    }
}