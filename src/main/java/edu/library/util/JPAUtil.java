package edu.library.util;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

/**
 * Shared helper for database access with JPA.
 * Creates one EntityManagerFactory for the whole application
 * and hands out EntityManagers to the DAO classes.
 */
public final class JPAUtil {

    // "libraryPU" is the persistence unit name in META-INF/persistence.xml
    private static final EntityManagerFactory EMF =
            Persistence.createEntityManagerFactory("libraryPU");

    private JPAUtil() {
        // utility class, no instances
    }

    /**
     * Returns a new EntityManager. The caller must close it when finished.
     */
    public static EntityManager createEntityManager() {
        return EMF.createEntityManager();
    }

    /**
     * Same as createEntityManager(), kept as an alias for convenience.
     */
    public static EntityManager getEntityManager() {
        return createEntityManager();
    }

    /**
     * Closes the factory. Call this when the application shuts down.
     */
    public static void close() {
        if (EMF.isOpen()) {
            EMF.close();
        }
    }
}
