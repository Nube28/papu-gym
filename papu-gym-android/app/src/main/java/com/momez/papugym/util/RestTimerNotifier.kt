package com.momez.papugym.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.momez.papugym.R

class RestTimerNotifier(private val context: Context) {

    init {
        ensureChannel()
    }

    fun notifyRestFinished(exerciseName: String) {
        vibrateDoublePulse()
        showNotification(exerciseName)
    }

    private fun vibrateDoublePulse() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 350, 200, 450), -1)
            vibrator?.vibrate(effect)
        } catch (_: Exception) {
            // Ignorar si el dispositivo no soporta vibración
        }
    }

    private fun showNotification(exerciseName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        try {
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Descanso terminado")
                .setContentText("¡Siguiente serie de $exerciseName!")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: Exception) {
            // Ignorar si notificaciones están bloqueadas
        }
    }

    private fun ensureChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Temporizador de descanso",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Avisos al finalizar el descanso entre series"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "papu_gym_rest_timer"
        private const val NOTIFICATION_ID = 1001
    }
}
