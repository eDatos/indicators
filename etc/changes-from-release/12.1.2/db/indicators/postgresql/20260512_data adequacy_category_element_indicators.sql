-- --------------------------------------------------------------------------------------------------
-- ISTACNORMA-689 Actualización de aplicaciones de eDatos al nuevo esquema de temas v3.0
-- 

-- Se han cambiado elementos de tema añadido/quitado y creado nueva versión del esquema de temas por defecto cambiando los elementos de tema asociados.
-- Hay indicadores que se han quedado con elementos de temas inexistentes. Se realizará una adecuación.

-- --------------------------------------------------------------------------------------------------

--************************ATENCIÓN SCRIPT SÓLO PARA BASE DE DATOS PRO ISTAC ***************************


--Paso 0. Previamente a la ejecución de este script, el equipo de auditoría ha de haber sacado los indicadores afectados y ha creado una asociación de indicadores afectados, elemento de tema antiguo y elemento de tema nuevo.
-- Ej. Se pone en  /indicators/etc/helpers/ISTACNORMA-689-actualizacion-esquema-temas-v3/indicadores.csv y con esa información se rellena script  /indicators/etc/helpers/ISTACNORMA-689-actualizacion-esquema-temas-v3/01_create_temp_mig_category_element.sql
--los valores del insert "INSERT INTO temp_mig_category_element"

--Paso 1. Ejecutar los 2 scripts de la carpeta helpers /indicators/etc/helpers/ISTACNORMA-689-actualizacion-esquema-temas-v3 en la base de datos de indicadores_bd
-- /indicators/etc/helpers/ISTACNORMA-689-actualizacion-esquema-temas-v3/01_create_temp_mig_category_element.sql


--Paso 2. Ejecutar el primer CREATE TABLE del script /indicators/etc/helpers/ISTACNORMA-689-actualizacion-esquema-temas-v3/01_create_temp_mig_category_element.sql 
--en la base de datos de structural_resources_bd -> tabla temp_category_element

-- Paso 3 BD STRUCTURAL_RESOURCES_BD Obtener información necesaria del esquema de temas por defecto. Para ello ejecutar en SRM
-- el script /indicators/etc/helpers/ISTACNORMA-689-actualizacion-esquema-temas-v3/03_insert_temp_category_element_from_srm_bd.sql

-- Paso 4. Exportar los datos de la tabla "temp_category_element" a CSV. Para ello botón derecho sobre la tabla "Export data-> CSV"

-- Paso 5. Importar a la bd indicators_bd el CSV obtenido en el paso anterior en la tabla temp_category_element de la base de datos de structural_resources_srm

-- Paso 6. Borrar la tabla temp_category_element de la base de datos de srm
drop table temp_category_element;

-- A PARTIR DE AHORA TODO EN BD INDICATORS_BD

-- Paso 7 Asegurarse de que todos los elementos de tema de la tabla temp_mig_category_element.new_category_element están entre los valores traídos de SRM en la tabla temp_category_element
--La siguiente consulta debe devolver 0 filas. Si devuelve alguna, ese código falta en temp_category_element y hay que añadirlo antes de ejecutar el script de migración.  
SELECT DISTINCT new_category_element
  FROM   temp_mig_category_element
  WHERE  new_category_element NOT IN (SELECT code FROM temp_category_element);

-- Paso 8. Copia de seguridad de la asignación actual
-- Paso 8.1 Ejecutar el script --/indicators/etc/helpers/ISTACNORMA-689-actualizacion-esquema-temas-v3/05_select_backup_current_category_element.sql
-- Paso 8.2 Guardar los resultados en un archivo sql para tenerlos de referencia de lo que había antes.

-- Paso 9 Generar scripts de actualización de indicadores en el srm con el nuevo elemento de tema
--Ejecutar el script  /indicators/etc/helpers/ISTACNORMA-689-actualizacion-esquema-temas-v3/02_generate_migration_sql

-- Paso 10 Si todo fue bien ejecutar el resultado del script anterior en la bd del srm.

-- Paso 11. Comprobar una vez terminado el proceso que, para cada indicador de temp_mig_category_element su elemento de tema indicado en new_category_element ha quedado asignado al indicador. 
-- La primera consulta devuelve una fila por indicador afectado con el resultado de la comprobación.
-- La segunda consulta solo devuelve incidencias. Debe devolver 0 filas.

SELECT
    m.indicator_code,
    m.actual_category_element,
    m.new_category_element,
    count(iv.id) AS indicator_versions,
    count(CASE WHEN ei.code = m.new_category_element THEN 1 END) AS indicator_versions_ok,
    string_agg(DISTINCT COALESCE(ei.code, '[null]'), ', ' ORDER BY COALESCE(ei.code, '[null]')) AS current_category_elements,
    CASE
        WHEN count(iv.id) > 0
         AND count(CASE WHEN ei.code = m.new_category_element THEN 1 END) = count(iv.id) THEN 'OK'
        ELSE 'ERROR'
    END AS migration_result
FROM temp_mig_category_element m
LEFT JOIN tb_indicators i
    ON i.code = m.indicator_code
LEFT JOIN tb_indicators_versions iv
    ON iv.indicator_fk = i.id
LEFT JOIN tb_external_items ei
    ON ei.id = iv.category_element_fk
GROUP BY
    m.indicator_code,
    m.actual_category_element,
    m.new_category_element
ORDER BY
    migration_result,
    m.indicator_code;

SELECT
    m.indicator_code,
    m.actual_category_element,
    m.new_category_element,
    iv.id AS indicator_version_id,
    ei.code AS current_category_element,
    ei.urn AS current_category_element_urn
FROM temp_mig_category_element m
LEFT JOIN tb_indicators i
    ON i.code = m.indicator_code
LEFT JOIN tb_indicators_versions iv
    ON iv.indicator_fk = i.id
LEFT JOIN tb_external_items ei
    ON ei.id = iv.category_element_fk
WHERE i.id IS NULL
   OR iv.id IS NULL
   OR ei.id IS NULL
   OR ei.code <> m.new_category_element
ORDER BY
    m.indicator_code,
    iv.id;

-- Paso 12. Ejecutar el script de limpieza  que borra las tablas de adecuación
--/indicators/etc/helpers/ISTACNORMA-689-actualizacion-esquema-temas-v3/04_cleanup_temp_tables.sql

-- Paso 13 Desde la app de Indicadores, pestaña Indicadores ejecutar acción "Actualizar caché de temas"


