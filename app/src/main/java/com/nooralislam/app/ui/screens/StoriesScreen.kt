package com.nooralislam.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.nooralislam.app.data.ProphetStory
import com.nooralislam.app.data.QuranRepository
import com.nooralislam.app.data.SahabiStory
import com.nooralislam.app.ui.NoorColors

@Composable
fun StoriesScreen(prefs: AppPrefsState) {
    val context = LocalContext.current
    val stateTick by AppStateStore.stateTick.collectAsState()
    val readIds = remember(stateTick) { AppStateStore.getReadStories(context) }

    val prophets = remember { QuranRepository.getProphets(context) }
    val sahaba = remember { QuranRepository.getSahaba(context) }

    var tab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var activeProphet by remember { mutableStateOf<ProphetStory?>(null) }
    var activeSahabi by remember { mutableStateOf<SahabiStory?>(null) }

    val isDark = prefs.isDark
    val cardBg = if (isDark) NoorColors.DarkSurface else Color.White
    val borderColor = if (isDark) NoorColors.BorderDark else NoorColors.BorderLight
    val emerald = if (isDark) NoorColors.EmeraldBright else NoorColors.EmeraldPrimary

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { tab = 0 },
                colors = ButtonDefaults.buttonColors(containerColor = if (tab == 0) NoorColors.EmeraldPrimary else borderColor),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("قصص الأنبياء (${prophets.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { tab = 1 },
                colors = ButtonDefaults.buttonColors(containerColor = if (tab == 1) NoorColors.EmeraldPrimary else borderColor),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("سير الصحابة (${sahaba.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("ابحث بالاسم أو القصة...", fontSize = 12.sp) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (tab == 0) {
            val filtered = remember(prophets, search) {
                val q = search.trim()
                if (q.isBlank()) prophets else prophets.filter { it.nameAr.contains(q) || it.titleAr.contains(q) || it.summary.contains(q) }
            }
            LazyColumn(
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { p ->
                    val isRead = readIds.contains("prophet_${p.id}")
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { activeProphet = p },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.dp, if (isRead) emerald else borderColor)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${p.order}. ${p.nameAr} — ${p.titleAr}", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = emerald, modifier = Modifier.weight(1f))
                                Icon(
                                    imageVector = if (isRead) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isRead) emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text("${p.eraOrPeople} · ذُكر ${p.quranMentions} مرة · ${p.keySurahs}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(p.summary, fontSize = 12.sp, lineHeight = 19.sp)
                        }
                    }
                }
            }
        } else {
            val filtered = remember(sahaba, search) {
                val q = search.trim()
                if (q.isBlank()) sahaba else sahaba.filter { it.nameAr.contains(q) || it.titleAr.contains(q) || it.summary.contains(q) }
            }
            LazyColumn(
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { s ->
                    val isRead = readIds.contains("sahabi_${s.id}")
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { activeSahabi = s },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.dp, if (isRead) emerald else borderColor)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${s.order}. ${s.nameAr} — ${s.titleAr}", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = emerald, modifier = Modifier.weight(1f))
                                Icon(
                                    imageVector = if (isRead) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isRead) emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(s.category, fontSize = 11.sp, color = if (isDark) NoorColors.GoldSoft else NoorColors.GoldText, fontWeight = FontWeight.Bold)
                            Text(s.summary, fontSize = 12.sp, lineHeight = 19.sp)
                        }
                    }
                }
            }
        }
    }

    activeProphet?.let { p ->
        val storyKey = "prophet_${p.id}"
        val isRead = readIds.contains(storyKey)
        AlertDialog(
            onDismissRequest = { activeProphet = null },
            title = { Text("${p.nameAr} — ${p.titleAr}", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(modifier = Modifier.height(340.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    p.paragraphs.forEach { para ->
                        Text(para, fontSize = 13.sp, lineHeight = 22.sp)
                    }
                    if (p.miracles.isNotEmpty()) {
                        HorizontalDivider(color = borderColor)
                        Text("المعجزات والمواقف:", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = emerald)
                        p.miracles.forEach { Text("• $it", fontSize = 12.sp) }
                    }
                    if (p.lessons.isNotEmpty()) {
                        HorizontalDivider(color = borderColor)
                        Text("الدروس المستفادة:", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (isDark) NoorColors.GoldSoft else NoorColors.GoldText)
                        p.lessons.forEach { Text("• $it", fontSize = 12.sp) }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { AppStateStore.toggleReadStory(context, storyKey) },
                    colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary)
                ) {
                    Text(if (isRead) "تمت القراءة ✓" else "تحديد كمقروءة", fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { activeProphet = null }) { Text("إغلاق") }
            }
        )
    }

    activeSahabi?.let { s ->
        val storyKey = "sahabi_${s.id}"
        val isRead = readIds.contains(storyKey)
        AlertDialog(
            onDismissRequest = { activeSahabi = null },
            title = { Text("${s.nameAr} — ${s.titleAr}", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(modifier = Modifier.height(340.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    s.story.forEach { para ->
                        Text(para, fontSize = 13.sp, lineHeight = 22.sp)
                    }
                    HorizontalDivider(color = borderColor)
                    Text("من فضائله ومناقبه: ${s.keyVirtue}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = emerald)
                }
            },
            confirmButton = {
                Button(
                    onClick = { AppStateStore.toggleReadStory(context, storyKey) },
                    colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary)
                ) {
                    Text(if (isRead) "تمت القراءة ✓" else "تحديد كمقروءة", fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { activeSahabi = null }) { Text("إغلاق") }
            }
        )
    }
}
