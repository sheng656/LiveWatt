package com.livewatt.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.livewatt.app.R
import com.livewatt.app.ui.theme.OledColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallSheet(
    formattedPrice: String?,
    accentColor: Color,
    onPurchaseClick: () -> Unit,
    onRestoreClick: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = OledColors.SurfaceCard,
        contentColor = OledColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF1F1909),
                border = BorderStroke(1.dp, OledColors.WarningAmber.copy(alpha = 0.45f))
            ) {
                Text(
                    text = stringResource(R.string.paywall_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = OledColors.WarningAmber,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            Text(
                text = stringResource(R.string.paywall_title),
                style = MaterialTheme.typography.headlineSmall,
                color = OledColors.TextPrimary
            )
            Text(
                text = stringResource(R.string.paywall_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = OledColors.TextSecondary
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PaywallFeatureRow(stringResource(R.string.paywall_feature_1), accentColor)
                PaywallFeatureRow(stringResource(R.string.paywall_feature_2), accentColor)
                PaywallFeatureRow(stringResource(R.string.paywall_feature_3), accentColor)
                PaywallFeatureRow(stringResource(R.string.paywall_feature_4), accentColor)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = onPurchaseClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.Black
                )
            ) {
                Text(
                    text = if (formattedPrice != null) {
                        stringResource(R.string.paywall_buy_with_price, formattedPrice)
                    } else {
                        stringResource(R.string.paywall_buy_default)
                    },
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                TextButton(onClick = onRestoreClick) {
                    Text(
                        text = stringResource(R.string.action_restore_purchases),
                        color = OledColors.TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun PaywallFeatureRow(text: String, accentColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = OledColors.TextPrimary
        )
    }
}
