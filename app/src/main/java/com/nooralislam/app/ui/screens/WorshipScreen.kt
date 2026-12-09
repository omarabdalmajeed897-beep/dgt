package com.nooralislam.app.ui.screens

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Widgets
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nooralislam.app.data.ADHAN_SOUNDS
import com.nooralislam.app.data.AppPrefsState
import com.nooralislam.app.data.AppStateStore
import com.nooralislam.app.data.CityInfo
import com.nooralislam.app.data.FardPrayerKey
import com.nooralislam.app.data.PrayerLogStatus
import com.nooralislam.app.data.QuranRepository
import com.nooralislam.app.notifications.NotificationScheduler
import com.nooralislam.app.notifications.PrayerAlarmReceiver
import com.nooralislam.app.service.AdhanForegroundService
import com.nooralislam.app.ui.NoorColors
import com.nooralislam.app.utils.NextPrayerInfo
import com.nooralislam.app.utils.PrayerQiblaMath
import com.nooralislam.app.utils.PrayerTimesResult
import com.nooralislam.app.widget.PrayerWidgetProvider
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorshipScreen(
    prefs: AppPrefsState,
    prayerTimes: PrayerTimesResult,
    nextPrayer: NextPrayerInfo,
    activeCity: CityInfo,
    activeSubTab: Int,
    onSelectSubTab: (Int) -> Unit
) {
    val context = LocalContext.current
    val stateTick by AppStateStore.stateTick.collectAsState()
    val isAdhanPlaying by AdhanForegroundService.isPlaying.collectAsState()

    val citiesBundle = remember { QuranRepository.getCities(context) }
    val adhkarBundle = remember { QuranRepository.getAdhkar(context) }
    val namesOfAllah = remember { QuranRepository.getNamesOfAllah(context) }
    val hadiths = remember { QuranRepository.getHadiths(context) }

    val isDark = prefs.isDark
    val cardBg = if (isDark) NoorColors.DarkSurface else Color.White
    val altBg = if (isDark) NoorColors.DarkSurfaceAlt else NoorColors.CreamBg
    val borderColor = if (isDark) NoorColors.BorderDark else NoorColors.BorderLight
    val emerald = if (isDark) NoorColors.EmeraldBright else NoorColors.EmeraldPrimary

    var showCityDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        val subTabs = listOf(
            "المواقيت والقبلة",
            "الإحصائيات",
            "الأذكار",
            "السبحة",
            "الأحاديث والأسماء",
            "الزكاة والختمة",
            "التنبيهات والقفل"
        )
        ScrollableTabRow(
            selectedTabIndex = activeSubTab.coerceIn(0, subTabs.lastIndex),
            containerColor = if (isDark) NoorColors.DarkSurface else Color.White,
            edgePadding = 8.dp
        ) {
            subTabs.forEachIndexed { idx, label ->
                Tab(
                    selected = activeSubTab == idx,
                    onClick = { onSelectSubTab(idx) },
                    text = {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (activeSubTab == idx) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (activeSubTab == idx) emerald else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }
        }

        when (activeSubTab) {
            // =========================================================================
            // 0. PRAYER TIMES, COMPASS QIBLA & 5 GENUINE OFFLINE ADHAN VOICES
            // =========================================================================
            0 -> {
                var deviceAzimuthDeg by remember { mutableFloatStateOf(0f) }
                DisposableEffect(Unit) {
                    val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
                    val rotSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                    val listener = object : SensorEventListener {
                        private val rMatrix = FloatArray(9)
                        private val orient = FloatArray(3)
                        override fun onSensorChanged(event: SensorEvent) {
                            SensorManager.getRotationMatrixFromVector(rMatrix, event.values)
                            SensorManager.getOrientation(rMatrix, orient)
                            val deg = ((Math.toDegrees(orient[0].toDouble()) + 360.0) % 360.0).toFloat()
                            deviceAzimuthDeg = deg
                        }
                        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                    }
                    if (rotSensor != null) {
                        sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
                    }
                    onDispose { sm.unregisterListener(listener) }
                }

                val qiblaBearing = remember(activeCity) {
                    PrayerQiblaMath.calculateQiblaBearing(activeCity.lat, activeCity.lng)
                }
                val kaabaKm = remember(activeCity) {
                    PrayerQiblaMath.distanceToKaabaKm(activeCity.lat, activeCity.lng).roundToInt()
                }
                val relativeAngle = ((qiblaBearing.toFloat() - deviceAzimuthDeg + 360f) % 360f)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Location & Widget Sync Card
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${activeCity.nameAr} · ${activeCity.countryAr}", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                                    Text(
                                        text = "القادمة: ${nextPrayer.labelAr} (${PrayerQiblaMath.formatPrayerTime(nextPrayer.timeHours, prefs.use12Hour)})",
                                        fontSize = 12.sp,
                                        color = emerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Button(
                                    onClick = { showCityDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary)
                                ) {
                                    Icon(Icons.Filled.LocationCity, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("تغيير المدينة", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        AppStateStore.updatePrefs(context) { it.copy(use12Hour = !it.use12Hour) }
                                        PrayerWidgetProvider.updateAllWidgets(context)
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(if (prefs.use12Hour) "نظام ١٢ ساعة" else "نظام ٢٤ ساعة", fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        AppStateStore.updatePrefs(context) { it.copy(asrHanafi = !it.asrHanafi) }
                                        NotificationScheduler.rescheduleAll(context)
                                        PrayerWidgetProvider.updateAllWidgets(context)
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(if (prefs.asrHanafi) "العصر: حنفي" else "العصر: جمهور", fontSize = 11.sp)
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    NotificationScheduler.rescheduleAll(context)
                                    PrayerWidgetProvider.updateAllWidgets(context)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Filled.Widgets, contentDescription = null, modifier = Modifier.size(16.dp), tint = emerald)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تحديث الويدجت والمنبّهات الآن", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = emerald)
                            }
                        }
                    }

                    // 5 Genuine Distinct Offline Adhan Voices Card
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.dp, NoorColors.GoldAccent.copy(alpha = 0.55f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("اختيار صوت الأذان (أصوات حقيقية بدون نت)", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = emerald)
                                if (isAdhanPlaying) {
                                    Button(
                                        onClick = { AdhanForegroundService.stopPlayback(context) },
                                        colors = ButtonDefaults.buttonColors(containerColor = NoorColors.StatusMissed),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Icon(Icons.Filled.VolumeOff, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("كتم", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            ADHAN_SOUNDS.forEach { sound ->
                                val selected = prefs.adhanSoundId == sound.id
                                Surface(
                                    onClick = {
                                        AppStateStore.updatePrefs(context) { it.copy(adhanSoundId = sound.id) }
                                        NotificationScheduler.rescheduleAll(context)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) emerald.copy(alpha = 0.12f) else altBg,
                                    border = BorderStroke(1.dp, if (selected) emerald else borderColor)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (selected) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (selected) emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sound.nameAr, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text(sound.descAr, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                AppStateStore.updatePrefs(context) { it.copy(adhanSoundId = sound.id) }
                                                AdhanForegroundService.startAdhan(
                                                    context = context,
                                                    soundId = sound.id,
                                                    title = sound.nameAr,
                                                    body = "معاينة صوت الأذان المدمج بدون إنترنت"
                                                )
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp), tint = emerald)
                                            Text("تجربة", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = emerald)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Live Qibla Compass Card
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("بوصلة القبلة الشريفة", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = "زاوية القبلة: ${qiblaBearing.roundToInt()}° · المسافة لمكة: $kaabaKm كم",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box(modifier = Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(color = NoorColors.GoldAccent.copy(alpha = 0.25f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 6f))
                                    rotate(relativeAngle) {
                                        drawLine(
                                            color = NoorColors.EmeraldPrimary,
                                            start = center,
                                            end = Offset(center.x, 18f),
                                            strokeWidth = 10f
                                        )
                                        drawCircle(
                                            color = NoorColors.GoldAccent,
                                            radius = 12f,
                                            center = Offset(center.x, 18f)
                                        )
                                    }
                                    drawCircle(color = NoorColors.EmeraldPrimary, radius = 9f, center = center)
                                }
                            }
                            Text(
                                text = "وجّه أعلى الهاتف نحو السهم الذهبي لاستقبال الكعبة المشرفة",
                                fontSize = 11.sp,
                                color = emerald,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // 1. PRAYER STATS & DAILY LOGGING
            // =========================================================================
            1 -> {
                val todayMap = remember(stateTick) { AppStateStore.getTodayPrayers(context) }
                val (logged, pct) = remember(stateTick) { AppStateStore.getTodayCommitmentStats(context) }
                val totalDays = remember(stateTick) { AppStateStore.getAllLoggedDaysCount(context) }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = NoorColors.EmeraldPrimary)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("ملخص التزامك اليوم", fontSize = 13.sp, color = Color(0xFFD1FAE5))
                                Text("$logged / 5 فروض مسجلة · الالتزام $pct%", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                Text("أيام التتبع: $totalDays · نقاط الخبرة: ${prefs.xp} XP", fontSize = 11.sp, color = Color(0xFFFDE68A))
                            }
                        }
                    }

                    FardPrayerKey.entries.forEach { fard ->
                        val cur = todayMap[fard.key] ?: PrayerLogStatus.NONE
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = cardBg),
                            border = BorderStroke(1.dp, borderColor)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("صلاة ${fard.labelAr}", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                                    Text(cur.labelAr, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = emerald)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        PrayerLogStatus.ON_TIME to "في وقتها",
                                        PrayerLogStatus.LATE to "متأخرة",
                                        PrayerLogStatus.MISSED to "لم أصلِّ"
                                    ).forEach { (st, lbl) ->
                                        val active = cur == st
                                        OutlinedButton(
                                            onClick = {
                                                AppStateStore.setPrayerStatus(context, fard, if (active) PrayerLogStatus.NONE else st)
                                                PrayerWidgetProvider.updateAllWidgets(context)
                                            },
                                            shape = RoundedCornerShape(9.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = if (active) emerald.copy(alpha = 0.16f) else Color.Transparent
                                            ),
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(vertical = 6.dp)
                                        ) {
                                            Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // 2. ADHKAR
            // =========================================================================
            2 -> {
                var selectedCat by remember { mutableStateOf(adhkarBundle.categories.firstOrNull()?.id ?: "morning") }
                val counts = remember { mutableStateMapOf<String, Int>() }
                val itemsList = remember(selectedCat) { adhkarBundle.items.filter { it.category == selectedCat } }

                Column(modifier = Modifier.fillMaxSize()) {
                    ScrollableTabRow(
                        selectedTabIndex = adhkarBundle.categories.indexOfFirst { it.id == selectedCat }.coerceAtLeast(0),
                        edgePadding = 8.dp
                    ) {
                        adhkarBundle.categories.forEach { cat ->
                            Tab(
                                selected = selectedCat == cat.id,
                                onClick = { selectedCat = cat.id },
                                text = { Text(cat.labelAr, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(itemsList, key = { it.id }) { item ->
                            val cur = counts[item.id] ?: 0
                            val done = cur >= item.targetCount
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = if (done) emerald.copy(alpha = 0.1f) else cardBg),
                                border = BorderStroke(1.dp, if (done) emerald else borderColor)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(item.title, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = emerald)
                                        Text("$cur / ${item.targetCount}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text(item.text, fontSize = 17.sp, lineHeight = 29.sp)
                                    Text(item.virtue, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Button(
                                        onClick = { if (!done) counts[item.id] = cur + 1 },
                                        enabled = !done,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (done) "تم إتمام الذكر ✓" else "عد (${item.targetCount - cur} متبقي)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // 3. ELECTRONIC TASBIH
            // =========================================================================
            3 -> {
                val phrases = listOf("سبحان الله", "الحمد لله", "الله أكبر", "أستغفر الله العظيم", "اللهم صلِّ وسلِّم على نبينا محمد")
                var activePhrase by remember { mutableStateOf(phrases[0]) }
                Column(
                    modifier = Modifier.fillMaxSize().padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("إجمالي التسبيحات المسجلة: ${prefs.tasbihLifetime}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(activePhrase, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = emerald, textAlign = TextAlign.Center)

                    Surface(
                        onClick = {
                            AppStateStore.updatePrefs(context) {
                                it.copy(tasbihCount = it.tasbihCount + 1, tasbihLifetime = it.tasbihLifetime + 1)
                            }
                        },
                        shape = CircleShape,
                        color = altBg,
                        border = BorderStroke(5.dp, NoorColors.EmeraldPrimary),
                        modifier = Modifier.size(190.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("${prefs.tasbihCount}", fontSize = 46.sp, fontWeight = FontWeight.ExtraBold, color = emerald)
                            Text("الهدف: ${prefs.tasbihTarget}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(33, 99, 100).forEach { target ->
                            OutlinedButton(
                                onClick = { AppStateStore.updatePrefs(context) { it.copy(tasbihTarget = target) } },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("$target", fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = { AppStateStore.updatePrefs(context) { it.copy(tasbihCount = 0) } },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تصفير", fontSize = 12.sp)
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        phrases.forEach { p ->
                            OutlinedButton(
                                onClick = {
                                    activePhrase = p
                                    AppStateStore.updatePrefs(context) { it.copy(tasbihCount = 0) }
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(p, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // 4. 54+ PROPHETIC HADITHS & 99 NAMES OF ALLAH
            // =========================================================================
            4 -> {
                var query by remember { mutableStateOf("") }
                var selectedTab by remember { mutableIntStateOf(0) }
                val filteredHadiths = remember(query, hadiths) {
                    val q = query.trim()
                    if (q.isBlank()) hadiths
                    else hadiths.filter { it.title.contains(q) || it.text.contains(q) || it.narrator.contains(q) }
                }
                val filteredNames = remember(query, namesOfAllah) {
                    val q = query.trim()
                    if (q.isBlank()) namesOfAllah
                    else namesOfAllah.filter { it.name.contains(q) || it.meaning.contains(q) }
                }

                Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { selectedTab = 0 },
                            colors = ButtonDefaults.buttonColors(containerColor = if (selectedTab == 0) NoorColors.EmeraldPrimary else borderColor),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("الأحاديث النبوية (${hadiths.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { selectedTab = 1 },
                            colors = ButtonDefaults.buttonColors(containerColor = if (selectedTab == 1) NoorColors.EmeraldPrimary else borderColor),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("أسماء الله الحسنى (${namesOfAllah.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("ابحث هنا...", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (selectedTab == 0) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filteredHadiths, key = { it.id }) { h ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = cardBg),
                                    border = BorderStroke(1.dp, borderColor)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("${h.id}. ${h.title}", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = emerald)
                                        Text("الراوي: ${h.narrator} · ${h.source}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("«${h.text}»", fontSize = 15.sp, lineHeight = 25.sp)
                                        Text("الفائدة: ${h.lesson}", fontSize = 12.sp, color = if (isDark) NoorColors.GoldSoft else NoorColors.GoldText)
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filteredNames, key = { it.number }) { n ->
                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = cardBg),
                                    border = BorderStroke(1.dp, borderColor)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(n.name, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = emerald)
                                            Text(n.meaning, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text("#${n.number}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // 5. ZAKAT CALCULATOR & 30-JUZ KHATMAH TRACKER
            // =========================================================================
            5 -> {
                var cashStr by remember { mutableStateOf("100000") }
                var goldGramsStr by remember { mutableStateOf("0") }
                var goldPriceStr by remember { mutableStateOf("4000") }
                val cash = cashStr.toDoubleOrNull() ?: 0.0
                val goldVal = (goldGramsStr.toDoubleOrNull() ?: 0.0) * (goldPriceStr.toDoubleOrNull() ?: 0.0)
                val totalWealth = cash + goldVal
                val nisab = 85.0 * (goldPriceStr.toDoubleOrNull() ?: 4000.0)
                val eligible = totalWealth >= nisab && nisab > 0
                val zakatDue = if (eligible) (totalWealth * 0.025).roundToInt() else 0

                val completedJuz = remember(stateTick) { AppStateStore.getCompletedJuzSet(context) }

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
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("حاسبة الزكاة الشرعية (٢.٥٪)", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = emerald)
                            OutlinedTextField(value = cashStr, onValueChange = { cashStr = it.filter { c -> c.isDigit() } }, label = { Text("النقد والمدخرات") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = goldGramsStr, onValueChange = { goldGramsStr = it.filter { c -> c.isDigit() } }, label = { Text("الذهب بالجرام (عيار ٢٤)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = goldPriceStr, onValueChange = { goldPriceStr = it.filter { c -> c.isDigit() } }, label = { Text("سعر جرام الذهب اليوم") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Text(
                                text = if (eligible) "الزكاة الواجبة: $zakatDue" else "لم يبلغ النصاب (${nisab.roundToInt()})",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = emerald
                            )
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("متابع ختمة القرآن (${completedJuz.size} / 30 جزء)", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (juz in 1..30) {
                                    val done = completedJuz.contains(juz)
                                    Surface(
                                        onClick = { AppStateStore.toggleJuz(context, juz) },
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (done) NoorColors.EmeraldPrimary else altBg,
                                        border = BorderStroke(1.dp, if (done) NoorColors.EmeraldPrimary else borderColor)
                                    ) {
                                        Text(
                                            text = "ج $juz",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (done) Color.White else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // 6. SETTINGS, LOCK-SCREEN ADHAN & HUMAN SALAWAT VOICE REMINDER
            // =========================================================================
            else -> {
                val pm = remember { context.getSystemService(Context.POWER_SERVICE) as PowerManager }
                val am = remember { context.getSystemService(Context.ALARM_SERVICE) as AlarmManager }
                val ignoringBattery = remember { pm.isIgnoringBatteryOptimizations(context.packageName) }
                val canExactAlarms = remember {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Lock-screen & Battery Optimization Exemption Card
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = NoorColors.EmeraldPrimary.copy(alpha = 0.09f)),
                        border = BorderStroke(1.dp, emerald)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = emerald)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("تشغيل الأذان والهاتف مقفل (في الخلفية)", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = emerald)
                            }
                            Text(
                                text = if (ignoringBattery) "ممتاز: التطبيق مستثنى من تقييد البطارية ويعمل عند غلق الشاشة." else "مهم: اسمح باستثناء البطارية حتى يعمل الأذان وصوت الصلاة على النبي والهاتف مقفل تماماً.",
                                fontSize = 12.sp
                            )
                            if (!ignoringBattery) {
                                Button(
                                    onClick = {
                                        runCatching {
                                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            }
                                            context.startActivity(intent)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("تفعيل العمل والهاتف مقفل الآن", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canExactAlarms) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply { data = Uri.parse("package:${context.packageName}") })
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("منح إذن المنبه الدقيق للأندرويد", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Human Voice Salawat Periodic Reminder Card
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.dp, NoorColors.GoldAccent.copy(alpha = 0.6f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("تذكير «صلِّ على محمد ﷺ» (صوت إنسان فقط)", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                                    Text("ينطق بصوت إنسان حقيقي «صلِّ على محمد» فقط بدون نت حتى مع قفل الهاتف.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = prefs.salawatEnabled,
                                    onCheckedChange = { v ->
                                        AppStateStore.updatePrefs(context) { it.copy(salawatEnabled = v) }
                                        NotificationScheduler.rescheduleAll(context)
                                    }
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(15, 30, 60, 120).forEach { m ->
                                    val act = prefs.salawatIntervalMinutes == m
                                    OutlinedButton(
                                        onClick = {
                                            AppStateStore.updatePrefs(context) { it.copy(salawatIntervalMinutes = m) }
                                            NotificationScheduler.rescheduleAll(context)
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = if (act) emerald.copy(alpha = 0.14f) else Color.Transparent
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (m < 60) "$m د" else "${m / 60} س", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        AdhanForegroundService.startSalawatVoice(
                                            context = context,
                                            title = "تذكير بالصلاة على النبي ﷺ",
                                            phrase = "صلِّ على محمد ﷺ"
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = NoorColors.GoldAccent),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تجربة الصوت البشري الآن", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                if (isAdhanPlaying) {
                                    Button(
                                        onClick = { AdhanForegroundService.stopPlayback(context) },
                                        colors = ButtonDefaults.buttonColors(containerColor = NoorColors.StatusMissed),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("كتم", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // Post-Prayer 20-Min Check-In & Prayer Alerts Card
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("تشغيل الأذان التلقائي للصلوات الخمس", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text("إطلاق الأذان بالكامل عبر الخدمة الأمامية عند كل صلاة", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = prefs.notificationsEnabled,
                                    onCheckedChange = { v ->
                                        AppStateStore.updatePrefs(context) { it.copy(notificationsEnabled = v) }
                                        NotificationScheduler.rescheduleAll(context)
                                    }
                                )
                            }

                            HorizontalDivider(color = borderColor)

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("إشعار «هل صليت؟» بعد ثلث ساعة (٢٠ دقيقة)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text("تسجيل صلاتك مباشرة من الإشعار دون فتح التطبيق", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = prefs.postPrayerCheckInEnabled,
                                    onCheckedChange = { v ->
                                        AppStateStore.updatePrefs(context) { it.copy(postPrayerCheckInEnabled = v) }
                                        NotificationScheduler.rescheduleAll(context)
                                    }
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val testIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
                                        action = PrayerAlarmReceiver.ACTION_POST_PRAYER_CHECKIN
                                        putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_KEY, "dhuhr")
                                        putExtra(PrayerAlarmReceiver.EXTRA_TIME_TEXT, PrayerQiblaMath.formatPrayerTime(prayerTimes.dhuhr, prefs.use12Hour))
                                    }
                                    context.sendBroadcast(testIntent)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp), tint = emerald)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تجربة إشعار «هل صليت؟» الآن", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = emerald)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCityDialog) {
        var citySearch by remember { mutableStateOf("") }
        val filteredCities = remember(citySearch) {
            val q = citySearch.trim()
            if (q.isBlank()) citiesBundle.cities else citiesBundle.cities.filter { it.nameAr.contains(q) || it.countryAr.contains(q) }
        }
        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            title = { Text("اختر المدينة لحساب المواقيت", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = citySearch,
                        onValueChange = { citySearch = it },
                        placeholder = { Text("ابحث عن المدينة...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.height(250.dp)) {
                        items(filteredCities, key = { it.id }) { c ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppStateStore.updatePrefs(context) { it.copy(cityId = c.id, methodId = c.method) }
                                        NotificationScheduler.rescheduleAll(context)
                                        PrayerWidgetProvider.updateAllWidgets(context)
                                        showCityDialog = false
                                    }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${c.nameAr} (${c.countryAr})", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                if (c.id == activeCity.id) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = emerald, modifier = Modifier.size(16.dp))
                                }
                            }
                            HorizontalDivider(color = borderColor.copy(alpha = 0.5f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCityDialog = false }) { Text("إغلاق") }
            }
        )
    }
}
