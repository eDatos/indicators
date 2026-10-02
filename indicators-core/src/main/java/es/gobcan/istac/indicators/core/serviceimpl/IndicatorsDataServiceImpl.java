package es.gobcan.istac.indicators.core.serviceimpl;

import static es.gobcan.istac.indicators.core.constants.IndicatorsConstants.DATASET_REPOSITORY_LOCALE;

import java.io.IOException;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.apache.avro.specific.SpecificRecordBase;
import org.apache.commons.lang.StringUtils;
import org.apache.cxf.jaxrs.client.JAXRSClientFactory;
import org.codehaus.jackson.map.ObjectMapper;
import org.codehaus.jackson.type.TypeReference;
import org.fornax.cartridges.sculptor.framework.accessapi.ConditionalCriteria;
import org.fornax.cartridges.sculptor.framework.domain.PagingParameter;
import org.fornax.cartridges.sculptor.framework.errorhandling.ApplicationException;
import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.joda.time.DateTime;
import org.joda.time.format.DateTimeFormat;
import org.siemac.metamac.core.common.ent.domain.InternationalString;
import org.siemac.metamac.core.common.enume.domain.IstacTimeGranularityEnum;
import org.siemac.metamac.core.common.enume.domain.VersionTypeEnum;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.core.common.exception.MetamacExceptionItem;
import org.siemac.metamac.core.common.util.ApplicationContextProvider;
import org.siemac.metamac.core.common.util.shared.UrnUtils;
import org.siemac.metamac.rest.statistical_operations_internal.v1_0.domain.Operation;
import org.siemac.metamac.rest.statistical_resources.v1_0.domain.Dataset;
import org.siemac.metamac.rest.statistical_resources.v1_0.domain.Query;
import org.siemac.metamac.rest.structural_resources_internal.v1_0.domain.Codelist;
import org.siemac.metamac.statistical.resources.core.stream.messages.DatasetVersionAvro;
import org.siemac.metamac.statistical.resources.core.stream.messages.QueryVersionAvro;
import org.siemac.metamac.statistical_operations.rest.internal.v1_0.service.StatisticalOperationsRestInternalFacadeV10;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import es.gobcan.istac.edatos.dataset.repository.domain.AttributeAttachmentLevelEnum;
import es.gobcan.istac.edatos.dataset.repository.dto.AttributeDto;
import es.gobcan.istac.edatos.dataset.repository.dto.AttributeInstanceDto;
import es.gobcan.istac.edatos.dataset.repository.dto.AttributeInstanceObservationDto;
import es.gobcan.istac.edatos.dataset.repository.dto.CodeDimensionDto;
import es.gobcan.istac.edatos.dataset.repository.dto.ConditionDimensionDto;
import es.gobcan.istac.edatos.dataset.repository.dto.DatasetRepositoryDto;
import es.gobcan.istac.edatos.dataset.repository.dto.DimensionDto;
import es.gobcan.istac.edatos.dataset.repository.dto.LocalisedStringDto;
import es.gobcan.istac.edatos.dataset.repository.dto.ObservationDto;
import es.gobcan.istac.edatos.dataset.repository.dto.ObservationExtendedDto;
import es.gobcan.istac.edatos.dataset.repository.service.DatasetRepositoriesServiceFacade;
import es.gobcan.istac.edatos.dataset.repository.util.DtoUtils;
import es.gobcan.istac.indicators.core.conf.IndicatorsConfigurationService;
import es.gobcan.istac.indicators.core.constants.IndicatorsConstants;
import es.gobcan.istac.indicators.core.domain.Data;
import es.gobcan.istac.indicators.core.domain.DataContent;
import es.gobcan.istac.indicators.core.domain.DataSource;
import es.gobcan.istac.indicators.core.domain.DataSourceAttributeMetadata;
import es.gobcan.istac.indicators.core.domain.DataSourceVariable;
import es.gobcan.istac.indicators.core.domain.DataStructure;
import es.gobcan.istac.indicators.core.domain.GeographicalValue;
import es.gobcan.istac.indicators.core.domain.Indicator;
import es.gobcan.istac.indicators.core.domain.IndicatorInstance;
import es.gobcan.istac.indicators.core.domain.IndicatorInstanceLastValue;
import es.gobcan.istac.indicators.core.domain.IndicatorInstanceLastValueCache;
import es.gobcan.istac.indicators.core.domain.IndicatorVersion;
import es.gobcan.istac.indicators.core.domain.IndicatorVersionGeoCoverage;
import es.gobcan.istac.indicators.core.domain.IndicatorVersionLastValue;
import es.gobcan.istac.indicators.core.domain.IndicatorVersionLastValueCache;
import es.gobcan.istac.indicators.core.domain.IndicatorVersionMeasureCoverage;
import es.gobcan.istac.indicators.core.domain.IndicatorVersionProperties;
import es.gobcan.istac.indicators.core.domain.IndicatorVersionTimeCoverage;
import es.gobcan.istac.indicators.core.domain.IndicatorsSystemVersion;
import es.gobcan.istac.indicators.core.domain.MeasureValue;
import es.gobcan.istac.indicators.core.domain.Quantity;
import es.gobcan.istac.indicators.core.domain.TimeValue;
import es.gobcan.istac.indicators.core.domain.Translation;
import es.gobcan.istac.indicators.core.domain.UnitMultiplier;
import es.gobcan.istac.indicators.core.domain.jsonstat.JsonStatData;
import es.gobcan.istac.indicators.core.dto.DataSourceDto;
import es.gobcan.istac.indicators.core.enume.domain.IndicatorDataAttributeTypeEnum;
import es.gobcan.istac.indicators.core.enume.domain.IndicatorDataDimensionTypeEnum;
import es.gobcan.istac.indicators.core.enume.domain.IndicatorProcStatusEnum;
import es.gobcan.istac.indicators.core.enume.domain.MeasureDimensionTypeEnum;
import es.gobcan.istac.indicators.core.enume.domain.QueryEnvironmentEnum;
import es.gobcan.istac.indicators.core.enume.domain.RateDerivationMethodTypeEnum;
import es.gobcan.istac.indicators.core.enume.domain.RateDerivationRoundingEnum;
import es.gobcan.istac.indicators.core.error.ServiceExceptionParameters;
import es.gobcan.istac.indicators.core.error.ServiceExceptionType;
import es.gobcan.istac.indicators.core.error.utils.TranslateExceptionUtils;
import es.gobcan.istac.indicators.core.mapper.InternationalString2InternationalStringMapper;
import es.gobcan.istac.indicators.core.mapper.KafkaMapper;
import es.gobcan.istac.indicators.core.service.NoticesRestInternalService;
import es.gobcan.istac.indicators.core.service.SrmRestInternalService;
import es.gobcan.istac.indicators.core.service.StatisticalResoucesRestExternalService;
import es.gobcan.istac.indicators.core.serviceapi.DsplExporterService;
import es.gobcan.istac.indicators.core.serviceimpl.util.CommonMetamacUtils;
import es.gobcan.istac.indicators.core.serviceimpl.util.DataOperation;
import es.gobcan.istac.indicators.core.serviceimpl.util.DataSourceCompatibilityChecker;
import es.gobcan.istac.indicators.core.serviceimpl.util.DatasetMetamacUtils;
import es.gobcan.istac.indicators.core.serviceimpl.util.DimensionFilterUtils;
import es.gobcan.istac.indicators.core.serviceimpl.util.GpeUtils;
import es.gobcan.istac.indicators.core.serviceimpl.util.IndicatorsServicesUtils;
import es.gobcan.istac.indicators.core.serviceimpl.util.InvocationValidator;
import es.gobcan.istac.indicators.core.serviceimpl.util.JsonStatUtils;
import es.gobcan.istac.indicators.core.serviceimpl.util.MetamacTimeUtils;
import es.gobcan.istac.indicators.core.serviceimpl.util.QueryMetamacUtils;
import es.gobcan.istac.indicators.core.serviceimpl.util.ServiceUtils;
import es.gobcan.istac.indicators.core.serviceimpl.util.TimeVariableUtils;
import es.gobcan.istac.indicators.core.util.DsdProcessor;
import es.gobcan.istac.indicators.core.util.IndicatorsVersionUtils;
import es.gobcan.istac.indicators.core.util.LastUpdateUtils;
import es.gobcan.istac.indicators.core.vo.GeographicalCodeVO;
import es.gobcan.istac.indicators.core.vo.IndicatorObservationsExtendedVO;
import es.gobcan.istac.indicators.core.vo.IndicatorObservationsVO;
import es.gobcan.istac.indicators.core.vo.IndicatorsDataFilterVO;
import es.gobcan.istac.indicators.core.vo.IndicatorsDataGeoDimensionFilterVO;
import es.gobcan.istac.indicators.core.vo.IndicatorsDataMeasureDimensionFilterVO;
import es.gobcan.istac.indicators.core.vo.IndicatorsDataTimeDimensionFilterVO;
import es.ibestat.jaxi.stream.messages.DatasetAvro;

/**
 * Implementation of IndicatorsDataService.
 */
@Service("indicatorsDataService")
public class IndicatorsDataServiceImpl extends IndicatorsDataServiceImplBase {

    @Autowired
    private IndicatorsConfigurationService                configurationService;

    @Autowired
    private DsplExporterService                           dsplExporterService;

    @Autowired
    private StatisticalResoucesRestExternalService        statisticalResoucesRestExternalService;

    @Autowired
    private SrmRestInternalService                        srmRestInternalService;

    @Autowired
    private InternationalString2InternationalStringMapper internationalString2InternationalStringMapper;

    @Autowired
    private KafkaMapper                                   kafkaMapper;

    @Autowired
    @Qualifier("txManager")
    private PlatformTransactionManager                    platformTransactionManager;

    private static final Logger                           LOG                = LoggerFactory.getLogger(IndicatorsDataServiceImpl.class);

    private static final int                              MAX_LAST_UPDATE_PROPAGATION_ATTEMPTS = 3;

    public static final String                            GEO_DIMENSION      = IndicatorDataDimensionTypeEnum.GEOGRAPHICAL.name();
    public static final String                            TIME_DIMENSION     = IndicatorDataDimensionTypeEnum.TIME.name();
    public static final String                            MEASURE_DIMENSION  = IndicatorDataDimensionTypeEnum.MEASURE.name();
    public static final String                            CODE_ATTRIBUTE     = IndicatorDataAttributeTypeEnum.CODE.name();
    public static final String                            OBS_CONF_ATTRIBUTE = IndicatorDataAttributeTypeEnum.OBS_CONF.name();
    public static final Double                            ZERO_RANGE         = 1E-6;
    public static final int                               MAX_MEASURE_LENGTH = 50;

    private static final Map<String, String>              SPECIAL_STRING_MAPPING;

    static {
        SPECIAL_STRING_MAPPING = new HashMap<String, String>();
        SPECIAL_STRING_MAPPING.put("", "");
        SPECIAL_STRING_MAPPING.put("-", "");
        SPECIAL_STRING_MAPPING.put(IndicatorsConstants.DOT_1_NOT_APPLICABLE, "No procede");
        SPECIAL_STRING_MAPPING.put(IndicatorsConstants.DOT_2_UNAVAILABLE, "Dato no disponible");
        SPECIAL_STRING_MAPPING.put(IndicatorsConstants.DOT_3_HIDDEN_BY_IMPRECISION, "Dato oculto por impreciso o baja calidad");
        SPECIAL_STRING_MAPPING.put(IndicatorsConstants.DOT_4_HIDDEN_BY_SECRET, "Dato oculto por secreto estadístico");
        SPECIAL_STRING_MAPPING.put(IndicatorsConstants.DOT_5_INCLUDED_ELSEWHERE, "Dato incluido en otra categoría");
        SPECIAL_STRING_MAPPING.put(IndicatorsConstants.DOT_6_UNAVAILABLE_BY_HOLIDAYS, "Dato no disponible por vacaciones o festivos");
    }

    @Autowired
    private DatasetRepositoriesServiceFacade datasetRepositoriesServiceFacade;

    private final ObjectMapper               mapper = new ObjectMapper();

    public IndicatorsDataServiceImpl() {
    }

    @Override
    public DataStructure retrieveDataStructure(ServiceContext ctx, String uuid) throws MetamacException {
        // Validation
        InvocationValidator.checkRetrieveDataStructure(uuid, null);
        try {
            // Call jaxi for query structure
            String json = getIndicatorsDataProviderService().retrieveDataStructureJson(ctx, uuid);
            DataStructure dataStructure = jsonToDataStructure(json);

            Map<String, String> variableElementsByCodesOfCodelist = getVariableElementsIdByCodeOfCodelist();
            return GpeUtils.gpeDataStructureToDataStructure(dataStructure, variableElementsByCodesOfCodelist);

        } catch (Exception e) {
            if (e instanceof MetamacException) {
                throw (MetamacException) e;
            } else {
                throw new MetamacException(e, ServiceExceptionType.DATA_STRUCTURE_RETRIEVE_ERROR, uuid);
            }
        }
    }

    @Override
    public JsonStatData retrieveJsonStatData(ServiceContext ctx, String uuid) throws MetamacException {
        // Validation
        InvocationValidator.checkRetrieveJsonStatData(uuid, null);
        try {
            String json = getIndicatorsDataProviderService().retrieveJsonStat(ctx, uuid);
            JsonStatData jsonStatData = jsonToJsonStatData(json);
            LOG.debug("Retrieved JSON-stat object: {} ", jsonStatData);

            Map<String, String> variableElementsByCodesOfCodelist = getVariableElementsIdByCodeOfCodelist();
            JsonStatUtils.jsonStatDataToGeographicVariableElements(uuid, jsonStatData, variableElementsByCodesOfCodelist);

            return jsonStatData;

        } catch (Exception e) {
            LOG.error("Unexpected error occurred retrieving JSON-stat file {} : ", uuid, e);
            if (e instanceof MetamacException) {
                throw (MetamacException) e;
            } else {
                throw new MetamacException(e, ServiceExceptionType.JSON_STAT_RETRIEVE_ERROR, uuid);
            }
        }
    }

    @Override
    public List<MetamacExceptionItem> populateIndicatorData(ServiceContext ctx, String indicatorUuid) throws MetamacException {
        // Validation
        InvocationValidator.checkPopulateIndicatorData(indicatorUuid, null);

        Indicator indicator = getIndicatorRepository().retrieveIndicator(indicatorUuid);
        List<MetamacExceptionItem> exceptionItems = new ArrayList<MetamacExceptionItem>();

        // avoid populating archived
        if (indicator.getIsPublished()) {
            markIndicatorVersionNeedsUpdate(indicatorUuid, indicator.getDiffusionVersionNumber());
            try {
                indicator = populateIndicatorVersionData(ctx, indicatorUuid, indicator.getDiffusionVersionNumber());
            } catch (MetamacException e) {
                LOG.error("Error populating indicator " + indicatorUuid + " " + indicator.getDiffusionVersionNumber(), e);
                exceptionItems.addAll(TranslateExceptionUtils.translateMetamacException(ctx, e).getExceptionItems());
            }
        }
        if (indicator.getProductionVersionNumber() != null) {
            markIndicatorVersionNeedsUpdate(indicatorUuid, indicator.getProductionVersionNumber());
            try {
                populateIndicatorVersionData(ctx, indicatorUuid, indicator.getProductionVersionNumber());
            } catch (MetamacException e) {
                LOG.error("Error populating indicator " + indicatorUuid + " " + indicator.getProductionVersionNumber(), e);
                exceptionItems.addAll(TranslateExceptionUtils.translateMetamacException(ctx, e).getExceptionItems());
            }
        }

        return exceptionItems;
    }

    @Override
    public void planifyPopulateIndicatorData(ServiceContext ctx, String indicatorUuid, boolean sendNotifications) throws MetamacException {
        // Validation
        InvocationValidator.checkPlanifyPopulateIndicatorData(indicatorUuid, null);

        // Retrieve
        Indicator indicator = getIndicatorRepository().retrieveIndicator(indicatorUuid);

        // Check there are no tasks in progress for this indicator
        checkNotTasksInProgress(ctx, indicator.getUuid());

        getTaskService().planifyPopulationIndicatorData(ctx, indicatorUuid, sendNotifications);
    }

    private void checkNotTasksInProgress(ServiceContext ctx, String resourceId) throws MetamacException {
        IndicatorsServicesUtils.checkNotTasksInProgress(ctx, getTaskService(), resourceId);
    }

    @Override
    public Indicator populateIndicatorVersionData(ServiceContext ctx, String indicatorUuid, String indicatorVersionNumber) throws MetamacException {
        // Validation
        InvocationValidator.checkPopulateIndicatorVersionData(indicatorUuid, indicatorVersionNumber, null);

        IndicatorVersion indicatorVersion = getIndicatorVersionRepository().retrieveIndicatorVersion(indicatorUuid, indicatorVersionNumber);
        if (indicatorVersion == null) {
            throw new MetamacException(ServiceExceptionType.INDICATOR_VERSION_NOT_FOUND, indicatorUuid, indicatorVersionNumber);
        }
        return populateIndicatorVersionData(ctx, indicatorVersion);
    }

    // Used by IndicatorsUpdateJob's per-indicator loop: resolves by the version's own stable id
    // instead of (uuid, versionNumber). That pair can go stale mid-batch when an earlier item's
    // populate renumbers a sibling version (see changeDiffusionVersion below) while this job's
    // pending-list snapshot, loaded in an earlier and already-closed transaction, still holds the
    // old number.
    @Override
    public Indicator populateIndicatorVersionDataById(ServiceContext ctx, Long indicatorVersionId) throws MetamacException {
        IndicatorVersion indicatorVersion = getIndicatorVersionRepository().retrieveById(indicatorVersionId);
        if (indicatorVersion == null) {
            LOG.warn("populateIndicatorVersionDataById: indicator version {} no longer exists, skipping", indicatorVersionId);
            return null;
        }
        return populateIndicatorVersionData(ctx, indicatorVersion);
    }

    private Indicator populateIndicatorVersionData(ServiceContext ctx, IndicatorVersion indicatorVersion) throws MetamacException {
        Indicator indicator = indicatorVersion.getIndicator();
        String indicatorUuid = indicator.getUuid();
        String indicatorVersionNumber = indicatorVersion.getVersionNumber();
        String diffusionVersion = indicator.getIsPublished() ? indicator.getDiffusionVersionNumber() : null;

        try {
            populateAndCreateCachesForIndicatorVersion(ctx, indicatorUuid, indicatorVersionNumber);

            // After diffusion version's data is populated all related systems must update their versions
            if (IndicatorsVersionUtils.equalsVersionNumber(indicatorVersionNumber, diffusionVersion) && indicator.getIsPublished()) {
                indicator = changeDiffusionVersion(indicator);
            }
        } catch (MetamacException e) {
            // Data is left inconsistent, so the version must keep showing that it needs an update
            markIndicatorVersionNeedsUpdate(indicatorUuid, indicatorVersionNumber);
            throw e;
        }

        propagateLastUpdateToSystems(ctx, collectSystemVersionIds(indicatorVersion));

        return indicator;
    }

