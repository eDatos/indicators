package es.gobcan.istac.indicators.core.serviceimpl.util;

import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.siemac.metamac.core.common.exception.MetamacException;

import es.gobcan.istac.indicators.core.error.ServiceExceptionType;
import es.gobcan.istac.indicators.core.error.utils.TranslateExceptionUtils;
import es.gobcan.istac.indicators.core.task.serviceapi.TaskService;

public class IndicatorsServicesUtils {

    private IndicatorsServicesUtils() {
        // NOTHING TO DO HERE
    }

    public static void checkNotTasksInProgress(ServiceContext ctx, TaskService taskService, String resourceId) throws MetamacException {
        if (taskService.existsTaskForResource(ctx, resourceId)) {
            // Translated here, not left to the caller: this exception often propagates straight to a GWT
            // action handler that just forwards it (WebExceptionUtils.createMetamacWebException), which does
            // not re-resolve the message for the session locale.
            throw TranslateExceptionUtils.translateMetamacException(ctx, new MetamacException(ServiceExceptionType.TASKS_IN_PROGRESS, resourceId));
        }
    }

}
