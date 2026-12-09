package com.oman.prayertimes.ui.screens
import com.oman.prayertimes.ui.components.AboutTab
import com.oman.prayertimes.ui.components.OccasionsCalendarTab

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.oman.prayertimes.data.local.PrayerStorage
import com.oman.prayertimes.data.model.DailyPrayerTimes
import com.oman.prayertimes.data.model.OmanWilayat
import com.oman.prayertimes.data.model.OmanWilayatsRepository
import com.oman.prayertimes.data.remote.MaraPrayerScraper
import com.oman.prayertimes.notifications.PrayerNotificationHelper
import com.oman.prayertimes.utils.LocationHelper
import com.oman.prayertimes.utils.TimeFormatHelper
import com.oman.prayertimes.widget.PrayerWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerAppScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storage = remember { PrayerStorage(context) }
    val scraper = remember { MaraPrayerScraper() }

    val savedTimes by storage.savedPrayerTimes.collectAsState(initial = null)
    val autoSync by storage.autoSyncEnabled.collectAsState(initial = true)

    val notifEnabled by storage.notifEnabled.collectAsState(initial = true)
    val notifSoundType by storage.notifSoundType.collectAsState(initial = "DEFAULT")
    val customSoundUri by storage.customSoundUri.collectAsState(initial = null)
    val customSoundName by storage.customSoundName.collectAsState(initial = null)

    fun extractDisplayName(uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: (uri.lastPathSegment ?: "ملف صوتي مخصص")
    }

    val pickAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val name = extractDisplayName(uri)
                storage.setCustomSound(uri.toString(), name)
                savedTimes?.let { PrayerNotificationHelper.scheduleAllPrayers(context, it) }
            }
        }
    }
    val notifDurationMin by storage.notifDurationMin.collectAsState(initial = 5)
    val notifFajr by storage.notifFajr.collectAsState(initial = true)
    val notifDhuhr by storage.notifDhuhr.collectAsState(initial = true)
    val notifAsr by storage.notifAsr.collectAsState(initial = true)
    val notifMaghrib by storage.notifMaghrib.collectAsState(initial = true)
    val notifIsha by storage.notifIsha.collectAsState(initial = true)

    var selectedTab by remember { mutableIntStateOf(0) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    BackHandler(enabled = selectedTab != 0) { selectedTab = 0 }
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    var currentWilayat by remember { mutableStateOf(OmanWilayatsRepository.wilayats.first()) }
    var isRefreshing by remember { mutableStateOf(false) }
    var countdownText by remember { mutableStateOf("--:--:--") }
    var nextPrayerName by remember { mutableStateOf("الظهر") }

    fun refreshDataForWilayat(wilayat: OmanWilayat, updateWidget: Boolean = true) {
        scope.launch {
            isRefreshing = true
            val result = scraper.fetchPrayerTimes(wilayat)
            result.getOrNull()?.let {
                val timesForWilayat = it.copy(wilayatId = wilayat.id)
                storage.savePrayerTimes(timesForWilayat)
                PrayerNotificationHelper.scheduleAllPrayers(context, timesForWilayat)
                if (updateWidget) {
                    PrayerWidgetProvider.updateAllWidgets(context)
                }
            }
            isRefreshing = false
        }
    }

    fun detectAndApplyGpsLocation() {
        LocationHelper.detectNearestWilayat(context) { detected ->
            if (detected != null) {
                currentWilayat = detected
                refreshDataForWilayat(detected, updateWidget = true)
            } else {
                refreshDataForWilayat(currentWilayat, updateWidget = true)
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            savedTimes?.let {
                scope.launch { PrayerNotificationHelper.scheduleAllPrayers(context, it) }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            detectAndApplyGpsLocation()
        } else {
            refreshDataForWilayat(currentWilayat, updateWidget = true)
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notifGranted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!notifGranted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val existing = storage.savedPrayerTimes.first()
        if (existing != null) {
            val restored = OmanWilayatsRepository.wilayats.find { it.id == existing.wilayatId }
                ?: OmanWilayatsRepository.wilayats.first()
            currentWilayat = restored
            PrayerNotificationHelper.scheduleAllPrayers(context, existing)
        }

        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            detectAndApplyGpsLocation()
        } else if (existing == null) {
            refreshDataForWilayat(currentWilayat, updateWidget = true)
        } else {
            PrayerWidgetProvider.updateAllWidgets(context)
        }
    }

    LaunchedEffect(savedTimes) {
        var tickCount = 0
        while (true) {
            savedTimes?.let { times ->
                val (name, remaining) = calculateNextPrayer(times)
                nextPrayerName = name
                countdownText = remaining
            }
            tickCount++
            if (tickCount % 60 == 0) {
                PrayerWidgetProvider.updateAllWidgets(context)
            }
            delay(1000L)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(modifier = Modifier.width(240.dp), drawerContainerColor = Color.White) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color(0xFF0B5D51), Color(0xFF073D35))))
                            .padding(horizontal = 20.dp, vertical = 28.dp)
                    ) {
                        Text("🕌", fontSize = 40.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("مواقيت الصلاة", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("سلطنة عُمان", fontSize = 14.sp, color = Color(0xFFE2E8F0))
                    }
                    Spacer(Modifier.height(12.dp))
                    listOf(
                        Triple(1, "الولايات", Icons.Default.LocationOn),
                        Triple(2, "الإعدادات", Icons.Default.Notifications),
                        Triple(5, "عن التطبيق", Icons.Default.Info)
                    ).forEach { (index, title, icon) ->
                        NavigationDrawerItem(
                            label = { Text(title) },
                            icon = { Icon(icon, contentDescription = null) },
                            selected = selectedTab == index,
                            onClick = {
                                selectedTab = index
                                scope.launch { drawerState.close() }
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = Color(0xFFD7EFEA),
                                selectedTextColor = Color(0xFF0B5D51),
                                selectedIconColor = Color(0xFF0B5D51)
                            ),
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                        )
                    }
                }
            }
        ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            when (selectedTab) {
                                1 -> "الولايات"
                                2 -> "الإعدادات"
                                3 -> "القبلة"
                                4 -> "المناسبات"
                                5 -> "عن التطبيق"
                                else -> "مواقيت الصلاة"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "القائمة")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF0B5D51),
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White
                    )
                )
            },
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.AccessTime, contentDescription = null) },
                        label = { Text("المواقيت") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { Icon(Icons.Default.Explore, contentDescription = null) },
                        label = { Text("القبلة") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 4,
                        onClick = { selectedTab = 4 },
                        icon = { Icon(imageVector = Icons.Default.CalendarMonth, contentDescription = "المناسبات") },
                        label = { Text("المناسبات") }
                    )
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF4F7F6))
                    .padding(paddingValues)
            ) {
                when (selectedTab) {
                    0 -> HomePrayerTab(
                        wilayat = currentWilayat,
                        times = savedTimes,
                        nextPrayerName = nextPrayerName,
                        countdown = countdownText,
                        isRefreshing = isRefreshing,
                        onRefreshClick = { refreshDataForWilayat(currentWilayat, updateWidget = true) }
                    )
                    1 -> WilayatSelectionTab(
                        currentWilayat = currentWilayat,
                        onSelectWilayat = { chosen ->
                            currentWilayat = chosen
                            refreshDataForWilayat(chosen, updateWidget = true)
                            selectedTab = 0
                        },
                        onAutoDetectClick = {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    )
                    2 -> SyncAndAdhanSettingsTab(
                        wilayat = currentWilayat,
                        times = savedTimes,
                        autoSync = autoSync,
                        isRefreshing = isRefreshing,
                        notifEnabled = notifEnabled,
                        soundType = notifSoundType,
                        durationMin = notifDurationMin,
                        fajrEnabled = notifFajr,
                        dhuhrEnabled = notifDhuhr,
                        asrEnabled = notifAsr,
                        maghribEnabled = notifMaghrib,
                        ishaEnabled = notifIsha,
                        onToggleAutoSync = { scope.launch { storage.setAutoSync(it) } },
                        onManualSync = { refreshDataForWilayat(currentWilayat, updateWidget = true) },
                        onToggleNotifEnabled = { enabled ->
                            scope.launch {
                                storage.setNotifEnabled(enabled)
                                savedTimes?.let { PrayerNotificationHelper.scheduleAllPrayers(context, it) }
                            }
                        },
                        onChangeSoundType = { type ->
                            scope.launch {
                                storage.setNotifSoundType(type)
                            }
                        },
                        customSoundName = customSoundName,
                        onPickCustomSound = {
                            pickAudioLauncher.launch(arrayOf("audio/*"))
                        },
                        onChangeDurationMin = { mins ->
                            scope.launch {
                                storage.setNotifDurationMin(mins)
                            }
                        },
                        onTogglePrayerNotif = { key, enabled ->
                            scope.launch {
                                storage.setPrayerNotifToggle(key, enabled)
                                savedTimes?.let { PrayerNotificationHelper.scheduleAllPrayers(context, it) }
                            }
                        },
                        onTestNotification = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                scope.launch {
                                    PrayerNotificationHelper.showAdhanNotification(
                                        context = context,
                                        prayerName = nextPrayerName,
                                        prayerTimeFormatted = TimeFormatHelper.formatPrayerTime(savedTimes?.dhuhr ?: "12:01", "\u0627\u0644\u0638\u0647\u0631"),
                                        wilayatName = currentWilayat.nameAr,
                                        notifId = 999
                                        )
                                    }
                                }
                            }
                        )
                    3 -> QiblaCompassTab(wilayat = currentWilayat)
                    4 -> OccasionsCalendarTab()
                    5 -> AboutTab()
                }
            }
        }
        }
    }
}

