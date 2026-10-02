package es.gobcan.istac.indicators.core.job;

import java.util.List;

import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.core.common.util.ApplicationContextProvider;
import org.siemac.metamac.sso.client.MetamacPrincipal;
import org.siemac.metamac.sso.client.MetamacPrincipalAccess;
import org.siemac.metamac.sso.client.SsoClientConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import es.gobcan.istac.indicators.core.constants.IndicatorsConstants;
import es.gobcan.istac.indicators.core.domain.IndicatorVersion;
import es.gobcan.istac.indicators.core.enume.domain.RoleEnum;
import es.gobcan.istac.indicators.core.service.NoticesRestInternalService;
import es.gobcan.istac.indicators.core.serviceapi.IndicatorsServiceFacade;

// Emergency fallback for JSON-stat. The normal path is the JAXI Kafka topic, which already marks
// needsUpdate=true; this job re-adds polling detection for what Kafka cannot cover: broker down, or a
// JSON-stat source that does not publish to Kafka. It only marks needsUpdate=true - IndicatorsUpdateJob
// does the populate on its next tick. Ships disabled: its cron expression defaults to a sentinel year
// that never arrives in practice, and enabling it in TB_DATA_CONFIGURATIONS requires an application
// restart, because the Quartz trigger is only built once, at startup (JobsSchedulerListener).
// Depends on org.quartz.threadPool.threadCount=1: with a single worker this job cannot overlap
// IndicatorsUpdateJob's populate, which is why detection does not claim claimBatchPopulationLock.
@DisallowConcurrentExecution
public class IndicatorsJsonStatPollingJob implements Job {

    private static Logger           LOG = LoggerFactory.getLogger(IndicatorsJsonStatPollingJob.class);

    private IndicatorsServiceFacade indicatorsServiceFacade;

    public IndicatorsJsonStatPollingJob() {
    }

    private IndicatorsServiceFacade getIndicatorsServiceFacade() {
        if (indicatorsServiceFacade == null) {
            indicatorsServiceFacade = ApplicationContextProvider.getApplicationContext().getBean(IndicatorsServiceFacade.class);
        }
        return indicatorsServiceFacade;
    }

    private NoticesRestInternalService getNoticesRestInternalService() {
        return (NoticesRestInternalService) ApplicationContextProvider.getApplicationContext().getBean(NoticesRestInternalService.BEAN_ID);
    }

    @Override
    public void execute(JobExecutionContext context) {

        ServiceContext serviceContext = new ServiceContext("jsonStatPollingJob", context.getFireInstanceId(), "metamac-core");
        MetamacPrincipal metamacPrincipal = new MetamacPrincipal();
        metamacPrincipal.setUserId(serviceContext.getUserId());
        metamacPrincipal.getAccesses().add(new MetamacPrincipalAccess(RoleEnum.ADMINISTRADOR.getName(), IndicatorsConstants.SECURITY_APPLICATION_ID, null));
        serviceContext.setProperty(SsoClientConstants.PRINCIPAL_ATTRIBUTE, metamacPrincipal);

        try {
            LOG.info("Detecting updated JSON-stat files by polling...");
            List<IndicatorVersion> failedDetectionIndicators = getIndicatorsServiceFacade().updateIndicatorsDataFromJsonStat(serviceContext);
            if (!failedDetectionIndicators.isEmpty()) {
                getNoticesRestInternalService().createUpdateIndicatorsDataErrorBackgroundNotification(failedDetectionIndicators);
            }
        } catch (MetamacException e) {
            LOG.error("Error detecting updated JSON-stat files", e);
        }
    }
}
