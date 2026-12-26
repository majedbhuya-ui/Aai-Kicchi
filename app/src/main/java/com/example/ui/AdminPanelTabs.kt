package com.example.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BillboardItem
import com.example.data.CngStickerItem
import com.example.data.CustomizationCatalog
import com.example.data.GlobalGameConfig
import com.example.data.UserProfile
import com.example.data.WeatherMode
import com.example.game.RoadConfig
import com.example.ui.theme.BrakeRed
import com.example.ui.theme.CngGreenDark
import com.example.ui.theme.CngGreenPrimary
import com.example.ui.theme.CngGreenVibrant
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepCharcoal
import com.example.ui.theme.GoldenYellow
import com.example.ui.theme.GoldenYellowLight
import com.example.ui.theme.MutedMint
import com.example.ui.theme.SurfaceContainer
import kotlin.math.roundToInt

// ---------------- TAB 1: BILLBOARDS (Up to 5 URL or compressed Photo Picker base64) ----------------
@Composable
fun AdminBillboardsTab(
    config: GlobalGameConfig,
    onChange: (GlobalGameConfig) -> Unit,
) {
    val context = LocalContext.current
    var pickingIndex by remember { mutableIntStateOf(-1) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && pickingIndex >= 0) {
            val b64 = compressUriToBase64(context, uri)
            if (b64 != null) {
                val updated = config.billboards.toMutableList()
                if (pickingIndex < updated.size) {
                    updated[pickingIndex] = updated[pickingIndex].copy(base64Image = b64, imageUrl = "")
                    onChange(config.copy(billboards = updated))
                }
            }
        }
        pickingIndex = -1
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 18.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "হাইওয়ে বিলবোর্ড (${RoadConfig.toBengaliDigits(config.billboards.size)}/৫)",
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldenYellow,
                )
                if (config.billboards.size < 5) {
                    Button(
                        onClick = {
                            val newItem = BillboardItem(
                                id = "bb_${System.currentTimeMillis()}",
                                captionBn = "নোয়াখালী হাইওয়ে বিজ্ঞাপন",
                            )
                            onChange(config.copy(billboards = config.billboards + newItem))
                        },
                        modifier = Modifier.height(48.dp).testTag("admin_add_billboard"),
                        colors = ButtonDefaults.buttonColors(containerColor = CngGreenPrimary, contentColor = CrispWhite),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("নতুন যোগ করুন")
                    }
                }
            }
        }

        itemsIndexed(config.billboards, key = { idx, item -> "${item.id}_$idx" }) { idx, item ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceContainer,
                border = BorderStroke(1.dp, GoldenYellow.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("বিলবোর্ড #${RoadConfig.toBengaliDigits(idx + 1)}", style = MaterialTheme.typography.labelLarge, color = GoldenYellowLight)
                        IconButton(
                            onClick = {
                                val next = config.billboards.toMutableList().apply { removeAt(idx) }
                                onChange(config.copy(billboards = next))
                            },
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "মুছে ফেলুন", tint = BrakeRed)
                        }
                    }

                    if (item.base64Image.isNotBlank()) {
                        val preview = remember(item.base64Image) {
                            runCatching {
                                val bytes = Base64.decode(item.base64Image, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                            }.getOrNull()
                        }
                        if (preview != null) {
                            Image(
                                bitmap = preview,
                                contentDescription = item.captionBn,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = item.captionBn,
                        onValueChange = { txt ->
                            val next = config.billboards.toMutableList()
                            next[idx] = item.copy(captionBn = txt.take(80))
                            onChange(config.copy(billboards = next))
                        },
                        label = { Text("বাংলা ক্যাপশন") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = item.imageUrl,
                        onValueChange = { url ->
                            val next = config.billboards.toMutableList()
                            next[idx] = item.copy(imageUrl = url.take(500), base64Image = if (url.isNotBlank()) "" else item.base64Image)
                            onChange(config.copy(billboards = next))
                        },
                        label = { Text("ছবির URL (অথবা নিচে আপলোড করুন)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedButton(
                        onClick = {
                            pickingIndex = idx
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        border = BorderStroke(1.dp, GoldenYellow),
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = GoldenYellow)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (item.base64Image.isNotBlank()) "ছবি পরিবর্তন করুন (আপলোড হয়েছে)" else "গ্যালারি থেকে ছবি আপলোড করুন",
                            color = GoldenYellowLight,
                        )
                    }
                }
            }
        }
    }
}

