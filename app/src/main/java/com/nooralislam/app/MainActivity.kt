package com.nooralislam.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nooralislam.app.data.AppStateStore
import com.nooralislam.app.data.QuranRepository
import com.nooralislam.app.notifications.NotificationScheduler
import com.nooralislam.app.service.AdhanForegroundService
import com.nooralislam.app.ui.NoorAlIslamTheme
import com.nooralislam.app.ui.NoorColors
import com.nooralislam.app.ui.screens.GamesScreen
import com.nooralislam.app.ui.screens.HomeScreen
import com.nooralislam.app.ui.screens.QuranScreen
import com.nooralislam.app.ui.screens.StoriesScreen
import com.nooralislam.app.ui.screens.WorshipScreen
import com.nooralislam.app.utils.PrayerQiblaMath
import com.nooralislam.app.widget.PrayerWidgetProvider
import kotlinx.coroutines.delay
import java.util.Calendar

enum class MainNavTab(val labelAr: String, val icon: ImageVector) {
    HOME("الرئيسية", Icons.Filled.Home),
    QURAN("القرآن", Icons.AutoMirrored.Filled.MenuBook),
    STORIES("القصص", Icons.Filled.Groups),
    GAMES("المسابقات", Icons.Filled.EmojiEvents),
    WORSHIP("العبادات", Icons.Filled.Explore)
}

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_MUTE_SHORTCUT = "com.nooralislam.app.ACTION_SHORTCUT_MUTE_ADHAN"
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        NotificationScheduler.rescheduleAll(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        requestAppPermissions()
        NotificationScheduler.rescheduleAll(this)
        PrayerWidgetProvider.updateAllWidgets(this)

        setContent {
            val context = LocalContext.current
            val stateTick by AppStateStore.stateTick.collectAsState()
            val prefs = remember(stateTick) { AppStateStore.loadPrefs(context) }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                NoorAlIslamTheme(darkTheme = prefs.isDark) {
                    NoorAlIslamRoot(
                        prefs = prefs,
                        onToggleDark = {
                            AppStateStore.updatePrefs(context) { it.copy(isDark = !it.isDark) }
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == ACTION_MUTE_SHORTCUT || intent?.action == "com.nooralislam.app.MUTE_ADHAN") {
            AdhanForegroundService.stopPlayback(this)
            PrayerWidgetProvider.updateAllWidgets(this)
        }
    }

    private fun requestAppPermissions() {
        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }
}

@Composable
fun NoorAlIslamRoot(
    prefs: com.nooralislam.app.data.AppPrefsState,
    onToggleDark: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(MainNavTab.HOME) }
    var worshipSubTab by remember { mutableIntStateOf(0) }
    var quranInitialSubTab by remember { mutableIntStateOf(0) }
    val isAdhanPlaying by AdhanForegroundService.isPlaying.collectAsState()

    var nowTick by remember { mutableStateOf(Calendar.getInstance()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowTick = Calendar.getInstance()
            delay(1000L)
        }
    }

    val citiesBundle = remember { QuranRepository.getCities(context) }
    val activeCity = remember(prefs.cityId) {
        citiesBundle.cities.find { it.id == prefs.cityId } ?: citiesBundle.cities.first()
    }
    val activeMethod = remember(prefs.methodId) {
        citiesBundle.methods.find { it.id == prefs.methodId } ?: citiesBundle.methods.first()
    }
    val adjustments = remember(prefs) { AppStateStore.getMinutesAdjustmentMap(context) }
    val prayerTimes = remember(nowTick.get(Calendar.DAY_OF_YEAR), prefs.cityId, prefs.methodId, prefs.asrHanafi, adjustments) {
        PrayerQiblaMath.calculatePrayerTimes(
            cal = nowTick,
            lat = activeCity.lat,
            lng = activeCity.lng,
            tzHours = activeCity.timezoneOffsetHours,
            fajrAngle = activeMethod.fajrAngle,
            ishaAngle = activeMethod.ishaAngle,
            isUmmAlQura = activeMethod.id == "umm_alqura",
            asrFactor = if (prefs.asrHanafi) 2 else 1,
            adjustments = adjustments
        )
    }
    val nextPrayer = remember(nowTick, prayerTimes) {
        PrayerQiblaMath.getNextPrayer(prayerTimes, nowTick)
    }
    val hijriText = remember(nowTick.get(Calendar.DAY_OF_YEAR)) {
        PrayerQiblaMath.getHijriFormatted(nowTick)
    }

    val isDark = prefs.isDark
    val borderColor = if (isDark) NoorColors.BorderDark else NoorColors.BorderLight
    val headerBg = if (isDark) NoorColors.DarkBg else NoorColors.CreamBg
    val subStripBg = if (isDark) NoorColors.DarkSurface else Color.White
    val emeraldAccent = if (isDark) NoorColors.EmeraldBright else NoorColors.EmeraldPrimary

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth().background(headerBg)) {
                // Tier 1: Brand Top Bar (Matches Web Top Bar)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { activeTab = MainNavTab.HOME }
                    ) {
                        Surface(
                            modifier = Modifier.size(36.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0B3449),
                            border = BorderStroke(1.dp, NoorColors.GoldAccent.copy(alpha = 0.5f))
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.noor_logo),
                                contentDescription = "شعار نور الإسلام",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "نور الإسلام",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = emeraldAccent
                        )
                    }

                    OutlinedButton(
                        onClick = onToggleDark,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, borderColor),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isDark) NoorColors.DarkSurface else Color.White,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = null,
                            tint = if (isDark) NoorColors.GoldSoft else NoorColors.EmeraldPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isDark) "نهاري" else "ليلي",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                HorizontalDivider(color = borderColor, thickness = 1.dp)

                // Tier 2: Utility Strip (Hijri · City · Next Prayer Countdown · Quick Mute Adhan)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(subStripBg)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$hijriText · ${activeCity.nameAr}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable {
                                worshipSubTab = 0
                                activeTab = MainNavTab.WORSHIP
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = emeraldAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "القادمة: ${nextPrayer.labelAr} (${PrayerQiblaMath.formatPrayerTime(nextPrayer.timeHours, prefs.use12Hour)}) · ${PrayerQiblaMath.formatCountdown(nextPrayer.remainingMillis)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = emeraldAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        onClick = {
                            AdhanForegroundService.stopPlayback(context)
                            PrayerWidgetProvider.updateAllWidgets(context)
                        },
                        shape = RoundedCornerShape(9.dp),
                        color = if (isAdhanPlaying) NoorColors.StatusMissed else Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            if (isAdhanPlaying) NoorColors.StatusMissed else borderColor
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VolumeOff,
                                contentDescription = "كتم الأذان",
                                tint = if (isAdhanPlaying) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isAdhanPlaying) "كتم الآن" else "كتم الأذان",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isAdhanPlaying) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider(color = borderColor, thickness = 1.dp)
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = if (isDark) NoorColors.DarkSurface else Color.White,
                tonalElevation = 0.dp
            ) {
                MainNavTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { activeTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.labelAr
                            )
                        },
                        label = {
                            Text(
                                text = tab.labelAr,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = emeraldAccent,
                            selectedTextColor = emeraldAccent,
                            indicatorColor = emeraldAccent.copy(alpha = 0.14f),
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                MainNavTab.HOME -> HomeScreen(
                    prefs = prefs,
                    prayerTimes = prayerTimes,
                    nextPrayer = nextPrayer,
                    hijriText = hijriText,
                    cityName = activeCity.nameAr,
                    onNavigate = { target, sub ->
                        if (target == MainNavTab.WORSHIP && sub != null) worshipSubTab = sub
                        if (target == MainNavTab.QURAN && sub != null) quranInitialSubTab = sub
                        activeTab = target
                    }
                )
                MainNavTab.QURAN -> QuranScreen(
                    prefs = prefs,
                    initialSubTab = quranInitialSubTab
                )
                MainNavTab.STORIES -> StoriesScreen(prefs = prefs)
                MainNavTab.GAMES -> GamesScreen(prefs = prefs)
                MainNavTab.WORSHIP -> WorshipScreen(
                    prefs = prefs,
                    prayerTimes = prayerTimes,
                    nextPrayer = nextPrayer,
                    activeCity = activeCity,
                    activeSubTab = worshipSubTab,
                    onSelectSubTab = { worshipSubTab = it }
                )
            }
        }
    }
}
