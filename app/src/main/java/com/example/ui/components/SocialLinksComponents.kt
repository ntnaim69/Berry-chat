package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppConfig
import com.example.model.buildWhatsAppUrl

fun openSafeHttpsUrl(
    context: Context,
    rawUrl: String,
    onError: (String) -> Unit,
) {
    val trimmed = rawUrl.trim()
    val parsed = runCatching { Uri.parse(trimmed) }.getOrNull()
    if (parsed == null ||
        !parsed.scheme.equals("https", ignoreCase = true) ||
        parsed.host.isNullOrBlank()
    ) {
        onError("Invalid link.")
        return
    }
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        onError("No browser or app found to open this link.")
    }
}

private data class SocialEntry(
    val id: String,
    val label: String,
    val subtitle: String,
    val badge: String,
    val badgeColor: Color,
    val url: String,
)

private fun buildSocialEntries(config: AppConfig): List<SocialEntry> = buildList {
    if (config.facebookUrl.isNotBlank()) {
        add(SocialEntry("facebook", "Facebook", config.facebookUrl.removePrefix("https://www.").removePrefix("https://"), "f", Color(0xFF1877F2), config.facebookUrl))
    }
    if (config.instagramUrl.isNotBlank()) {
        add(SocialEntry("instagram", "Instagram", config.instagramUrl.removePrefix("https://www.").removePrefix("https://"), "IG", Color(0xFFE1306C), config.instagramUrl))
    }
    if (config.tiktokUrl.isNotBlank()) {
        add(SocialEntry("tiktok", "TikTok", config.tiktokUrl.removePrefix("https://www.").removePrefix("https://"), "TT", Color(0xFF111827), config.tiktokUrl))
    }
    if (config.youtubeUrl.isNotBlank()) {
        add(SocialEntry("youtube", "YouTube", config.youtubeUrl.removePrefix("https://www.").removePrefix("https://"), "YT", Color(0xFFFF0000), config.youtubeUrl))
    }
    if (config.telegramUrl.isNotBlank()) {
        add(SocialEntry("telegram", "Telegram", config.telegramUrl.removePrefix("https://"), "TG", Color(0xFF0088CC), config.telegramUrl))
    }
    val waUrl = buildWhatsAppUrl(config.whatsappNumber)
    if (waUrl.isNotBlank()) {
        add(SocialEntry("whatsapp", "WhatsApp", config.whatsappNumber, "WA", Color(0xFF25D366), waUrl))
    }
    if (config.messengerUrl.isNotBlank()) {
        add(SocialEntry("messenger", "Messenger", config.messengerUrl.removePrefix("https://"), "M", Color(0xFF0084FF), config.messengerUrl))
    }
}

@Composable
fun SocialLinksList(
    config: AppConfig,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val entries = buildSocialEntries(config)

    Column(modifier = modifier.fillMaxWidth()) {
        entries.forEachIndexed { idx, entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openSafeHttpsUrl(context, entry.url, onError) }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("social_link_${entry.id}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(entry.badgeColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = entry.badge,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.label, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                    Text(
                        text = entry.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Open ${entry.label}",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (idx < entries.lastIndex) {
                HorizontalDivider(color = colors.outlineVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialLinksSheet(
    config: AppConfig,
    onDismiss: () -> Unit,
    onError: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
        ) {
            Text(
                text = "Connect & Social Links",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            HorizontalDivider(color = colors.outlineVariant)
            SocialLinksList(config = config, onError = onError)
        }
    }
}

@Composable
fun AnnouncementBanner(
    text: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.primaryContainer.copy(alpha = 0.7f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("announcement_banner"),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Campaign,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = colors.onPrimaryContainer,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
