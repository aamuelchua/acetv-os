package com.acetv.os.data

import com.acetv.os.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class AppleSyncBundle(
    val events: List<CalendarEvent>,
    val reminders: List<ReminderItem>,
    val contacts: List<ContactItem>,
    val statusMessage: String
)

/**
 * Integrates with Apple iCloud via open Apple-supported standards:
 * - Public/Shared iCloud Calendar WebCal (.ics)
 * - iCloud CalDAV (caldav.icloud.com) for Apple Calendar (VEVENT) & Apple Reminders (VTODO)
 * - iCloud CardDAV (contacts.icloud.com) for Apple Contacts (VCARD + Birthdays)
 */
class AppleCloudService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val xmlMedia = "application/xml; charset=utf-8".toMediaType()

    suspend fun sync(
        config: AppleCloudConfig,
        extraFeeds: List<CalendarFeedConfig> = emptyList()
    ): AppleSyncBundle = withContext(Dispatchers.IO) {
        val events = mutableListOf<CalendarEvent>()
        val reminders = mutableListOf<ReminderItem>()
        val contacts = mutableListOf<ContactItem>()
        val notes = mutableListOf<String>()

        // 1) Apple WebCal (.ics) feed — works with zero credentials
        if (config.webcalUrl.isNotBlank()) {
            val httpUrl = config.webcalUrl
                .trim()
                .replaceFirst("webcal://", "https://", ignoreCase = true)
            runCatching {
                val req = Request.Builder().url(httpUrl).get().build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val ics = resp.body?.string().orEmpty()
                        val parsed = parseIcsEvents(ics, source = "webcal", calendarLabel = "iCloud WebCal")
                        events += parsed
                        notes += "WebCal: ${parsed.size} events"
                    } else {
                        notes += "WebCal HTTP ${resp.code}"
                    }
                }
            }.onFailure { notes += "WebCal error: ${it.message}" }
        }

        // 1b) Additional per-profile calendar feeds (Google Calendar, Outlook, Family .ics, etc.)
        for (feed in extraFeeds.filter { it.enabled && it.url.isNotBlank() }) {
            val httpUrl = feed.url
                .trim()
                .replaceFirst("webcal://", "https://", ignoreCase = true)
            val label = feed.name.ifBlank {
                when (feed.provider.lowercase()) {
                    "google" -> "Google Calendar"
                    "outlook" -> "Outlook Calendar"
                    "apple" -> "Apple Calendar"
                    else -> "Calendar Feed"
                }
            }
            val src = feed.provider.ifBlank { "ics" }.lowercase()
            runCatching {
                val req = Request.Builder().url(httpUrl).get().build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val ics = resp.body?.string().orEmpty()
                        val parsed = parseIcsEvents(ics, source = src, calendarLabel = label)
                        events += parsed
                        notes += "$label: ${parsed.size}"
                    } else {
                        notes += "$label HTTP ${resp.code}"
                    }
                }
            }.onFailure { notes += "$label error: ${it.message}" }
        }

        // 2) Authenticated iCloud CalDAV + CardDAV
        val hasCreds = config.appleId.isNotBlank() && config.appSpecificPassword.isNotBlank()
        if (hasCreds) {
            val auth = Credentials.basic(config.appleId.trim(), config.appSpecificPassword.trim())

            if (config.syncCalendar || config.syncReminders) {
                runCatching {
                    val calHome = discoverHomeSet("https://caldav.icloud.com/", auth, "calendar-home-set")
                    if (calHome != null) {
                        val collections = listCollections(calHome, auth)
                        for (colUrl in collections.take(6)) {
                            val icsBlobs = fetchCalDavItems(colUrl, auth)
                            for (blob in icsBlobs) {
                                if (config.syncCalendar) events += parseIcsEvents(blob, source = "icloud")
                                if (config.syncReminders) reminders += parseIcsReminders(blob)
                            }
                        }
                        notes += "iCloud CalDAV: ${events.size} events, ${reminders.size} reminders"
                    } else {
                        notes += "CalDAV: check Apple ID / App-Specific Password"
                    }
                }.onFailure { notes += "CalDAV: ${it.message}" }
            }

            if (config.syncContacts) {
                runCatching {
                    val cardHome = discoverHomeSet("https://contacts.icloud.com/", auth, "addressbook-home-set")
                    if (cardHome != null) {
                        val books = listCollections(cardHome, auth)
                        for (bookUrl in books.take(3)) {
                            val vcards = fetchCardDavItems(bookUrl, auth)
                            contacts += vcards.mapNotNull { parseVCard(it) }
                        }
                        notes += "Contacts: ${contacts.size}"
                    }
                }.onFailure { notes += "CardDAV: ${it.message}" }
            }
        }

        val summary = if (notes.isEmpty()) {
            "Add a WebCal URL or iCloud App-Specific Password to sync"
        } else {
            notes.joinToString(" · ")
        }

        AppleSyncBundle(
            events = events.distinctBy { it.title + it.startTime }.take(25),
            reminders = reminders.distinctBy { it.title }.take(25),
            contacts = contacts.distinctBy { it.fullName }.take(40),
            statusMessage = summary
        )
    }

    private fun discoverHomeSet(baseUrl: String, auth: String, tag: String): String? {
        val principalBody = """
            <d:propfind xmlns:d="DAV:">
              <d:prop><d:current-user-principal/></d:prop>
            </d:propfind>
        """.trimIndent()
        val principalXml = propfind(baseUrl, auth, "0", principalBody) ?: return null
        val principalHref = extractHrefAfter(principalXml, "current-user-principal") ?: return null
        val principalUrl = resolveUrl(baseUrl, principalHref)

        val homeBody = """
            <d:propfind xmlns:d="DAV:" xmlns:c="urn:ietf:params:xml:ns:caldav" xmlns:a="urn:ietf:params:xml:ns:carddav">
              <d:prop>
                <c:calendar-home-set/>
                <a:addressbook-home-set/>
              </d:prop>
            </d:propfind>
        """.trimIndent()
        val homeXml = propfind(principalUrl, auth, "0", homeBody) ?: return null
        val homeHref = extractHrefAfter(homeXml, tag) ?: return null
        return resolveUrl(principalUrl, homeHref)
    }

    private fun listCollections(homeUrl: String, auth: String): List<String> {
        val body = """
            <d:propfind xmlns:d="DAV:">
              <d:prop><d:resourcetype/><d:displayname/></d:prop>
            </d:propfind>
        """.trimIndent()
        val xml = propfind(homeUrl, auth, "1", body) ?: return emptyList()
        val regex = Regex("<[^>]*href[^>]*>([^<]+)</[^>]*href>", RegexOption.IGNORE_CASE)
        return regex.findAll(xml)
            .map { resolveUrl(homeUrl, it.groupValues[1].trim()) }
            .filter { it.trimEnd('/') != homeUrl.trimEnd('/') && it.endsWith("/") }
            .distinct()
            .toList()
    }

    private fun fetchCalDavItems(collectionUrl: String, auth: String): List<String> {
        val reportBody = """
            <c:calendar-query xmlns:d="DAV:" xmlns:c="urn:ietf:params:xml:ns:caldav">
              <d:prop><d:getetag/><c:calendar-data/></d:prop>
              <c:filter><c:comp-filter name="VCALENDAR"/></c:filter>
            </c:calendar-query>
        """.trimIndent()
        val req = Request.Builder()
            .url(collectionUrl)
            .header("Authorization", auth)
            .header("Depth", "1")
            .method("REPORT", reportBody.toRequestBody(xmlMedia))
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val xml = resp.body?.string().orEmpty()
            Regex("<[^>]*calendar-data[^>]*>([\\s\\S]*?)</[^>]*calendar-data>", RegexOption.IGNORE_CASE)
                .findAll(xml)
                .map { unescapeXml(it.groupValues[1]) }
                .toList()
        }
    }

    private fun fetchCardDavItems(bookUrl: String, auth: String): List<String> {
        val reportBody = """
            <a:addressbook-query xmlns:d="DAV:" xmlns:a="urn:ietf:params:xml:ns:carddav">
              <d:prop><d:getetag/><a:address-data/></d:prop>
            </a:addressbook-query>
        """.trimIndent()
        val req = Request.Builder()
            .url(bookUrl)
            .header("Authorization", auth)
            .header("Depth", "1")
            .method("REPORT", reportBody.toRequestBody(xmlMedia))
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val xml = resp.body?.string().orEmpty()
            Regex("<[^>]*address-data[^>]*>([\\s\\S]*?)</[^>]*address-data>", RegexOption.IGNORE_CASE)
                .findAll(xml)
                .map { unescapeXml(it.groupValues[1]) }
                .toList()
        }
    }

    private fun propfind(url: String, auth: String, depth: String, body: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", auth)
            .header("Depth", depth)
            .method("PROPFIND", body.toRequestBody(xmlMedia))
            .build()
        return client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful || resp.code == 207) resp.body?.string() else null
        }
    }

    private fun extractHrefAfter(xml: String, tagName: String): String? {
        val block = Regex("<[^>]*$tagName[^>]*>([\\s\\S]*?)</[^>]*$tagName>", RegexOption.IGNORE_CASE)
            .find(xml)?.groupValues?.get(1) ?: return null
        return Regex("<[^>]*href[^>]*>([^<]+)</[^>]*href>", RegexOption.IGNORE_CASE)
            .find(block)?.groupValues?.get(1)?.trim()
    }

    private fun resolveUrl(base: String, href: String): String {
        if (href.startsWith("http://") || href.startsWith("https://")) return href
        val origin = Regex("^(https?://[^/]+)").find(base)?.groupValues?.get(1) ?: base.trimEnd('/')
        return if (href.startsWith("/")) "$origin$href" else "$origin/$href"
    }

    private fun unescapeXml(s: String): String = s
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#13;", "")

    private fun parseIcsEvents(
        ics: String,
        source: String,
        calendarLabel: String = if (source == "webcal") "iCloud WebCal" else "iCloud Calendar"
    ): List<CalendarEvent> {
        val unfolded = ics.replace("\r\n ", "").replace("\n ", "")
        val blocks = Regex("BEGIN:VEVENT([\\s\\S]*?)END:VEVENT").findAll(unfolded)
        val nowMs = System.currentTimeMillis()
        val startOfTodayMs = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val parsed = blocks.mapIndexedNotNull { idx, match ->
            val body = match.groupValues[1]
            val summary = icsField(body, "SUMMARY") ?: return@mapIndexedNotNull null
            val dtStart = icsField(body, "DTSTART").orEmpty()
            val dtEnd = icsField(body, "DTEND").orEmpty()
            val location = icsField(body, "LOCATION").orEmpty()
            val uid = icsField(body, "UID") ?: "$source-$idx"
            val isAllDay = dtStart.trim().length == 8

            val startMs = parseIcsEpochMillis(dtStart) ?: return@mapIndexedNotNull null
            val endMs = parseIcsEpochMillis(dtEnd) ?: (startMs + if (isAllDay) 86_400_000L else 3_600_000L)

            // Keep only upcoming or currently happening events (drop everything in the past)
            val isUpcoming = if (isAllDay) endMs >= startOfTodayMs else endMs >= nowMs
            if (!isUpcoming) return@mapIndexedNotNull null

            startMs to CalendarEvent(
                id = uid,
                title = summary,
                startTime = formatFriendlyDate(startMs, isAllDay),
                endTime = formatFriendlyDate(endMs, isAllDay),
                location = location,
                isAllDay = isAllDay,
                calendarName = calendarLabel,
                source = source
            )
        }.toList()

        // Sort soonest upcoming event first
        return parsed.sortedBy { it.first }.map { it.second }
    }

    private fun parseIcsEpochMillis(raw: String): Long? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        return runCatching {
            when {
                s.endsWith("Z") && s.length >= 16 -> {
                    val fmt = java.text.SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", java.util.Locale.US)
                    fmt.timeZone = java.util.TimeZone.getTimeZone("UTC")
                    fmt.parse(s.take(16))?.time
                }
                s.contains("T") && s.length >= 15 -> {
                    val fmt = java.text.SimpleDateFormat("yyyyMMdd'T'HHmmss", java.util.Locale.US)
                    fmt.parse(s.take(15))?.time
                }
                s.length == 8 -> {
                    val fmt = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
                    fmt.parse(s)?.time
                }
                else -> null
            }
        }.getOrNull()
    }

    private fun formatFriendlyDate(epochMs: Long, isAllDay: Boolean): String {
        val target = java.util.Calendar.getInstance().apply { timeInMillis = epochMs }
        val today = java.util.Calendar.getInstance()
        val tomorrow = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, 1) }

        val sameDay: (java.util.Calendar, java.util.Calendar) -> Boolean = { a, b ->
            a.get(java.util.Calendar.YEAR) == b.get(java.util.Calendar.YEAR) &&
                a.get(java.util.Calendar.DAY_OF_YEAR) == b.get(java.util.Calendar.DAY_OF_YEAR)
        }

        val dayLabel = when {
            sameDay(target, today) -> "Today"
            sameDay(target, tomorrow) -> "Tomorrow"
            else -> java.text.SimpleDateFormat("EEE d MMM", java.util.Locale.getDefault()).format(target.time)
        }

        if (isAllDay) return dayLabel
        val timePart = java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault())
            .format(target.time)
            .lowercase()
        return "$dayLabel · $timePart"
    }

    private fun parseIcsReminders(ics: String): List<ReminderItem> {
        val unfolded = ics.replace("\r\n ", "").replace("\n ", "")
        val blocks = Regex("BEGIN:VTODO([\\s\\S]*?)END:VTODO").findAll(unfolded)
        return blocks.mapIndexedNotNull { idx, match ->
            val body = match.groupValues[1]
            val summary = icsField(body, "SUMMARY") ?: return@mapIndexedNotNull null
            val status = icsField(body, "STATUS").orEmpty()
            val due = icsField(body, "DUE").orEmpty()
            val uid = icsField(body, "UID") ?: "vtodo-$idx"
            ReminderItem(
                id = uid,
                title = summary,
                dueDate = formatIcsDate(due).ifBlank { "Reminders" },
                completed = status.equals("COMPLETED", ignoreCase = true),
                listName = "iCloud Reminders",
                source = "icloud"
            )
        }.toList()
    }

    private fun parseVCard(vcard: String): ContactItem? {
        val unfolded = vcard.replace("\r\n ", "").replace("\n ", "")
        val fn = icsField(unfolded, "FN") ?: return null
        val nick = icsField(unfolded, "NICKNAME").orEmpty()
        val email = icsField(unfolded, "EMAIL").orEmpty()
        val tel = icsField(unfolded, "TEL").orEmpty()
        val bday = icsField(unfolded, "BDAY").orEmpty()
        val uid = icsField(unfolded, "UID") ?: "card-${fn.hashCode()}"
        return ContactItem(
            id = uid,
            fullName = fn,
            nickname = nick,
            email = email,
            phone = tel,
            birthday = bday,
            source = "icloud"
        )
    }

    private fun icsField(block: String, key: String): String? {
        val regex = Regex("(?m)^$key(?:;[^:]*)?:(.+)$")
        return regex.find(block)?.groupValues?.get(1)?.trim()
    }

    private fun formatIcsDate(raw: String): String {
        val clean = raw.trim().removeSuffix("Z")
        return when {
            clean.length >= 13 && clean.contains("T") -> {
                val month = clean.substring(4, 6)
                val day = clean.substring(6, 8)
                val hour = clean.substring(9, 11)
                val min = clean.substring(11, 13)
                "$month/$day $hour:$min"
            }
            clean.length == 8 -> "${clean.substring(4, 6)}/${clean.substring(6, 8)}"
            else -> clean
        }
    }
}
