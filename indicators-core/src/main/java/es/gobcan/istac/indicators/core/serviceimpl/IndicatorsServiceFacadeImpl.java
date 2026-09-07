package es.gobcan.istac.indicators.core.serviceimpl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.persistence.PersistenceException;

import org.apache.avro.specific.SpecificRecordBase;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang.StringUtils;
import org.fornax.cartridges.sculptor.framework.domain.PagedResult;
import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.siemac.metamac.core.common.criteria.MetamacCriteria;
import org.siemac.metamac.core.common.criteria.MetamacCriteriaResult;
import org.siemac.metamac.core.common.criteria.SculptorCriteria;
import org.siemac.metamac.core.common.criteria.shared.MetamacCriteriaOrder;
import org.siemac.metamac.core.common.criteria.shared.MetamacCriteriaOrder.OrderTypeEnum;
import org.siemac.metamac.core.common.enume.domain.IstacTimeGranularityEnum;
import org.siemac.metamac.core.common.enume.domain.VersionTypeEnum;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.core.common.exception.MetamacExceptionItem;
import org.siemac.metamac.srm.core.stream.message.VariableElementAvro;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import es.gobcan.istac.indicators.core.criteria.GeographicalValueCriteriaOrderEnum;
import es.gobcan.istac.indicators.core.domain.DataDefinition;
import es.gobcan.istac.indicators.core.domain.DataSource;
import es.gobcan.istac.indicators.core.domain.DataStructure;
import es.gobcan.istac.indicators.core.domain.Dimension;
import es.gobcan.istac.indicators.core.domain.ElementLevel;
import es.gobcan.istac.indicators.core.domain.GeographicalGranularity;
import es.gobcan.istac.indicators.core.domain.GeographicalValue;
import es.gobcan.istac.indicators.core.domain.Indicator;
import es.gobcan.istac.indicators.core.domain.IndicatorInstance;
import es.gobcan.istac.indicators.core.domain.IndicatorVersion;
import es.gobcan.istac.indicators.core.domain.IndicatorsSystem;
import es.gobcan.istac.indicators.core.domain.IndicatorsSystemVersion;
import es.gobcan.istac.indicators.core.domain.TimeGranularity;
import es.gobcan.istac.indicators.core.domain.TimeValue;
import es.gobcan.istac.indicators.core.domain.UnitMultiplier;
import es.gobcan.istac.indicators.core.domain.jsonstat.JsonStatData;
import es.gobcan.istac.indicators.core.dto.DataDefinitionDto;
import es.gobcan.istac.indicators.core.dto.DataSourceDto;
import es.gobcan.istac.indicators.core.dto.DataStructureDto;
import es.gobcan.istac.indicators.core.dto.DimensionDto;
import es.gobcan.istac.indicators.core.dto.GeographicalGranularityDto;
import es.gobcan.istac.indicators.core.dto.GeographicalValueDto;
import es.gobcan.istac.indicators.core.dto.IndicatorDto;
import es.gobcan.istac.indicators.core.dto.IndicatorInstanceDto;
import es.gobcan.istac.indicators.core.dto.IndicatorSummaryDto;
import es.gobcan.istac.indicators.core.dto.IndicatorsSystemDto;
import es.gobcan.istac.indicators.core.dto.IndicatorsSystemStructureDto;
import es.gobcan.istac.indicators.core.dto.IndicatorsSystemSummaryDto;
import es.gobcan.istac.indicators.core.dto.PublishIndicatorResultDto;
import es.gobcan.istac.indicators.core.dto.PublishIndicatorsSystemResultDto;
import es.gobcan.istac.indicators.core.dto.RelatedResourceDto;
import es.gobcan.istac.indicators.core.dto.TimeGranularityDto;
import es.gobcan.istac.indicators.core.dto.TimeValueDto;
import es.gobcan.istac.indicators.core.dto.UnitMultiplierDto;
import es.gobcan.istac.indicators.core.enume.domain.RoleEnum;
import es.gobcan.istac.indicators.core.enume.domain.StreamMessageCodelistActionEnum;
import es.gobcan.istac.indicators.core.error.ServiceExceptionType;
import es.gobcan.istac.indicators.core.error.utils.TranslateExceptionUtils;
import es.gobcan.istac.indicators.core.mapper.Do2DtoMapper;
import es.gobcan.istac.indicators.core.mapper.Dto2DoMapper;
import es.gobcan.istac.indicators.core.mapper.MetamacCriteria2SculptorCriteriaMapper;
import es.gobcan.istac.indicators.core.mapper.SculptorCriteria2MetamacCriteriaMapper;
import es.gobcan.istac.indicators.core.security.SecurityUtils;
import es.gobcan.istac.indicators.core.serviceapi.StreamMessagingService;
import es.gobcan.istac.indicators.core.serviceapi.StreamMessagingService.StreamMessagingCallback;
import es.gobcan.istac.indicators.core.serviceimpl.result.SendStreamMessageResult;
import es.gobcan.istac.indicators.core.serviceimpl.util.PublishIndicatorResult;

/**
 * Implementation of IndicatorServiceFacade.
 */
@Service("indicatorsServiceFacade")
public class IndicatorsServiceFacadeImpl extends IndicatorsServiceFacadeImplBase {

    private static Logger                          LOG = LoggerFactory.getLogger(IndicatorsServiceFacadeImpl.class);

    @Autowired
    private Do2DtoMapper                           do2DtoMapper;

    @Autowired
    private Dto2DoMapper                           dto2DoMapper;

    @Autowired
    private MetamacCriteria2SculptorCriteriaMapper metamacCriteria2SculptorCriteriaMapper;

    @Autowired
    private SculptorCriteria2MetamacCriteriaMapper sculptorCriteria2MetamacCriteriaMapper;

    @Autowired
    private StreamMessagingService                 streamMessagingService;

    @Autowired
    private List<StreamMessagingCallback<?, ?, ?>> streamMessagingCallbacks;

    public IndicatorsServiceFacadeImpl() {
    }

