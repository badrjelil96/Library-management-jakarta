package edu.library.util;

import jakarta.persistence.*;
import java.util.Map;

public class JpaUtil {
    private static final EntityManagerFactory EMF = create();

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

    public static EntityManager em() { return EMF.createEntityManager(); }
}