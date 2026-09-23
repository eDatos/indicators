-- --------------------------------------------------------------------------------------------------
-- EDATOS-5739 - Añadir campo lastUpdate a consultas e indicadores
-- Rediseño del proceso de recarga: contador de fallos consecutivos y fechas de la primera recarga con fallo y de la ultima recarga con fallo para saber el tiempo que ha estado fallando.
-- --------------------------------------------------------------------------------------------------

-- TB_INDICATORS_VERSIONS
ALTER TABLE TB_INDICATORS_VERSIONS
    ADD COLUMN CONSECUTIVE_POPULATION_FAILURES  INTEGER DEFAULT 0 NOT NULL,
    ADD COLUMN FIRST_POPULATION_FAILURE_DATE_TZ VARCHAR(50),
    ADD COLUMN FIRST_POPULATION_FAILURE_DATE    TIMESTAMP,
    ADD COLUMN LAST_POPULATION_FAILURE_DATE_TZ  VARCHAR(50),
    ADD COLUMN LAST_POPULATION_FAILURE_DATE     TIMESTAMP;

COMMIT;
