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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Recycling
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PassengerFareCalculator
import com.example.model.PassengerUiState
import com.example.model.PaymentMethod
import com.example.model.RouteStop
import com.example.ui.components.SectionHeader
import com.example.ui.components.StopDropdownField
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.BatteryEmerald
import com.example.ui.theme.BatteryEmeraldDim
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PiezoCyan
import com.example.ui.theme.PiezoCyanDim
import com.example.ui.theme.RouteIndigo
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun BookTicketScreen(
    stops: List<RouteStop>,
    passengerState: PassengerUiState,
    onSelectFrom: (String) -> Unit,
    onSelectTo: (String) -> Unit,
    onSwapStops: () -> Unit,
    onSetPassengers: (Int) -> Unit,
    onSelectPayment: (PaymentMethod) -> Unit,
    onSetBarterBottles: (Int) -> Unit,
    onAddDemoBottles: () -> Unit,
    onPayAndBook: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stopCount = PassengerFareCalculator.stopCount(stops, passengerState.fromStopCode, passengerState.toStopCode)
    val baseFare = PassengerFareCalculator.baseFareInr(stopCount, passengerState.passengers)
    val maxBottles = PassengerFareCalculator.maxBottlesForFare(baseFare, passengerState.recyclableBottleCredits)
    val bottlesApplied = if (passengerState.paymentMethod == PaymentMethod.BARTER) {
        passengerState.barterBottlesToUse.coerceIn(0, maxBottles)
    } else 0
    val discount = PassengerFareCalculator.discountInr(baseFare, bottlesApplied)
    val totalPayable = (baseFare - discount).coerceAtLeast(0)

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
            // 1. Route Selection
            item {
                SectionHeader("Select Journey", PiezoCyan)
                Spacer(Modifier.height(6.dp))
                TelemetryCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StopDropdownField(
                                label = "From Stop",
                                selectedCode = passengerState.fromStopCode,
                                stops = stops,
                                accent = PiezoCyan,
                                testTag = "book_from_dropdown",
                                onSelect = onSelectFrom
                            )
                            StopDropdownField(
                                label = "To Stop",
                                selectedCode = passengerState.toStopCode,
                                stops = stops,
                                accent = RouteIndigo,
                                testTag = "book_to_dropdown",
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
                                modifier = Modifier.testTag("book_swap_stops_button")
                            ) {
                                Icon(Icons.Rounded.SwapVert, contentDescription = "Swap stops", tint = PiezoCyan)
                            }
                        }
                    }

                    if (stopCount == 0) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Please choose two different stops to calculate your fare.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusCritical
                        )
                    } else {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "$stopCount stop(s) • ₹${PassengerUiState.BASE_FARE_PER_PERSON} base + ₹${PassengerUiState.PER_EXTRA_STOP_FARE}/extra stop per passenger",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // 2. Passengers Count
            item {
                TelemetryCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Passengers", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Up to ${PassengerUiState.MAX_PASSENGERS} seats per QR ticket", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = SlateSurfaceElevated,
                                border = BorderStroke(1.dp, SlateBorder)
                            ) {
                                IconButton(
                                    onClick = { onSetPassengers(passengerState.passengers - 1) },
                                    enabled = passengerState.passengers > 1,
                                    modifier = Modifier.testTag("book_passengers_minus")
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease passengers", tint = TextPrimary)
                                }
                            }
                            Text(
                                text = "${passengerState.passengers}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = PiezoCyan,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            Surface(
                                shape = CircleShape,
                                color = PiezoCyanDim,
                                border = BorderStroke(1.dp, PiezoCyan.copy(alpha = 0.45f))
                            ) {
                                IconButton(
                                    onClick = { onSetPassengers(passengerState.passengers + 1) },
                                    enabled = passengerState.passengers < PassengerUiState.MAX_PASSENGERS,
                                    modifier = Modifier.testTag("book_passengers_plus")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase passengers", tint = PiezoCyan)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Payment Method (GPay / UPI vs Barter System)
            item {
                SectionHeader("Payment Option", BatteryEmerald)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PaymentOptionCard(
                        title = "GPay / UPI",
                        subtitle = "Instant payment",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        selected = passengerState.paymentMethod == PaymentMethod.UPI,
                        accent = PiezoCyan,
                        tag = "payment_option_upi",
                        onClick = { onSelectPayment(PaymentMethod.UPI) },
                        modifier = Modifier.weight(1f)
                    )
                    PaymentOptionCard(
                        title = "Barter System",
                        subtitle = "${passengerState.recyclableBottleCredits} credits ready",
                        icon = Icons.Rounded.Recycling,
                        selected = passengerState.paymentMethod == PaymentMethod.BARTER,
                        accent = BatteryEmerald,
                        tag = "payment_option_barter",
                        onClick = { onSelectPayment(PaymentMethod.BARTER) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                if (passengerState.paymentMethod == PaymentMethod.UPI) {
                    TelemetryCard(borderColor = SlateBorder) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = PiezoCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Simulated Instant UPI Payment", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text("piezosolarbus@okeco • Earn +${passengerState.passengers * 2} Eco Points", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                } else {
                    TelemetryCard(
                        backgroundColor = BatteryEmeraldDim.copy(alpha = 0.45f),
                        borderColor = BatteryEmerald.copy(alpha = 0.45f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Redeem Recyclable Bottles", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    text = "1 bottle = 5 pts = ₹5 off • Balance: ${passengerState.ecoPointsBalance} pts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            TextButton(
                                onClick = onAddDemoBottles,
                                modifier = Modifier.testTag("add_demo_bottles_button")
                            ) {
                                Text("+2 Bottles", color = PiezoCyan, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Bottles to redeem:", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White,
                                    border = BorderStroke(1.dp, SlateBorder)
                                ) {
                                    IconButton(
                                        onClick = { onSetBarterBottles(bottlesApplied - 1) },
                                        enabled = bottlesApplied > 0
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Use fewer bottles", tint = TextPrimary)
                                    }
                                }
                                Text(
                                    text = "$bottlesApplied / $maxBottles",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = BatteryEmerald
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White,
                                    border = BorderStroke(1.dp, BatteryEmerald.copy(alpha = 0.5f))
                                ) {
                                    IconButton(
                                        onClick = { onSetBarterBottles(bottlesApplied + 1) },
                                        enabled = bottlesApplied < maxBottles
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Use more bottles", tint = BatteryEmerald)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Fare Summary & Pay CTA
            item {
                TelemetryCard(borderColor = PiezoCyan.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Base Fare ($stopCount stops × ${passengerState.passengers})", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Text("₹$baseFare", fontFamily = JetBrainsMonoFontFamily, color = TextPrimary)
                    }
                    if (discount > 0) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Barter Discount ($bottlesApplied bottle(s))", style = MaterialTheme.typography.bodyMedium, color = BatteryEmerald)
                            Text("-₹$discount", fontFamily = JetBrainsMonoFontFamily, color = BatteryEmerald, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = SlateBorder)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Total Payable", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = if (totalPayable == 0 && stopCount > 0) "FREE (₹0)" else "₹$totalPayable",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = if (totalPayable == 0 && stopCount > 0) BatteryEmerald else PiezoCyan
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onPayAndBook,
                        enabled = stopCount > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = PiezoCyan, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("pay_and_book_button")
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (totalPayable == 0 && stopCount > 0) "Redeem & Generate QR Ticket" else "Pay & Book • ₹$totalPayable",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun PaymentOptionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(78.dp)
            .testTag(tag)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accent.copy(alpha = 0.1f) else SlateSurface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else SlateBorder),
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(icon, contentDescription = title, tint = if (selected) accent else TextSecondary, modifier = Modifier.size(18.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) accent else TextPrimary,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                maxLines = 1
            )
        }
    }
}
