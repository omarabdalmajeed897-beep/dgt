package com.nooralislam.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nooralislam.app.data.AppPrefsState
import com.nooralislam.app.data.AppStateStore
import com.nooralislam.app.data.QuizStage
import com.nooralislam.app.data.QuranRepository
import com.nooralislam.app.ui.NoorColors

@Composable
fun GamesScreen(prefs: AppPrefsState) {
    val context = LocalContext.current
    val stateTick by AppStateStore.stateTick.collectAsState()
    val stageScores = remember(stateTick) { AppStateStore.getStageScores(context) }

    val stages = remember { QuranRepository.getQuizStages(context) }
    val puzzles = remember { QuranRepository.getVersePuzzles(context) }

    var mode by remember { mutableIntStateOf(0) } // 0 = 100 Quiz Stages, 1 = Verse Puzzles
    var activeStage by remember { mutableStateOf<QuizStage?>(null) }

    val isDark = prefs.isDark
    val cardBg = if (isDark) NoorColors.DarkSurface else Color.White
    val borderColor = if (isDark) NoorColors.BorderDark else NoorColors.BorderLight
    val emerald = if (isDark) NoorColors.EmeraldBright else NoorColors.EmeraldPrimary

    if (activeStage != null) {
        val stage = activeStage!!
        var qIdx by remember(stage) { mutableIntStateOf(0) }
        var correctCount by remember(stage) { mutableIntStateOf(0) }
        var pickedIdx by remember(stage, qIdx) { mutableStateOf<Int?>(null) }
        val finished = qIdx >= stage.questions.size

        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("المرحلة ${stage.stageNumber}: ${stage.titleAr}", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = emerald)
                OutlinedButton(onClick = { activeStage = null }, shape = RoundedCornerShape(9.dp)) {
                    Text("رجوع", fontSize = 11.sp)
                }
            }

            if (finished) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.5.dp, emerald)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("أتممت المرحلة ${stage.stageNumber}!", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = emerald)
                        Text("النتيجة: $correctCount / ${stage.questions.size}", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Button(
                            onClick = { activeStage = null },
                            colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary)
                        ) {
                            Text("العودة للمراحل", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                val q = stage.questions[qIdx]
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, borderColor)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("السؤال ${qIdx + 1} من ${stage.questions.size}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(q.question, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 25.sp)

                        q.options.forEachIndexed { optIdx, optText ->
                            val answered = pickedIdx != null
                            val isCorrectOpt = optIdx == q.correctIndex
                            val isPicked = pickedIdx == optIdx
                            val bg = when {
                                answered && isCorrectOpt -> emerald.copy(alpha = 0.16f)
                                answered && isPicked && !isCorrectOpt -> NoorColors.StatusMissed.copy(alpha = 0.16f)
                                else -> Color.Transparent
                            }
                            val bCol = when {
                                answered && isCorrectOpt -> emerald
                                answered && isPicked -> NoorColors.StatusMissed
                                else -> borderColor
                            }
                            OutlinedButton(
                                onClick = {
                                    if (pickedIdx == null) {
                                        pickedIdx = optIdx
                                        if (optIdx == q.correctIndex) {
                                            correctCount++
                                            AppStateStore.updatePrefs(context) { it.copy(xp = it.xp + 10) }
                                        }
                                        AppStateStore.saveStageScore(context, stage.stageNumber, correctCount)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, bCol),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = bg),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(optText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
                            }
                        }

                        if (pickedIdx != null) {
                            Text(q.explanation, fontSize = 12.sp, color = emerald, fontWeight = FontWeight.SemiBold)
                            Button(
                                onClick = { qIdx++ },
                                colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (qIdx + 1 < stage.questions.size) "السؤال التالي" else "عرض النتيجة", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = NoorColors.EmeraldPrimary)
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("المسابقات والألعاب القرآنية", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text("${prefs.xp} XP", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFFDE68A))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { mode = 0 },
                colors = ButtonDefaults.buttonColors(containerColor = if (mode == 0) NoorColors.EmeraldPrimary else borderColor),
                modifier = Modifier.weight(1f)
            ) {
                Text("١٠٠ مرحلة دينية", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { mode = 1 },
                colors = ButtonDefaults.buttonColors(containerColor = if (mode == 1) NoorColors.EmeraldPrimary else borderColor),
                modifier = Modifier.weight(1f)
            ) {
                Text("ألغاز وأكمل الآية", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (mode == 0) {
            LazyColumn(contentPadding = PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(stages, key = { it.stageNumber }) { st ->
                    val best = stageScores[st.stageNumber] ?: 0
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.dp, if (best >= 3) emerald else borderColor)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("المرحلة ${st.stageNumber}: ${st.titleAr}", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                Text("${st.chapterTitleAr} · أعلى نتيجة: $best / ${st.questions.size}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(
                                onClick = { activeStage = st },
                                colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(if (best > 0) "إعادة" else "ابدأ", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            var pIdx by remember { mutableIntStateOf(0) }
            var pPicked by remember(pIdx) { mutableStateOf<Int?>(null) }
            val puzzle = puzzles.getOrNull(pIdx % puzzles.size.coerceAtLeast(1))
            if (puzzle != null) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, borderColor)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${puzzle.kind} · لغز ${pIdx + 1} من ${puzzles.size}", fontSize = 12.sp, color = emerald, fontWeight = FontWeight.Bold)
                        Text(puzzle.prompt, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 28.sp)
                        puzzle.options.forEachIndexed { idx, opt ->
                            val isCorrect = idx == puzzle.correctIndex
                            val answered = pPicked != null
                            OutlinedButton(
                                onClick = {
                                    if (pPicked == null) {
                                        pPicked = idx
                                        if (isCorrect) AppStateStore.updatePrefs(context) { it.copy(xp = it.xp + 15) }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (answered && isCorrect) emerald else if (answered && pPicked == idx) NoorColors.StatusMissed else borderColor
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(opt, fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
                            }
                        }
                        if (pPicked != null) {
                            Text("${puzzle.ref} — ${puzzle.hint}", fontSize = 12.sp, color = emerald, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = { pIdx = (pIdx + 1) % puzzles.size },
                                colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("اللغز التالي", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
