-- --------------------------------------------------------------------------------------------------
-- EDATOS-5739 - Añadir campo lastUpdate a consultas e indicadores
-- Sincroniza el cron de IndicatorsUpdateJob (reactivado; hasta ahora "0 0 23 * * ? 2099" = nunca)
-- y añade timeouts de conexión/lectura para la descarga de JSON-stat.
-- --------------------------------------------------------------------------------------------------

UPDATE TB_DATA_CONFIGURATIONS
SET CONF_VALUE = '0 0/15 * * * ?'
WHERE CONF_KEY = 'indicators.update.quartz.expression';

-- Timeout de CONEXIÓN (ms): si el origen del JSON-stat no acepta la conexión en este plazo, se aborta la descarga
insert into TB_DATA_CONFIGURATIONS (ID,VERSION,SYSTEM_PROPERTY,CONF_KEY,CONF_VALUE,EXTERNALLY_PUBLISHED) values(GET_NEXT_SEQUENCE_VALUE('DATA_CONFIGURATIONS'),1,true,'indicators.jsonstat.connect.timeout','5000',false);
UPDATE TB_SEQUENCES SET SEQUENCE_NEXT_VALUE = SEQUENCE_NEXT_VALUE + 1 WHERE SEQUENCE_NAME = 'DATA_CONFIGURATIONS';
-- Timeout de LECTURA (ms), entre paquetes: si el origen deja de enviar datos este tiempo tras conectar, se aborta la descarga
insert into TB_DATA_CONFIGURATIONS (ID,VERSION,SYSTEM_PROPERTY,CONF_KEY,CONF_VALUE,EXTERNALLY_PUBLISHED) values(GET_NEXT_SEQUENCE_VALUE('DATA_CONFIGURATIONS'),1,true,'indicators.jsonstat.read.timeout','30000',false);
UPDATE TB_SEQUENCES SET SEQUENCE_NEXT_VALUE = SEQUENCE_NEXT_VALUE + 1 WHERE SEQUENCE_NAME = 'DATA_CONFIGURATIONS';

COMMIT;
