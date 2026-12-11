package com.ironfrog.tracker.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.ironfrog.tracker.data.AppData
import com.ironfrog.tracker.data.BodyEntry
import com.ironfrog.tracker.data.PhotoEntry
import com.ironfrog.tracker.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun BodyScreen(repo: Repository, hs: HealthState, data: AppData, onConnect: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    val todays = data.body.firstOrNull { it.date == today.toString() }
    var weight by remember(todays) { mutableStateOf(todays?.weightLb?.let { fmtNum(it) } ?: "") }
    var waist by remember(todays) { mutableStateOf(todays?.waistIn?.let { fmtNum(it) } ?: "") }
    var saved by remember { mutableStateOf<String?>(null) }
    var pose by remember { mutableStateOf("Front") }
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var viewing by remember { mutableStateOf<PhotoEntry?>(null) }

    fun addPhoto(file: File) = repo.update { it.copy(photos = it.photos + PhotoEntry(today.toString(), file.name, pose)) }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = pendingFile
        if (ok && f != null && f.length() > 0) addPhoto(f) else f?.delete()
        pendingFile = null
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val f = File(repo.photoDir, "photo-${System.currentTimeMillis()}.jpg")
            withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)?.use { input -> f.outputStream().use { input.copyTo(it) } } }
            addPhoto(f)
        }
    }

    ScreenList {
        item { Header("Body", "Weigh in weekly, same time of day") }
        item {
            FrogCard {
                SectionLabel("Check-in for " + today.format(DateTimeFormatter.ofPattern("MMM d")))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberField("Weight (lb)", weight, Modifier.weight(1f)) { weight = it }
                    NumberField("Waist (in)", waist, Modifier.weight(1f)) { waist = it }
                }
                VSpace()
                BigButton("Save check-in") {
                    val w = weight.toDoubleOrNull(); val wa = waist.toDoubleOrNull()
                    if (w == null && wa == null) return@BigButton
                    repo.update { d ->
                        d.copy(body = d.body.filterNot { it.date == today.toString() } + BodyEntry(today.toString(), w, wa))
                    }
                    saved = "Saved."
                    if (w != null && hs.canWrite) scope.launch {
                        hs.manager.writeWeight(today, w).onSuccess {
                            repo.update { d -> d.copy(body = d.body.map { if (it.date == today.toString()) it.copy(sentToHealth = true) else it }) }
                            saved = "Saved and sent to Samsung Health."
                        }
                    }
                }
                saved?.let { Text(it, color = Frog.Good) }
                if (hs.available && !hs.canWrite) {
                    VSpace(6)
                    SoftButton("Connect Samsung Health to send weight there", Modifier.fillMaxWidth(), onClick = onConnect)
                }
            }
        }
        item {
            val entries = data.body.sortedBy { it.date }
            FrogCard {
                SectionLabel("Bodyweight")
                val ws = entries.mapNotNull { it.weightLb }
                if (ws.size >= 2) Text("${fmtNum(ws.last())} lb (${if (ws.last() - ws.first() >= 0) "+" else ""}${fmtNum(Math.round((ws.last() - ws.first()) * 10) / 10.0)} since start)", color = Frog.Text, fontWeight = FontWeight.Bold)
                LineChart(ws)
                VSpace()
                SectionLabel("Waist")
                LineChart(entries.mapNotNull { it.waistIn }, color = Frog.Blue, invert = true)
            }
        }
        item {
            FrogCard {
                SectionLabel("Progress photos")
                Text("One set a week, same spot and lighting. They stay on this phone.", color = Frog.Muted, fontSize = 14.sp)
                VSpace(8)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Front", "Side", "Back").forEach { p ->
                        SoftButton(if (p == pose) "• $p" else p, Modifier.weight(1f)) { pose = p }
                    }
                }
                VSpace(8)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigButton("Take photo", Modifier.weight(1f)) {
                        val f = File(repo.photoDir, "photo-${System.currentTimeMillis()}.jpg")
                        pendingFile = f
                        takePicture.launch(FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f))
                    }
                    SoftButton("From gallery", Modifier.weight(1f)) {
                        pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                }
                VSpace()
                data.photos.groupBy { it.date }.toSortedMap(compareByDescending { it }).forEach { (date, photos) ->
                    Text(LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEE, MMM d")), color = Frog.Text, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        photos.forEach { p ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Thumb(File(repo.photoDir, p.fileName), Modifier.size(110.dp, 150.dp).clickable { viewing = p })
                                Text(p.pose, color = Frog.Muted, fontSize = 12.sp)
                            }
                        }
                    }
                    VSpace(8)
                }
            }
        }
    }

    viewing?.let { p ->
        AlertDialog(
            onDismissRequest = { viewing = null },
            text = { Thumb(File(repo.photoDir, p.fileName), Modifier.fillMaxWidth().size(width = 320.dp, height = 440.dp), maxSide = 1600) },
            confirmButton = { TextButton(onClick = { viewing = null }) { Text("Close") } },
            dismissButton = {
                TextButton(onClick = {
                    File(repo.photoDir, p.fileName).delete()
                    repo.update { d -> d.copy(photos = d.photos.filterNot { it.fileName == p.fileName }) }
                    viewing = null
                }) { Text("Delete", color = Frog.Bad) }
            },
        )
    }
}

@Composable
fun Thumb(file: File, modifier: Modifier, maxSide: Int = 400) {
    var bmp by remember(file.path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(file.path) {
        bmp = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
                val raw = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
                val deg = when (androidx.exifinterface.media.ExifInterface(file.path).getAttributeInt(
                    androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL)) {
                    androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
                val fixed = if (raw != null && deg != 0f) android.graphics.Bitmap.createBitmap(
                    raw, 0, 0, raw.width, raw.height, android.graphics.Matrix().apply { postRotate(deg) }, true) else raw
                fixed?.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(Frog.Surface2), contentAlignment = Alignment.Center) {
        bmp?.let { Image(it, contentDescription = "Progress photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth()) }
    }
}
