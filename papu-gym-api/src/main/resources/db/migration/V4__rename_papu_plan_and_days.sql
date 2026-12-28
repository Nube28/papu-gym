-- V4: Renombrar plan activo a "El papu plan" y dias a Lunes, Martes, Jueves, Viernes

UPDATE routine_plans
SET name = 'El papu plan'
WHERE is_active = TRUE;

UPDATE routine_days rd
SET name = CASE rd.day_order
    WHEN 1 THEN 'Lunes'
    WHEN 2 THEN 'Martes'
    WHEN 3 THEN 'Jueves'
    WHEN 4 THEN 'Viernes'
    ELSE rd.name
END
FROM routine_plans rp
WHERE rd.plan_id = rp.id
  AND rp.is_active = TRUE;
