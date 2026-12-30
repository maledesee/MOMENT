package com.moment.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

private val Terracotta = Color(0xFFB15128)
private val MutedBlue = Color(0xFF516E8B)
private val Chocolate = Color(0xFF512C1F)
private val Ochre = Color(0xFFC88A52)
private val Cream = Color(0xFFF5F0E9)

class MainActivity : ComponentActivity() {
    private lateinit var repo: UsageRepository
    private lateinit var prefs: MomentPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = UsageRepository(this)
        prefs = MomentPreferences(this)
        setContent {
            val settings by prefs.settings.collectAsState(initial = MomentSettings())
            var usages by remember { mutableStateOf(emptyList<AppUsage>()) }
            var access by remember { mutableStateOf(repo.hasUsageAccess()) }
            var page by remember { mutableStateOf("home") }

            LaunchedEffect(access) {
                if (access) usages = repo.today()
            }

            MomentTheme(settings.darkTheme) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(page == "home", { page = "home" }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Главная") })
                            NavigationBarItem(page == "stats", { page = "stats" }, icon = { Icon(Icons.Default.Analytics, null) }, label = { Text("Статистика") })
                            NavigationBarItem(page == "limits", { page = "limits" }, icon = { Icon(Icons.Default.Tune, null) }, label = { Text("Лимиты") })
                        }
                    }
                ) { padding ->
                    Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("MOMENT.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = Terracotta)
                                Text("YOUR TIME. YOUR LIFE.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = {
                                lifecycleScope.launch { prefs.update { it.copy(darkTheme = !it.darkTheme) } }
                            }) {
                                Icon(if (settings.darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode, "Переключить тему")
                            }
                        }

                        if (!access) {
                            AccessCard(onGrant = { repo.openUsageAccessSettings() }, onRefresh = {
                                access = repo.hasUsageAccess()
                                if (access) usages = repo.today()
                            })
                        } else {
                            when (page) {
                                "home" -> HomePage(usages, settings.dailyLimit)
                                "stats" -> StatsPage(usages)
                                else -> LimitsPage(settings) { new ->
                                    lifecycleScope.launch { prefs.update { new } }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::repo.isInitialized) {
            // Access is re-checked by the screen's refresh action after returning from Settings.
        }
    }
}

@Composable
private fun MomentTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) darkColorScheme(
        primary = Terracotta, secondary = MutedBlue, tertiary = Ochre,
        background = Color(0xFF211A17), surface = Color(0xFF30251F),
        onBackground = Color(0xFFF4E9DE), onSurface = Color(0xFFF4E9DE)
    ) else lightColorScheme(
        primary = Terracotta, secondary = MutedBlue, tertiary = Ochre,
        background = Cream, surface = Color(0xFFFFFCF7),
        onBackground = Chocolate, onSurface = Chocolate
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
private fun AccessCard(onGrant: () -> Unit, onRefresh: () -> Unit) {
    Card(shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Разреши MOMENT видеть статистику", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Android требует отдельного разрешения Usage Access. MOMENT использует его для подсчёта времени и событий открытия приложений.")
            Button(onClick = onGrant, modifier = Modifier.fillMaxWidth()) { Text("Открыть настройки доступа") }
            OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) { Text("Я выдал разрешение · Проверить") }
        }
    }
}

@Composable
private fun HomePage(usages: List<AppUsage>, limit: Int) {
    val total = usages.sumOf { it.foregroundMillis }
    val opens = usages.sumOf { it.opens }
    val progress = (total / (limit * 60_000f)).coerceIn(0f, 1f)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
        item {
            Text("Твой день", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Использование сегодня", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card(shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Экранное время", fontWeight = FontWeight.SemiBold)
                    Text(formatDuration(total), style = MaterialTheme.typography.headlineLarge, color = Terracotta, fontWeight = FontWeight.Bold)
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(9.dp))
                    Text("${(progress * 100).toInt()}% от дневного лимита · ${limit / 60} ч ${limit % 60} мин")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Metric("Заходов", opens.toString(), MutedBlue)
                        Metric("До лимита", formatDuration((limit * 60_000L - total).coerceAtLeast(0)), Ochre)
                    }
                }
            }
        }
        item { Text("Приложения", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        items(usages.take(12)) { app -> UsageRow(app) }
        if (usages.isEmpty()) item { Text("Пока нет данных за сегодня. Попробуй обновить экран позже.") }
    }
}

@Composable
private fun StatsPage(usages: List<AppUsage>) {
    val total = usages.sumOf { it.foregroundMillis }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { Text("Аналитика", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item {
            Card(shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Сегодня", fontWeight = FontWeight.SemiBold)
                    Text(formatDuration(total), style = MaterialTheme.typography.headlineLarge, color = Terracotta, fontWeight = FontWeight.Bold)
                    Text("${usages.sumOf { it.opens }} событий открытия · ${usages.size} приложений", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Text("По приложениям", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        items(usages) { UsageRow(it) }
        item { Text("История по дням и месячные графики будут добавлены в следующем этапе. Android UsageStats предоставляет надёжные данные с момента выдачи доступа, но не восстанавливает прошлую историю.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun LimitsPage(settings: MomentSettings, update: (MomentSettings) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
        item {
            Card(shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Общий дневной лимит", fontWeight = FontWeight.SemiBold)
                    Text("${settings.dailyLimit / 60} ч ${settings.dailyLimit % 60} мин", style = MaterialTheme.typography.headlineMedium, color = Terracotta)
                    Slider(settings.dailyLimit.toFloat(), { update(settings.copy(dailyLimit = it.toInt())) }, valueRange = 60f..720f, steps = 10)
                    HorizontalDivider()
                    Text("Лимит одного приложения", fontWeight = FontWeight.SemiBold)
                    Text("${settings.appLimit} минут", style = MaterialTheme.typography.titleLarge, color = Terracotta)
                    Slider(settings.appLimit.toFloat(), { update(settings.copy(appLimit = it.toInt())) }, valueRange = 5f..180f, steps = 34)
                    HorizontalDivider()
                    Text("Максимум открытий в день", fontWeight = FontWeight.SemiBold)
                    Text("${settings.opensLimit} раз", style = MaterialTheme.typography.titleLarge, color = Terracotta)
                    Slider(settings.opensLimit.toFloat(), { update(settings.copy(opensLimit = it.toInt())) }, valueRange = 5f..100f, steps = 18)
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(18.dp)) {
                    SettingSwitch("Предупреждения", "Напоминать о приближении к лимиту", settings.warnings) { update(settings.copy(warnings = it)) }
                    HorizontalDivider()
                    SettingSwitch("Блокировка", "Включить механизм ограничения", settings.blocking) { update(settings.copy(blocking = it)) }
                    Text("Настройки сохраняются на устройстве. Блокировка пока не активна: для неё нужен отдельный механизм поверх системного доступа.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onChange)
    }
}

@Composable
private fun UsageRow(app: AppUsage) {
    val max = 1000L * 60 * 60 * 3
    val fraction = (app.foregroundMillis.toFloat() / max).coerceIn(0.03f, 1f)
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(app.label, fontWeight = FontWeight.SemiBold)
                    Text("${app.opens} открытий", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(formatDuration(app.foregroundMillis), color = Terracotta, fontWeight = FontWeight.SemiBold)
            }
            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth().height(6.dp))
        }
    }
}

@Composable
private fun Metric(label: String, value: String, color: Color) {
    Column {
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatDuration(ms: Long): String {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms)
    val hours = minutes / 60
    val rest = minutes % 60
    return if (hours > 0) "${hours} ч ${rest} мин" else "${rest} мин"
}
