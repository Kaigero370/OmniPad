package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.NotificationPriority

data class InstalledShareApp(
    val appName: String,
    val packageName: String,
    val icon: Drawable?
)

object AppLinkAndNotifyHelper {
    private const val CHANNEL_ID = "inkfolio_custom_notifications"

    fun queryShareCapableApps(context: Context): List<InstalledShareApp> {
        val pm = context.packageManager
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                sendIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(sendIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }

        return resolveInfos
            .asSequence()
            .filter { it.activityInfo?.packageName != context.packageName }
            .distinctBy { it.activityInfo.packageName }
            .map { info ->
                val pkg = info.activityInfo.packageName
                val label = info.loadLabel(pm).toString().trim().ifEmpty { pkg }
                val icon = try {
                    info.loadIcon(pm)
                } catch (_: Exception) {
                    null
                }
                InstalledShareApp(
                    appName = label,
                    packageName = pkg,
                    icon = icon
                )
            }
            .sortedBy { it.appName.lowercase() }
            .toList()
    }

    fun loadAppIcon(context: Context, packageName: String): Drawable? {
        if (packageName.isBlank()) return null
        return try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (_: Exception) {
            null
        }
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        if (packageName.isBlank()) return false
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildShareIntent(
        context: Context,
        title: String,
        message: String,
        priority: NotificationPriority,
        targetPackageName: String,
        customScheme: String? = null
    ): Intent {
        val formattedText = buildString {
            append("[${priority.label.uppercase()}] $title\n\n")
            append(message)
        }

        if (!customScheme.isNullOrBlank()) {
            val encodedBody = Uri.encode(formattedText)
            val schemeUri = if (customScheme.endsWith(":") || customScheme.endsWith("/")) {
                Uri.parse("${customScheme}?text=$encodedBody")
            } else {
                Uri.parse("$customScheme://share?text=$encodedBody")
            }
            val schemeIntent = Intent(Intent.ACTION_VIEW, schemeUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (schemeIntent.resolveActivity(context.packageManager) != null) {
                return schemeIntent
            }
        }

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, formattedText)
        }

        if (targetPackageName.isNotBlank() && isPackageInstalled(context, targetPackageName)) {
            sendIntent.setPackage(targetPackageName)
            sendIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (sendIntent.resolveActivity(context.packageManager) != null) {
                return sendIntent
            }
            sendIntent.setPackage(null)
        }

        return Intent.createChooser(sendIntent, "Share notification to app").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun postSystemNotification(
        context: Context,
        title: String,
        message: String,
        priority: NotificationPriority,
        targetAppName: String,
        targetPackageName: String,
        customScheme: String? = null
    ): Boolean {
        if (!hasNotificationPermission(context)) return false

        ensureNotificationChannel(context)

        val shareIntent = buildShareIntent(
            context = context,
            title = title,
            message = message,
            priority = priority,
            targetPackageName = targetPackageName,
            customScheme = customScheme
        )

        val pendingIntent = PendingIntent.getActivity(
            context,
            (System.currentTimeMillis() and 0x7FFFFFFFL).toInt(),
            shareIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val importance = when (priority) {
            NotificationPriority.URGENT -> NotificationCompat.PRIORITY_HIGH
            NotificationPriority.REMINDER -> NotificationCompat.PRIORITY_DEFAULT
            NotificationPriority.UPDATE -> NotificationCompat.PRIORITY_DEFAULT
            NotificationPriority.INFO -> NotificationCompat.PRIORITY_LOW
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("${priority.label}: $title")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$message\n\nTarget app: $targetAppName"))
            .setPriority(importance)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(0, "Share to $targetAppName", pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context)
                .notify((System.currentTimeMillis() and 0x7FFFFFFFL).toInt(), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }
}
