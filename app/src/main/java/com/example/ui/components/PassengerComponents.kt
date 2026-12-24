package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Recycling
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.window.Dialog
import com.example.model.BusTicket
import com.example.model.PaymentMethod
import com.example.model.RouteStop
import com.example.ui.theme.BatteryEmerald
import com.example.ui.theme.BatteryEmeraldDim
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PiezoCyan
import com.example.ui.theme.PiezoCyanDim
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

@Composable
fun StopDropdownField(
    label: String,
    selectedCode: String,
    stops: List<RouteStop>,
    accent: Color,
    testTag: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = stops.firstOrNull { it.code == selectedCode } ?: stops.firstOrNull()

    Box(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .testTag(testTag)
                .clickable { expanded = true },
            shape = RoundedCornerShape(14.dp),
            color = SlateSurfaceElevated,
            border = BorderStroke(1.dp, if (expanded) accent else SlateBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accent)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = selected?.name ?: "Select stop",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Choose $label stop",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = SlateSurface
        ) {
            stops.forEach { stop ->
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stop.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (stop.code == selectedCode) PiezoCyan else TextPrimary,
                                fontWeight = if (stop.code == selectedCode) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Text(
                                text = stop.code,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(stop.code)
                    }
                )
            }
        }
    }
}

@Composable
fun SeatAvailabilityBadge(
    passengers: Int,
    maxCapacity: Int,
    modifier: Modifier = Modifier
) {
    val seatsLeft = (maxCapacity - passengers).coerceAtLeast(0)
    val (label, textColor, bgColor) = when {
        seatsLeft == 0 -> Triple("Bus Full", StatusCritical, StatusCriticalDim)
        seatsLeft <= 6 -> Triple("$seatsLeft Seats Left", StatusWarning, StatusWarningDim)
        else -> Triple("$seatsLeft Seats Available", BatteryEmerald, BatteryEmeraldDim)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, textColor.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(RoundedCornerShape(50))
                .background(textColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun TicketQrDialog(
    ticket: BusTicket,
    onDismiss: () -> Unit,
    onShareTicket: (() -> Unit)? = null,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("qr_ticket_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = SlateSurface,
            border = BorderStroke(1.dp, SlateBorder),
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PiezoCyanDim),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ConfirmationNumber,
                            contentDescription = "Bus ticket",
                            tint = PiezoCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (ticket.isActive) "Valid QR Bus Ticket" else "Used Ticket",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            if (ticket.isShared) {
                                SharedStatusBadge()
                            }
                            TicketSyncStatusBadge(status = ticket.syncStatus)
                        }
                        Text(
                            text = "ID: ${ticket.id}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close ticket", tint = TextSecondary)
                    }
                }

                Spacer(Modifier.height(14.dp))

                QrCodeImage(
                    payload = ticket.qrPayload,
                    sizeDp = 186.dp,
                    contentDescription = "QR code for ticket ${ticket.id}"
                )

                Spacer(Modifier.height(14.dp))

                // Route strip
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = SlateSurfaceElevated,
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("FROM", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                Text(ticket.fromStop, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(
                                Icons.Rounded.ArrowForward,
                                contentDescription = "to",
                                tint = PiezoCyan,
                                modifier = Modifier.padding(horizontal = 6.dp).size(18.dp)
                            )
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
                            TicketMetaCell("SEATS", "${ticket.passengers}")
                            TicketMetaCell(
                                "FARE",
                                if (ticket.finalFareInr == 0) "FREE" else "₹${ticket.finalFareInr}",
                                valueColor = if (ticket.finalFareInr == 0) BatteryEmerald else TextPrimary
                            )
                            TicketMetaCell(
                                "PAID VIA",
                                if (ticket.paymentMethod == PaymentMethod.BARTER) "Barter" else "GPay/UPI"
                            )
                        }

                        if (ticket.barterBottlesUsed > 0) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Recycling,
                                    contentDescription = null,
                                    tint = BatteryEmerald,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${ticket.barterBottlesUsed} recyclable bottle credit(s) redeemed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PiezoCyan
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Issued: ${ticket.issuedAtLabel} • Ref: ${ticket.paymentRef}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (onShareTicket != null && ticket.isActive) {
                    OutlinedButton(
                        onClick = onShareTicket,
                        border = BorderStroke(1.dp, PiezoCyan.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("qr_dialog_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = PiezoCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Share Ticket", color = PiezoCyan, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (primaryActionLabel != null && onPrimaryAction != null) {
                    Button(
                        onClick = onPrimaryAction,
                        colors = ButtonDefaults.buttonColors(containerColor = PiezoCyan, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("qr_dialog_primary_button")
                    ) {
                        Icon(
                            imageVector = if (ticket.isActive) Icons.Rounded.CheckCircle else Icons.Rounded.DirectionsBus,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(primaryActionLabel, fontWeight = FontWeight.Bold)
                    }
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        border = BorderStroke(1.dp, SlateBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(secondaryActionLabel, color = TextSecondary)
                    }
                }
                if (primaryActionLabel == null && secondaryActionLabel == null) {
                    Text(
                        text = "Show this QR code to the bus scanner when boarding.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun TicketMetaCell(
    label: String,
    value: String,
    valueColor: Color = TextPrimary
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(
            value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = valueColor
        )
    }
}

@Composable
fun PaymentMethodBadge(method: PaymentMethod) {
    val isBarter = method == PaymentMethod.BARTER
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (isBarter) BatteryEmeraldDim else PiezoCyanDim)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = if (isBarter) Icons.Rounded.Recycling else Icons.Rounded.AccountBalanceWallet,
            contentDescription = null,
            tint = if (isBarter) BatteryEmerald else PiezoCyan,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = if (isBarter) "BARTER" else "UPI",
            style = MaterialTheme.typography.labelSmall,
            color = if (isBarter) BatteryEmerald else PiezoCyan
        )
    }
}