@Composable
fun HomePrayerTab(
    wilayat: OmanWilayat,
    times: DailyPrayerTimes?,
    nextPrayerName: String,
    countdown: String,
    isRefreshing: Boolean,
    onRefreshClick: () -> Unit
) {
    val tealPrimary = Color(0xFF0B5D51)
    val goldAccent = Color(0xFFC59B27)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.verticalGradient(
                                listOf(tealPrimary, Color(0xFF073D35))
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "ولاية ${wilayat.nameAr}",
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${times?.dateHijri ?: ""} | ${times?.dateGregorian ?: ""}",
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 13.sp
                                )
                            }
                            IconButton(onClick = onRefreshClick) {
                                if (isRefreshing) {
                                    CircularProgressIndicator(
                                        color = goldAccent,
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.Refresh,
                                        contentDescription = "تحديث",
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Surface(
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "الصلاة القادمة: $nextPrayerName",
                                    color = goldAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = countdown,
                                    color = Color.White,
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "المصدر: وزارة الأوقاف والشؤون الدينية - سلطنة عُمان",
                                    color = Color.White.copy(alpha = 0.7f),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        val prayerRows = listOf(
            "الفجر" to (times?.fajr?.let(TimeFormatHelper::to12HourArabic) ?: "--:--"),
            "الشروق" to (times?.sunrise?.let(TimeFormatHelper::to12HourArabic) ?: "--:--"),
            "الظهر" to (times?.dhuhr?.let { TimeFormatHelper.formatPrayerTime(it, "\u0627\u0644\u0638\u0647\u0631") } ?: "--:--"),
            "العصر" to (times?.asr?.let(TimeFormatHelper::to12HourArabic) ?: "--:--"),
            "المغرب" to (times?.maghrib?.let(TimeFormatHelper::to12HourArabic) ?: "--:--"),
            "العشاء" to (times?.isha?.let(TimeFormatHelper::to12HourArabic) ?: "--:--")
        )

        items(prayerRows) { (name, time) ->
            val isNext = name == nextPrayerName
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isNext) Color(0xFFE6F2F0) else Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = name,
                        fontSize = 18.sp,
                        fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                        color = if (isNext) tealPrimary else Color(0xFF1E293B)
                    )
                    Text(
                        text = time,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isNext) tealPrimary else Color(0xFF0F172A)
                    )
                }
            }
        }
    }
}

