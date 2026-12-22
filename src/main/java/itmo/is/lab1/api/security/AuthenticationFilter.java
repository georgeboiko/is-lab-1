package itmo.is.lab1.api.security;

import itmo.is.lab1.dto.response.ApiError;
import itmo.is.lab1.model.AuthenticatedUser;
import itmo.is.lab1.model.UserRole;
import itmo.is.lab1.service.AuthService;
import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.ws.rs.HttpMethod;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.ext.Provider;
import lombok.extern.java.Log;

@Log
@Provider
@Priority(Priorities.AUTHENTICATION)
public class AuthenticationFilter implements ContainerRequestFilter {

    @Inject
    private AuthService authService;

    @Override
    public void filter(ContainerRequestContext requestContext) {
        if (HttpMethod.OPTIONS.equals(requestContext.getMethod())
                || isPublicAuthEndpoint(requestContext)) {
            return;
        }

        String rawToken = BearerTokens.fromHeader(
                requestContext.getHeaderString(HttpHeaders.AUTHORIZATION));
        AuthenticatedUser user = authService.authenticate(rawToken)
                .orElse(null);
        if (user == null) {
            log.warning("Authentication rejected: missing or invalid token");
            requestContext.abortWith(Response.status(Response.Status.UNAUTHORIZED)
                    .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                    .type(MediaType.APPLICATION_JSON)
                    .entity(new ApiError("A valid Bearer token is required"))
                    .build());
            return;
        }

        String path = requestContext.getUriInfo().getPath();
        if (("admin".equals(path) || path.startsWith("admin/"))
                && authService.findCurrentRole(user.id(), user.username()).orElse(null) != UserRole.ADMIN) {
            log.warning(() -> "Administrator access denied: userId=" + user.id());
            requestContext.abortWith(Response.status(Response.Status.FORBIDDEN)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(new ApiError("Administrator role is required"))
                    .build());
            return;
        }

        SecurityContext original = requestContext.getSecurityContext();
        UserPrincipal principal = new UserPrincipal(user.id(), user.username());
        requestContext.setSecurityContext(new SecurityContext() {
            @Override
            public UserPrincipal getUserPrincipal() {
                return principal;
            }

            @Override
            public boolean isUserInRole(String role) {
                return authService.findCurrentRole(principal.id(), principal.name())
                        .filter(currentRole -> currentRole.name().equals(role))
                        .isPresent();
            }

            @Override
            public boolean isSecure() {
                return original != null && original.isSecure();
            }

            @Override
            public String getAuthenticationScheme() {
                return "Bearer";
            }
        });
    }

    private boolean isPublicAuthEndpoint(ContainerRequestContext context) {
        if (!HttpMethod.POST.equals(context.getMethod())) {
            return false;
        }
        String path = context.getUriInfo().getPath();
        return "auth/register".equals(path) || "auth/login".equals(path);
    }
}
