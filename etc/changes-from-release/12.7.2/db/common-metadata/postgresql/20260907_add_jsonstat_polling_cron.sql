-- --------------------------------------------------------------------------------------------------
-- EDATOS-5739 - Añadir campo lastUpdate a consultas e indicadores
-- Recupera la detección JSON-stat por polling como job independiente de emergencia: marca
-- needsUpdate=true y deja que IndicatorsUpdateJob repueble en su siguiente ejecución.
-- Se entrega DESACTIVADO ("0 0 23 * * ? 2099" = nunca en la práctica). Sólo se activa cuando Kafka
-- no está disponible, o cuando llega un JSON-stat de un origen que no publica en Kafka.
-- IMPORTANTE: cambiar este valor requiere reiniciar la aplicación; el trigger de Quartz se construye
-- una única vez al arranque (JobsSchedulerListener).
-- --------------------------------------------------------------------------------------------------

insert into TB_DATA_CONFIGURATIONS (ID,VERSION,SYSTEM_PROPERTY,CONF_KEY,CONF_VALUE,EXTERNALLY_PUBLISHED) values(GET_NEXT_SEQUENCE_VALUE('DATA_CONFIGURATIONS'),1,true,'indicators.jsonstat_polling.cron_expression','0 0 23 * * ? 2099',false);
UPDATE TB_SEQUENCES SET SEQUENCE_NEXT_VALUE = SEQUENCE_NEXT_VALUE + 1 WHERE SEQUENCE_NAME = 'DATA_CONFIGURATIONS';

COMMIT;
