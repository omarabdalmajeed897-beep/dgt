package com.nooralislam.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nooralislam.app.audio.OfflineReciterManager
import com.nooralislam.app.data.AppPrefsState
import com.nooralislam.app.data.AppStateStore
import com.nooralislam.app.data.OfflineAyah
import com.nooralislam.app.data.QuranRepository
import com.nooralislam.app.data.ReciterInfo
import com.nooralislam.app.data.SurahMeta
import com.nooralislam.app.ui.NoorColors
import com.nooralislam.app.utils.TasmeeEvalResult
import com.nooralislam.app.utils.TasmeeNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PageSurahBlock(
    val surah: SurahMeta,
    val ayahs: List<OfflineAyah>
)

private data class SelectedAyahDetail(
    val surah: SurahMeta,
    val ayah: OfflineAyah
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuranScreen(
    prefs: AppPrefsState,
    initialSubTab: Int = 0
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val surahs = remember { QuranRepository.getSurahs(context) }
    val allQuran = remember { QuranRepository.getQuran(context) }
    val reciters = remember { QuranRepository.getReciters(context) }

    // Pre-index all 604 Mushaf pages continuously grouped by Surah
    val pageMap = remember(surahs, allQuran) {
        val map = LinkedHashMap<Int, MutableList<PageSurahBlock>>(604)
        surahs.forEach { surah ->
            val ayahs = allQuran[surah.id.toString()].orEmpty()
            val byPage = ayahs.groupBy { it.p }
            byPage.forEach { (pageNo, list) ->
                val blocks = map.getOrPut(pageNo) { mutableListOf() }
                blocks.add(PageSurahBlock(surah = surah, ayahs = list))
            }
        }
        map
    }

    var subTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab.coerceIn(0, 3)) }
    var currentSurahId by remember { mutableIntStateOf(prefs.selectedSurahId.coerceIn(1, 114)) }
    var currentPage by remember {
        val firstAyahPage = allQuran[prefs.selectedSurahId.toString()]?.firstOrNull()?.p ?: 1
        mutableIntStateOf(firstAyahPage.coerceIn(1, 604))
    }
    var fontSizeSp by remember { mutableIntStateOf(prefs.quranFontSizeSp.coerceIn(18, 36)) }
    var activeReciterId by remember { mutableStateOf(prefs.selectedReciterId) }

    var showJumpDialog by remember { mutableStateOf(false) }
    var selectedDetail by remember { mutableStateOf<SelectedAyahDetail?>(null) }

    // Shared Audio Playback State
    var audioPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isAudioPlaying by remember { mutableStateOf(false) }
    var playingLabel by remember { mutableStateOf<String?>(null) }
    var audioError by remember { mutableStateOf<String?>(null) }

    fun stopQuranAudio() {
        audioPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        audioPlayer = null
        isAudioPlaying = false
    }

    fun playSurahAudio(surahId: Int, reciterId: String) {
        val reciter = reciters.find { it.id == reciterId } ?: reciters.first()
        val surahName = surahs.find { it.id == surahId }?.nameAr ?: "سورة $surahId"
        stopQuranAudio()
        audioError = null
        val localFile = OfflineReciterManager.localSurahFile(context, reciter.id, surahId)
        val source = if (localFile.exists() && localFile.length() > 4096L) {
            localFile.absolutePath
        } else {
            OfflineReciterManager.buildSurahUrl(reciter, surahId)
        }
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(source)
                setOnPreparedListener {
                    it.start()
                    isAudioPlaying = true
                }
                setOnCompletionListener {
                    isAudioPlaying = false
                }
                setOnErrorListener { _, _, _ ->
                    isAudioPlaying = false
                    audioError = "تعذّر تشغيل الصوت — تأكد من الإنترنت أو قم بتنزيل السورة للاستماع بدون نت."
                    true
                }
                prepareAsync()
            }
            audioPlayer = mp
            playingLabel = "سورة $surahName — ${reciter.nameAr}"
        } catch (_: Exception) {
            audioError = "تعذّر تهيئة مشغل التلاوة."
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopQuranAudio()
        }
    }

    val isDark = prefs.isDark
    val cardBg = if (isDark) NoorColors.DarkSurface else Color.White
    val borderColor = if (isDark) NoorColors.BorderDark else NoorColors.BorderLight
    val mushafBg = if (isDark) NoorColors.MushafPaperDark else NoorColors.MushafPaperLight
    val emerald = if (isDark) NoorColors.EmeraldBright else NoorColors.EmeraldPrimary

    Column(modifier = Modifier.fillMaxSize()) {
        val tabs = listOf(
            "صفحات المصحف (٦٠٤)",
            "الآيات والتفسير",
            "التسميع بالمايك",
            "الشيوخ والتنزيل"
        )
        ScrollableTabRow(
            selectedTabIndex = subTab,
            containerColor = if (isDark) NoorColors.DarkSurface else Color.White,
            edgePadding = 8.dp
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    text = {
                        Text(
                            text = title,
                            fontSize = 12.sp,
                            fontWeight = if (subTab == idx) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (subTab == idx) emerald else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }
        }

        // Compact Active Reciter / Player Control Strip if playing or error
        if (playingLabel != null || audioError != null) {
            Surface(
                color = emerald.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = audioError ?: playingLabel.orEmpty(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (audioError != null) NoorColors.StatusMissed else emerald,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row {
                        IconButton(
                            onClick = {
                                val mp = audioPlayer
                                if (mp != null) {
                                    if (mp.isPlaying) {
                                        mp.pause()
                                        isAudioPlaying = false
                                    } else {
                                        mp.start()
                                        isAudioPlaying = true
                                    }
                                } else {
                                    playSurahAudio(currentSurahId, activeReciterId)
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isAudioPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = "تشغيل أو إيقاف",
                                tint = emerald
                            )
                        }
                    }
                }
            }
        }

        when (subTab) {
            // =========================================================================
            // TAB 0: 604-Page Connected Mushaf View (كل صفحة متصلة مع بعضها)
            // =========================================================================
            0 -> {
                val blocks = pageMap[currentPage].orEmpty()
                val firstSurahOnPage = blocks.firstOrNull()?.surah
                val juzNumber = blocks.firstOrNull()?.ayahs?.firstOrNull()?.j ?: 1

                Column(modifier = Modifier.fillMaxSize()) {
                    // Page Top Controls Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isDark) NoorColors.DarkSurfaceAlt else NoorColors.CreamBg)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(
                            onClick = { showJumpDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, borderColor),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Filled.MenuBook, contentDescription = null, tint = emerald, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ص $currentPage / 604 · ${firstSurahOnPage?.nameAr ?: ""}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = emerald
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                onClick = {
                                    fontSizeSp = (fontSizeSp - 2).coerceAtLeast(18)
                                    AppStateStore.updatePrefs(context) { it.copy(quranFontSizeSp = fontSizeSp) }
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, borderColor),
                                color = cardBg
                            ) {
                                Text("A-", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                            Surface(
                                onClick = {
                                    fontSizeSp = (fontSizeSp + 2).coerceAtMost(36)
                                    AppStateStore.updatePrefs(context) { it.copy(quranFontSizeSp = fontSizeSp) }
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, borderColor),
                                color = cardBg
                            ) {
                                Text("A+", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                            Surface(
                                onClick = { playSurahAudio(firstSurahOnPage?.id ?: currentSurahId, activeReciterId) },
                                shape = RoundedCornerShape(8.dp),
                                color = NoorColors.EmeraldPrimary
                            ) {
                                Icon(
                                    imageVector = if (isAudioPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = "تلاوة الصفحة",
                                    tint = Color.White,
                                    modifier = Modifier.padding(5.dp).size(16.dp)
                                )
                            }
                        }
                    }

                    // Connected Parchment Mushaf Page Content
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(2.dp, NoorColors.GoldAccent.copy(alpha = 0.72f), RoundedCornerShape(16.dp))
                                .background(mushafBg, RoundedCornerShape(16.dp))
                                .padding(6.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, NoorColors.GoldAccent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Page Metadata Header
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "الجزء $juzNumber",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) NoorColors.GoldSoft else NoorColors.GoldText
                                    )
                                    Text(
                                        text = "اضغط على أي آية للتفسير",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "صفحة $currentPage",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) NoorColors.GoldSoft else NoorColors.GoldText
                                    )
                                }

                                HorizontalDivider(color = NoorColors.GoldAccent.copy(alpha = 0.28f))

                                blocks.forEach { block ->
                                    val isStartOfSurah = block.ayahs.firstOrNull()?.n == 1
                                    if (isStartOfSurah) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = NoorColors.EmeraldPrimary.copy(alpha = if (isDark) 0.25f else 0.10f),
                                            border = BorderStroke(1.dp, NoorColors.GoldAccent.copy(alpha = 0.5f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    text = "سورة ${block.surah.nameAr}",
                                                    fontSize = 17.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = emerald
                                                )
                                                Text(
                                                    text = "${block.surah.revelationType} · ${block.surah.ayahCount} آية",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (block.surah.id != 1 && block.surah.id != 9) {
                                            Text(
                                                text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                                                fontSize = (fontSizeSp - 2).sp,
                                                fontWeight = FontWeight.Bold,
                                                color = emerald,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }

                                    // Continuous Flowing Ayahs on the Page (tap any ayah for Tafsir!)
                                    val annotated = remember(block, isDark) {
                                        buildAnnotatedString {
                                            block.ayahs.forEach { ayah ->
                                                pushStringAnnotation(tag = "AYAH", annotation = "${block.surah.id}:${ayah.n}")
                                                append(ayah.t)
                                                withStyle(
                                                    SpanStyle(
                                                        color = if (isDark) NoorColors.GoldSoft else NoorColors.GoldText,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                ) {
                                                    append(" ﴿${ayah.n}﴾ ")
                                                }
                                                pop()
                                            }
                                        }
                                    }

                                    var textLayoutResult by remember(block) { mutableStateOf<TextLayoutResult?>(null) }

                                    Text(
                                        text = annotated,
                                        style = TextStyle(
                                            fontSize = fontSizeSp.sp,
                                            lineHeight = (fontSizeSp * 1.85).sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Justify
                                        ),
                                        onTextLayout = { textLayoutResult = it },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .pointerInput(annotated) {
                                                detectTapGestures { pos ->
                                                    val layout = textLayoutResult ?: return@detectTapGestures
                                                    val offset = layout.getOffsetForPosition(pos)
                                                    val hit = annotated.getStringAnnotations("AYAH", offset, offset).firstOrNull()
                                                    if (hit != null) {
                                                        val parts = hit.item.split(":")
                                                        val ayahNum = parts.getOrNull(1)?.toIntOrNull()
                                                        val matchedAyah = block.ayahs.find { it.n == ayahNum }
                                                        if (matchedAyah != null) {
                                                            selectedDetail = SelectedAyahDetail(block.surah, matchedAyah)
                                                        }
                                                    }
                                                }
                                            }
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Mushaf Page Navigation
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isDark) NoorColors.DarkSurface else Color.White)
                            .border(BorderStroke(1.dp, borderColor))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(
                            onClick = { if (currentPage > 1) currentPage-- },
                            enabled = currentPage > 1,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("السابقة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        TextButton(onClick = { showJumpDialog = true }) {
                            Text(
                                text = "صفحة $currentPage من ٦٠٤",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = emerald
                            )
                        }

                        Button(
                            onClick = { if (currentPage < 604) currentPage++ },
                            enabled = currentPage < 604,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("التالية", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // =========================================================================
            // TAB 1: Individual Ayah + Al-Muyassar Tafsir Mode (كل آية وحدها بالتفسير)
            // =========================================================================
            1 -> {
                val activeSurah = surahs.find { it.id == currentSurahId } ?: surahs.first()
                val ayahs = remember(currentSurahId) { allQuran[currentSurahId.toString()].orEmpty() }
                var searchQuery by remember { mutableStateOf("") }
                val filteredAyahs = remember(ayahs, searchQuery) {
                    val q = searchQuery.trim()
                    if (q.isBlank()) ayahs
                    else ayahs.filter { it.t.contains(q) || it.f.contains(q) || it.n.toString() == q }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showJumpDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("سورة ${activeSurah.nameAr} ▾", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("ابحث في آيات السورة أو التفسير...", fontSize = 11.sp) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredAyahs, key = { it.n }) { ayah ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = cardBg),
                                border = BorderStroke(1.dp, borderColor)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = emerald.copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = "سورة ${activeSurah.nameAr} · آية ${ayah.n} · ص ${ayah.p}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = emerald,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { playSurahAudio(activeSurah.id, activeReciterId) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = "تشغيل السورة", tint = emerald)
                                        }
                                    }

                                    Text(
                                        text = "${ayah.t} ﴿${ayah.n}﴾",
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * 1.8).sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    if (ayah.f.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = NoorColors.GoldAccent.copy(alpha = 0.11f),
                                            border = BorderStroke(1.dp, NoorColors.GoldAccent.copy(alpha = 0.35f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text(
                                                    text = "التفسير الميسر:",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isDark) NoorColors.GoldSoft else NoorColors.GoldText
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = ayah.f,
                                                    fontSize = 13.sp,
                                                    lineHeight = 21.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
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

            // =========================================================================
            // TAB 2: Professional Live Arabic Speech-to-Text Tasmie (يكتب ما يقرأه الشخص)
            // =========================================================================
            2 -> {
                val activeSurah = surahs.find { it.id == currentSurahId } ?: surahs.first()
                val surahAyahs = remember(currentSurahId) { allQuran[currentSurahId.toString()].orEmpty() }
                var fromAyah by remember(currentSurahId) { mutableIntStateOf(1) }
                var toAyah by remember(currentSurahId) { mutableIntStateOf(minOf(5, surahAyahs.size.coerceAtLeast(1))) }
                var hideText by remember { mutableStateOf(false) }

                val targetAyahs = remember(surahAyahs, fromAyah, toAyah) {
                    surahAyahs.filter { it.n in fromAyah..toAyah }
                }
                val targetText = remember(targetAyahs) { targetAyahs.joinToString(" ") { it.t } }

                var committedTranscript by remember { mutableStateOf("") }
                var livePartialTranscript by remember { mutableStateOf("") }
                var manualInput by remember { mutableStateOf("") }
                var isListening by remember { mutableStateOf(false) }
                var micStatusMsg by remember { mutableStateOf("اضغط على زر التسميع واقرأ — سيكتب التطبيق كلامك مباشرة ويُصحّح التلاوة.") }

                val fullSpokenText = remember(committedTranscript, livePartialTranscript, manualInput) {
                    listOf(committedTranscript, livePartialTranscript, manualInput)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                        .trim()
                }
                val evalResult: TasmeeEvalResult? = remember(targetText, fullSpokenText) {
                    if (fullSpokenText.isBlank()) null else TasmeeNormalizer.compare(targetText, fullSpokenText)
                }

                val recognizer = remember {
                    if (SpeechRecognizer.isRecognitionAvailable(context)) {
                        SpeechRecognizer.createSpeechRecognizer(context)
                    } else null
                }

                fun createSpeechIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2600L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                }

                fun startMicSession() {
                    if (recognizer == null) {
                        micStatusMsg = "خدمة التعرف على الصوت غير مفعّلة في هذا الجهاز — استخدم مربع الكتابة أدناه."
                        isListening = false
                        return
                    }
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        micStatusMsg = "يرجى منح صلاحية الميكروفون من إعدادات التطبيق للتسميع الصوتي."
                        isListening = false
                        return
                    }
                    runCatching {
                        recognizer.startListening(createSpeechIntent())
                        isListening = true
                        micStatusMsg = "جاري الاستماع لقراءتك... تكلّم بوضوح"
                    }.onFailure {
                        isListening = false
                        micStatusMsg = "تعذّر تشغيل الميكروفون الآن، حاول مرة أخرى."
                    }
                }

                DisposableEffect(recognizer) {
                    recognizer?.setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            micStatusMsg = "الميكروفون جاهز — ابدأ التلاوة الآن"
                        }
                        override fun onBeginningOfSpeech() {
                            micStatusMsg = "يكتب المايك ما تقرأه..."
                        }
                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEndOfSpeech() {}
                        override fun onError(error: Int) {
                            if (isListening && (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) {
                                // Restart seamlessly so continuous recitation isn't interrupted
                                runCatching { recognizer.startListening(createSpeechIntent()) }
                                    .onFailure { isListening = false }
                            } else {
                                isListening = false
                                micStatusMsg = when (error) {
                                    SpeechRecognizer.ERROR_AUDIO -> "مشكلة في التقاط الصوت من المايك."
                                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "صلاحية الميكروفون مطلوبة."
                                    else -> "توقّف التسجيل مؤقتاً — يمكنك المتابعة أو الضغط على التسميع."
                                }
                            }
                        }
                        override fun onResults(results: Bundle?) {
                            val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val best = list?.firstOrNull()?.trim().orEmpty()
                            if (best.isNotBlank()) {
                                committedTranscript = listOf(committedTranscript, best).filter { it.isNotBlank() }.joinToString(" ")
                            }
                            livePartialTranscript = ""
                            if (isListening) {
                                runCatching { recognizer.startListening(createSpeechIntent()) }
                                    .onFailure { isListening = false }
                            }
                        }
                        override fun onPartialResults(partialResults: Bundle?) {
                            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                            if (partial.isNotBlank()) {
                                livePartialTranscript = partial
                            }
                        }
                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                    onDispose {
                        runCatching { recognizer?.destroy() }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "سورة ${activeSurah.nameAr} (آيات $fromAyah – $toAyah)",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = emerald
                                )
                                TextButton(onClick = { showJumpDialog = true }) {
                                    Text("تغيير السورة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (fromAyah > 1) fromAyah--
                                        if (toAyah < fromAyah) toAyah = fromAyah
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("من: $fromAyah (-)", fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (fromAyah < toAyah) fromAyah++
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("من: $fromAyah (+)", fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (toAyah < surahAyahs.size) toAyah++
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("إلى: $toAyah (+)", fontSize = 11.sp)
                                }
                            }

                            // Mic Start / Stop + Hide Verse Text
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (isListening) {
                                            isListening = false
                                            runCatching { recognizer?.stopListening() }
                                            micStatusMsg = "تم إيقاف المايك — راجع النتيجة أدناه."
                                        } else {
                                            startMicSession()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isListening) NoorColors.StatusMissed else NoorColors.EmeraldPrimary
                                    ),
                                    modifier = Modifier.weight(1f).height(46.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isListening) Icons.Filled.MicOff else Icons.Filled.Mic,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isListening) "إيقاف المايك" else "ابدأ التسميع بالمايك",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }

                                OutlinedButton(
                                    onClick = { hideText = !hideText },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(46.dp)
                                ) {
                                    Icon(
                                        imageVector = if (hideText) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (hideText) "إظهار" else "إخفاء", fontSize = 12.sp)
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = emerald, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(micStatusMsg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = emerald)
                            }
                        }
                    }

                    // Reference Verse Box (unless hidden)
                    if (!hideText) {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = mushafBg),
                            border = BorderStroke(1.dp, NoorColors.GoldAccent.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = targetAyahs.joinToString(" ") { "${it.t} ﴿${it.n}﴾" },
                                fontSize = 18.sp,
                                lineHeight = 31.sp,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    // Live Speech-to-Text Display Card ("ما يكتبه المايك حالياً")
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.5.dp, if (isListening) emerald else borderColor)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ما يكتبه المايك أثناء قراءتك:",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = emerald
                                )
                                if (fullSpokenText.isNotBlank()) {
                                    TextButton(onClick = {
                                        committedTranscript = ""
                                        livePartialTranscript = ""
                                        manualInput = ""
                                    }) {
                                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("مسح", fontSize = 11.sp)
                                    }
                                }
                            }
                            Text(
                                text = if (fullSpokenText.isBlank()) "ستظهر هنا الكلمات العربية لحظة بلحظة أثناء تلاوتك..." else fullSpokenText,
                                fontSize = 17.sp,
                                lineHeight = 28.sp,
                                color = if (fullSpokenText.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedTextField(
                                value = manualInput,
                                onValueChange = { manualInput = it },
                                placeholder = { Text("أو اكتب / صحّح نص التلاوة هنا يدوياً...", fontSize = 11.sp) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Evaluation Results Breakdown
                    if (evalResult != null) {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = cardBg),
                            border = BorderStroke(1.dp, if (evalResult.passed) emerald else NoorColors.GoldAccent)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (evalResult.passed) "ممتاز — حفظ متقن!" else "راجع الكلمات المميزة بالأحمر",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (evalResult.passed) emerald else NoorColors.GoldText
                                    )
                                    Text(
                                        text = "الدقة: ${evalResult.accuracyPercent}% (${evalResult.matchedCount}/${evalResult.totalTargetWords})",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = emerald
                                    )
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    evalResult.wordResults.forEach { wr ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (wr.matched) emerald.copy(alpha = 0.14f) else NoorColors.StatusMissed.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, if (wr.matched) emerald else NoorColors.StatusMissed)
                                        ) {
                                            Text(
                                                text = wr.expected,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (wr.matched) emerald else NoorColors.StatusMissed,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // TAB 3: 36 Reciters + Offline MP3 Download (الشيوخ وتنزيل السور)
            // =========================================================================
            else -> {
                val activeSurah = surahs.find { it.id == currentSurahId } ?: surahs.first()
                var downloadingReciterId by remember { mutableStateOf<String?>(null) }
                var downloadStateTick by remember { mutableIntStateOf(0) }
                var reciterFilter by remember { mutableStateOf("") }

                val filteredReciters = remember(reciters, reciterFilter) {
                    val q = reciterFilter.trim()
                    if (q.isBlank()) reciters
                    else reciters.filter { it.nameAr.contains(q) || it.styleAr.contains(q) || it.countryAr.contains(q) }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showJumpDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text("سورة ${activeSurah.nameAr} ▾", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedTextField(
                            value = reciterFilter,
                            onValueChange = { reciterFilter = it },
                            placeholder = { Text("ابحث في ٣٦ قارئاً...", fontSize = 11.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredReciters, key = { it.id }) { reciter ->
                            val isSelected = reciter.id == activeReciterId
                            val isSurahSaved = remember(downloadStateTick, reciter.id, currentSurahId) {
                                OfflineReciterManager.isSurahDownloaded(context, reciter.id, currentSurahId)
                            }
                            val savedTotal = remember(downloadStateTick, reciter.id) {
                                OfflineReciterManager.downloadedCount(context, reciter.id)
                            }
                            val isBusy = downloadingReciterId == reciter.id

                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = cardBg),
                                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) emerald else borderColor)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(reciter.nameAr, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                                            Text(
                                                "${reciter.styleAr} · ${reciter.countryAr} · محفوظ $savedTotal سورة",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                activeReciterId = reciter.id
                                                AppStateStore.updatePrefs(context) { it.copy(selectedReciterId = reciter.id) }
                                                playSurahAudio(currentSurahId, reciter.id)
                                            },
                                            shape = RoundedCornerShape(9.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("استماع", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isSurahSaved) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = emerald, modifier = Modifier.size(15.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("سورة ${activeSurah.nameAr} محفوظة بدون نت", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = emerald)
                                            }
                                        } else {
                                            OutlinedButton(
                                                enabled = !isBusy,
                                                onClick = {
                                                    downloadingReciterId = reciter.id
                                                    scope.launch {
                                                        withContext(Dispatchers.IO) {
                                                            OfflineReciterManager.downloadSurah(context, reciter, currentSurahId)
                                                        }
                                                        downloadingReciterId = null
                                                        downloadStateTick++
                                                    }
                                                },
                                                shape = RoundedCornerShape(9.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                if (isBusy) {
                                                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text("جاري التنزيل...", fontSize = 11.sp)
                                                } else {
                                                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text("تنزيل سورة ${activeSurah.nameAr} بدون نت", fontSize = 11.sp)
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

    // Bottom Sheet: Individual Ayah Tafsir & Actions when tapping ANY ayah inside Continuous Mushaf View
    selectedDetail?.let { detail ->
        ModalBottomSheet(
            onDismissRequest = { selectedDetail = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "سورة ${detail.surah.nameAr} · الآية ${detail.ayah.n} (صفحة ${detail.ayah.p})",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = emerald
                    )
                    Button(
                        onClick = {
                            playSurahAudio(detail.surah.id, activeReciterId)
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تشغيل السورة", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Text(
                    text = "${detail.ayah.t} ﴿${detail.ayah.n}﴾",
                    fontSize = 20.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NoorColors.GoldAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, NoorColors.GoldAccent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "التفسير الميسر للآية:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) NoorColors.GoldSoft else NoorColors.GoldText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = detail.ayah.f.ifBlank { "تفسير الآية متاح داخل المصحف الكامل." },
                            fontSize = 14.sp,
                            lineHeight = 22.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    // Jump to Surah / Page Dialog
    if (showJumpDialog) {
        var pageInput by remember { mutableStateOf(currentPage.toString()) }
        var surahFilter by remember { mutableStateOf("") }
        val filteredSurahs = remember(surahFilter, surahs) {
            val q = surahFilter.trim()
            if (q.isBlank()) surahs else surahs.filter { it.nameAr.contains(q) || it.id.toString() == q }
        }

        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text("اختر السورة أو الصفحة (١–٦٠٤)", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = pageInput,
                            onValueChange = { pageInput = it.filter { ch -> ch.isDigit() } },
                            label = { Text("رقم الصفحة") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val p = pageInput.toIntOrNull()?.coerceIn(1, 604) ?: 1
                                currentPage = p
                                showJumpDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary)
                        ) {
                            Text("فتح", fontSize = 12.sp)
                        }
                    }

                    OutlinedTextField(
                        value = surahFilter,
                        onValueChange = { surahFilter = it },
                        placeholder = { Text("ابحث عن اسم السورة...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(filteredSurahs, key = { it.id }) { s ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        currentSurahId = s.id
                                        val firstP = allQuran[s.id.toString()]?.firstOrNull()?.p ?: 1
                                        currentPage = firstP
                                        AppStateStore.updatePrefs(context) { it.copy(selectedSurahId = s.id) }
                                        showJumpDialog = false
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${s.id}. سورة ${s.nameAr}", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text("${s.ayahCount} آية · ${s.revelationType}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            HorizontalDivider(color = borderColor.copy(alpha = 0.5f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showJumpDialog = false }) { Text("إغلاق") }
            }
        )
    }
}
