package optima.dao;

/** Unchecked wrapper for SQL failures so that controllers and views are not coupled to JDBC. */
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message, Throwable cause) {
        super(message + (cause == null || cause.getMessage() == null ? "" : ": " + cause.getMessage()), cause);
    }

    public DataAccessException(String message) {
        super(message);
    }
}
