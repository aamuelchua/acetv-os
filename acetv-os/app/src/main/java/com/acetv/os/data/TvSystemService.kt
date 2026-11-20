package com.acetv.os.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.Uri
import android.os.Build
import com.acetv.os.model.InstalledApp
import com.acetv.os.model.TvInputItem
import com.acetv.os.model.WatchNextItem
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface

class TvSystemService(private val context: Context) {

    fun getInstalledApps(): List<InstalledApp> {
        val pm = context.packageManager
        val seen = linkedMapOf<String, InstalledApp>()

        // 1) Leanback TV apps first
        val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        pm.queryIntentActivities(leanbackIntent, 0).forEach { ri ->
            val pkg = ri.activityInfo.packageName
            if (pkg != context.packageName && !seen.containsKey(pkg)) {
                seen[pkg] = InstalledApp(
                    packageName = pkg,
                    label = ri.loadLabel(pm)?.toString() ?: pkg,
                    isTvApp = true,
                    iconUrl = "/media/icons/$pkg.png"
                )
            }
        }

        // 2) Standard launcher apps (sideloaded apps)
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(mainIntent, 0).forEach { ri ->
            val pkg = ri.activityInfo.packageName
            if (pkg != context.packageName && !seen.containsKey(pkg)) {
                seen[pkg] = InstalledApp(
                    packageName = pkg,
                    label = ri.loadLabel(pm)?.toString() ?: pkg,
                    isTvApp = false,
                    iconUrl = "/media/icons/$pkg.png"
                )
            }
        }

        return seen.values.sortedBy { it.label.lowercase() }
    }

    data class AppArtwork(
        val bitmap: Bitmap,
        val isRectangularBanner: Boolean
    )

    fun loadAppArtwork(packageName: String): AppArtwork? = runCatching {
        val pm = context.packageManager

        // 1) Try Leanback activity banner or application banner first (true 16:9 TV artwork)
        val bannerDrawable = runCatching {
            val leanbackIntent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                .setPackage(packageName)
            val ri = pm.queryIntentActivities(leanbackIntent, 0).firstOrNull()
            ri?.activityInfo?.loadBanner(pm) ?: pm.getApplicationBanner(packageName)
        }.getOrNull()

        if (bannerDrawable != null) {
            val iw = bannerDrawable.intrinsicWidth
            val ih = bannerDrawable.intrinsicHeight
            val isRect = iw > 0 && ih > 0 && iw.toFloat() / ih.toFloat() >= 1.25f
            if (isRect) {
                val targetW = 480
                val targetH = (targetW * ih / iw).coerceIn(180, 360)
                return@runCatching AppArtwork(
                    bitmap = drawableToBitmapRect(bannerDrawable, targetW, targetH),
                    isRectangularBanner = true
                )
            }
        }

        // 2) Fallback to standard app icon (check if it's still rectangular)
        val iconDrawable = pm.getApplicationIcon(packageName)
        val iw = iconDrawable.intrinsicWidth
        val ih = iconDrawable.intrinsicHeight
        val isRect = iw > 0 && ih > 0 && iw.toFloat() / ih.toFloat() >= 1.25f
        if (isRect) {
            val targetW = 480
            val targetH = (targetW * ih / iw).coerceIn(180, 360)
            AppArtwork(
                bitmap = drawableToBitmapRect(iconDrawable, targetW, targetH),
                isRectangularBanner = true
            )
        } else {
            AppArtwork(
                bitmap = drawableToBitmap(iconDrawable, 192),
                isRectangularBanner = false
            )
        }
    }.getOrNull()

    fun loadAppDrawable(packageName: String): Drawable? = runCatching {
        val pm = context.packageManager
        pm.getApplicationBanner(packageName) ?: pm.getApplicationIcon(packageName)
    }.getOrNull()

