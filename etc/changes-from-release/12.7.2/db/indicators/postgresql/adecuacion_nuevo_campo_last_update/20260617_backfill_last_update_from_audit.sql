-- --------------------------------------------------------------------------------------------------
-- EDATOS-5739 - Añadir campo lastUpdate a consultas e indicadores
-- Adecuación de registros existentes: rellena LAST_UPDATE, LAST_UPDATE_TZ y LAST_UPDATE_BY
-- con los valores de auditoría (LAST_UPDATED, LAST_UPDATED_TZ, LAST_UPDATED_BY)
-- para las filas que aún no tienen valor de negocio asignado.
-- --------------------------------------------------------------------------------------------------

-- TB_INDICATORS_VERSIONS
UPDATE TB_INDICATORS_VERSIONS
SET LAST_UPDATE    = LAST_UPDATED,
    LAST_UPDATE_TZ = LAST_UPDATED_TZ,
    LAST_UPDATE_BY = LAST_UPDATED_BY
WHERE LAST_UPDATE IS NULL;

-- TB_INDIC_SYSTEMS_VERSIONS
UPDATE TB_INDIC_SYSTEMS_VERSIONS
SET LAST_UPDATE    = LAST_UPDATED,
    LAST_UPDATE_TZ = LAST_UPDATED_TZ,
    LAST_UPDATE_BY = LAST_UPDATED_BY
WHERE LAST_UPDATE IS NULL;

COMMIT;
