package es.gobcan.istac.indicators.core.util;

import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.joda.time.DateTime;

import es.gobcan.istac.indicators.core.domain.HasLastUpdate;

public class LastUpdateUtils {

    private LastUpdateUtils() {
    }

    public static void markLastUpdate(ServiceContext ctx, HasLastUpdate entity) {
        entity.setLastUpdate(new DateTime());
        entity.setLastUpdateBy(ctx.getUserId());
    }
}
