package es.gobcan.istac.indicators.core.service.stream;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.apache.avro.specific.SpecificRecordBase;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.kafka.clients.consumer.CommitFailedException;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.srm.core.stream.message.AccessTypeEnumAvro;
import org.siemac.metamac.srm.core.stream.message.CodelistAvro;
import org.siemac.metamac.srm.core.stream.message.VariableElementAvro;
import org.siemac.metamac.sso.client.MetamacPrincipal;
import org.siemac.metamac.sso.client.MetamacPrincipalAccess;
import org.siemac.metamac.sso.client.SsoClientConstants;
import org.siemac.metamac.statistical.resources.core.stream.messages.DatasetVersionAvro;
import org.siemac.metamac.statistical.resources.core.stream.messages.QueryVersionAvro;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import es.gobcan.istac.indicators.core.constants.IndicatorsConstants;
import es.gobcan.istac.indicators.core.enume.domain.RoleEnum;
import es.gobcan.istac.indicators.core.notices.ServiceNoticeMessage;
import es.gobcan.istac.indicators.core.service.NoticesRestInternalService;
import es.gobcan.istac.indicators.core.serviceapi.IndicatorsServiceFacade;
import es.ibestat.jaxi.stream.messages.DatasetAvro;
import net.sf.ehcache.Cache;
import net.sf.ehcache.Element;

@Component
@Scope("prototype")
public class KafkaConsumerThread<T extends SpecificRecordBase> implements Runnable {

    protected static Log               LOGGER                 = LogFactory.getLog(KafkaConsumerThread.class);

    private static final String        MAX_POOL_MSG           = "We have set a poll of 1 message at most. This error can not be given.";

    private KafkaConsumer<String, T>   consumer;
    private String                     topicName;
    private IndicatorsServiceFacade    indicatorsServiceFacade;
    private NoticesRestInternalService noticesRestInternalService;
    private Cache                      kafkaFailedMessagesCache;
    private boolean                    isJaxiConsumerDisabled = false;

    public void setConsumer(KafkaConsumer<String, T> consumer) {
        this.consumer = consumer;
    }

    public void setTopicName(String topicName) {
        this.topicName = topicName;
    }

    public void setIndicatorsServiceFacade(IndicatorsServiceFacade indicatorsServiceFacade) {
        this.indicatorsServiceFacade = indicatorsServiceFacade;
    }

    public void setNoticesRestInternalService(NoticesRestInternalService noticesRestInternalService) {
        this.noticesRestInternalService = noticesRestInternalService;
    }

    public void setKafkaFailedMessagesCache(Cache kafkaFailedMessagesCache) {
        this.kafkaFailedMessagesCache = kafkaFailedMessagesCache;
    }

    @Override
    public void run() {
        LOGGER.info("Reading KAFKA topic: " + topicName);

        try {

            Map<Integer, Long> pendigOffsetsToCommit = new HashMap<Integer, Long>(); // K:partition, V:offset

            while (alwaysWithDelay()) {
                // Milliseconds, spent waiting in poll if data is not available in the buffer
                ConsumerRecords<String, T> records = consumer.poll(100);

                if (records.count() > 1) {
                    LOGGER.error(MAX_POOL_MSG);
                    throw new RuntimeException(MAX_POOL_MSG);
                }

                if (records.isEmpty()) {
                    continue;
                }

                // Process resources
                ConsumerRecord<String, T> record = records.iterator().next();

                if (this.isJaxiConsumerDisabled) {
                    commitSync(record);
                    return;
                }

                if (pendigOffsetsToCommit.containsKey(record.partition()) && record.offset() == pendigOffsetsToCommit.get(record.partition())) {
                    LOGGER.debug("Indicators. The current message already processed successfully");
                    if (commitSync(record)) {
                        pendigOffsetsToCommit.remove(record.partition());
                        removeFromErrorCacheMessagesIfNeccesary(record);
                    }
                    continue;
                }

                StringBuilder logMessageBldr = new StringBuilder("Indicators. Received message from Kafka -> Topic Name: ");
                // @formatter:off
                logMessageBldr
                    .append(topicName)
                    .append(", Partition: ").append(record.partition())
                    .append(", Offset: ").append(record.offset())
                    .append(", TimestampType: ").append(record.timestampType())
                    .append(", Timestamp: ").append(record.timestamp())
                    .append(" [").append(new DateTime(record.timestamp(), DateTimeZone.forID("Atlantic/Canary"))).append("]");
                // @formatter:on
                String logMessage = logMessageBldr.toString();

                pendigOffsetsToCommit.put(record.partition(), record.offset());

                LOGGER.info(logMessage.toString());
                try {
                    ServiceContext serviceContext = createServiceContext(logMessage);

                    updateIndicatorsFromKafkaMessage(serviceContext, record.value(), record.key());
                    commitSync(record);
                } catch (Exception e) {
                    LOGGER.error("Indicators. Unable to process resource received from Kafka. The business of application has failed", e);

                    // Send a error notification, the error message will send only if not exist in error cache
                    sendErrorMessageIfNeccesary(record);

                    LOGGER.error("Indicators. Process the next resource and discard the current message, key of message: " + record.key());
                }
            }
        } catch (Exception e) {
            LOGGER.error("Indicators. An error has occurred in the Kafka client. Finishing the client.", e);
        } finally {
            LOGGER.info("Indicators. Closing the consumer...");
            consumer.close();
        }
    }