@Composable
fun WilayatSelectionTab(
    currentWilayat: OmanWilayat,
    onSelectWilayat: (OmanWilayat) -> Unit,
    onAutoDetectClick: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredWilayats = remember(searchQuery) {
        if (searchQuery.isBlank()) OmanWilayatsRepository.wilayats
        else OmanWilayatsRepository.wilayats.filter {
            it.nameAr.contains(searchQuery.trim(), ignoreCase = true) ||
                it.governorateAr.contains(searchQuery.trim(), ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Button(
            onClick = onAutoDetectClick,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B5D51))
        ) {
            Icon(Icons.Default.MyLocation, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("تحديد موقعي تلقائياً (GPS)", fontSize = 16.sp)
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("ابحث عن ولاية أو محافظة...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text("اختر الولاية يدوياً (${filteredWilayats.size}):", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filteredWilayats) { wilayat ->
                val isSelected = wilayat.id == currentWilayat.id
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) Color(0xFFE6F2F0) else Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectWilayat(wilayat) }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(wilayat.nameAr, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(wilayat.governorateAr, fontSize = 13.sp, color = Color.Gray)
                        }
                        if (isSelected) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF0B5D51)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SyncAndAdhanSettingsTab(
    wilayat: OmanWilayat,
    times: DailyPrayerTimes?,
    autoSync: Boolean,
    isRefreshing: Boolean,
    notifEnabled: Boolean,
    soundType: String,
    durationMin: Int,
    fajrEnabled: Boolean,
    dhuhrEnabled: Boolean,
    asrEnabled: Boolean,
    maghribEnabled: Boolean,
    ishaEnabled: Boolean,
    onToggleAutoSync: (Boolean) -> Unit,
    onManualSync: () -> Unit,
    onToggleNotifEnabled: (Boolean) -> Unit,
    onChangeSoundType: (String) -> Unit,
    customSoundName: String? = null,
    onPickCustomSound: () -> Unit = {},
    onChangeDurationMin: (Int) -> Unit,
    onTogglePrayerNotif: (String, Boolean) -> Unit,
    onTestNotification: () -> Unit
) {
    val tealPrimary = Color(0xFF0B5D51)
    val lastSyncFormatted = remember(times?.lastUpdated) {
        if (times?.lastUpdated != null && times.lastUpdated > 0L) {
            SimpleDateFormat("dd/MM/yyyy - hh:mm a", Locale("ar")).format(Date(times.lastUpdated))
        } else {
            "لم يتم التحديث بعد"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // بطاقة إعدادات تنبيهات الأذان
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تنبيهات الأذان", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Switch(checked = notifEnabled, onCheckedChange = onToggleNotifEnabled)
                    }

                    if (notifEnabled) {
                        HorizontalDivider()
                        Text("صوت الإشعار:", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        val soundOptions = listOf(
                            "DEFAULT" to "صوت الإشعارات الافتراضي",
                            "ALARM" to "نغمة تنبيه عالية",
                            "CUSTOM" to "ملف صوتي من الهاتف",
                            "SILENT" to "صامت (بدون صوت)"
                        )
                        soundOptions.forEach { (key, label) ->
                            val selectKey = {
                                if (key == "CUSTOM" && customSoundName == null) onPickCustomSound()
                                else onChangeSoundType(key)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectKey() }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = soundType == key,
                                    onClick = { selectKey() }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(label, fontSize = 14.sp)
                            }
                            if (key == "CUSTOM" && soundType == "CUSTOM") {
                                Surface(
                                    color = Color(0xFFF4F7F6),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 40.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "الملف الحالي:",
                                                fontSize = 12.sp,
                                                color = Color.Gray
                                            )
                                            Text(
                                                text = customSoundName ?: "لم يتم اختيار ملف بعد",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = onPickCustomSound,
                                            colors = ButtonDefaults.buttonColors(containerColor = tealPrimary)
                                        ) {
                                            Text("تغيير الملف", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider()
                        Text("مدة بقاء الإشعار على الشاشة:", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        val durationOptions = listOf(
                            1 to "دقيقة واحدة",
                            5 to "5 دقائق",
                            15 to "15 دقيقة",
                            30 to "30 دقيقة",
                            0 to "يبقى حتى إزالته يدوياً"
                        )
                        durationOptions.forEach { (mins, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onChangeDurationMin(mins) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = durationMin == mins,
                                    onClick = { onChangeDurationMin(mins) }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(label, fontSize = 14.sp)
                            }
                        }

                        HorizontalDivider()
                        Text("الصلوات المفعّلة للتنبيه:", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        val prayersToggleList = listOf(
                            Triple("fajr", "الفجر", fajrEnabled),
                            Triple("dhuhr", "الظهر", dhuhrEnabled),
                            Triple("asr", "العصر", asrEnabled),
                            Triple("maghrib", "المغرب", maghribEnabled),
                            Triple("isha", "العشاء", ishaEnabled)
                        )
                        prayersToggleList.forEach { (key, label, isOn) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(label, fontSize = 15.sp)
                                Switch(
                                    checked = isOn,
                                    onCheckedChange = { onTogglePrayerNotif(key, it) }
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onTestNotification,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("تجربة إشعار الأذان الآن")
                        }
                    }
                }
            }
        }

        // بطاقة حالة البيانات والتحديث
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("حالة البيانات والتحديث (${wilayat.nameAr})", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("المصدر الرسمي: وزارة الأوقاف والشؤون الدينية (mara.gov.om)", fontSize = 14.sp)
                    Text("آخر تحديث: $lastSyncFormatted", fontSize = 14.sp, color = tealPrimary)
                    Text("حالة المصدر: ${times?.sourceStatus ?: "غير معروف"}", fontSize = 13.sp, color = Color(0xFF92400E))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("التحديث التلقائي اليومي في الخلفية", fontSize = 15.sp)
                        Switch(checked = autoSync, onCheckedChange = onToggleAutoSync)
                    }

                    Button(
                        onClick = onManualSync,
                        enabled = !isRefreshing,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = tealPrimary)
                    ) {
                        Text(if (isRefreshing) "جاري التحديث..." else "تحديث المواقيت الآن")
                    }
                }
            }
        }
    }
}

private fun calculateNextPrayer(times: DailyPrayerTimes): Pair<String, String> {
    val now = Calendar.getInstance()
    val prayers = listOf(
        "الفجر" to times.fajr,
        "الشروق" to times.sunrise,
        "الظهر" to times.dhuhr,
        "العصر" to times.asr,
        "المغرب" to times.maghrib,
        "العشاء" to times.isha
    )

    for ((name, timeStr) in prayers) {
        val parts = timeStr.split(":")
        if (parts.size == 2) {
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, parts[0].toInt())
                set(Calendar.MINUTE, parts[1].toInt())
                set(Calendar.SECOND, 0)
            }
            if (target.after(now)) {
                val diffMillis = target.timeInMillis - now.timeInMillis
                val hours = diffMillis / (1000 * 60 * 60)
                val minutes = (diffMillis / (1000 * 60)) % 60
                val seconds = (diffMillis / 1000) % 60
                return name to String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
            }
        }
    }
    return "الفجر" to "غداً"
}
