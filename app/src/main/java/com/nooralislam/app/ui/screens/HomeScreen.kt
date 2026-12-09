package com.nooralislam.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BellActive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompassCalibration
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nooralislam.app.MainNavTab
import com.nooralislam.app.R
import com.nooralislam.app.data.AppPrefsState
import com.nooralislam.app.data.AppStateStore
import com.nooralislam.app.data.FardPrayerKey
import com.nooralislam.app.data.PrayerLogStatus
import com.nooralislam.app.ui.NoorColors
import com.nooralislam.app.utils.NextPrayerInfo
import com.nooralislam.app.utils.PrayerQiblaMath
import com.nooralislam.app.utils.PrayerTimesResult
import com.nooralislam.app.widget.PrayerWidgetProvider
import java.util.Calendar
import kotlin.math.ceil

private data class DailyVerseItem(val text: String, val ref: String)

private val DAILY_VERSES = listOf(
    DailyVerseItem(
        "الَّذِينَ آمَنُوا وَتَطْمَئِنُّ قُلُوبُهُم بِذِكْرِ اللَّهِ ۗ أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ",
        "سورة الرعد · الآية ٢٨"
    ),
    DailyVerseItem(
        "إِنَّ مَعَ الْعُسْرِ يُسْرًا ۝ فَإِذَا فَرَغْتَ فَانصَبْ ۝ وَإِلَىٰ رَبِّكَ فَارْغَب",
        "سورة الشرح · الآيات ٦–٨"
    ),
    DailyVerseItem(
        "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ",
        "سورة البقرة · الآية ٢٠١"
    )
)

