-- ---------------------------------------------------------------------------------------------------
-- ISTACNORMA-689 - Actualización al nuevo esquema de temas v3.0 en indicadores
--
-- Script 1 of 3: Creates the migration mapping table and the SRM data table.
--
-- temp_mig_category_element columns:
--   indicator_code          : indicator code in TB_INDICATORS
--   actual_category_element : current category element code (scheme v1.0/v2.0)
--   actual_category_code    : current category code path (scheme v1.0/v2.0)
--   new_category_element    : new category element code to assign (scheme v3.0)
--
-- temp_category_element columns:
--   category_code           : parent category code
--   category_element_urn    : URN of the category element (maps to TB_EXTERNAL_ITEMS.URN)
--   code                    : category element code (maps to TB_EXTERNAL_ITEMS.CODE)
--   category_urn            : URN of the parent category
--   code_nested             : nested code (maps to TB_EXTERNAL_ITEMS.CODE_NESTED)
--   uri                     : URI (maps to TB_EXTERNAL_ITEMS.URI)
--   urn_provider            : provider URN (maps to TB_EXTERNAL_ITEMS.URN_PROVIDER)
--   management_app_url      : management app URL (maps to TB_EXTERNAL_ITEMS.MANAGEMENT_APP_URL)
--   version                 : SRM version (not used in migration, VERSION is fixed to 0)
--   label_es                : Spanish label
--   label_ca                : Catalan label (not used for ISTAC)
--   label_en                : English label
--   type                    : external item type (maps to TB_EXTERNAL_ITEMS.TYPE)
-- ---------------------------------------------------------------------------------------------------

-- -----------------------------------------------------------------------
-- SRM data table: populate this with data from the new category scheme v3.0
-- before running script 02.
-- -----------------------------------------------------------------------
CREATE TABLE temp_category_element (
    category_code        VARCHAR(255)  NOT NULL,
    category_element_urn VARCHAR(255)  NOT NULL,
    code                 VARCHAR(255)  NOT NULL,
    category_urn         VARCHAR(4000),
    code_nested          VARCHAR(255),
    uri                  VARCHAR(4000),
    urn_provider         VARCHAR(4000),
    management_app_url   VARCHAR(4000),
    version              BIGINT        NOT NULL,
    label_es             VARCHAR(4000),
    label_ca             VARCHAR(4000),
    label_en             VARCHAR(4000),
    type                 VARCHAR(255)  NOT NULL
);

-- -----------------------------------------------------------------------
-- Migration mapping table
-- -----------------------------------------------------------------------
CREATE TABLE temp_mig_category_element (
    indicator_code          VARCHAR(255) NOT NULL,
    actual_category_element VARCHAR(255),
    actual_category_code    VARCHAR(255),
    new_category_element    VARCHAR(255) NOT NULL,
    CONSTRAINT pk_temp_mig_category_element PRIMARY KEY (indicator_code)
);