    public void updateIndicatorsFromKafkaMessage(ServiceContext ctx, SpecificRecordBase message, String recordKey) throws MetamacException {
        if (message instanceof DatasetVersionAvro) {
            DatasetVersionAvro datasetVersion = (DatasetVersionAvro) message;
            if (datasetVersion.getSiemacMetadataStatisticalResource() != null
                    && datasetVersion.getSiemacMetadataStatisticalResource().getLifecycleStatisticalResource() != null
                    && datasetVersion.getSiemacMetadataStatisticalResource().getLifecycleStatisticalResource().getVersionableStatisticalResource() != null
                    && datasetVersion.getSiemacMetadataStatisticalResource().getLifecycleStatisticalResource().getVersionableStatisticalResource().getReload()) {
                LOGGER.info("Indicators. Ignoring DatasetVersionAvro reload message (reload=true). Key: " + recordKey);
                return;
            }
            indicatorsServiceFacade.updateIndicatorsDataFromMetamac(ctx, message);
        } else if (message instanceof QueryVersionAvro) {
            QueryVersionAvro queryVersion = (QueryVersionAvro) message;
            if (queryVersion.getLifecycleStatisticalResource() != null
                    && queryVersion.getLifecycleStatisticalResource().getVersionableStatisticalResource() != null
                    && queryVersion.getLifecycleStatisticalResource().getVersionableStatisticalResource().getReload()) {
                LOGGER.info("Indicators. Ignoring QueryVersionAvro reload message (reload=true). Key: " + recordKey);
                return;
            }
            indicatorsServiceFacade.updateIndicatorsDataFromMetamac(ctx, message);
        } else if (message instanceof VariableElementAvro) {
            updateIndicatorsFromKafkaVariableElementMessage(ctx, message, recordKey);
        } else if (message instanceof CodelistAvro) {
            CodelistAvro codelist = (CodelistAvro) message;
            if (AccessTypeEnumAvro.RESTRICTED.equals(codelist.getAccessType())) {
                LOGGER.info("Indicators. Ignoring restricted codelist message. Key: " + recordKey);
                return;
            }
            indicatorsServiceFacade.processCodelistKafkaMessage(ctx, message);
        } else if (message instanceof DatasetAvro) {
            indicatorsServiceFacade.updateIndicatorsDataFromExternalDataSource(ctx, message);
        }
    }

    private void updateIndicatorsFromKafkaVariableElementMessage(ServiceContext ctx, SpecificRecordBase message, String recordKey) {
        try {
            indicatorsServiceFacade.updateGeopgraphicalValuesFromSrmVariableElements(ctx, message);
        } catch (MetamacException e) {
            LOGGER.error("An error has occurred in the Kafka client with variable element message", e);
            noticesRestInternalService.updateGeopgraphicalValuesFromSrmVariableElementsErrorNotification(ServiceNoticeMessage.INDICATOR_RECEIVED_FROM_KAFKA_ERROR, recordKey, e);
        }
    }

    private ServiceContext createServiceContext(String logMessage) {
        ServiceContext serviceContext = new ServiceContext("admin", logMessage, "indicators-core");
        MetamacPrincipal metamacPrincipal = new MetamacPrincipal();
        metamacPrincipal.setUserId("admin");
        metamacPrincipal.getAccesses().add(new MetamacPrincipalAccess(RoleEnum.ADMINISTRADOR.getName(), IndicatorsConstants.SECURITY_APPLICATION_ID, null));
        serviceContext.setProperty(SsoClientConstants.PRINCIPAL_ATTRIBUTE, metamacPrincipal);
        return serviceContext;
    }

    private boolean commitSync(ConsumerRecord<String, T> record) {
        try {
            consumer.commitSync(Collections.singletonMap(new TopicPartition(record.topic(), record.partition()), new OffsetAndMetadata(record.offset() + 1)));
            LOGGER.debug("Indicators. Commited message: " + record.partition() + " : " + record.offset());
        } catch (CommitFailedException e) {
            LOGGER.debug("Indicators. The message processing takes longer than the session timeout. The coordinator kicks the consumer out of the group (rebalanced)");
            return false;
        }
        return true;
    }

    private void sendErrorMessageIfNeccesary(ConsumerRecord<String, T> record) {
        if (!kafkaFailedMessagesCache.isKeyInCache(record.key())) {
            Element element = new Element(record.key(), record.value());
            element.setEternal(true);
            kafkaFailedMessagesCache.put(element);
            noticesRestInternalService.createConsumerFromKafkaErrorBackgroundNotification(record.key());
        }
    }

    private void removeFromErrorCacheMessagesIfNeccesary(ConsumerRecord<String, T> record) {
        if (kafkaFailedMessagesCache.isKeyInCache(record.key())) {
            kafkaFailedMessagesCache.remove(record.key());
        }
    }

    public void setIsJaxiConsumerDisabled(boolean isDisabled) {
        this.isJaxiConsumerDisabled = isDisabled;
    }

    private boolean alwaysWithDelay() {
        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            LOGGER.error(e);
            // Restore the interrupt flag so callers (e.g. ThreadPoolTaskExecutor on undeploy)
            // can detect the interruption and release the thread cleanly.
            Thread.currentThread().interrupt();
            return false;
        }
        return true;
    }

}
