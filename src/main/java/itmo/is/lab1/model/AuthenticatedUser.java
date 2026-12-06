package itmo.is.lab1.model;

public record AuthenticatedUser(Long id, String username, UserRole role) {
}
