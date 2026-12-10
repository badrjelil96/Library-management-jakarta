package edu.library.service;

import edu.library.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Shared by the overlap tests: reads MySQL's lock-wait tables to prove that a worker transaction
 * really waited for a writer's row lock. No sleep or timing is used.
 */
final class LockWaits {

    /** Upper bound for waiting on MySQL to report the lock wait (only reached when the test fails). */
    static final long DEADLINE_MS = 20_000;

    private LockWaits() { }

    /**
     * Polls MySQL until it reports a lock wait whose requesting thread is the worker's transaction
     * and whose blocking thread is the writer, and returns the table of the requested lock.
     * Fails if the worker finishes first (it never waited) or after the deadline.
     */
    static String await(EntityManager monitor, long writerThread, AtomicLong workerThread,
                        Future<?> worker) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(DEADLINE_MS);
        List<?> seen = List.of();
        while (true) {
            long workerId = workerThread.get();
            if (workerId >= 0) {
                assertNotEquals(writerThread, workerId, "worker and writer use the same MySQL thread");
                seen = monitor.createNativeQuery(
                        "SELECT w.REQUESTING_THREAD_ID, w.BLOCKING_THREAD_ID, l.OBJECT_NAME "
                                + "FROM performance_schema.data_lock_waits w "
                                + "JOIN performance_schema.data_locks l ON l.ENGINE_LOCK_ID = w.REQUESTING_ENGINE_LOCK_ID "
                                + "WHERE w.BLOCKING_THREAD_ID = :writer")
                        .setParameter("writer", writerThread).getResultList();
                for (Object row : seen) {
                    Object[] r = (Object[]) row;
                    if (((Number) r[0]).longValue() == workerId) return String.valueOf(r[2]);
                }
            }
            if (worker.isDone()) {
                fail("the worker finished without being blocked by the writer: " + worker.get());
            }
            if (System.nanoTime() > deadline) {
                fail("MySQL reported no wait of worker thread " + workerId + " on writer thread "
                        + writerThread + " within " + DEADLINE_MS + " ms; waits seen: " + describe(seen));
            }
            Thread.onSpinWait();
        }
    }

    private static String describe(List<?> rows) {
        StringBuilder sb = new StringBuilder("[");
        for (Object row : rows) sb.append(java.util.Arrays.toString((Object[]) row)).append(' ');
        return sb.append(']').toString();
    }

    /** performance_schema thread id of the connection used by this EntityManager's transaction. */
    static long currentThreadId(EntityManager em) {
        return ((Number) em.createNativeQuery("SELECT PS_CURRENT_THREAD_ID()").getSingleResult()).longValue();
    }

    /** MySQL error codes meaning "no access to the lock tables" or "instrumentation not available". */
    private static final Set<Integer> INSTRUMENTATION_UNAVAILABLE = Set.of(
            1142,   // ER_TABLEACCESS_DENIED_ERROR: SELECT denied on a performance_schema table
            1227,   // ER_SPECIFIC_ACCESS_DENIED_ERROR
            1044,   // ER_DBACCESS_DENIED_ERROR: no access to performance_schema
            1146,   // ER_NO_SUCH_TABLE: data_lock_waits / data_locks missing (MySQL before 8.0)
            1305);  // ER_SP_DOES_NOT_EXIST: PS_CURRENT_THREAD_ID() missing (MySQL before 8.0.16)

    /**
     * Null when the lock tables can be used; otherwise why not. Only missing privileges, missing
     * tables/functions or performance_schema switched off give a reason (the tests are then
     * skipped). Any other error (connection, SQL, configuration) is thrown and fails the test.
     */
    static String instrumentationProblem() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            Number enabled = (Number) em.createNativeQuery("SELECT @@performance_schema").getSingleResult();
            if (enabled.intValue() != 1) return "performance_schema is OFF on the MySQL server.";
            currentThreadId(em);
            em.createNativeQuery("SELECT COUNT(*) FROM performance_schema.data_lock_waits").getSingleResult();
            em.createNativeQuery("SELECT COUNT(*) FROM performance_schema.data_locks WHERE 1 = 0").getSingleResult();
            return null;
        } catch (PersistenceException e) {
            for (Throwable t = e; t != null; t = t.getCause()) {
                if (t instanceof SQLException sql && INSTRUMENTATION_UNAVAILABLE.contains(sql.getErrorCode())) {
                    return "grant the DB user SELECT on performance_schema.data_lock_waits and "
                            + "performance_schema.data_locks (MySQL 8.0.16+). MySQL said: " + sql.getMessage();
                }
            }
            throw e;
        }
    }
}
