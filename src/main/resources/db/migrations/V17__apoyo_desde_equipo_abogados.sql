-- V17: recuperar asignaciones de apoyo creadas como relación de equipo.
-- Al crear una secretaria/o (o abogado aprendiz) el formulario pedía el
-- abogado relacionado, pero guardaba solo equipo_abogados: la persona no
-- aparecía en «Apoyo entre el equipo» (asignaciones_apoyo, V15). Este
-- backfill crea la asignación real para cada relación activa de una
-- SECRETARIA/ABOGADO con un abogado activo de su misma firma, si aún no
-- existe una activa. Idempotente (NOT EXISTS + índice único parcial).
INSERT INTO asignaciones_apoyo (id_persona_apoyo, id_abogado, id_firma, activo, creado_en)
SELECT ea.id_persona, ea.id_abogado, a.id_firma, TRUE, CURRENT_TIMESTAMP
FROM equipo_abogados ea
JOIN abogados a ON a.id = ea.id_abogado AND a.activo = TRUE
JOIN personas p ON p.id = ea.id_persona AND p.activo = TRUE
JOIN roles r ON r.id = p.id_rol
WHERE ea.activo = TRUE
  AND UPPER(TRIM(r.nombre)) IN ('SECRETARIA', 'ABOGADO')
  AND a.id_persona <> ea.id_persona
  AND (p.id_firma IS NULL OR p.id_firma = a.id_firma)
  AND NOT EXISTS (
      SELECT 1 FROM asignaciones_apoyo aa
      WHERE aa.id_persona_apoyo = ea.id_persona
        AND aa.id_abogado = ea.id_abogado
        AND aa.activo = TRUE
  );