    // Called by IndicatorsUpdateJob right after catching a populate failure. Needs its own transaction:
    // the populate's transaction already rolled back, so the increment would be lost if it lived there.
    @Override
    public IndicatorVersion registerIndicatorPopulationFailure(ServiceContext ctx, Long indicatorVersionId) throws MetamacException {
        IndicatorVersion indicatorVersion = getIndicatorVersionRepository().retrieveById(indicatorVersionId);
        registerPopulationFailure(indicatorVersion);
        return indicatorVersion;
    }

    // Safe to call without its own transaction when the caller is already inside one that isn't going
    // to roll back because of this failure (e.g. the detection loop, which catches per-indicator).
    private void registerPopulationFailure(IndicatorVersion indicatorVersion) {
        DateTime now = new DateTime();
        int failures = indicatorVersion.getConsecutivePopulationFailures() + 1;
        indicatorVersion.setConsecutivePopulationFailures(failures);
        if (failures == 1) {
            indicatorVersion.setFirstPopulationFailureDate(now);
        }
        indicatorVersion.setLastPopulationFailureDate(now);
        getIndicatorVersionRepository().save(indicatorVersion);
    }

    // Called by IndicatorsUpdateJob when it finds an archived version still marked needsUpdate=true
    // in its pending queue (should be rare after the detection-side archived filter, but is possible
    // for rows already in that state before this filter existed).
    @Override
    public void clearNeedsUpdateForArchivedVersion(ServiceContext ctx, Long indicatorVersionId) throws MetamacException {
        IndicatorVersion indicatorVersion = getIndicatorVersionRepository().retrieveById(indicatorVersionId);
        if (indicatorVersion != null) {
            indicatorVersion.setNeedsUpdate(Boolean.FALSE);
            indicatorVersion.setConsecutivePopulationFailures(0);
            indicatorVersion.setFirstPopulationFailureDate(null);
            indicatorVersion.setLastPopulationFailureDate(null);
            getIndicatorVersionRepository().save(indicatorVersion);
        }
    }

    @Override
    public List<IndicatorVersion> findIndicatorsVersionNeedsUpdate(ServiceContext ctx) throws MetamacException {
        return getIndicatorVersionRepository().findIndicatorsVersionNeedsUpdate();
    }

    private Set<Long> collectSystemVersionIds(IndicatorVersion indicatorVersion) {
        Set<Long> systemVersionIds = new HashSet<Long>();
        for (IndicatorInstance instance : indicatorVersion.getIndicator().getIndicatorsInstances()) {
            IndicatorsSystemVersion systemVersion = instance.getElementLevel().getIndicatorsSystemVersion();
            if (systemVersion != null) {
                systemVersionIds.add(systemVersion.getId());
            }
        }
        return systemVersionIds;
    }

    private void propagateLastUpdateToSystems(ServiceContext ctx, Set<Long> systemVersionIds) {
        for (Long systemVersionId : systemVersionIds) {
            propagateLastUpdateToSystem(ctx, systemVersionId);
        }
    }

    // Optimistic locking fails at COMMIT time, not at save(), so the catch wraps execute(), not the callback body.
    // REQUIRES_NEW gives each attempt a fresh EntityManager, so a retry sees the freshly-committed VERSION.
    // Replaces the old native SQL UPDATE (updateLastUpdateById), which bypassed optimistic locking entirely.
    private void propagateLastUpdateToSystem(ServiceContext ctx, Long systemVersionId) {
        for (int attempt = 1; attempt <= MAX_LAST_UPDATE_PROPAGATION_ATTEMPTS; attempt++) {
            try {
                getTransactionTemplate().execute(new MetamacExceptionTransactionCallback<Object>() {

                    @Override
                    protected Object doInMetamacTransaction(TransactionStatus status) throws MetamacException {
                        IndicatorsSystemVersion systemVersion = getIndicatorsSystemVersionRepository().retrieveById(systemVersionId);
                        if (systemVersion != null) {
                            LastUpdateUtils.markLastUpdate(ctx, systemVersion);
                            getIndicatorsSystemVersionRepository().save(systemVersion);
                        }
                        return null;
                    }
                });
                return;
            } catch (OptimisticLockingFailureException e) {
                if (attempt == MAX_LAST_UPDATE_PROPAGATION_ATTEMPTS) {
                    LOG.warn("Could not propagate lastUpdate to system version {} after {} attempts", new Object[]{systemVersionId, MAX_LAST_UPDATE_PROPAGATION_ATTEMPTS, e});
                }
            } catch (RuntimeException e) {
                // Not a lock conflict, so retrying will not help: log immediately instead of hiding a real bug behind pointless retries.
                LOG.error("Unexpected error propagating lastUpdate to system version {}", systemVersionId, e);
                return;
            }
        }
    }

    private TransactionTemplate getTransactionTemplate() {
        TransactionTemplate transactionTemplate = new TransactionTemplate(platformTransactionManager);
        transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return transactionTemplate;
    }

    abstract class MetamacExceptionTransactionCallback<T> implements TransactionCallback<T> {

        @Override
        public final T doInTransaction(TransactionStatus status) {
            try {
                return doInMetamacTransaction(status);
            } catch (MetamacException e) {
                throw new RuntimeException("Error in transactional method", e);
            }
        }

        protected abstract T doInMetamacTransaction(TransactionStatus status) throws MetamacException;
    }

    // Only detects and marks needsUpdate=true. The actual populate loop lives in IndicatorsUpdateJob,
    // one facade call per indicator so each indicator gets its own transaction (txAdvice only wraps facade calls).
    @Override
    public List<IndicatorVersion> updateIndicatorsDataFromJsonStat(ServiceContext ctx) throws MetamacException {
        LOG.info("Starting Indicators data update process (JSON-stat DATA)");
        return markIndicatorsVersionWhichNeedsUpdateDueToJsonStatUpdate(ctx);
    }

    // Only marks needsUpdate=true; the batch job populates. Kept returning List<IndicatorVersion> for API compatibility
    // (the Kafka consumer discards it), but there is nothing to populate here anymore.
    @Override
    public List<IndicatorVersion> updateIndicatorsDataFromMetamac(ServiceContext ctx, SpecificRecordBase message) throws MetamacException {
        String urn = extractUrnFromMetamacMessage(message);
        if (urn == null) {
            return Collections.emptyList();
        }
        markIndicatorsVersionWhichNeedsUpdateDueToMetamacUpdate(ctx, urn);
        return Collections.emptyList();
    }

    private String extractUrnFromMetamacMessage(SpecificRecordBase message) {
        if (message instanceof QueryVersionAvro) {
            QueryVersionAvro queryVersionAvro = (QueryVersionAvro) message;
            return queryVersionAvro.getLifecycleStatisticalResource().getVersionableStatisticalResource().getNameableStatisticalResource().getIdentifiableStatisticalResource().getUrn();
        } else if (message instanceof DatasetVersionAvro) {
            DatasetVersionAvro datasetVersionAvro = (DatasetVersionAvro) message;
            String urn = datasetVersionAvro.getSiemacMetadataStatisticalResource().getLifecycleStatisticalResource().getVersionableStatisticalResource().getNameableStatisticalResource()
                    .getIdentifiableStatisticalResource().getUrn();
            return CommonMetamacUtils.getUrnWithoutVersion(urn);
        }
        return null;
    }

    private List<String> findAllIndicatorInstancesPublishedWithIndicator(String indicatorUuid) {
        return getIndicatorInstanceRepository().findIndicatorsInstancesInPublishedIndicatorSystemWithIndicator(indicatorUuid);
    }

    private void populateAndCreateCachesForIndicatorVersion(ServiceContext ctx, String indicatorUuid, String indicatorVersionNumber) throws MetamacException {
        onlyPopulateIndicatorVersion(ctx, indicatorUuid, indicatorVersionNumber);

        IndicatorVersion indicatorVersion = getIndicatorVersionRepository().retrieveIndicatorVersion(indicatorUuid, indicatorVersionNumber);

        rebuildCoveragesCache(ctx, indicatorVersion);

        buildLastValuesCache(ctx, indicatorVersion);
    }

    private void onlyPopulateIndicatorVersion(ServiceContext ctx, String indicatorUuid, String indicatorVersionNumber) throws MetamacException {

        DatasetRepositoryDto datasetRepoDto = null;
        try {
            IndicatorVersion indicatorVersion = getIndicatorVersionRepository().retrieveIndicatorVersion(indicatorUuid, indicatorVersionNumber);
            List<DataSource> dataSources = indicatorVersion.getDataSources();

            checkIndicatorVersionPopulateCapabilities(indicatorVersion);

            // Data will be stored in a map (cache), because the same json can be requested many times
            Map<String, Data> dataCache = retrieveDatasFromProvider(ctx, dataSources);

            checkDataSourcesDataCompatibility(dataSources, dataCache);

            // Transform list to process first load operations
            List<DataOperation> dataOps = transformDataSourcesForProcessing(dataSources);

            List<AttributeInstanceDto> datasetDimAttrs = collectDatasetAndDimensionAttributes(dataCache, dataOps);
            datasetRepoDto = createDatasetRepositoryDefinition(indicatorUuid, indicatorVersionNumber, dataSources, getObservationsMapAttributes(dataCache, dataOps), datasetDimAttrs);

            // Process observations for each dataOperation
            for (DataOperation dataOperation : dataOps) {
                Data data = dataCache.get(dataOperation.getDataGpeUuid());
                List<ObservationExtendedDto> observations = createObservationsFromDataOperationData(dataOperation, data, datasetRepoDto.getDatasetId());
                datasetRepositoriesServiceFacade.createOrUpdateObservationsExtended(datasetRepoDto.getDatasetId(), observations);
                LOG.info("dataoperation successfully created for gpe query with UUID " + dataOperation.getDataGpeUuid());
            }

            // Persist DATASET-level and DIMENSION-level attribute instances extracted from the API.
            // This is done after observations so the dataset repository entry already exists.
            // Idempotency is guaranteed: setDatasetRepositoryDeleteOldOne cascades deletion of the
            // previous dataset, so each populate starts from a clean slate.
            if (!datasetDimAttrs.isEmpty()) {
                try {
                    datasetRepositoriesServiceFacade.createAttributesInstances(datasetRepoDto.getDatasetId(), datasetDimAttrs);
                } catch (ApplicationException e) {
                    throw new MetamacException(e, ServiceExceptionType.DATA_POPULATE_DATASETREPO_CREATE_ERROR, indicatorUuid, indicatorVersionNumber);
                }
            }

            saveDataSourceAttributeMetadata(dataCache, dataOps);

            // Replace the whole dataset
            indicatorVersion = setDatasetRepositoryDeleteOldOne(ctx, indicatorVersion, datasetRepoDto);

            // Update view if it's necessary
            manageDatabaseViewForLastVersion(ctx, indicatorVersion);

            // No more inconsistent data, no more needs update
            markIndicatorVersionAsDataUpdated(ctx, indicatorVersion);
        } catch (Exception e) {
            deleteDatasetRepositoryIfExists(datasetRepoDto);
            if (e instanceof MetamacException) {
                throw (MetamacException) e;
            } else {
                throw new MetamacException(e, ServiceExceptionType.DATA_POPULATE_ERROR, indicatorUuid, indicatorVersionNumber);
            }
        }
    }

    public List<String> getObservationsMapAttributes(Map<String, Data> dataCache, List<DataOperation> dataOps) {
        if (!dataCache.isEmpty() && !dataOps.isEmpty()) {
            Data data = dataCache.get(dataOps.get(0).getDataGpeUuid());
            if (data != null) {
                return data.getDataMapAttributes();
            }
        }
        return new ArrayList<>(); // Devuelve una lista vacía si no se cumple la condición
    }

    private List<AttributeInstanceDto> collectDatasetAndDimensionAttributes(Map<String, Data> dataCache, List<DataOperation> dataOps) {
        if (!dataCache.isEmpty() && !dataOps.isEmpty()) {
            Data data = dataCache.get(dataOps.get(0).getDataGpeUuid());
            if (data != null && data.getDatasetAndDimensionAttributes() != null) {
                return translateMeasureCodes(data.getDatasetAndDimensionAttributes(), dataOps);
            }
        }
        return new ArrayList<AttributeInstanceDto>();
    }

    /**
     * Translates source dataset measure codes in {@link AttributeInstanceDto#getCodesByDimension()}
     * to indicator measure codes (ABSOLUTE, ANNUAL_PUNTUAL_RATE, etc.).
     * <p>
     * DIMENSION/GROUP attribute instances are stored during populate with the source dataset's
     * original measure codes (e.g. "DIPUTADOS_DIPUTADAS_AUTONOMICOS"). The indicator's own MEASURE
     * dimension uses internal codes (ABSOLUTE, ANNUAL_PUNTUAL_RATE, …). This method expands each
     * instance whose MEASURE code is a source code into one instance per indicator measure code
     * that maps to it via a LOAD-type DataOperation.
     * </p>
     * <p>
     * DATASET-level instances (empty codesByDimension) and instances for other dimensions
     * (GEOGRAPHICAL, TIME) are returned unchanged.
     * </p>
     */
    private List<AttributeInstanceDto> translateMeasureCodes(List<AttributeInstanceDto> attributeInstances, List<DataOperation> dataOps) {
        Map<String, List<String>> sourceMeasureToIndicatorMeasures = buildSourceMeasureToIndicatorMeasureMap(dataOps);
        if (sourceMeasureToIndicatorMeasures.isEmpty()) {
            return attributeInstances;
        }

        String measureDimKey = IndicatorDataDimensionTypeEnum.MEASURE.name();
        List<AttributeInstanceDto> result = new ArrayList<AttributeInstanceDto>();

        for (AttributeInstanceDto attributeInstance : attributeInstances) {
            Map<String, List<String>> codesByDimension = attributeInstance.getCodesByDimension();
            if (codesByDimension == null || !codesByDimension.containsKey(measureDimKey)) {
                result.add(attributeInstance);
                continue;
            }

            List<String> sourceCodes = codesByDimension.get(measureDimKey);
            if (sourceCodes == null || sourceCodes.isEmpty()) {
                result.add(attributeInstance);
                continue;
            }

            String sourceMeasureCode = sourceCodes.get(0);
            List<String> indicatorMeasureCodes = sourceMeasureToIndicatorMeasures.get(sourceMeasureCode);
            if (indicatorMeasureCodes == null || indicatorMeasureCodes.isEmpty()) {
                // Source code not reachable from any indicator measure — skip
                continue;
            }

            // Expand one source-coded instance into N indicator-coded instances
            for (String indicatorMeasureCode : indicatorMeasureCodes) {
                Map<String, List<String>> newCodes = new HashMap<String, List<String>>(codesByDimension);
                newCodes.put(measureDimKey, Arrays.asList(indicatorMeasureCode));
                AttributeInstanceDto expanded = new AttributeInstanceDto();
                expanded.setAttributeId(attributeInstance.getAttributeId());
                expanded.setValue(attributeInstance.getValue());
                expanded.setCodesByDimension(newCodes);
                result.add(expanded);
            }
        }

        return result;
    }

    /**
     * Builds a map from source dataset measure code to the list of indicator measure codes
     * (ABSOLUTE, ANNUAL_PUNTUAL_RATE, …) that load from it.
     * <p>
     * Only LOAD-type DataOperations are included. CALCULATE-type operations derive their
     * value from a formula rather than directly from a source code, so they have no entry.
     * </p>
     */
    private Map<String, List<String>> buildSourceMeasureToIndicatorMeasureMap(List<DataOperation> dataOps) {
        Map<String, List<String>> result = new HashMap<String, List<String>>();
        for (DataOperation dataOp : dataOps) {
            if (RateDerivationMethodTypeEnum.LOAD.equals(dataOp.getMethodType())) {
                String sourceCode = dataOp.getMethod();
                if (sourceCode != null) {
                    String indicatorMeasureCode = dataOp.getMeasureDimension().name();
                    if (!result.containsKey(sourceCode)) {
                        result.put(sourceCode, new ArrayList<String>());
                    }
                    result.get(sourceCode).add(indicatorMeasureCode);
                }
            }
        }
        return result;
    }

    /**
     * Saves the multilingual attribute IDs for each unique DataSource in the given operations.
     * Clears the existing {@link DataSourceAttributeMetadata} collection and replaces it with the
     * IDs found in the corresponding {@link Data} object from the cache.
     * Hibernate cascades the changes on transaction commit (no explicit repository save needed).
     */
    private void saveDataSourceAttributeMetadata(Map<String, Data> dataCache, List<DataOperation> dataOps) {
        Set<String> processedQueryUuids = new HashSet<String>();
        for (DataOperation dataOp : dataOps) {
            String queryUuid = dataOp.getDataGpeUuid();
            if (processedQueryUuids.contains(queryUuid)) {
                continue; // Multiple DataOperations share the same DataSource — process only once
            }
            processedQueryUuids.add(queryUuid);

            Data data = dataCache.get(queryUuid);
            Set<String> multilingualIds = (data != null && data.getMultilingualAttributeIds() != null) ? data.getMultilingualAttributeIds() : new HashSet<String>();
            Map<String, String> enumLabels = (data != null && data.getEnumLabelByAttributeId() != null) ? data.getEnumLabelByAttributeId() : new HashMap<String, String>();
            Map<String, Map<String, String>> dimEnumMaps = (data != null && data.getDimensionEnumLabelMapByAttributeId() != null)
                    ? data.getDimensionEnumLabelMapByAttributeId()
                    : new HashMap<String, Map<String, String>>();

            Set<String> allAttributeIds = new HashSet<String>(multilingualIds);
            allAttributeIds.addAll(enumLabels.keySet());
            allAttributeIds.addAll(dimEnumMaps.keySet());

            DataSource dataSource = dataOp.getDataSource();
            dataSource.getAttributeMetadata().clear();
            for (String attributeId : allAttributeIds) {
                DataSourceAttributeMetadata metadata = new DataSourceAttributeMetadata();
                metadata.setAttributeId(attributeId);
                metadata.setMultilingual(multilingualIds.contains(attributeId));
                metadata.setEnumLabel(enumLabels.get(attributeId));
                Map<String, String> dimensionLabelMap = dimEnumMaps.get(attributeId);
                if (dimensionLabelMap != null && !dimensionLabelMap.isEmpty()) {
                    try {
                        metadata.setEnumLabelMap(mapper.writeValueAsString(dimensionLabelMap));
                    } catch (IOException e) {
                        LOG.warn("Could not serialize enumLabelMap for attribute {}", attributeId);
                    }
                }
                dataSource.getAttributeMetadata().add(metadata);
            }
        }
    }