    private fun drawableToBitmapRect(drawable: Drawable, width: Int, height: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, width, height, true)
        }
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bmp
    }

    fun getAppIconPng(packageName: String): ByteArray? = runCatching {
        val drawable = context.packageManager.getApplicationIcon(packageName)
        val bmp = drawableToBitmap(drawable, 128)
        ByteArrayOutputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 92, out)
            out.toByteArray()
        }
    }.getOrNull()

    private fun drawableToBitmap(drawable: Drawable, size: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, size, size, true)
        }
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bmp
    }

    fun launchApp(packageName: String): Boolean = runCatching {
        val pm = context.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(packageName)
            ?: pm.getLaunchIntentForPackage(packageName)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun getTvInputs(customLabels: Map<String, String>): List<TvInputItem> {
        val manager = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
        val rawInputs = runCatching { manager?.tvInputList.orEmpty() }.getOrDefault(emptyList())

        val mapped = rawInputs
            .filter { it.isPassthroughInput || it.type == TvInputInfo.TYPE_HDMI || it.type == TvInputInfo.TYPE_TUNER }
            .map { info ->
                val defaultLabel = info.loadLabel(context)?.toString()?.takeIf { it.isNotBlank() }
                    ?: when (info.type) {
                        TvInputInfo.TYPE_HDMI -> "HDMI"
                        TvInputInfo.TYPE_TUNER -> "Live TV"
                        TvInputInfo.TYPE_COMPOSITE -> "Composite"
                        else -> info.id
                    }
                val typeStr = when (info.type) {
                    TvInputInfo.TYPE_HDMI -> "HDMI"
                    TvInputInfo.TYPE_TUNER -> "TUNER"
                    TvInputInfo.TYPE_COMPOSITE -> "AV"
                    else -> "INPUT"
                }
                val state = runCatching { manager?.getInputState(info.id) }.getOrNull()
                TvInputItem(
                    id = info.id,
                    label = defaultLabel,
                    customLabel = customLabels[info.id].orEmpty(),
                    type = typeStr,
                    connected = state == TvInputManager.INPUT_STATE_CONNECTED
                )
            }

        if (mapped.isNotEmpty()) return mapped

        // Helpful fallback placeholders on non-TV emulators
        return listOf(
            TvInputItem("hdmi1", "HDMI 1", customLabels["hdmi1"].orEmpty(), "HDMI", true),
            TvInputItem("hdmi2", "HDMI 2", customLabels["hdmi2"].orEmpty(), "HDMI", true),
            TvInputItem("hdmi3", "HDMI 3 (eARC)", customLabels["hdmi3"].orEmpty(), "HDMI", true),
            TvInputItem("hdmi4", "HDMI 4", customLabels["hdmi4"].orEmpty(), "HDMI", false)
        )
    }

    fun switchToInput(inputId: String): Boolean = runCatching {
        val uri = TvContract.buildChannelUriForPassthroughInput(inputId)
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openSystemSettings() {
        runCatching {
            val intent = Intent(android.provider.Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /**
     * Puts the TV into Sleep / Standby (or opens Sony's system power/about settings if
     * hardware sleep requires system-app privilege on this firmware).
     */
    fun sleepTv(): Boolean {
        val slept = runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
            val method = pm?.javaClass?.getMethod("goToSleep", Long::class.javaPrimitiveType)
            method?.invoke(pm, android.os.SystemClock.uptimeMillis())
            true
        }.getOrDefault(false)
        if (slept) return true

        // Fallback: send system power/sleep broadcast or open Device Preferences
        return runCatching {
            val intent = Intent("android.intent.action.ACTION_REQUEST_SHUTDOWN").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun restartTv(): Boolean {
        val rebooted = runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
            pm?.reboot(null)
            true
        }.getOrDefault(false)
        if (rebooted) return true

        // Fallback: open Android TV Device Info / Restart settings directly
        return runCatching {
            val intent = Intent(android.provider.Settings.ACTION_DEVICE_INFO_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Queries Android TV's native Watch Next (Continue Watching) channel provider
     * for apps like YouTube, Netflix, Prime Video, Apple TV+, Disney+, etc.,
     * prioritizing items from the active user profile's apps.
     */
    fun getWatchNextPrograms(preferredPackages: Set<String>): List<WatchNextItem> {
        val results = mutableListOf<WatchNextItem>()
        val pm = context.packageManager
        val uri = Uri.parse("content://android.media.tv/watch_next_program")
        val projection = arrayOf(
            "_id",
            "package_name",
            "title",
            "poster_art_uri",
            "intent_uri",
            "last_playback_position_millis",
            "duration_millis"
        )

        runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex("_id")
                val pkgIdx = cursor.getColumnIndex("package_name")
                val titleIdx = cursor.getColumnIndex("title")
                val posterIdx = cursor.getColumnIndex("poster_art_uri")
                val intentIdx = cursor.getColumnIndex("intent_uri")
                val posIdx = cursor.getColumnIndex("last_playback_position_millis")
                val durIdx = cursor.getColumnIndex("duration_millis")

                while (cursor.moveToNext()) {
                    val title = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty() else ""
                    val pkg = if (pkgIdx >= 0) cursor.getString(pkgIdx).orEmpty() else ""
                    if (title.isBlank() || pkg.isBlank()) continue

                    val pos = if (posIdx >= 0) cursor.getLong(posIdx) else 0L
                    val dur = if (durIdx >= 0) cursor.getLong(durIdx) else 0L
                    val progress = if (dur > 0L && pos > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0.02f, 0.98f) else 0f

                    val appLabel = runCatching {
                        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    }.getOrDefault(pkg.substringAfterLast('.'))

                    results += WatchNextItem(
                        id = if (idIdx >= 0) cursor.getLong(idIdx).toString() else "${pkg}_$title",
                        title = title,
                        appName = appLabel,
                        packageName = pkg,
                        posterUrl = if (posterIdx >= 0) cursor.getString(posterIdx).orEmpty() else "",
                        intentUri = if (intentIdx >= 0) cursor.getString(intentIdx).orEmpty() else "",
                        progressFraction = progress
                    )
                }
            }
        }

        // Fit the active profile: prioritize shows from this profile's pinned/favourite apps
        return if (preferredPackages.isNotEmpty()) {
            val matching = results.filter { preferredPackages.contains(it.packageName) }
            (matching.ifEmpty { results }).take(3)
        } else {
            results.take(3)
        }
    }

    fun launchWatchNext(item: WatchNextItem): Boolean {
        if (item.intentUri.isNotBlank()) {
            val ok = runCatching {
                val intent = Intent.parseUri(item.intentUri, Intent.URI_INTENT_SCHEME).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return launchApp(item.packageName)
    }

    fun getLocalIpAddress(): String {
        val candidates = mutableListOf<String>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            for (ni in interfaces) {
                if (!ni.isUp || ni.isLoopback) continue
                for (addr in ni.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (!ip.startsWith("169.254.")) candidates += ip
                    }
                }
            }
        }
        // Prefer real home LAN addresses over emulator NAT (10.0.2.x)
        return candidates.firstOrNull { it.startsWith("192.168.") }
            ?: candidates.firstOrNull { it.startsWith("10.") && !it.startsWith("10.0.2.") }
            ?: candidates.firstOrNull { it.startsWith("172.") }
            ?: candidates.firstOrNull()
            ?: "127.0.0.1"
    }

    fun getDeviceModel(): String = "${Build.MANUFACTURER.uppercase()} ${Build.MODEL}"
}
