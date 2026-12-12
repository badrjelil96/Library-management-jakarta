
package edu.library.util;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.Map;

/**
 * One EntityManagerFactory for the whole application. The database user and password are never
 * in the code: they come from the environment variables DB_USER and DB_PASSWORD (see README),
 * or from the VM options -DDB_USER=... -DDB_PASSWORD=... (handy in IntelliJ), which win if both are set.
 */
public final class JPAUtil {

    private static final EntityManagerFactory EMF = create();

    private JPAUtil() {
    }

    private static String setting(String name) {
        String v = System.getProperty(name);
        return v == null || v.isBlank() ? System.getenv(name) : v;
    }

    private static EntityManagerFactory create() {

        String user = setting("DB_USER");
        String pass = setting("DB_PASSWORD");

        if (user == null || user.isBlank()
                || pass == null || pass.isBlank()) {
            throw new IllegalStateException(
                    "Set DB_USER and DB_PASSWORD as environment variables (or VM options -DDB_USER, -DDB_PASSWORD)"
            );
        }

        return Persistence.createEntityManagerFactory(
                "libraryPU",
                Map.of(
                        "jakarta.persistence.jdbc.user", user,
                        "jakarta.persistence.jdbc.password", pass
                )
        );
    }

    public static EntityManager createEntityManager() {
        return EMF.createEntityManager();
    }

    public static void close() {
        if (EMF.isOpen()) {
            EMF.close();
        }
    }
}
