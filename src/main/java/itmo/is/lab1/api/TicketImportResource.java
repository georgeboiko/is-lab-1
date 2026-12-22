package itmo.is.lab1.api;

import itmo.is.lab1.api.security.UserPrincipal;
import itmo.is.lab1.dto.response.TicketImportResponse;
import itmo.is.lab1.persistence.SerializationFailure;
import itmo.is.lab1.service.ImportHistoryService;
import itmo.is.lab1.service.ImportRecovery;
import itmo.is.lab1.service.TicketImportParser;
import itmo.is.lab1.service.TicketImportParser.ParsedUpload;
import itmo.is.lab1.service.TicketImportService;
import itmo.is.lab1.service.TicketImportService.ImportResult;
import itmo.is.lab1.service.error.TicketImportException;
import itmo.is.lab1.service.storage.ImportFileStorageException;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.FormParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.EntityPart;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;
import lombok.extern.java.Log;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.logging.Level;

@Log
@Path("/tickets/import")
@Consumes(MediaType.MULTIPART_FORM_DATA)
@Produces(MediaType.APPLICATION_JSON)
public class TicketImportResource {

    @Inject
    private TicketImportParser parser;

    @Inject
    private TicketImportService importService;

    @Inject
    private ImportHistoryService historyService;

    @Inject
    private ImportRecovery importRecovery;

    @Inject
    private UpdateNotifier updateNotifier;

    @POST
    public TicketImportResponse importTickets(@FormParam("file") EntityPart file,
                                              @Context SecurityContext securityContext) {
        UserPrincipal principal = (UserPrincipal) securityContext.getUserPrincipal();
        long operationId = historyService.start(principal.id());
        log.info(() -> "Import started: operationId=" + operationId + ", userId=" + principal.id());

        ImportResult result;
        try {
            if (file == null) {
                throw TicketImportException.invalid("file", "A JSON file is required");
            }

            ParsedUpload upload;
            try (InputStream content = file.getContent()) {
                upload = parser.parse(content);
            } catch (IOException exception) {
                throw TicketImportException.invalid("file", "Could not read the uploaded file");
            }
            log.fine(() -> "Import file parsed: operationId=" + operationId
                    + ", tickets=" + upload.request().tickets().size());
            String fileKey = "imports/" + operationId + "-" + UUID.randomUUID();
            historyService.prepareFile(operationId, fileName(file), fileKey);
            result = importWithRetry(operationId, upload);
        } catch (RuntimeException exception) {
            String message = exception instanceof TicketImportException
                    || exception instanceof ImportFileStorageException
                    ? exception.getMessage() : "Import failed due to a server error";
            if (SerializationFailure.matches(exception)) {
                message = "Import rolled back due to a serialization conflict";
            }
            try {
                if (historyService.fail(operationId, message)) {
                    importRecovery.cleanup(operationId);
                }
            } catch (RuntimeException rollbackException) {
                log.log(Level.WARNING, "Import rollback needs recovery: operationId=" + operationId, rollbackException);
                exception.addSuppressed(rollbackException);
            }
            if (exception instanceof TicketImportException importException) {
                log.warning(() -> "Import rejected: operationId=" + operationId
                        + ", recordNumber=" + importException.getRecordNumber());
                throw importException.withOperationId(operationId);
            }
            log.warning(() -> "Import failed: operationId=" + operationId);
            throw exception;
        }

        log.info(() -> "Import completed: operationId=" + operationId + ", tickets=" + result.ticketIds().size());
        result.createdVenueIds().forEach(id -> updateNotifier.notify("venue", "created", id));
        result.createdEventIds().forEach(id -> updateNotifier.notify("event", "created", id));
        result.createdPersonIds().forEach(id -> updateNotifier.notify("person", "created", id));
        result.ticketIds().forEach(id -> updateNotifier.notify("ticket", "created", id));
        return new TicketImportResponse(operationId, result.ticketIds().size());
    }

    private ImportResult importWithRetry(long operationId, ParsedUpload upload) {
        try {
            return importService.importTickets(operationId, upload.request(), upload.bytes());
        } catch (RuntimeException exception) {
            if (!SerializationFailure.matches(exception)) {
                throw exception;
            }
            log.info(() -> "Retrying import after a serialization conflict: operationId=" + operationId);
            return importService.importTickets(operationId, upload.request(), upload.bytes());
        }
    }

    private String fileName(EntityPart file) {
        String path = decodeFileName(file.getFileName().orElse("")).replace('\\', '/');
        String name = path.substring(path.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "").strip();
        return name.isEmpty() || name.equals(".") || name.equals("..") ? "import.json" : name;
    }

    private String decodeFileName(String fileName) {
        if (StandardCharsets.ISO_8859_1.newEncoder().canEncode(fileName)) {
            try {
                return StandardCharsets.UTF_8.newDecoder()
                        .decode(ByteBuffer.wrap(fileName.getBytes(StandardCharsets.ISO_8859_1))).toString();
            } catch (CharacterCodingException ignored) {}
        }
        return fileName;
    }
}