INSERT INTO temp_mig_category_element (indicator_code, actual_category_element, actual_category_code, new_category_element) VALUES
    ('CAZA_LICENCIAS',                                              'AGRICULTURA_GANADERIA_PESCA_CAZA',  '0600000.0610000',          'CAZA_SELVICULTURA_NIVEL_2'),
    ('CEMENTO_VENTAS',                                             'CONSTRUCCION_VIVIENDA',             '0700000.0720000',          'EDIFICIOS_VIVIENDAS_NIVEL_2'),
    ('COMERCIO_EXTERIOR_DEFICIT_COMERCIAL',                        'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('COMERCIO_EXTERIOR_EXPORTACIONES_PESO',                       'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('COMERCIO_EXTERIOR_EXPORTACIONES_PESO_AGRICOLAS',             'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('COMERCIO_EXTERIOR_EXPORTACIONES_VALOR',                      'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('COMERCIO_EXTERIOR_EXPORTACIONES_VALOR_AGRICOLAS',            'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('COMERCIO_EXTERIOR_IMPORTACIONES_PESO',                       'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('COMERCIO_EXTERIOR_IMPORTACIONES_PESO_AGRICOLAS',             'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('COMERCIO_EXTERIOR_IMPORTACIONES_VALOR',                      'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('COMERCIO_EXTERIOR_IMPORTACIONES_VALOR_AGRICOLAS',            'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('COMERCIO_EXTERIOR_TASA_COBERTURA',                           'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('EMPLEO_REGISTRADO_AYUNTAMIENTOS',                            'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('EMPLEO_REGISTRADO_AYUNTAMIENTOS_HAB',                        'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('EMPLEO_REGISTRADO_CABILDOS',                                 'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('EMPLEO_REGISTRADO_CABILDOS_HAB',                             'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('ENERGIA_ELECTRICA_DISPONIBLE',                               'INDUSTRIA_ENERGIA_AGUA',            '0700000.0710000',          'INDUSTRIA_ARTESANIA'),
    ('ENP',                                                        'BIODIVERSIDAD_PROTECCION_AMBIENTAL','0100000.0120000.0120060',  'COBERTURA_TERRESTRE_ECOSISTEMAS_BIODIVERSIDAD'),
    ('ENP_PPNN_VISITANTES',                                        'BIODIVERSIDAD_PROTECCION_AMBIENTAL','0100000.0120000.0120060',  'COBERTURA_TERRESTRE_ECOSISTEMAS_BIODIVERSIDAD'),
    ('ENP_SUPERFICIE',                                             'BIODIVERSIDAD_PROTECCION_AMBIENTAL','0100000.0120000.0120060',  'COBERTURA_TERRESTRE_ECOSISTEMAS_BIODIVERSIDAD'),
    ('GANADO_BOVINO',                                              'AGRICULTURA_GANADERIA_PESCA_CAZA',  '0600000.0610000',          'AGRICULTURA_GANADERIA'),
    ('GANADO_CAPRINO',                                             'AGRICULTURA_GANADERIA_PESCA_CAZA',  '0600000.0610000',          'AGRICULTURA_GANADERIA'),
    ('GANADO_OVINO',                                               'AGRICULTURA_GANADERIA_PESCA_CAZA',  '0600000.0610000',          'AGRICULTURA_GANADERIA'),
    ('GANADO_PORCINO',                                             'AGRICULTURA_GANADERIA_PESCA_CAZA',  '0600000.0610000',          'AGRICULTURA_GANADERIA'),
    ('IASS_CIFRA_NEGOCIO',                                         'SECTOR_SERVICIOS',                  '0800000',                  'TURISMO_COMERCIO_TRANSPORTE_OTROS_SERVICIOS'),
    ('IASS_CIFRA_NEGOCIO_CA',                                      'SECTOR_SERVICIOS',                  '0800000',                  'TURISMO_COMERCIO_TRANSPORTE_OTROS_SERVICIOS'),
    ('IASS_CIFRA_NEGOCIO_HOSTELERIA',                              'SECTOR_SERVICIOS',                  '0800000',                  'TURISMO_COMERCIO_TRANSPORTE_OTROS_SERVICIOS'),
    ('IASS_CIFRA_NEGOCIO_SCA',                                     'SECTOR_SERVICIOS',                  '0800000',                  'TURISMO_COMERCIO_TRANSPORTE_OTROS_SERVICIOS'),
    ('IASS_OCUPACION',                                             'SECTOR_SERVICIOS',                  '0800000',                  'TURISMO_COMERCIO_TRANSPORTE_OTROS_SERVICIOS'),
    ('IASS_OCUPACION_HOSTELERIA',                                  'SECTOR_SERVICIOS',                  '0800000',                  'TURISMO_COMERCIO_TRANSPORTE_OTROS_SERVICIOS'),
    ('ICC',                                                        'PRECIOS_CONSUMO_INVERSION',         '0400000.0420000',          'PRECIOS_COSTES_INVERSION'),
    ('ICM_CIFRA_NEGOCIO_CONSTANTES',                               'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('ICM_CIFRA_NEGOCIO_CONSTANTES_CA',                            'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('ICM_CIFRA_NEGOCIO_CONSTANTES_SCA',                           'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('ICM_CIFRA_NEGOCIO_CORRIENTES',                               'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('ICM_OCUPACION',                                              'COMERCIO',                          '0800000.0810000',          'COMERCIO_CONSUMO'),
    ('ICN',                                                        'INDUSTRIA_ENERGIA_AGUA',            '0700000.0710000',          'INDUSTRIA_ARTESANIA'),
    ('ICN_CA',                                                     'INDUSTRIA_ENERGIA_AGUA',            '0700000.0710000',          'INDUSTRIA_ARTESANIA'),
    ('ICN_SCA',                                                    'INDUSTRIA_ENERGIA_AGUA',            '0700000.0710000',          'INDUSTRIA_ARTESANIA'),
    ('IPC',                                                        'PRECIOS_CONSUMO_INVERSION',         '0400000.0420000',          'PRECIOS_COSTES_INVERSION'),
    ('IPC_SUBYACENTE',                                             'PRECIOS_CONSUMO_INVERSION',         '0400000.0420000',          'PRECIOS_COSTES_INVERSION'),
    ('IPI',                                                        'INDUSTRIA_ENERGIA_AGUA',            '0700000.0710000',          'INDUSTRIA_ARTESANIA'),
    ('IPI_CA',                                                     'INDUSTRIA_ENERGIA_AGUA',            '0700000.0710000',          'INDUSTRIA_ARTESANIA'),
    ('IPI_SCA',                                                    'INDUSTRIA_ENERGIA_AGUA',            '0700000.0710000',          'INDUSTRIA_ARTESANIA'),
    ('IPRI',                                                       'INDUSTRIA_ENERGIA_AGUA',            '0700000.0710000',          'INDUSTRIA_ARTESANIA'),
    ('LICITACION_OFICIAL',                                         'CONSTRUCCION_VIVIENDA',             '0700000.0720000',          'CONSTRUCCION'),
    ('LICITACION_OFICIAL_EDIFICACION',                             'CONSTRUCCION_VIVIENDA',             '0700000.0720000',          'CONSTRUCCION'),
    ('LICITACION_OFICIAL_INGENIERIA_CIVIL',                        'CONSTRUCCION_VIVIENDA',             '0700000.0720000',          'CONSTRUCCION'),
    ('POLICIA_LOCAL_EFECTIVOS',                                    'JUSTICIA_SEGURIDAD',                '0300000.0360000',          'JUSTICIA_SEGURIDAD_CIUDADANA'),
    ('POLICIA_LOCAL_EFECTIVOS_HABITANTE',                          'JUSTICIA_SEGURIDAD',                '0300000.0360000',          'JUSTICIA_SEGURIDAD_CIUDADANA'),
    ('PRESUPUESTO_AYUNTAMIENTOS_LIQUIDADO_GASTO_HABITANTE',        'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('PRESUPUESTO_AYUNTAMIENTOS_LIQUIDADO_INGRESO_FISCAL_HABITANTE','ADMINISTRACION_PUBLICA_NIVEL_2',   '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('PRESUPUESTO_AYUNTAMIENTOS_LIQUIDADO_INGRESO_HABITANTE',      'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('PRESUPUESTO_CABILDOS_LIQUIDADO_GASTO_HABITANTE',             'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('PRESUPUESTO_CABILDOS_LIQUIDADO_INGRESO_FISCAL_HABITANTE',    'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('PRESUPUESTO_CABILDOS_LIQUIDADO_INGRESO_HABITANTE',           'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('SUPERFICIE_CULTIVO',                                         'AGRICULTURA_GANADERIA_PESCA_CAZA',  '0600000.0610000',          'AGRICULTURA_GANADERIA'),
    ('SUPERFICIE_CULTIVO_HERBACEOS',                               'AGRICULTURA_GANADERIA_PESCA_CAZA',  '0600000.0610000',          'AGRICULTURA_GANADERIA'),
    ('SUPERFICIE_CULTIVO_LENOSOS',                                 'AGRICULTURA_GANADERIA_PESCA_CAZA',  '0600000.0610000',          'AGRICULTURA_GANADERIA'),
    ('SUPERFICIE_CULTIVO_REGADIO',                                 'AGRICULTURA_GANADERIA_PESCA_CAZA',  '0600000.0610000',          'AGRICULTURA_GANADERIA'),
    ('SUPERFICIE_CULTIVO_SECANO',                                  'AGRICULTURA_GANADERIA_PESCA_CAZA',  '0600000.0610000',          'AGRICULTURA_GANADERIA'),
    ('TRIBUTO_ESTADO_RECAUDACION_LIQUIDA_ACUMULADO',               'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('TRIBUTO_IBI_CUOTA_LIQUIDA_RUSTICO',                          'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('TRIBUTO_IBI_CUOTA_LIQUIDA_URBANO',                           'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('TRIBUTO_IBI_TIPO_GRAVAMEN_RUSTICO',                          'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('TRIBUTO_IBI_TIPO_GRAVAMEN_URBANO',                           'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('TRIBUTO_IGIC_RECAUDACION_LIQUIDA',                           'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('TRIBUTO_IGIC_RECAUDACION_LIQUIDA_DEFLACTADO',                'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('TRIBUTO_IRPF_BASE_IMPONIBLE_DECLARANTE',                     'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('TRIBUTO_IRPF_RENTA_BRUTA_DECLARANTE',                        'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('TRIBUTO_IRPF_RENTA_DISPONIBLE_DECLARANTE',                   'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('TRIBUTO_REF_RECAUDACION_LIQUIDA_ACUMULADO',                  'ADMINISTRACION_PUBLICA_NIVEL_2',    '0900000.0910000',          'ACTIVIDAD_SECTOR_PUBLICO'),
    ('VISADOS_OBRA_VIVIENDAS',                                     'CONSTRUCCION_VIVIENDA',             '0700000.0720000',          'CONSTRUCCION'),
    ('VISADOS_OBRA_VIVIENDAS_NUEVAS',                              'CONSTRUCCION_VIVIENDA',             '0700000.0720000',          'CONSTRUCCION'),
    ('VIVIENDA_LIBRE_PRECIO_M2',                                   'CONSTRUCCION_VIVIENDA',             '0700000.0720000',          'CONSTRUCCION'),
    ('VIVIENDA_PROTEGIDA_PRECIO_M2',                               'CONSTRUCCION_VIVIENDA',             '0700000.0720000',          'CONSTRUCCION')
ON CONFLICT DO NOTHING;

