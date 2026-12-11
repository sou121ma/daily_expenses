package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ClassicViewAccent
import com.example.ui.theme.ClassicViewEnd
import com.example.ui.theme.ClassicViewMid
import com.example.ui.theme.ClassicViewStart
import com.example.ui.theme.ModernViewAccent
import com.example.ui.theme.ModernViewEnd
import com.example.ui.theme.ModernViewMid
import com.example.ui.theme.ModernViewStart

object WebsiteUrls {
    const val MODERN_VIEW = "https://sou121ma.thsite.top/your_expence2"
    const val MODERN_ADMIN = "https://sou121ma.thsite.top/your_expence2/admin"
    const val CLASSIC_VIEW = "https://sou121ma.thsite.top/your_expence"
    const val CLASSIC_ADMIN = "https://sou121ma.thsite.top/your_expence/admin"
}

@Composable
fun WebsiteAccessCardsSection(
    onNotifyMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val openingTemplate = stringResource(R.string.msg_opening_browser)
    val errorMsg = stringResource(R.string.msg_browser_open_error)

    val openUrl: (String, String) -> Unit = { url, label ->
        val opened = openExternalUrl(context, url)
        if (opened) {
            onNotifyMessage(String.format(openingTemplate, label))
        } else {
            onNotifyMessage(errorMsg)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("website_access_cards_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.home_web_section_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.home_web_section_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 600.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WebsitePortalCard(
                        badge = stringResource(R.string.web_card_modern_badge),
                        title = stringResource(R.string.web_card_modern_title),
                        description = stringResource(R.string.web_card_modern_desc),
                        primaryButtonText = stringResource(R.string.web_btn_modern_view),
                        adminButtonText = stringResource(R.string.web_btn_admin_panel),
                        icon = AppIcons.Chart,
                        gradientColors = listOf(ModernViewStart, ModernViewMid, ModernViewEnd),
                        accentColor = ModernViewAccent,
                        accentOnColor = ModernViewStart,
                        cardTestTag = "modern_website_card",
                        primaryTestTag = "modern_view_open_button",
                        adminTestTag = "modern_admin_open_button",
                        onOpenPrimary = { openUrl(WebsiteUrls.MODERN_VIEW, "Modern View") },
                        onOpenAdmin = { openUrl(WebsiteUrls.MODERN_ADMIN, "Modern Admin Panel") },
                        modifier = Modifier.weight(1f)
                    )
                    WebsitePortalCard(
                        badge = stringResource(R.string.web_card_classic_badge),
                        title = stringResource(R.string.web_card_classic_title),
                        description = stringResource(R.string.web_card_classic_desc),
                        primaryButtonText = stringResource(R.string.web_btn_classic_view),
                        adminButtonText = stringResource(R.string.web_btn_admin_panel),
                        icon = AppIcons.Globe,
                        gradientColors = listOf(ClassicViewStart, ClassicViewMid, ClassicViewEnd),
                        accentColor = ClassicViewAccent,
                        accentOnColor = ClassicViewStart,
                        cardTestTag = "classic_website_card",
                        primaryTestTag = "classic_view_open_button",
                        adminTestTag = "classic_admin_open_button",
                        onOpenPrimary = { openUrl(WebsiteUrls.CLASSIC_VIEW, "Classic View") },
                        onOpenAdmin = { openUrl(WebsiteUrls.CLASSIC_ADMIN, "Classic Admin Panel") },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    WebsitePortalCard(
                        badge = stringResource(R.string.web_card_modern_badge),
                        title = stringResource(R.string.web_card_modern_title),
                        description = stringResource(R.string.web_card_modern_desc),
                        primaryButtonText = stringResource(R.string.web_btn_modern_view),
                        adminButtonText = stringResource(R.string.web_btn_admin_panel),
                        icon = AppIcons.Chart,
                        gradientColors = listOf(ModernViewStart, ModernViewMid, ModernViewEnd),
                        accentColor = ModernViewAccent,
                        accentOnColor = ModernViewStart,
                        cardTestTag = "modern_website_card",
                        primaryTestTag = "modern_view_open_button",
                        adminTestTag = "modern_admin_open_button",
                        onOpenPrimary = { openUrl(WebsiteUrls.MODERN_VIEW, "Modern View") },
                        onOpenAdmin = { openUrl(WebsiteUrls.MODERN_ADMIN, "Modern Admin Panel") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    WebsitePortalCard(
                        badge = stringResource(R.string.web_card_classic_badge),
                        title = stringResource(R.string.web_card_classic_title),
                        description = stringResource(R.string.web_card_classic_desc),
                        primaryButtonText = stringResource(R.string.web_btn_classic_view),
                        adminButtonText = stringResource(R.string.web_btn_admin_panel),
                        icon = AppIcons.Globe,
                        gradientColors = listOf(ClassicViewStart, ClassicViewMid, ClassicViewEnd),
                        accentColor = ClassicViewAccent,
                        accentOnColor = ClassicViewStart,
                        cardTestTag = "classic_website_card",
                        primaryTestTag = "classic_view_open_button",
                        adminTestTag = "classic_admin_open_button",
                        onOpenPrimary = { openUrl(WebsiteUrls.CLASSIC_VIEW, "Classic View") },
                        onOpenAdmin = { openUrl(WebsiteUrls.CLASSIC_ADMIN, "Classic Admin Panel") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun WebsitePortalCard(
    badge: String,
    title: String,
    description: String,
    primaryButtonText: String,
    adminButtonText: String,
    icon: ImageVector,
    gradientColors: List<Color>,
    accentColor: Color,
    accentOnColor: Color,
    cardTestTag: String,
    primaryTestTag: String,
    adminTestTag: String,
    onOpenPrimary: () -> Unit,
    onOpenAdmin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(colors = gradientColors))
            .padding(18.dp)
            .testTag(cardTestTag)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.86f),
                    lineHeight = 18.sp
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(primaryTestTag),
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = accentOnColor
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = primaryButtonText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }

                OutlinedButton(
                    onClick = onOpenAdmin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(adminTestTag),
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.42f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = adminButtonText,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun FirstTimeInstructionsSection(
    visible: Boolean,
    isBackupBusy: Boolean,
    onRestoreExistingBackup: () -> Unit,
    onCreateNewMonthClick: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)) + expandVertically(tween(260)),
        exit = fadeOut(tween(220)) + shrinkVertically(tween(220))
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("first_time_instructions_section"),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            ),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondary
                ) {
                    Text(
                        text = stringResource(R.string.first_time_guide_badge),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.first_time_guide_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.first_time_guide_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Option A – Existing User
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("first_time_option_a_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.first_time_option_a_label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.first_time_option_a_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.first_time_option_a_steps),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                        Button(
                            onClick = onRestoreExistingBackup,
                            enabled = !isBackupBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("first_time_restore_backup_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_restore_existing_backup),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Option B – New User
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("first_time_option_b_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.first_time_option_b_label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = stringResource(R.string.first_time_option_b_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.first_time_option_b_steps),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                        OutlinedButton(
                            onClick = onCreateNewMonthClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("first_time_create_month_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_create_new_month_cta),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pure helper used by UI and unit tests to determine whether the first-time onboarding guide
 * should be displayed. It is visible ONLY when the profile exists and there are zero saved
 * months (i.e. neither a restored backup nor a created month exists yet).
 */
fun shouldShowFirstTimeInstructions(monthsCount: Int): Boolean = monthsCount == 0

private fun openExternalUrl(context: Context, url: String): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}
