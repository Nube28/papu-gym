package com.momez.papugym

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.momez.papugym.di.AppContainer
import com.momez.papugym.ui.screens.ActiveWorkoutScreen
import com.momez.papugym.ui.screens.DayDetailScreen
import com.momez.papugym.ui.screens.ExerciseHistoryScreen
import com.momez.papugym.ui.screens.HomeScreen
import com.momez.papugym.ui.theme.PapuGymTheme
import com.momez.papugym.ui.viewmodel.ActiveWorkoutViewModel
import com.momez.papugym.ui.viewmodel.DayDetailViewModel
import com.momez.papugym.ui.viewmodel.ExerciseHistoryViewModel
import com.momez.papugym.ui.viewmodel.HomeViewModel

class MainActivity : ComponentActivity() {

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* opcional para avisos del temporizador */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        askNotificationPermissionIfNeeded()

        val container = (application as PapuGymApp).container

        setContent {
            PapuGymTheme {
                PapuGymNavApp(container = container)
            }
        }
    }

    private fun askNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@Composable
private fun PapuGymNavApp(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            val vm: HomeViewModel = viewModel(
                factory = HomeViewModel.Factory(container.gymRepository, container.serverConfigStore)
            )
            val state by vm.uiState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        vm.refresh()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            HomeScreen(
                state = state,
                onRefresh = vm::refresh,
                onRetryWakeup = vm::retryAfterWakeup,
                onDayClick = { dayId -> navController.navigate("day/$dayId") },
                onResumeActiveSession = { sessionLocalId, dayId ->
                    navController.navigate("workout/$sessionLocalId/$dayId")
                },
                onSaveServerConfig = vm::saveServerConfig
            )
        }

        composable(
            route = "day/{dayId}",
            arguments = listOf(navArgument("dayId") { type = NavType.LongType })
        ) { backStackEntry ->
            val dayId = backStackEntry.arguments?.getLong("dayId") ?: return@composable
            val vm: DayDetailViewModel = viewModel(
                factory = DayDetailViewModel.Factory(dayId, container.gymRepository)
            )
            val state by vm.uiState.collectAsStateWithLifecycle()
            DayDetailScreen(
                state = state,
                onBack = { navController.popBackStack() },
                onStartWorkout = {
                    vm.startOrResume { sessionLocalId, resolvedDayId ->
                        navController.navigate("workout/$sessionLocalId/$resolvedDayId") {
                            popUpTo("home")
                        }
                    }
                },
                onExerciseHistoryClick = { exerciseId ->
                    navController.navigate("exercise/$exerciseId")
                }
            )
        }

        composable(
            route = "workout/{sessionLocalId}/{dayId}",
            arguments = listOf(
                navArgument("sessionLocalId") { type = NavType.StringType },
                navArgument("dayId") { type = NavType.LongType }
            )
        ) { backStackEntry ->
            val sessionLocalId = backStackEntry.arguments?.getString("sessionLocalId") ?: return@composable
            val dayId = backStackEntry.arguments?.getLong("dayId") ?: return@composable
            val vm: ActiveWorkoutViewModel = viewModel(
                factory = ActiveWorkoutViewModel.Factory(
                    sessionLocalId = sessionLocalId,
                    dayId = dayId,
                    repository = container.gymRepository,
                    restTimerNotifier = container.restTimerNotifier
                )
            )
            val state by vm.uiState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> vm.startForegroundSync()
                        Lifecycle.Event.ON_PAUSE -> vm.stopForegroundSync()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    vm.stopForegroundSync()
                }
            }
            LaunchedEffect(state.closedRemotely) {
                if (state.closedRemotely) {
                    navController.popBackStack("home", inclusive = false)
                }
            }
            ActiveWorkoutScreen(
                state = state,
                onBack = { navController.popBackStack() },
                onSelectExercise = vm::selectExercise,
                onUpdateRowWeight = vm::updateRowWeight,
                onUpdateRowReps = vm::updateRowReps,
                onAddWarmup = vm::addWarmupRow,
                onAddExtraSet = vm::addExtraWorkingRow,
                onCompleteRow = vm::completeRow,
                onOpenExerciseHistory = { exerciseId ->
                    navController.navigate("exercise/$exerciseId")
                },
                onStartManualTimer = vm::startManualRestForSelected,
                onAdjustRestTimer = vm::adjustRestTimer,
                onSkipRestTimer = vm::skipRestTimer,
                onFinishWorkout = { notes ->
                    vm.finishWorkout(notes) {
                        navController.popBackStack("home", inclusive = false)
                    }
                }
            )
        }

        composable(
            route = "exercise/{exerciseId}",
            arguments = listOf(navArgument("exerciseId") { type = NavType.LongType })
        ) { backStackEntry ->
            val exerciseId = backStackEntry.arguments?.getLong("exerciseId") ?: return@composable
            val vm: ExerciseHistoryViewModel = viewModel(
                factory = ExerciseHistoryViewModel.Factory(exerciseId, container.gymRepository)
            )
            val state by vm.uiState.collectAsStateWithLifecycle()
            ExerciseHistoryScreen(
                state = state,
                onClose = { navController.popBackStack() },
                onRetry = vm::load
            )
        }
    }
}
