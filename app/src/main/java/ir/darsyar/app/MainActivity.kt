package ir.darsyar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

private data class StudyTask(val title: String, val subject: String, val done: Boolean = false)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DarsYarApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DarsYarApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("darsyar", 0) }
    var tasks by remember {
        mutableStateOf(run {
            val arr = try { JSONArray(prefs.getString("tasks", "[]")) } catch (_: Exception) { JSONArray() }
            List(arr.length()) { i ->
                val o = arr.optJSONObject(i) ?: JSONObject()
                StudyTask(o.optString("title"), o.optString("subject"), o.optBoolean("done"))
            }
        })
    }
    fun save(items: List<StudyTask>) {
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("title", it.title).put("subject", it.subject).put("done", it.done)) }
        prefs.edit().putString("tasks", arr.toString()).apply()
    }
    var showAdd by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var tab by remember { mutableIntStateOf(0) }
    var seconds by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }
    var sessions by remember { mutableIntStateOf(prefs.getInt("sessions", 0)) }
    LaunchedEffect(running) {
        while (running && seconds > 0) { delay(1000); seconds-- }
        if (seconds == 0) running = false
    }
    val completed = tasks.count { it.done }
    val total = tasks.size
    val bg = Color(0xFFF6F7FB)
    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF5265D8), secondary = Color(0xFF17A98B), background = bg)) {
        CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl) {
            Scaffold(
                containerColor = bg,
                topBar = {
                    TopAppBar(
                        title = { Column { Text("درس‌یار", fontWeight = FontWeight.Bold); Text("برنامه‌ریز هوشمند مطالعه", style = MaterialTheme.typography.labelSmall, color = Color.Gray) } },
                        actions = { Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp).size(28.dp)) }
                    )
                },
                floatingActionButton = {
                    if (tab == 0) FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, contentDescription = "افزودن") }
                },
                bottomBar = {
                    NavigationBar {
                        NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.CheckCircle, null) }, label = { Text("برنامه") })
                        NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.Timer, null) }, label = { Text("تمرکز") })
                    }
                }
            ) { padding ->
                if (tab == 0) {
                    LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF5265D8)), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(20.dp)) {
                                    Text("امروز، یک قدم به هدفت نزدیک‌تر شو 🌱", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(14.dp))
                                    Text("$completed از $total کار انجام شده", color = Color.White.copy(alpha = .9f))
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(progress = { if (total == 0) 0f else completed.toFloat() / total }, modifier = Modifier.fillMaxWidth().height(8.dp), color = Color(0xFF8EE6C4), trackColor = Color.White.copy(alpha = .25f))
                                }
                            }
                        }
                        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatCard("کل کارها", total.toString(), Modifier.weight(1f))
                            StatCard("انجام‌شده", completed.toString(), Modifier.weight(1f))
                            StatCard("جلسه تمرکز", sessions.toString(), Modifier.weight(1f))
                        } }
                        item { Text("کارهای درسی من", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                        if (tasks.isEmpty()) item {
                            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("هنوز کاری ثبت نکردی", fontWeight = FontWeight.Bold)
                                    Text("برای شروع، دکمهٔ + را بزن.", color = Color.Gray)
                                }
                            }
                        }
                        itemsIndexed(tasks) { index, task ->
                            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = task.done, onCheckedChange = {
                                        tasks = tasks.toMutableList().also { list -> list[index] = task.copy(done = it) }
                                        save(tasks)
                                    })
                                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                        Text(task.title, fontWeight = FontWeight.SemiBold, color = if (task.done) Color.Gray else Color(0xFF20243A))
                                        Text(task.subject.ifBlank { "بدون درس مشخص" }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { tasks = tasks.toMutableList().also { it.removeAt(index) }; save(tasks) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف", tint = Color(0xFFB7BAC7))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("زمان تمرکز", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(28.dp))
                        Box(Modifier.size(250.dp).background(Color.White, RoundedCornerShape(125.dp)), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(String.format("%02d:%02d", seconds / 60, seconds % 60), style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text("پومودورو", color = Color.Gray)
                            }
                        }
                        Spacer(Modifier.height(28.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { running = !running }, enabled = seconds > 0) { Text(if (running) "توقف" else "شروع") }
                            OutlinedButton(onClick = { running = false; seconds = 25 * 60; sessions++; prefs.edit().putInt("sessions", sessions).apply() }) { Text("جلسهٔ جدید") }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("پس از پایان هر جلسه، یک استراحت کوتاه داشته باش.", color = Color.Gray)
                    }
                }
            }
        }
        if (showAdd) AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("افزودن کار درسی") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان کار") }, singleLine = true)
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("نام درس (اختیاری)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) { tasks = tasks + StudyTask(title.trim(), subject.trim()); save(tasks); title = ""; subject = ""; showAdd = false }
                }) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("انصراف") } }
        )
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color(0xFF5265D8))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        }
    }
}
