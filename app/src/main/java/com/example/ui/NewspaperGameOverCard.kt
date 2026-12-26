package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GameHudState
import com.example.game.GameOverReason
import com.example.game.RoadConfig
import com.example.ui.theme.BrakeRed
import com.example.ui.theme.CngGreenDark
import com.example.ui.theme.CngGreenPrimary
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepCharcoal
import com.example.ui.theme.GoldenYellow

private val NewsprintPaper = Color(0xFFF4EFE1)
private val NewsprintDark = Color(0xFFE7DFCB)
private val NewsprintInk = Color(0xFF1A1B18)
private val NewsprintMuted = Color(0xFF4F4C42)

@Composable
fun NewspaperGameOverOverlay(
    hud: GameHudState,
    onPlayAgain: () -> Unit,
    onGoHome: () -> Unit,
) {
    val isGasOut = hud.gameOverReason == GameOverReason.OUT_OF_GAS
    val headlineRes = if (isGasOut) R.string.newspaper_headline_gas else R.string.newspaper_headline_crash
    val bodyRes = if (isGasOut) R.string.newspaper_body_gas else R.string.newspaper_body_crash

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepCharcoal.copy(alpha = 0.80f))
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .shadow(24.dp, RoundedCornerShape(8.dp))
                .border(2.dp, NewsprintInk, RoundedCornerShape(8.dp))
                .testTag("newspaper_game_over"),
            shape = RoundedCornerShape(8.dp),
            color = NewsprintPaper,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Masthead rule lines
                HorizontalDivider(thickness = 3.dp, color = NewsprintInk)
                Text(
                    text = stringResource(R.string.newspaper_title),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = NewsprintInk,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NewsprintDark)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.newspaper_edition),
                        style = MaterialTheme.typography.labelSmall,
                        color = NewsprintMuted,
                    )
                    Text(
                        text = "৳${RoadConfig.toBengaliDigits(hud.runTaka)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = CngGreenDark,
                    )
                }
                HorizontalDivider(thickness = 1.5.dp, color = NewsprintInk)

                // Sensational headline badge
                Surface(
                    color = BrakeRed,
                    shape = RoundedCornerShape(4.dp),
                ) {
                    Text(
                        text = if (isGasOut) "গ্যাস শেষ!" else "ব্রেকিং নিউজ",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = CrispWhite,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                    )
                }

                Text(
                    text = stringResource(headlineRes),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 28.sp,
                    ),
                    color = NewsprintInk,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = stringResource(bodyRes),
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = NewsprintMuted,
                    textAlign = TextAlign.Center,
                )

                HorizontalDivider(thickness = 1.dp, color = NewsprintInk.copy(alpha = 0.4f))

                // Framed Newspaper Stats Grid
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NewsprintDark, RoundedCornerShape(6.dp))
                        .border(1.dp, NewsprintInk.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        NewsStatCell(
                            label = stringResource(R.string.newspaper_stat_earned),
                            value = "৳ ${RoadConfig.toBengaliDigits(hud.runTaka)}",
                            accent = CngGreenDark,
                            modifier = Modifier.weight(1f),
                        )
                        NewsStatCell(
                            label = stringResource(R.string.newspaper_stat_distance),
                            value = "${RoadConfig.toBengaliDigits(hud.distanceMeters)} মি.",
                            accent = NewsprintInk,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    HorizontalDivider(thickness = 0.75.dp, color = NewsprintInk.copy(alpha = 0.25f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        NewsStatCell(
                            label = stringResource(R.string.newspaper_stat_nearmiss),
                            value = "${RoadConfig.toBengaliDigits(hud.nearMissCount)} বার",
                            accent = BrakeRed,
                            modifier = Modifier.weight(1f),
                        )
                        NewsStatCell(
                            label = stringResource(R.string.newspaper_stat_wallet),
                            value = "৳ ${RoadConfig.toBengaliDigits(hud.totalWalletTaka)}",
                            accent = CngGreenPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Clear Virtual Currency Disclaimer Note
                Text(
                    text = stringResource(R.string.hud_virtual_currency_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = NewsprintMuted,
                    textAlign = TextAlign.Center,
                )

                // CTA Buttons: "আবার খেলুন" + Home
                Button(
                    onClick = onPlayAgain,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("play_again_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CngGreenPrimary,
                        contentColor = CrispWhite,
                    ),
                    border = BorderStroke(2.dp, GoldenYellow),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = GoldenYellow,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.btn_play_again),
                        style = MaterialTheme.typography.titleLarge,
                        color = CrispWhite,
                    )
                }

                OutlinedButton(
                    onClick = onGoHome,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("game_over_home_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, NewsprintInk.copy(alpha = 0.65f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = null,
                        tint = NewsprintInk,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.btn_home),
                        style = MaterialTheme.typography.labelLarge,
                        color = NewsprintInk,
                    )
                }
            }
        }
    }
}

@Composable
private fun NewsStatCell(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = NewsprintMuted,
            textAlign = TextAlign.Center,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = accent,
            textAlign = TextAlign.Center,
        )
    }
}
