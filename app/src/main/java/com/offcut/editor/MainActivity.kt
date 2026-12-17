package com.offcut.editor

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.room.*
import androidx.room.migration.Migration
import kotlinx.coroutines.launch
import java.util.UUID

@Entity(tableName = "projects")
data class Project(@PrimaryKey val id: String, val name: String, val mediaUri: String, val updatedAt: Long, val trimStartMs: Long = 0, val trimEndMs: Long = 0, val schemaVersion: Int = 2, val brightnessStart: Float = 50f, val brightnessEnd: Float = 50f, val scaleXStart: Float = 100f, val scaleXEnd: Float = 100f, val scaleYStart: Float = 100f, val scaleYEnd: Float = 100f)
@Dao interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC") fun observeAll(): kotlinx.coroutines.flow.Flow<List<Project>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun save(project: Project)
    @Query("DELETE FROM projects WHERE id=:id") suspend fun delete(id: String)
}
@Database(entities = [Project::class], version = 2, exportSchema = true)
abstract class OffcutDb : RoomDatabase() { abstract fun projects(): ProjectDao
    companion object { @Volatile private var instance: OffcutDb? = null
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE projects ADD COLUMN brightnessStart REAL NOT NULL DEFAULT 50.0")
                db.execSQL("ALTER TABLE projects ADD COLUMN brightnessEnd REAL NOT NULL DEFAULT 50.0")
                db.execSQL("ALTER TABLE projects ADD COLUMN scaleXStart REAL NOT NULL DEFAULT 100.0")
                db.execSQL("ALTER TABLE projects ADD COLUMN scaleXEnd REAL NOT NULL DEFAULT 100.0")
                db.execSQL("ALTER TABLE projects ADD COLUMN scaleYStart REAL NOT NULL DEFAULT 100.0")
                db.execSQL("ALTER TABLE projects ADD COLUMN scaleYEnd REAL NOT NULL DEFAULT 100.0")
                db.execSQL("UPDATE projects SET schemaVersion = 2")
            }
        }
        fun get(context: android.content.Context) = instance ?: synchronized(this) { instance ?: Room.databaseBuilder(context.applicationContext, OffcutDb::class.java, "offcut-projects.db").addMigrations(MIGRATION_1_2).build().also { instance = it } }
    }
}

class MainActivity : ComponentActivity() {
    private val db by lazy { OffcutDb.get(this) }
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); window.statusBarColor = android.graphics.Color.rgb(12,14,18); window.navigationBarColor = android.graphics.Color.rgb(12,14,18)
        setContent { OffcutTheme { OffcutApp(db) } }
    }
}

private val Ink = Color(0xFF0C0E12)
private val Panel = Color(0xFF171A21)
private val Accent = Color(0xFFB9F36A)

@Composable private fun OffcutTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(background = Ink, surface = Panel, primary = Accent, onPrimary = Ink, onBackground = Color.White, onSurface = Color.White, secondary = Color(0xFF8D9AA8)), content = content)
}

@Composable private fun OffcutApp(db: OffcutDb) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val projects by db.projects().observeAll().collectAsState(initial = emptyList())
    var active by remember { mutableStateOf<Project?>(null) }
    var notice by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) { try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            val p = Project(UUID.randomUUID().toString(), "Projeto ${projects.size + 1}", uri.toString(), System.currentTimeMillis())
            scope.launch { db.projects().save(p); active = p }
        }
    }
    Scaffold(containerColor = Ink, snackbarHost = { SnackbarHost(it) }) { padding ->
        if (active == null) HomeScreen(projects, Modifier.padding(padding), onNew = { picker.launch(arrayOf("video/*", "image/*")) }, onOpen = { active = it }, onDelete = { p -> scope.launch { db.projects().delete(p.id); notice = "Projeto removido" } }, notice = notice)
        else EditorScreen(active!!, Modifier.padding(padding), onBack = { active = null }, onSave = { updated -> scope.launch { db.projects().save(updated); active = updated; notice = "Projeto salvo neste dispositivo" } }, onExport = { notice = "Exportação: selecione um vídeo para iniciar uma edição. A renderização avançada requer implementação nativa adicional." })
    }
}

