-- ---------------------------------------------------------------------------------------------------
-- ISTACNORMA-689 - Backup of current category element assignment per affected indicator
--
-- Purpose:
--   Obtain the current category element used by each affected indicator before running the migration,
--   so it can be restored if rollback is needed.
--
-- Output columns:
--   - indicator_code               : indicator code in TB_INDICATORS
--   - current_category_element     : current category element code in TB_EXTERNAL_ITEMS
--   - current_external_item_id     : current TB_EXTERNAL_ITEMS.ID referenced by the indicator versions
--   - indicator_version_id         : TB_INDICATORS_VERSIONS.ID
-- ---------------------------------------------------------------------------------------------------

SELECT
    m.indicator_code,
    ei.code AS current_category_element,
    ei.id AS current_external_item_id,
    iv.id AS indicator_version_id
FROM temp_mig_category_element m
LEFT JOIN tb_indicators i
    ON i.code = m.indicator_code
LEFT JOIN tb_indicators_versions iv
    ON iv.indicator_fk = i.id
LEFT JOIN tb_external_items ei
    ON ei.id = iv.category_element_fk
ORDER BY
    m.indicator_code,
    iv.id;
