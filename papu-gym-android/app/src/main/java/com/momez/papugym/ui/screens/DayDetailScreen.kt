package com.momez.papugym.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.momez.papugym.data.local.ExerciseHistoryCacheEntity
import com.momez.papugym.data.local.RoutineDayExerciseEntity
import com.momez.papugym.ui.theme.PapuAmber
import com.momez.papugym.ui.theme.PapuAmberDark
import com.momez.papugym.ui.theme.PapuBg
import com.momez.papugym.ui.theme.PapuCard
import com.momez.papugym.ui.theme.PapuCardElevated
import com.momez.papugym.ui.theme.PapuGreen
import com.momez.papugym.ui.theme.PapuTextPrimary
import com.momez.papugym.ui.theme.PapuTextSecondary
import com.momez.papugym.ui.viewmodel.DayDetailUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailScreen(
    state: DayDetailUiState,
    onBack: () -> Unit,
    onStartWorkout: () -> Unit
) {
    val totalSets = state.exercises.sumOf { it.targetSets }
    val isResuming = state.activeSessionForThisDay != null

    Scaffold(
        containerColor = PapuBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = state.dayName,
                            fontWeight = FontWeight.Bold,
                            color = PapuTextPrimary
                        )
                        Text(
                            text = "${state.exercises.size} ejercicios · $totalSets series",
                            style = MaterialTheme.typography.labelMedium,
                            color = PapuTextSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = PapuTextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PapuBg)
            )
        },
        bottomBar = {
            Surface(
                color = PapuBg,
                shadowElevation = 8.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = onStartWorkout,
                        enabled = !state.isStarting && state.exercises.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PapuGreen,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isResuming) "Continuar sesión" else "Start",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.exercises, key = { it.id }) { ex ->
                DayExercisePreviewCard(
                    exercise = ex,
                    history = state.historyByExerciseId[ex.exerciseId]
                )
            }
        }
    }
}

@Composable
private fun DayExercisePreviewCard(
    exercise: RoutineDayExerciseEntity,
    history: ExerciseHistoryCacheEntity?
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PapuCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(PapuCardElevated)
            ) {
                Text(
                    text = exercise.displayOrder.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = PapuGreen
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = exercise.exerciseName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = PapuTextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${exercise.targetSets} × ${exercise.targetReps}  ·  ${exercise.defaultRestSeconds}s",
                        style = MaterialTheme.typography.bodySmall,
                        color = PapuTextSecondary
                    )
                    if (exercise.isAssisted) {
                        Surface(
                            color = PapuAmberDark,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "ASISTIDO",
                                color = PapuAmber,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (history != null && history.summaryLine != "Sin historial previo") {
                    Spacer(Modifier.height(8.dp))
                    val rmSuffix = history.estimated10RmKg?.let {
                        "  ·  10RM ${String.format(Locale.US, "%.1f", it)} kg"
                    }.orEmpty()
                    Text(
                        text = "Última: ${history.summaryLine}$rmSuffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = PapuGreen
                    )
                }
            }
        }
    }
}
