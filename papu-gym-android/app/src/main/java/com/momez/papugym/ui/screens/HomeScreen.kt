package com.momez.papugym.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.momez.papugym.ui.theme.PapuAmber
import com.momez.papugym.ui.theme.PapuAmberDark
import com.momez.papugym.ui.theme.PapuBg
import com.momez.papugym.ui.theme.PapuBlue
import com.momez.papugym.ui.theme.PapuCard
import com.momez.papugym.ui.theme.PapuCardElevated
import com.momez.papugym.ui.theme.PapuGreen
import com.momez.papugym.ui.theme.PapuGreenDark
import com.momez.papugym.ui.theme.PapuOutline
import com.momez.papugym.ui.theme.PapuTextPrimary
import com.momez.papugym.ui.theme.PapuTextSecondary
import com.momez.papugym.ui.viewmodel.DayCardItem
import com.momez.papugym.ui.viewmodel.HomeUiState
import com.momez.papugym.ui.viewmodel.ServerWakeupState
import com.momez.papugym.ui.viewmodel.WeekDayCell
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onRefresh: () -> Unit,
    onRetryWakeup: () -> Unit,
    onDayClick: (Long) -> Unit,
    onResumeActiveSession: (sessionLocalId: String, dayId: Long) -> Unit,
    onSaveServerConfig: (baseUrl: String, apiKey: String) -> Unit
) {
    var showServerDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = PapuBg,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.FitnessCenter,
                            contentDescription = null,
                            tint = PapuGreen,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Papu Gym",
                            fontWeight = FontWeight.Bold,
                            color = PapuTextPrimary
                        )
                    }
                },
                actions = {
                    if (state.pendingSyncCount > 0) {
                        Surface(
                            color = PapuAmberDark,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Text(
                                text = "${state.pendingSyncCount} pend.",
                                color = PapuAmber,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    IconButton(onClick = onRefresh, enabled = !state.isRefreshing) {
                        if (state.isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = PapuGreen
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Sincronizar",
                                tint = PapuTextPrimary
                            )
                        }
                    }
                    IconButton(onClick = { showServerDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Configurar servidor",
                            tint = PapuTextSecondary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PapuBg)
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing && !state.wakeup.active,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Calendario semanal
                item {
                    WeeklyCalendarStrip(cells = state.weekCells)
                }

                // Tarjeta de despertar de servidor Render (cold start con contador aproximado + Reintentar)
                if (state.wakeup.active) {
                    item {
                        ServerWakeupCard(
                            wakeup = state.wakeup,
                            isRefreshing = state.isRefreshing,
                            onRetry = onRetryWakeup
                        )
                    }
                } else if (state.statusBanner != null) {
                    item {
                        Surface(
                            color = if (state.isOffline) PapuAmberDark else PapuCard,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = PapuAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = state.statusBanner,
                                    color = PapuAmber,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Banner sesión activa (iniciada en el reloj o en Android)
                val active = state.activeSession
                if (active != null && active.routineDayId != null) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = PapuGreenDark),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, PapuGreen.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "SESIÓN EN CURSO",
                                        color = PapuGreen,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = active.routineDayName ?: "Entrenamiento activo",
                                        color = PapuTextPrimary,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Button(
                                    onClick = {
                                        onResumeActiveSession(active.localId, active.routineDayId)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PapuGreen,
                                        contentColor = Color.Black
                                    ),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Continuar", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Encabezado del plan activo (sin número de semana)
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = state.planName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = PapuTextPrimary
                    )
                }

                if (state.days.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = PapuCard),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (state.wakeup.active) {
                                        "Cargando tu rutina..."
                                    } else {
                                        "Aún no hay rutina sincronizada"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PapuTextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (state.wakeup.active) {
                                        "En cuanto despierte el servidor se descargará El papu plan automáticamente."
                                    } else {
                                        "Verifica la URL y tu X-API-Key en el icono de engrane y toca Sincronizar."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PapuTextSecondary
                                )
                                if (!state.wakeup.active) {
                                    Spacer(Modifier.height(14.dp))
                                    Button(
                                        onClick = { showServerDialog = true },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = PapuGreen,
                                            contentColor = Color.Black
                                        )
                                    ) {
                                        Text("Configurar servidor", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(state.days, key = { it.day.id }) { item ->
                        RoutineDayCard(
                            item = item,
                            isActive = state.activeSession?.routineDayId == item.day.id,
                            onClick = { onDayClick(item.day.id) }
                        )
                    }
                }
            }
        }
    }

    if (showServerDialog) {
        ServerConfigDialog(
            initialUrl = state.currentBaseUrl,
            initialApiKey = state.currentApiKey,
            onDismiss = { showServerDialog = false },
            onSave = { url, key ->
                showServerDialog = false
                onSaveServerConfig(url, key)
            }
        )
    }
}

@Composable
private fun ServerWakeupCard(
    wakeup: ServerWakeupState,
    isRefreshing: Boolean,
    onRetry: () -> Unit
) {
    val elapsedProgress = if (wakeup.totalSeconds > 0) {
        1f - (wakeup.remainingSeconds.toFloat() / wakeup.totalSeconds.toFloat())
    } else 1f

    val accent = if (wakeup.readyToRetry) PapuGreen else PapuBlue
    val borderColor = accent.copy(alpha = 0.55f)

    Card(
        colors = CardDefaults.cardColors(containerColor = PapuCardElevated),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudSync,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (wakeup.readyToRetry) {
                                "El servidor ya debería estar listo"
                            } else {
                                "Despertando servidor..."
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = PapuTextPrimary
                        )
                        Text(
                            text = if (wakeup.readyToRetry) {
                                "Toca Reintentar para sincronizar ahora."
                            } else {
                                "Render arrancando tras reposo · auto-reintento activo"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = PapuTextSecondary
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatCountdown(wakeup.remainingSeconds),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
            }

            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { elapsedProgress.coerceIn(0f, 1f) },
                color = accent,
                trackColor = PapuCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (wakeup.readyToRetry) {
                    Button(
                        onClick = onRetry,
                        enabled = !isRefreshing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PapuGreen,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reintentar ahora", fontWeight = FontWeight.Bold)
                    }
                } else {
                    OutlinedButton(
                        onClick = onRetry,
                        enabled = !isRefreshing,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Reintentar ahora", color = PapuTextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private fun formatCountdown(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val min = safe / 60
    val sec = safe % 60
    return String.format(Locale.US, "%02d:%02d", min, sec)
}

@Composable
private fun WeeklyCalendarStrip(cells: List<WeekDayCell>) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PapuCard),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            cells.forEach { cell ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(42.dp)
                ) {
                    Text(
                        text = cell.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (cell.isToday) PapuGreen else PapuTextSecondary,
                        fontWeight = if (cell.isToday) FontWeight.Bold else FontWeight.Normal
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (cell.isToday) PapuGreen else Color.Transparent)
                            .border(
                                width = if (cell.trained && !cell.isToday) 1.5.dp else 0.dp,
                                color = if (cell.trained && !cell.isToday) PapuGreen else Color.Transparent,
                                shape = CircleShape
                            )
                    ) {
                        Text(
                            text = cell.dayOfMonth.toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (cell.isToday || cell.trained) FontWeight.Bold else FontWeight.Medium,
                            color = if (cell.isToday) Color.Black else PapuTextPrimary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (cell.trained) PapuGreen else Color.Transparent)
                    )
                }
            }
        }
    }
}

@Composable
private fun RoutineDayCard(
    item: DayCardItem,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PapuCard),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isActive) 1.dp else 0.5.dp,
                color = if (isActive) PapuGreen else PapuOutline,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.day.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = PapuTextPrimary
                    )
                    if (isActive) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = PapuGreenDark,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "EN CURSO",
                                color = PapuGreen,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${item.exerciseCount} ejercicios · ${item.musclePreview}",
                    style = MaterialTheme.typography.bodySmall,
                    color = PapuTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = PapuTextSecondary
            )
        }
    }
}

@Composable
private fun ServerConfigDialog(
    initialUrl: String,
    initialApiKey: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    var apiKey by remember { mutableStateOf(initialApiKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PapuCardElevated,
        title = { Text("Conexión al backend", color = PapuTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "URL HTTPS de tu API en Render y tu X-API-Key.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PapuTextSecondary
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("API Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("X-API-Key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(url, apiKey) },
                enabled = url.isNotBlank() && apiKey.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = PapuGreen, contentColor = Color.Black)
            ) {
                Text("Guardar y sincronizar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = PapuTextSecondary)
            }
        }
    )
}
