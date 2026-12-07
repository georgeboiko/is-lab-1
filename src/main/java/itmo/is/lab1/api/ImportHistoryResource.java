package itmo.is.lab1.api;

import itmo.is.lab1.api.security.UserPrincipal;
import itmo.is.lab1.dto.response.ImportOperationResponse;
import itmo.is.lab1.dto.response.PageResponse;
import itmo.is.lab1.model.ImportOperation;
import itmo.is.lab1.model.ImportStatus;
import itmo.is.lab1.service.ImportHistoryService;
import itmo.is.lab1.service.storage.ImportFileStorage;
import jakarta.inject.Inject;
import jakarta.persistence.EntityNotFoundException;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Path("/imports")
@Produces(MediaType.APPLICATION_JSON)
public class ImportHistoryResource {

    @Inject
    private ImportHistoryService historyService;

    @Inject
    private ImportFileStorage fileStorage;

    @GET
    public PageResponse<ImportOperationResponse> findPage(
            @Context SecurityContext securityContext,
            @QueryParam("page") @DefaultValue("0") int page,
            @QueryParam("size") @DefaultValue("20") int size) {
        UserPrincipal principal = (UserPrincipal) securityContext.getUserPrincipal();
        return PageResponse.from(historyService.findPage(principal.id(), page, size),
                ImportOperationResponse::from);
    }

    @GET
    @Path("/{id}")
    public ImportOperationResponse findById(@Context SecurityContext securityContext,
                                           @PathParam("id") long id) {
        UserPrincipal principal = (UserPrincipal) securityContext.getUserPrincipal();
        return ImportOperationResponse.from(historyService.findById(principal.id(), id));
    }

    @GET
    @Path("/{id}/file")
    @Produces(MediaType.APPLICATION_OCTET_STREAM)
    public Response downloadFile(@Context SecurityContext securityContext, @PathParam("id") long id) {
        UserPrincipal principal = (UserPrincipal) securityContext.getUserPrincipal();
        ImportOperation operation = historyService.findById(principal.id(), id);
        if (operation.getStatus() != ImportStatus.SUCCESS || operation.getFileKey() == null) {
            throw new EntityNotFoundException("File for import operation " + id + " was not found");
        }

        String encodedName = URLEncoder.encode(operation.getFileName(), StandardCharsets.UTF_8)
                .replace("+", "%20").replace("*", "%2A");
        return Response.ok(fileStorage.open(operation.getFileKey()), MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"import-" + id + ".json\"; filename*=UTF-8''" + encodedName)
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .build();
    }
}
