-- ---------------------------------------------------------------------------------------------------
-- ISTACNORMA-689 - Actualización al nuevo esquema de temas v3.0 en indicadores
--
-- Script 2 of 3: Generates the SQL statements to migrate CATEGORY_ELEMENT_FK.
--
-- Prerequisites:
--   - temp_mig_category_element must be populated (run 01_create_temp_mig_category_element.sql)
--   - temp_category_element must be populated with SRM data for the new category scheme v3.0
--
-- How to use:
--   1. Execute this SELECT. It produces one row of SQL text per indicator.
--   2. Review the generated output.
--   3. Copy the generated statements and execute them in a transaction.
--
-- PRE-CHECK: Run this before executing. Must return 0 rows.
--   SELECT DISTINCT m.new_category_element
--   FROM   temp_mig_category_element m
--   WHERE  NOT EXISTS (
--              SELECT 1 FROM temp_category_element tce WHERE tce.code = m.new_category_element
--          );
-- ---------------------------------------------------------------------------------------------------

SELECT
    '-- ' || m.indicator_code || ' -> ' || tce.code                                                                                                                                               || chr(10) ||
    'INSERT INTO TB_INTERNATIONAL_STRINGS (ID, VERSION) VALUES (nextval(''SEQ_I18NSTRS''), 1);'                                                                                                   || chr(10) ||
    'INSERT INTO TB_LOCALISED_STRINGS (ID, LABEL, LOCALE, INTERNATIONAL_STRING_FK, VERSION) VALUES (nextval(''SEQ_L10NSTRS''), ''' || replace(COALESCE(tce.label_es, tce.label_en, tce.code), '''', '''''') || ''', ''es'', currval(''SEQ_I18NSTRS''), 1);' || chr(10) ||
    'INSERT INTO TB_LOCALISED_STRINGS (ID, LABEL, LOCALE, INTERNATIONAL_STRING_FK, VERSION) VALUES (nextval(''SEQ_L10NSTRS''), ''' || replace(COALESCE(tce.label_en, tce.label_es, tce.code), '''', '''''') || ''', ''en'', currval(''SEQ_I18NSTRS''), 1);' || chr(10) ||
    'INSERT INTO TB_EXTERNAL_ITEMS (ID, CODE, CODE_NESTED, URI, URN, URN_PROVIDER, MANAGEMENT_APP_URL, VERSION, TITLE_FK, TYPE) VALUES ('                                                         ||
        'nextval(''SEQ_EXTERNAL_ITEMS''), '                                                                                                                                                       ||
        '''' || tce.code || ''', '                                                                                                                                                                ||
        'NULL, '                                                                                                                                                                                   ||
        '''' || tce.uri                        || ''', '                                                                                                                                          ||
        '''' || tce.category_element_urn       || ''', '                                                                                                                                          ||
        COALESCE('''' || tce.urn_provider      || '''', 'NULL') || ', '                                                                                                                           ||
        COALESCE('''' || tce.management_app_url || '''', 'NULL') || ', '                                                                                                                          ||
        '0, currval(''SEQ_I18NSTRS''), ''' || tce.type || ''');'                                                                                                                                  || chr(10) ||
    'UPDATE TB_INDICATORS_VERSIONS SET CATEGORY_ELEMENT_FK = currval(''SEQ_EXTERNAL_ITEMS'') WHERE INDICATOR_FK IN (SELECT ID FROM TB_INDICATORS WHERE CODE = ''' ||
        replace(m.indicator_code, '''', '''''') ||
    ''');'                                                                                                                                                                                         || chr(10)
FROM  temp_mig_category_element  m
JOIN  temp_category_element      tce ON tce.code = m.new_category_element
ORDER BY
    m.indicator_code,
    tce.code;
