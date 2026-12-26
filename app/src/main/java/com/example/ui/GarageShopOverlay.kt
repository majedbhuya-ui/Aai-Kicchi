package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.example.R
import com.example.data.CngStickerItem
import com.example.data.CustomizationCatalog
import com.example.data.DriverOutfitItem
import com.example.game.GameHudState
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
import com.example.ui.theme.SurfaceDark

@Composable
fun GarageShopOverlay(
    hud: GameHudState,
    onBack: () -> Unit,
    onFlipPreviewAngle: () -> Unit,
    onBuyOrEquipOutfit: (DriverOutfitItem) -> Unit,
    onBuyOrEquipSticker: (CngStickerItem) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = outfits, 1 = stickers

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to DeepCharcoal.copy(alpha = 0.72f),
                        0.38f to Color.Transparent,
                        0.50f to DeepCharcoal.copy(alpha = 0.88f),
                        1.0f to DeepCharcoal.copy(alpha = 0.98f),
                    ),
                ),
            ),
    ) {
        // Top Header leaving center completely open for the live 3D CNG preview!
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("garage_back_button"),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = DeepCharcoal.copy(alpha = 0.82f),
                        contentColor = GoldenYellow,
                    ),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.btn_home))
                }
                Text(
                    text = stringResource(R.string.garage_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = GoldenYellow,
                )
            }

            Surface(
                color = DeepCharcoal.copy(alpha = 0.88f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, GoldenYellow),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = GoldenYellow, modifier = Modifier.size(16.dp))
                    Text(
                        text = "${stringResource(R.string.hud_wallet_prefix)} ${RoadConfig.toBengaliDigits(hud.totalWalletTaka)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = GoldenYellowLight,
                    )
                }
            }
        }

        // Floating 3D Preview Spin Button
        Surface(
            onClick = onFlipPreviewAngle,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp, bottom = 84.dp)
                .testTag("garage_rotate_button"),
            shape = CircleShape,
            color = DeepCharcoal.copy(alpha = 0.84f),
            border = BorderStroke(1.5.dp, GoldenYellow),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null, tint = GoldenYellow, modifier = Modifier.size(18.dp))
                Text(text = "ঘোরান", style = MaterialTheme.typography.labelSmall, color = CrispWhite)
            }
        }

        // Bottom Shop Sheet
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .windowInsetsPadding(WindowInsets.navigationBars),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = SurfaceDark,
            border = BorderStroke(1.5.dp, GoldenYellow.copy(alpha = 0.4f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, start = 16.dp, end = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Shop Tab Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ShopTabButton(
                        title = stringResource(R.string.garage_tab_outfits),
                        icon = Icons.Rounded.Person,
                        selected = selectedTab == 0,
                        testTag = "tab_outfits",
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 0 },
                    )
                    ShopTabButton(
                        title = stringResource(R.string.garage_tab_stickers),
                        icon = Icons.Rounded.Style,
                        selected = selectedTab == 1,
                        testTag = "tab_stickers",
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 1 },
                    )
                }

                // Inline feedback banner (insufficient taka or purchase success)
                if (hud.shopMessage != null) {
                    Surface(
                        color = if (hud.shopMessageIsError) BrakeRed.copy(alpha = 0.24f) else CngGreenPrimary.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (hud.shopMessageIsError) BrakeRed else CngGreenVibrant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = hud.shopMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = CrispWhite,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                // Items List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 6.dp),
                ) {
                    if (selectedTab == 0) {
                        val effectiveOutfits = CustomizationCatalog.effectiveOutfits(hud.globalConfig)
                        items(effectiveOutfits, key = { it.id }) { item ->
                            val unlocked = item.id in hud.unlockedOutfits
                            val equipped = item.id == hud.equippedOutfit
                            OutfitRowCard(
                                item = item,
                                unlocked = unlocked,
                                equipped = equipped,
                                onAction = { onBuyOrEquipOutfit(item) },
                            )
                        }
                    } else {
                        val effectiveStickers = CustomizationCatalog.effectiveStickers(hud.globalConfig)
                        items(effectiveStickers, key = { it.id }) { item ->
                            val unlocked = item.id in hud.unlockedStickers
                            val equipped = item.id == hud.equippedSticker
                            StickerRowCard(
                                item = item,
                                unlocked = unlocked,
                                equipped = equipped,
                                onAction = { onBuyOrEquipSticker(item) },
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.hud_virtual_currency_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMint,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

@Composable
private fun ShopTabButton(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) CngGreenPrimary else SurfaceContainer,
        border = BorderStroke(1.5.dp, if (selected) GoldenYellow else Color.Transparent),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) GoldenYellow else MutedMint, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) CrispWhite else MutedMint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OutfitRowCard(
    item: DriverOutfitItem,
    unlocked: Boolean,
    equipped: Boolean,
    onAction: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfaceContainer,
        border = BorderStroke(1.5.dp, if (equipped) GoldenYellow else Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(item.shirtColor)
                        .border(3.dp, item.secondaryColor, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = if (item.id == "default_lungi") DeepCharcoal else CrispWhite,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column {
                    Text(
                        text = item.titleBn,
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (item.priceTaka == 0) {
                            stringResource(R.string.label_free)
                        } else {
                            "৳ ${RoadConfig.toBengaliDigits(item.priceTaka)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unlocked) CngGreenVibrant else GoldenYellow,
                    )
                }
            }

            ShopActionButton(
                unlocked = unlocked,
                equipped = equipped,
                priceTaka = item.priceTaka,
                testTag = "outfit_btn_${item.id}",
                onClick = onAction,
            )
        }
    }
}

@Composable
private fun StickerRowCard(
    item: CngStickerItem,
    unlocked: Boolean,
    equipped: Boolean,
    onAction: () -> Unit,
) {
    val bgColor = remember(item.bgHex) { Color(item.bgHex.toColorInt()) }
    val txtColor = remember(item.textHex) { Color(item.textHex.toColorInt()) }
    val borderColor = remember(item.borderHex) { Color(item.borderHex.toColorInt()) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfaceContainer,
        border = BorderStroke(1.5.dp, if (equipped) GoldenYellow else Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    color = bgColor,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.5.dp, borderColor),
                ) {
                    Text(
                        text = item.titleBn,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = txtColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Text(
                    text = if (item.priceTaka == 0) {
                        stringResource(R.string.label_free)
                    } else {
                        "৳ ${RoadConfig.toBengaliDigits(item.priceTaka)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (unlocked) CngGreenVibrant else GoldenYellow,
                )
            }

            ShopActionButton(
                unlocked = unlocked,
                equipped = equipped,
                priceTaka = item.priceTaka,
                testTag = "sticker_btn_${item.id}",
                onClick = onAction,
            )
        }
    }
}

@Composable
private fun ShopActionButton(
    unlocked: Boolean,
    equipped: Boolean,
    priceTaka: Int,
    testTag: String,
    onClick: () -> Unit,
) {
    when {
        equipped -> {
            Surface(
                color = CngGreenDark,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GoldenYellow),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = GoldenYellow, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.label_equipped), style = MaterialTheme.typography.labelSmall, color = GoldenYellowLight)
                }
            }
        }
        unlocked -> {
            Button(
                onClick = onClick,
                modifier = Modifier
                    .height(48.dp)
                    .testTag(testTag),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CngGreenPrimary, contentColor = CrispWhite),
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                Text(stringResource(R.string.btn_equip), style = MaterialTheme.typography.labelMedium)
            }
        }
        else -> {
            Button(
                onClick = onClick,
                modifier = Modifier
                    .height(48.dp)
                    .testTag(testTag),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GoldenYellow, contentColor = DeepCharcoal),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Icon(Icons.Rounded.ShoppingBag, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${stringResource(R.string.btn_buy_prefix)}${RoadConfig.toBengaliDigits(priceTaka)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                )
            }
        }
    }
}
