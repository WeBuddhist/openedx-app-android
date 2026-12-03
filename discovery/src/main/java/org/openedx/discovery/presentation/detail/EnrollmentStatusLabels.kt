package org.openedx.discovery.presentation.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import org.openedx.core.ui.theme.appColors
import org.openedx.core.ui.theme.appShapes
import org.openedx.core.ui.theme.appTypography
import org.openedx.core.utils.TimeUtils
import org.openedx.discovery.R
import org.openedx.discovery.domain.model.Course
import org.openedx.discovery.presentation.ui.WarningLabel
import java.util.Date
import org.openedx.core.R as CoreR

// WB: invite-only — shown instead of the Enroll button when the user can't enroll.
@Composable
internal fun EnrollBlockedLabel(
    course: Course,
    inviteInstructions: String?,
    onInviteHelpClick: () -> Unit,
) {
    val enrollmentStart = course.enrollmentStart
    when {
        course.invitationOnly -> InviteOnlyLabel(inviteInstructions, onInviteHelpClick)

        enrollmentStart != null && Date() < enrollmentStart -> WarningLabel(
            painter = rememberVectorPainter(Icons.Outlined.Report),
            text = stringResource(
                R.string.discovery_enrollment_starts_on,
                TimeUtils.getCourseAccessFormattedDate(LocalContext.current, enrollmentStart)
            )
        )

        else -> WarningLabel(
            painter = rememberVectorPainter(Icons.Outlined.Report),
            text = stringResource(R.string.discovery_enrollment_closed)
        )
    }
}

// Option 3B: existing label style + separate matching help box, yellow icon.
@Composable
private fun InviteOnlyLabel(inviteInstructions: String?, onHelpClick: () -> Unit) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    val shape = MaterialTheme.appShapes.material3.medium
    // Same border rule as WarningLabel, so both boxes match in light and dark theme
    val borderColor = if (!isSystemInDarkTheme()) {
        MaterialTheme.appColors.cardViewBorder
    } else {
        MaterialTheme.appColors.surface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Wrapped, not modified: keeps upstream's DiscoveryUI.kt untouched
        Box(Modifier.weight(1f)) {
            WarningLabel(
                painter = rememberVectorPainter(Icons.Outlined.Report),
                text = stringResource(R.string.discovery_invitation_only)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(52.dp)
                .clip(shape)
                .background(MaterialTheme.appColors.surface, shape)
                .border(1.dp, borderColor, shape)
                .clickable {
                    showDialog = true
                    onHelpClick()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                contentDescription = stringResource(R.string.discovery_how_to_get_invite),
                tint = MaterialTheme.appColors.warning
            )
        }
    }
    if (showDialog) {
        InviteInstructionsDialog(inviteInstructions) { showDialog = false }
    }
}

// Popup: partner's Invite Instructions (with tappable links) or the default message.
@Composable
private fun InviteInstructionsDialog(inviteInstructions: String?, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.appColors.background, MaterialTheme.appShapes.cardShape)
                .border(1.dp, MaterialTheme.appColors.cardViewBorder, MaterialTheme.appShapes.cardShape)
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.discovery_how_to_get_invite),
                    color = MaterialTheme.appColors.textPrimary,
                    style = MaterialTheme.appTypography.titleMedium
                )
                IconButton(modifier = Modifier.size(24.dp), onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(CoreR.string.core_close),
                        tint = MaterialTheme.appColors.textPrimaryVariant
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            if (inviteInstructions == null) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    color = MaterialTheme.appColors.primary
                )
            } else {
                Text(
                    text = AnnotatedString.fromHtml(
                        inviteInstructions,
                        linkStyles = TextLinkStyles(
                            SpanStyle(
                                color = MaterialTheme.appColors.primary,
                                textDecoration = TextDecoration.Underline
                            )
                        )
                    ),
                    color = MaterialTheme.appColors.textPrimaryVariant,
                    style = MaterialTheme.appTypography.bodyMedium
                )
            }
        }
    }
}
