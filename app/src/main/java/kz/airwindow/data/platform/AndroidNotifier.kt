package kz.airwindow.data.platform

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kz.airwindow.R
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.VentWindow
import kz.airwindow.domain.repository.Notifier
import kz.airwindow.presentation.MainActivity
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) : Notifier {

    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    fun ensureChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notif_channel_desc)
        }
        manager.createNotificationChannel(channel)
    }

    override fun showWindowAlert(
        place: Place,
        window: VentWindow,
        isNow: Boolean,
        metric: Metric,
    ) {
        val unit = if (metric == Metric.PM25) {
            context.getString(R.string.unit_pm25)
        } else {
            context.getString(R.string.unit_aqi)
        }
        val maxFormatted = if (metric == Metric.PM25) {
            String.format(Locale.getDefault(), "%.0f", window.maxValue)
        } else {
            window.maxValue.toInt().toString()
        }
        val title = if (isNow) {
            context.getString(R.string.notif_window_title_now)
        } else {
            context.getString(R.string.notif_window_title, window.start.format(timeFormatter))
        }
        val body = context.getString(
            R.string.notif_window_body,
            place.name,
            window.endExclusive.format(timeFormatter),
            maxFormatted,
            unit,
        )
        showRawAlert(title = title, body = body, placeId = place.id)
    }

    override fun showAiringDone(placeName: String, placeId: String?) {
        val label = placeName.ifBlank { context.getString(R.string.app_name) }
        showRawAlert(
            title = context.getString(R.string.airing_done_title),
            body = context.getString(R.string.airing_done_body, label),
            placeId = placeId,
        )
    }

    override fun showRawAlert(title: String, body: String, placeId: String?) {
        if (!hasPermission()) return
        ensureChannel()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (placeId != null) putExtra(EXTRA_PLACE_ID, placeId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            placeId?.hashCode() ?: 0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        try {
            NotificationManagerCompat.from(context).notify(placeId?.hashCode() ?: 1001, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    private fun hasPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    companion object {
        const val CHANNEL_ID = "air_windows"
        const val EXTRA_PLACE_ID = "extra_place_id"
    }
}
