package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.BusTicket
import com.example.model.PaymentMethod
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface SharedTicketResult {
    data class Valid(
        val ticket: BusTicket,
        val isExpired: Boolean
    ) : SharedTicketResult

    data class Invalid(val reason: String) : SharedTicketResult
}

/**
 * Handles deterministic share ID generation, safe piezosolar://ticket deep link encoding/decoding,
 * shareable PNG QR ticket card rendering, cache cleanup, and native Android sharing via FileProvider.
 */
object TicketShareHelper {

    /**
     * Default HTTPS viewer URL placeholder.
     * Note: gen-lang-client-0835805649.web.app currently hosts another app on this shared project.
     * Deploy /public/ticket.html to GitHub Pages / Vercel / a dedicated Firebase Hosting site and
     * update the URL in the Share Ticket sheet (or change this constant).
     */
    const val WEB_TICKET_BASE_URL = "https://gen-lang-client-0835805649.web.app/ticket.html"

    fun isUnconfiguredPlaceholderHost(url: String): Boolean {
        val trimmed = url.trim().lowercase(Locale.US)
        return trimmed.isBlank() || trimmed.contains("gen-lang-client-0835805649.web.app")
    }

    private const val DEEP_LINK_SCHEME = "piezosolar"
    private const val DEEP_LINK_HOST = "ticket"
    private const val SHARED_DIR_NAME = "shared_tickets"
    private const val MAX_CACHED_IMAGES = 5
    private const val CACHE_MAX_AGE_MS = 60L * 60L * 1000L       // 1 hour
    private const val PASS_VALIDITY_MS = 24L * 60L * 60L * 1000L // 24 hours
    private const val MAX_PARAM_LEN = 80

