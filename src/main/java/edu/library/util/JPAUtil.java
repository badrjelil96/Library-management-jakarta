package edu.library.util;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

/** Shared JPA utility (Member 4 may replace this with the team version). */
public final class JPAUtil {

    private static final EntityManagerFactory EMF =
            Persistence.createEntityManagerFactory("libraryPU");

    private JPAUtil() { }

    public static EntityManager createEntityManager() {
        return EMF.createEntityManager();
    }
}
