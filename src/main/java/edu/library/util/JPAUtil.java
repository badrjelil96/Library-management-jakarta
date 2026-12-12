
package edu.library.util;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.Map;

public final class JPAUtil {

    private static final EntityManagerFactory EMF = create();

    private JPAUtil() {
    }

    private static EntityManagerFactory create() {

        String user = System.getProperty("DB_USER");
        String pass = System.getProperty("DB_PASSWORD");

        if (user == null || user.isBlank()
                || pass == null || pass.isBlank()) {
            throw new IllegalStateException(
                    "Set DB_USER and DB_PASSWORD in VM options"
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
