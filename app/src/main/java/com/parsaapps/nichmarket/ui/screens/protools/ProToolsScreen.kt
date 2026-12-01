package com.parsaapps.nichmarket.ui.screens.protools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.parsaapps.nichmarket.Graph
import com.parsaapps.nichmarket.data.analysis.AnswerStatus
import com.parsaapps.nichmarket.data.analysis.answerStatus
import com.parsaapps.nichmarket.data.analysis.recentResults
import com.parsaapps.nichmarket.data.analysis.studyStatistics
import com.parsaapps.nichmarket.data.model.PlanDay
import com.parsaapps.nichmarket.data.model.QuestionPack
import com.parsaapps.nichmarket.data.model.WeeklyStudyPlan
import com.parsaapps.nichmarket.ui.components.GradientHeader
import com.parsaapps.nichmarket.util.toPersian
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.Calendar

class ProToolsViewModel : ViewModel() {
    val categories = Graph.repository.categories
    val results = Graph.userStore.results
    val purchases = Graph.userStore.purchasedSkus
    val settings = Graph.userStore.settings
    val plan = Graph.userStore.weeklyPlan
    val customPacks = Graph.userStore.customPacks

    fun saveGoal(value: Int) { viewModelScope.launch { Graph.userStore.setDailyGoal(value.coerceIn(5, 100)) } }

    fun generatePlan(goal: Int, minutes: Int, onDone: () -> Unit) {
        viewModelScope.launch {
            val history = results.first()
            val plan = com.parsaapps.nichmarket.data.analysis.generateWeeklyStudyPlan(history, goal, minutes)
            Graph.userStore.saveWeeklyPlan(plan)
            onDone()
        }
    }

    fun createMixedExam(packIds: Set<String>, difficulty: String, count: Int, minutes: Int, onReady: (String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val owned = purchases.first()
                val selected = categories.flatMap { it.packages }.filter { it.id in packIds }
                require(selected.isNotEmpty()) { "حداقل یک بسته انتخاب کنید." }
                require(selected.all { it.isFree || (it.sku != null && it.sku in owned) }) { "فقط بسته‌های فعال و خریداری‌شده قابل انتخاب‌اند." }
                val id = "custom-" + UUID.randomUUID().toString()
                val pack = com.parsaapps.nichmarket.data.analysis.buildMixedExam(
                    selected, id, difficulty, count.coerceIn(5, 100), minutes.coerceIn(5, 180)
                )
                Graph.userStore.saveCustomPack(pack)
                onReady(id)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { onError(e.message ?: "ساخت آزمون ترکیبی انجام نشد.") }
        }
    }

    fun exportBackup(onReady: (String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try { onReady(Graph.userStore.exportBackup()) }
            catch (e: Exception) { onError("تهیه نسخه پشتیبان ناموفق بود.") }
        }
    }

