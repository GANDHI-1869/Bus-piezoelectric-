package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BusTicket
import com.example.model.TicketSyncStatus
import com.example.ui.components.PaymentMethodBadge
import com.example.ui.components.SharedStatusBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.components.TicketSyncStatusBadge
import com.example.ui.theme.BatteryEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PiezoCyan
import com.example.ui.theme.PiezoCyanDim
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MyTicketsScreen(
    tickets: List<BusTicket>,
    onOpenTicketQr: (BusTicket) -> Unit,
    onShareTicket: (BusTicket) -> Unit,
    onBookRideClicked: () -> Unit,
    onRetrySync: (BusTicket) -> Unit = {},
    onOpenLocalHtmlUri: ((android.net.Uri) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showActiveOnly by remember { mutableStateOf(true) }
    val activeTickets = remember(tickets) { tickets.filter { it.isActive } }
    val pastTickets = remember(tickets) { tickets.filter { !it.isActive } }
    val displayed = if (showActiveOnly) activeTickets else pastTickets
    val htmlPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onOpenLocalHtmlUri?.invoke(uri)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = showActiveOnly,
                    onClick = { showActiveOnly = true },
                    label = { Text("Active (${activeTickets.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = SlateSurfaceElevated,
                        selectedContainerColor = PiezoCyanDim,
                        selectedLabelColor = PiezoCyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = showActiveOnly,
                        borderColor = SlateBorder,
                        selectedBorderColor = PiezoCyan.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.testTag("tickets_filter_active")
                )
                FilterChip(
                    selected = !showActiveOnly,
                    onClick = { showActiveOnly = false },
                    label = { Text("Past (${pastTickets.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = SlateSurfaceElevated,
                        selectedContainerColor = PiezoCyanDim,
                        selectedLabelColor = PiezoCyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = !showActiveOnly,
                        borderColor = SlateBorder,
                        selectedBorderColor = PiezoCyan.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.testTag("tickets_filter_past")
                )
                if (onOpenLocalHtmlUri != null) {
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(
                        onClick = {
                            htmlPickerLauncher.launch(arrayOf("text/html", "application/xhtml+xml"))
                        },
                        border = BorderStroke(1.dp, PiezoCyan.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_html_in_chrome_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInBrowser,
                            contentDescription = "Open HTML file in Chrome",
                            tint = PiezoCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Open HTML",
                            color = PiezoCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            if (displayed.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(PiezoCyanDim),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.ConfirmationNumber,
                                contentDescription = "No tickets",
                                tint = PiezoCyan,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (showActiveOnly) "No active tickets yet" else "No past rides yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (showActiveOnly) {
                                "Book a ride using GPay / UPI or redeem recyclable bottles with the Barter System."
                            } else {
                                "Completed tickets you mark as used will be archived here."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        if (showActiveOnly) {
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = onBookRideClicked,
                                colors = ButtonDefaults.buttonColors(containerColor = PiezoCyan, contentColor = Color.White),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp).testTag("tickets_empty_book_button")
                            ) {
                                Text("Book a Ride", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(displayed, key = { it.id }) { ticket ->
                        TicketSummaryCard(
                            ticket = ticket,
                            onClick = { onOpenTicketQr(ticket) },
                            onShare = { onShareTicket(ticket) },
                            onRetrySync = { onRetrySync(ticket) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TicketSummaryCard(
    ticket: BusTicket,
    onClick: () -> Unit,
    onShare: () -> Unit,
    onRetrySync: () -> Unit
) {
    TelemetryCard(
        borderColor = if (ticket.isActive) PiezoCyan.copy(alpha = 0.4f) else SlateBorder,
        modifier = Modifier
            .testTag("ticket_card_${ticket.id}")
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (ticket.isActive) PiezoCyanDim else SlateSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCode2,
                    contentDescription = "Open QR code",
                    tint = if (ticket.isActive) PiezoCyan else TextMuted,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = ticket.id,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (ticket.isActive) PiezoCyan else TextMuted
                    )
                    PaymentMethodBadge(ticket.paymentMethod)
                    if (ticket.isShared) {
                        SharedStatusBadge()
                    }
                    TicketSyncStatusBadge(status = ticket.syncStatus)
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${ticket.fromStop} → ${ticket.toStop}",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${ticket.passengers} seat(s) • ${ticket.issuedAtLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (ticket.finalFareInr == 0) "FREE" else "₹${ticket.finalFareInr}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = if (ticket.finalFareInr == 0) BatteryEmerald else TextPrimary
                )
                Text(
                    text = if (ticket.isActive) "TAP QR" else "USED",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (ticket.isActive) PiezoCyan else TextMuted
                )
            }
        }

        if (ticket.isActive || ticket.syncStatus == TicketSyncStatus.FAILED) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = SlateBorder)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (ticket.isActive) {
                    OutlinedButton(
                        onClick = onShare,
                        border = BorderStroke(1.dp, PiezoCyan.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_ticket_${ticket.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share ticket ${ticket.id}",
                            tint = PiezoCyan,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (ticket.isShared) "Share Again" else "Share Ticket",
                            color = PiezoCyan,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }
                }
                if (ticket.syncStatus == TicketSyncStatus.FAILED) {
                    OutlinedButton(
                        onClick = onRetrySync,
                        border = BorderStroke(1.dp, SlateBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("retry_sync_${ticket.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "Retry cloud sync for ${ticket.id}",
                            tint = PiezoCyan,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Retry Sync",
                            color = PiezoCyan,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
