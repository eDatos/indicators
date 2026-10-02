-- --------------------------------------------------------------------------------------------------
-- EDATOS-5739 - Añadir campo lastUpdate a consultas e indicadores
-- Añadir columnas relacionados con fecha de última actualización (de negocio) .
-- --------------------------------------------------------------------------------------------------

-- TB_INDICATORS_VERSIONS
ALTER TABLE TB_INDICATORS_VERSIONS
    ADD COLUMN LAST_UPDATE_TZ VARCHAR(50),
    ADD COLUMN LAST_UPDATE    TIMESTAMP,
    ADD COLUMN LAST_UPDATE_BY VARCHAR(50);

-- TB_INDIC_SYSTEMS_VERSIONS
ALTER TABLE TB_INDIC_SYSTEMS_VERSIONS
    ADD COLUMN LAST_UPDATE_TZ VARCHAR(50),
    ADD COLUMN LAST_UPDATE    TIMESTAMP,
    ADD COLUMN LAST_UPDATE_BY VARCHAR(50);

COMMIT;