@Composable
fun HomeScreen(
    prefs: AppPrefsState,
    prayerTimes: PrayerTimesResult,
    nextPrayer: NextPrayerInfo,
    hijriText: String,
    cityName: String,
    onNavigate: (MainNavTab, Int?) -> Unit
) {
    val context = LocalContext.current
    val stateTick by AppStateStore.stateTick.collectAsState()
    val todayPrayers = remember(stateTick) { AppStateStore.getTodayPrayers(context) }
    val (_, _) = remember(stateTick) { AppStateStore.getTodayCommitmentStats(context) }
    val onTimeCount = remember(todayPrayers) {
        FardPrayerKey.entries.count { todayPrayers[it.key] == PrayerLogStatus.ON_TIME }
    }

    val isDark = prefs.isDark
    val cardBg = if (isDark) NoorColors.DarkSurface else Color.White
    val altBg = if (isDark) NoorColors.DarkSurfaceAlt else NoorColors.CreamBg
    val borderColor = if (isDark) NoorColors.BorderDark else NoorColors.BorderLight
    val emerald = if (isDark) NoorColors.EmeraldBright else NoorColors.EmeraldPrimary

    val dayIdx = remember { Calendar.getInstance().get(Calendar.DAY_OF_MONTH) % DAILY_VERSES.size }
    val dailyVerse = DAILY_VERSES[dayIdx]
    val remainingMin = ceil(nextPrayer.remainingMillis / 60_000.0).toInt()
    val withinHalfHour = nextPrayer.remainingMillis in 1L..1_800_000L

    val prayerRows = listOf(
        Triple("fajr", "الفجر", prayerTimes.fajr),
        Triple("sunrise", "الشروق", prayerTimes.sunrise),
        Triple("dhuhr", "الظهر", prayerTimes.dhuhr),
        Triple("asr", "العصر", prayerTimes.asr),
        Triple("maghrib", "المغرب", prayerTimes.maghrib),
        Triple("isha", "العشاء", prayerTimes.isha)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Pre-Prayer 30-Minute Alert Card
        if (withinHalfHour) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = NoorColors.GoldAccent.copy(alpha = 0.14f)),
                    border = BorderStroke(1.dp, NoorColors.GoldAccent)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BellActive,
                            contentDescription = null,
                            tint = if (isDark) NoorColors.GoldSoft else NoorColors.GoldText,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "تذكير نصف الساعة: متبقي $remainingMin دقيقة على أذان ${nextPrayer.labelAr} — تهيّأ للصلاة في وقتها.",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) NoorColors.GoldSoft else NoorColors.GoldText
                        )
                    }
                }
            }
        }

        // Main Hero Editorial Card (Matches Web HomeView Section 1)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(1.dp, borderColor)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "$hijriText · $cityName",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = "رفيقك اليومي في رحاب القرآن الكريم والذكر وسير الأنبياء والصحابة",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 29.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = "تصفّح صفحات المصحف الكامل (٦٠٤ صفحات) بالتفسير الميسر، استمع لـ ٣٦ قارئاً بدون نت، تابع مواقيت الصلاة والقبلة، واختبر حفظك في التسميع بالمايك.",
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Emerald Live Next Prayer Banner
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = NoorColors.EmeraldPrimary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(NoorColors.EmeraldPrimary, NoorColors.EmeraldDark)
                                    )
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "الصلاة القادمة في $cityName",
                                    fontSize = 11.sp,
                                    color = Color(0xFFD1FAE5)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${nextPrayer.labelAr} — ${PrayerQiblaMath.formatPrayerTime(nextPrayer.timeHours, prefs.use12Hour)}",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "الوقت المتبقي",
                                    fontSize = 11.sp,
                                    color = Color(0xFFD1FAE5)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = PrayerQiblaMath.formatCountdown(nextPrayer.remainingMillis),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFFDE68A)
                                )
                            }
                        }
                    }

                    // 6 Prayer Times Strip (3 columns x 2 rows)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (rowIndex in 0 until 2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (colIndex in 0 until 3) {
                                    val (k, labelAr, hr) = prayerRows[rowIndex * 3 + colIndex]
                                    val isNext = k == nextPrayer.key
                                    Surface(
                                        onClick = { onNavigate(MainNavTab.WORSHIP, 0) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isNext) {
                                            NoorColors.EmeraldPrimary.copy(alpha = if (isDark) 0.30f else 0.12f)
                                        } else {
                                            altBg
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isNext) emerald else borderColor
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = labelAr,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isNext) emerald else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = PrayerQiblaMath.formatPrayerTime(hr, prefs.use12Hour),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isNext) emerald else MaterialTheme.colorScheme.onSurface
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

        // Hero Visual Image Card with Ayah of the Day (Matches Web Section 1 Right)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.fillMaxWidth().height(210.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.hero_mosque_arch),
                        contentDescription = "فناء مسجد إسلامي بأقواس",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.25f),
                                        Color.Black.copy(alpha = 0.85f)
                                    )
                                )
                            )
                            .padding(18.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "آية اليوم وتدبر",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFDE68A)
                            )
                            Text(
                                text = "﴿${dailyVerse.text}﴾",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 28.sp,
                                color = Color.White
                            )
                            Text(
                                text = dailyVerse.ref,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }
                    }
                }
            }
        }

        // Always-Active Daily Challenge: 5 Obligatory Prayers
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(1.dp, borderColor)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "التحدي اليومي الدائم — الصلوات الخمس",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "اضغط لتسجيل صلواتك في وقتها وإضافتها للويدجت والإحصائيات.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onNavigate(MainNavTab.WORSHIP, 1) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NoorColors.EmeraldPrimary),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(Icons.Filled.BarChart, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "$onTimeCount / 5 · الإحصائيات",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // 5 Prayer Status Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FardPrayerKey.entries.forEach { fard ->
                            val st = todayPrayers[fard.key] ?: PrayerLogStatus.NONE
                            val isOnTime = st == PrayerLogStatus.ON_TIME
                            val pillBg = when (st) {
                                PrayerLogStatus.ON_TIME -> NoorColors.EmeraldPrimary
                                PrayerLogStatus.LATE -> NoorColors.GoldAccent.copy(alpha = 0.2f)
                                PrayerLogStatus.MISSED -> NoorColors.StatusMissed.copy(alpha = 0.16f)
                                PrayerLogStatus.NONE -> altBg
                            }
                            val pillBorder = when (st) {
                                PrayerLogStatus.ON_TIME -> NoorColors.EmeraldPrimary
                                PrayerLogStatus.LATE -> NoorColors.GoldAccent
                                PrayerLogStatus.MISSED -> NoorColors.StatusMissed
                                PrayerLogStatus.NONE -> borderColor
                            }
                            val pillText = when (st) {
                                PrayerLogStatus.ON_TIME -> Color.White
                                PrayerLogStatus.LATE -> if (isDark) NoorColors.GoldSoft else NoorColors.GoldText
                                PrayerLogStatus.MISSED -> NoorColors.StatusMissed
                                PrayerLogStatus.NONE -> MaterialTheme.colorScheme.onSurface
                            }
                            Surface(
                                onClick = {
                                    val nextStatus = if (isOnTime) PrayerLogStatus.NONE else PrayerLogStatus.ON_TIME
                                    AppStateStore.setPrayerStatus(context, fard, nextStatus)
                                    PrayerWidgetProvider.updateAllWidgets(context)
                                },
                                shape = RoundedCornerShape(11.dp),
                                color = pillBg,
                                border = BorderStroke(1.dp, pillBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = if (isOnTime) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = pillText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = fard.labelAr.removePrefix("ال"),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = pillText,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Illustrated Quran & Qibla Feature Cards (Matches Web Feature Cards)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IllustratedFeatureCard(
                    modifier = Modifier.weight(1f),
                    imageRes = R.drawable.quran_manuscript_art,
                    title = "المصحف والتفسير",
                    subtitle = "٦٠٤ صفحات متصلة + تفسير الآيات",
                    cardBg = cardBg,
                    borderColor = borderColor,
                    onClick = { onNavigate(MainNavTab.QURAN, 0) }
                )
                IllustratedFeatureCard(
                    modifier = Modifier.weight(1f),
                    imageRes = R.drawable.kaaba_qibla_compass,
                    title = "القبلة والأذان",
                    subtitle = "أصوات أذان حقيقية بدون نت",
                    cardBg = cardBg,
                    borderColor = borderColor,
                    onClick = { onNavigate(MainNavTab.WORSHIP, 0) }
                )
            }
        }

        // Quick Section Grid (Tasmie Mic, Stories, Quizzes, Adhkar)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickSquareTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.Mic,
                    title = "التسميع بالمايك",
                    subtitle = "كتابة وتصحيح مباشر",
                    accent = emerald,
                    cardBg = cardBg,
                    borderColor = borderColor,
                    onClick = { onNavigate(MainNavTab.QURAN, 2) }
                )
                QuickSquareTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.Favorite,
                    title = "الأذكار والسبحة",
                    subtitle = "حصن المسلم كامل",
                    accent = NoorColors.GoldAccent,
                    cardBg = cardBg,
                    borderColor = borderColor,
                    onClick = { onNavigate(MainNavTab.WORSHIP, 2) }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickSquareTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.Groups,
                    title = "الأنبياء والصحابة",
                    subtitle = "٢٥ نبياً و٥٥ صحابياً",
                    accent = emerald,
                    cardBg = cardBg,
                    borderColor = borderColor,
                    onClick = { onNavigate(MainNavTab.STORIES, null) }
                )
                QuickSquareTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.EmojiEvents,
                    title = "١٠٠ مرحلة وألعاب",
                    subtitle = "نقاطك: ${prefs.xp} XP",
                    accent = NoorColors.GoldAccent,
                    cardBg = cardBg,
                    borderColor = borderColor,
                    onClick = { onNavigate(MainNavTab.GAMES, null) }
                )
            }
        }
    }
}

@Composable
private fun IllustratedFeatureCard(
    modifier: Modifier = Modifier,
    imageRes: Int,
    title: String,
    subtitle: String,
    cardBg: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            )
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
private fun QuickSquareTile(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    cardBg: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
