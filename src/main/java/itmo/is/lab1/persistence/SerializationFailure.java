package itmo.is.lab1.persistence;

import jakarta.transaction.SystemException;
import jakarta.transaction.TransactionalException;

import javax.transaction.xa.XAException;
import java.sql.SQLException;

public final class SerializationFailure {

    private static final String SQL_STATE = "40001";
    private static final String GLASSFISH_LOCAL_TRANSACTION_PREFIX =
            "jakarta.resource.spi.LocalTransactionException: ERROR: ";

    private SerializationFailure() {}

    public static boolean matches(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException) {
                for (SQLException sql = sqlException; sql != null; sql = sql.getNextException()) {
                    if (SQL_STATE.equals(sql.getSQLState())) {
                        return true;
                    }
                }
            }
            if (isGlassFishCommitSerializationFailure(cause)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isGlassFishCommitSerializationFailure(Throwable exception) {
        if (!(exception instanceof TransactionalException)
                || !(exception.getCause() instanceof SystemException systemException)
                || !(systemException.getCause() instanceof XAException xaException)
                || xaException.getCause() != null) {
            return false;
        }

        String message = xaException.getMessage();
        if (message == null || !message.startsWith(GLASSFISH_LOCAL_TRANSACTION_PREFIX)) {
            return false;
        }
        String detail = message.substring(GLASSFISH_LOCAL_TRANSACTION_PREFIX.length());
        int lineEnd = detail.indexOf('\n');
        if (lineEnd >= 0) {
            detail = detail.substring(0, lineEnd);
        }
        return switch (detail.stripTrailing()) {
            case "could not serialize access due to read/write dependencies among transactions",
                 "could not serialize access due to concurrent update",
                 "could not serialize access due to concurrent delete" -> true;
            default -> false;
        };
    }
}