// ---------------- TAB 2: USERS & TAKA ----------------
@Composable
fun AdminUsersTab(
    users: List<UserProfile>,
    isLoading: Boolean,
    currentConfig: GlobalGameConfig,
    onRefresh: () -> Unit,
    onUpdateUser: (String, Int?, List<String>?, List<String>?, Boolean?) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(users, query) {
        if (query.isBlank()) {
            users
        } else {
            val q = query.trim().lowercase()
            users.filter {
                it.email.lowercase().contains(q) ||
                    it.displayName.lowercase().contains(q) ||
                    it.userId.lowercase().contains(q)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Gmail বা নাম খুঁজুন...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = GoldenYellow) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("admin_refresh_users"),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "রিফ্রেশ", tint = GoldenYellow)
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = GoldenYellow)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 18.dp),
            ) {
                items(filtered, key = { it.userId }) { u ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceContainer,
                        border = BorderStroke(1.dp, if (u.isBanned) BrakeRed else CngGreenVibrant.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = u.displayName.ifBlank { "প্লেয়ার" },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = CrispWhite,
                                    )
                                    Text(
                                        text = u.email.ifBlank { u.userId.take(16) },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedMint,
                                    )
                                }
                                Surface(
                                    color = if (u.isBanned) BrakeRed.copy(alpha = 0.3f) else CngGreenDark,
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = if (u.isBanned) "ব্যানড" else "৳ ${RoadConfig.toBengaliDigits(u.takaBalance.toInt())}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = if (u.isBanned) CrispWhite else GoldenYellow,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SmallAdminChip("+৳৫০০", CngGreenPrimary) {
                                    onUpdateUser(u.userId, (u.takaBalance + 500).toInt(), null, null, null)
                                }
                                SmallAdminChip("-৳১০০", Color(0xFF6B3E26)) {
                                    onUpdateUser(u.userId, (u.takaBalance - 100).coerceAtLeast(0).toInt(), null, null, null)
                                }
                                SmallAdminChip("সব আনলক", Color(0xFF1F5D78)) {
                                    val allOut = CustomizationCatalog.driverOutfits.map { it.id }
                                    val allStk = CustomizationCatalog.effectiveStickers(currentConfig).map { it.id }
                                    onUpdateUser(u.userId, null, allOut, allStk, null)
                                }
                                SmallAdminChip(
                                    label = if (u.isBanned) "আনব্যান" else "ব্যান",
                                    bg = if (u.isBanned) CngGreenDark else BrakeRed,
                                    icon = if (u.isBanned) Icons.Rounded.LockOpen else Icons.Rounded.Block,
                                ) {
                                    onUpdateUser(u.userId, null, null, null, !u.isBanned)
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
private fun SmallAdminChip(
    label: String,
    bg: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.height(48.dp),
        color = bg,
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, tint = CrispWhite, modifier = Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = CrispWhite)
        }
    }
}

