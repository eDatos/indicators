package es.gobcan.istac.indicators.core.domain;

import org.joda.time.DateTime;

public interface HasLastUpdate {

    DateTime getLastUpdate();
    void setLastUpdate(DateTime lastUpdate);
    String getLastUpdateBy();
    void setLastUpdateBy(String lastUpdateBy);
}
