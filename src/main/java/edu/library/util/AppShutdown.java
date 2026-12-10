package edu.library.util;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Collections;

/**
 * Stops what the application started when Tomcat stops or redeploys it: the JPA factory (and its
 * connection pool), the MySQL driver registration and the driver's cleanup thread. Without this,
 * every redeploy left them running ("failed to stop thread" warnings, memory leak).
 */
@WebListener
public class AppShutdown implements ServletContextListener {

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        try {
            JPAUtil.close();
        } catch (RuntimeException | LinkageError e) {
            event.getServletContext().log("Closing JPA failed", e);   // e.g. DB_USER was never set
        }
        ClassLoader app = Thread.currentThread().getContextClassLoader();
        for (Driver d : Collections.list(DriverManager.getDrivers())) {
            if (d.getClass().getClassLoader() == app) {
                try {
                    DriverManager.deregisterDriver(d);
                } catch (SQLException e) {
                    event.getServletContext().log("Could not deregister " + d, e);
                }
            }
        }
        com.mysql.cj.jdbc.AbandonedConnectionCleanupThread.checkedShutdown();
    }
}
