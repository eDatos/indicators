package es.gobcan.istac.indicators.core.service.stream;

import static org.mockito.Matchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.Before;
import org.junit.Test;
import org.siemac.metamac.srm.core.stream.message.AccessTypeEnumAvro;
import org.siemac.metamac.srm.core.stream.message.CodelistAvro;

import es.gobcan.istac.indicators.core.serviceapi.IndicatorsServiceFacade;

/**
 * Restricted codelists (e.g. CL_NN) must never reach IndicatorsServiceFacade.processCodelistKafkaMessage,
 * to avoid triggering a geographical reload from a private classification.
 */
public class KafkaConsumerThreadTest {

    private KafkaConsumerThread<CodelistAvro> kafkaConsumerThread;
    private IndicatorsServiceFacade           indicatorsServiceFacade;

    @Before
    public void setUp() {
        kafkaConsumerThread = new KafkaConsumerThread<CodelistAvro>();
        indicatorsServiceFacade = mock(IndicatorsServiceFacade.class);
        kafkaConsumerThread.setIndicatorsServiceFacade(indicatorsServiceFacade);
    }

    @Test
    public void testUpdateIndicatorsFromKafkaMessage_restrictedCodelist_isDiscarded() throws Exception {
        CodelistAvro codelist = new CodelistAvro();
        codelist.setAccessType(AccessTypeEnumAvro.RESTRICTED);

        kafkaConsumerThread.updateIndicatorsFromKafkaMessage(null, codelist, "key");

        verify(indicatorsServiceFacade, never()).processCodelistKafkaMessage(any(), any());
    }

    @Test
    public void testUpdateIndicatorsFromKafkaMessage_publicCodelist_isProcessed() throws Exception {
        CodelistAvro codelist = new CodelistAvro();
        codelist.setAccessType(AccessTypeEnumAvro.PUBLIC);

        kafkaConsumerThread.updateIndicatorsFromKafkaMessage(null, codelist, "key");

        verify(indicatorsServiceFacade).processCodelistKafkaMessage(null, codelist);
    }
}
