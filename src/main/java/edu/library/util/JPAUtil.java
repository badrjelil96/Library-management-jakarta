package edu.library.util;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.Map;

/**
 * Shared helper for database access with JPA: one EntityManagerFactory for the
 * whole application. The database user and password come from the environment
 * variables DB_USER and DB_PASSWORD, so no password is stored in the code.
 *
 * This class replaces the two older helpers JPAUtil and JpaUtil: on Windows
 * both names are the same file, so only one of them could exist.
 */
public final class JPAUtil {

    // "libraryPU" is the persistence unit name in META-INF/persistence.xml
    private static final EntityManagerFactory EMF = create();

    private JPAUtil() {
        // utility class, no instances
    }

    private static EntityManagerFactory create() {
        String user = System.getenv("DB_USER");
        String pass = System.getenv("DB_PASSWORD");
        if (user == null || pass == null) {
            throw new IllegalStateException("Set DB_USER and DB_PASSWORD in the run configuration");
        }
        return Persistence.createEntityManagerFactory("libraryPU", Map.of(
                "jakarta.persistence.jdbc.user", user,
                "jakarta.persistence.jdbc.password", pass));
    }

    /** Returns a new EntityManager. The caller must close it when finished. */
    public static EntityManager createEntityManager() {
        return EMF.createEntityManager();
    }

    /** Same as {@link #createEntityManager()}, short name used by the login module. */
    public static EntityManager em() {
        return createEntityManager();
    }

    /** Same as {@link #createEntityManager()}, kept as an alias for convenience. */
    public static EntityManager getEntityManager() {
        return createEntityManager();
    }

    /** Closes the factory. Call this when the application shuts down. */
    public static void close() {
        if (EMF.isOpen()) {
            EMF.close();
        }
    }
}
