
package edu.library.util;

import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.function.Function;

/**
 * Runs work in one transaction:
 * commit when it returns no errors,
 * roll back otherwise or on an exception.
 */
public final class Tx {

    private Tx() { }

    public static List<String> run(
            Function<EntityManager, List<String>> work) {

        EntityManager em = JPAUtil.createEntityManager();

        try {
            em.getTransaction().begin();

            List<String> errors = work.apply(em);

            if (errors == null) {
                throw new IllegalStateException(
                        "Transaction returned null errors."
                );
            }

            if (errors.isEmpty()) {
                em.getTransaction().commit();
            } else {
                em.getTransaction().rollback();
            }

            return errors;

        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;

        } finally {
            em.close();
        }
    }
}