    private val dateFormatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)

    /**
     * Deterministic 10-char uppercase identifier derived from immutable ticket fields.
     */
    fun computeShareId(ticket: BusTicket): String {
        val seed = listOf(
            ticket.id,
            ticket.fromCode,
            ticket.toCode,
            ticket.passengers.toString(),
            ticket.issuedAtMs.toString(),
            ticket.paymentMethod.name
        ).joinToString("|")
        return try {
            val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
            digest.take(5).joinToString("") { "%02X".format(it) }
        } catch (_: Exception) {
            seed.hashCode().toUInt().toString(16).uppercase(Locale.US).padStart(8, '0')
        }
    }

    private fun buildTicketQueryString(ticket: BusTicket): String {
        val sid = ticket.shareId.ifBlank { computeShareId(ticket) }
        val built = Uri.Builder()
            .appendQueryParameter("id", ticket.id)
            .appendQueryParameter("sid", sid)
            .appendQueryParameter("route", "${ticket.fromCode}-${ticket.toCode}")
            .appendQueryParameter("from", ticket.fromStop.take(MAX_PARAM_LEN))
            .appendQueryParameter("to", ticket.toStop.take(MAX_PARAM_LEN))
            .appendQueryParameter("seats", ticket.passengers.toString())
            .appendQueryParameter("fare", ticket.finalFareInr.toString())
            .appendQueryParameter("pay", ticket.paymentMethod.name)
            .appendQueryParameter("bottles", ticket.barterBottlesUsed.toString())
            .appendQueryParameter("ts", ticket.issuedAtMs.toString())
            .build()
        return built.encodedQuery.orEmpty()
    }

    /**
     * Builds the shareable HTTPS HTML viewer URL with every query parameter URL-encoded.
     */
    fun buildWebTicketUrl(ticket: BusTicket, baseUrl: String = WEB_TICKET_BASE_URL): String {
        val safeBase = baseUrl.trim().takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: WEB_TICKET_BASE_URL
        val cleanBase = safeBase.substringBefore("?")
        return "$cleanBase?${buildTicketQueryString(ticket)}"
    }

    /**
     * Builds the in-app WebView URL backed by the bundled assets/ticket.html viewer.
     */
    fun buildAssetPreviewUrl(ticket: BusTicket): String {
        return "file:///android_asset/ticket.html?${buildTicketQueryString(ticket)}"
    }

    /**
     * Builds the optional piezosolar://ticket deep link used by ticket.html's "Open in App" button.
     */
    fun buildDeepLink(ticket: BusTicket): String {
        val sid = ticket.shareId.ifBlank { computeShareId(ticket) }
        return Uri.Builder()
            .scheme(DEEP_LINK_SCHEME)
            .authority(DEEP_LINK_HOST)
            .appendQueryParameter("id", ticket.id)
            .appendQueryParameter("sid", sid)
            .appendQueryParameter("route", "${ticket.fromCode}-${ticket.toCode}")
            .appendQueryParameter("from", ticket.fromStop.take(MAX_PARAM_LEN))
            .appendQueryParameter("to", ticket.toStop.take(MAX_PARAM_LEN))
            .appendQueryParameter("seats", ticket.passengers.toString())
            .appendQueryParameter("fare", ticket.finalFareInr.toString())
            .appendQueryParameter("pay", ticket.paymentMethod.name)
            .appendQueryParameter("bottles", ticket.barterBottlesUsed.toString())
            .appendQueryParameter("ts", ticket.issuedAtMs.toString())
            .build()
            .toString()
    }

    fun isSupportedTicketUri(uri: Uri?): Boolean {
        if (uri == null) return false
        val isCustomScheme = DEEP_LINK_SCHEME.equals(uri.scheme, ignoreCase = true) &&
            DEEP_LINK_HOST.equals(uri.host, ignoreCase = true)
        val isHttpsTicketPage = "https".equals(uri.scheme, ignoreCase = true) &&
            (uri.path?.endsWith("/ticket.html", ignoreCase = true) == true)
        return isCustomScheme || isHttpsTicketPage
    }

    /**
     * Parses route strings such as "CS-01-AA-04" (hyphenated stop codes) and "CS01-AA04"
     * into a (fromCode, toCode) pair without rejecting valid stops.
     */
    private fun parseRouteCodes(route: String): Pair<String, String>? {
        val parts = route.split("-").map { it.trim() }.filter { it.isNotEmpty() }
        return when {
            parts.size == 2 -> parts[0].take(12) to parts[1].take(12)
            parts.size >= 4 && parts.size % 2 == 0 -> {
                val mid = parts.size / 2
                parts.subList(0, mid).joinToString("-").take(12) to
                    parts.subList(mid, parts.size).joinToString("-").take(12)
            }
            else -> null
        }
    }

    /**
     * Strictly validates and decodes an incoming piezosolar://ticket or https://.../ticket.html URI
     * without ever throwing.
     */
    fun parseDeepLink(uri: Uri?): SharedTicketResult {
        if (uri == null) return SharedTicketResult.Invalid("Empty ticket link.")
        if (!isSupportedTicketUri(uri)) {
            return SharedTicketResult.Invalid("Unsupported ticket link format.")
        }

        val id = uri.getQueryParameter("id")?.trim()?.take(32)
        val route = uri.getQueryParameter("route")?.trim()?.take(32)
        val tsRaw = uri.getQueryParameter("ts")?.trim()
        val tsMs = tsRaw?.toLongOrNull()

        if (id.isNullOrBlank() || route.isNullOrBlank() || tsMs == null || tsMs <= 0L) {
            return SharedTicketResult.Invalid("This shared ticket link is missing required details.")
        }

        val parsedRoute = parseRouteCodes(route)
            ?: return SharedTicketResult.Invalid("The shared route code is invalid.")
        val fromCode = parsedRoute.first
        val toCode = parsedRoute.second
        val fromName = uri.getQueryParameter("from")?.trim()?.take(MAX_PARAM_LEN).takeUnless { it.isNullOrBlank() } ?: fromCode
        val toName = uri.getQueryParameter("to")?.trim()?.take(MAX_PARAM_LEN).takeUnless { it.isNullOrBlank() } ?: toCode

        val seats = uri.getQueryParameter("seats")?.toIntOrNull()?.coerceIn(1, 6) ?: 1
        val fare = uri.getQueryParameter("fare")?.toIntOrNull()?.coerceIn(0, 5000) ?: 0
        val bottles = uri.getQueryParameter("bottles")?.toIntOrNull()?.coerceIn(0, 100) ?: 0
        val payParam = uri.getQueryParameter("pay")?.trim()?.uppercase(Locale.US)
        val paymentMethod = PaymentMethod.entries.firstOrNull { it.name == payParam } ?: PaymentMethod.UPI
        val sidParam = uri.getQueryParameter("sid")?.trim()?.take(20)

        val now = System.currentTimeMillis()
        // Treat tickets older than 24h or timestamped absurdly far in the future as expired/unverified
        val isExpired = (now - tsMs) > PASS_VALIDITY_MS || tsMs > (now + 10 * 60 * 1000L)
        val issuedLabel = try {
            dateFormatter.format(Date(tsMs))
        } catch (_: Exception) {
            "Unknown time"
        }

        val reconstructed = BusTicket(
            id = id,
            fromStop = fromName,
            fromCode = fromCode,
            toStop = toName,
            toCode = toCode,
            passengers = seats,
            stopCount = 1,
            baseFareInr = fare + bottles * 5,
            finalFareInr = fare,
            barterBottlesUsed = bottles,
            paymentMethod = paymentMethod,
            paymentRef = "SHARED-READONLY",
            issuedAtLabel = issuedLabel,
            issuedAtMs = tsMs,
            isActive = !isExpired,
            qrPayload = buildString {
                append("PIEZOSOLAR|SHARED|")
                append("ID=").append(id).append('|')
                append("FROM=").append(fromCode).append('|')
                append("TO=").append(toCode).append('|')
                append("SEATS=").append(seats).append('|')
                append("FARE=INR").append(fare).append('|')
                append("PAY=").append(paymentMethod.name).append('|')
                append("TS=").append(tsMs)
            },
            shareId = sidParam ?: "",
            isShared = true
        )
        val finalTicket = if (reconstructed.shareId.isBlank()) {
            reconstructed.copy(shareId = computeShareId(reconstructed))
        } else {
            reconstructed
        }
        return SharedTicketResult.Valid(ticket = finalTicket, isExpired = isExpired)
    }

    /**
     * Renders a crisp white-and-green PNG ticket card containing the scannable QR code
     * and essential ride metadata for sharing via Android's native share sheet.
     */
    fun renderShareableTicketBitmap(ticket: BusTicket): Bitmap {
        val width = 1080
        val height = 1480
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgGreenTint = Color.rgb(246, 250, 247) // #F6FAF7
        val forestGreen = Color.rgb(21, 128, 61)   // #15803D
        val mintTint = Color.rgb(230, 244, 235)    // #E6F4EB
        val deepInk = Color.rgb(16, 34, 24)        // #102218
        val mutedInk = Color.rgb(92, 114, 101)
        val borderColor = Color.rgb(215, 228, 219) // #D7E4DB

        canvas.drawColor(bgGreenTint)

        val cardRect = RectF(56f, 56f, width - 56f, height - 56f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(cardRect, 44f, 44f, cardPaint)
        canvas.drawRoundRect(cardRect, 44f, 44f, borderPaint)

        // Header eco-green band
        val headerRect = RectF(56f, 56f, width - 56f, 248f)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = forestGreen }
        canvas.drawRoundRect(headerRect, 44f, 44f, headerPaint)
        // Square off bottom corners of header
        canvas.drawRect(56f, 200f, width - 56f, 248f, headerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            textSize = 30f
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText("PiezoSolar Bus", 112f, 146f, titlePaint)
        canvas.drawText("Digital Eco Pass  •  Shared QR Ticket", 112f, 198f, subtitlePaint)

        // Ticket ID pill on top-right
        val sid = ticket.shareId.ifBlank { computeShareId(ticket) }
        val idPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 28f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(ticket.id, width - 112f, 146f, idPaint)

        // QR Code frame
        val qrSize = 580
        val qrLeft = (width - qrSize) / 2f
        val qrTop = 310f
        val qrFrameRect = RectF(qrLeft - 28f, qrTop - 28f, qrLeft + qrSize + 28f, qrTop + qrSize + 28f)
        val qrBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(qrFrameRect, 28f, 28f, qrBgPaint)
        canvas.drawRoundRect(qrFrameRect, 28f, 28f, borderPaint)

        val qrBmp = encodeQrBitmap(ticket.qrPayload, qrSize, deepInk)
        if (qrBmp != null) {
            canvas.drawBitmap(qrBmp, qrLeft, qrTop, null)
        }

        // Route summary box
        val routeTop = 964f
        val routeRect = RectF(104f, routeTop, width - 104f, routeTop + 170f)
        val routeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mintTint }
        canvas.drawRoundRect(routeRect, 28f, 28f, routeBgPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deepInk
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText("FROM", 142f, routeTop + 56f, labelPaint)
        canvas.drawText(ticket.fromStop.take(22), 142f, routeTop + 104f, valuePaint)
        canvas.drawText(ticket.fromCode, 142f, routeTop + 142f, labelPaint)

        val rightLabelPaint = Paint(labelPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightValuePaint = Paint(valuePaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("TO", width - 142f, routeTop + 56f, rightLabelPaint)
        canvas.drawText(ticket.toStop.take(22), width - 142f, routeTop + 104f, rightValuePaint)
        canvas.drawText(ticket.toCode, width - 142f, routeTop + 142f, rightLabelPaint)

        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestGreen
            textSize = 48f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("→", width / 2f, routeTop + 108f, arrowPaint)

        // Details row (Seats, Fare, Payment Method)
        val detailsY = 1202f
        val payLabel = if (ticket.paymentMethod == PaymentMethod.BARTER) "Barter System" else "GPay / UPI"
        val fareLabel = if (ticket.finalFareInr == 0) "FREE (₹0)" else "₹${ticket.finalFareInr}"
        val centerLabel = Paint(labelPaint).apply { textAlign = Paint.Align.CENTER }
        val centerValue = Paint(valuePaint).apply {
            textSize = 34f
            textAlign = Paint.Align.CENTER
        }

        canvas.drawText("SEATS", 210f, detailsY, labelPaint.apply { textAlign = Paint.Align.CENTER })
        canvas.drawText("${ticket.passengers}", 210f, detailsY + 46f, centerValue)

        canvas.drawText("FARE", width / 2f, detailsY, centerLabel)
        canvas.drawText(fareLabel, width / 2f, detailsY + 46f, centerValue.apply { color = forestGreen })

        canvas.drawText("PAYMENT", width - 210f, detailsY, centerLabel)
        canvas.drawText(payLabel, width - 210f, detailsY + 46f, Paint(centerValue).apply { color = deepInk; textSize = 30f })

        // Timestamp & Share footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Issued: ${ticket.issuedAtLabel}  •  Share ID: $sid", width / 2f, 1326f, footerPaint)
        canvas.drawText("Single-use shared pass preview • Scan when boarding", width / 2f, 1372f, footerPaint)

        return bitmap
    }

    /**
     * Saves the rendered QR ticket card to cache/shared_tickets, cleans up stale files,
     * and launches the native Android share sheet via FileProvider.
     */
    fun shareQrImage(context: Context, ticket: BusTicket): Result<Unit> {
        return runCatching {
            val sharedDir = File(context.cacheDir, SHARED_DIR_NAME).apply { mkdirs() }
            cleanupOldCachedFiles(sharedDir)

            val safeId = ticket.id.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(sharedDir, "ticket_${safeId}_${System.currentTimeMillis()}.png")
            val bitmap = renderShareableTicketBitmap(ticket)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val fareText = if (ticket.finalFareInr == 0) "FREE" else "₹${ticket.finalFareInr}"
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "PiezoSolar Bus Ticket ${ticket.id}: ${ticket.fromStop} → ${ticket.toStop} (${ticket.passengers} seat(s), $fareText)"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Share QR Bus Ticket")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }

    private const val CHROME_PACKAGE = "com.android.chrome"
    private const val MAX_IMPORTED_HTML_BYTES = 5L * 1024L * 1024L // 5 MB safety limit

    private fun createHtmlTicketFile(context: Context, ticket: BusTicket): File {
        val sharedDir = File(context.cacheDir, SHARED_DIR_NAME).apply { mkdirs() }
        cleanupOldCachedFiles(sharedDir)

        val template = context.assets.open("ticket.html").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val queryLiteral = JSONObject.quote("?${buildTicketQueryString(ticket)}")
        // Escape </script> inside JSON literal defensively
        val safeLiteral = queryLiteral.replace("</", "<\\/")
        val preloadTag = "<script>window.__PRELOADED_QUERY__=$safeLiteral;</script>\n</head>"
        val renderedHtml = template.replaceFirst("</head>", preloadTag)

        val safeId = ticket.id.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return File(sharedDir, "ticket_${safeId}_${System.currentTimeMillis()}.html").apply {
            writeText(renderedHtml, Charsets.UTF_8)
        }
    }

    /**
     * Exports a self-contained HTML pass file built from bundled assets/ticket.html with
     * JSON-quoted query parameters preloaded so any browser opens the full ticket immediately
     * even before deploying external web hosting.
     */
    fun shareHtmlTicketFile(context: Context, ticket: BusTicket): Result<Unit> {
        return runCatching {
            val file = createHtmlTicketFile(context, ticket)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/html"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "PiezoSolar Bus Ticket ${ticket.id}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Share HTML Bus Pass")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }

    /**
     * Generates a self-contained HTML ticket file and opens it directly in Chrome
     * (falling back to the system browser chooser if Chrome is unavailable).
     */
    fun openHtmlTicketInChrome(context: Context, ticket: BusTicket): Result<Unit> {
        return runCatching {
            val file = createHtmlTicketFile(context, ticket)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            launchHtmlUriInChrome(context, uri)
        }
    }

    /**
     * Copies a user-selected local HTML file (from SAF OpenDocument picker) into app cache
     * with a strict size cap, re-exposes it via FileProvider, and opens it in Chrome.
     */
    fun openPickedHtmlInChrome(context: Context, sourceUri: Uri): Result<Unit> {
        return runCatching {
            val sharedDir = File(context.cacheDir, SHARED_DIR_NAME).apply { mkdirs() }
            cleanupOldCachedFiles(sharedDir)

            val targetFile = File(sharedDir, "local_${System.currentTimeMillis()}.html")
            var totalBytes = 0L
            val buffer = ByteArray(8192)
            val input = context.contentResolver.openInputStream(sourceUri)
                ?: throw IllegalStateException("Unable to read selected HTML file.")
            input.use { src ->
                FileOutputStream(targetFile).use { dst ->
                    while (true) {
                        val read = src.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_IMPORTED_HTML_BYTES) {
                            targetFile.delete()
                            throw IllegalArgumentException("HTML file is too large (max 5 MB).")
                        }
                        dst.write(buffer, 0, read)
                    }
                    dst.flush()
                }
            }

            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )
            launchHtmlUriInChrome(context, shareUri)
        }
    }

    private fun launchHtmlUriInChrome(context: Context, contentUri: Uri) {
        val chromeIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "text/html")
            setPackage(CHROME_PACKAGE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chromeIntent)
            return
        } catch (_: android.content.ActivityNotFoundException) {
            // Fall through to generic browser / HTML viewer chooser
        }

        val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "text/html")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(fallbackIntent, "Open HTML with Chrome / Browser")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    /**
     * Shares an HTTPS HTML viewer URL for the ticket via the native Android share sheet.
     * Opens directly in Chrome / any browser without requiring the app.
     */
    fun shareTicketLink(context: Context, ticket: BusTicket, baseUrl: String = WEB_TICKET_BASE_URL) {
        val link = buildWebTicketUrl(ticket, baseUrl)
        val fareText = if (ticket.finalFareInr == 0) "FREE" else "₹${ticket.finalFareInr}"
        val message = "PiezoSolar Bus Shared Pass (${ticket.id})\n" +
            "${ticket.fromStop} → ${ticket.toStop} • ${ticket.passengers} seat(s) • $fareText\n" +
            "View ticket: $link"

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "PiezoSolar Bus Ticket ${ticket.id}")
            putExtra(Intent.EXTRA_TEXT, message)
        }
        val chooser = Intent.createChooser(sendIntent, "Share Ticket Link")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun copyTicketLink(context: Context, ticket: BusTicket, baseUrl: String = WEB_TICKET_BASE_URL): String {
        val link = buildWebTicketUrl(ticket, baseUrl)
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cb?.setPrimaryClip(ClipData.newPlainText("PiezoSolar Bus Ticket Link", link))
        return link
    }

    private fun cleanupOldCachedFiles(dir: File) {
        val now = System.currentTimeMillis()
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        files.forEachIndexed { index, file ->
            if (index >= MAX_CACHED_IMAGES || (now - file.lastModified()) > CACHE_MAX_AGE_MS) {
                runCatching { file.delete() }
            }
        }
    }

    private fun encodeQrBitmap(payload: String, sizePx: Int, darkColor: Int): Bitmap? {
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) darkColor else Color.WHITE
                }
            }
            Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
        } catch (_: Exception) {
            null
        }
    }
}
