package edu.library.util;

import jakarta.persistence.*;

public class JpaUtil {
    private static final EntityManagerFactory EMF =
            Persistence.createEntityManagerFactory("libraryPU");

    public static EntityManager em() {
        return EMF.createEntityManager();
    }
}