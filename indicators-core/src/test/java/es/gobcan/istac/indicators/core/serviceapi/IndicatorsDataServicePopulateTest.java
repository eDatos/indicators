package es.gobcan.istac.indicators.core.serviceapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Matchers;
import org.mockito.Mockito;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.core.common.exception.MetamacExceptionItem;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.transaction.TransactionConfiguration;
import org.springframework.transaction.annotation.Transactional;

import es.gobcan.istac.edatos.dataset.repository.service.DatasetRepositoriesServiceFacade;
import es.gobcan.istac.indicators.core.domain.GeographicalValue;
import es.gobcan.istac.indicators.core.domain.IndicatorVersion;
import es.gobcan.istac.indicators.core.domain.IndicatorVersionRepository;
import es.gobcan.istac.indicators.core.error.ServiceExceptionParameters;
import es.gobcan.istac.indicators.core.error.ServiceExceptionType;
import es.gobcan.istac.indicators.core.service.SrmRestInternalService;
import es.gobcan.istac.indicators.core.serviceapi.utils.SrmResourcesMocks;
import es.ibestat.jaxi.stream.messages.DatasetAvro;
import es.ibestat.jaxi.stream.messages.ExternalItemAvro;

/**
 * Spring based transactional test with DbUnit support.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration(locations = {"classpath:spring/include/indicators-data-service-populate-mockito.xml", "classpath:spring/include/indicators-srm-service-mockito.xml",
        "classpath:spring/include/indicators-notices-service-mockito.xml", "classpath:spring/applicationContext-test.xml"})
@TransactionConfiguration(defaultRollback = true, transactionManager = "txManager")
@Transactional
public class IndicatorsDataServicePopulateTest extends IndicatorsDataBaseTest {

    private static final String                                                   INDICATOR30_UUID                      = "Indicator-30";
    private static final String                                                   INDICATOR30_VERSION                   = IndicatorsDataBaseTest.INIT_VERSION;

    private static final String                                                   INDICATOR31_UUID                      = "Indicator-31";
    private static final String                                                   INDICATOR31_VERSION                   = IndicatorsDataBaseTest.INIT_VERSION;
    private static final String                                                   INDICATOR31_RESOURCE_ID               = "test-resource-31";

    private static final String                                                   JSONSTAT_INVALID_TIME_URL             = "http://test.example.com/jsonstat-time-values-invalid.json";
    private static final String                                                   JSONSTAT_INVALID_TIME_FILE            = "json-stat/jsonstat-time-values-invalid.json";

    /* Has geographic and time variables */
    private static final String                                                   INDICATOR1_UUID                       = "Indicator-1";

    private static final String                                                   INDICATOR1_VERSION                    = IndicatorsDataBaseTest.INIT_VERSION;

    /* Error indicator has no data sources */
    private static final String                                                   INDICATOR23_UUID                      = "Indicator-23";

    /* DRAFT VERSION (major) */
    private static final String                                                   INDICATOR27_UUID                      = "Indicator-27";


    List<GeographicalValue>                                                       geographicalValues                    = new ArrayList<GeographicalValue>();

    @Autowired
    protected IndicatorsDataService                                               indicatorsDataService;

    @Autowired
    private DatasetRepositoriesServiceFacade                                      datasetRepositoriesServiceFacade;

    @Autowired
    private IndicatorsService                                                     indicatorsService;

    @Autowired
    private IndicatorsSystemsService                                              indicatorsSystemsService;

    @Autowired
    private IndicatorVersionRepository                                            indicatorVersionRepository;

    @Autowired
    private SrmRestInternalService                                                srmRestInternalService;

    @Autowired
    protected es.gobcan.istac.indicators.core.conf.IndicatorsConfigurationService configurationService;

    @Autowired
    private IndicatorsDataProviderService                                         indicatorsDataProviderService;

    @Before
    public void initMock() throws MetamacException {
        geographicalValues = indicatorsSystemsService.findAllGeographicalValues(getServiceContextAdministrador());
        Map<String, String> geographicalVariableElementsByCode = SrmResourcesMocks.buildVariableElementsIdByCodeOfCodelist(geographicalValues);
        when(srmRestInternalService.retrieveVariableElementsIdByCodesOfCodelists(Matchers.any(String.class))).thenReturn(geographicalVariableElementsByCode);

        when(srmRestInternalService.retrieveCodelistLastVersion(configurationService.retrieveDefaultGeographicalCodeListUrn()))
                .thenReturn(SrmResourcesMocks.buildCodelist("defaultJsonstat", "defaultCodelistJsonstat", "es", "urn:defaultCodelistJsonstat"));

    }

    @Test
    public void testPopulateIndicatorDataDraftNoDatasources() throws Exception {
        indicatorsDataService.populateIndicatorData(getServiceContextAdministrador(), INDICATOR27_UUID);
    }

    @Test
    public void testPopulateIndicatorDataNoDatasources() throws Exception {
        List<MetamacExceptionItem> errors = indicatorsDataService.populateIndicatorData(getServiceContextAdministrador(), INDICATOR23_UUID);
        assertEquals(0, errors.size());
    }

    @Test
    public void testPopulateIndicatorDataUuuidNull() throws Exception {
        try {
            indicatorsDataService.populateIndicatorData(getServiceContextAdministrador(), null);
            fail("indicatorUuid should be required");
        } catch (MetamacException e) {
            assertEquals(1, e.getExceptionItems().size());
            assertEquals(ServiceExceptionType.PARAMETER_REQUIRED.getCode(), e.getExceptionItems().get(0).getCode());
            assertEquals(1, e.getExceptionItems().get(0).getMessageParameters().length);
            assertEquals(ServiceExceptionParameters.INDICATOR_UUID, e.getExceptionItems().get(0).getMessageParameters()[0]);
        }
    }

    @Test
    public void testDeleteIndicatorDataNotExists() throws Exception {
        IndicatorVersion version = indicatorVersionRepository.retrieveIndicatorVersion(INDICATOR1_UUID, INDICATOR1_VERSION);
        // delete
        assertNull(version.getDataRepositoryId());
        assertNull(version.getDataRepositoryTableName());
        try {
            indicatorsDataService.deleteIndicatorVersionData(getServiceContextAdministrador(), INDICATOR1_UUID, INDICATOR1_VERSION);
            fail("Should throw an exception for empty data");
        } catch (MetamacException e) {
            assertNotNull(e.getExceptionItems());
            assertEquals(1, e.getExceptionItems().size());
            assertEquals(ServiceExceptionType.INDICATOR_NOT_POPULATED.getCode(), e.getExceptionItems().get(0).getCode());
            assertEquals(INDICATOR1_UUID, e.getExceptionItems().get(0).getMessageParameters()[0]);
            assertEquals(INDICATOR1_VERSION, e.getExceptionItems().get(0).getMessageParameters()[1]);
        }
    }

    /* Tests for the population failure counter (EDATOS-5739 redesign) */

    @Test
    public void testRegisterIndicatorPopulationFailureIncrementsCounter() throws Exception {
        Long indicatorVersionId = indicatorVersionRepository.retrieveIndicatorVersion(INDICATOR23_UUID, INDICATOR1_VERSION).getId();

        IndicatorVersion first = indicatorsDataService.registerIndicatorPopulationFailure(getServiceContextAdministrador(), indicatorVersionId);
        assertEquals(Integer.valueOf(1), first.getConsecutivePopulationFailures());
        assertNotNull(first.getFirstPopulationFailureDate());
        assertNotNull(first.getLastPopulationFailureDate());
        assertEquals(first.getFirstPopulationFailureDate(), first.getLastPopulationFailureDate());

        IndicatorVersion second = indicatorsDataService.registerIndicatorPopulationFailure(getServiceContextAdministrador(), indicatorVersionId);
        assertEquals(Integer.valueOf(2), second.getConsecutivePopulationFailures());
        // firstPopulationFailureDate marks the start of the streak: must not move on later failures
        assertEquals(first.getFirstPopulationFailureDate(), second.getFirstPopulationFailureDate());
        assertTrue(!second.getLastPopulationFailureDate().isBefore(first.getLastPopulationFailureDate()));
    }

    @Test
    public void testRegisterIndicatorPopulationFailureThenSuccessResetsCounter() throws Exception {
        Long indicatorVersionId = indicatorVersionRepository.retrieveIndicatorVersion(INDICATOR23_UUID, INDICATOR1_VERSION).getId();
        indicatorsDataService.registerIndicatorPopulationFailure(getServiceContextAdministrador(), indicatorVersionId);

        // INDICATOR23 has no data sources, so populate succeeds trivially (see testPopulateIndicatorDataNoDatasources)
        indicatorsDataService.populateIndicatorData(getServiceContextAdministrador(), INDICATOR23_UUID);

        IndicatorVersion afterSuccess = indicatorVersionRepository.retrieveIndicatorVersion(INDICATOR23_UUID, INDICATOR1_VERSION);
        assertEquals(Integer.valueOf(0), afterSuccess.getConsecutivePopulationFailures());
        assertNull(afterSuccess.getFirstPopulationFailureDate());
        assertNull(afterSuccess.getLastPopulationFailureDate());
    }

    @Test
    public void testClearNeedsUpdateForArchivedVersion() throws Exception {
        IndicatorVersion version = indicatorVersionRepository.retrieveIndicatorVersion(INDICATOR23_UUID, INDICATOR1_VERSION);
        version.setNeedsUpdate(Boolean.TRUE);
        indicatorVersionRepository.save(version);
        Long indicatorVersionId = version.getId();
        indicatorsDataService.registerIndicatorPopulationFailure(getServiceContextAdministrador(), indicatorVersionId);

        indicatorsDataService.clearNeedsUpdateForArchivedVersion(getServiceContextAdministrador(), indicatorVersionId);

        IndicatorVersion cleared = indicatorVersionRepository.retrieveIndicatorVersion(INDICATOR23_UUID, INDICATOR1_VERSION);
        assertEquals(Boolean.FALSE, cleared.getNeedsUpdate());
        assertEquals(Integer.valueOf(0), cleared.getConsecutivePopulationFailures());
        assertNull(cleared.getFirstPopulationFailureDate());
        assertNull(cleared.getLastPopulationFailureDate());
    }

    @Test
    public void testFindIndicatorsVersionNeedsUpdate() throws Exception {
        IndicatorVersion version = indicatorVersionRepository.retrieveIndicatorVersion(INDICATOR23_UUID, INDICATOR1_VERSION);
        version.setNeedsUpdate(Boolean.TRUE);
        indicatorVersionRepository.save(version);

        List<IndicatorVersion> pending = indicatorsDataService.findIndicatorsVersionNeedsUpdate(getServiceContextAdministrador());

        assertTrue(getIndicatorsVersionsUUIDs(pending).contains(version.getUuid()));
    }

    /* Tests for system version change */

    @Override
    protected String getDataSetFile() {
        return "dbunit/IndicatorsDataServiceTest_Populate.xml";
    }

    @Override
    protected String getDataSetDSRepoFile() {
        return "dbunit/IndicatorsDataServiceTest_DataSetRepository.xml";
    }

    @Test
    public void testPopulateIndicatorData_WhenPopulateFails_ThenNeedsUpdateIsTrue() throws Exception {
        // Precondition: needsUpdate is false
        IndicatorVersion versionBefore = indicatorVersionRepository.retrieveIndicatorVersion(INDICATOR30_UUID, INDICATOR30_VERSION);
        assertEquals(Boolean.FALSE, versionBefore.getNeedsUpdate());

        // Mock: provider returns a JSON-stat with an invalid time code (TT), which triggers DATA_COMPATIBILITY_TIME_VALUES_INVALID
        String invalidJson = readFile(JSONSTAT_INVALID_TIME_FILE);
        when(indicatorsDataProviderService.retrieveJsonStat(Matchers.any(ServiceContext.class), Matchers.eq(JSONSTAT_INVALID_TIME_URL))).thenReturn(invalidJson);

        // Execute populate — it must fail internally but not throw (errors are collected and returned)
        List<MetamacExceptionItem> errors = indicatorsDataService.populateIndicatorData(getServiceContextAdministrador(), INDICATOR30_UUID);

        // Verify populate reported errors
        assertNotNull(errors);
        assertTrue(errors.size() > 0);

        // Verify needsUpdate is now true
        IndicatorVersion versionAfter = indicatorVersionRepository.retrieveIndicatorVersion(INDICATOR30_UUID, INDICATOR30_VERSION);
        assertEquals(Boolean.TRUE, versionAfter.getNeedsUpdate());
    }

    @Test
    public void testUpdateIndicatorsDataFromExternalDataSource_MarksPendingIndicatorsNeedsUpdate() throws Exception {
        // Precondition: needsUpdate is false
        IndicatorVersion versionBefore = indicatorVersionRepository.retrieveIndicatorVersion(INDICATOR31_UUID, INDICATOR31_VERSION);
        assertEquals(Boolean.FALSE, versionBefore.getNeedsUpdate());

        // Build a DatasetAvro message referencing INDICATOR31_RESOURCE_ID
        ExternalItemAvro statisticalOperation = Mockito.mock(ExternalItemAvro.class);
        when(statisticalOperation.getCode()).thenReturn("C00010A");

        DatasetAvro datasetAvro = Mockito.mock(DatasetAvro.class);
        when(datasetAvro.getStatisticalOperation()).thenReturn(statisticalOperation);
        when(datasetAvro.getCode()).thenReturn(INDICATOR31_RESOURCE_ID);

        // Execute update from external source: this only marks needsUpdate=true, the actual populate is now
        // done later by IndicatorsUpdateJob, one facade call per indicator, so there is nothing to fail here
        List<IndicatorVersion> failed = indicatorsDataService.updateIndicatorsDataFromExternalDataSource(getServiceContextAdministrador(), datasetAvro);

        // Verify no synchronous populate is attempted anymore
        assertNotNull(failed);
        assertTrue(failed.isEmpty());

        // Verify needsUpdate is now true
        IndicatorVersion versionAfter = indicatorVersionRepository.retrieveIndicatorVersion(INDICATOR31_UUID, INDICATOR31_VERSION);
        assertEquals(Boolean.TRUE, versionAfter.getNeedsUpdate());
    }

    /* Utils for indicators base data */
    @Override
    protected IndicatorsService getIndicatorsService() {
        return indicatorsService;
    }

    @Override
    protected DatasetRepositoriesServiceFacade getDatasetRepositoriesServiceFacade() {
        return datasetRepositoriesServiceFacade;
    }
}
