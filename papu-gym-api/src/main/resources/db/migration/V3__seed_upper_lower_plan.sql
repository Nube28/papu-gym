-- V3: Nueva rutina activa "Upper / Lower" (4 dias: Upper A, Lower A, Upper B, Lower B)

-- Cerrar sesiones abiertas de prueba del plan anterior y desactivar planes previos
UPDATE workout_sessions
SET finished_at = NOW()
WHERE finished_at IS NULL;

UPDATE routine_plans
SET is_active = FALSE
WHERE is_active = TRUE;

-- Insertar catalogo completo de ejercicios de la rutina (reutilizando existentes por nombre)
INSERT INTO exercises (name, short_name, muscle_group, equipment, is_assisted) VALUES
    ('Assisted Pull-Ups with Wide Grip',          'Asst Pull-Up', 'Back',       'Assisted Machine', TRUE),
    ('Chest-Supported T-Bar Rows (Wide Neutral)', 'T-Bar Row',    'Back',       'Machine',          FALSE),
    ('Assisted Chest Dips',                       'Asst Dips',    'Chest',      'Assisted Machine', TRUE),
    ('Chest-Supported High Rows (Overhand)',      'High Row',     'Back',       'Machine',          FALSE),
    ('Lateral Raises (Dumbbells)',                'Lat Raises',   'Shoulders',  'Dumbbells',        FALSE),
    ('Hammer Curls (Dumbbells)',                  'Hammer Curl',  'Biceps',     'Dumbbells',        FALSE),
    ('Hack Squats (Machine)',                     'Hack Squat',   'Quads',      'Machine',          FALSE),
    ('Hip Thrusts (Barbell)',                     'Hip Thrust',   'Glutes',     'Barbell',          FALSE),
    ('Leg Extensions (Machine)',                  'Leg Ext',      'Quads',      'Machine',          FALSE),
    ('Seated Leg Curls (Machine)',                'Seated Curl',  'Hamstrings', 'Machine',          FALSE),
    ('Standing Calf Raises',                      'Calf Raise',   'Calves',     'Machine',          FALSE),
    ('Crunch Machine',                            'Crunch Mach',  'Abs',        'Machine',          FALSE),
    ('Incline Bench Press (Barbell)',             'Inc Bench',    'Chest',      'Barbell',          FALSE),
    ('Lat Pulldowns with Wide Overhand Grip',     'Lat Pulldown', 'Back',       'Cable',            FALSE),
    ('Butterfly with Wide Grip (Machine)',        'Butterfly',    'Chest',      'Machine',          FALSE),
    ('Seated Shoulder Press (Dumbbells)',         'DB Sh Press',  'Shoulders',  'Dumbbells',        FALSE),
    ('Face Pulls with Rope',                      'Face Pulls',   'Rear Delts', 'Cable',            FALSE),
    ('Rows with Wide Grip (Cable)',               'Wide Row',     'Back',       'Cable',            FALSE),
    ('Triceps Pushdowns with Rope',               'Tri Pushdown', 'Triceps',    'Cable',            FALSE),
    ('Romanian Deadlifts (Barbell)',              'RDL Barbell',  'Hamstrings', 'Barbell',          FALSE),
    ('Dual Leg Press (Machine)',                  'Dual Press',   'Quads',      'Machine',          FALSE)
ON CONFLICT (name) DO NOTHING;

-- Crear plan activo "Upper / Lower" y sus 4 dias con todos los ejercicios (siempre 3 series)
WITH plan AS (
    INSERT INTO routine_plans (name, current_week, is_active)
    VALUES ('Upper / Lower', 1, TRUE)
    RETURNING id
),
days AS (
    INSERT INTO routine_days (plan_id, name, day_order)
    SELECT plan.id, d.name, d.day_order
    FROM plan
    JOIN (
        VALUES
            ('Upper A', 1),
            ('Lower A', 2),
            ('Upper B', 3),
            ('Lower B', 4)
    ) AS d(name, day_order) ON TRUE
    RETURNING id, name
)
INSERT INTO routine_day_exercises (routine_day_id, exercise_id, target_sets, target_reps, default_rest_seconds, display_order)
SELECT days.id, e.id, v.target_sets, v.target_reps, v.default_rest_seconds, v.display_order
FROM days
JOIN (
    VALUES
        -- Dia 1: Upper A (Enfasis Espalda)
        ('Upper A', 'Assisted Pull-Ups with Wide Grip',          3, '6-10',  120, 1),
        ('Upper A', 'Chest-Supported T-Bar Rows (Wide Neutral)', 3, '8-10',  120, 2),
        ('Upper A', 'Assisted Chest Dips',                       3, '8-10',  120, 3),
        ('Upper A', 'Chest-Supported High Rows (Overhand)',      3, '10-12',  90, 4),
        ('Upper A', 'Lateral Raises (Dumbbells)',                3, '12-15',  60, 5),
        ('Upper A', 'Hammer Curls (Dumbbells)',                  3, '8-12',   90, 6),

        -- Dia 2: Lower A (Enfasis Cuadriceps y Gluteo)
        ('Lower A', 'Hack Squats (Machine)',                     3, '6-10',  150, 1),
        ('Lower A', 'Hip Thrusts (Barbell)',                     3, '8-12',  120, 2),
        ('Lower A', 'Leg Extensions (Machine)',                  3, '10-12',  90, 3),
        ('Lower A', 'Seated Leg Curls (Machine)',                3, '10-12',  90, 4),
        ('Lower A', 'Standing Calf Raises',                      3, '10-15',  60, 5),
        ('Lower A', 'Crunch Machine',                            3, '10-15',  60, 6),

        -- Dia 3: Upper B (Enfasis Pecho y Hombro)
        ('Upper B', 'Incline Bench Press (Barbell)',             3, '6-10',  150, 1),
        ('Upper B', 'Lat Pulldowns with Wide Overhand Grip',     3, '8-12',  120, 2),
        ('Upper B', 'Butterfly with Wide Grip (Machine)',        3, '10-12',  90, 3),
        ('Upper B', 'Seated Shoulder Press (Dumbbells)',         3, '8-10',  120, 4),
        ('Upper B', 'Face Pulls with Rope',                      3, '12-15',  90, 5),
        ('Upper B', 'Triceps Pushdowns with Rope',               3, '10-12',  90, 6),
        ('Upper B', 'Lateral Raises (Dumbbells)',                3, '12-15',  60, 7),

        -- Dia 4: Lower B (Enfasis Isquios / Cadena Posterior)
        ('Lower B', 'Romanian Deadlifts (Barbell)',              3, '6-10',  150, 1),
        ('Lower B', 'Dual Leg Press (Machine)',                  3, '8-12',  120, 2),
        ('Lower B', 'Seated Leg Curls (Machine)',                3, '10-12',  90, 3),
        ('Lower B', 'Leg Extensions (Machine)',                  3, '10-12',  90, 4),
        ('Lower B', 'Standing Calf Raises',                      3, '10-15',  60, 5),
        ('Lower B', 'Crunch Machine',                            3, '10-15',  60, 6)
) AS v(day_name, exercise_name, target_sets, target_reps, default_rest_seconds, display_order)
    ON days.name = v.day_name
JOIN exercises e ON e.name = v.exercise_name;
