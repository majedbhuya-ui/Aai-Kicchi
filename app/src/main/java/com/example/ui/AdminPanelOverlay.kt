package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GlobalGameConfig
import com.example.data.SUPER_ADMIN_EMAIL
import com.example.data.UserProfile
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
import com.example.ui.theme.SurfaceDark
import java.io.ByteArrayOutputStream

private data class AdminTabMeta(val titleBn: String, val icon: ImageVector)

private val AdminTabs = listOf(
    AdminTabMeta("বিলবোর্ড", Icons.Rounded.Image),
    AdminTabMeta("প্লেয়ার ও টাকা", Icons.Rounded.Group),
    AdminTabMeta("গ্যারেজ ও শপ", Icons.Rounded.Storefront),
    AdminTabMeta("গেমপ্লে টিউনিং", Icons.Rounded.Speed),
    AdminTabMeta("ম্যাপ ও ওয়েদার", Icons.Rounded.WbSunny),
    AdminTabMeta("সিস্টেম ও নোটিশ", Icons.Rounded.Settings),
    AdminTabMeta("ফায়ারবেস সেটআপ", Icons.Rounded.CloudDone),
    AdminTabMeta("সিকিউরিটি রুলস", Icons.Rounded.Security),
)

@Composable
fun SuperAdminPanelOverlay(
    currentConfig: GlobalGameConfig,
    adminUsers: List<UserProfile>,
    isLoadingUsers: Boolean,
    isSaving: Boolean,
    statusMessage: String?,
    statusIsError: Boolean,
    connectionTestState: String?,
    connectionTestOk: Boolean?,
    isTestingConnection: Boolean,
    onBack: () -> Unit,
    onSaveConfig: (GlobalGameConfig) -> Unit,
    onRefreshUsers: () -> Unit,
    onTestConnection: () -> Unit,
    onAdminUpdateUser: (
        targetUid: String,
        newBalance: Int?,
        unlockOutfits: List<String>?,
        unlockStickers: List<String>?,
        isBanned: Boolean?,
    ) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var draftConfig by remember(currentConfig) { mutableStateOf(currentConfig) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepCharcoal)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        // Golden Header Bar
        Surface(
            color = Color(0xFF0E1B16),
            border = BorderStroke(1.dp, GoldenYellow.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("admin_back_button"),
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = SurfaceContainer,
                                contentColor = GoldenYellow,
                            ),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরে যান")
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = GoldenYellow, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "সুপার এডমিন প্যানেল",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = GoldenYellow,
                                )
                            }
                            Text(
                                text = SUPER_ADMIN_EMAIL,
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedMint,
                            )
                        }
                    }

                    Button(
                        onClick = { onSaveConfig(draftConfig) },
                        enabled = !isSaving,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("admin_save_all_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldenYellow, contentColor = DeepCharcoal),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = DeepCharcoal)
                        } else {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("সেভ করুন", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold))
                    }
                }

                if (statusMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = if (statusIsError) BrakeRed.copy(alpha = 0.25f) else CngGreenPrimary.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (statusIsError) BrakeRed else CngGreenVibrant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = GoldenYellowLight, modifier = Modifier.size(14.dp))
                            Text(statusMessage, style = MaterialTheme.typography.labelSmall, color = CrispWhite)
                        }
                    }
                }
            }
        }

        // 6 Horizontal Scrollable Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceDark)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AdminTabs.forEachIndexed { idx, meta ->
                val active = selectedTab == idx
                Surface(
                    onClick = {
                        selectedTab = idx
                        if (idx == 1 && adminUsers.isEmpty()) onRefreshUsers()
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_tab_$idx"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) CngGreenPrimary else SurfaceContainer,
                    border = BorderStroke(1.5.dp, if (active) GoldenYellow else Color.Transparent),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(meta.icon, contentDescription = null, tint = if (active) GoldenYellow else MutedMint, modifier = Modifier.size(16.dp))
                        Text(
                            text = meta.titleBn,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) CrispWhite else MutedMint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Active Tab Body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            when (selectedTab) {
                0 -> AdminBillboardsTab(
                    config = draftConfig,
                    onChange = { draftConfig = it },
                )
                1 -> AdminUsersTab(
                    users = adminUsers,
                    isLoading = isLoadingUsers,
                    currentConfig = draftConfig,
                    onRefresh = onRefreshUsers,
                    onUpdateUser = onAdminUpdateUser,
                )
                2 -> AdminShopTab(
                    config = draftConfig,
                    onChange = { draftConfig = it },
                )
                3 -> AdminTuningTab(
                    config = draftConfig,
                    onChange = { draftConfig = it },
                )
                4 -> AdminWeatherTab(
                    config = draftConfig,
                    onChange = { draftConfig = it },
                )
                5 -> AdminSystemTab(
                    config = draftConfig,
                    onChange = { draftConfig = it },
                )
                6 -> AdminFirebaseSetupTab(
                    config = draftConfig,
                    connectionTestState = connectionTestState,
                    connectionTestOk = connectionTestOk,
                    isTestingConnection = isTestingConnection,
                    onTestConnection = onTestConnection,
                )
                7 -> AdminSecurityRulesTab()
            }
        }
    }
}

/**
 * Compresses a selected Photo Picker image to a compact JPEG base64 string (<= ~100KB)
 * so up to 5 billboard ads fit safely inside Firestore's 1MB document limit.
 */
fun compressUriToBase64(context: Context, uri: Uri): String? {
    return try {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > 520 || boundsOpts.outHeight / sampleSize > 520) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null

        val maxW = 420
        val scale = if (bmp.width > maxW) maxW.toFloat() / bmp.width else 1f
        val targetW = (bmp.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bmp.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) Bitmap.createScaledBitmap(bmp, targetW, targetH, true) else bmp

        val out = ByteArrayOutputStream()
        var quality = 62
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        while (out.size() > 95_000 && quality > 28) {
            out.reset()
            quality -= 10
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        if (scaled !== bmp && !scaled.isRecycled) scaled.recycle()
        if (!bmp.isRecycled) bmp.recycle()
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } catch (_: Throwable) {
        null
    }
}
