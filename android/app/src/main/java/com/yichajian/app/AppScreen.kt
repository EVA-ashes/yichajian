package com.yichajian.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface UiState {
    data object Idle : UiState
    data class Working(val message: String) : UiState
    data class Done(val lines: List<LineUi>) : UiState
    data class Error(val message: String) : UiState
}

private data class WordHit(val surface: String, val entries: List<DictEntry>)

private data class LineUi(val original: String, val sentence: String, val words: List<WordHit>, val hasBox: Boolean, val confident: Boolean)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JpDictScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var lang by remember { mutableStateOf(if (prefs.getString("ui_lang", "zh") == "ja") AppLang.JA else AppLang.ZH) }
    val t = stringsFor(lang)
    var direction by remember { mutableStateOf(if (prefs.getString("dir", "ja_zh") == "zh_ja") Direction.ZH_JA else Direction.JA_ZH) }

    val scope = rememberCoroutineScope()
    val dict = remember { DictDb(context.applicationContext) }
    val segmenter = remember { Segmenter(dict) }
    val translator = remember { SentenceTranslator(dict) }
    val zhGlossary = remember { ZhJaGlossary(context.applicationContext) }
    val zhJa = remember { ZhJaTranslator(context.applicationContext) }
    val ocr = remember { OcrEngine(context.applicationContext) }

    var state by remember { mutableStateOf<UiState>(UiState.Idle) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var overlay by remember { mutableStateOf<Bitmap?>(null) }
    var mode by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<WordHit?>(null) }
    var dictReady by remember { mutableStateOf(false) }
    var dictError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val err = withContext(Dispatchers.IO) {
            runCatching { dict.ensureReady() }.exceptionOrNull()?.message
        }
        if (err == null) dictReady = true else dictError = err
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        selected = null
        preview = null
        overlay = null
        mode = 0
        val dir = direction
        scope.launch {
            state = UiState.Working(t.workingOcr)
            try {
                val bmp = withContext(Dispatchers.IO) { loadPreview(context, uri) }
                if (bmp == null) {
                    state = UiState.Error(t.imageOpenFail)
                    return@launch
                }
                preview = bmp
                val ocrLines = ocr.recognize(bmp, chinese = dir == Direction.ZH_JA)
                if (ocrLines.isEmpty()) {
                    state = UiState.Error(t.noText)
                    return@launch
                }
                state = UiState.Working(t.workingTranslate)
                val built = if (dir == Direction.ZH_JA) {
                    withContext(Dispatchers.IO) { buildZhLineUis(ocrLines, zhGlossary, zhJa) }
                } else {
                    withContext(Dispatchers.IO) {
                        dict.ensureReady()
                        buildLineUis(ocrLines, segmenter, translator, dict)
                    }
                }
                val pairs = ocrLines.zip(built).mapNotNull { (o, u) ->
                    if (o.box != null && u.sentence.isNotBlank()) o to u.sentence else null
                }
                val ov = if (pairs.isNotEmpty()) {
                    withContext(Dispatchers.Default) { OverlayRenderer.render(bmp, pairs) }
                } else null
                overlay = ov
                mode = if (ov != null) 1 else 0
                state = UiState.Done(built)
            } catch (ex: Throwable) {
                state = UiState.Error(ex.message ?: t.recognizeFail)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 10.dp, bottom = 8.dp)
    ) {
        // 顶部：头像 + 名字 + 界面语言切换
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(R.drawable.icon_preview),
                contentDescription = null,
                modifier = Modifier.size(46.dp).clip(CircleShape)
            )
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text("译", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    t.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            Spacer(Modifier.size(6.dp))
            PillSwitch(
                options = listOf("中文", "日本語"),
                selected = if (lang == AppLang.ZH) 0 else 1,
            ) { idx ->
                val nl = if (idx == 0) AppLang.ZH else AppLang.JA
                lang = nl
                prefs.edit().putString("ui_lang", nl.code).apply()
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(t.directionLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(8.dp))
            PillSwitch(
                options = listOf(t.dirJaZh, t.dirZhJa),
                selected = if (direction == Direction.JA_ZH) 0 else 1,
            ) { idx ->
                val nd = if (idx == 0) Direction.JA_ZH else Direction.ZH_JA
                if (nd != direction) {
                    direction = nd
                    prefs.edit().putString("dir", if (nd == Direction.ZH_JA) "zh_ja" else "ja_zh").apply()
                    selected = null
                    preview = null
                    overlay = null
                    mode = 0
                    state = UiState.Idle
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        Button(
            onClick = { picker.launch("image/*") },
            enabled = state !is UiState.Working && dictError == null,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(18.dp),
        ) {
            Text(
                if (state is UiState.Working) t.processing else t.selectImage,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (dictError != null) {
            Text(t.dictOpenError + dictError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        } else if (!dictReady) {
            Text(t.preparingDict, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))

        val shown = if (mode == 1 && overlay != null) overlay else preview
        shown?.let { bmp ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = if (mode == 1 && overlay != null) t.imageTranslated else t.imageSelected,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 270.dp).padding(5.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        when (val s = state) {
            UiState.Idle -> {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(R.drawable.icon_preview),
                        contentDescription = null,
                        modifier = Modifier.size(148.dp).clip(CircleShape)
                    )
                    Spacer(Modifier.height(16.dp))
                    val idleTitle = if (direction == Direction.ZH_JA) t.zhIdleTitle else t.idleTitle
                    val idleHint = if (direction == Direction.ZH_JA) t.zhIdleHint else t.idleHint
                    Text(idleTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        idleHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
            is UiState.Working -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.size(12.dp))
                        Text(s.message, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is UiState.Error -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Text(
                        s.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            is UiState.Done -> {
                PillSwitch(
                    options = listOf(t.tabWords, t.tabSentence),
                    selected = mode,
                ) { mode = it }
                Spacer(Modifier.height(8.dp))
                if (mode == 0) {
                    val total = s.lines.sumOf { it.words.size }
                    Text(
                        String.format(if (direction == Direction.ZH_JA) t.zhWordSummary else t.wordSummary, s.lines.size, total),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        items(s.lines) { line -> LineCard(line, t) { selected = it } }
                    }
                } else {
                    Text(
                        (if (direction == Direction.ZH_JA) t.zhSentenceHeader else t.sentenceHeader) + if (overlay == null) " · " + t.noBoxSuffix else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        items(s.lines) { line -> SentenceCard(line) }
                    }
                }
            }
        }
    }

    selected?.let { hit -> WordDialog(hit, t) { selected = null } }
}

@Composable
private fun PillSwitch(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant, modifier = modifier) {
        Row(Modifier.padding(3.dp)) {
            options.forEachIndexed { idx, label ->
                val sel = idx == selected
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (sel) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LineCard(line: LineUi, t: UiStrings, onClick: (WordHit) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(line.original, style = MaterialTheme.typography.bodyMedium)
            if (line.words.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    line.words.forEach { w ->
                        val first = w.entries.first()
                        val gloss = first.senses.firstOrNull()?.gloss?.firstOrNull().orEmpty()
                        val chipColor = if (first.source == "slang") MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = chipColor,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onClick(w) },
                        ) {
                            Column(Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                                Text(w.surface, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                if (gloss.isNotBlank()) {
                                    Text(
                                        gloss,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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

@Composable
private fun SentenceCard(line: LineUi) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(line.original, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(5.dp))
            Text(
                line.sentence.ifBlank { "（${line.original}）" },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (line.confident) FontWeight.Medium else FontWeight.Normal,
                color = if (line.confident) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WordDialog(hit: WordHit, t: UiStrings, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(t.close) } },
        title = { Text("「${hit.surface}」") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                hit.entries.forEachIndexed { i, e ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    EntryBlock(e, t)
                }
            }
        },
    )
}

@Composable
private fun EntryBlock(e: DictEntry, t: UiStrings) {
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(e.display, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            val reading = e.primaryReading
            if (reading.isNotBlank() && reading != e.display) {
                Spacer(Modifier.size(6.dp))
                Text(reading, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (e.source == "slang" || e.source == "zhgloss") {
            Text(
                if (e.source == "zhgloss") t.zhSlangTag else t.customSlang,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        Spacer(Modifier.size(4.dp))
        e.senses.take(5).forEachIndexed { idx, s ->
            val prefix = if (e.senses.size > 1) "${idx + 1}. " else ""
            Text(prefix + s.gloss.joinToString("；"), style = MaterialTheme.typography.bodyMedium)
            if (s.note.isNotBlank()) {
                Text(t.notePrefix + s.note, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (s.tags.isNotEmpty()) {
                Text(s.tags.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
            }
            if (idx < e.senses.size - 1) Spacer(Modifier.size(4.dp))
        }
    }
}

private fun buildZhLineUis(lines: List<OcrLine>, glossary: ZhJaGlossary, translator: ZhJaTranslator): List<LineUi> {
    val out = ArrayList<LineUi>()
    for (line in lines) {
        val words = ArrayList<WordHit>()
        val hits = glossary.findHits(line.text)
        for (h in hits) {
            val entry = DictEntry(
                id = -kotlin.math.abs(h.term.hashCode()).toLong() - 1,
                kanji = h.term,
                kana = "",
                senses = listOf(Sense(listOf(h.ja), h.note, h.tags)),
                source = "zhgloss",
            )
            words.add(WordHit(h.term, listOf(entry)))
        }
        // 整行就是一个中文网络用语时，直接用我们词典里的日语对应，别让模型瞎翻
        val trimmed = line.text.trim()
        val exact = hits.firstOrNull { it.term.equals(trimmed, ignoreCase = true) }
        val sentence = if (exact != null) exact.ja else translator.translate(line.text)
        out.add(LineUi(line.text, sentence, words, line.box != null, true))
    }
    return out
}

private fun buildLineUis(lines: List<OcrLine>, segmenter: Segmenter, translator: SentenceTranslator, dict: DictDb): List<LineUi> {
    val out = ArrayList<LineUi>()
    for (line in lines) {
        val words = ArrayList<WordHit>()
        for (p in segmenter.segment(line.text)) {
            val surface = p.surface.trim()
            if (surface.isEmpty()) continue
            var entries: List<DictEntry> = emptyList()
            for (key in p.lookupKeys) {
                val found = dict.lookup(key, 3)
                if (found.isNotEmpty()) { entries = found; break }
            }
            if (entries.isNotEmpty()) words.add(WordHit(surface, entries))
        }
        val tr = try { translator.translateResult(line.text) } catch (ex: Throwable) { TranslationResult("", false) }
        out.add(LineUi(line.text, tr.text, words, line.box != null, tr.confident))
    }
    return out
}

private fun loadPreview(context: Context, uri: Uri, maxDim: Int = 1600): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= 28) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width; val h = info.size.height
                val m = maxOf(w, h)
                if (m > maxDim) {
                    val s = maxDim.toFloat() / m
                    decoder.setTargetSize((w * s).toInt().coerceAtLeast(1), (h * s).toInt().coerceAtLeast(1))
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDim) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }
    } catch (ex: Throwable) {
        null
    }
}
