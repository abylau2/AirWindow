package kz.airwindow.presentation.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import kz.airwindow.R
import kz.airwindow.domain.model.AppError
import kz.airwindow.domain.model.AppException
import kz.airwindow.domain.model.Metric
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface UiText {
    data class Dynamic(val value: String) : UiText
    class StringResource(@StringRes val id: Int, vararg val args: Any) : UiText

    @Composable
    fun asString(): String = when (this) {
        is Dynamic -> value
        is StringResource -> stringResource(id, *args)
    }
}

fun Throwable.toUiText(): UiText = when (val err = (this as? AppException)?.error) {
    AppError.NoNetwork -> UiText.StringResource(R.string.err_no_network)
    AppError.WrongCredentials -> UiText.StringResource(R.string.auth_err_wrong_credentials)
    AppError.EmailAlreadyInUse -> UiText.StringResource(R.string.auth_err_email_exists)
    AppError.InvalidEmail -> UiText.StringResource(R.string.auth_err_invalid_email)
    AppError.WeakPassword -> UiText.StringResource(R.string.auth_err_short_password)
    AppError.FirebaseNotConfigured -> UiText.StringResource(R.string.auth_err_firebase_missing)
    AppError.Unknown, null -> UiText.StringResource(R.string.err_unknown)
}

fun AppError.toUiText(): UiText = when (this) {
    AppError.NoNetwork -> UiText.StringResource(R.string.err_no_network)
    AppError.WrongCredentials -> UiText.StringResource(R.string.auth_err_wrong_credentials)
    AppError.EmailAlreadyInUse -> UiText.StringResource(R.string.auth_err_email_exists)
    AppError.InvalidEmail -> UiText.StringResource(R.string.auth_err_invalid_email)
    AppError.WeakPassword -> UiText.StringResource(R.string.auth_err_short_password)
    AppError.FirebaseNotConfigured -> UiText.StringResource(R.string.auth_err_firebase_missing)
    AppError.Unknown -> UiText.StringResource(R.string.err_unknown)
}

object AirFormat {
    private val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
    private val hourFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("HH", Locale.getDefault())
    private val dateFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMMM", Locale("ru"))
    private val almatyZone: ZoneId = ZoneId.of("Asia/Almaty")

    fun time(dateTime: LocalDateTime): String = dateTime.format(timeFmt)

    fun timeFromEpochMs(epochMs: Long): String =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMs), almatyZone).format(timeFmt)

    fun hour(dateTime: LocalDateTime): String = dateTime.format(hourFmt)

    fun shortDate(dateTime: LocalDateTime): String =
        dateTime.format(dateFmt).replaceFirstChar { it.uppercase() }

    fun metricValue(value: Double, metric: Metric): String = when (metric) {
        Metric.PM25 -> if (value % 1.0 == 0.0) value.toInt().toString()
        else String.format(Locale.US, "%.1f", value)
        Metric.US_AQI -> value.toInt().toString()
    }

    fun metricValueInt(value: Double): String = value.toInt().toString()

    @Composable
    fun unitLabel(metric: Metric): String = when (metric) {
        Metric.PM25 -> stringResource(R.string.unit_pm25)
        Metric.US_AQI -> stringResource(R.string.unit_aqi)
    }

    @Composable
    fun metricLabel(metric: Metric): String = when (metric) {
        Metric.PM25 -> stringResource(R.string.metric_pm25)
        Metric.US_AQI -> stringResource(R.string.metric_us_aqi)
    }
}
