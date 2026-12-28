package com.momez.papugym.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.momez.papugym.R
import com.momez.papugym.ui.theme.PapuCard
import com.momez.papugym.ui.theme.PapuOchreDark

@DrawableRes
fun resolveExerciseDrawable(name: String): Int {
    val n = name.lowercase()
    return when {
        n.contains("pull-up") || n.contains("pullup") -> R.drawable.ex_asst_pull_up
        n.contains("t-bar") || n.contains("t bar") -> R.drawable.ex_t_bar_row
        n.contains("dip") -> R.drawable.ex_asst_dips
        n.contains("high row") -> R.drawable.ex_high_row
        n.contains("lateral raise") -> R.drawable.ex_lat_raises
        n.contains("hammer") -> R.drawable.ex_hammer_curl
        n.contains("hack") -> R.drawable.ex_hack_squat
        n.contains("hip thrust") -> R.drawable.ex_hip_thrust
        n.contains("leg extension") -> R.drawable.ex_leg_ext
        n.contains("leg curl") -> R.drawable.ex_leg_curl
        n.contains("calf") -> R.drawable.ex_calf_raise
        n.contains("crunch") -> R.drawable.ex_crunch_machine
        n.contains("dual") || n.contains("leg press") -> R.drawable.ex_dual_press
        n.contains("incline") || n.contains("bench") -> R.drawable.ex_incline_bench
        n.contains("pulldown") -> R.drawable.ex_lat_pulldown
        n.contains("butterfly") || n.contains("fly") -> R.drawable.ex_butterfly
        n.contains("shoulder press") -> R.drawable.ex_shoulder_press
        n.contains("face pull") -> R.drawable.ex_face_pull
        n.contains("tricep") || n.contains("pushdown") -> R.drawable.ex_triceps_rope
        n.contains("romanian") || n.contains("deadlift") || n.contains("rdl") -> R.drawable.ex_rdl_barbell
        n.contains("row") -> R.drawable.ex_t_bar_row
        else -> R.drawable.ex_incline_bench
    }
}

@Composable
fun ExerciseIcon(
    exerciseName: String,
    isAssisted: Boolean,
    size: Dp = 44.dp,
    containerColor: Color = if (isAssisted) PapuOchreDark else PapuCard,
    modifier: Modifier = Modifier
) {
    val drawableRes = resolveExerciseDrawable(exerciseName)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(containerColor)
    ) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = exerciseName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
        )
    }
}
