package com.example.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.SharedTicketResult
import com.example.data.TicketShareHelper
import com.example.model.BusTicket
import com.example.model.PaymentMethod
import com.example.model.TicketSyncStatus
import com.example.ui.theme.BatteryEmerald
import com.example.ui.theme.BatteryEmeraldDim
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PiezoCyan
import com.example.ui.theme.PiezoCyanDim
import com.example.ui.theme.RouteIndigo
import com.example.ui.theme.RouteIndigoDim
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusCriticalDim
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningDim
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareTicketSheet(
    ticket: BusTicket,
    webTicketBaseUrl: String,
    onUpdateWebTicketBaseUrl: (String) -> Boolean,
    onPreviewWebTicket: () -> Unit,
    onShareHtmlFile: () -> Unit,
    onShareQrImage: () -> Unit,
    onShareLink: () -> Unit,
    onCopyLink: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val shareId = ticket.shareId.ifBlank { TicketShareHelper.computeShareId(ticket) }
    val previewLink = TicketShareHelper.buildWebTicketUrl(ticket, webTicketBaseUrl)
    val isPlaceholderHost = TicketShareHelper.isUnconfiguredPlaceholderHost(webTicketBaseUrl)
    var isEditingHost by remember { mutableStateOf(false) }
    var hostInput by remember(webTicketBaseUrl) { mutableStateOf(webTicketBaseUrl) }
    var hostError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Share Ticket",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        if (ticket.isShared) {
                            SharedStatusBadge(label = "SHARED")
                        }
                        TicketSyncStatusBadge(status = ticket.syncStatus)
                    }
                    Text(
                        text = "${ticket.id} • Share ID: $shareId",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close share sheet", tint = TextSecondary)
                }
            }

            Spacer(Modifier.height(12.dp))

            // Ticket preview strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = SlateSurfaceElevated,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PiezoCyanDim),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = PiezoCyan, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${ticket.fromStop} → ${ticket.toStop}",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${ticket.passengers} seat(s) • ${if (ticket.finalFareInr == 0) "FREE" else "₹${ticket.finalFareInr}"} • ${ticket.paymentMethod.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Single-use & local-only notice
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BatteryEmeraldDim.copy(alpha = 0.65f))
                    .border(1.dp, BatteryEmerald.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = PiezoCyan, modifier = Modifier.size(16.dp))
                Text(
                    text = "Single-use pass preview. Works offline — recipients see a read-only QR ticket without affecting their own tickets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            Spacer(Modifier.height(16.dp))

            // Option 1: Instant In-App Web Viewer Preview (uses bundled ticket.html)
            ShareActionRow(
                title = "Preview Web Ticket",
                subtitle = "Open ticket.html right now with live QR code & cloud check",
                icon = Icons.Rounded.OpenInBrowser,
                accent = BatteryEmerald,
                accentBg = BatteryEmeraldDim,
                testTag = "share_option_preview_web",
                onClick = onPreviewWebTicket
            )

            Spacer(Modifier.height(10.dp))

            // Option 2: Self-contained HTML Pass File (opens in Chrome offline with zero hosting)
            ShareActionRow(
                title = "Share HTML Pass File",
                subtitle = "Opens directly in Chrome without needing any web server",
                icon = Icons.Rounded.Description,
                accent = PiezoCyan,
                accentBg = PiezoCyanDim,
                testTag = "share_option_html_file",
                onClick = onShareHtmlFile
            )

            Spacer(Modifier.height(10.dp))

            // Option 3: Share QR Image (PNG via FileProvider)
            ShareActionRow(
                title = "Share QR Image",
                subtitle = "Send a crisp PNG card with QR code, route & fare details",
                icon = Icons.Rounded.Image,
                accent = PiezoCyan,
                accentBg = PiezoCyanDim,
                testTag = "share_option_qr_image",
                onClick = onShareQrImage
            )

            Spacer(Modifier.height(10.dp))

            // Option 4: Share Web Ticket Link (https://.../ticket.html?...)
            ShareActionRow(
                title = "Share Hosted Web Link",
                subtitle = if (isPlaceholderHost) {
                    "Deploy public/ticket.html first & set your domain below"
                } else {
                    "Opens in any browser with \"Open in App\" fallback"
                },
                icon = Icons.Rounded.Link,
                accent = RouteIndigo,
                accentBg = RouteIndigoDim,
                testTag = "share_option_link",
                onClick = onShareLink
            )

            if (isPlaceholderHost) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StatusWarningDim)
                        .border(1.dp, StatusWarning.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Why the default URL shows another app: this shared Firebase project's default web.app domain is already used. Use \"Preview Web Ticket\" or \"Share HTML Pass File\" now, or deploy public/ticket.html to GitHub Pages / Vercel and paste your HTTPS URL below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Quick compact link copy button + edit hosting URL toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyLink,
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_option_copy_link")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = PiezoCyan, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Link", color = PiezoCyan, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { isEditingHost = !isEditingHost },
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("edit_hosting_url_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Set hosting URL", tint = RouteIndigo, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Host URL", color = RouteIndigo, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }

            if (isEditingHost) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = hostInput,
                    onValueChange = {
                        hostInput = it
                        hostError = null
                    },
                    label = { Text("Hosted ticket.html URL (https://...)") },
                    singleLine = true,
                    isError = hostError != null,
                    supportingText = hostError?.let { msg -> { Text(msg, color = StatusCritical) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hosting_url_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            hostInput = webTicketBaseUrl
                            hostError = null
                            isEditingHost = false
                        }
                    ) {
                        Text("Cancel", color = TextSecondary)
                    }
                    Button(
                        onClick = {
                            if (onUpdateWebTicketBaseUrl(hostInput)) {
                                hostError = null
                                isEditingHost = false
                            } else {
                                hostError = "Enter a valid https:// URL ending in ticket.html"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PiezoCyan, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp).testTag("save_hosting_url_button")
                    ) {
                        Text("Save URL", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = previewLink,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun ShareActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    accentBg: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * Read-only Shared Pass View launched when opening a piezosolar://ticket deep link.
 * Never modifies or overwrites the recipient's own booked tickets.
 */
@Composable
fun SharedPassDialog(
    result: SharedTicketResult,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("shared_pass_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = SlateSurface,
            border = BorderStroke(1.dp, SlateBorder),
            shadowElevation = 10.dp
        ) {
            when (result) {
                is SharedTicketResult.Invalid -> {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(StatusCriticalDim),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.WarningAmber,
                                contentDescription = "Invalid ticket link",
                                tint = StatusCritical,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Invalid Shared Pass",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = result.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = PiezoCyan, contentColor = Color.White),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Close", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                is SharedTicketResult.Valid -> {
                    val ticket = result.ticket
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SharedStatusBadge(
                                        label = if (result.isExpired) "EXPIRED PASS" else "SHARED • READ-ONLY",
                                        isError = result.isExpired
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Shared Bus Pass",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${ticket.id} • Share ID: ${ticket.shareId}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = TextMuted
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close shared pass", tint = TextSecondary)
                            }
                        }

                        if (result.isExpired) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StatusWarningDim)
                                    .border(1.dp, StatusWarning.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "This shared pass is older than 24 hours and may no longer be valid for boarding.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusWarning
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        QrCodeImage(
                            payload = ticket.qrPayload,
                            sizeDp = 180.dp,
                            contentDescription = "Read-only shared QR code for ${ticket.id}"
                        )

                        Spacer(Modifier.height(14.dp))

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = SlateSurfaceElevated,
                            border = BorderStroke(1.dp, SlateBorder)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("FROM", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        Text(ticket.fromStop, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = PiezoCyan, modifier = Modifier.padding(horizontal = 6.dp).size(18.dp))
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                        Text("TO", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        Text(ticket.toStop, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = SlateBorder)
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("SEATS", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        Text("${ticket.passengers}", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = TextPrimary)
                                    }
                                    Column {
                                        Text("FARE", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        Text(
                                            if (ticket.finalFareInr == 0) "FREE" else "₹${ticket.finalFareInr}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = if (ticket.finalFareInr == 0) BatteryEmerald else TextPrimary
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("PAYMENT", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        Text(
                                            if (ticket.paymentMethod == PaymentMethod.BARTER) "Barter" else "GPay/UPI",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Issued: ${ticket.issuedAtLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Read-only preview. Your own booked tickets were not modified.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = PiezoCyan, contentColor = Color.White),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Done", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SharedStatusBadge(
    label: String = "SHARED",
    isError: Boolean = false
) {
    val fg = if (isError) StatusCritical else RouteIndigo
    val bg = if (isError) StatusCriticalDim else RouteIndigoDim
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}

@Composable
fun TicketSyncStatusBadge(
    status: TicketSyncStatus,
    modifier: Modifier = Modifier
) {
    val (label, icon, fg, bg) = when (status) {
        TicketSyncStatus.SYNCED -> SyncBadgeStyle("SYNCED", Icons.Rounded.CloudDone, BatteryEmerald, BatteryEmeraldDim)
        TicketSyncStatus.PENDING -> SyncBadgeStyle("SYNCING", Icons.Rounded.CloudUpload, StatusWarning, StatusWarningDim)
        TicketSyncStatus.FAILED -> SyncBadgeStyle("SYNC FAILED", Icons.Rounded.SyncProblem, StatusCritical, StatusCriticalDim)
        TicketSyncStatus.LOCAL_ONLY -> SyncBadgeStyle("LOCAL", Icons.Rounded.CloudOff, TextMuted, SlateSurfaceElevated)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = status.label, tint = fg, modifier = Modifier.size(11.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}

private data class SyncBadgeStyle(
    val label: String,
    val icon: ImageVector,
    val fg: Color,
    val bg: Color
)

/**
 * In-app WebView preview of the exact bundled ticket.html viewer page using the ticket's
 * URL-encoded query parameters, so users can test and inspect the web ticket immediately.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebTicketPreviewDialog(
    ticket: BusTicket,
    onOpenInAppLink: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val assetUrl = remember(ticket.id, ticket.shareId, ticket.issuedAtMs) {
        TicketShareHelper.buildAssetPreviewUrl(ticket)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .testTag("web_ticket_preview_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = SlateSurface,
            border = BorderStroke(1.dp, SlateBorder),
            shadowElevation = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Web Ticket Preview", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = "ticket.html • ${ticket.id}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close web preview", tint = TextSecondary)
                    }
                }
                HorizontalDivider(color = SlateBorder)
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = false
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val uri = request?.url ?: return true
                                    return if (TicketShareHelper.isSupportedTicketUri(uri)) {
                                        onOpenInAppLink(uri)
                                        true
                                    } else {
                                        true
                                    }
                                }
                            }
                            loadUrl(assetUrl)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}
