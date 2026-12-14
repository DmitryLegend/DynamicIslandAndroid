package dev.dynamicisland

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) { Setup() }
        }
    }
}

private val Card = Color(0xFF171717)
private val Green = Color(0xFF4CD964)

@Composable
private fun Setup() {
    val context = LocalContext.current

    // The permission screens are separate activities, so re-read the state while this one is open.
    var version by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            version++
        }
    }

    val overlay = remember(version) { Settings.canDrawOverlays(context) }
    val access = remember(version) {
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }
    val notifications = remember(version) {
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val located = remember(version) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    var running by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0B0B0B)).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Dynamic Island", color = Color.White, fontSize = 28.sp)
        Text("Медиаплеер поверх всех окон, в духе острова iPhone.", color = Muted)

        Step("Оверлей поверх окон", overlay, "Разрешить") {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName))
            )
        }
        Step("Доступ к уведомлениям", access, "Разрешить") {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        Step("Уведомления", notifications, "Разрешить") {
            if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        Step("Местоположение (погода)", located, "Разрешить") {
            askLocation.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }

        Button(
            onClick = {
                val intent = Intent(context, IslandService::class.java)
                if (running) context.stopService(intent)
                else ContextCompat.startForegroundService(context, intent)
                running = !running
            },
            enabled = overlay && access,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (running) "Остановить остров" else "Запустить остров")
        }

        Text("После запуска сверните приложение: остров останется сверху.", color = Muted)
    }
}

@Composable
private fun Step(title: String, done: Boolean, action: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (done) "✓" else "•", color = if (done) Green else Muted, fontSize = 18.sp)
        Spacer(Modifier.width(12.dp))
        Text(title, color = Color.White, modifier = Modifier.weight(1f))
        if (!done) Button(onClick = onClick) { Text(action) }
    }
}