    /**
     * Loads the multilingual attribute IDs for an indicator version by aggregating the
     * {@link DataSourceAttributeMetadata} collection from all its data sources.
     */
    private Set<String> loadMultilingualAttributeIds(IndicatorVersion indicatorVersion) {
        Set<String> result = new HashSet<String>();
        for (DataSource dataSource : indicatorVersion.getDataSources()) {
            for (DataSourceAttributeMetadata metadata : dataSource.getAttributeMetadata()) {
                if (Boolean.TRUE.equals(metadata.getMultilingual())) {
                    result.add(metadata.getAttributeId());
                }
            }
        }
        return result;
    }

    private Map<String, String> loadDatasetEnumLabels(IndicatorVersion indicatorVersion) {
        Map<String, String> result = new HashMap<String, String>();
        for (DataSource dataSource : indicatorVersion.getDataSources()) {
            for (DataSourceAttributeMetadata metadata : dataSource.getAttributeMetadata()) {
                if (metadata.getEnumLabel() != null) {
                    result.put(metadata.getAttributeId(), metadata.getEnumLabel());
                }
            }
        }
        return result;
    }

    private Map<String, Map<String, String>> loadDimensionEnumLabelMaps(IndicatorVersion indicatorVersion) {
        Map<String, Map<String, String>> result = new HashMap<String, Map<String, String>>();
        for (DataSource dataSource : indicatorVersion.getDataSources()) {
            for (DataSourceAttributeMetadata metadata : dataSource.getAttributeMetadata()) {
                if (metadata.getEnumLabelMap() != null) {
                    try {
                        Map<String, String> labelMap = mapper.readValue(metadata.getEnumLabelMap(), new TypeReference<Map<String, String>>() {});
                        result.put(metadata.getAttributeId(), labelMap);
                    } catch (IOException e) {
                        LOG.warn("Could not deserialize enumLabelMap for attribute {}", metadata.getAttributeId());
                    }
                }
            }
        }
        return result;
    }

    @Override
    public void manageDatabaseViewForLastVersion(ServiceContext ctx, IndicatorVersion indicatorVersion) throws MetamacException {

        if (indicatorVersion.getIsLastVersion()) {
            createOrReplaceLastVersionDatabaseView(indicatorVersion);
            assignIndicatorDataRolePermissionsToView(indicatorVersion.getIndicator().getViewCode());
        }
    }

    @Override
    public void deleteDatabaseView(ServiceContext ctx, String viewName) throws MetamacException {
        try {
            datasetRepositoriesServiceFacade.dropDatasetRepositoryView(viewName);
        } catch (Exception e) {
            throw new MetamacException(e, ServiceExceptionType.DATA_VIEW_DELETE_ERROR, viewName);
        }
    }

    private void assignIndicatorDataRolePermissionsToView(String viewCode) throws MetamacException {
        try {
            datasetRepositoriesServiceFacade.assignRolePermissionsToSelectDatasetView(getDataViewsRole(), viewCode);
        } catch (Exception e) {
            getNoticesRestInternalService().createAssignRolePermissionsDatasetErrorBackgroundNotification(getDataViewsRole(), viewCode);
            LOG.error("Error assigning SELECT permission to " + getDataViewsRole() + " over " + viewCode, e);
        }
    }

    private void createOrReplaceLastVersionDatabaseView(IndicatorVersion indicatorVersion) {
        try {
            List<String> languages = null;

            languages = configurationService.retrieveInternationalizationLanguages();

            datasetRepositoriesServiceFacade.createOrReplaceDatasetRepositoryView(indicatorVersion.getDataRepositoryId(), indicatorVersion.getIndicator().getViewCode(), languages,
                    Arrays.asList(IndicatorDataDimensionTypeEnum.TIME.name()), Arrays.asList(IndicatorDataDimensionTypeEnum.GEOGRAPHICAL.name()));

        } catch (Exception e) {
            getNoticesRestInternalService().createCreateReplaceDatasetErrorBackgroundNotification(indicatorVersion);
            LOG.error("Error creating or replacing view " + indicatorVersion.getIndicator().getViewCode() + " for datasetRepositoryTableName " + indicatorVersion.getDataRepositoryTableName()
                    + " related with indicatorVersionUuid " + indicatorVersion.getUuid(), e);
        }
    }

    private Indicator changeDiffusionVersion(Indicator indicator) throws MetamacException {
        String diffusionVersionNumber = indicator.getIsPublished() ? indicator.getDiffusionVersionNumber() : null;
        if (diffusionVersionNumber != null) {
            String nextDiffusionVersionNumber = IndicatorsVersionUtils.createNextVersion(indicator.getDiffusionIndicatorVersion(), VersionTypeEnum.MINOR);
            // Check if new version number is the same as production version
            String productionVersionNumber = indicator.getProductionVersionNumber();
            if (productionVersionNumber != null && IndicatorsVersionUtils.equalsVersionNumber(productionVersionNumber, nextDiffusionVersionNumber)) {
                IndicatorVersion productionVersion = getIndicatorVersion(indicator.getUuid(), productionVersionNumber);
                productionVersion.setVersionNumber(IndicatorsVersionUtils.createNextVersion(indicator.getProductionIndicatorVersion(), VersionTypeEnum.MINOR));
                productionVersion.setUpdateDate(new DateTime());
                productionVersion = getIndicatorVersionRepository().save(productionVersion);
                indicator.setProductionIdIndicatorVersion(productionVersion.getId());
                indicator.setProductionVersionNumber(productionVersion.getVersionNumber());
                indicator.setProductionProcStatus(productionVersion.getProcStatus());
            }

            // update diffusion version
            IndicatorVersion diffusionVersion = getIndicatorVersion(indicator.getUuid(), diffusionVersionNumber);
            diffusionVersion.setVersionNumber(IndicatorsVersionUtils.createNextVersion(indicator.getDiffusionIndicatorVersion(), VersionTypeEnum.MINOR));
            diffusionVersion.setUpdateDate(new DateTime());
            diffusionVersion = getIndicatorVersionRepository().save(diffusionVersion);
            indicator.setDiffusionIdIndicatorVersion(diffusionVersion.getId());
            indicator.setDiffusionVersionNumber(diffusionVersion.getVersionNumber());
            indicator.setDiffusionProcStatus(diffusionVersion.getProcStatus());

            // update indicator
            indicator = getIndicatorRepository().save(indicator);
        }
        return indicator;
    }

    @Override
    public void deleteIndicatorVersionData(ServiceContext ctx, String indicatorUuid, String indicatorVersionNumber) throws MetamacException {
        // Validation
        InvocationValidator.checkDeleteIndicatorData(indicatorUuid, indicatorVersionNumber, null);

        try {
            IndicatorVersion indicatorVersion = getIndicatorVersionRepository().retrieveIndicatorVersion(indicatorUuid, indicatorVersionNumber);

            checkIndicatorVersionHasDataPopulated(indicatorVersion);

            datasetRepositoriesServiceFacade.deleteDatasetRepository(indicatorVersion.getDataRepositoryId());
            indicatorVersion.setDataRepositoryId(null);
            indicatorVersion.setDataRepositoryTableName(null);
            getIndicatorVersionRepository().save(indicatorVersion);

            deleteIndicatorVersionLastValuesCache(indicatorVersion);
            getIndicatorVersionGeoCoverageRepository().deleteCoverageForIndicatorVersion(indicatorVersion);
            getIndicatorVersionMeasureCoverageRepository().deleteCoverageForIndicatorVersion(indicatorVersion);
            getIndicatorVersionTimeCoverageRepository().deleteCoverageForIndicatorVersion(indicatorVersion);
        } catch (MetamacException metamacException) {
            throw metamacException;
        } catch (Exception e) {
            throw new MetamacException(e, ServiceExceptionType.DATA_DELETE_ERROR, indicatorUuid, indicatorVersionNumber);
        }
    }

    @Override
    public void deleteDatasetRepository(ServiceContext ctx, String datasetRepositoryId) throws MetamacException {
        try {
            datasetRepositoriesServiceFacade.deleteDatasetRepository(datasetRepositoryId);
        } catch (Exception e) {
            throw new MetamacException(e, ServiceExceptionType.DATASET_REPOSITORY_DELETE_ERROR, datasetRepositoryId);
        }
    }

    /* Data finders */

    @Override
    public IndicatorObservationsVO findObservationsInIndicatorPublished(ServiceContext ctx, String indicatorUuid, IndicatorsDataFilterVO dataFilter) throws MetamacException {
        IndicatorVersion indicatorVersion = getIndicatorPublishedVersion(ctx, indicatorUuid);

        return findObservationsInIndicatorVersion(ctx, indicatorVersion, dataFilter);
    }

    @Override
    public IndicatorObservationsVO findObservationsInIndicatorLastVersion(ServiceContext ctx, String indicatorUuid, IndicatorsDataFilterVO dataFilter) throws MetamacException {
        IndicatorVersion indicatorVersion = getIndicatorLastVersion(indicatorUuid);

        return findObservationsInIndicatorVersion(ctx, indicatorVersion, dataFilter);
    }

    private IndicatorObservationsVO findObservationsInIndicatorVersion(ServiceContext ctx, IndicatorVersion indicatorVersion, IndicatorsDataFilterVO dataFilter) throws MetamacException {

        List<String> geoCodes = retrieveGeographicalCodesFiltered(ctx, indicatorVersion, dataFilter.getGeoFilter());
        List<String> timeCodes = retrieveTimeValuesFiltered(ctx, indicatorVersion, dataFilter.getTimeFilter());
        List<String> measureCodes = retrieveMeasureValuesFiltered(ctx, indicatorVersion, dataFilter.getMeasureFilter());

        List<ConditionDimensionDto> newConditions = createConditionsByValues(geoCodes, timeCodes, measureCodes);

        Map<String, ObservationDto> observations = null;
        try {
            observations = findObservationsByDimensions(indicatorVersion, newConditions);
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.DATA_FIND_OBSERVATIONS_ERROR, indicatorVersion.getIndicator().getUuid());
        }

