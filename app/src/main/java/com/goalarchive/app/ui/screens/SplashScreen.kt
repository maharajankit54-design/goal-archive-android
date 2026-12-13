package com.goalarchive.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goalarchive.app.R
import com.goalarchive.app.domain.BrandIdentity
import com.goalarchive.app.ui.theme.LocalGoalArchiveTokens
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val tokens = LocalGoalArchiveTokens.current
    val logoRes = if (tokens.isRoyalDark) R.drawable.goal_archive_logo_dark else R.drawable.goal_archive_logo_light

    LaunchedEffect(Unit) {
        delay(1350L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Image(
                painter = painterResource(id = logoRes),
                contentDescription = BrandIdentity.APP_NAME,
                modifier = Modifier
                    .size(132.dp)
                    .clip(RoundedCornerShape(28.dp))
            )
            Spacer(Modifier.height(22.dp))
            Text(
                text = BrandIdentity.APP_NAME,
                style = MaterialTheme.typography.headlineMedium,
                color = tokens.accentGold,
                letterSpacing = 2.5.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = BrandIdentity.APP_SUBTITLE,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(28.dp))
            Text(
                text = BrandIdentity.CREATED_FOR,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = BrandIdentity.FOUNDER_NAME,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}
