package com.momez.papugym.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momez.papugym.ui.theme.PapuBg
import com.momez.papugym.ui.theme.PapuCard
import com.momez.papugym.ui.theme.PapuCardElevated
import com.momez.papugym.ui.theme.PapuInputBg
import com.momez.papugym.ui.theme.PapuOchre
import com.momez.papugym.ui.theme.PapuSage
import com.momez.papugym.ui.theme.PapuSageLight
import com.momez.papugym.ui.theme.PapuTextPrimary
import com.momez.papugym.ui.theme.PapuTextSecondary
import com.momez.papugym.util.WorkoutMath
import kotlin.math.roundToInt

enum class PickerMode {
    WEIGHT,
    REPS
}

@Composable
fun QuickValuePickerOverlay(
    mode: PickerMode,
    initialValue: Double,
    allowNegative: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var inputText by remember(mode, initialValue) {
        mutableStateOf(
            if (mode == PickerMode.REPS) initialValue.roundToInt().toString()
            else WorkoutMath.formatKg(initialValue)
        )
    }
    var pristine by remember(mode, initialValue) { mutableStateOf(true) }

    val quickOptions: List<Double> = remember(mode, initialValue, allowNegative) {
        if (mode == PickerMode.REPS) {
            val center = initialValue.roundToInt().coerceAtLeast(3)
            val start = (center - 3).coerceAtLeast(1)
            (start until start + 6).map { it.toDouble() }
        } else {
            val snapped = (initialValue / 2.5).roundToInt() * 2.5
            val offsets = listOf(-5.0, -2.5, 0.0, 2.5, 5.0, 7.5)
            offsets.map { snapped + it }
                .filter { allowNegative || it >= 0.0 }
                .distinct()
        }
    }

    fun appendChar(ch: String) {
        if (pristine) {
            inputText = if (ch == ".") "0." else ch
            pristine = false
            return
        }
        if (ch == "." && (mode == PickerMode.REPS || inputText.contains("."))) return
        if (inputText.length >= 6) return
        inputText += ch
    }

    fun backspace() {
        pristine = false
        if (inputText.isNotEmpty()) {
            inputText = inputText.dropLast(1)
        }
    }

    fun toggleSign() {
        if (!allowNegative) return
        pristine = false
        inputText = if (inputText.startsWith("-")) {
            inputText.removePrefix("-")
        } else if (inputText.isEmpty() || inputText == "0") {
            "-"
        } else {
            "-$inputText"
        }
    }

    fun confirmCurrent() {
        val parsed = inputText.toDoubleOrNull() ?: return
        val clamped = if (mode == PickerMode.REPS) {
            parsed.roundToInt().coerceIn(1, 500).toDouble()
        } else {
            val min = if (allowNegative) -999.9 else 0.0
            parsed.coerceIn(min, 999.9)
        }
        onConfirm(clamped)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PapuBg.copy(alpha = 0.98f))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Barra superior: Cancelar | ± Signo (si es asistido)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cancelar",
                    color = PapuSageLight,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
                if (mode == PickerMode.WEIGHT && allowNegative) {
                    Text(
                        text = "± Signo",
                        color = PapuOchre,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = ::toggleSign)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                }
            }

            // Lista vertical de pills rápidas (1 toque selecciona y cierra)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                quickOptions.forEach { option ->
                    val label = if (mode == PickerMode.REPS) {
                        "${option.roundToInt()} reps"
                    } else {
                        "${WorkoutMath.formatKg(option)} kg"
                    }
                    val isCurrent = (mode == PickerMode.REPS && option.roundToInt() == initialValue.roundToInt()) ||
                        (mode == PickerMode.WEIGHT && kotlin.math.abs(option - initialValue) < 0.05)

                    Surface(
                        color = if (isCurrent) PapuInputBg else PapuCardElevated,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .width(164.dp)
                            .height(44.dp)
                            .clickable { onConfirm(option) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                fontSize = 16.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCurrent) PapuSageLight else PapuTextPrimary
                            )
                        }
                    }
                }
            }

            // Fila de valor actual + botón confirmar ✓
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Spacer(Modifier.width(64.dp))
                Text(
                    text = if (inputText.isEmpty()) "0" else inputText,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = PapuTextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = PapuSage,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .width(64.dp)
                        .height(42.dp)
                        .clickable(onClick = ::confirmCurrent)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Confirmar",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Teclado numérico propio integrado (sin teclado de Android)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NumpadRow(listOf("1", "2", "3"), onDigit = ::appendChar)
                NumpadRow(listOf("4", "5", "6"), onDigit = ::appendChar)
                NumpadRow(listOf("7", "8", "9"), onDigit = ::appendChar)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (mode == PickerMode.WEIGHT) {
                        NumpadKey(
                            label = ".",
                            modifier = Modifier.weight(1f),
                            isSecondary = true,
                            onClick = { appendChar(".") }
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    NumpadKey(
                        label = "0",
                        modifier = Modifier.weight(1f),
                        onClick = { appendChar("0") }
                    )
                    Surface(
                        color = PapuCard,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clickable(onClick = ::backspace)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Borrar",
                                tint = PapuTextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumpadRow(digits: List<String>, onDigit: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        digits.forEach { d ->
            NumpadKey(
                label = d,
                modifier = Modifier.weight(1f),
                onClick = { onDigit(d) }
            )
        }
    }
}

@Composable
private fun NumpadKey(
    label: String,
    modifier: Modifier = Modifier,
    isSecondary: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        color = if (isSecondary) PapuCard else PapuCardElevated,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .height(52.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                color = PapuTextPrimary
            )
        }
    }
}
