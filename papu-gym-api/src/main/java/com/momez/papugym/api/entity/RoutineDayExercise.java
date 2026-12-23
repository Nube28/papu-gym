package com.momez.papugym.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "routine_day_exercises")
@Getter
@Setter
@NoArgsConstructor
public class RoutineDayExercise {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "routine_day_id", nullable = false)
    private RoutineDay routineDay;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exercise_id", nullable = false)
    private Exercise exercise;

    @Column(name = "target_sets", nullable = false)
    private short targetSets;

    @Column(name = "target_reps", nullable = false, length = 20)
    private String targetReps;

    @Column(name = "default_rest_seconds", nullable = false)
    private int defaultRestSeconds = 120;

    @Column(name = "display_order", nullable = false)
    private short displayOrder;
}
