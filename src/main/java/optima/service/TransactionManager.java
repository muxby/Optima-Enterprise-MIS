package optima.service;

import java.sql.Connection;
import java.sql.SQLException;

import optima.dao.DataAccessException;
import optima.dao.DatabaseConnection;

/**
 * GRASP Pure Fabrication: makes several DAO calls atomic. Re-entrant - a nested begin()/commit()
 * pair joins the outer transaction, so one controller can reuse another inside its own transaction.
 */
public class TransactionManager {
    private static int depth;
    private final DatabaseConnection connection = DatabaseConnection.getInstance();

    public void begin() {
        try {
            if (depth == 0) {
                connection.getConnection().setAutoCommit(false);
            }
            depth++;
        } catch (SQLException e) {
            throw new DataAccessException("Could not start a transaction", e);
        }
    }

    public void commit() {
        if (depth == 0) {
            return; // already rolled back
        }
        try {
            if (--depth == 0) {
                Connection c = connection.getConnection();
                c.commit();
                c.setAutoCommit(true);
            }
        } catch (SQLException e) {
            depth = 0;
            throw new DataAccessException("Could not commit the transaction", e);
        }
    }

    public void rollback() {
        if (depth == 0) {
            return;
        }
        depth = 0;
        try {
            Connection c = connection.getConnection();
            c.rollback();
            c.setAutoCommit(true);
        } catch (SQLException e) {
            throw new DataAccessException("Could not roll back the transaction", e);
        }
    }

    public boolean isActive() {
        return depth > 0;
    }
}