@Composable private fun HomeScreen(projects: List<Project>, modifier: Modifier, onNew: () -> Unit, onOpen: (Project) -> Unit, onDelete: (Project) -> Unit, notice: String) {
    Column(modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 30.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(Accent, RoundedCornerShape(14.dp)), Alignment.Center) { Text("O", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Black) }
            Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("OFFCUT", fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp); Text("VIDEO STUDIO", fontSize = 9.sp, color = Color.Gray, letterSpacing = 2.sp) }
            IconButton(onClick = {}) { Icon(Icons.Default.Settings, "Configurações", tint = Color.LightGray) }
        }
        Text("Seu próximo corte\ncomeça aqui.", fontSize = 31.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold)
        Text("Um espaço simples para transformar suas ideias em movimento.", color = Color(0xFF9AA1AC), fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp, bottom = 24.dp))
        Button(onClick = onNew, modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
            Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Novo projeto", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        Row(Modifier.fillMaxWidth().padding(top = 30.dp, bottom = 15.dp), verticalAlignment = Alignment.CenterVertically) { Text("Projetos recentes", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Text("${projects.size}", color = Color.Gray) }
        if (projects.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Default.Movie, null, tint = Color(0xFF555D68), modifier = Modifier.size(44.dp)); Text("Seus projetos aparecerão aqui", color = Color.Gray, modifier = Modifier.padding(top = 12.dp)); Text("Importe um vídeo ou imagem para começar", color = Color(0xFF69717B), fontSize = 12.sp) } }
        } else Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { projects.forEach { p -> ProjectCard(p, { onOpen(p) }, { onDelete(p) }) } }
        Text("Biblioteca local · salvamento automático", color = Color(0xFF6F7782), fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 18.dp))
    }
}

@Composable private fun ProjectCard(project: Project, onOpen: () -> Unit, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).background(Panel, RoundedCornerShape(18.dp)).clickable(onClick = onOpen).padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 76.dp, height = 64.dp).background(Color(0xFF242A33), RoundedCornerShape(12.dp)), Alignment.Center) { Icon(Icons.Default.PlayCircle, null, tint = Accent, modifier = Modifier.size(30.dp)) }
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) { Text(project.name, fontWeight = FontWeight.SemiBold); Text("Continuar edição", color = Color(0xFF8E98A5), fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp)); Text(java.text.SimpleDateFormat("dd MMM · HH:mm", java.util.Locale.getDefault()).format(java.util.Date(project.updatedAt)), color = Color(0xFF68727F), fontSize = 10.sp) }
        IconButton(onClick = onDelete) { Icon(Icons.Default.DeleteOutline, "Excluir projeto", tint = Color(0xFF7B8490)) }
    }
}

