-- V2: Datos semilla iniciales (Plan activo "Full body" Week 8, "Day 2" con 7 ejercicios)

INSERT INTO exercises (name, short_name, muscle_group, equipment, is_assisted) VALUES
    ('Assisted Pull-Ups with Wide Grip', 'Asst Pull-Up', 'Back', 'Assisted Machine', TRUE),
    ('Incline Dumbbell Press', 'Inc DB Press', 'Chest', 'Dumbbells', FALSE),
    ('Leg Press', 'Leg Press', 'Quads', 'Machine', FALSE),
    ('Seated Cable Row', 'Cable Row', 'Back', 'Cable', FALSE),
    ('Romanian Deadlift', 'RDL', 'Hamstrings', 'Barbell', FALSE),
    ('Dumbbell Lateral Raises', 'Lat Raises', 'Shoulders', 'Dumbbells', FALSE),
    ('Triceps Rope Pushdown', 'Tri Pushdown', 'Triceps', 'Cable', FALSE);

WITH plan AS (
    INSERT INTO routine_plans (name, current_week, is_active)
    VALUES ('Full body', 8, TRUE)
    RETURNING id
),
day2 AS (
    INSERT INTO routine_days (plan_id, name, day_order)
    SELECT id, 'Day 2', 2 FROM plan
    RETURNING id
)
INSERT INTO routine_day_exercises (routine_day_id, exercise_id, target_sets, target_reps, default_rest_seconds, display_order)
SELECT day2.id, e.id, v.target_sets, v.target_reps, v.default_rest_seconds, v.display_order
FROM day2
JOIN (
    VALUES
        ('Assisted Pull-Ups with Wide Grip', 3, '8-10', 120, 1),
        ('Incline Dumbbell Press',           3, '8-10', 120, 2),
        ('Leg Press',                        3, '10-12', 120, 3),
        ('Seated Cable Row',                 3, '10-12', 90, 4),
        ('Romanian Deadlift',                3, '8-10', 120, 5),
        ('Dumbbell Lateral Raises',          3, '12-15', 60, 6),
        ('Triceps Rope Pushdown',            3, '10-12', 60, 7)
) AS v(exercise_name, target_sets, target_reps, default_rest_seconds, display_order)
    ON TRUE
JOIN exercises e ON e.name = v.exercise_name;
