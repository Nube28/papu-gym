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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.sp
import com.momez.papugym.data.local.SessionEntity
import com.momez.papugym.ui.components.ExerciseIcon
import com.momez.papugym.ui.theme.PapuBg
import com.momez.papugym.ui.theme.PapuCard
import com.momez.papugym.ui.theme.PapuCardElevated
import com.momez.papugym.ui.theme.PapuDivider
import com.momez.papugym.ui.theme.PapuOchre
import com.momez.papugym.ui.theme.PapuOchreDark
import com.momez.papugym.ui.theme.PapuSage
import com.momez.papugym.ui.theme.PapuSageLight
import com.momez.papugym.ui.theme.PapuSageMuted
import com.momez.papugym.ui.theme.PapuTextPrimary
import com.momez.papugym.ui.theme.PapuTextSecondary
import com.momez.papugym.ui.theme.PapuTextTertiary
import com.momez.papugym.ui.viewmodel.DayCardItem
import com.momez.papugym.ui.viewmodel.HomeUiState
import com.momez.papugym.ui.viewmodel.RecentSessionItem
import com.momez.papugym.ui.viewmodel.ServerWakeupState
import com.momez.papugym.ui.viewmodel.SessionDetailState
import com.momez.papugym.ui.viewmodel.WeekDayCell
import com.momez.papugym.util.WorkoutMath
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onRefresh: () -> Unit,
    onRetryWakeup: () -> Unit,
    onSelectCalendarDate: (LocalDate) -> Unit,
    onInspectSession: (SessionEntity) -> Unit,
    onDismissSessionInspection: () -> Unit,
    onDayClick: (Long) -> Unit,
    onResumeActiveSession: (sessionLocalId: String, dayId: Long) -> Unit,
    onSaveServerConfig: (baseUrl: String, apiKey: String) -> Unit
) {
    var showServerDialog by remember { mutableStateOf(false) }

    val selectedCell = state.weekCells.find { it.date == state.selectedCalendarDate }

    Scaffold(
        containerColor = PapuBg
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing && !state.wakeup.active,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Tira semanal interactiva: toca cualquier día para ver qué rutina hiciste
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        InteractiveWeeklyCalendar(
                            cells = state.weekCells,
                            selectedDate = state.selectedCalendarDate,
                            onSelectDate = onSelectCalendarDate
                        )
                        if (selectedCell != null) {
                            SelectedDaySummaryBanner(
                                cell = selectedCell,
                                onInspectSession = onInspectSession
                            )
                        }
                    }
                }

                // 2. Wakeup Render u offline
                if (state.wakeup.active) {
                    item {
                        ServerWakeupStrip(
                            wakeup = state.wakeup,
                            isRefreshing = state.isRefreshing,
                            onRetry = onRetryWakeup
                        )
                    }
                } else if (state.statusBanner != null) {
                    item {
                        Surface(
                            color = PapuOchreDark,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = PapuOchre,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = state.statusBanner,
                                    color = PapuOchre,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 3. Banner sobrio de sesión en curso
                val active = state.activeSession
                if (active != null && active.routineDayId != null) {
                    item {
                        Surface(
                            color = PapuSageMuted,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onResumeActiveSession(active.localId, active.routineDayId)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sesión en curso",
                                        color = PapuSageLight,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = active.routineDayName ?: "Entrenamiento",
                                        color = PapuTextPrimary,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Surface(
                                    color = PapuSage,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Continuar",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Plan activo + días con etiqueta "Última vez"
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = state.planName,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PapuTextPrimary
                                )
                                if (state.pendingSyncCount > 0) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        color = PapuOchreDark,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "${state.pendingSyncCount} pend.",
                                            color = PapuOchre,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (state.isRefreshing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .padding(end = 10.dp)
                                            .size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = PapuSageLight
                                    )
                                }
                                IconButton(
                                    onClick = { showServerDialog = true },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreHoriz,
                                        contentDescription = "Servidor",
                                        tint = PapuTextSecondary
                                    )
                                }
                            }
                        }

                        if (state.days.isEmpty()) {
                            Surface(
                                color = PapuCard,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text(
                                        text = if (state.wakeup.active) "Descargando El papu plan..." else "Sin rutina local todavía",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PapuTextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (state.wakeup.active) {
                                            "En cuanto despierte el servidor se cargará automáticamente."
                                        } else {
                                            "Revisa la conexión del servidor o desliza hacia abajo para sincronizar."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PapuTextSecondary
                                    )
                                }
                            }
                        } else {
                            Surface(
                                color = PapuCard,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    state.days.forEachIndexed { index, item ->
                                        CompactRoutineDayRow(
                                            orderNumber = index + 1,
                                            item = item,
                                            isActive = state.activeSession?.routineDayId == item.day.id,
                                            onClick = { onDayClick(item.day.id) }
                                        )
                                        if (index < state.days.lastIndex) {
                                            HorizontalDivider(
                                                color = PapuDivider,
                                                thickness = 0.7.dp,
                                                modifier = Modifier.padding(start = 52.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Entrenamientos recientes (para saber al instante qué día hiciste ayer o esta semana)
                if (state.recentSessions.isNotEmpty()) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Entrenamientos recientes",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PapuTextSecondary,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Surface(
                                color = PapuCard,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    state.recentSessions.forEachIndexed { idx, recent ->
                                        RecentSessionRow(
                                            item = recent,
                                            onClick = { onInspectSession(recent.session) }
                                        )
                                        if (idx < state.recentSessions.lastIndex) {
                                            HorizontalDivider(
                                                color = PapuDivider,
                                                thickness = 0.6.dp,
                                                modifier = Modifier.padding(start = 14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. Enlaces utilitarios limpios abajo
                item {
                    Row(
                        modifier = Modifier.padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Text(
                            text = "Sincronizar",
                            color = PapuSageLight,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = !state.isRefreshing, onClick = onRefresh)
                                .padding(vertical = 6.dp, horizontal = 2.dp)
                        )
                        Text(
                            text = "Servidor",
                            color = PapuSageLight,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showServerDialog = true }
                                .padding(vertical = 6.dp, horizontal = 2.dp)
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

    val inspecting = state.inspectingSession
    if (inspecting != null) {
        SessionDetailDialog(
            detail = inspecting,
            onDismiss = onDismissSessionInspection
        )
    }
}

@Composable
private fun InteractiveWeeklyCalendar(
    cells: List<WeekDayCell>,
    selectedDate: LocalDate?,
    onSelectDate: (LocalDate) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        cells.forEach { cell ->
            val isSelected = cell.date == selectedDate
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectDate(cell.date) }
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = cell.shortLabel,
                    fontSize = 12.sp,
                    color = when {
                        isSelected -> PapuSageLight
                        cell.isToday -> PapuTextPrimary
                        else -> PapuTextTertiary
                    },
                    fontWeight = if (cell.isToday || isSelected) FontWeight.SemiBold else FontWeight.Normal
                )
                Spacer(Modifier.height(5.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isSelected -> PapuSage
                                cell.isToday -> PapuCardElevated
                                else -> Color.Transparent
                            }
                        )
                        .border(
                            width = if (cell.trained && !isSelected) 1.dp else 0.dp,
                            color = if (cell.trained && !isSelected) PapuSage.copy(alpha = 0.6f) else Color.Transparent,
                            shape = CircleShape
                        )
                ) {
                    Text(
                        text = cell.dayOfMonth.toString(),
                        fontSize = 14.sp,
                        fontWeight = if (cell.isToday || isSelected || cell.trained) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            isSelected -> Color.White
                            cell.isToday || cell.trained -> PapuTextPrimary
                            else -> PapuTextSecondary
                        }
                    )
                }
                Spacer(Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (cell.trained) PapuSageLight else Color.Transparent)
                )
            }
        }
    }
}

@Composable
private fun SelectedDaySummaryBanner(
    cell: WeekDayCell,
    onInspectSession: (SessionEntity) -> Unit
) {
    Surface(
        color = PapuCardElevated,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (cell.sessions.isEmpty()) {
            Text(
                text = "${cell.shortLabel} ${cell.dayOfMonth} · Sin entrenamiento registrado",
                color = PapuTextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
            )
        } else {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                cell.sessions.forEachIndexed { idx, s ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onInspectSession(s) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${cell.shortLabel} ${cell.dayOfMonth} · Hiciste: ${s.routineDayName ?: "Entrenamiento"}",
                                color = PapuTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            val setsLabel = if (s.totalSets > 0) "${s.totalSets} series" else "Toca para ver detalle"
                            val statusLabel = if (s.finishedAtIso == null) "En curso · " else ""
                            Text(
                                text = "$statusLabel$setsLabel",
                                color = PapuSageLight,
                                fontSize = 12.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Ver detalle",
                            tint = PapuSageLight,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (idx < cell.sessions.lastIndex) {
                        HorizontalDivider(color = PapuDivider, thickness = 0.6.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactRoutineDayRow(
    orderNumber: Int,
    item: DayCardItem,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (isActive) PapuSageMuted else PapuCardElevated)
        ) {
            Text(
                text = orderNumber.toString(),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isActive) PapuSageLight else PapuTextSecondary
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.day.name,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = PapuTextPrimary
            )
            Text(
                text = item.musclePreview,
                fontSize = 12.sp,
                color = PapuTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.lastDoneLabel != null) {
                Text(
                    text = "Última vez: ${item.lastDoneLabel}",
                    fontSize = 11.sp,
                    color = PapuSageLight
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (isActive) {
            Surface(
                color = PapuSageMuted,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "En curso",
                    color = PapuSageLight,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        } else {
            Text(
                text = "${item.exerciseCount} ej.",
                fontSize = 13.sp,
                color = PapuTextTertiary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun RecentSessionRow(
    item: RecentSessionItem,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.dateLabel,
                    fontSize = 13.sp,
                    color = PapuTextSecondary,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "  →  ",
                    fontSize = 13.sp,
                    color = PapuTextTertiary
                )
                Text(
                    text = item.session.routineDayName ?: "Entrenamiento",
                    fontSize = 14.sp,
                    color = PapuTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (item.musclePreview.isNotBlank()) {
                Text(
                    text = item.musclePreview,
                    fontSize = 12.sp,
                    color = PapuTextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val rightLabel = when {
                item.session.finishedAtIso == null -> "En curso"
                item.session.totalSets > 0 -> "${item.session.totalSets} sets"
                else -> "Ver"
            }
            Text(
                text = rightLabel,
                fontSize = 12.sp,
                color = if (item.session.finishedAtIso == null) PapuSageLight else PapuTextSecondary
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = PapuTextTertiary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SessionDetailDialog(
    detail: SessionDetailState,
    onDismiss: () -> Unit
) {
    val dateHeader = WorkoutMath.formatShortDate(detail.session.startedAtIso)
    val title = buildString {
        append(detail.session.routineDayName ?: "Entrenamiento")
        if (dateHeader.isNotBlank()) append(" · $dateHeader")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PapuCardElevated,
        title = {
            Column {
                Text(title, color = PapuTextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                if (!detail.session.notes.isNullOrBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(detail.session.notes, color = PapuTextSecondary, fontSize = 12.sp)
                }
            }
        },
        text = {
            if (detail.isLoading) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                ) {
                    CircularProgressIndicator(
                        color = PapuSageLight,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else if (detail.groupedSets.isEmpty()) {
                Text(
                    text = "No se registraron series en esta sesión.",
                    color = PapuTextSecondary,
                    fontSize = 13.sp
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    detail.groupedSets.forEach { group ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            ExerciseIcon(
                                exerciseName = group.exerciseName,
                                isAssisted = group.isAssisted,
                                size = 34.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = group.exerciseName,
                                    color = PapuTextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(3.dp))
                                val summary = group.sets.joinToString("  ·  ") { s ->
                                    val prefix = if (s.isWarmup) "W " else ""
                                    "$prefix${WorkoutMath.formatKg(s.weightKg)}kg × ${s.reps}"
                                }
                                Text(
                                    text = summary,
                                    color = PapuTextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = PapuSageLight, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun ServerWakeupStrip(
    wakeup: ServerWakeupState,
    isRefreshing: Boolean,
    onRetry: () -> Unit
) {
    val progress = if (wakeup.totalSeconds > 0) {
        1f - (wakeup.remainingSeconds.toFloat() / wakeup.totalSeconds.toFloat())
    } else 1f

    Surface(
        color = PapuCardElevated,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
                        tint = PapuSageLight,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (wakeup.readyToRetry) "Servidor listo para reintentar" else "Despertando servidor en la nube...",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PapuTextPrimary
                        )
                        Text(
                            text = if (wakeup.readyToRetry) "Toca Reintentar para sincronizar" else "Arranque tras reposo · reintento automático",
                            fontSize = 12.sp,
                            color = PapuTextSecondary
                        )
                    }
                }
                Text(
                    text = WorkoutMath.formatTimer(wakeup.remainingSeconds),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = PapuSageLight
                )
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = PapuSage,
                trackColor = PapuCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (wakeup.readyToRetry) {
                    Button(
                        onClick = onRetry,
                        enabled = !isRefreshing,
                        colors = ButtonDefaults.buttonColors(containerColor = PapuSage, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reintentar", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    TextButton(onClick = onRetry, enabled = !isRefreshing) {
                        Text("Reintentar ahora", color = PapuSageLight, fontWeight = FontWeight.Medium)
                    }
                }
            }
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
        title = { Text("Conexión al servidor", color = PapuTextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "URL HTTPS de tu API y tu clave X-API-Key.",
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
                colors = ButtonDefaults.buttonColors(containerColor = PapuSage, contentColor = Color.White)
            ) {
                Text("Guardar", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = PapuTextSecondary)
            }
        }
    )
}