    @Override
    public IndicatorsSystemDto createIndicatorsSystem(ServiceContext ctx, IndicatorsSystemDto indicatorsSystemDto) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_SISTEMA_INDICADORES);
        checkAccessIndicatorsSystemByCode(ctx, indicatorsSystemDto.getCode(), RoleEnum.TECNICO_SISTEMA_INDICADORES);

        // Transform
        IndicatorsSystemVersion indicatorsSystemVersion = dto2DoMapper.indicatorsSystemDtoToDo(ctx, indicatorsSystemDto);

        // Create
        IndicatorsSystemVersion indicatorsSystemVersionCreated = getIndicatorsSystemsService().createIndicatorsSystem(ctx, indicatorsSystemVersion);

        // Transform to Dto
        return do2DtoMapper.indicatorsSystemDoToDto(indicatorsSystemVersionCreated);
    }

    @Override
    public IndicatorsSystemDto updateIndicatorsSystem(ServiceContext ctx, IndicatorsSystemDto indicatorsSystemDto) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_SISTEMA_INDICADORES);
        checkAccessIndicatorsSystemByCode(ctx, indicatorsSystemDto.getCode(), RoleEnum.TECNICO_SISTEMA_INDICADORES);

        // Transform
        IndicatorsSystemVersion indicatorsSystemVersion = dto2DoMapper.indicatorsSystemDtoToDo(ctx, indicatorsSystemDto);

        // Create
        IndicatorsSystemVersion indicatorsSystemVersionUpdated = getIndicatorsSystemsService().updateIndicatorsSystem(ctx, indicatorsSystemVersion);

        // Transform to Dto
        return do2DtoMapper.indicatorsSystemDoToDto(indicatorsSystemVersionUpdated);
    }

    @Override
    public IndicatorsSystemDto retrieveIndicatorsSystemByCode(ServiceContext ctx, String code, String versionNumber) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().retrieveIndicatorsSystemByCode(ctx, code, versionNumber);

        // Transform to Dto
        return do2DtoMapper.indicatorsSystemDoToDto(indicatorsSystemVersion);
    }

    @Override
    public IndicatorsSystemStructureDto retrieveIndicatorsSystemStructure(ServiceContext ctx, String uuid, String versionNumber) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        List<ElementLevel> elementsLevelFirstLevel = getIndicatorsSystemsService().retrieveIndicatorsSystemStructure(ctx, uuid, versionNumber);

        // Builds structure
        IndicatorsSystemStructureDto indicatorsSystemStructureDto = new IndicatorsSystemStructureDto();
        indicatorsSystemStructureDto.setUuid(uuid);
        if (elementsLevelFirstLevel.size() != 0) {
            indicatorsSystemStructureDto.setVersionNumber(elementsLevelFirstLevel.get(0).getIndicatorsSystemVersion().getVersionNumber());
            indicatorsSystemStructureDto.getElements().addAll(do2DtoMapper.elementsLevelsDoToDto(elementsLevelFirstLevel));
        }
        return indicatorsSystemStructureDto;
    }

    @Override
    public void deleteIndicatorsSystem(ServiceContext ctx, String uuid) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_SISTEMA_INDICADORES);
        checkAccessIndicatorsSystemByUuid(ctx, uuid, RoleEnum.TECNICO_SISTEMA_INDICADORES);

        // Delete
        getIndicatorsSystemsService().deleteIndicatorsSystem(ctx, uuid);
    }

    @Override
    public IndicatorsSystemDto sendIndicatorsSystemToProductionValidation(ServiceContext ctx, String uuid) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_SISTEMA_INDICADORES);
        checkAccessIndicatorsSystemByUuid(ctx, uuid, RoleEnum.TECNICO_SISTEMA_INDICADORES);

        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().sendIndicatorsSystemToProductionValidation(ctx, uuid);

        // Transform to Dto
        return do2DtoMapper.indicatorsSystemDoToDto(indicatorsSystemVersion);
    }

    @Override
    public IndicatorsSystemDto rejectIndicatorsSystemProductionValidation(ServiceContext ctx, String uuid) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ADMINISTRADOR);

        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().rejectIndicatorsSystemProductionValidation(ctx, uuid);

        // Transform to Dto
        return do2DtoMapper.indicatorsSystemDoToDto(indicatorsSystemVersion);
    }

    @Override
    public IndicatorsSystemDto sendIndicatorsSystemToDiffusionValidation(ServiceContext ctx, String uuid) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ADMINISTRADOR);

        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().sendIndicatorsSystemToDiffusionValidation(ctx, uuid);

        // Transform to Dto
        return do2DtoMapper.indicatorsSystemDoToDto(indicatorsSystemVersion);
    }

    @Override
    public IndicatorsSystemDto rejectIndicatorsSystemDiffusionValidation(ServiceContext ctx, String uuid) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_DIFUSION);
        checkAccessIndicatorsSystemByUuid(ctx, uuid, RoleEnum.TECNICO_DIFUSION);

        // Reject
        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().rejectIndicatorsSystemDiffusionValidation(ctx, uuid);

        // Transform to Dto
        return do2DtoMapper.indicatorsSystemDoToDto(indicatorsSystemVersion);
    }

    @Override
    public PublishIndicatorsSystemResultDto publishIndicatorsSystem(ServiceContext ctx, String uuid) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_DIFUSION, RoleEnum.TECNICO_APOYO_DIFUSION);
        checkAccessIndicatorsSystemByUuid(ctx, uuid, RoleEnum.TECNICO_DIFUSION, RoleEnum.TECNICO_APOYO_DIFUSION);

        // Publish
        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().publishIndicatorsSystem(ctx, uuid);

        // Send via Kafka
        SendStreamMessageResult streamMessageResult = getIndicatorsSystemsService().sendIndicatorsSystem(ctx, indicatorsSystemVersion);

        // Transform to Dto
        IndicatorsSystemDto indicatorsSystemDto = do2DtoMapper.indicatorsSystemDoToDto(getIndicatorsSystemsService().retrieveIndicatorsSystemPublished(ctx, uuid));

        // Create result object
        PublishIndicatorsSystemResultDto publishIndicatorsSystemResultDto = new PublishIndicatorsSystemResultDto();
        publishIndicatorsSystemResultDto.setIndicatorsSystem(indicatorsSystemDto);
        publishIndicatorsSystemResultDto.setNotificationFailedReason(streamMessageResultToMetamacException(ctx, streamMessageResult));

        return publishIndicatorsSystemResultDto;
    }

    @Override
    public SendStreamMessageResult resendIndicatorsSystem(ServiceContext ctx, String code) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_DIFUSION, RoleEnum.TECNICO_APOYO_DIFUSION);
        checkAccessIndicatorsSystemByCode(ctx, code, RoleEnum.TECNICO_DIFUSION, RoleEnum.TECNICO_APOYO_DIFUSION);

        // Version of this indicators system
        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().retrieveIndicatorsSystemPublishedByCode(ctx, code);

        // Send and return the version of an indicators system
        return getIndicatorsSystemsService().sendIndicatorsSystem(ctx, indicatorsSystemVersion);
    }

    @Override
    public IndicatorsSystemDto archiveIndicatorsSystem(ServiceContext ctx, String uuid) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_DIFUSION);
        checkAccessIndicatorsSystemByUuid(ctx, uuid, RoleEnum.TECNICO_DIFUSION);

        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().archiveIndicatorsSystem(ctx, uuid);

        // Transform to Dto
        return do2DtoMapper.indicatorsSystemDoToDto(indicatorsSystemVersion);
    }

    @Override
    public IndicatorsSystemDto versioningIndicatorsSystem(ServiceContext ctx, String uuid, VersionTypeEnum versionType) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_SISTEMA_INDICADORES);
        checkAccessIndicatorsSystemByUuid(ctx, uuid, RoleEnum.TECNICO_SISTEMA_INDICADORES);

        // Versioning
        IndicatorsSystemVersion indicatorsSystemVersionCreated = getIndicatorsSystemsService().versioningIndicatorsSystem(ctx, uuid, versionType);

        // Transform to Dto
        return do2DtoMapper.indicatorsSystemDoToDto(indicatorsSystemVersionCreated);
    }

    @Override
    public MetamacCriteriaResult<IndicatorsSystemSummaryDto> findIndicatorsSystems(ServiceContext ctx, MetamacCriteria criteria) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Transform
        SculptorCriteria sculptorCriteria = metamacCriteria2SculptorCriteriaMapper.getIndicatorsSystemVersionCriteriaMapper().metamacCriteria2SculptorCriteria(criteria);

        // Find
        PagedResult<IndicatorsSystemVersion> result = getIndicatorsSystemsService().findIndicatorsSystems(ctx, sculptorCriteria.getConditions(), sculptorCriteria.getPagingParameter());

        // Transform
        return sculptorCriteria2MetamacCriteriaMapper.pageResultToMetamacCriteriaResultIndicatorsSystemSummary(result, sculptorCriteria.getPageSize());
    }

    @Override
    public DimensionDto createDimension(ServiceContext ctx, String indicatorsSystemUuid, DimensionDto dimensionDto) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_SISTEMA_INDICADORES);
        checkAccessIndicatorsSystemByUuid(ctx, indicatorsSystemUuid, RoleEnum.TECNICO_SISTEMA_INDICADORES);

        // Transform
        Dimension dimension = dto2DoMapper.dimensionDtoToDo(ctx, dimensionDto);

        // Create dimension
        dimension = getIndicatorsSystemsService().createDimension(ctx, indicatorsSystemUuid, dimension);

        // Transform to Dto to return
        return do2DtoMapper.dimensionDoToDto(dimension);
    }

    @Override
    public DimensionDto retrieveDimension(ServiceContext ctx, String uuid) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        Dimension dimension = getIndicatorsSystemsService().retrieveDimension(ctx, uuid);

        // Transform
        return do2DtoMapper.dimensionDoToDto(dimension);
    }

    @Override
    public void deleteDimension(ServiceContext ctx, String uuid) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_SISTEMA_INDICADORES);
        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().retrieveIndicatorsSystemByDimension(ctx, uuid);
        checkAccessIndicatorsSystem(ctx, indicatorsSystemVersion.getIndicatorsSystem(), RoleEnum.TECNICO_SISTEMA_INDICADORES);

        // Delete
        getIndicatorsSystemsService().deleteDimension(ctx, uuid);
    }

    @Override
    public DimensionDto updateDimension(ServiceContext ctx, DimensionDto dimensionDto) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_SISTEMA_INDICADORES);
        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().retrieveIndicatorsSystemByDimension(ctx, dimensionDto.getUuid());
        checkAccessIndicatorsSystem(ctx, indicatorsSystemVersion.getIndicatorsSystem(), RoleEnum.TECNICO_SISTEMA_INDICADORES);

        // Transform
        Dimension dimension = dto2DoMapper.dimensionDtoToDo(ctx, dimensionDto);

        // Update
        dimension = getIndicatorsSystemsService().updateDimension(ctx, dimension);

        // Transform to Dto
        return do2DtoMapper.dimensionDoToDto(dimension);
    }

    @Override
    public DimensionDto updateDimensionLocation(ServiceContext ctx, String uuid, String parentTargetUuid, Long orderInLevel) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_SISTEMA_INDICADORES);
        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().retrieveIndicatorsSystemByDimension(ctx, uuid);
        checkAccessIndicatorsSystem(ctx, indicatorsSystemVersion.getIndicatorsSystem(), RoleEnum.TECNICO_SISTEMA_INDICADORES);

        // Update
        Dimension dimension = getIndicatorsSystemsService().updateDimensionLocation(ctx, uuid, parentTargetUuid, orderInLevel);

        // Transform to Dto
        return do2DtoMapper.dimensionDoToDto(dimension);
    }

    @Override
    public IndicatorInstanceDto createIndicatorInstance(ServiceContext ctx, String indicatorsSystemUuid, IndicatorInstanceDto indicatorInstanceDto) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_SISTEMA_INDICADORES);
        checkAccessIndicatorsSystemByUuid(ctx, indicatorsSystemUuid, RoleEnum.TECNICO_SISTEMA_INDICADORES);

        // Transform
        IndicatorInstance indicatorInstance = dto2DoMapper.indicatorInstanceDtoToDo(ctx, indicatorInstanceDto);

        // Create indicator instance
        indicatorInstance = getIndicatorsSystemsService().createIndicatorInstance(ctx, indicatorsSystemUuid, indicatorInstance);

        // Transform to Dto to return
        return do2DtoMapper.indicatorInstanceDoToDto(indicatorInstance);
    }

    @Override
    public IndicatorInstanceDto retrieveIndicatorInstance(ServiceContext ctx, String uuid) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        IndicatorInstance indicatorInstance = getIndicatorsSystemsService().retrieveIndicatorInstance(ctx, uuid);

        // Transform
        return do2DtoMapper.indicatorInstanceDoToDto(indicatorInstance);
    }

    @Override
    public void deleteIndicatorInstance(ServiceContext ctx, String uuid) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_SISTEMA_INDICADORES);
        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().retrieveIndicatorsSystemByIndicatorInstance(ctx, uuid);
        checkAccessIndicatorsSystem(ctx, indicatorsSystemVersion.getIndicatorsSystem(), RoleEnum.TECNICO_SISTEMA_INDICADORES);

        // Delete
        getIndicatorsSystemsService().deleteIndicatorInstance(ctx, uuid);
    }

    @Override
    public IndicatorInstanceDto updateIndicatorInstance(ServiceContext ctx, IndicatorInstanceDto indicatorInstanceDto) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_SISTEMA_INDICADORES);
        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().retrieveIndicatorsSystemByIndicatorInstance(ctx, indicatorInstanceDto.getUuid());
        checkAccessIndicatorsSystem(ctx, indicatorsSystemVersion.getIndicatorsSystem(), RoleEnum.TECNICO_SISTEMA_INDICADORES);

        // Transform
        IndicatorInstance indicatorInstance = dto2DoMapper.indicatorInstanceDtoToDo(ctx, indicatorInstanceDto);

        // Update
        indicatorInstance = getIndicatorsSystemsService().updateIndicatorInstance(ctx, indicatorInstance);

        // Transform to Dto
        return do2DtoMapper.indicatorInstanceDoToDto(indicatorInstance);
    }

    @Override
    public IndicatorInstanceDto updateIndicatorInstanceLocation(ServiceContext ctx, String uuid, String parentTargetUuid, Long orderInLevel) throws MetamacException {

        // Security (role and access to this indicators system)
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_SISTEMA_INDICADORES);
        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().retrieveIndicatorsSystemByIndicatorInstance(ctx, uuid);
        checkAccessIndicatorsSystem(ctx, indicatorsSystemVersion.getIndicatorsSystem(), RoleEnum.TECNICO_SISTEMA_INDICADORES);

        // Update
        IndicatorInstance indicatorInstance = getIndicatorsSystemsService().updateIndicatorInstanceLocation(ctx, uuid, parentTargetUuid, orderInLevel);

        // Transform to Dto
        return do2DtoMapper.indicatorInstanceDoToDto(indicatorInstance);
    }

    @Override
    public List<GeographicalValueDto> retrieveGeographicalValuesByGranularityInIndicator(ServiceContext ctx, String indicatorUuid, String indicatorVersionNumber, String granularityUuid)
            throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        List<GeographicalValue> geographicalValues = getIndicatorsCoverageService().retrieveGeographicalValuesByGranularityInIndicator(ctx, indicatorUuid, indicatorVersionNumber, granularityUuid);

        // Transform
        List<GeographicalValueDto> geographicalValueDtos = new ArrayList<GeographicalValueDto>();
        for (GeographicalValue geoValue : geographicalValues) {
            geographicalValueDtos.add(do2DtoMapper.geographicalValueDoToDto(geoValue));
        }
        return geographicalValueDtos;
    }

    @Override
    public List<GeographicalGranularityDto> retrieveGeographicalGranularitiesInIndicator(ServiceContext ctx, String indicatorUuid, String indicatorVersionNumber) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        IndicatorVersion indicatorVersion = getIndicatorsService().retrieveIndicator(ctx, indicatorUuid, indicatorVersionNumber);

        List<GeographicalGranularity> geographicalGranularities = getIndicatorsCoverageService().retrieveGeographicalGranularitiesInIndicatorVersion(ctx, indicatorVersion);

        // Transform
        List<GeographicalGranularityDto> geographicalGranularityDtos = new ArrayList<GeographicalGranularityDto>();
        for (GeographicalGranularity geographicalGranularity : geographicalGranularities) {
            geographicalGranularityDtos.add(do2DtoMapper.geographicalGranularityDoToDto(geographicalGranularity));
        }

        return geographicalGranularityDtos;
    }

    @Override
    public List<TimeGranularityDto> retrieveTimeGranularitiesInIndicator(ServiceContext ctx, String indicatorUuid, String indicatorVersionNumber) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        List<TimeGranularity> timeGranularities = getIndicatorsCoverageService().retrieveTimeGranularitiesInIndicator(ctx, indicatorUuid, indicatorVersionNumber);

        // Transform
        List<TimeGranularityDto> timeGranularitiesDtos = new ArrayList<TimeGranularityDto>();
        for (TimeGranularity granularity : timeGranularities) {
            TimeGranularityDto timeGranularityDto = do2DtoMapper.timeGranularityDoToTimeGranularityDto(granularity);
            timeGranularitiesDtos.add(timeGranularityDto);
        }
        return timeGranularitiesDtos;
    }

    @Override
    public List<TimeValueDto> retrieveTimeValuesByGranularityInIndicator(ServiceContext ctx, String indicatorUuid, String indicatorVersionNumber, IstacTimeGranularityEnum granularity)
            throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        List<TimeValue> timeValues = getIndicatorsCoverageService().retrieveTimeValuesByGranularityInIndicator(ctx, indicatorUuid, indicatorVersionNumber, granularity);

        // Transform
        List<TimeValueDto> timeValuesDtos = new ArrayList<TimeValueDto>();
        for (TimeValue timeValue : timeValues) {
            TimeValueDto timeValueDto = do2DtoMapper.timeValueDoToTimeValueDto(timeValue);
            timeValuesDtos.add(timeValueDto);
        }
        return timeValuesDtos;
    }

    @Override
    public IndicatorDto createIndicator(ServiceContext ctx, IndicatorDto indicatorDto) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_PRODUCCION, RoleEnum.TECNICO_APOYO_PRODUCCION);

        // Transform
        IndicatorVersion indicatorVersion = dto2DoMapper.indicatorDtoToDo(ctx, indicatorDto);

        // Create
        IndicatorVersion indicatorVersionCreated = getIndicatorsService().createIndicator(ctx, indicatorVersion);

        // Transform to Dto
        return do2DtoMapper.indicatorDoToDto(ctx, indicatorVersionCreated);
    }

    @Override
    public IndicatorDto retrieveIndicator(ServiceContext ctx, String uuid, String versionNumber) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        IndicatorVersion indicatorVersion = getIndicatorsService().retrieveIndicator(ctx, uuid, versionNumber);

        // Transform to Dto
        return do2DtoMapper.indicatorDoToDto(ctx, indicatorVersion);
    }

    @Override
    public IndicatorDto retrieveIndicatorByCode(ServiceContext ctx, String code, String versionNumber) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        IndicatorVersion indicatorVersion = getIndicatorsService().retrieveIndicatorByCode(ctx, code, versionNumber);

        // Transform to Dto
        return do2DtoMapper.indicatorDoToDto(ctx, indicatorVersion);
    }

    @Override
    public void deleteIndicator(ServiceContext ctx, String uuid) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_PRODUCCION, RoleEnum.TECNICO_APOYO_PRODUCCION);

        // Delete
        getIndicatorsService().deleteIndicator(ctx, uuid);
    }

    @Override
    public IndicatorDto updateIndicator(ServiceContext ctx, IndicatorDto indicatorDto) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_PRODUCCION, RoleEnum.TECNICO_APOYO_PRODUCCION);

        // Transform
        IndicatorVersion indicatorVersion = dto2DoMapper.indicatorDtoToDo(ctx, indicatorDto);

        // Update
        indicatorVersion = getIndicatorsService().updateIndicatorVersion(ctx, indicatorVersion);

        // Transform to Dto
        return do2DtoMapper.indicatorDoToDto(ctx, indicatorVersion);
    }

    @Override
    public IndicatorDto sendIndicatorToProductionValidation(ServiceContext ctx, String uuid) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_PRODUCCION, RoleEnum.TECNICO_APOYO_PRODUCCION);

        IndicatorVersion indicatorVersion = getIndicatorsService().sendIndicatorToProductionValidation(ctx, uuid);

        // Transform to Dto
        return do2DtoMapper.indicatorDoToDto(ctx, indicatorVersion);
    }

    @Override
    public IndicatorDto rejectIndicatorProductionValidation(ServiceContext ctx, String uuid) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_PRODUCCION);

        IndicatorVersion indicatorVersion = getIndicatorsService().rejectIndicatorProductionValidation(ctx, uuid);

        // Transform to Dto
        return do2DtoMapper.indicatorDoToDto(ctx, indicatorVersion);
    }

    @Override
    public IndicatorDto sendIndicatorToDiffusionValidation(ServiceContext ctx, String uuid) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_PRODUCCION);

        IndicatorVersion indicatorVersion = getIndicatorsService().sendIndicatorToDiffusionValidation(ctx, uuid);

        // Transform to Dto
        return do2DtoMapper.indicatorDoToDto(ctx, indicatorVersion);
    }

    @Override
    public IndicatorDto rejectIndicatorDiffusionValidation(ServiceContext ctx, String uuid) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_DIFUSION);

        IndicatorVersion indicatorVersion = getIndicatorsService().rejectIndicatorDiffusionValidation(ctx, uuid);

        // Transform to Dto
        return do2DtoMapper.indicatorDoToDto(ctx, indicatorVersion);
    }

    @Override
    public PublishIndicatorResultDto publishIndicator(ServiceContext ctx, String uuid) throws MetamacException {
        PublishIndicatorResultDto publishIndicatorResultDto = new PublishIndicatorResultDto();

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_DIFUSION, RoleEnum.TECNICO_APOYO_DIFUSION);

        PublishIndicatorResult publishIndicatorResult = getIndicatorsService().publishIndicator(ctx, uuid);

        IndicatorDto indicatorDto;
        if (publishIndicatorResult.getPublicationFailedReason() == null) {
            SendStreamMessageResult streamMessageResult = getIndicatorsService().sendIndicator(ctx, publishIndicatorResult.getIndicatorVersion());
            indicatorDto = do2DtoMapper.indicatorDoToDto(ctx, getIndicatorsService().retrieveIndicatorPublished(ctx, uuid));
            publishIndicatorResultDto.setNotificationFailedReason(streamMessageResultToMetamacException(ctx, streamMessageResult));
        } else {
            indicatorDto = do2DtoMapper.indicatorDoToDto(ctx, publishIndicatorResult.getIndicatorVersion());
            publishIndicatorResultDto.setPublicationFailedReason(publishIndicatorResult.getPublicationFailedReason());
        }
        publishIndicatorResultDto.setIndicator(indicatorDto);

        return publishIndicatorResultDto;
    }

    @Override
    public SendStreamMessageResult resendIndicator(ServiceContext ctx, String code) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_DIFUSION, RoleEnum.TECNICO_APOYO_DIFUSION);

        // indicator version
        IndicatorVersion indicatorVersion = getIndicatorsService().retrieveIndicatorPublishedByCode(ctx, code);

        // Send and return indicator version
        return getIndicatorsService().sendIndicator(ctx, indicatorVersion);
    }

    @Override
    public void resendAllPendingAndFailedMessages(ServiceContext ctx) throws MetamacException {
        for (StreamMessagingCallback<?, ?, ?> streamMessagingCallback : streamMessagingCallbacks) {
            streamMessagingService.resendAllPendingAndFailedMessages(streamMessagingCallback);
        }
    }

    @Override
    public IndicatorDto archiveIndicator(ServiceContext ctx, String uuid) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_DIFUSION);

        IndicatorVersion indicatorVersion = getIndicatorsService().archiveIndicator(ctx, uuid);

        // Transform to Dto
        return do2DtoMapper.indicatorDoToDto(ctx, indicatorVersion);
    }

    @Override
    public IndicatorDto versioningIndicator(ServiceContext ctx, String uuid, VersionTypeEnum versionType) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_PRODUCCION, RoleEnum.TECNICO_APOYO_PRODUCCION);

        // Versioning
        IndicatorVersion indicatorVersionCreated = getIndicatorsService().versioningIndicator(ctx, uuid, versionType);

        // Transform to Dto
        return do2DtoMapper.indicatorDoToDto(ctx, indicatorVersionCreated);
    }

    @Override
    public MetamacCriteriaResult<IndicatorSummaryDto> findIndicators(ServiceContext ctx, MetamacCriteria criteria) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Transform
        SculptorCriteria sculptorCriteria = metamacCriteria2SculptorCriteriaMapper.getIndicatorVersionCriteriaMapper().metamacCriteria2SculptorCriteria(criteria);

        // Find
        PagedResult<IndicatorVersion> result = getIndicatorsService().findIndicators(ctx, sculptorCriteria.getConditions(), sculptorCriteria.getPagingParameter());

        // Transform
        return sculptorCriteria2MetamacCriteriaMapper.pageResultToMetamacCriteriaResultIndicatorSummary(ctx, result, sculptorCriteria.getPageSize());
    }

    @Override
    public String exportIndicatorsTsv(ServiceContext ctx, MetamacCriteria criteria) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Transform
        SculptorCriteria sculptorCriteria = metamacCriteria2SculptorCriteriaMapper.getIndicatorVersionCriteriaMapper().metamacCriteria2SculptorCriteria(criteria);

        // Export
        return getIndicatorsService().exportIndicatorsTsv(ctx, sculptorCriteria.getConditions());
    }

    @Override
    public void disableNotifyPopulationErrors(ServiceContext ctx, String indicatorVersionUuid) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ADMINISTRADOR);

        getIndicatorsService().disableNotifyPopulationErrors(ctx, indicatorVersionUuid);
    }

    @Override
    public void enableNotifyPopulationErrors(ServiceContext ctx, String indicatorVersionUuid) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ADMINISTRADOR);

        getIndicatorsService().enableNotifyPopulationErrors(ctx, indicatorVersionUuid);
    }

    @Override
    public DataSourceDto createDataSource(ServiceContext ctx, String indicatorUuid, DataSourceDto dataSourceDto) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_PRODUCCION, RoleEnum.TECNICO_APOYO_PRODUCCION);

        // Transform
        DataSource dataSource = dto2DoMapper.dataSourceDtoToDo(ctx, dataSourceDto);

        // Create
        dataSource = getIndicatorsService().createDataSource(ctx, indicatorUuid, dataSource);

        // Transform to Dto to return
        return do2DtoMapper.dataSourceDoToDto(dataSource);
    }

    @Override
    public DataSourceDto retrieveDataSource(ServiceContext ctx, String uuid) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        DataSource dataSource = getIndicatorsService().retrieveDataSource(ctx, uuid);

        // Transform
        return do2DtoMapper.dataSourceDoToDto(dataSource);
    }

    @Override
    public void deleteDataSource(ServiceContext ctx, String uuid) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_PRODUCCION, RoleEnum.TECNICO_APOYO_PRODUCCION);

        // Delete
        getIndicatorsService().deleteDataSource(ctx, uuid);
    }

    @Override
    public List<DataSourceDto> retrieveDataSourcesByIndicator(ServiceContext ctx, String indicatorUuid, String indicatorVersion) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve dataSources
        List<DataSource> dataSources = getIndicatorsService().retrieveDataSourcesByIndicator(ctx, indicatorUuid, indicatorVersion);

        // Transform
        List<DataSourceDto> dataSourcesDto = new ArrayList<DataSourceDto>();
        for (DataSource dataSource : dataSources) {
            dataSourcesDto.add(do2DtoMapper.dataSourceDoToDto(dataSource));
        }

        return dataSourcesDto;
    }

    @Override
    public DataSourceDto updateDataSource(ServiceContext ctx, DataSourceDto dataSourceDto) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.TECNICO_PRODUCCION, RoleEnum.TECNICO_APOYO_PRODUCCION);

        // Transform and update
        DataSource dataSource = dto2DoMapper.dataSourceDtoToDo(ctx, dataSourceDto);

        // Update
        dataSource = getIndicatorsService().updateDataSource(ctx, dataSource);

        // Transform
        return do2DtoMapper.dataSourceDoToDto(dataSource);
    }


    @Override
    public DataStructureDto retrieveDataStructure(ServiceContext ctx, String uuid) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Service call
        DataStructure dataStruc = getIndicatorsDataService().retrieveDataStructure(ctx, uuid);

        // Transform
        return do2DtoMapper.dataStructureDoToDto(dataStruc);
    }

    @Override
    public DataStructureDto retrieveJsonStatData(ServiceContext ctx, String uuid) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Service call
        JsonStatData jsonStatDataStructure = getIndicatorsDataService().retrieveJsonStatData(ctx, uuid);

        // Transform
        return do2DtoMapper.dataStructureDoToDto(uuid, jsonStatDataStructure);
    }


    @Override
    public List<IndicatorVersion> updateIndicatorsDataFromJsonStat(ServiceContext ctx) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        return getIndicatorsDataService().updateIndicatorsDataFromJsonStat(ctx);
    }

    @Override
    public List<IndicatorVersion> updateIndicatorsDataFromMetamac(ServiceContext ctx, SpecificRecordBase message) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        return getIndicatorsDataService().updateIndicatorsDataFromMetamac(ctx, message);
    }

    @Override
    public List<IndicatorVersion> updateIndicatorsDataFromExternalDataSource(ServiceContext ctx, SpecificRecordBase message) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        return getIndicatorsDataService().updateIndicatorsDataFromExternalDataSource(ctx, message);
    }

    // Single indicator, single transaction — used by IndicatorsUpdateJob's per-indicator loop
    @Override
    public Indicator populateIndicatorVersionData(ServiceContext ctx, String indicatorUuid, String indicatorVersionNumber) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        return getIndicatorsDataService().populateIndicatorVersionData(ctx, indicatorUuid, indicatorVersionNumber);
    }

    @Override
    public Indicator populateIndicatorVersionDataById(ServiceContext ctx, Long indicatorVersionId) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        return getIndicatorsDataService().populateIndicatorVersionDataById(ctx, indicatorVersionId);
    }

    @Override
    public List<IndicatorVersion> findIndicatorsVersionNeedsUpdate(ServiceContext ctx) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        return getIndicatorsDataService().findIndicatorsVersionNeedsUpdate(ctx);
    }

    @Override
    public IndicatorVersion registerIndicatorPopulationFailure(ServiceContext ctx, Long indicatorVersionId) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        return getIndicatorsDataService().registerIndicatorPopulationFailure(ctx, indicatorVersionId);
    }

    @Override
    public void clearNeedsUpdateForArchivedVersion(ServiceContext ctx, Long indicatorVersionId) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        getIndicatorsDataService().clearNeedsUpdateForArchivedVersion(ctx, indicatorVersionId);
    }

    @Override
    public void updateGeopgraphicalValuesFromSrmVariableElements(ServiceContext ctx, SpecificRecordBase message) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);
        // Service call
        try {
            this.getIndicatorsSystemsService().updateGeopgraphicalValuesFromSrmVariableElements(ctx, message);
        } catch (PersistenceException e) {
            String uuid = StringUtils.EMPTY;
            if (message != null) {
                VariableElementAvro variableElementAvro = (VariableElementAvro) message;
                uuid = variableElementAvro.getCode();

            }
            throw new MetamacException(e, ServiceExceptionType.GEOGRAPHICAL_VALUE_CAN_NOT_BE_REMOVED, uuid);
        }
    }

    @Override
    public void processCodelistKafkaMessage(ServiceContext ctx, SpecificRecordBase message) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        StreamMessageCodelistActionEnum streamMessageCodelistActionEnum = getIndicatorsService().getCodelistAction(ctx, message);

        if (streamMessageCodelistActionEnum == null) {
            return;
        }

        if (StreamMessageCodelistActionEnum.GEOGRAPHICAL_VALUES.equals(streamMessageCodelistActionEnum)) {
            populateIndicatorsDataFromGeographicalCodelist(ctx, message);
        } else if (StreamMessageCodelistActionEnum.GEOGRAPHICAL_GRANURALITIES.equals(streamMessageCodelistActionEnum)) {
            updateGeopgraphicalGranularities(ctx, message);
        }

        if (StreamMessageCodelistActionEnum.GEOGRAPHICAL_VALUES.equals(streamMessageCodelistActionEnum) || StreamMessageCodelistActionEnum.MEASURE_VALUES.equals(streamMessageCodelistActionEnum)) {
            this.getIndicatorsDataService().processSrmResourcesKafkaMessage(ctx, message);
        }
    }

    private void populateIndicatorsDataFromGeographicalCodelist(ServiceContext ctx, SpecificRecordBase message) throws MetamacException {

        List<IndicatorVersion> indicatorsVersionToPopulate = this.getIndicatorsService().retrieveIndicatorsByGeographicalCodelist(ctx, message);

        populateIndicatorsDataFromGeographicalCodelist(ctx, indicatorsVersionToPopulate);
    }

    private void populateIndicatorsDataFromGeographicalCodelist(ServiceContext ctx, List<IndicatorVersion> indicatorsVersionToPopulate) throws MetamacException {

        LOG.info("Starting populate indicators because changes in geographical codelist. Number of affected indicators {} indicatores", indicatorsVersionToPopulate.size());
        Set<String> indicatorsByIndicatorsVersion = new HashSet<>();
        for (IndicatorVersion indicatorVersion : indicatorsVersionToPopulate) {
            try {
                if (!indicatorsByIndicatorsVersion.contains(indicatorVersion.getIndicator().getCode())) {
                    indicatorsByIndicatorsVersion.add(indicatorVersion.getIndicator().getCode());
                    getIndicatorsDataService().planifyPopulateIndicatorData(ctx, indicatorVersion.getIndicator().getUuid(), false);
                }
            } catch (MetamacException e) {
                LOG.error(String.format("Error updating indicator %s after receiving geographical codelist update ", indicatorVersion.getCode()), e);
            }
        }

        LOG.info("Finished populate indicators because changes in geographical codelist");
    }

    private void updateGeopgraphicalGranularities(ServiceContext ctx, SpecificRecordBase message) throws MetamacException {
        this.getIndicatorsSystemsService().updateGeopgraphicalGranularitiesFromSrmGranularityCodelist(ctx, message);
    }

    @Override
    public void planifyPopulateIndicatorData(ServiceContext ctx, String indicatorUuid, boolean sendNotifications) throws MetamacException {
        // Security
        SecurityUtils.canPopulateIndicatorData(ctx);

        getIndicatorsDataService().planifyPopulateIndicatorData(ctx, indicatorUuid, sendNotifications);
    }

    // -------------------------------------------------------------------------------------------
    // GEOGRAPHICAL VALUES
    // -------------------------------------------------------------------------------------------

    @Override
    public GeographicalValueDto retrieveGeographicalValue(ServiceContext ctx, String uuid) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        GeographicalValue geographicalValue = getIndicatorsSystemsService().retrieveGeographicalValue(ctx, uuid);

        // Transform
        return do2DtoMapper.geographicalValueDoToDto(geographicalValue);
    }

    @Override
    public MetamacCriteriaResult<GeographicalValueDto> findGeographicalValues(ServiceContext ctx, MetamacCriteria metamacCriteria) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Transform
        if (metamacCriteria == null) {
            metamacCriteria = new MetamacCriteria();
        }
        if (CollectionUtils.isEmpty(metamacCriteria.getOrdersBy())) {
            // Default order
            // Granularity
            MetamacCriteriaOrder orderGranularity = new MetamacCriteriaOrder();
            orderGranularity.setPropertyName(GeographicalValueCriteriaOrderEnum.GEOGRAPHICAL_GRANULARITY_UUID.name());
            orderGranularity.setType(OrderTypeEnum.ASC);
            metamacCriteria.getOrdersBy().add(orderGranularity);
            // Order in granularity
            MetamacCriteriaOrder orderOrderInGranularity = new MetamacCriteriaOrder();
            orderOrderInGranularity.setPropertyName(GeographicalValueCriteriaOrderEnum.ORDER.name());
            orderOrderInGranularity.setType(OrderTypeEnum.ASC);
            metamacCriteria.getOrdersBy().add(orderOrderInGranularity);
        }
        SculptorCriteria sculptorCriteria = metamacCriteria2SculptorCriteriaMapper.getGeographicalValueCriteriaMapper().metamacCriteria2SculptorCriteria(metamacCriteria);

        PagedResult<GeographicalValue> result = getIndicatorsSystemsService().findGeographicalValues(ctx, sculptorCriteria.getConditions(), sculptorCriteria.getPagingParameter());

        // Transform - return all elements. There is not limit of 1000 elements.
        return sculptorCriteria2MetamacCriteriaMapper.pageResultToMetamacCriteriaResultGeographicalValue(result, sculptorCriteria.getPageSize());
    }

    @Override
    public MetamacCriteriaResult<RelatedResourceDto> findGeographicalValuesForIndicatorByCondition(ServiceContext ctx, MetamacCriteria metamacCriteria) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        SculptorCriteria sculptorCriteria = metamacCriteria2SculptorCriteriaMapper.getGeographicalValueCriteriaMapper().metamacCriteria2SculptorCriteria(metamacCriteria);

        PagedResult<GeographicalValue> result = getIndicatorsSystemsService().findGeographicalValues(ctx, sculptorCriteria.getConditions(), sculptorCriteria.getPagingParameter());

        // Transform - return all elements. There is not limit of 1000 elements.
        return sculptorCriteria2MetamacCriteriaMapper.pageResultVariableElementToMetamacCriteriaResultRelatedResource(result, sculptorCriteria.getPageSize());
    }

    // -------------------------------------------------------------------------------------------
    // GEOGRAPHICAL GRANULARITIES
    // -------------------------------------------------------------------------------------------

    @Override
    public MetamacCriteriaResult<GeographicalGranularityDto> findGeographicalGranularities(ServiceContext ctx, MetamacCriteria metamacCriteria) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Transform
        SculptorCriteria sculptorCriteria = metamacCriteria2SculptorCriteriaMapper.getGeographicalGranularityCriteriaMapper().metamacCriteria2SculptorCriteria(metamacCriteria);

        // Find
        PagedResult<GeographicalGranularity> result = getIndicatorsSystemsService().findGeographicalGranularities(ctx, sculptorCriteria.getConditions(), sculptorCriteria.getPagingParameter());

        // Transform
        return sculptorCriteria2MetamacCriteriaMapper.pageResultToMetamacCriteriaResultGeographicalGranularity(result, sculptorCriteria.getPageSize());
    }

    @Override
    public GeographicalGranularityDto retrieveGeographicalGranularity(ServiceContext ctx, String uuid) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        GeographicalGranularity geographicalGranularity = getIndicatorsSystemsService().retrieveGeographicalGranularity(ctx, uuid);

        // Transform
        return do2DtoMapper.geographicalGranularityDoToDto(geographicalGranularity);
    }

    @Override
    public List<GeographicalGranularityDto> retrieveGeographicalGranularities(ServiceContext ctx) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        List<GeographicalGranularity> geographicalGranularitys = getIndicatorsSystemsService().retrieveGeographicalGranularities(ctx);

        // Transform
        List<GeographicalGranularityDto> geographicalGranularitysDto = new ArrayList<GeographicalGranularityDto>();
        for (GeographicalGranularity geographicalGranularity : geographicalGranularitys) {
            geographicalGranularitysDto.add(do2DtoMapper.geographicalGranularityDoToDto(geographicalGranularity));
        }

        return geographicalGranularitysDto;
    }

    // -------------------------------------------------------------------------------------------
    // UNIT MULTIPLIERS
    // -------------------------------------------------------------------------------------------

    @Override
    public MetamacCriteriaResult<UnitMultiplierDto> findUnitMultipliers(ServiceContext ctx, MetamacCriteria metamacCriteria) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Transform
        SculptorCriteria sculptorCriteria = metamacCriteria2SculptorCriteriaMapper.getUnitMultiplierCriteriaMapper().metamacCriteria2SculptorCriteria(metamacCriteria);

        // Find
        PagedResult<UnitMultiplier> result = getIndicatorsService().findUnitMultipliers(ctx, sculptorCriteria.getConditions(), sculptorCriteria.getPagingParameter());

        // Transform
        return sculptorCriteria2MetamacCriteriaMapper.pageResultToMetamacCriteriaResultUnitMultiplier(result, sculptorCriteria.getPageSize());
    }

    @Override
    public List<UnitMultiplierDto> retrieveUnitsMultipliers(ServiceContext ctx) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ANY_ROLE_ALLOWED);

        // Retrieve
        List<UnitMultiplier> unitsMultipliers = getIndicatorsService().retrieveUnitsMultipliers(ctx);

        // Transform
        List<UnitMultiplierDto> unitsMultipliersDto = new ArrayList<UnitMultiplierDto>();
        for (UnitMultiplier unitMultiplier : unitsMultipliers) {
            unitsMultipliersDto.add(do2DtoMapper.unitMultiplierDoToDto(unitMultiplier));
        }

        return unitsMultipliersDto;
    }

    @Override
    public UnitMultiplierDto createUnitMultiplier(ServiceContext ctx, UnitMultiplierDto unitMultiplierDto) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ADMINISTRADOR);

        // Transform to entity
        UnitMultiplier unitMultiplier = dto2DoMapper.unitMultiplierDtoToDo(ctx, unitMultiplierDto);

        // Service call
        unitMultiplier = getIndicatorsService().createUnitMultiplier(ctx, unitMultiplier);

        // Transform to Dto
        return do2DtoMapper.unitMultiplierDoToDto(unitMultiplier);
    }

    @Override
    public UnitMultiplierDto updateUnitMultiplier(ServiceContext ctx, UnitMultiplierDto unitMultiplierDto) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ADMINISTRADOR);

        // Transform to entity
        UnitMultiplier unitMultiplier = dto2DoMapper.unitMultiplierDtoToDo(ctx, unitMultiplierDto);

        // Service call
        unitMultiplier = getIndicatorsService().updateUnitMultiplier(ctx, unitMultiplier);

        // Transform to Dto
        return do2DtoMapper.unitMultiplierDoToDto(unitMultiplier);
    }

    @Override
    public void deleteUnitMultiplier(ServiceContext ctx, String unitMultiplierUuid) throws MetamacException {
        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ADMINISTRADOR);

        // Service call
        getIndicatorsService().deleteUnitMultiplier(ctx, unitMultiplierUuid);
    }

    // -------------------------------------------------------------------------------------------
    // OTHER PRIVATE METHODS
    // -------------------------------------------------------------------------------------------

    /**
     * Checks user has access to indicators system by code
     */
    private void checkAccessIndicatorsSystemByCode(ServiceContext ctx, String code, RoleEnum... roles) throws MetamacException {
        SecurityUtils.checkResourceIndicatorsSystemAllowed(ctx, code, roles);
    }

    /**
     * Retrieves indicators system by uuid and checks has access
     */
    private void checkAccessIndicatorsSystemByUuid(ServiceContext ctx, String uuid, RoleEnum... roles) throws MetamacException {
        IndicatorsSystemVersion indicatorsSystemVersion = getIndicatorsSystemsService().retrieveIndicatorsSystem(ctx, uuid, null);
        checkAccessIndicatorsSystem(ctx, indicatorsSystemVersion.getIndicatorsSystem(), roles);
    }

    /**
     * Checks user has access to indicators system
     */
    private void checkAccessIndicatorsSystem(ServiceContext ctx, IndicatorsSystem indicatorsSystem, RoleEnum... roles) throws MetamacException {
        checkAccessIndicatorsSystemByCode(ctx, indicatorsSystem.getCode(), roles);
    }

    /**
     * Mapper from SendStreamMessageResult to MetamacException
     */
    private MetamacException streamMessageResultToMetamacException(ServiceContext ctx, SendStreamMessageResult streamMessageResult) {
        if (streamMessageResult == null || streamMessageResult.getMainException() == null) {
            return null;
        }
        MetamacException notificationException = streamMessageResult.getMainException();
        List<MetamacExceptionItem> secondaryExceptionItems = new ArrayList<>();
        for (MetamacException secondaryExceptions : streamMessageResult.getSecondaryExceptions()) {
            secondaryExceptionItems.addAll(secondaryExceptions.getExceptionItems());
        }
        notificationException.getExceptionItems().addAll(secondaryExceptionItems);
        return TranslateExceptionUtils.translateMetamacException(ctx, notificationException);
    }

    @Override
    public void planifyExportsDsplJob(ServiceContext ctx, String systemUuid, String code, boolean mergeTimeGranularities, boolean isOperational) throws MetamacException {
        getIndicatorsDataService().planifyExportsDsplJob(ctx, systemUuid, code, mergeTimeGranularities, isOperational);
    }

    @Override
    public void updateCategoryCacheAll(ServiceContext ctx) throws MetamacException {

        // Security
        SecurityUtils.checkServiceOperationAllowed(ctx, RoleEnum.ADMINISTRADOR);

        // update category cache
        getIndicatorsService().updateCategoryCacheAll(ctx);
    }
}
