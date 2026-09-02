package es.gobcan.istac.indicators.core.job;

import java.util.ArrayList;
import java.util.List;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.collections.Predicate;
import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.PersistJobDataAfterExecution;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.core.common.util.ApplicationContextProvider;
import org.siemac.metamac.sso.client.MetamacPrincipal;
import org.siemac.metamac.sso.client.MetamacPrincipalAccess;
import org.siemac.metamac.sso.client.SsoClientConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import es.gobcan.istac.indicators.core.constants.IndicatorsConstants;
import es.gobcan.istac.indicators.core.domain.IndicatorVersion;
import es.gobcan.istac.indicators.core.enume.domain.IndicatorProcStatusEnum;
import es.gobcan.istac.indicators.core.enume.domain.RoleEnum;
import es.gobcan.istac.indicators.core.service.NoticesRestInternalService;
import es.gobcan.istac.indicators.core.serviceapi.IndicatorsServiceFacade;
import es.gobcan.istac.indicators.core.task.serviceapi.TaskServiceFacade;

// Single process for all indicator data reload: Kafka consumers and the JAXI topic only mark
// needsUpdate=true now, this job does the actual populate. @DisallowConcurrentExecution + a single
// Quartz worker (org.quartz.threadPool.threadCount=1) guarantee it never overlaps with itself.
@PersistJobDataAfterExecution
@DisallowConcurrentExecution
public class IndicatorsUpdateJob implements Job {

    private static Logger           LOG = LoggerFactory.getLogger(IndicatorsUpdateJob.class);

    private IndicatorsServiceFacade indicatorsServiceFacade;
    private TaskServiceFacade       taskServiceFacade;

    public IndicatorsUpdateJob() {
    }

    private IndicatorsServiceFacade getIndicatorsServiceFacade() {
        if (indicatorsServiceFacade == null) {
            indicatorsServiceFacade = ApplicationContextProvider.getApplicationContext().getBean(IndicatorsServiceFacade.class);
        }
        return indicatorsServiceFacade;
    }

    private TaskServiceFacade getTaskServiceFacade() {
        if (taskServiceFacade == null) {
            taskServiceFacade = (TaskServiceFacade) ApplicationContextProvider.getApplicationContext().getBean(TaskServiceFacade.BEAN_ID);
        }
        return taskServiceFacade;
    }

    @Override
    public void execute(JobExecutionContext context) {

        ServiceContext serviceContext = new ServiceContext("updateJob", context.getFireInstanceId(), "metamac-core");
        MetamacPrincipal metamacPrincipal = new MetamacPrincipal();
        metamacPrincipal.setUserId(serviceContext.getUserId());
        metamacPrincipal.getAccesses().add(new MetamacPrincipalAccess(RoleEnum.ADMINISTRADOR.getName(), IndicatorsConstants.SECURITY_APPLICATION_ID, null));
        serviceContext.setProperty(SsoClientConstants.PRINCIPAL_ATTRIBUTE, metamacPrincipal);

        List<IndicatorVersion> failedPopulationIndicators = new ArrayList<>();

        runDetectionPhase(serviceContext, failedPopulationIndicators);
        processPendingIndicators(serviceContext, failedPopulationIndicators);

        createUpdateIndicatorsDataErrorBackgroundNotification(failedPopulationIndicators);
    }

    // JSON-stat has no Kafka notification, so this is its only way to detect an updated file: only marks
    // needsUpdate=true, does not populate (same as the other origins).
    private void runDetectionPhase(ServiceContext ctx, List<IndicatorVersion> failedPopulationIndicators) {
        try {
            LOG.info("Updating indicators Data from JSON-stat...");
            addAllIfNotExists(failedPopulationIndicators, getIndicatorsServiceFacade().updateIndicatorsDataFromJsonStat(ctx));
        } catch (MetamacException e) {
            LOG.error("Error updating indicators Data from JSON-stat", e);
        }
    }

    private void processPendingIndicators(ServiceContext ctx, List<IndicatorVersion> failedPopulationIndicators) {
        List<IndicatorVersion> pending;
        try {
            pending = getIndicatorsServiceFacade().findIndicatorsVersionNeedsUpdate(ctx);
        } catch (MetamacException e) {
            LOG.error("Error retrieving indicator versions pending a data update", e);
            return;
        }
        if (!pending.isEmpty()) {
            LOG.info("Total indicatorsVersions that needs to be updated: {}", pending.size());
        }
        for (IndicatorVersion indicatorVersion : pending) {
            processPendingIndicator(ctx, indicatorVersion, failedPopulationIndicators);
        }
    }