// ---------------- TAB 3: DYNAMIC GARAGE & SHOP ----------------
@Composable
fun AdminShopTab(
    config: GlobalGameConfig,
    onChange: (GlobalGameConfig) -> Unit,
) {
    var newStickerTitle by remember { mutableStateOf("") }
    var newStickerPrice by remember { mutableStateOf("600") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 18.dp),
    ) {
        item {
            Text("মামার ড্রেসআপ মূল্য (৳)", style = MaterialTheme.typography.titleMedium, color = GoldenYellow)
        }
        items(CustomizationCatalog.driverOutfits, key = { "out_${it.id}" }) { outfit ->
            val currentPrice = config.outfitPrices[outfit.id] ?: outfit.priceTaka
            PriceEditorRow(title = outfit.titleBn, price = currentPrice) { next ->
                val map = config.outfitPrices.toMutableMap().apply { put(outfit.id, next) }
                onChange(config.copy(outfitPrices = map))
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text("CNG স্টিকার মূল্য (৳)", style = MaterialTheme.typography.titleMedium, color = GoldenYellow)
        }
        items(CustomizationCatalog.cngStickers, key = { "stk_${it.id}" }) { sticker ->
            val currentPrice = config.stickerPrices[sticker.id] ?: sticker.priceTaka
            PriceEditorRow(title = sticker.titleBn, price = currentPrice) { next ->
                val map = config.stickerPrices.toMutableMap().apply { put(sticker.id, next) }
                onChange(config.copy(stickerPrices = map))
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceContainer,
                border = BorderStroke(1.dp, GoldenYellow.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("নতুন কাস্টম স্টিকার যোগ করুন", style = MaterialTheme.typography.titleSmall, color = GoldenYellow)
                    OutlinedTextField(
                        value = newStickerTitle,
                        onValueChange = { newStickerTitle = it.take(40) },
                        label = { Text("স্টিকারের বাংলা লেখা") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newStickerPrice,
                            onValueChange = { raw -> newStickerPrice = raw.filter { it.isDigit() }.take(6) },
                            label = { Text("দাম (৳)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                val title = newStickerTitle.trim()
                                if (title.isNotEmpty()) {
                                    val price = newStickerPrice.toIntOrNull() ?: 500
                                    val newItem = CngStickerItem(
                                        id = "cst_${System.currentTimeMillis() % 1_000_000}",
                                        titleBn = title,
                                        priceTaka = price,
                                        bgHex = "#006A4E",
                                        textHex = "#FFEB66",
                                        borderHex = "#F4B400",
                                    )
                                    onChange(config.copy(customStickers = config.customStickers + newItem))
                                    newStickerTitle = ""
                                }
                            },
                            modifier = Modifier.height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldenYellow, contentColor = DeepCharcoal),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Text("যোগ করুন")
                        }
                    }
                }
            }
        }

        items(config.customStickers, key = { "cst_${it.id}" }) { cs ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SurfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${cs.titleBn} • ৳${RoadConfig.toBengaliDigits(cs.priceTaka)}", color = CrispWhite)
                    IconButton(
                        onClick = {
                            onChange(config.copy(customStickers = config.customStickers.filterNot { it.id == cs.id }))
                        },
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "মুছুন", tint = BrakeRed)
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceEditorRow(title: String, price: Int, onUpdate: (Int) -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = CrispWhite, modifier = Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                SmallAdminChip("-১০০", Color(0xFF5A3928)) { onUpdate((price - 100).coerceAtLeast(0)) }
                Text("৳${RoadConfig.toBengaliDigits(price)}", color = GoldenYellow, fontWeight = FontWeight.Bold)
                SmallAdminChip("+১০০", CngGreenPrimary) { onUpdate(price + 100) }
            }
        }
    }
}

// ---------------- TAB 4: GAMEPLAY & PHYSICS TUNING ----------------
@Composable
fun AdminTuningTab(
    config: GlobalGameConfig,
    onChange: (GlobalGameConfig) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 18.dp),
    ) {
        item {
            TuningSliderCard("CNG সর্বোচ্চ স্পিড", config.speedMultiplier, 0.6f..1.8f) {
                onChange(config.copy(speedMultiplier = it))
            }
        }
        item {
            TuningSliderCard("ট্রাফিক ঘনত্ব", config.trafficDensity, 0.4f..2.0f) {
                onChange(config.copy(trafficDensity = it))
            }
        }
        item {
            TuningSliderCard("গ্যাস খরচের হার", config.gasBurnRate, 0.3f..2.2f) {
                onChange(config.copy(gasBurnRate = it))
            }
        }
        item {
            TuningSliderCard("গর্ত ও স্পিডব্রেকার ঘনত্ব", config.obstacleFrequency, 0.3f..2.0f) {
                onChange(config.copy(obstacleFrequency = it))
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("টাকা আয়ের গুণিতক", style = MaterialTheme.typography.titleSmall, color = GoldenYellow)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(1, 2, 5).forEach { mult ->
                            val active = config.takaMultiplier == mult
                            Surface(
                                onClick = { onChange(config.copy(takaMultiplier = mult)) },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) GoldenYellow else DeepCharcoal,
                                border = BorderStroke(1.5.dp, if (active) CrispWhite else GoldenYellow.copy(alpha = 0.4f)),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${RoadConfig.toBengaliDigits(mult)}x",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = if (active) DeepCharcoal else CrispWhite,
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
private fun TuningSliderCard(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = CrispWhite)
                val formatted = ((value * 10f).roundToInt() / 10f).toString() + "x"
                Text(formatted, style = MaterialTheme.typography.labelLarge, color = GoldenYellow)
            }
            Slider(
                value = value,
                onValueChange = onChange,
                valueRange = range,
                colors = SliderDefaults.colors(thumbColor = GoldenYellow, activeTrackColor = CngGreenVibrant),
            )
        }
    }
}

