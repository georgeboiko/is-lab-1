package itmo.is.lab1.api.error;

import itmo.is.lab1.dto.response.ApiError;
import itmo.is.lab1.persistence.SerializationFailure;
import itmo.is.lab1.service.storage.ImportFileStorageException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import lombok.extern.java.Log;

import java.util.logging.Level;

@Log
@Provider
@ApplicationScoped
public class ServerExceptionMapper implements ExceptionMapper<Exception> {

    @Override
    public Response toResponse(Exception exception) {
        if (SerializationFailure.matches(exception)) {
            log.warning("Transaction rolled back due to a serialization conflict");
            return Response.status(Response.Status.CONFLICT)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(new ApiError("Concurrent modification detected; please retry the request"))
                    .build();
        }

        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ImportFileStorageException storageException) {
                log.log(Level.WARNING, "Import file storage request failed", storageException);
                return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                        .type(MediaType.APPLICATION_JSON)
                        .entity(new ApiError(storageException.getMessage()))
                        .build();
            }
            if (cause instanceof WebApplicationException webException) {
                if (webException.getResponse().getStatus() >= 500) {
                    log.log(Level.SEVERE, "Request failed", exception);
                }
                return webException.getResponse();
            }
        }

        log.log(Level.SEVERE, "Unhandled server error", exception);
        return Response.serverError()
                .type(MediaType.APPLICATION_JSON)
                .entity(new ApiError("Internal server error"))
                .build();
    }

}
