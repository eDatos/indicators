-- ---------------------------------------------------------------------------------------------------
-- ISTACNORMA-689 - Actualización al nuevo esquema de temas v3.0 en indicadores
--
-- Script 3 of 3: Drops all temporary tables used during the migration.
--                Run this only after verifying the migration results are correct.
-- ---------------------------------------------------------------------------------------------------

DROP TABLE IF EXISTS temp_new_ext_item_map;
DROP TABLE IF EXISTS temp_mig_category_element;
DROP TABLE IF EXISTS temp_category_element;