    fun restoreBackup(content: String, onDone: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                Graph.userStore.restoreBackup(content)
                withContext(Dispatchers.Main) { onDone() }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { onError("فایل پشتیبان معتبر نیست یا با این نسخه سازگار نیست.") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProToolsScreen(onBack: () -> Unit, onStartExam: (String) -> Unit) {
    val vm: ProToolsViewModel = viewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val results by vm.results.collectAsState(initial = emptyList())
    val purchases by vm.purchases.collectAsState(initial = emptySet())
    val settings by vm.settings.collectAsState(initial = com.parsaapps.nichmarket.data.model.AppSettings())
    val plan by vm.plan.collectAsState(initial = null)
    val customPacks by vm.customPacks.collectAsState(initial = emptyList())
    var goal by rememberSaveable { mutableIntStateOf(10) }
    var minutes by rememberSaveable { mutableIntStateOf(30) }
    var selectedPacks by remember { mutableStateOf(setOf<String>()) }
    var difficulty by rememberSaveable { mutableStateOf("همه") }
    var questionCount by rememberSaveable { mutableIntStateOf(20) }
    var examMinutes by rememberSaveable { mutableIntStateOf(30) }
    var exportContent by remember { mutableStateOf<String?>(null) }
    var pendingRestoreContent by remember { mutableStateOf<String?>(null) }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val content = exportContent
            if (content != null) scope.launch(Dispatchers.IO) {
                val writeResult = runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(content) }
                        ?: error("Cannot open backup destination")
                }
                withContext(Dispatchers.Main) {
                    snackbar.showSnackbar(if (writeResult.isSuccess) "نسخه پشتیبان ذخیره شد." else "ذخیره فایل انجام نشد.")
                }
            }
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val content = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            withContext(Dispatchers.Main) {
                if (content.isNullOrBlank()) snackbar.showSnackbar("خواندن فایل پشتیبان انجام نشد.")
                else {
                    pendingRestoreContent = content
                    showRestoreConfirm = true
                }
            }
        }
    }

    LaunchedEffect(settings.dailyGoal) { goal = settings.dailyGoal }
    LaunchedEffect(plan?.createdAtEpochMs) {
        plan?.let { goal = it.dailyQuestionGoal; minutes = it.dailyMinutes }
    }
    val stats = remember(results) { studyStatistics(results) }
    val now = System.currentTimeMillis()
    val week = remember(results, now) { recentResults(results, 7, now) }
    val dailyTrend = remember(results, now) {
        (6 downTo 0).map { offset ->
            val startCal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            val start = startCal.timeInMillis
            val end = (startCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1); add(Calendar.MILLISECOND, -1) }.timeInMillis
            val dayResults = results.filter { it.date in start..end }
            val total = dayResults.sumOf { it.total.coerceAtLeast(0) }
            val correct = dayResults.sumOf { it.correct.coerceAtLeast(0) }
            val accuracy = if (total == 0) 0 else (correct * 100 / total).coerceIn(0, 100)
            val label = when (offset) { 0 -> "امروز"; 1 -> "دیروز"; else -> (7 - offset).toString() + " روز قبل" }
            Triple(label, total, accuracy)
        }
    }
    val subjectRows = remember(results) {
        val totals = mutableMapOf<String, Pair<Int, Int>>()
        results.forEach { result ->
            result.questionSnapshot.orEmpty().forEach { q ->
                if (q.subject.isNotBlank()) {
                    val old = totals[q.subject] ?: (0 to 0)
                    totals[q.subject] = (old.first + if (answerStatus(q, result.answers) == AnswerStatus.CORRECT) 1 else 0) to (old.second + 1)
                }
            }
        }
        totals.entries.sortedBy { if (it.value.second == 0) 1f else it.value.first.toFloat() / it.value.second }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { TopAppBar(title = { Text("ابزارهای حرفه‌ای مطالعه") }, navigationIcon = { TextButton(onClick = onBack) { Text("بازگشت") } }) }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 28.dp)) {
            item { GradientHeader("مرکز مدیریت مطالعه", "برنامه‌ریزی، آزمون ترکیبی، پشتیبان و تحلیل") }
            item {
                SectionCard("۱. برنامه‌ریز هفتگی", "با توجه به عملکرد آزمون‌های ثبت‌شده، سرفصل‌های ضعیف‌تر در اولویت قرار می‌گیرند.") {
                    Text("هدف روزانه: " + settings.dailyGoal + " سؤال")
                    Slider(value = goal.toFloat(), onValueChange = { goal = it.toInt() }, valueRange = 5f..100f, steps = 18)
                    Text("زمان پیشنهادی روزانه: " + minutes + " دقیقه")
                    Slider(value = minutes.toFloat(), onValueChange = { minutes = it.toInt() }, valueRange = 10f..120f, steps = 10)
                    Button(onClick = {
                        vm.saveGoal(goal)
                        vm.generatePlan(goal, minutes) { scope.launch { snackbar.showSnackbar("برنامه هفتگی به‌روزرسانی شد.") } }
                    }, modifier = Modifier.fillMaxWidth()) { Text("ساخت برنامه شخصی من") }
                    if (plan != null) {
                        Text("برنامه فعلی • هدف " + plan!!.dailyQuestionGoal + " سؤال در روز • " + plan!!.dailyMinutes + " دقیقه")
                        plan!!.days.forEach { day ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Text(day.day + ": " + day.questionTarget + " سؤال", fontWeight = FontWeight.SemiBold)
                                Text(if (day.focusSubjects.isEmpty()) "مرور ترکیبی از سرفصل‌ها" else "تمرکز: " + day.focusSubjects.joinToString("، "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else Text("هنوز برنامه‌ای نساخته‌ای.")
                }
            }
            item {
                SectionCard("۲. آزمون‌ساز ترکیبی", "چند بسته فعال را انتخاب کن تا یک آزمون تصادفی با زمان مستقل ساخته شود.") {
                    val available = vm.categories.flatMap { it.packages }.filter { it.isFree || (it.sku != null && it.sku in purchases) }
                    if (available.isEmpty()) Text("بسته فعالی برای ساخت آزمون وجود ندارد.")
                    available.forEach { pack ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(pack.title, fontWeight = FontWeight.Medium)
                                Text(pack.questions.size.toString() + " سؤال", style = MaterialTheme.typography.labelSmall)
                            }
                            Checkbox(checked = pack.id in selectedPacks, onCheckedChange = { checked ->
                                selectedPacks = if (checked) selectedPacks + pack.id else selectedPacks - pack.id
                            })
                        }
                    }
                    Text("سطح دشواری")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("همه", "آسان", "متوسط", "دشوار").forEach { value ->
                            FilterChip(selected = difficulty == value, onClick = { difficulty = value }, label = { Text(value) })
                        }
                    }
                    Text("تعداد سؤال: " + questionCount)
                    Slider(value = questionCount.toFloat(), onValueChange = { questionCount = it.toInt() }, valueRange = 5f..100f, steps = 18)
                    Text("مدت آزمون: " + examMinutes + " دقیقه")
                    Slider(value = examMinutes.toFloat(), onValueChange = { examMinutes = it.toInt() }, valueRange = 5f..120f, steps = 22)
                    Button(enabled = selectedPacks.isNotEmpty() && !busy, onClick = {
                        busy = true
                        vm.createMixedExam(selectedPacks, difficulty, questionCount, examMinutes,
                            { id -> busy = false; onStartExam(id) },
                            { message -> busy = false; scope.launch { snackbar.showSnackbar(message) } })
                    }, modifier = Modifier.fillMaxWidth()) {
                        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text("ساخت و شروع آزمون ترکیبی")
                    }
                    if (customPacks.isNotEmpty()) {
                        Text(customPacks.size.toString() + " آزمون ترکیبی اخیر روی دستگاه نگهداری می‌شود.",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        customPacks.take(5).forEach { saved ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(saved.title, fontWeight = FontWeight.Medium)
                                    Text(saved.questions.size.toString() + " سؤال • " + saved.durationMinutes + " دقیقه",
                                        style = MaterialTheme.typography.labelSmall)
                                }
                                TextButton(onClick = { onStartExam(saved.id) }) { Text("اجرای دوباره") }
                            }
                        }
                    }
                }
            }
            item {
                SectionCard("۳. پشتیبان‌گیری و بازیابی", "فایل JSON شامل کارنامه‌ها، علاقه‌مندی‌ها، مرور هوشمند، تنظیمات، برنامه هفتگی و آزمون‌های ترکیبی است. خریدها و وضعیت پرداخت عمداً صادر نمی‌شوند.") {
                    Button(enabled = !busy, onClick = {
                        vm.exportBackup({ content -> exportContent = content; createBackup.launch("nichmarket-backup.json") },
                            { message -> scope.launch { snackbar.showSnackbar(message) } })
                    }, modifier = Modifier.fillMaxWidth()) { Text("ذخیره فایل پشتیبان") }
                    OutlinedButton(enabled = !busy, onClick = { openBackup.launch(arrayOf("application/json", "text/json", "text/plain")) },
                        modifier = Modifier.fillMaxWidth()) { Text("بازیابی از فایل پشتیبان") }
                    Text("بازیابی اطلاعات مطالعه را جایگزین می‌کند؛ شناسه‌های خرید و آزمون ناتمام دست‌نخورده می‌مانند.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                SectionCard("۴. گزارش تحلیلی پیشرفته", "آمار بر اساس حداکثر ۱۰۰ کارنامه اخیر ذخیره‌شده روی همین دستگاه است؛ رتبه کشوری یا داده سرور نیست.") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Metric("آزمون", stats.exams.toString())
                        Metric("پاسخ", stats.questions.toString())
                        Metric("دقت", stats.accuracyPercent.toString() + "٪")
                    }
                    Text("زمان کل مطالعه: " + (stats.durationSeconds / 60).toInt().toPersian() + " دقیقه")
                    Text("۷ روز اخیر: " + week.size + " آزمون • " + week.sumOf { it.total } + " سؤال")
                    Text("روند روزانه دقت", fontWeight = FontWeight.SemiBold)
                    dailyTrend.forEach { day ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(day.first, style = MaterialTheme.typography.labelMedium)
                                Text(if (day.second == 0) "بدون آزمون" else day.third.toString() + "٪ • " + day.second + " سؤال",
                                    style = MaterialTheme.typography.labelSmall)
                            }
                            LinearProgressIndicator(progress = { day.third / 100f }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    if (subjectRows.isEmpty()) Text("برای تحلیل سرفصل‌ها، ابتدا چند آزمون ثبت کن.")
                    subjectRows.take(8).forEach { entry ->
                        val percent = if (entry.value.second == 0) 0 else entry.value.first * 100 / entry.value.second
                        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(entry.key, style = MaterialTheme.typography.bodyMedium)
                                Text(percent.toString() + "٪", style = MaterialTheme.typography.labelMedium)
                            }
                            LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
                            Text(entry.value.first.toString() + " درست از " + entry.value.second + " پاسخ",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false; pendingRestoreContent = null },
            title = { Text("جایگزینی اطلاعات مطالعه؟") },
            text = { Text("کارنامه‌ها، علاقه‌مندی‌ها، مرور هوشمند، برنامه هفتگی و آزمون‌های ترکیبی فعلی با اطلاعات فایل جایگزین می‌شوند. خریدها و آزمون ناتمام حفظ خواهند شد.") },
            confirmButton = {
                TextButton(onClick = {
                    val content = pendingRestoreContent
                    showRestoreConfirm = false
                    pendingRestoreContent = null
                    if (content != null) vm.restoreBackup(content,
                        { scope.launch { snackbar.showSnackbar("بازیابی اطلاعات با موفقیت انجام شد.") } },
                        { message -> scope.launch { snackbar.showSnackbar(message) } })
                }) { Text("بازیابی و جایگزینی") }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false; pendingRestoreContent = null }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun SectionCard(title: String, description: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
