package es.gobcan.istac.indicators.web.client;

import org.siemac.metamac.web.common.client.utils.I18nMessagesBundle;

import com.google.gwt.core.client.GWT;
import com.google.gwt.resources.client.ClientBundle;
import com.google.gwt.resources.client.TextResource;

public interface IndicatorsEnumBundle extends ClientBundle, I18nMessagesBundle {

    IndicatorsEnumBundle ENUM_BUNDLE = GWT.create(IndicatorsEnumBundle.class);

    @Source("IndicatorsWebCoreMessages_es.properties")
    TextResource messagesEs();

    @Source("IndicatorsWebCoreMessages_en.properties")
    TextResource messagesEn();

    @Source("IndicatorsWebCoreMessages_ca.properties")
    TextResource messagesCa();

    // There is no Portuguese translation: English is used as fallback
    @Source("IndicatorsWebCoreMessages_en.properties")
    TextResource messagesPt();
}