// ---------------- TAB 5: WEATHER & LANDMARKS ----------------
@Composable
fun AdminWeatherTab(
    config: GlobalGameConfig,
    onChange: (GlobalGameConfig) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 18.dp),
    ) {
        item {
            Text("লাইভ আবহাওয়া নির্বাচন করুন", style = MaterialTheme.typography.titleMedium, color = GoldenYellow)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeatherMode.entries.forEach { mode ->
                    val active = config.weatherMode == mode
                    val icon = when (mode) {
                        WeatherMode.SUNNY -> Icons.Rounded.WbSunny
                        WeatherMode.RAINY -> Icons.Rounded.Thunderstorm
                        WeatherMode.NIGHT -> Icons.Rounded.NightsStay
                    }
                    Surface(
                        onClick = { onChange(config.copy(weatherMode = mode)) },
                        modifier = Modifier.weight(1f).height(86.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) CngGreenPrimary else SurfaceContainer,
                        border = BorderStroke(2.dp, if (active) GoldenYellow else Color.Transparent),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(icon, contentDescription = null, tint = if (active) GoldenYellow else MutedMint, modifier = Modifier.size(26.dp))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(mode.labelBn, style = MaterialTheme.typography.labelSmall, color = CrispWhite)
                        }
                    }
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text("রাস্তার সাইনবোর্ডের লেখা পরিবর্তন করুন", style = MaterialTheme.typography.titleMedium, color = GoldenYellow)
        }
        item {
            OutlinedTextField(
                value = config.landmarkMaijdee,
                onValueChange = { onChange(config.copy(landmarkMaijdee = it.take(80))) },
                label = { Text("সাইনবোর্ড ১ (ওভারহেড)") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = config.landmarkSonapur,
                onValueChange = { onChange(config.copy(landmarkSonapur = it.take(80))) },
                label = { Text("সাইনবোর্ড ২ (ডান পাশ)") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = config.landmarkNoakhali,
                onValueChange = { onChange(config.copy(landmarkNoakhali = it.take(80))) },
                label = { Text("সাইনবোর্ড ৩ (বাম পাশ)") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ---------------- TAB 6: SYSTEM NOTICE & MAINTENANCE ----------------
@Composable
fun AdminSystemTab(
    config: GlobalGameConfig,
    onChange: (GlobalGameConfig) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 18.dp),
    ) {
        item {
            OutlinedTextField(
                value = config.noticeText,
                onValueChange = { onChange(config.copy(noticeText = it.take(300))) },
                label = { Text("হোম স্ক্রিন স্ক্রলিং নোটিশ ব্যানার") },
                placeholder = { Text("যেমন: আজকে সব রাইডে ২x টাকা বোনাস!") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )
        }
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (config.maintenanceMode) BrakeRed.copy(alpha = 0.22f) else SurfaceContainer,
                border = BorderStroke(1.5.dp, if (config.maintenanceMode) BrakeRed else CngGreenVibrant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "মেইনটেন্যান্স মোড (Maintenance Mode)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = CrispWhite,
                        )
                        Text(
                            text = "চালু থাকলে শুধুমাত্র majedbhuya@gmail.com খেলতে পারবেন",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedMint,
                        )
                    }
                    Switch(
                        checked = config.maintenanceMode,
                        onCheckedChange = { onChange(config.copy(maintenanceMode = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = BrakeRed, checkedThumbColor = CrispWhite),
                    )
                }
            }
        }
        item {
            OutlinedTextField(
                value = config.maintenanceMessage,
                onValueChange = { onChange(config.copy(maintenanceMessage = it.take(300))) },
                label = { Text("মেইনটেন্যান্স বার্তা (বাংলা)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = CngGreenVibrant, modifier = Modifier.size(16.dp))
                Text(
                    text = "পরিবর্তনগুলো কার্যকর করতে উপরের 'সেভ করুন' বাটনে চাপ দিন।",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldenYellowLight,
                )
            }
        }
    }
}
