package es.gobcan.istac.indicators.core.repositoryimpl;

import java.sql.Timestamp;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.persistence.Query;

import org.fornax.cartridges.sculptor.framework.accessapi.ConditionalCriteria;
import org.fornax.cartridges.sculptor.framework.accessapi.ConditionalCriteriaBuilder;
import org.fornax.cartridges.sculptor.framework.accessapi.ConditionalCriteriaBuilder.ConditionRoot;
import org.fornax.cartridges.sculptor.framework.domain.LeafProperty;
import org.fornax.cartridges.sculptor.framework.domain.PagedResult;
import org.fornax.cartridges.sculptor.framework.domain.PagingParameter;
import org.joda.time.DateTime;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.springframework.stereotype.Repository;

import es.gobcan.istac.indicators.core.domain.IndicatorsSystemVersion;
import es.gobcan.istac.indicators.core.domain.IndicatorsSystemVersionProperties;
import es.gobcan.istac.indicators.core.enume.domain.IndicatorsSystemProcStatusEnum;
import static es.gobcan.istac.indicators.core.repositoryimpl.util.SqlQueryParameters.UUID;
import static es.gobcan.istac.indicators.core.repositoryimpl.util.SqlQueryParameters.VERSION_NUMBER;

/**
 * Repository implementation for IndicatorsSystemVersion
 */
@Repository("indicatorsSystemVersionRepository")
public class IndicatorsSystemVersionRepositoryImpl extends IndicatorsSystemVersionRepositoryBase {

    public IndicatorsSystemVersionRepositoryImpl() {
    }

    @Override
    public IndicatorsSystemVersion retrieveIndicatorsSystemVersion(String uuid, String versionNumber) {
        Map<String, Object> parameters = new HashMap<String, Object>();
        parameters.put(UUID, uuid);
        parameters.put(VERSION_NUMBER, versionNumber);
        List<IndicatorsSystemVersion> result = findByQuery("from IndicatorsSystemVersion isv where isv.indicatorsSystem.uuid = :uuid and isv.versionNumber = :versionNumber", parameters, 1);
        if (result == null || result.isEmpty()) {
            return null;
        } else {
            return result.get(0);
        }
    }

    @Override
    public List<IndicatorsSystemVersion> retrieveIndicatorsSystemPublishedForIndicator(String indicatorUuid) throws MetamacException {

        ConditionRoot<IndicatorsSystemVersion> criteria = ConditionalCriteriaBuilder.criteriaFor(IndicatorsSystemVersion.class);

        // Restrictions
        criteria.withProperty(IndicatorsSystemVersionProperties.procStatus()).eq(IndicatorsSystemProcStatusEnum.PUBLISHED);
        criteria.withProperty(new LeafProperty<IndicatorsSystemVersion>("childrenAllLevels.indicatorInstance.indicator", "uuid", false, IndicatorsSystemVersion.class)).eq(indicatorUuid);

        // Distinct
        criteria.distinctRoot();

        List<ConditionalCriteria> conditions = criteria.build();
        PagingParameter pagingParameter = PagingParameter.noLimits();

        // Find
        PagedResult<IndicatorsSystemVersion> result = findByCondition(conditions, pagingParameter);
        return result.getValues();
    }

    @Override
    public void updateLastUpdateById(Long id, DateTime lastUpdate, String lastUpdateBy) {
        // Native SQL bypasses Hibernate optimistic locking (no version check/increment).
        // This is intentional: concurrent Kafka threads may update the same system version simultaneously.
        // PersistentDateTimeWithZone stores: column1 = timestamp (millis), column2 = timezone ID.
        Timestamp lastUpdateTimestamp = new Timestamp(lastUpdate.getMillis());
        String timeZone = lastUpdate.getZone().getID();

        Query query = getEntityManager().createNativeQuery(
                "UPDATE TB_INDIC_SYSTEMS_VERSIONS SET LAST_UPDATE = :lastUpdate, LAST_UPDATE_TZ = :timeZone, LAST_UPDATE_BY = :lastUpdateBy WHERE ID = :id");
        query.setParameter("lastUpdate", lastUpdateTimestamp);
        query.setParameter("timeZone", timeZone);
        query.setParameter("lastUpdateBy", lastUpdateBy);
        query.setParameter("id", id);
        query.executeUpdate();
    }
}
