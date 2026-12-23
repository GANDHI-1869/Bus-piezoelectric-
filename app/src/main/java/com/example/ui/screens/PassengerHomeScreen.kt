package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Recycling
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BusTicket
import com.example.model.PassengerFareCalculator
import com.example.model.PassengerUiState
import com.example.model.TelemetryUiState
import com.example.ui.components.SeatAvailabilityBadge
import com.example.ui.components.StopDropdownField
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.BatteryEmerald
import com.example.ui.theme.BatteryEmeraldDim
import com.example.ui.theme.PiezoCyan
import com.example.ui.theme.PiezoCyanDim
import com.example.ui.theme.RouteIndigo
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Passenger-first Home screen.
 * Intentionally avoids engineering metrics (no watts, voltage, battery %, or kg weight).
 */
@Composable
fun PassengerHomeScreen(
    telemetryState: TelemetryUiState,
    passengerState: PassengerUiState,
    onSelectFrom: (String) -> Unit,
    onSelectTo: (String) -> Unit,
    onSwapStops: () -> Unit,
    onBookClicked: () -> Unit,
    onTrackMapClicked: () -> Unit,
    onOpenTicketsClicked: () -> Unit,
    onShowTicketQr: (BusTicket) -> Unit,
    modifier: Modifier = Modifier
) {
    val stops = telemetryState.routeStops
    val gps = telemetryState.packet.gps
    val load = telemetryState.packet.load
    val (nextStop, etaMins) = PassengerFareCalculator.nextStopAndEta(
        stops = stops,
        progressPct = gps.routeProgressPct,
        speedKmh = gps.speedKmh
    )
    val activeTicket = passengerState.tickets.firstOrNull { it.isActive }
    val selectedStopCount = PassengerFareCalculator.stopCount(
        stops,
        passengerState.fromStopCode,
        passengerState.toStopCode
    )
    val previewFare = PassengerFareCalculator.baseFareInr(selectedStopCount, 1)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Destination Search Hero Card ("Where are you going?")
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = SlateSurface,
                    border = BorderStroke(1.dp, PiezoCyan.copy(alpha = 0.28f)),
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFFECF7F0), Color.White)
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(PiezoCyanDim),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Eco,
                                    contentDescription = "Eco transit",
                                    tint = PiezoCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Where are you going?",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Clean solar-powered city rides",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StopDropdownField(
                                    label = "From",
                                    selectedCode = passengerState.fromStopCode,
                                    stops = stops,
                                    accent = PiezoCyan,
                                    testTag = "home_from_dropdown",
                                    onSelect = onSelectFrom
                                )
                                StopDropdownField(
                                    label = "To",
                                    selectedCode = passengerState.toStopCode,
                                    stops = stops,
                                    accent = RouteIndigo,
                                    testTag = "home_to_dropdown",
                                    onSelect = onSelectTo
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = CircleShape,
                                color = SlateSurfaceElevated,
                                border = BorderStroke(1.dp, SlateBorder)
                            ) {
                                IconButton(
                                    onClick = onSwapStops,
                                    modifier = Modifier.testTag("home_swap_stops_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.SwapVert,
                                        contentDescription = "Swap stops",
                                        tint = PiezoCyan
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Button(
                            onClick = onBookClicked,
                            enabled = selectedStopCount > 0,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PiezoCyan,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("passenger_home_book_button")
                        ) {
                            Icon(Icons.Rounded.ConfirmationNumber, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (selectedStopCount > 0) "Book Ticket • From ₹$previewFare" else "Choose Different Stops",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }

            // Live Bus Card (Next Stop, ETA, Seat Availability — NO technical metrics)
            item {
                TelemetryCard(borderColor = SlateBorder) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BatteryEmeraldDim),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.DirectionsBus,
                                contentDescription = "Live eco bus",
                                tint = PiezoCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PiezoSolar Bus #04",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Central Station → Tech Park",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        SeatAvailabilityBadge(
                            passengers = load.passengers,
                            maxCapacity = load.maxCapacity
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = SlateSurfaceElevated,
                            border = BorderStroke(1.dp, SlateBorder)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("NEXT STOP", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = nextStop?.name ?: "Terminal",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.weight(0.7f),
                            shape = RoundedCornerShape(14.dp),
                            color = PiezoCyanDim,
                            border = BorderStroke(1.dp, PiezoCyan.copy(alpha = 0.3f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = PiezoCyan,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text("ETA", style = MaterialTheme.typography.labelSmall, color = PiezoCyan)
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = if (etaMins <= 0) "Arriving" else "$etaMins mins",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PiezoCyan
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    LinearProgressIndicator(
                        progress = { (gps.routeProgressPct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                        color = PiezoCyan,
                        trackColor = SlateSurfaceElevated
                    )
                    Spacer(Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onTrackMapClicked,
                        border = BorderStroke(1.dp, PiezoCyan.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("passenger_home_map_button")
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, tint = PiezoCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Track Live Bus on Map", color = PiezoCyan, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Eco Rewards / Barter System Promo Strip
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onBookClicked() },
                    shape = RoundedCornerShape(18.dp),
                    color = BatteryEmeraldDim,
                    border = BorderStroke(1.dp, BatteryEmerald.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Recycling,
                                contentDescription = "Eco Barter",
                                tint = BatteryEmerald,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${passengerState.ecoPointsBalance} Eco Points (${passengerState.recyclableBottleCredits} Bottle Credits)",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Redeem recyclable bottles with the Barter System for discounted or free rides.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // Active Ticket Shortcut Card
            if (activeTicket != null) {
                item {
                    TelemetryCard(
                        borderColor = PiezoCyan.copy(alpha = 0.45f),
                        modifier = Modifier
                            .testTag("home_active_ticket_card")
                            .clickable { onShowTicketQr(activeTicket) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(PiezoCyanDim),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.ConfirmationNumber,
                                    contentDescription = "Active ticket",
                                    tint = PiezoCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ACTIVE TICKET • ${activeTicket.id}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PiezoCyan
                                )
                                Text(
                                    text = "${activeTicket.fromStop} → ${activeTicket.toStop}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${activeTicket.passengers} seat(s) • Tap to show QR code",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            IconButton(onClick = onOpenTicketsClicked) {
                                Icon(
                                    Icons.Rounded.ArrowForward,
                                    contentDescription = "View all tickets",
                                    tint = PiezoCyan
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(10.dp)) }
        }
    }
}
