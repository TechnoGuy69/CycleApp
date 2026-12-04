package com.example.cycle

import android.Manifest
import android.app.Activity
import android.view.WindowManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private val Berry = Color(0xFFD6336C)
private val Teal = Color(0xFF2FA39A)

object Lock { var locked by mutableStateOf(true) }

class MainActivity : ComponentActivity() {
    private lateinit var store: Store
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        scheduleReminders(this)
        if (store.hasPin) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            val scheme = if (isSystemInDarkTheme()) darkColorScheme(primary = Berry) else lightColorScheme(primary = Berry)
            MaterialTheme(colorScheme = scheme) {
                Surface(Modifier.fillMaxSize()) {
                    if (Lock.locked && store.hasPin) PinScreen(store) { Lock.locked = false } else App(store)
                }
            }
        }
    }

    override fun onStop() { super.onStop(); Lock.locked = true }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun App(store: Store) {
    val ctx = LocalContext.current
    val today = remember { LocalDate.now() }
    var days by remember { mutableStateOf(store.load()) }
    var sel by remember { mutableStateOf(today) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var cl by remember { mutableIntStateOf(store.cycleLen) }
    var pl by remember { mutableIntStateOf(store.periodLen) }
    var rd by remember { mutableIntStateOf(store.remindDays) }
    var hasPin by remember { mutableStateOf(store.hasPin) }
    var pinDlg by remember { mutableStateOf(false) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let { ctx.contentResolver.openOutputStream(it)?.use { o -> o.write(toCsv(days).toByteArray()) } }
    }
    fun put(d: LocalDate, e: Day) { days = if (e == Day()) days - d else days + (d to e); store.save(days) }

    val f = forecast(days, cl, pl)
    val last = f.starts.lastOrNull()
    val day = last?.let { ChronoUnit.DAYS.between(it, today).toInt() + 1 }
    val left = f.next?.let { ChronoUnit.DAYS.between(today, it).toInt() }
    val status = when {
        left == null -> "Log your last period to get predictions"
        left > 0 -> "Next period in $left ${if (left == 1) "day" else "days"}"
        left == 0 -> "Period expected today"
        else -> "Period is ${-left} ${if (left == -1) "day" else "days"} late"
    }
    val tf = days[today]?.flow ?: 0
    val pr = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outlineVariant

    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Cycle", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Start))

        Box(Modifier.size(220.dp), Alignment.Center) {
            val frac = ((day ?: 0).toFloat() / f.cycle).coerceIn(0f, 1f)
            Canvas(Modifier.fillMaxSize()) {
                val st = Stroke(28f, cap = StrokeCap.Round)
                val tl = Offset(14f, 14f)
                val sz = Size(size.width - 28f, size.height - 28f)
                drawArc(track, 0f, 360f, false, tl, sz, style = st)
                drawArc(pr, -90f, 360f * frac, false, tl, sz, style = st)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(day?.let { "Day $it" } ?: "Start", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                if (day != null) Text("of about ${f.cycle}", style = MaterialTheme.typography.bodySmall)
            }
        }
        Text(status, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        if (today in f.fertile && tf == 0) Text("Fertile window", color = Teal, fontWeight = FontWeight.SemiBold)
        Button({ put(today, (days[today] ?: Day()).copy(flow = if (tf > 0) 0 else 2)); sel = today }, Modifier.fillMaxWidth()) {
            Text(if (tf > 0) "Remove today from period" else "Period started today")
        }

        // Calendar
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ month = month.minusMonths(1) }) { Text("‹") }
                    Text("${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}",
                        Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                    TextButton({ month = month.plusMonths(1) }) { Text("›") }
                }
                Row { "MTWTFSS".forEach { Text("$it", Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium) } }
                val off = month.atDay(1).dayOfWeek.value - 1
                val cells = List(off) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
                cells.chunked(7).forEach { w ->
                    Row {
                        (w + List(7 - w.size) { null }).forEach { d ->
                            if (d == null) Spacer(Modifier.weight(1f).aspectRatio(1f)) else {
                                val fl = days[d]?.flow ?: 0
                                val bg = when {
                                    fl > 0 -> pr.copy(alpha = 0.4f + 0.2f * fl)
                                    d in f.fertile -> Teal.copy(alpha = 0.25f)
                                    else -> Color.Transparent
                                }
                                Box(
                                    Modifier.weight(1f).aspectRatio(1f).padding(2.dp).clip(CircleShape).background(bg)
                                        .then(if (d in f.pred && fl == 0 && !d.isBefore(today)) Modifier.border(1.5.dp, pr.copy(alpha = 0.7f), CircleShape) else Modifier)
                                        .then(if (d == sel) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                        .clickable { sel = d },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("${d.dayOfMonth}", fontWeight = if (d == today) FontWeight.Bold else FontWeight.Normal,
                                        color = if (fl > 0) Color.White else Color.Unspecified)
                                }
                            }
                        }
                    }
                }
                Text("Filled = period (darker = heavier flow). Outline = predicted. Green = fertile window.",
                    Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
            }
        }

        // Day editor
        val cur = days[sel] ?: Day()
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(sel.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), style = MaterialTheme.typography.titleMedium)
                Text("Flow")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FLOW_NAMES.forEachIndexed { i, n ->
                        FilterChip(selected = cur.flow == i, onClick = { put(sel, cur.copy(flow = i)) },
                            label = { Text(n) }, enabled = !sel.isAfter(today))
                    }
                }
                Text("Symptoms")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SYMPTOMS.forEach { s ->
                        FilterChip(selected = s in cur.symptoms,
                            onClick = { put(sel, cur.copy(symptoms = if (s in cur.symptoms) cur.symptoms - s else cur.symptoms + s)) },
                            label = { Text(s) })
                    }
                }
                OutlinedTextField(cur.note, { put(sel, cur.copy(note = it)) }, Modifier.fillMaxWidth(), label = { Text("Note") })
            }
        }

        SymptomChart(days, today)

        // Settings, reminders, export
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Settings", style = MaterialTheme.typography.titleMedium)
                Stepper("Typical cycle (days)", cl, 20..45) { cl = it; store.cycleLen = it }
                Stepper("Typical period (days)", pl, 1..10) { pl = it; store.periodLen = it }
                Stepper("Remind me before period", rd, 0..7, { if (it == 0) "Off" else "$it d" }) {
                    rd = it; store.remindDays = it
                    if (it > 0 && Build.VERSION.SDK_INT >= 33) perm.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                OutlinedButton({
                    if (hasPin) {
                        store.setPin(null); hasPin = false
                        (ctx as? Activity)?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else pinDlg = true
                }, Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(if (hasPin) "Remove PIN lock" else "Set PIN lock") }
                OutlinedButton({ export.launch("cycle-export.csv") }, Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Export data as CSV") }
            }
        }
        if (pinDlg) {
            var t by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { pinDlg = false },
                title = { Text("Choose a 4-digit PIN") },
                text = {
                    OutlinedTextField(t, { if (it.length <= 4 && it.all(Char::isDigit)) t = it }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                },
                confirmButton = {
                    TextButton({
                        if (t.length == 4) {
                            store.setPin(t); hasPin = true; Lock.locked = false; pinDlg = false
                            (ctx as? Activity)?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                    }) { Text("Save") }
                },
                dismissButton = { TextButton({ pinDlg = false }) { Text("Cancel") } },
            )
        }
        Text("Data stays on this device. Predictions are estimates, not medical advice or birth control.",
            style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}

@Composable
fun Stepper(label: String, v: Int, range: IntRange, fmt: (Int) -> String = { "$it" }, on: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        TextButton({ if (v > range.first) on(v - 1) }) { Text("−") }
        Text(fmt(v), Modifier.widthIn(min = 48.dp), textAlign = TextAlign.Center)
        TextButton({ if (v < range.last) on(v + 1) }) { Text("+") }
    }
}

@Composable
fun PinScreen(store: Store, onUnlock: () -> Unit) {
    var t by remember { mutableStateOf("") }
    var bad by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(32.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Enter PIN", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            t, {
                if (it.length <= 4 && it.all(Char::isDigit)) {
                    t = it; bad = false
                    if (it.length == 4) { if (store.checkPin(it)) onUnlock() else { bad = true; t = "" } }
                }
            },
            Modifier.focusRequester(focus), singleLine = true, isError = bad,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            supportingText = { if (bad) Text("Wrong PIN, try again") },
        )
    }
}

@Composable
fun SymptomChart(days: Map<LocalDate, Day>, today: LocalDate) {
    var span by remember { mutableIntStateOf(90) }
    val from = today.minusDays(span.toLong())
    val counts = days.filterKeys { it >= from }.values.flatMap { it.symptoms }.groupingBy { it }.eachCount()
    val max = (counts.values.maxOrNull() ?: 1).toFloat()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Symptom history", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 90, 365).forEach { n ->
                    FilterChip(selected = span == n, onClick = { span = n }, label = { Text("$n days") })
                }
            }
            if (counts.isEmpty()) Text("Log symptoms and they’ll show up here.", style = MaterialTheme.typography.bodySmall)
            counts.entries.sortedByDescending { it.value }.forEach { (name, n) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.width(96.dp), style = MaterialTheme.typography.bodySmall)
                    Box(Modifier.weight(1f)) {
                        Box(Modifier.fillMaxWidth(n / max).height(14.dp).clip(CircleShape).background(Berry))
                    }
                    Text("$n", Modifier.width(32.dp), textAlign = TextAlign.End)
                }
            }
        }
    }
}
