-- --------------------------------------------------------------------------------------------------
-- EDATOS-5608 - Añadir soporte a atributos a nivel de dimensión y de dataset para los indicadores (corrección)
--
-- Índices para acelerar DatasetRepositoriesServiceFacade.findAttributesInstances(datasetId), usado para
-- calcular la rama "dimensions" del metadato de atributo. La consulta hace:
--   SELECT ... FROM TB_ATTRIBUTES a LEFT JOIN TB_ATTRIBUTE_DIMENSIONS d ON d.ATTRIBUTE_FK = a.ID
--   WHERE a.DATASET_FK = :datasetIdDatabase
-- y ninguna de las dos columnas (DATASET_FK, ATTRIBUTE_FK) tenía índice hasta ahora, a diferencia de
-- otras foreign keys de estas mismas tablas (p.ej. VALUE_FK, ya indexada en 20250730_create_indexes.sql).
-- --------------------------------------------------------------------------------------------------

CREATE INDEX idx_tb_attributes_dataset_fk ON tb_attributes (dataset_fk);
CREATE INDEX idx_tb_attribute_dimensions_attribute_fk ON tb_attribute_dimensions (attribute_fk);

commit;
