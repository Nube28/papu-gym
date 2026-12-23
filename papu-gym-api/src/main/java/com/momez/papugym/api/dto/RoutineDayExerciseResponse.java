package com.momez.papugym.api.dto;

public record RoutineDayExerciseResponse(
        Long id,
        Long exerciseId,
        String exerciseName,
        String muscleGroup,
        boolean isAssisted,
        int targetSets,
        String targetReps,
        int defaultRestSeconds,
        int displayOrder
) {
}
