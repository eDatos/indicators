-- Input: exact URN of the category scheme version
-- Example:
--   urn:sdmx:org.sdmx.infomodel.categoryscheme.CategoryScheme=ISTAC:TEMAS_CANARIAS(02.000)

TRUNCATE TABLE temp_category_element;


--ATENCIÓN Poner  en WHERE cs_aa.urn = 'urn:sdmx:org.sdmx.infomodel.categoryscheme.CategoryScheme=ISTAC:TEMAS_CANARIAS(03.000)' la versión de TEMAS CANARIAS que corresponde según indique
--el equipo de auditoría.

INSERT INTO temp_category_element (
    category_code,
    category_element_urn,
    code,
    category_urn,
    code_nested,
    uri,
    urn_provider,
    management_app_url,
    version,
    label_es,
    label_ca,
    label_en,
    type
)
SELECT
    cat_aa.code AS category_code,
    ce_aa.urn AS category_element_urn,
    ce_aa.code AS code,
    cat_aa.urn AS category_urn,
    cat_aa.code_full AS code_nested,
    '/latest/categoryelements/' || ce_aa.code AS uri,
    ce_aa.urn_provider AS urn_provider,
    '/#structuralResources/categoryElement;id=' || ce_aa.code AS management_app_url,
    0 AS version,
    (
        SELECT ls.label
        FROM tb_localised_strings ls
        WHERE ls.international_string_fk = ce_re.short_name_fk
          AND ls.locale = 'es'
    ) AS label_es,
    (
        SELECT ls.label
        FROM tb_localised_strings ls
        WHERE ls.international_string_fk = ce_re.short_name_fk
          AND ls.locale = 'ca'
    ) AS label_ca,
    (
        SELECT ls.label
        FROM tb_localised_strings ls
        WHERE ls.international_string_fk = ce_re.short_name_fk
          AND ls.locale = 'en'
    ) AS label_en,
    'structuralResources#categoryElement' AS type
FROM tb_annotable_artefacts cs_aa
JOIN tb_item_schemes_versions isv
    ON isv.maintainable_artefact_fk = cs_aa.id
JOIN tb_categories c
    ON c.item_scheme_version_fk = isv.id
JOIN tb_annotable_artefacts cat_aa
    ON cat_aa.id = c.nameable_artefact_fk
JOIN tb_m_categories mc
    ON mc.tb_categories = c.id
JOIN tb_resource_elements ce_re
    ON ce_re.id = mc.category_element_fk
JOIN tb_annotable_artefacts ce_aa
    ON ce_aa.id = ce_re.identifiable_artefact_fk
WHERE cs_aa.urn = 'urn:sdmx:org.sdmx.infomodel.categoryscheme.CategoryScheme=ISTAC:TEMAS_CANARIAS(03.000)'
  AND mc.category_element_fk IS NOT NULL
ORDER BY cat_aa.code_full, cat_aa.code, ce_aa.code;