        return buildIndicatorsObservations(geoCodes, timeCodes, measureCodes, observations);
    }

    @Override
    public IndicatorObservationsExtendedVO findObservationsExtendedByDimensionsInIndicatorPublished(ServiceContext ctx, String indicatorUuid, IndicatorsDataFilterVO dataFilter)
            throws MetamacException {
        IndicatorVersion indicatorVersion = getIndicatorPublishedVersion(ctx, indicatorUuid);

        return findObservationsExtendedInIndicatorVersion(ctx, indicatorVersion, dataFilter);
    }

    @Override
    public IndicatorObservationsExtendedVO findObservationsExtendedByDimensionsInIndicatorLastVersion(ServiceContext ctx, String indicatorUuid, IndicatorsDataFilterVO dataFilter)
            throws MetamacException {
        IndicatorVersion indicatorVersion = getIndicatorLastVersion(indicatorUuid);
        return findObservationsExtendedInIndicatorVersion(ctx, indicatorVersion, dataFilter);
    }

    @Override
    public List<AttributeInstanceDto> findDatasetAndDimensionAttributeInstances(ServiceContext ctx, String datasetId) throws MetamacException {
        try {
            return datasetRepositoriesServiceFacade.findAttributesInstances(datasetId);
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.DATA_POPULATE_DATASETREPO_FIND_ERROR);
        }
    }

    private IndicatorObservationsExtendedVO findObservationsExtendedInIndicatorVersion(ServiceContext ctx, IndicatorVersion indicatorVersion, IndicatorsDataFilterVO dataFilter)
            throws MetamacException {

        List<String> geoCodes = retrieveGeographicalCodesFiltered(ctx, indicatorVersion, dataFilter.getGeoFilter());
        List<String> timeCodes = retrieveTimeValuesFiltered(ctx, indicatorVersion, dataFilter.getTimeFilter());
        List<String> measureCodes = retrieveMeasureValuesFiltered(ctx, indicatorVersion, dataFilter.getMeasureFilter());

        List<ConditionDimensionDto> newConditions = createConditionsByValues(geoCodes, timeCodes, measureCodes);

        Map<String, ObservationExtendedDto> observations = null;
        try {
            observations = findObservationsExtendedByDimensions(indicatorVersion, newConditions);
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.DATA_FIND_OBSERVATIONS_ERROR, indicatorVersion.getIndicator().getUuid());
        }

        String datasetId = indicatorVersion.getDataRepositoryId();
        List<AttributeInstanceDto> datasetAttrs;
        List<AttributeInstanceDto> dimensionAttrs;
        try {
            datasetAttrs = datasetRepositoriesServiceFacade.findAttributesInstancesWithDatasetAttachmentLevel(datasetId, null);
            // Pass null to retrieve ALL dimension/group attrs without code filtering — GROUP attrs
            // with fewer attached dimensions than the 3 indicator dimensions would otherwise be excluded.
            dimensionAttrs = datasetRepositoriesServiceFacade.findAttributesInstancesWithDimensionAttachmentLevel(datasetId, null, null);
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.DATA_FIND_OBSERVATIONS_ERROR, indicatorVersion.getIndicator().getUuid());
        }

        List<AttributeInstanceDto> allAttrs = new ArrayList<AttributeInstanceDto>(datasetAttrs);
        allAttrs.addAll(dimensionAttrs);

        IndicatorObservationsExtendedVO vo = buildIndicatorsObservationsExtended(geoCodes, timeCodes, measureCodes, observations, allAttrs);
        vo.setMultilingualAttributeIds(loadMultilingualAttributeIds(indicatorVersion));
        vo.setDatasetEnumLabels(loadDatasetEnumLabels(indicatorVersion));
        vo.setDimensionEnumLabelMaps(loadDimensionEnumLabelMaps(indicatorVersion));
        return vo;
    }

    @Override
    public IndicatorObservationsVO findObservationsInIndicatorInstanceWithPublishedIndicator(ServiceContext ctx, String indicatorInstanceUuid, IndicatorsDataFilterVO dataFilter)
            throws MetamacException {
        IndicatorInstance indInstance = getIndicatorInstance(indicatorInstanceUuid);
        IndicatorVersion indicatorVersion = getIndicatorPublishedVersion(ctx, indInstance.getIndicator().getUuid());

        return findObservationsInIndicatorInstanceWithIndicatorVersion(ctx, indInstance, indicatorVersion, dataFilter);
    }

    @Override
    public IndicatorObservationsVO findObservationsInIndicatorInstanceWithLastVersionIndicator(ServiceContext ctx, String indicatorInstanceUuid, IndicatorsDataFilterVO dataFilter)
            throws MetamacException {
        IndicatorInstance indInstance = getIndicatorInstance(indicatorInstanceUuid);
        IndicatorVersion indicatorVersion = getIndicatorLastVersion(indInstance.getIndicator().getUuid());

        return findObservationsInIndicatorInstanceWithIndicatorVersion(ctx, indInstance, indicatorVersion, dataFilter);
    }

    private IndicatorObservationsVO findObservationsInIndicatorInstanceWithIndicatorVersion(ServiceContext ctx, IndicatorInstance indicatorInstance, IndicatorVersion indicatorVersion,
            IndicatorsDataFilterVO dataFilter) throws MetamacException {

        List<String> geoCodes = retrieveGeographicalCodesInstanceFiltered(ctx, indicatorInstance, indicatorVersion, dataFilter.getGeoFilter());
        List<String> timeCodes = retrieveTimeValuesInstanceFiltered(ctx, indicatorInstance, indicatorVersion, dataFilter.getTimeFilter());
        List<String> measureCodes = retrieveMeasureValuesInstanceFiltered(ctx, indicatorVersion, dataFilter.getMeasureFilter());

        List<ConditionDimensionDto> newConditions = createConditionsByValues(geoCodes, timeCodes, measureCodes);

        Map<String, ObservationDto> observations = null;
        try {
            observations = findObservationsByDimensions(indicatorVersion, newConditions);
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.DATA_INSTANCES_FIND_OBSERVATIONS_ERROR, indicatorVersion.getTitle().getLocalisedLabel(DATASET_REPOSITORY_LOCALE),
                    indicatorVersion.getUuid(), indicatorInstance.getTitle().getLocalisedLabel(DATASET_REPOSITORY_LOCALE), indicatorInstance.getUuid());
        }

        return buildIndicatorsObservations(geoCodes, timeCodes, measureCodes, observations);
    }

    private IndicatorObservationsVO buildIndicatorsObservations(List<String> geoCodes, List<String> timeCodes, List<String> measureCodes, Map<String, ObservationDto> observations) {
        IndicatorObservationsVO indicatorObservations = new IndicatorObservationsVO();
        indicatorObservations.setGeographicalCodes(geoCodes);
        indicatorObservations.setTimeCodes(timeCodes);
        indicatorObservations.setMeasureCodes(measureCodes);
        indicatorObservations.setObservations(observations);
        return indicatorObservations;
    }

    private List<ConditionDimensionDto> createConditionsByValues(List<String> geoCodes, List<String> timeCodes, List<String> measureCodes) {
        List<ConditionDimensionDto> conditions = new ArrayList<ConditionDimensionDto>();

        ConditionDimensionDto geoCondition = new ConditionDimensionDto();
        geoCondition.setDimensionId(IndicatorDataDimensionTypeEnum.GEOGRAPHICAL.name());
        geoCondition.setCodesDimension(geoCodes);
        conditions.add(geoCondition);

        ConditionDimensionDto timeCondition = new ConditionDimensionDto();
        timeCondition.setDimensionId(IndicatorDataDimensionTypeEnum.TIME.name());
        timeCondition.setCodesDimension(timeCodes);
        conditions.add(timeCondition);

        ConditionDimensionDto measureCondition = new ConditionDimensionDto();
        measureCondition.setDimensionId(IndicatorDataDimensionTypeEnum.MEASURE.name());
        measureCondition.setCodesDimension(measureCodes);
        conditions.add(measureCondition);

        return conditions;
    }

    private List<String> retrieveGeographicalCodesInstanceFiltered(ServiceContext ctx, IndicatorInstance indInstance, IndicatorVersion indicatorVersion, IndicatorsDataGeoDimensionFilterVO geoFilter)
            throws MetamacException {
        List<GeographicalCodeVO> coverage = getIndicatorsCoverageService().retrieveGeographicalCodesInIndicatorInstanceWithIndicatorVersion(ctx, indInstance, indicatorVersion);
        return filterGeoCodes(geoFilter, coverage);
    }

    private List<String> retrieveGeographicalCodesFiltered(ServiceContext ctx, IndicatorVersion indicatorVersion, IndicatorsDataGeoDimensionFilterVO geoFilter) throws MetamacException {
        List<GeographicalCodeVO> coverage = getIndicatorsCoverageService().retrieveGeographicalCodesInIndicatorVersion(ctx, indicatorVersion);
        return filterGeoCodes(geoFilter, coverage);
    }

    private List<String> filterGeoCodes(IndicatorsDataGeoDimensionFilterVO filter, List<GeographicalCodeVO> coverage) {
        if (filter != null) {
            List<String> filteredCodes = new ArrayList<String>();
            boolean codeFilterEnabled = !filter.getCodes().isEmpty();
            boolean granularityFilterEnabled = !filter.getGranularityCodes().isEmpty();

            for (GeographicalCodeVO geoCodeVO : coverage) {
                if (granularityFilterEnabled && !filter.getGranularityCodes().contains(geoCodeVO.getGranularityCode())) {
                    continue;
                }
                if (codeFilterEnabled && !filter.getCodes().contains(geoCodeVO.getCode())) {
                    continue;
                }
                filteredCodes.add(geoCodeVO.getCode());
            }
            return filteredCodes;
        }
        return getCodesInGeographicalCodes(coverage);
    }

    private List<String> retrieveTimeValuesInstanceFiltered(ServiceContext ctx, IndicatorInstance indInstance, IndicatorVersion indicatorVersion, IndicatorsDataTimeDimensionFilterVO filter)
            throws MetamacException {
        List<TimeValue> coverage = getIndicatorsCoverageService().retrieveTimeValuesInIndicatorInstanceWithIndicatorVersion(ctx, indInstance, indicatorVersion);
        return DimensionFilterUtils.filterTimeCodes(filter, coverage);
    }

    private List<String> retrieveTimeValuesFiltered(ServiceContext ctx, IndicatorVersion indicatorVersion, IndicatorsDataTimeDimensionFilterVO filter) throws MetamacException {
        List<TimeValue> coverage = getIndicatorsCoverageService().retrieveTimeValuesInIndicatorVersion(ctx, indicatorVersion);
        return DimensionFilterUtils.filterTimeCodes(filter, coverage);
    }

    private List<String> retrieveMeasureValuesInstanceFiltered(ServiceContext ctx, IndicatorVersion indicatorVersion, IndicatorsDataMeasureDimensionFilterVO filter) throws MetamacException {
        List<MeasureValue> coverage = getIndicatorsCoverageService().retrieveMeasureValuesInIndicatorVersion(ctx, indicatorVersion);
        return filterMeasureCodes(filter, coverage);
    }

    private List<String> retrieveMeasureValuesFiltered(ServiceContext ctx, IndicatorVersion indicatorVersion, IndicatorsDataMeasureDimensionFilterVO filter) throws MetamacException {
        List<MeasureValue> coverage = getIndicatorsCoverageService().retrieveMeasureValuesInIndicatorVersion(ctx, indicatorVersion);
        return filterMeasureCodes(filter, coverage);
    }

    protected List<String> filterMeasureCodes(IndicatorsDataMeasureDimensionFilterVO filter, List<MeasureValue> coverage) {
        if (filter != null && !filter.getCodes().isEmpty()) {
            return filterMeasureValuesByCodes(coverage, filter.getCodes());
        }
        return getCodesInMeasureValues(coverage);
    }

    private List<String> filterMeasureValuesByCodes(List<MeasureValue> coverage, List<String> filterCodes) {
        List<String> filteredCoverage = new ArrayList<String>();
        for (MeasureValue measureValue : coverage) {
            if (filterCodes.contains(measureValue.getMeasureValue().name())) {
                filteredCoverage.add(measureValue.getMeasureValue().name());
            }
        }
        return filteredCoverage;
    }

    @Override
    public IndicatorObservationsExtendedVO findObservationsExtendedByDimensionsInIndicatorInstanceWithPublishedIndicator(ServiceContext ctx, String indicatorInstanceUuid,
            IndicatorsDataFilterVO dataFilter) throws MetamacException {
        IndicatorInstance indInstance = getIndicatorInstance(indicatorInstanceUuid);
        IndicatorVersion indicatorVersion = getIndicatorPublishedVersion(ctx, indInstance.getIndicator().getUuid());

        return findObservationsExtendedInIndicatorInstanceWithIndicatorVersion(ctx, indInstance, indicatorVersion, dataFilter);
    }

    @Override
    public IndicatorObservationsExtendedVO findObservationsExtendedByDimensionsInIndicatorInstanceWithLastVersionIndicator(ServiceContext ctx, String indicatorInstanceUuid,
            IndicatorsDataFilterVO dataFilter) throws MetamacException {
        IndicatorInstance indInstance = getIndicatorInstance(indicatorInstanceUuid);
        IndicatorVersion indicatorVersion = getIndicatorLastVersion(indInstance.getIndicator().getUuid());

        return findObservationsExtendedInIndicatorInstanceWithIndicatorVersion(ctx, indInstance, indicatorVersion, dataFilter);
    }

    private IndicatorObservationsExtendedVO findObservationsExtendedInIndicatorInstanceWithIndicatorVersion(ServiceContext ctx, IndicatorInstance indicatorInstance, IndicatorVersion indicatorVersion,
            IndicatorsDataFilterVO dataFilter) throws MetamacException {

        List<String> geoCodes = retrieveGeographicalCodesInstanceFiltered(ctx, indicatorInstance, indicatorVersion, dataFilter.getGeoFilter());
        List<String> timeCodes = retrieveTimeValuesInstanceFiltered(ctx, indicatorInstance, indicatorVersion, dataFilter.getTimeFilter());
        List<String> measureCodes = retrieveMeasureValuesInstanceFiltered(ctx, indicatorVersion, dataFilter.getMeasureFilter());

        List<ConditionDimensionDto> newConditions = createConditionsByValues(geoCodes, timeCodes, measureCodes);

        Map<String, ObservationExtendedDto> observations = null;
        try {
            observations = findObservationsExtendedByDimensions(indicatorVersion, newConditions);
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.DATA_INSTANCES_FIND_OBSERVATIONS_ERROR, indicatorVersion.getTitle().getLocalisedLabel(DATASET_REPOSITORY_LOCALE),
                    indicatorVersion.getUuid(), indicatorInstance.getTitle().getLocalisedLabel(DATASET_REPOSITORY_LOCALE), indicatorInstance.getUuid());
        }

        String datasetId = indicatorVersion.getDataRepositoryId();
        List<AttributeInstanceDto> datasetAttrs;
        List<AttributeInstanceDto> dimensionAttrs;
        try {
            datasetAttrs = datasetRepositoriesServiceFacade.findAttributesInstancesWithDatasetAttachmentLevel(datasetId, null);
            // Pass null to retrieve ALL dimension/group attrs without code filtering.
            dimensionAttrs = datasetRepositoriesServiceFacade.findAttributesInstancesWithDimensionAttachmentLevel(datasetId, null, null);
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.DATA_INSTANCES_FIND_OBSERVATIONS_ERROR, indicatorVersion.getTitle().getLocalisedLabel(DATASET_REPOSITORY_LOCALE),
                    indicatorVersion.getUuid(), indicatorInstance.getTitle().getLocalisedLabel(DATASET_REPOSITORY_LOCALE), indicatorInstance.getUuid());
        }

        List<AttributeInstanceDto> allAttrs = new ArrayList<AttributeInstanceDto>(datasetAttrs);
        allAttrs.addAll(dimensionAttrs);

        IndicatorObservationsExtendedVO vo = buildIndicatorsObservationsExtended(geoCodes, timeCodes, measureCodes, observations, allAttrs);
        vo.setMultilingualAttributeIds(loadMultilingualAttributeIds(indicatorVersion));
        vo.setDatasetEnumLabels(loadDatasetEnumLabels(indicatorVersion));
        vo.setDimensionEnumLabelMaps(loadDimensionEnumLabelMaps(indicatorVersion));
        return vo;
    }

    protected IndicatorObservationsExtendedVO buildIndicatorsObservationsExtended(List<String> geoCodes, List<String> timeCodes, List<String> measureCodes,
            Map<String, ObservationExtendedDto> observations, List<AttributeInstanceDto> datasetAndDimensionAttributes) {
        IndicatorObservationsExtendedVO indicatorObservations = new IndicatorObservationsExtendedVO();
        indicatorObservations.setGeographicalCodes(geoCodes);
        indicatorObservations.setTimeCodes(timeCodes);
        indicatorObservations.setMeasureCodes(measureCodes);
        indicatorObservations.setObservations(observations);
        indicatorObservations.setDatasetAndDimensionAttributes(datasetAndDimensionAttributes);
        return indicatorObservations;
    }

    @Override
    public List<IndicatorVersion> findIndicatorsVersionsPublishedWithSubjectCodeAndGeoCodeOrderedByLastUpdate(ServiceContext ctx, String subjectCode, String geoCode) throws MetamacException {
        // Validation
        InvocationValidator.checkFindIndicatorsVersionsPublishedWithSubjectCodeAndGeoCodeOrderedByLastUpdate(subjectCode, geoCode, null);

        return getIndicatorVersionLastValueCacheRepository().findLastNIndicatorsVersionsWithGeoCodeAndSubjectCodeOrderedByLastUpdate(subjectCode, geoCode, Integer.MAX_VALUE);
    }

    @Override
    public List<IndicatorVersionLastValue> findLastValueNLastIndicatorsVersionsWithSubjectCodeAndGeoCodeOrderedByLastUpdate(ServiceContext ctx, String subjectCode, String geoCode,
            List<MeasureDimensionTypeEnum> measureValues, int numResults) throws MetamacException {
        // Validation
        InvocationValidator.checkFindLastValueNLastIndicatorsVersionsWithSubjectCodeAndGeoCodeOrderedByLastUpdate(subjectCode, geoCode, measureValues, numResults, null);

        List<IndicatorVersion> indicatorsVersions = getIndicatorVersionLastValueCacheRepository().findLastNIndicatorsVersionsWithGeoCodeAndSubjectCodeOrderedByLastUpdate(subjectCode, geoCode,
                numResults);
        GeographicalValue geoValue = getGeographicalValueRepository().findGeographicalValueByCode(geoCode);

        List<IndicatorVersionLastValue> latestValues = new ArrayList<IndicatorVersionLastValue>();
        for (IndicatorVersion indicatorVersion : indicatorsVersions) {
            IndicatorVersionLastValue lastValue = retrieveLastValueForIndicatorVersion(indicatorVersion, geoValue, measureValues);
            if (lastValue != null) {
                latestValues.add(lastValue);
            }
        }
        return latestValues;
    }

    @Override
    public List<IndicatorVersionLastValue> findLastValueForIndicatorsVersionsWithGeoCodeOrderedByLastUpdate(ServiceContext ctx, List<String> indicatorsCodes, String geoCode,
            List<MeasureDimensionTypeEnum> measures) throws MetamacException {
        // Validation
        InvocationValidator.checkFindLastValueForIndicatorsVersionsWithGeoCodeOrderedByLastUpdate(indicatorsCodes, geoCode, measures, null);

        GeographicalValue geoValue = getGeographicalValueRepository().findGeographicalValueByCode(geoCode);
        List<IndicatorVersion> indicatorsVersions = new ArrayList<IndicatorVersion>();
        for (String indicatorCode : indicatorsCodes) {
            indicatorsVersions.add(getIndicatorVersionRepository().findPublishedIndicatorVersionByCode(indicatorCode));
        }

        List<IndicatorVersionLastValue> latestValues = new ArrayList<IndicatorVersionLastValue>();
        for (IndicatorVersion indicatorVersion : indicatorsVersions) {
            IndicatorVersionLastValue lastValue = retrieveLastValueForIndicatorVersion(indicatorVersion, geoValue, measures);
            if (lastValue != null) {
                latestValues.add(lastValue);
            }
        }

        ServiceUtils.sortLastValuesCache(latestValues);

        return latestValues;
    }

    @Override
    public List<IndicatorInstance> findIndicatorsInstancesInPublishedIndicatorsSystemWithGeoCodeOrderedByLastUpdate(ServiceContext ctx, String systemCode, String geoCode) throws MetamacException {
        // Validation
        InvocationValidator.checkFindIndicatorsInstancesInPublishedIndicatorsSystemWithGeoCodeOrderedByLastUpdate(systemCode, geoCode, null);

        return getIndicatorInstanceLastValueCacheRepository().findLastNIndicatorsInstancesWithGeoCodeInIndicatorsSystemOrderedByLastUpdate(systemCode, geoCode, Integer.MAX_VALUE);
    }

    @Override
    public List<IndicatorInstanceLastValue> findLastValueNLastIndicatorsInstancesInIndicatorsSystemWithGeoCodeOrderedByLastUpdate(ServiceContext ctx, String systemCode, String geoCode,
            List<MeasureDimensionTypeEnum> measureValues, int numResults) throws MetamacException {
        // Validation
        InvocationValidator.checkFindLastValueNLastIndicatorsInstancesInIndicatorsSystemWithGeoCodeOrderedByLastUpdate(systemCode, geoCode, measureValues, numResults, null);

        List<IndicatorInstance> indicatorsInstances = getIndicatorInstanceLastValueCacheRepository().findLastNIndicatorsInstancesWithGeoCodeInIndicatorsSystemOrderedByLastUpdate(systemCode, geoCode,
                numResults);
        GeographicalValue geoValue = getGeographicalValueRepository().findGeographicalValueByCode(geoCode);

        List<IndicatorInstanceLastValue> latestValues = new ArrayList<IndicatorInstanceLastValue>();
        for (IndicatorInstance indicatorInstance : indicatorsInstances) {
            IndicatorInstanceLastValue lastValue = retrieveLastValueForIndicatorInstance(indicatorInstance, geoValue, measureValues);
            if (lastValue != null) {
                latestValues.add(lastValue);
            }
        }
        return latestValues;
    }

    @Override
    public List<IndicatorInstanceLastValue> findLastValueForIndicatorsInstancesWithGeoCodeOrderedByLastUpdate(ServiceContext ctx, String systemCode, List<String> instancesCodes, String geoCode,
            List<MeasureDimensionTypeEnum> measures) throws MetamacException {
        // Validation
        InvocationValidator.checkFindLastValueForIndicatorsInstancesWithGeoCodeOrderedByLastUpdate(systemCode, instancesCodes, geoCode, measures, null);

        GeographicalValue geoValue = getGeographicalValueRepository().findGeographicalValueByCode(geoCode);
        List<IndicatorInstance> indicatorsInstances = new ArrayList<IndicatorInstance>();
        for (String instanceCode : instancesCodes) {
            IndicatorInstance indicatorInstance = getIndicatorInstanceRepository().findIndicatorInstanceInPublishedIndicatorSystem(systemCode, instanceCode);
            if (indicatorInstance != null) {
                indicatorsInstances.add(indicatorInstance);
            }
        }

        List<IndicatorInstanceLastValue> latestValues = new ArrayList<IndicatorInstanceLastValue>();
        for (IndicatorInstance indicatorInstance : indicatorsInstances) {
            IndicatorInstanceLastValue lastValue = retrieveLastValueForIndicatorInstance(indicatorInstance, geoValue, measures);
            if (lastValue != null) {
                latestValues.add(lastValue);
            }
        }

        ServiceUtils.sortLastValuesCache(latestValues);

        return latestValues;
    }

    private IndicatorInstanceLastValue retrieveLastValueForIndicatorInstance(IndicatorInstance indicatorInstance, GeographicalValue geoValue, List<MeasureDimensionTypeEnum> measureValues) {
        String indicatorUuuid = indicatorInstance.getIndicator().getUuid();
        String publishedVersionNumber = indicatorInstance.getIndicator().getDiffusionVersionNumber();
        IndicatorVersion diffusionVersion = getIndicatorVersionRepository().retrieveIndicatorVersion(indicatorUuuid, publishedVersionNumber);

        IndicatorInstanceLastValueCache lastValueCache = getIndicatorInstanceLastValueCacheRepository().retrieveLastValueCacheForIndicatorInstanceWithGeoCode(indicatorInstance.getUuid(),
                geoValue.getCode());
        String timeValueStr = lastValueCache.getLastTimeValue();
        try {
            TimeValue timeValue = TimeVariableUtils.parseTimeValue(timeValueStr);

            IndicatorInstanceLastValue lastValue = new IndicatorInstanceLastValue(indicatorInstance, geoValue, timeValue, lastValueCache.getLastDataUpdated());
            for (MeasureDimensionTypeEnum measure : measureValues) {
                ObservationExtendedDto observationDto = retrieveObservationExtended(diffusionVersion, geoValue, timeValue, measure);
                if (observationDto != null) {
                    lastValue.putObservation(measure, observationDto);
                }
            }
            return lastValue;
        } catch (MetamacException e) {
            LOG.warn("Found invalid time values in indicators instances last value " + timeValueStr, e);
            return null;
        }
    }

    private IndicatorVersionLastValue retrieveLastValueForIndicatorVersion(IndicatorVersion indicatorVersion, GeographicalValue geoValue, List<MeasureDimensionTypeEnum> measureValues) {

        IndicatorVersionLastValueCache lastValueCache = getIndicatorVersionLastValueCacheRepository().retrieveLastValueCacheForIndicatorVersionWithGeoCode(indicatorVersion.getIndicator().getUuid(),
                geoValue.getCode());
        String timeValueStr = lastValueCache.getLastTimeValue();
        try {
            TimeValue timeValue = TimeVariableUtils.parseTimeValue(timeValueStr);

            IndicatorVersionLastValue lastValue = new IndicatorVersionLastValue(indicatorVersion, geoValue, timeValue, indicatorVersion.getLastPopulateDate());
            for (MeasureDimensionTypeEnum measure : measureValues) {
                ObservationExtendedDto observationDto = retrieveObservationExtended(indicatorVersion, geoValue, timeValue, measure);
                if (observationDto != null) {
                    lastValue.putObservation(measure, observationDto);
                }
            }
            return lastValue;
        } catch (MetamacException e) {
            LOG.warn("Found invalid time values in indicator version last value " + timeValueStr, e);
            return null;
        }
    }

    private void buildLastValuesCache(ServiceContext ctx, IndicatorVersion indicatorVersion) throws MetamacException {
        LOG.info("Updating last value cache data for indicator uuid:" + indicatorVersion.getIndicator().getUuid() + " version: " + indicatorVersion.getVersionNumber());
        deleteIndicatorVersionLastValuesCache(indicatorVersion);

        buildIndicatorVersionLatestValuesCache(ctx, indicatorVersion);

        List<String> instancesUuids = findAllIndicatorInstancesPublishedWithIndicator(indicatorVersion.getIndicator().getUuid());
        for (String indicatorInstanceUuid : instancesUuids) {
            IndicatorInstance instance = getIndicatorInstanceRepository().findIndicatorInstance(indicatorInstanceUuid);

            deleteIndicatorInstanceLastValuesCache(indicatorInstanceUuid);

            // We have to transfer the indicatorVersion to this build instead of calculate inside.
            // If we calculate the published indicatorVersion inside we get an error because the metadata of the indicatorVersion has not be update.
            buildIndicatorInstanceLatestValuesCache(ctx, instance, indicatorVersion);
        }
        LOG.info("Updated last value cache data for indicator uuid:" + indicatorVersion.getIndicator().getUuid() + " version: " + indicatorVersion.getVersionNumber());
    }

    private void buildIndicatorVersionLatestValuesCache(ServiceContext ctx, IndicatorVersion indicatorVersion) throws MetamacException {
        List<String> geoCodesLeft = getCodesInGeographicalCodes(getIndicatorsCoverageService().retrieveGeographicalCodesInIndicatorVersion(ctx, indicatorVersion));
        List<TimeValue> timeValuesLeft = getIndicatorsCoverageService().retrieveTimeValuesInIndicatorVersion(ctx, indicatorVersion);

        while (!geoCodesLeft.isEmpty() && !timeValuesLeft.isEmpty()) {
            TimeValue lastTimeValue = TimeVariableUtils.findLatestTimeValue(timeValuesLeft);
            timeValuesLeft.remove(lastTimeValue);

            Set<String> foundGeoCodes = getGeoValuesInObservations(indicatorVersion, geoCodesLeft, lastTimeValue.getTimeValue());

            for (String geoCode : foundGeoCodes) {
                geoCodesLeft.remove(geoCode);

                IndicatorVersionLastValueCache cacheEntry = new IndicatorVersionLastValueCache(geoCode, indicatorVersion);
                cacheEntry.setLastTimeValue(lastTimeValue.getTimeValue());
                cacheEntry.setLastDataUpdated(indicatorVersion.getLastPopulateDate());
                getIndicatorVersionLastValueCacheRepository().save(cacheEntry);
            }
        }

    }

    private void deleteIndicatorVersionLastValuesCache(IndicatorVersion indicatorVersion) {
        getIndicatorVersionLastValueCacheRepository().deleteWithIndicatorVersion(indicatorVersion.getUuid());
    }

    @Override
    public void buildIndicatorInstanceLatestValuesCache(ServiceContext ctx, IndicatorInstance indicatorInstance, IndicatorVersion indicatorVersion) throws MetamacException {
        List<String> geoCodes = getCodesInGeographicalCodes(getIndicatorsCoverageService().retrieveGeographicalCodesInIndicatorInstanceWithIndicatorVersion(ctx, indicatorInstance, indicatorVersion));

        List<TimeValue> timeValues = getIndicatorsCoverageService().retrieveTimeValuesInIndicatorInstanceWithIndicatorVersion(ctx, indicatorInstance, indicatorVersion);

        List<String> geoValuesLeft = geoCodes;

        while (!geoValuesLeft.isEmpty() && !timeValues.isEmpty()) {
            TimeValue lastTimeValue = TimeVariableUtils.findLatestTimeValue(timeValues);
            timeValues.remove(lastTimeValue);

            Set<String> foundGeoCodes = getGeoValuesInObservations(indicatorVersion, geoValuesLeft, lastTimeValue.getTimeValue());

            for (String geoCode : foundGeoCodes) {
                geoValuesLeft.remove(geoCode);

                IndicatorInstanceLastValueCache cacheEntry = new IndicatorInstanceLastValueCache(geoCode, indicatorInstance);
                cacheEntry.setLastTimeValue(lastTimeValue.getTimeValue());
                cacheEntry.setLastDataUpdated(indicatorVersion.getLastPopulateDate());
                getIndicatorInstanceLastValueCacheRepository().save(cacheEntry);
            }
        }
    }

    private void deleteIndicatorInstanceLastValuesCache(String indicatorInstanceUuid) {
        getIndicatorInstanceLastValueCacheRepository().deleteWithIndicatorInstance(indicatorInstanceUuid);
    }

    private void rebuildCoveragesCache(ServiceContext ctx, IndicatorVersion indicatorVersion) throws MetamacException {
        rebuildGeoCoverageCache(indicatorVersion);

        rebuildMeasureCoverageCache(ctx, indicatorVersion);

        rebuildTimeCoverageCache(indicatorVersion);
    }

    private void rebuildGeoCoverageCache(IndicatorVersion indicatorVersion) throws MetamacException {
        LOG.info("Updating geo coverage cache for indicator uuid:" + indicatorVersion.getIndicator().getUuid() + " version: " + indicatorVersion.getVersionNumber());

        getIndicatorVersionGeoCoverageRepository().deleteCoverageForIndicatorVersion(indicatorVersion);

        buildIndicatorVersionGeoCoverageCache(indicatorVersion);

        LOG.info("Updated geo coverage cache for indicator uuid:" + indicatorVersion.getIndicator().getUuid() + " version: " + indicatorVersion.getVersionNumber());
    }

    private void buildIndicatorVersionGeoCoverageCache(IndicatorVersion indicatorVersion) throws MetamacException {
        List<GeographicalValue> geoValues = calculateGeographicalValuesInIndicatorVersionFromData(indicatorVersion);

        for (GeographicalValue geoValue : geoValues) {
            IndicatorVersionGeoCoverage geoCoverage = new IndicatorVersionGeoCoverage(geoValue, indicatorVersion);
            getIndicatorVersionGeoCoverageRepository().save(geoCoverage);
        }
    }

    private List<GeographicalValue> calculateGeographicalValuesInIndicatorVersionFromData(IndicatorVersion indicatorVersion) throws MetamacException {
        checkIndicatorVersionHasDataPopulated(indicatorVersion);
        try {
            List<String> geographicalCodesInIndicator = findCodesForDimensionInIndicator(indicatorVersion, IndicatorDataDimensionTypeEnum.GEOGRAPHICAL);
            List<GeographicalValue> geographicalValuesInIndicator = getGeographicalValueRepository().findGeographicalValuesByCodes(geographicalCodesInIndicator);
            ServiceUtils.sortGeographicalValuesList(geographicalValuesInIndicator);
            return geographicalValuesInIndicator;
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.INDICATOR_FIND_DIMENSION_CODES_ERROR, indicatorVersion.getIndicator().getUuid(),
                    ServiceExceptionParameters.INDICATOR_DATA_DIMENSION_TYPE_GEOGRAPHICAL);
        }
    }

    private void rebuildMeasureCoverageCache(ServiceContext ctx, IndicatorVersion indicatorVersion) throws MetamacException {
        LOG.info("Updating measure coverage cache for indicator uuid:" + indicatorVersion.getIndicator().getUuid() + " version: " + indicatorVersion.getVersionNumber());

        getIndicatorVersionMeasureCoverageRepository().deleteCoverageForIndicatorVersion(indicatorVersion);

        buildIndicatorVersionMeasureCoverageCache(ctx, indicatorVersion);

        LOG.info("Updated measure coverage cache for indicator uuid:" + indicatorVersion.getIndicator().getUuid() + " version: " + indicatorVersion.getVersionNumber());
    }

    private void buildIndicatorVersionMeasureCoverageCache(ServiceContext ctx, IndicatorVersion indicatorVersion) throws MetamacException {
        List<MeasureValue> measureValues = calculateMeasureValuesInIndicatorVersionFromData(ctx, indicatorVersion);
        for (MeasureValue measureValue : measureValues) {
            IndicatorVersionMeasureCoverage measureCoverage = new IndicatorVersionMeasureCoverage(measureValue.getMeasureValue().getName(), indicatorVersion);
            Translation translation = getMeasureValueTranslation(measureValue);
            measureCoverage.setTranslation(translation);
            getIndicatorVersionMeasureCoverageRepository().save(measureCoverage);
        }
    }

    protected Translation getMeasureValueTranslation(MeasureValue measureValue) {
        String translationCode = new StringBuilder().append(IndicatorsConstants.TRANSLATION_MEASURE_DIMENSION).append(".").append(measureValue.getMeasureValue().name()).toString();
        return getTranslationRepository().findTranslationByCode(translationCode);
    }

    private List<MeasureValue> calculateMeasureValuesInIndicatorVersionFromData(ServiceContext ctx, IndicatorVersion indicatorVersion) throws MetamacException {
        checkIndicatorVersionHasDataPopulated(indicatorVersion);
        try {
            List<String> measureCodesInIndicator = findCodesForDimensionInIndicator(indicatorVersion, IndicatorDataDimensionTypeEnum.MEASURE);
            return getIndicatorsSystemsService().retrieveMeasuresValues(ctx, measureCodesInIndicator);
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.INDICATOR_FIND_DIMENSION_CODES_ERROR, indicatorVersion.getIndicator().getUuid(),
                    ServiceExceptionParameters.INDICATOR_DATA_DIMENSION_TYPE_TIME);
        }
    }

    private void rebuildTimeCoverageCache(IndicatorVersion indicatorVersion) throws MetamacException {
        LOG.info("Updating time coverage cache for indicator uuid:" + indicatorVersion.getIndicator().getUuid() + " version: " + indicatorVersion.getVersionNumber());

        getIndicatorVersionTimeCoverageRepository().deleteCoverageForIndicatorVersion(indicatorVersion);

        buildIndicatorVersionTimeCoverageCache(indicatorVersion);

        LOG.info("Updated time coverage cache for indicator uuid:" + indicatorVersion.getIndicator().getUuid() + " version: " + indicatorVersion.getVersionNumber());
    }

    private void buildIndicatorVersionTimeCoverageCache(IndicatorVersion indicatorVersion) throws MetamacException {
        List<String> timeCodes = calculateTimeCodesInIndicatorVersionFromData(indicatorVersion);

        List<IstacTimeGranularityEnum> granularities = getTimeCodesGranularities(timeCodes);

        Map<IstacTimeGranularityEnum, Translation> granularitiesTranslations = getTimeGranularitiesTranslations(granularities);

        Map<String, Translation> translations = getTimeCodesTranslations(timeCodes);

        for (String timeCode : timeCodes) {
            TimeValue timeValue = TimeVariableUtils.parseTimeValue(timeCode);
            IstacTimeGranularityEnum timeGranularity = timeValue.getGranularity();

            IndicatorVersionTimeCoverage timeCoverage = new IndicatorVersionTimeCoverage(timeCode, indicatorVersion);
            timeCoverage.setTimeGranularity(timeGranularity.getName());
            timeCoverage.setTranslation(translations.get(timeCode));
            timeCoverage.setGranularityTranslation(granularitiesTranslations.get(timeGranularity));

            getIndicatorVersionTimeCoverageRepository().save(timeCoverage);
        }
    }

    private Map<String, Translation> getTimeCodesTranslations(List<String> timeCodes) throws MetamacException {
        List<String> translationCodes = new ArrayList<String>();
        for (String timeCode : timeCodes) {
            String translationCode = TimeVariableUtils.getTimeValueTranslationCode(timeCode);
            translationCodes.add(translationCode);
        }
        Map<String, Translation> translations = getTranslationRepository().findTranslationsByCodes(translationCodes);
        Map<String, Translation> translationsByTimeCode = new HashMap<String, Translation>();
        for (String timeCode : timeCodes) {
            String translationCode = TimeVariableUtils.getTimeValueTranslationCode(timeCode);
            translationsByTimeCode.put(timeCode, translations.get(translationCode));
        }
        return translationsByTimeCode;
    }

    private Map<IstacTimeGranularityEnum, Translation> getTimeGranularitiesTranslations(List<IstacTimeGranularityEnum> granularities) throws MetamacException {
        List<String> translationCodes = new ArrayList<String>();
        for (IstacTimeGranularityEnum granularity : granularities) {
            String translationCode = TimeVariableUtils.getTimeGranularityTranslationCode(granularity);
            translationCodes.add(translationCode);
        }

        Map<String, Translation> translations = getTranslationRepository().findTranslationsByCodes(translationCodes);
        Map<IstacTimeGranularityEnum, Translation> translationsByGranularity = new HashMap<IstacTimeGranularityEnum, Translation>();
        for (IstacTimeGranularityEnum granularity : granularities) {
            String translationCode = TimeVariableUtils.getTimeGranularityTranslationCode(granularity);
            translationsByGranularity.put(granularity, translations.get(translationCode));
        }
        return translationsByGranularity;
    }

    private List<IstacTimeGranularityEnum> getTimeCodesGranularities(List<String> timeCodes) throws MetamacException {
        Set<IstacTimeGranularityEnum> granularities = new HashSet<IstacTimeGranularityEnum>();
        for (String timeCode : timeCodes) {
            granularities.add(TimeVariableUtils.guessTimeGranularity(timeCode));
        }

        return new ArrayList<IstacTimeGranularityEnum>(granularities);
    }

    private List<String> calculateTimeCodesInIndicatorVersionFromData(IndicatorVersion indicatorVersion) throws MetamacException {
        checkIndicatorVersionHasDataPopulated(indicatorVersion);
        try {
            return findCodesForDimensionInIndicator(indicatorVersion, IndicatorDataDimensionTypeEnum.TIME);
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.INDICATOR_FIND_DIMENSION_CODES_ERROR, indicatorVersion.getIndicator().getUuid(),
                    ServiceExceptionParameters.INDICATOR_DATA_DIMENSION_TYPE_TIME);
        }
    }

    private Set<String> getGeoValuesInObservations(IndicatorVersion indicatorVersion, List<String> geoCodes, String timeValue) throws MetamacException {

        List<ConditionDimensionDto> conditions = new ArrayList<ConditionDimensionDto>();

        ConditionDimensionDto geoCondition = new ConditionDimensionDto();
        geoCondition.setDimensionId(GEO_DIMENSION);
        geoCondition.setCodesDimension(geoCodes);
        conditions.add(geoCondition);

        ConditionDimensionDto timeCondition = new ConditionDimensionDto();
        timeCondition.setDimensionId(TIME_DIMENSION);
        timeCondition.setCodesDimension(Arrays.asList(timeValue));
        conditions.add(timeCondition);

        Map<String, ObservationDto> observations;
        try {
            String datasetId = indicatorVersion.getDataRepositoryId();
            observations = datasetRepositoriesServiceFacade.findObservationsByDimensions(datasetId, conditions);
            Set<String> foundGeoCodes = new HashSet<String>();
            for (ObservationDto obs : observations.values()) {
                String geoCode = null;
                for (CodeDimensionDto codeDim : obs.getCodesDimension()) {
                    if (GEO_DIMENSION.equals(codeDim.getDimensionId())) {
                        geoCode = codeDim.getCodeDimensionId();
                    }
                }
                foundGeoCodes.add(geoCode);
            }
            return foundGeoCodes;
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.DATA_RETRIEVE_ERROR);
        }
    }

    /**
     * Retrieve observation from a specific IndicatorVersion
     *
     * @param indicatorVersion
     * @param geoValue
     * @param timeValue
     * @param measureDimension
     * @return
     */
    private ObservationExtendedDto retrieveObservationExtended(IndicatorVersion indicatorVersion, GeographicalValue geoValue, TimeValue timeValue, MeasureDimensionTypeEnum measureDimension) {
        List<ConditionDimensionDto> conditions = new ArrayList<ConditionDimensionDto>();

        ConditionDimensionDto geoCondition = new ConditionDimensionDto();
        geoCondition.setDimensionId(GEO_DIMENSION);
        geoCondition.setCodesDimension(Arrays.asList(geoValue.getCode()));

        ConditionDimensionDto timeCondition = new ConditionDimensionDto();
        timeCondition.setDimensionId(TIME_DIMENSION);
        timeCondition.setCodesDimension(Arrays.asList(timeValue.getTimeValue()));

        ConditionDimensionDto measureCondition = new ConditionDimensionDto();
        measureCondition.setDimensionId(MEASURE_DIMENSION);
        measureCondition.setCodesDimension(Arrays.asList(measureDimension.getName()));

        conditions.add(geoCondition);
        conditions.add(timeCondition);
        conditions.add(measureCondition);

        Map<String, ObservationExtendedDto> singleObservation;
        try {
            String datasetId = indicatorVersion.getDataRepositoryId();
            singleObservation = datasetRepositoriesServiceFacade.findObservationsExtendedByDimensions(datasetId, conditions);
            if (singleObservation.values().size() > 0) {
                return (ObservationExtendedDto) singleObservation.values().toArray()[0];
            }
        } catch (ApplicationException e) {
            LOG.error("Error retrieving observation, which should be the only one", e);
        }
        return null;
    }

    /*
     * Given some conditions this method ensures that:
     * - In geographical conditions only the given values are specified
     * - In time conditions only the given values are specified
     */

    private List<String> getCodesInGeographicalCodes(List<GeographicalCodeVO> geoValueCodes) {
        List<String> geoCodes = new ArrayList<String>();
        for (GeographicalCodeVO geoValue : geoValueCodes) {
            geoCodes.add(geoValue.getCode());
        }
        return geoCodes;
    }

    private List<String> getCodesInMeasureValues(List<MeasureValue> values) {
        List<String> codes = new ArrayList<String>();
        for (MeasureValue measure : values) {
            codes.add(measure.getMeasureValue().getName());
        }
        return codes;
    }

    /* Private methods */

    private List<String> findCodesForDimensionInIndicator(IndicatorVersion indicatorVersion, IndicatorDataDimensionTypeEnum dimension) throws ApplicationException {
        Map<String, List<String>> conditions = datasetRepositoriesServiceFacade.findCodeDimensions(indicatorVersion.getDataRepositoryId());
        return conditions.get(dimension.name());
    }

    private Map<String, ObservationDto> findObservationsByDimensions(IndicatorVersion indicatorVersion, List<ConditionDimensionDto> conditions) throws MetamacException, ApplicationException {
        checkIndicatorVersionHasDataPopulated(indicatorVersion);

        return fillEmptyDataCross(datasetRepositoriesServiceFacade.findObservationsByDimensions(indicatorVersion.getDataRepositoryId(), conditions));
    }

    private Map<String, ObservationExtendedDto> findObservationsExtendedByDimensions(IndicatorVersion indicatorVersion, List<ConditionDimensionDto> conditions)
            throws MetamacException, ApplicationException {

        checkIndicatorVersionHasDataPopulated(indicatorVersion);

        String datasetId = indicatorVersion.getDataRepositoryId();
        return datasetRepositoriesServiceFacade.findObservationsExtendedByDimensions(datasetId, conditions);
    }

    private Map<String, ObservationDto> fillEmptyDataCross(Map<String, ObservationDto> observations) {
        if (observations != null) {
            Set<String> keys = observations.keySet();
            Set<String> geoCodes = new HashSet<String>();
            Set<String> timeCodes = new HashSet<String>();
            Set<String> measureCodes = new HashSet<String>();
            for (String key : keys) {
                String[] codes = key.split("#");
                geoCodes.add(codes[0]);
                timeCodes.add(codes[1]);
                measureCodes.add(codes[2]);
            }
            for (String geoCode : geoCodes) {
                for (String timeCode : timeCodes) {
                    for (String measureCode : measureCodes) {
                        String uniqueKey = geoCode + "#" + timeCode + "#" + measureCode;
                        ObservationDto obs = observations.get(uniqueKey);
                        if (obs == null) {
                            ObservationDto newObs = new ObservationDto();
                            newObs.setPrimaryMeasure(null);
                            CodeDimensionDto geoCodeDimDto = new CodeDimensionDto(GEO_DIMENSION, geoCode);
                            CodeDimensionDto timeCodeDimDto = new CodeDimensionDto(TIME_DIMENSION, timeCode);
                            CodeDimensionDto measureCodeDimDto = new CodeDimensionDto(MEASURE_DIMENSION, measureCode);
                            newObs.getCodesDimension().add(geoCodeDimDto);
                            newObs.getCodesDimension().add(timeCodeDimDto);
                            newObs.getCodesDimension().add(measureCodeDimDto);
                            observations.put(uniqueKey, newObs);
                        }
                    }
                }
            }
        }
        return observations;
    }

    @Override
    public IndicatorVersion getIndicatorPublishedVersion(ServiceContext ctx, String indicatorUuid) throws MetamacException {
        Indicator indicator = getIndicatorRepository().retrieveIndicator(indicatorUuid);
        if (indicator.getIsPublished()) {
            return getIndicatorVersion(indicatorUuid, indicator.getDiffusionVersionNumber());
        } else {
            throw new MetamacException(ServiceExceptionType.INDICATOR_IN_DIFFUSION_NOT_FOUND, indicatorUuid);
        }
    }

    private IndicatorVersion getIndicatorLastVersion(String indicatorUuid) throws MetamacException {
        Indicator indicator = getIndicatorRepository().retrieveIndicator(indicatorUuid);

        if (indicator.getProductionVersionNumber() != null) {
            return getIndicatorVersion(indicatorUuid, indicator.getProductionVersionNumber());
        } else {
            if (indicator.getIsPublished()) {
                return getIndicatorVersion(indicatorUuid, indicator.getDiffusionVersionNumber());
            } else {
                throw new MetamacException(ServiceExceptionType.INDICATOR_VERSION_LAST_ARCHIVED, indicatorUuid);
            }
        }
    }

    private IndicatorVersion getIndicatorVersion(String indicatorUuid, String indicatorVersionNumber) throws MetamacException {
        IndicatorVersion indicatorVersion = getIndicatorVersionRepository().retrieveIndicatorVersion(indicatorUuid, indicatorVersionNumber);
        if (indicatorVersion != null) {
            return indicatorVersion;
        } else {
            throw new MetamacException(ServiceExceptionType.INDICATOR_VERSION_NOT_FOUND, indicatorUuid, indicatorVersionNumber);
        }
    }

    private IndicatorInstance getIndicatorInstance(String indicatorInstanceUuid) throws MetamacException {
        IndicatorInstance indInstance = getIndicatorInstanceRepository().findIndicatorInstance(indicatorInstanceUuid);
        if (indInstance != null) {
            return indInstance;
        } else {
            throw new MetamacException(ServiceExceptionType.INDICATOR_INSTANCE_NOT_FOUND, indicatorInstanceUuid);
        }
    }

    private void checkIndicatorVersionPopulateCapabilities(IndicatorVersion indicatorVersion) throws MetamacException {
        List<DataSource> dataSources = indicatorVersion.getDataSources();
        if (dataSources.size() != 0) {
            for (DataSource dataSource : dataSources) {
                if (dataSource.getAbsoluteMethod() != null && indicatorVersion.getQuantity().getDecimalPlaces() == null) {
                    throw new MetamacException(ServiceExceptionType.DATA_POPULATE_NO_DECIMAL_PLACES, indicatorVersion.getIndicator().getUuid(), indicatorVersion.getVersionNumber());
                }
            }
        }
    }

    private void checkDataSourcesDataCompatibility(List<DataSource> dataSources, Map<String, Data> dataCache) throws MetamacException {
        List<MetamacExceptionItem> exceptionItems = new ArrayList<MetamacExceptionItem>();
        for (DataSource dataSource : dataSources) {
            Data data = dataCache.get(dataSource.getQueryUuid());
            exceptionItems.addAll(DataSourceCompatibilityChecker.check(dataSource, data));
        }
        if (exceptionItems.size() > 0) {
            throw new MetamacException(exceptionItems);
        }
    }

    private List<IndicatorVersion> markIndicatorsVersionWhichNeedsUpdateDueToJsonStatUpdate(ServiceContext ctx) throws MetamacException {

        long startTime = System.currentTimeMillis();
        int downloadCount = 0;

        List<String> dataDefinitionsUuids = new ArrayList<>();
        List<IndicatorVersion> indicatorsVersions = getJsonStatIndicatorsVersions();
        List<IndicatorVersion> indicatorsVersionsFailed = new ArrayList<>();

        for (IndicatorVersion indicatorVersion : indicatorsVersions) {
            for (DataSource dataSource : indicatorVersion.getDataSources()) {
                if (QueryEnvironmentEnum.JSON_STAT.equals(dataSource.getQueryEnvironment())) {
                    downloadCount++;
                    try {
                        // updated is parsed at day granularity (see retrieveJsonStatUpdatedDate), so a same-day
                        // republication after this indicator's own same-day populate is NOT detected until the
                        // next calendar day. Known limitation of this emergency fallback; use the per-indicator
                        // manual reload in the internal web for same-day cases.
                        DateTime jsonStatDataUpdated = retrieveJsonStatUpdatedDate(ctx, dataSource.getQueryUuid());
                        LOG.debug("JSON-Stat Update: {}, Indicator lastPopulateDate: {}", jsonStatDataUpdated, indicatorVersion.getLastPopulateDate());
                        if ((indicatorVersion.getLastPopulateDate() == null || indicatorVersion.getLastPopulateDate().isBefore(jsonStatDataUpdated))
                                && !dataDefinitionsUuids.contains(dataSource.getQueryUuid())) {
                            dataDefinitionsUuids.add(dataSource.getQueryUuid());
                            LOG.debug("Indicator {} will be marked for data update", indicatorVersion.getCode());
                        }
                    } catch (MetamacException e) {
                        boolean firstOfEpisode = indicatorVersion.getConsecutivePopulationFailures() == 0;
                        registerPopulationFailure(indicatorVersion);
                        if (firstOfEpisode) {
                            LOG.error("Error retrieving the JSON-stat file of the indicator {}", indicatorVersion.getCode(), e);
                        } else {
                            LOG.error("Error retrieving the JSON-stat file of the indicator {}: consecutive failure #{} since {}",
                                    new Object[]{indicatorVersion.getCode(), indicatorVersion.getConsecutivePopulationFailures(), indicatorVersion.getFirstPopulationFailureDate()});
                        }
                        indicatorsVersionsFailed.add(indicatorVersion);
                    }
                }
            }
        }
        markIndicatorsVersionWhichNeedsUpdate(ctx, dataDefinitionsUuids);

        LOG.info("Finished JSON-stat update detection: {} downloads in {} ms", downloadCount, System.currentTimeMillis() - startTime);

        return indicatorsVersionsFailed;
    }

    // Deliberately does NOT call retrieveJsonStatData: that method also maps geographical codes via
    // SRM, which is unnecessary here (only `updated` is read) and can throw
    // GEOGRAPHICAL_VARIABLE_ELEMENT_NOT_FOUND_WITH_CODE, a false detection failure unrelated to
    // whether the file actually changed.
    private DateTime retrieveJsonStatUpdatedDate(ServiceContext ctx, String uuid) throws MetamacException {
        try {
            String json = getIndicatorsDataProviderService().retrieveJsonStat(ctx, uuid);
            JsonStatData jsonStatData = jsonToJsonStatData(json);
            return DateTimeFormat.forPattern("yyyy-MM-dd").parseDateTime(jsonStatData.getUpdated());
        } catch (MetamacException e) {
            throw e;
        } catch (Exception e) {
            throw new MetamacException(e, ServiceExceptionType.JSON_STAT_RETRIEVE_ERROR, uuid);
        }
    }

    private List<IndicatorVersion> getJsonStatIndicatorsVersions() {

        List<ConditionalCriteria> conditions = new ArrayList<ConditionalCriteria>();
        conditions.add(ConditionalCriteria.equal(IndicatorVersionProperties.dataSources().queryEnvironment(), QueryEnvironmentEnum.JSON_STAT));
        conditions.add(ConditionalCriteria.not(ConditionalCriteria.equal(IndicatorVersionProperties.procStatus(), IndicatorProcStatusEnum.ARCHIVED)));

        return getIndicatorVersionRepository().findByCondition(conditions, PagingParameter.noLimits()).getValues();
    }

    private void markIndicatorsVersionWhichNeedsUpdateDueToMetamacUpdate(ServiceContext ctx, String urn) throws MetamacException {
        List<String> dataDefinitionsUuids = new ArrayList<>(1);

        if (!StringUtils.isEmpty(urn)) {
            dataDefinitionsUuids.add(urn);
        }
        markIndicatorsVersionWhichNeedsUpdate(ctx, dataDefinitionsUuids);

    }

    private void markIndicatorsVersionWhichNeedsUpdate(ServiceContext ctx, List<String> dataDefinitionsUuids) throws MetamacException {
        List<IndicatorVersion> pendingIndicators = getIndicatorVersionRepository().findIndicatorsVersionLinkedToAnyDataUuids(dataDefinitionsUuids);
        markIndicatorsNeedsUpdate(pendingIndicators);
    }

    // No more inconsistent data, no more needs update, update last populate date.
    // Also resets the population failure streak: success clears it, whatever it was.
    private void markIndicatorVersionAsDataUpdated(ServiceContext ctx, IndicatorVersion indicatorVersion) {
        indicatorVersion.setNeedsUpdate(Boolean.FALSE);
        indicatorVersion.setLastPopulateDate(new DateTime());
        LastUpdateUtils.markLastUpdate(ctx, indicatorVersion);
        indicatorVersion.setConsecutivePopulationFailures(0);
        indicatorVersion.setFirstPopulationFailureDate(null);
        indicatorVersion.setLastPopulationFailureDate(null);
        indicatorVersion = getIndicatorVersionRepository().save(indicatorVersion);
        markIndicatorInstancesAsDataUpdated(ctx, indicatorVersion);
    }

    // Propagation of lastUpdate to the containing system version now happens in
    // propagateLastUpdateToSystems, at the end of populateIndicatorVersionData, in its own
    // retried transaction (REQUIRES_NEW) instead of a native SQL UPDATE that bypassed optimistic locking.
    private void markIndicatorInstancesAsDataUpdated(ServiceContext ctx, IndicatorVersion indicatorVersion) {
        for (IndicatorInstance instance : indicatorVersion.getIndicator().getIndicatorsInstances()) {
            instance.setLastPopulateDate(new DateTime());
            getIndicatorInstanceRepository().save(instance);
        }
    }

    // NOTE: this used to carry @Transactional(value = "txManager"), which never did anything: the
    // annotation is only processed with <tx:annotation-driven>, which this repo does not have (the
    // only transaction boundary is the AOP txAdvice on *ServiceFacade methods). Left as a plain
    // private method — it already only ever runs inside an already-open facade transaction.
    private void markIndicatorsNeedsUpdate(List<IndicatorVersion> indicatorsVersion) throws MetamacException {
        for (IndicatorVersion indicatorVersion : indicatorsVersion) {
            indicatorVersion.setNeedsUpdate(Boolean.TRUE);
            getIndicatorVersionRepository().save(indicatorVersion);
        }
    }

    private void markIndicatorVersionNeedsUpdate(String indicatorUuid, String versionNumber) {
        try {
            IndicatorVersion indicatorVersion = getIndicatorVersionRepository().retrieveIndicatorVersion(indicatorUuid, versionNumber);
            if (indicatorVersion != null) {
                markIndicatorsNeedsUpdate(Collections.singletonList(indicatorVersion));
            }
        } catch (Exception e) {
            LOG.error("Error marking needsUpdate for indicator {} version {}", new Object[]{indicatorUuid, versionNumber, e});
        }
    }

    /*
     * Given an indicator, the old dataset repository is replaced and deleted and a new one is assigned
     */
    @Override
    public IndicatorVersion setDatasetRepositoryDeleteOldOne(ServiceContext ctx, IndicatorVersion indicatorVersion, DatasetRepositoryDto datasetRepoDto) throws MetamacException {
        String oldDatasetId = indicatorVersion.getDataRepositoryId();
        indicatorVersion.setDataRepositoryId(datasetRepoDto.getDatasetId());
        indicatorVersion.setDataRepositoryTableName(datasetRepoDto.getTableName());
        IndicatorVersion updatedIndicatorVerison = getIndicatorVersionRepository().save(indicatorVersion);
        if (oldDatasetId != null) {
            try {
                datasetRepositoriesServiceFacade.deleteDatasetRepository(oldDatasetId);
            } catch (Exception e) {
                getNoticesRestInternalService().createDeleteDatasetErrorBackgroundNotification(indicatorVersion, oldDatasetId);
                LOG.error("Old dataset repository with id " + oldDatasetId + " could not be deleted", e);
            }
        }
        return updatedIndicatorVerison;
    }

    /*
     * Given a DataOperation and its Data, A list of observations is created
     */
    private List<ObservationExtendedDto> createObservationsFromDataOperationData(DataOperation dataOperation, Data data, String datasetId) throws MetamacException {
        // Get geographic and time values
        List<String> geoValues = getGeographicValue(dataOperation, data);
        List<String> timeValues = getTimeValue(dataOperation, data);

        if (RateDerivationMethodTypeEnum.LOAD.equals(dataOperation.getMethodType())) {
            return createObservationsFromDataOperationJson(dataOperation, data, geoValues, timeValues);
        } else if (RateDerivationMethodTypeEnum.CALCULATE.equals(dataOperation.getMethodType())) {
            return createObservationsFromCalculation(dataOperation, datasetId, geoValues, timeValues);
        } else {
            throw new MetamacException(ServiceExceptionType.DATA_POPULATE_UNKNOWN_METHOD_TYPE, dataOperation.getMethodType());
        }
    }

    private List<ObservationExtendedDto> createObservationsFromCalculation(DataOperation dataOperation, String datasetId, List<String> geoValues, List<String> timeValues) throws MetamacException {
        List<ObservationExtendedDto> observations = new ArrayList<ObservationExtendedDto>();
        for (String geoVal : geoValues) {

            for (String timeVal : timeValues) {
                ObservationExtendedDto observation = getCalculatedValue(dataOperation, datasetId, geoVal, timeVal);

                checkMaxObservationValueLength(dataOperation, observation);

                observations.add(observation);
            }
        }
        return observations;
    }

    private List<ObservationExtendedDto> createObservationsFromDataOperationJson(DataOperation dataOperation, Data data, List<String> geoValues, List<String> timeValues) throws MetamacException {
        List<ObservationExtendedDto> observations = new ArrayList<ObservationExtendedDto>();

        for (String geoVal : geoValues) {
            for (String timeVal : timeValues) {
                // Map for querying the data from the json
                Map<String, String> varCodesForQueryJson = new HashMap<String, String>();

                // Only include geographical and time values if a variable has been selected
                if (dataOperation.hasGeographicalVariable()) {
                    varCodesForQueryJson.put(dataOperation.getGeographicalVariable(), geoVal);
                }
                if (dataOperation.hasTimeVariable()) {
                    varCodesForQueryJson.put(dataOperation.getTimeVariable(), timeVal);
                }
                for (DataSourceVariable var : dataOperation.getOtherVariables()) {
                    varCodesForQueryJson.put(var.getVariable(), var.getCategory());
                }

                ObservationExtendedDto observation = getObservationValue(dataOperation, data, varCodesForQueryJson, geoVal, timeVal);
                checkMaxObservationValueLength(dataOperation, observation);
                observations.add(observation);

            }
        }
        return observations;
    }

    protected void checkMaxObservationValueLength(DataOperation dataOperation, ObservationExtendedDto observation) throws MetamacException {
        // check observation length
        if (observation.getPrimaryMeasure() != null && observation.getPrimaryMeasure().length() > MAX_MEASURE_LENGTH) {
            throw new MetamacException(ServiceExceptionType.DATA_POPULATE_WRONG_OBSERVATION_VALUE_LENGTH, dataOperation.getDataSourceUuid(), observation.getPrimaryMeasure(), MAX_MEASURE_LENGTH);
        }
    }

    private void deleteDatasetRepositoryIfExists(DatasetRepositoryDto datasetRepositoryDto) {
        try {
            if (datasetRepositoryDto != null && datasetRepositoryDto.getDatasetId() != null) {
                datasetRepositoriesServiceFacade.deleteDatasetRepository(datasetRepositoryDto.getDatasetId());
            }
        } catch (ApplicationException e) {
            LOG.error("Temporal Dataset repository could not be deleted DatasetId:" + datasetRepositoryDto.getDatasetId(), e);
        }
    }

    /*
     * Retrieve data from IndicatorDataProvider
     * The data is not always asked to the service, sometimes the requested data is in the data cache.
     */
    private Map<String, Data> retrieveDatasFromProvider(ServiceContext ctx, List<DataSource> dataSources) throws MetamacException {
        Map<String, Data> dataCache = new HashMap<String, Data>();

        for (DataSource dataSource : dataSources) {
            try {

                Data data = dataCache.get(dataSource.getQueryUuid());

                if (data != null) {
                    return dataCache;
                }

                // Recalculate
                if (StringUtils.startsWithIgnoreCase(dataSource.getQueryUuid(), UrnUtils.URN_SIEMAC_CLASS_QUERY_PREFIX)) {
                    // Fetch all languages: null lang parameter returns all available locales, needed for i18n attributes
                    String languageDefault = configurationService.retrieveLanguageDefault();
                    Query query = statisticalResoucesRestExternalService.retrieveQueryByUrn(dataSource.getQueryUuid(), null,
                            es.gobcan.istac.indicators.core.service.StatisticalResoucesRestExternalService.QueryFetchEnum.ALL);
                    QueryMetamacUtils queryMetamacUtils = new QueryMetamacUtils(srmRestInternalService, query, languageDefault);
                    data = queryMetamacUtils.queryMetamacToData();

                } else if (StringUtils.startsWithIgnoreCase(dataSource.getQueryUuid(), UrnUtils.URN_SIEMAC_CLASS_DATASET_PREFIX)) {
                    // Fetch all languages: null lang parameter returns all available locales, needed for i18n attributes
                    String languageDefault = configurationService.retrieveLanguageDefault();
                    Dataset dataset = statisticalResoucesRestExternalService.retrieveLastVersionDatasetByUrn(dataSource.getQueryUuid(), null,
                            es.gobcan.istac.indicators.core.service.StatisticalResoucesRestExternalService.QueryFetchEnum.ALL);
                    DatasetMetamacUtils datasetMetamacUtils = new DatasetMetamacUtils(srmRestInternalService, dataset, languageDefault);
                    data = datasetMetamacUtils.datasetMetamacToData();

                } else if (JsonStatUtils.checkUuidIsUrl(dataSource.getQueryUuid())) {
                    String json = getIndicatorsDataProviderService().retrieveJsonStat(ctx, dataSource.getQueryUuid());
                    JsonStatData jsonStatData = jsonToJsonStatData(json);
                    Map<String, String> variableElementsByCodesOfCodelist = getVariableElementsIdByCodeOfCodelist();
                    data = JsonStatUtils.jsonStatDataToData(dataSource.getQueryUuid(), jsonStatData, variableElementsByCodesOfCodelist);
                }
                dataCache.put(dataSource.getQueryUuid(), data);
            } catch (MetamacException e) {
                throw e;
            } catch (Exception e) {
                LOG.error("Unexpected error retrieving data for  {} : ", dataSource != null ? dataSource.getQueryUuid() : " unknown datasource ", e);
                throw new MetamacException(e, ServiceExceptionType.DATA_POPULATE_RETRIEVE_DATA_ERROR, dataSource.getQueryUuid(), dataSource.getUuid());
            }
        }
        return dataCache;
    }

    /*
     * Returns the geographic value whether a geographical variable has been selected or a value
     * has been fixed
     */
    private List<String> getGeographicValue(DataOperation dataOperation, Data data) throws MetamacException {
        List<String> geoValues = null;
        // Check whether geographical variable is fixed or not
        if (dataOperation.hasGeographicalVariable()) {
            geoValues = new ArrayList<String>();
            List<String> geoCodesProvided = data.getValueCodes().get(dataOperation.getGeographicalVariable());
            List<String> unknownCodes = new ArrayList<String>();
            for (String geoCode : geoCodesProvided) {
                GeographicalValue geoValue = getGeographicalValueRepository().findGeographicalValueByCode(geoCode);
                if (geoValue != null) {
                    geoValues.add(geoCode);
                } else {
                    unknownCodes.add(geoCode);
                }
            }
            if (unknownCodes.size() > 0) {
                String codes = StringUtils.join(unknownCodes, ",");
                throw new MetamacException(ServiceExceptionType.DATA_POPULATE_UNKNOWN_GEOGRAPHIC_VALUE, dataOperation.getDataSourceUuid(), dataOperation.getDataSource().getQueryUuid(), codes);
            }
        } else {
            geoValues = new ArrayList<String>();
            GeographicalValue geoVal = dataOperation.getGeographicalValue();
            geoValues.add(geoVal.getCode());
        }
        return geoValues;
    }

    /*
     * Returns the time value whether a geographical variable has been selected or a value
     * has been fixed
     */
    private List<String> getTimeValue(DataOperation dataOperation, Data data) throws MetamacException {
        List<String> timeValues = null;
        // Check whether time variable is fixed or not
        if (dataOperation.hasTimeVariable()) {
            timeValues = data.getValueCodes().get(dataOperation.getTimeVariable());

            timeValues = new ArrayList<String>();
            List<String> timeCodesProvided = data.getValueCodes().get(dataOperation.getTimeVariable());
            List<String> unknownCodes = new ArrayList<String>();
            for (String timeCode : timeCodesProvided) {
                if (TimeVariableUtils.isTimeValue(timeCode)) {
                    timeValues.add(timeCode);
                } else {
                    unknownCodes.add(timeCode);
                }
            }
            if (unknownCodes.size() > 0) {
                String codes = StringUtils.join(unknownCodes, ",");
                throw new MetamacException(ServiceExceptionType.DATA_POPULATE_UNKNOWN_TIME_VALUE, dataOperation.getDataSourceUuid(), dataOperation.getDataSource().getQueryUuid(), codes);
            }

        } else {
            timeValues = new ArrayList<String>();
            timeValues.add(dataOperation.getTimeValue());
        }
        return timeValues;
    }

    /*
     * Creates Indicator's basic structure in dataset repository
     */
    @Override
    public DatasetRepositoryDto createDatasetRepositoryDefinition(ServiceContext ctx, String indicatorUuid, String indicatorVersion) throws MetamacException {
        DatasetRepositoryDto datasetRepoDto = new DatasetRepositoryDto();
        datasetRepoDto.setDatasetId("dataset:" + UUID.randomUUID().toString());

        IndicatorVersion indicatorVersionDataSource = getIndicatorVersionRepository().retrieveIndicatorVersion(indicatorUuid, indicatorVersion);
        Map<String, String> dimensionRepresentation = getDimensionRepresentation(indicatorVersionDataSource.getDataSources());

        DimensionDto dimension = new DimensionDto();
        dimension.setDimensionId(GEO_DIMENSION);
        dimension.setSourceUrn(dimensionRepresentation.get(GEO_DIMENSION));
        datasetRepoDto.getDimensions().add(dimension);
        dimension = new DimensionDto();
        dimension.setDimensionId(TIME_DIMENSION);
        datasetRepoDto.getDimensions().add(dimension);
        dimension = new DimensionDto();
        dimension.setDimensionId(MEASURE_DIMENSION);
        dimension.setSourceUrn(dimensionRepresentation.get(MEASURE_DIMENSION));
        datasetRepoDto.getDimensions().add(dimension);

        AttributeDto obsConf = new AttributeDto();
        obsConf.setAttachmentLevel(AttributeAttachmentLevelEnum.OBSERVATION);
        obsConf.setAttributeId(OBS_CONF_ATTRIBUTE);

        AttributeDto code = new AttributeDto();
        code.setAttachmentLevel(AttributeAttachmentLevelEnum.OBSERVATION);
        code.setAttributeId(CODE_ATTRIBUTE);

        datasetRepoDto.getAttributes().add(obsConf);
        datasetRepoDto.getAttributes().add(code);

        List<String> languages = new ArrayList<String>();
        languages.add(DATASET_REPOSITORY_LOCALE);
        datasetRepoDto.setLanguages(languages);

        try {
            datasetRepoDto = datasetRepositoriesServiceFacade.createDatasetRepository(datasetRepoDto);
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.DATA_POPULATE_DATASETREPO_CREATE_ERROR, indicatorUuid, indicatorVersion);
        }
        return datasetRepoDto;
    }

    private Map<String, String> getDimensionRepresentation(List<DataSource> dataSources) throws MetamacException {
        Map<String, String> dimensionRepresentation = new HashMap<>();
        if (dataSources != null && !dataSources.isEmpty()) {
            if (QueryEnvironmentEnum.JSON_STAT.equals(dataSources.get(0).getQueryEnvironment())) {
                // normalized codelist for jsonstat. It must be used to retrieve descriptions from variable_element.
                Codelist codelist = srmRestInternalService.retrieveCodelistLastVersion(configurationService.retrieveDefaultGeographicalCodeListUrn());
                dimensionRepresentation.put(IndicatorDataDimensionTypeEnum.GEOGRAPHICAL.name(), codelist.getUrn());
            } else if (QueryEnvironmentEnum.METAMAC.equals(dataSources.get(0).getQueryEnvironment())) {
                if (dataSources.get(0).getGeographicalCodelistUrn() != null) {
                    dimensionRepresentation.put(IndicatorDataDimensionTypeEnum.GEOGRAPHICAL.name(), dataSources.get(0).getGeographicalCodelistUrn());
                } else {
                    dimensionRepresentation.putAll(DsdProcessor.getDsdMetadata(srmRestInternalService, statisticalResoucesRestExternalService, dataSources));
                }

            }
        }

        dimensionRepresentation.put(IndicatorDataDimensionTypeEnum.MEASURE.name(), configurationService.retrieveDefaultCodelistMeasureDimensionValues());

        return dimensionRepresentation;

    }

    public DatasetRepositoryDto createDatasetRepositoryDefinition(String indicatorUuid, String indicatorVersion, List<DataSource> dataSources, List<String> observationsMapAttributes,
            List<AttributeInstanceDto> datasetAndDimensionInstances) throws MetamacException {

        DatasetRepositoryDto datasetRepoDto = new DatasetRepositoryDto();
        datasetRepoDto.setDatasetId("dataset:" + UUID.randomUUID().toString());

        Map<String, String> dimensionRepresentation = getDimensionRepresentation(dataSources);

        DimensionDto dimension = new DimensionDto();
        dimension.setDimensionId(GEO_DIMENSION);
        dimension.setSourceUrn(dimensionRepresentation.get(GEO_DIMENSION));
        datasetRepoDto.getDimensions().add(dimension);
        dimension = new DimensionDto();
        dimension.setDimensionId(TIME_DIMENSION);
        datasetRepoDto.getDimensions().add(dimension);
        dimension = new DimensionDto();
        dimension.setDimensionId(MEASURE_DIMENSION);
        dimension.setSourceUrn(dimensionRepresentation.get(MEASURE_DIMENSION));
        datasetRepoDto.getDimensions().add(dimension);

        AttributeDto code = new AttributeDto();
        code.setAttachmentLevel(AttributeAttachmentLevelEnum.OBSERVATION);
        code.setAttributeId(CODE_ATTRIBUTE);

        datasetRepoDto.getAttributes().add(code);

        if (observationsMapAttributes != null) {
            for (String key : observationsMapAttributes) {
                AttributeDto obsConfAux = new AttributeDto();
                obsConfAux.setAttachmentLevel(AttributeAttachmentLevelEnum.OBSERVATION);
                obsConfAux.setAttributeId(key);
                datasetRepoDto.getAttributes().add(obsConfAux);
            }
        }

        registerDatasetAndDimensionAttributes(datasetRepoDto, datasetAndDimensionInstances);

        List<String> languages = new ArrayList<String>();
        languages.add(DATASET_REPOSITORY_LOCALE);
        datasetRepoDto.setLanguages(languages);

        ensureObsConfAttributeExists(datasetRepoDto);

        try {
            datasetRepoDto = datasetRepositoriesServiceFacade.createDatasetRepository(datasetRepoDto);
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.DATA_POPULATE_DATASETREPO_CREATE_ERROR, indicatorUuid, indicatorVersion);
        }
        return datasetRepoDto;
    }

    private void ensureObsConfAttributeExists(DatasetRepositoryDto datasetRepoDto) {
        boolean obsConfExists = false;
        for (AttributeDto attribute : datasetRepoDto.getAttributes()) {
            if (OBS_CONF_ATTRIBUTE.equals(attribute.getAttributeId())) {
                obsConfExists = true;
                break;
            }
        }

        if (!obsConfExists) {
            AttributeDto obsConf = new AttributeDto();
            obsConf.setAttachmentLevel(AttributeAttachmentLevelEnum.OBSERVATION);
            obsConf.setAttributeId(OBS_CONF_ATTRIBUTE);
            datasetRepoDto.getAttributes().add(obsConf);
        }
    }

    // Register DATASET-level and DIMENSION-level attribute definitions derived from the instances.
    // We track already-registered attribute IDs to avoid duplicates (multiple instances of the
    // same attribute, e.g. one per dimension value, still share a single AttributeDto definition).
    private void registerDatasetAndDimensionAttributes(DatasetRepositoryDto datasetRepoDto, List<AttributeInstanceDto> datasetAndDimensionInstances) {
        if (datasetAndDimensionInstances == null) {
            return;
        }
        Set<String> registeredDataset = new HashSet<String>();
        Set<String> registeredDimension = new HashSet<String>();
        for (AttributeInstanceDto attributeInstance : datasetAndDimensionInstances) {
            String attributeId = attributeInstance.getAttributeId();
            boolean hasDimensionCodes = attributeInstance.getCodesByDimension() != null && !attributeInstance.getCodesByDimension().isEmpty();
            if (hasDimensionCodes) {
                if (!registeredDimension.contains(attributeId)) {
                    AttributeDto attributeDto = new AttributeDto();
                    attributeDto.setAttributeId(attributeId);
                    attributeDto.setAttachmentLevel(AttributeAttachmentLevelEnum.DIMENSION);
                    datasetRepoDto.getAttributes().add(attributeDto);
                    registeredDimension.add(attributeId);
                }
            } else {
                if (!registeredDataset.contains(attributeId)) {
                    AttributeDto attributeDto = new AttributeDto();
                    attributeDto.setAttributeId(attributeId);
                    attributeDto.setAttachmentLevel(AttributeAttachmentLevelEnum.DATASET);
                    datasetRepoDto.getAttributes().add(attributeDto);
                    registeredDataset.add(attributeId);
                }
            }
        }
    }

    /**
     * Retrieves observation values based on the provided data, data operation, variable codes, geographical information, and time value. Constructs an ObservationExtendedDto object with dimensions
     * and attributes, handling special string cases and other values using helper methods.
     *
     * @param dataOperation An object representing a data operation.
     * @param data An object representing data.
     * @param varCodes A map containing variable codes.
     * @param geoValue A string representing geographical information.
     * @param originalTimeValue A string representing the original time value.
     * @return ObservationExtendedDto The constructed ObservationExtendedDto object.
     * @throws MetamacException If there is an error populating the observation.
     */
    private ObservationExtendedDto getObservationValue(DataOperation dataOperation, Data data, Map<String, String> varCodes, String geoValue, String originalTimeValue) throws MetamacException {
        DataContent content = getValue(dataOperation, data, varCodes);
        String value = content.getValue();
        String timeValue = MetamacTimeUtils.normalizeToMetamacTimeValue(originalTimeValue);

        ObservationExtendedDto observation = new ObservationExtendedDto();
        observation.addCodesDimension(new CodeDimensionDto(GEO_DIMENSION, geoValue));
        observation.addCodesDimension(new CodeDimensionDto(TIME_DIMENSION, timeValue));
        observation.addCodesDimension(new CodeDimensionDto(MEASURE_DIMENSION, dataOperation.getMeasureDimension().name()));
        observation.addAttribute(createAttribute(CODE_ATTRIBUTE, DATASET_REPOSITORY_LOCALE, dataOperation.getDataSourceUuid()));

        if (StringUtils.isBlank(value)) {
            value = "..";
        }

        if (isSpecialString(value)) {
            handleSpecialString(observation, value);
        } else if (data.getDataMapAttributes() != null && !data.getDataMapAttributes().isEmpty()) {
            List<String> observationKeys = data.getDataMapAttributes();
            for (int i = 0; i < observationKeys.size(); i++) {
                String observationKey = observationKeys.get(i);
                handleNonSpecialString(observation, value, dataOperation, content, observationKey, i);
            }
        } else {
            try {
                Double numValue = Double.parseDouble(value);
                String formattedValue = formatValue(numValue, dataOperation);
                observation.setPrimaryMeasure(formattedValue);
            } catch (NumberFormatException e) {
                throw new MetamacException(ServiceExceptionType.DATA_POPULATE_OBSERVATION_FORMAT_ERROR, value);
            }
        }

        return observation;
    }

    private void handleSpecialString(ObservationExtendedDto observation, String value) {
        String text = getSpecialStringMeaning(value);
        if (!StringUtils.isEmpty(text)) {
            observation.addAttribute(createAttribute(OBS_CONF_ATTRIBUTE, DATASET_REPOSITORY_LOCALE, text));
        }
        observation.setPrimaryMeasure(null);
    }

    private void handleNonSpecialString(ObservationExtendedDto observation, String value, DataOperation dataOperation, DataContent content, String observationKey, int observationPosition)
            throws MetamacException {
        try {
            String formattedValue = formatValue(Double.parseDouble(value), dataOperation);
            observation.setPrimaryMeasure(formattedValue);
            if (content.getAttributesObservations() != null && !content.getAttributesObservations().isEmpty()) {
                String observationEntry = content.getAttributesObservations().get(observationPosition);
                observation.addAttribute(createAttribute(observationKey, DATASET_REPOSITORY_LOCALE, observationEntry));
            }

        } catch (NumberFormatException e) {
            throw new MetamacException(ServiceExceptionType.DATA_POPULATE_OBSERVATION_FORMAT_ERROR, value);
        }
    }

    /*
     * Get value has to take a look to method type and methd
     * For LOAD method type method can be OBS_VALUE or A category name for ContVariable
     */
    private DataContent getValue(DataOperation dataOperation, Data data, Map<String, String> varCodes) throws MetamacException {
        Map<String, String> codes = new HashMap<String, String>(varCodes);
        if (data.hasContVariable()) {
            // INCOMPATIBLE DataSource, got obs_value but the query has contvariable
            if (DataSourceDto.isObsValue(dataOperation.getMethod())) {
                throw new MetamacException(ServiceExceptionType.DATA_POPULATE_INVALID_CONTVARIABLE_LOAD_METHOD, dataOperation.getMethod());
            } else {
                List<String> contVarCodes = data.getValueCodes().get(data.getContVariable());
                if (contVarCodes.contains(dataOperation.getMethod())) {
                    codes.put(data.getContVariable(), dataOperation.getMethod());
                    return data.getDataContent(codes);
                } else {
                    throw new MetamacException(ServiceExceptionType.DATA_POPULATE_INVALID_CONTVARIABLE_LOAD_METHOD, dataOperation.getMethod());
                }
            }
        } else {
            if (DataSourceDto.isObsValue(dataOperation.getMethod())) {
                return data.getDataContent(codes);
            } else {
                throw new MetamacException(ServiceExceptionType.DATA_POPULATE_INVALID_NOCONTVARIABLE_LOAD_METHOD, dataOperation.getMethod());
            }
        }
    }

    /*
     * Get value has to take a look to method type and method
     * For LOAD method type method can be OBS_VALUE or A category name for ContVariable
     */
    private ObservationExtendedDto getCalculatedValue(DataOperation dataOperation, String datasetId, String geoValue, String originalTimeValue) throws MetamacException {
        // Create base for observation
        String timeValue = MetamacTimeUtils.normalizeToMetamacTimeValue(originalTimeValue);
        ObservationExtendedDto observation = new ObservationExtendedDto();
        observation.addCodesDimension(new CodeDimensionDto(GEO_DIMENSION, geoValue));
        observation.addCodesDimension(new CodeDimensionDto(TIME_DIMENSION, timeValue));
        observation.addCodesDimension(new CodeDimensionDto(MEASURE_DIMENSION, dataOperation.getMeasureDimension().name()));
        observation.addAttribute(createAttribute(CODE_ATTRIBUTE, DATASET_REPOSITORY_LOCALE, dataOperation.getDataSourceUuid()));

        String previousTimeValue = null;
        if (dataOperation.isAnnualMethod()) {
            previousTimeValue = TimeVariableUtils.calculatePreviousYearTimeValue(timeValue);
        } else if (dataOperation.isInterPeriodMethod()) {
            previousTimeValue = MetamacTimeUtils.calculatePreviousTimeValue(timeValue);
        } else {
            throw new MetamacException(ServiceExceptionType.DATA_POPULATE_UNKNOWN_METHOD_TYPE, dataOperation.getMethodType());
        }

        if (previousTimeValue == null) {
            observation.addAttribute(createAttribute(OBS_CONF_ATTRIBUTE, DATASET_REPOSITORY_LOCALE, getSpecialStringMeaning(IndicatorsConstants.DOT_1_NOT_APPLICABLE)));
            observation.setPrimaryMeasure(null);
            return observation;
        }

        ConditionDimensionDto geoConditionDto = createCondition(GEO_DIMENSION, geoValue);
        ConditionDimensionDto timeConditionDto = createCondition(TIME_DIMENSION, previousTimeValue, timeValue);
        ConditionDimensionDto measureConditionDto = createCondition(MEASURE_DIMENSION, MeasureDimensionTypeEnum.ABSOLUTE.name());
        List<ConditionDimensionDto> conditions = Arrays.asList(geoConditionDto, timeConditionDto, measureConditionDto);
        Map<String, ObservationExtendedDto> observationsMap = null;
        try {
            observationsMap = datasetRepositoriesServiceFacade.findObservationsExtendedByDimensions(datasetId, conditions);
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.DATA_POPULATE_DATASETREPO_FIND_ERROR);
        }

        ObservationExtendedDto currentObs = getObservationExtendedFromMap(geoValue, timeValue, MeasureDimensionTypeEnum.ABSOLUTE.name(), observationsMap);
        ObservationExtendedDto previousObs = getObservationExtendedFromMap(geoValue, previousTimeValue, MeasureDimensionTypeEnum.ABSOLUTE.name(), observationsMap);

        /* Some observations were not found */
        if (currentObs == null || previousObs == null) {
            observation.setPrimaryMeasure(null);
            observation.addAttribute(createAttribute(OBS_CONF_ATTRIBUTE, DATASET_REPOSITORY_LOCALE, getSpecialStringMeaning(IndicatorsConstants.DOT_2_UNAVAILABLE)));
            return observation;
        }

        /* Some observations have dot notation values */
        if (currentObs.getPrimaryMeasure() == null || previousObs.getPrimaryMeasure() == null) {
            observation.setPrimaryMeasure(null);
            observation.addAttribute(mergeObsConfAttribute(currentObs, previousObs));
            return observation;
        } else { // Calculate
            Double currentValue = null;
            Double previousValue = null;
            try {
                String currentValStr = currentObs.getPrimaryMeasure();
                String previousValStr = previousObs.getPrimaryMeasure();
                currentValue = Double.parseDouble(currentValStr);
                previousValue = Double.parseDouble(previousValStr);
            } catch (NumberFormatException e) {
                throw new MetamacException(ServiceExceptionType.DATA_POPULATE_OBSERVATION_CALCULATE_ERROR, currentObs.getPrimaryMeasure(), previousObs.getPrimaryMeasure());
            }
            Double calculatedValue = null;
            if (dataOperation.isPercentageMethod()) {
                if (Math.abs(previousValue) < ZERO_RANGE) {
                    observation.setPrimaryMeasure(null);
                    observation.addAttribute(createAttribute(OBS_CONF_ATTRIBUTE, DATASET_REPOSITORY_LOCALE, getSpecialStringMeaning(IndicatorsConstants.DOT_1_NOT_APPLICABLE)));
                    return observation;
                }
                Quantity quantity = dataOperation.getQuantity();
                UnitMultiplier unitMultiplier = quantity.getUnitMultiplier();
                calculatedValue = ((currentValue - previousValue) / previousValue) * unitMultiplier.getUnitMultiplier();
            } else if (dataOperation.isPuntualMethod()) {
                calculatedValue = currentValue - previousValue;
            } else {
                throw new MetamacException(ServiceExceptionType.DATA_POPULATE_UNKNOWN_METHOD_TYPE, dataOperation.getMethodType());
            }
            String formattedValue = formatValue(calculatedValue, dataOperation);
            observation.setPrimaryMeasure(formattedValue);
        }
        return observation;
    }

    private ObservationExtendedDto getObservationExtendedFromMap(String geoValue, String timeValue, String measureValue, Map<String, ObservationExtendedDto> observationsMap) {
        String generatedKey = generateObservationUniqueKey(geoValue, timeValue, measureValue);
        return observationsMap.get(generatedKey);
    }

    private String formatValue(Double value, DataOperation dataOperation) {
        DecimalFormat formatter = (DecimalFormat) (DecimalFormat.getInstance(Locale.ENGLISH));
        // DO NOT use thousands separator
        formatter.setGroupingUsed(false);

        if (RateDerivationRoundingEnum.UPWARD.equals(dataOperation.getRateRounding())) {
            formatter.setRoundingMode(RoundingMode.HALF_UP);
        } else if (RateDerivationRoundingEnum.DOWN.equals(dataOperation.getRateRounding())) {
            // Truncate
            formatter.setRoundingMode(RoundingMode.DOWN);
        }
        formatter.setMaximumFractionDigits(dataOperation.getQuantity().getDecimalPlaces());
        formatter.setMinimumFractionDigits(dataOperation.getQuantity().getDecimalPlaces());
        return formatter.format(value);
    }

    /*
     * Transform list of datasources to a list of simpler operations, sorted by precedence
     * Load operations must be executed prior calculated operation.
     */
    private List<DataOperation> transformDataSourcesForProcessing(List<DataSource> dataSources) {
        LinkedList<DataOperation> dataOperations = new LinkedList<DataOperation>();
        // Load operations are placed first
        for (DataSource dataSource : dataSources) {
            if (dataSource.getAbsoluteMethod() != null) {
                DataOperation dataOp = new DataOperation(dataSource, MeasureDimensionTypeEnum.ABSOLUTE);
                dataOperations.addFirst(dataOp);
            }
            if (dataSource.getAnnualPercentageRate() != null) {
                DataOperation dataOp = new DataOperation(dataSource, MeasureDimensionTypeEnum.ANNUAL_PERCENTAGE_RATE);
                if (RateDerivationMethodTypeEnum.LOAD.equals(dataOp.getMethodType())) {
                    dataOperations.addFirst(dataOp);
                } else {
                    dataOperations.addLast(dataOp);
                }
            }
            if (dataSource.getAnnualPuntualRate() != null) {
                DataOperation dataOp = new DataOperation(dataSource, MeasureDimensionTypeEnum.ANNUAL_PUNTUAL_RATE);
                if (RateDerivationMethodTypeEnum.LOAD.equals(dataOp.getMethodType())) {
                    dataOperations.addFirst(dataOp);
                } else {
                    dataOperations.addLast(dataOp);
                }
            }
            if (dataSource.getInterperiodPercentageRate() != null) {
                DataOperation dataOp = new DataOperation(dataSource, MeasureDimensionTypeEnum.INTERPERIOD_PERCENTAGE_RATE);
                if (RateDerivationMethodTypeEnum.LOAD.equals(dataOp.getMethodType())) {
                    dataOperations.addFirst(dataOp);
                } else {
                    dataOperations.addLast(dataOp);
                }
            }
            if (dataSource.getInterperiodPuntualRate() != null) {
                DataOperation dataOp = new DataOperation(dataSource, MeasureDimensionTypeEnum.INTERPERIOD_PUNTUAL_RATE);
                if (RateDerivationMethodTypeEnum.LOAD.equals(dataOp.getMethodType())) {
                    dataOperations.addFirst(dataOp);
                } else {
                    dataOperations.addLast(dataOp);
                }
            }
        }
        return dataOperations;
    }

    /*
     * Gets dot convention descriptions
     */
    public static String getSpecialStringMeaning(String dottedStr) {
        return SPECIAL_STRING_MAPPING.get(dottedStr);
    }

    private boolean isSpecialString(String str) {
        return SPECIAL_STRING_MAPPING.containsKey(str);
    }

    /*
     * Helper for attributes
     */
    private AttributeInstanceObservationDto createAttribute(String id, String locale, String value) {
        AttributeInstanceObservationDto attributeBasicDto = new AttributeInstanceObservationDto();
        attributeBasicDto.setAttributeId(id);
        es.gobcan.istac.edatos.dataset.repository.dto.InternationalStringDto intStr = new es.gobcan.istac.edatos.dataset.repository.dto.InternationalStringDto();
        LocalisedStringDto locStr = new LocalisedStringDto();
        locStr.setLocale(locale);
        locStr.setLabel(value);
        intStr.addText(locStr);
        attributeBasicDto.setValue(intStr);
        return attributeBasicDto;
    }

    /*
     * Helper for merge Two OBS_CONF attributes into one
     */
    private AttributeInstanceObservationDto mergeObsConfAttribute(ObservationExtendedDto obs1, ObservationExtendedDto obs2) {
        AttributeInstanceObservationDto attribute1 = null;
        AttributeInstanceObservationDto attribute2 = null;

        if (obs1.getPrimaryMeasure() == null) {
            attribute1 = getObsConfAttribute(obs1);
        }
        if (obs2.getPrimaryMeasure() == null) {
            attribute2 = getObsConfAttribute(obs2);
        }

        if (attribute1 != null && attribute2 != null) {
            return createAttribute(OBS_CONF_ATTRIBUTE, DATASET_REPOSITORY_LOCALE,
                    attribute1.getValue().getLocalisedLabel(DATASET_REPOSITORY_LOCALE) + ", " + attribute2.getValue().getLocalisedLabel(DATASET_REPOSITORY_LOCALE));
        }
        if (attribute1 != null) {
            return createAttribute(OBS_CONF_ATTRIBUTE, DATASET_REPOSITORY_LOCALE, attribute1.getValue().getLocalisedLabel(DATASET_REPOSITORY_LOCALE));
        }
        if (attribute2 != null) {
            return createAttribute(OBS_CONF_ATTRIBUTE, DATASET_REPOSITORY_LOCALE, attribute2.getValue().getLocalisedLabel(DATASET_REPOSITORY_LOCALE));
        }
        return null;
    }

    /*
     * Helper for ConditionDimension
     */
    private ConditionDimensionDto createCondition(String dimensionId, String... codeDimensions) {
        ConditionDimensionDto condition = new ConditionDimensionDto();
        condition.setDimensionId(dimensionId);
        condition.setCodesDimension(Arrays.asList(codeDimensions));
        return condition;
    }

    /*
     * Helper for generate id for observation maps
     */
    private String generateObservationUniqueKey(String geoValue, String timeValue, String measureValue) {
        CodeDimensionDto geoDimCode = new CodeDimensionDto(GEO_DIMENSION, geoValue);
        CodeDimensionDto timeDimCode = new CodeDimensionDto(TIME_DIMENSION, timeValue);
        CodeDimensionDto measureDimCode = new CodeDimensionDto(MEASURE_DIMENSION, measureValue);
        return DtoUtils.generateUniqueKey(Arrays.asList(geoDimCode, timeDimCode, measureDimCode));
    }

    /*
     * Helper to get certain attribute from an observation
     */
    private AttributeInstanceObservationDto getObsConfAttribute(ObservationExtendedDto observation) {
        for (AttributeInstanceObservationDto attr : observation.getAttributes()) {
            if (OBS_CONF_ATTRIBUTE.equals(attr.getAttributeId())) {
                return attr;
            }
        }
        return null;
    }

    /*
     * Private methods that get info from jaxi
     */
    private DataStructure jsonToDataStructure(String json) throws IOException {
        DataStructure target = new DataStructure();
        target = mapper.readValue(json, DataStructure.class);
        return target;
    }

    private JsonStatData jsonToJsonStatData(String json) throws IOException {
        return mapper.readValue(json, JsonStatData.class);
    }

    private String getDataViewsRole() throws MetamacException {
        return configurationService.retrieveDbDataViewsRole();
    }

    private void checkIndicatorVersionHasDataPopulated(IndicatorVersion indicatorVersion) throws MetamacException {
        if (indicatorVersion.getDataRepositoryId() == null) {
            throw new MetamacException(ServiceExceptionType.INDICATOR_NOT_POPULATED, indicatorVersion.getIndicator().getUuid(), indicatorVersion.getVersionNumber());
        }
    }

    private NoticesRestInternalService getNoticesRestInternalService() {
        return (NoticesRestInternalService) ApplicationContextProvider.getApplicationContext().getBean(NoticesRestInternalService.BEAN_ID);
    }

    @Override
    public void planifyExportsDsplJob(ServiceContext ctx, String indicatorUuid, String code, boolean mergeTimeGranularities, boolean isOperational) throws MetamacException {
        // Validation
        InvocationValidator.checkPlanifyPopulateIndicatorData(indicatorUuid, null);
        getTaskService().planifyExportsDsplJob(ctx, indicatorUuid, code, mergeTimeGranularities, isOperational);
    }

    protected DsplExporterService getDsplExporterService() {
        return dsplExporterService;
    }

    @Override
    public void executeExportDSPL(ServiceContext ctx, String indicatorUuid, String code, boolean mergeTimeGranularities, boolean isOperational) throws MetamacException {
        LOG.info("Starting execute export DSPL process");

        InternationalString title = null;
        InternationalString description = null;

        if (isOperational) {
            String statisticalOperationsApiUrlBase = configurationService.retrieveStatisticalOperationsInternalApiUrlBase();
            StatisticalOperationsRestInternalFacadeV10 statisticalOperationsRestInternalFacadeV10 = JAXRSClientFactory.create(statisticalOperationsApiUrlBase,
                    StatisticalOperationsRestInternalFacadeV10.class, null, true); // true to do thread

            Operation operation = statisticalOperationsRestInternalFacadeV10.retrieveOperationById(code, null);
            title = internationalString2InternationalStringMapper.internationalString2InternationalString(operation.getName());
            description = internationalString2InternationalStringMapper.internationalString2InternationalString(operation.getDescription());

        }

        try {
            List<String> files = getDsplExporterService().exportIndicatorsSystemPublishedToDsplFiles(ctx, indicatorUuid, title, description, mergeTimeGranularities);
            String url = configurationService.retrieveIndicatorsInternalWebApplicationUrlBase() + IndicatorsConstants.FILE_DOWNLOAD_DIR_PATH_PARAM_FILE_NAME;
            getNoticesRestInternalService().createExportDSPLNotification(ctx.getUserId(), code, url, files);
        } catch (MetamacException e) {
            getNoticesRestInternalService().createExportDSPLErrorNotification(ctx.getUserId(), code, e);
        }

        LOG.info("Finished execute export DSPL process");
    }

    private Map<String, String> getVariableElementsIdByCodeOfCodelist() throws MetamacException {
        String codelistUrn = configurationService.retrieveDefaultTerritoryCodelistForJsonStat();
        if (codelistUrn == null) {
            return Collections.emptyMap();
        }
        return srmRestInternalService.retrieveVariableElementsIdByCodesOfCodelists(codelistUrn);
    }

    // Only marks needsUpdate=true; the batch job populates (same as the other origins, JAXI no longer gets
    // special treatment). Kept returning List<IndicatorVersion> for API compatibility (the Kafka consumer
    // discards it).
    // In jaxi/alfresco the datasetId is unique: no need for agency or version to match data sources,
    // so this uses its own criteria (getJsonStatIndicatorsVersionsByResourceId), not queryUuid-based marking.
    @Override
    public List<IndicatorVersion> updateIndicatorsDataFromExternalDataSource(ServiceContext ctx, SpecificRecordBase message) throws MetamacException {

        DatasetAvro datasetAvro;
        if (message instanceof DatasetAvro) {
            datasetAvro = (DatasetAvro) message;
        } else {
            return Collections.emptyList();
        }

        if (!hasValidStatisticalOperation(datasetAvro) || datasetAvro.getCode() == null) {
            return Collections.emptyList();
        }

        String datasetId = datasetAvro.getCode();
        List<IndicatorVersion> pendingIndicators = getJsonStatIndicatorsVersionsByResourceId(datasetId);

        markIndicatorsNeedsUpdate(pendingIndicators);

        LOG.info("Total indicatorsVersions that needs to be updated from kafka message with datasetId= {} are {}", datasetId, pendingIndicators.size());

        return Collections.emptyList();
    }

    private boolean hasValidStatisticalOperation(DatasetAvro datasetAvro) {
        if (datasetAvro.getStatisticalOperation() == null || datasetAvro.getStatisticalOperation().getCode() == null) {
            LOG.error("[indicators] Jaxi dataset with null statistical operation received from Kafka. Dataset URN: {}", datasetAvro.getUrn());
            return false;
        }
        return true;
    }

    private List<IndicatorVersion> getJsonStatIndicatorsVersionsByResourceId(String resourceId) {
        List<ConditionalCriteria> conditions = new ArrayList<>();

        conditions.add(ConditionalCriteria.equal(IndicatorVersionProperties.dataSources().resourceId(), resourceId));
        conditions.add(ConditionalCriteria.equal(IndicatorVersionProperties.dataSources().queryEnvironment(), QueryEnvironmentEnum.JSON_STAT));
        conditions.add(ConditionalCriteria.not(ConditionalCriteria.equal(IndicatorVersionProperties.procStatus(), IndicatorProcStatusEnum.ARCHIVED)));
        return getIndicatorVersionRepository().findByCondition(conditions, PagingParameter.noLimits()).getValues();
    }

    @Override
    public void processSrmResourcesKafkaMessage(ServiceContext ctx, SpecificRecordBase message) throws MetamacException {
        es.gobcan.istac.edatos.dataset.repository.dto.ExternalItemDto externalItemDto = kafkaMapper.kafkaMessageToRepositoryExternalItemDto(ctx, message);
        try {
            datasetRepositoriesServiceFacade.processSrmResources(externalItemDto);
        } catch (ApplicationException e) {
            throw new MetamacException(e, ServiceExceptionType.CREATE_OR_UPDATE_SRM_RESOURCE, externalItemDto.getUrn());
        }

    }
}