@Composable private fun EditorScreen(project: Project, modifier: Modifier, onBack: () -> Unit, onSave: (Project) -> Unit, onExport: () -> Unit) {
    var start by remember(project.id) { mutableFloatStateOf(project.trimStartMs.toFloat()) }
    var end by remember(project.id) { mutableFloatStateOf(project.trimEndMs.toFloat().coerceAtLeast(30000f)) }
    var brightnessA by remember(project.id) { mutableFloatStateOf(project.brightnessStart) }
    var brightnessB by remember(project.id) { mutableFloatStateOf(project.brightnessEnd) }
    var widthA by remember(project.id) { mutableFloatStateOf(project.scaleXStart) }
    var widthB by remember(project.id) { mutableFloatStateOf(project.scaleXEnd) }
    var heightA by remember(project.id) { mutableFloatStateOf(project.scaleYStart) }
    var heightB by remember(project.id) { mutableFloatStateOf(project.scaleYEnd) }
    var playhead by remember { mutableFloatStateOf(0f) }
    var endpoint by remember { mutableIntStateOf(0) }
    var tool by remember { mutableStateOf("Keyframes") }
    val t = (playhead / 100f).coerceIn(0f, 1f)
    val brightnessNow = brightnessA + (brightnessB - brightnessA) * t
    val widthNow = widthA + (widthB - widthA) * t
    val heightNow = heightA + (heightB - heightA) * t
    fun save() = onSave(project.copy(trimStartMs = start.toLong(), trimEndMs = end.toLong(), updatedAt = System.currentTimeMillis(), brightnessStart = brightnessA, brightnessEnd = brightnessB, scaleXStart = widthA, scaleXEnd = widthB, scaleYStart = heightA, scaleYEnd = heightB, schemaVersion = 2))
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Voltar") }; Column(Modifier.weight(1f)) { Text(project.name, fontWeight = FontWeight.SemiBold); Text("Salvo localmente", color = Color.Gray, fontSize = 10.sp) }
            IconButton(onClick = { save() }) { Icon(Icons.Default.Done, "Salvar") }
            TextButton(onClick = onExport) { Text("Exportar", color = Accent, fontWeight = FontWeight.Bold) }
        }
        Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp).background(Color(0xFF08090C), RoundedCornerShape(18.dp)), Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Default.OndemandVideo, null, tint = Color(0xFF4C5561), modifier = Modifier.size(54.dp)); Text("Pré-visualização", color = Color(0xFF9CA5B0), modifier = Modifier.padding(top = 9.dp)); Text("Brilho ${brightnessNow.toInt()}% · Largura ${widthNow.toInt()}% · Altura ${heightNow.toInt()}%", color = Accent, fontSize = 11.sp) }
            IconButton(onClick = {}) { Icon(Icons.Default.PlayArrow, "Reproduzir", tint = Color.White, modifier = Modifier.size(42.dp)) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { Text("PLAYHEAD", fontSize = 10.sp, color = Accent); Slider(value = playhead, onValueChange = { playhead = it }, modifier = Modifier.weight(1f).padding(horizontal = 10.dp), colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent)); Text("${playhead.toInt()}%", color = Color.LightGray, fontSize = 11.sp) }
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp).background(Panel, RoundedCornerShape(16.dp)).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("KEYFRAMES · SCRATCH", fontSize = 11.sp, color = Accent, letterSpacing = 1.sp, modifier = Modifier.weight(1f)); TextButton(onClick = { endpoint = if (endpoint == 0) 1 else 0 }) { Text(if (endpoint == 0) "Início ◆" else "Final ◆", color = Color.White, fontSize = 11.sp) } }
            Text("Mova o playhead e ajuste valores: a interpolação acontece entre início e final.", fontSize = 10.sp, color = Color(0xFF9099A4), modifier = Modifier.padding(bottom = 6.dp))
            KeyframeControl("Brilho", if (endpoint == 0) brightnessA else brightnessB, 0f, 100f, "${(if (endpoint == 0) brightnessA else brightnessB).toInt()}%", { v -> if (endpoint == 0) brightnessA = v else brightnessB = v })
            KeyframeControl("Largura · lados", if (endpoint == 0) widthA else widthB, 50f, 190f, "${(if (endpoint == 0) widthA else widthB).toInt()}%", { v -> if (endpoint == 0) widthA = v else widthB = v })
            KeyframeControl("Altura · cima/baixo", if (endpoint == 0) heightA else heightB, 50f, 190f, "${(if (endpoint == 0) heightA else heightB).toInt()}%", { v -> if (endpoint == 0) heightA = v else heightB = v })
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("Trecho", color = Color(0xFF9CA5B0), fontSize = 10.sp); Slider(value = start.coerceIn(0f, (end - 1000).coerceAtLeast(0f)), onValueChange = { start = it }, valueRange = 0f..60000f, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent)); Slider(value = end.coerceIn((start + 1000).coerceAtMost(60000f), 60000f), onValueChange = { end = it }, valueRange = 1000f..60000f, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent)) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 10.dp, horizontal = 8.dp)) { listOf("Keyframes" to Icons.Default.Timeline, "Vídeo" to Icons.Default.Movie, "Áudio" to Icons.Default.MusicNote, "Texto" to Icons.Default.Title, "Efeitos" to Icons.Default.AutoAwesome, "Inteligente" to Icons.Default.TipsAndUpdates).forEach { (label, icon) -> Column(Modifier.width(74.dp).clickable { tool = label }, horizontalAlignment = Alignment.CenterHorizontally) { Icon(icon, null, tint = if (tool == label) Accent else Color(0xFF929AA5)); Text(label, fontSize = 10.sp, color = if (tool == label) Accent else Color.LightGray, modifier = Modifier.padding(top = 5.dp)) } }
        Text("Salve para manter os keyframes no projeto", color = Color(0xFF717B86), fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 7.dp))
    }
}

@Composable private fun KeyframeControl(label: String, value: Float, min: Float, max: Float, valueLabel: String, onValue: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth().height(35.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color(0xFFD4D9DF), fontSize = 11.sp, modifier = Modifier.width(142.dp))
        Slider(value = value.coerceIn(min, max), onValueChange = onValue, valueRange = min..max, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent))
        Text(valueLabel, color = Accent, fontSize = 10.sp, modifier = Modifier.width(38.dp))
    }
}