    private void processPendingIndicator(ServiceContext ctx, IndicatorVersion indicatorVersion, List<IndicatorVersion> failedPopulationIndicators) {
        try {
            String uuid = indicatorVersion.getIndicator().getUuid(); // EAGER (IndicatorVersionBase), safe outside the detection session

            if (IndicatorProcStatusEnum.ARCHIVED.equals(indicatorVersion.getProcStatus())) {
                clearArchivedPending(ctx, indicatorVersion, uuid);
                return;
            }
            if (getTaskServiceFacade().existsTaskForResource(ctx, uuid)) {
                return; // claimed by publish/versioning/manual reload; needsUpdate stays true, next pass picks it up
            }
            populateWithLock(ctx, indicatorVersion, uuid, failedPopulationIndicators);
        } catch (MetamacException e) {
            LOG.error("Unexpected error processing pending indicator {}", indicatorVersion.getIndicator().getCode(), e);
        }
    }

    private void clearArchivedPending(ServiceContext ctx, IndicatorVersion indicatorVersion, String uuid) throws MetamacException {
        LOG.warn("Archived indicator {} version {} was pending needsUpdate=true, clearing", indicatorVersion.getIndicator().getCode(), indicatorVersion.getVersionNumber());
        getIndicatorsServiceFacade().clearNeedsUpdateForArchivedVersion(ctx, uuid, indicatorVersion.getVersionNumber());
    }

    private void populateWithLock(ServiceContext ctx, IndicatorVersion indicatorVersion, String uuid, List<IndicatorVersion> failedPopulationIndicators) throws MetamacException {
        getTaskServiceFacade().claimBatchPopulationLock(ctx, uuid);
        try {
            LOG.info("Updating indicatorVersion with code {} and version {}", indicatorVersion.getIndicator().getCode(), indicatorVersion.getVersionNumber());
            getIndicatorsServiceFacade().populateIndicatorVersionData(ctx, uuid, indicatorVersion.getVersionNumber());
        } catch (MetamacException e) {
            registerAndLogFailure(ctx, indicatorVersion, uuid, e, failedPopulationIndicators);
        } finally {
            getTaskServiceFacade().releaseBatchPopulationLock(ctx, uuid);
        }
    }

    private void registerAndLogFailure(ServiceContext ctx, IndicatorVersion indicatorVersion, String uuid, MetamacException e, List<IndicatorVersion> failedPopulationIndicators) {
        String code = indicatorVersion.getIndicator().getCode();
        String version = indicatorVersion.getVersionNumber();
        try {
            IndicatorVersion updated = getIndicatorsServiceFacade().registerIndicatorPopulationFailure(ctx, uuid, version);
            if (updated.getConsecutivePopulationFailures() == 1) {
                LOG.error("Error populating indicatorVersion. Indicator: {} . Version: {}", new Object[]{code, version, e});
                failedPopulationIndicators.add(updated); // only the first failure of an episode enters the aggregated notification
            } else {
                LOG.error("Error populating indicatorVersion. Indicator: {} . Version: {}: consecutive failure #{} since {}",
                        new Object[]{code, version, updated.getConsecutivePopulationFailures(), updated.getFirstPopulationFailureDate()});
            }
        } catch (MetamacException registerException) {
            LOG.error("Error populating indicatorVersion. Indicator: {} . Version: {} (and failed to register the failure)", new Object[]{code, version, registerException});
        }
    }

    private void createUpdateIndicatorsDataErrorBackgroundNotification(List<IndicatorVersion> failedPopulationIndicators) {
        if (!failedPopulationIndicators.isEmpty()) {
            getNoticesRestInternalService().createUpdateIndicatorsDataErrorBackgroundNotification(failedPopulationIndicators);
        }
    }

    private void addAllIfNotExists(List<IndicatorVersion> failedPopulationIndicators, List<IndicatorVersion> failedPopulationIndicatorsFromJsonStat) {
        for (IndicatorVersion indicatorVersionFromJsonStat : failedPopulationIndicatorsFromJsonStat) {
            if (!checkExistsPreviousFailedPopulationIndicator(failedPopulationIndicators, indicatorVersionFromJsonStat.getUuid())) {
                failedPopulationIndicators.add(indicatorVersionFromJsonStat);
            }
        }
    }

    private boolean checkExistsPreviousFailedPopulationIndicator(List<IndicatorVersion> failedPopulationIndicators, String uuid) {
        return CollectionUtils.exists(failedPopulationIndicators, new Predicate() {

            @Override
            public boolean evaluate(Object object) {
                IndicatorVersion indicatorVersion = (IndicatorVersion) object;
                return indicatorVersion.getUuid().equals(uuid);
            }
        });
    }

    private NoticesRestInternalService getNoticesRestInternalService() {
        return (NoticesRestInternalService) ApplicationContextProvider.getApplicationContext().getBean(NoticesRestInternalService.BEAN_ID);
    }
}
