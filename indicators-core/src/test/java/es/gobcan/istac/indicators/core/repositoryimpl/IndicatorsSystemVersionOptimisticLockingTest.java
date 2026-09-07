package es.gobcan.istac.indicators.core.repositoryimpl;

import static org.junit.Assert.fail;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.transaction.TransactionConfiguration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import es.gobcan.istac.indicators.core.domain.IndicatorsSystemVersion;
import es.gobcan.istac.indicators.core.domain.IndicatorsSystemVersionRepository;
import es.gobcan.istac.indicators.core.serviceapi.IndicatorsBaseTest;
import es.gobcan.istac.indicators.core.util.LastUpdateUtils;

/**
 * Empirical check for IndicatorsDataServiceImpl.propagateLastUpdateToSystem: confirms which
 * exception type actually reaches its retry loop when two independent, REQUIRES_NEW transactions
 * race to update the same IndicatorsSystemVersion row, using the exact same txManager bean and
 * repository call sequence as the production code.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration(locations = {"classpath:spring/applicationContext-test.xml"})
@TransactionConfiguration(defaultRollback = true, transactionManager = "txManager")
@Transactional
public class IndicatorsSystemVersionOptimisticLockingTest extends IndicatorsBaseTest {

    private static final Long                 INDICATORS_SYSTEM_VERSION_ID = 11L;

    @Autowired
    @Qualifier("txManager")
    PlatformTransactionManager        transactionManager;

    @Autowired
    IndicatorsSystemVersionRepository indicatorsSystemVersionRepository;

    @Test
    public void testConcurrentUpdateOfSameSystemVersionThrowsOptimisticLockingFailureException() throws Exception {
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        // Read the row in its own committed transaction; this reference becomes stale the moment someone else updates it.
        final IndicatorsSystemVersion staleCopy = transactionTemplate.execute(new TransactionCallback<IndicatorsSystemVersion>() {

            @Override
            public IndicatorsSystemVersion doInTransaction(TransactionStatus status) {
                return indicatorsSystemVersionRepository.retrieveById(INDICATORS_SYSTEM_VERSION_ID);
            }
        });

        // Simulate the concurrent editor: fresh read, update, save, commit. Bumps the row's @Version.
        transactionTemplate.execute(new TransactionCallback<Void>() {

            @Override
            public Void doInTransaction(TransactionStatus status) {
                IndicatorsSystemVersion fresh = indicatorsSystemVersionRepository.retrieveById(INDICATORS_SYSTEM_VERSION_ID);
                LastUpdateUtils.markLastUpdate(getServiceContextAdministrador(), fresh);
                indicatorsSystemVersionRepository.save(fresh);
                return null;
            }
        });

        // The stale copy no longer matches the row's current @Version: saving it must fail at merge/commit.
        try {
            transactionTemplate.execute(new TransactionCallback<Void>() {

                @Override
                public Void doInTransaction(TransactionStatus status) {
                    LastUpdateUtils.markLastUpdate(getServiceContextAdministrador(), staleCopy);
                    indicatorsSystemVersionRepository.save(staleCopy);
                    return null;
                }
            });
            fail("Expected an optimistic locking conflict when saving a stale IndicatorsSystemVersion");
        } catch (OptimisticLockingFailureException e) {
            // Confirms the exact exception type propagateLastUpdateToSystem's catch clause must handle for the retry to work.
        }
    }

    @Override
    protected String getDataSetFile() {
        return "dbunit/IndicatorsServiceFacadeIndicatorsTest.xml";
    }
}
