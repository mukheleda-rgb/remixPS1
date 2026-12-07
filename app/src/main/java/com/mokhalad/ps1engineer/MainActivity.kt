package com.mokhalad.ps1engineer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { EngineerApp() }
    }
}

private data class Section(val ar: String, val en: String, val arDescription: String, val enDescription: String)
private val sections = listOf(
    Section("القراءات", "Readings", "سجل القراءات الدورية", "Periodic readings"),
    Section("الخزانات", "Tanks", "سجل المعدات وحالتها", "Equipment register and status"),
    Section("التقارير", "Reports", "أرشيف التقارير", "Report archive"),
    Section("المهام", "Tasks", "متابعة المهام والمناوبات", "Tasks and shifts"),
    Section("الدليل الفني", "Technical guide", "مكتبة مرجعية محلية", "Local reference library"),
    Section("المساعد الذكي", "AI assistant", "مساعد استشاري", "Advisory assistant")
)

@Composable
private fun EngineerApp() {
    var arabic by rememberSaveable { mutableStateOf(true) }
    var dark by rememberSaveable { mutableStateOf(true) }
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    val scheme = if (dark) darkColorScheme(primary = Color(0xFF80D8C8), background = Color(0xFF101B24), surface = Color(0xFF192A35)) else lightColorScheme(primary = Color(0xFF006B60))
    BackHandler(selected >= 0) { selected = -1 }
    MaterialTheme(colorScheme = scheme) {
        Scaffold { padding ->
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("PS1 AI Engineer", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.CenterHorizontally))
                Text("by MOKHALAD", fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { arabic = !arabic }) { Text(if (arabic) "English" else "العربية") }
                    OutlinedButton(onClick = { dark = !dark }) { Text(if (arabic) "الثيم" else "Theme") }
                }
                if (selected == -1) {
                    Text(if (arabic) "مركز العمليات" else "Operations center", style = MaterialTheme.typography.headlineSmall)
                    Text(if (arabic) "نسخة تأسيسية — لا توجد بيانات تشغيلية متصلة" else "Foundation build — no live operational data")
                    sections.forEachIndexed { index, section ->
                        Card(onClick = { selected = index }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(if (arabic) section.ar else section.en, style = MaterialTheme.typography.titleLarge)
                                Text(if (arabic) section.arDescription else section.enDescription)
                            }
                        }
                    }
                } else {
                    val section = sections[selected]
                    Button(onClick = { selected = -1 }) { Text(if (arabic) "الرئيسية" else "Home") }
                    Text(if (arabic) section.ar else section.en, style = MaterialTheme.typography.headlineMedium)
                    Text(if (arabic) "هذا القسم قيد التطوير؛ لا يعرض بيانات أو توصيات تشغيلية." else "This section is under development; no operational data or recommendations are provided.")
                }
            }
        }
    }
}
