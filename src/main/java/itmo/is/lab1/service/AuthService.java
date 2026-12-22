package itmo.is.lab1.service;

import itmo.is.lab1.dto.request.CredentialsRequest;
import itmo.is.lab1.model.AuthenticatedUser;
import itmo.is.lab1.model.UserAccount;
import itmo.is.lab1.model.UserRole;
import itmo.is.lab1.repository.AuthRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Optional;

@ApplicationScoped
public class AuthService {

    @Inject
    private AuthRepository authRepository;

    @Inject
    private PasswordHasher passwordHasher;

    @Inject
    private JwtSessions sessions;

    @Transactional
    public LoginResult register(@Valid @NotNull CredentialsRequest input) {
        String username = normalizeUsername(input.username());
        if (authRepository.findUserByUsername(username).isPresent()) {
            throw new IllegalStateException("Username is already taken");
        }

        UserAccount user = new UserAccount(
                username, passwordHasher.hash(input.password()));
        try {
            authRepository.persist(user);
        } catch (PersistenceException exception) {
            throw new IllegalStateException("Username is already taken", exception);
        }
        return createToken(user);
    }

    @Transactional
    public LoginResult login(@Valid @NotNull CredentialsRequest input) {
        String username = normalizeUsername(input.username());
        UserAccount user = authRepository.findUserByUsername(username)
                .filter(candidate -> passwordHasher.matches(
                        input.password(), candidate.getPasswordHash()))
                .orElseThrow(() -> new SecurityException(
                        "Invalid username or password"));

        return createToken(user);
    }

    public Optional<AuthenticatedUser> authenticate(String rawToken) {
        return sessions.authenticate(rawToken);
    }

    public void logout(String rawToken) {
        sessions.revoke(rawToken);
    }

    public Optional<UserRole> findCurrentRole(long userId, String username) {
        return authRepository.findUserById(userId)
                .filter(user -> user.getUsername().equals(username))
                .map(UserAccount::getRole);
    }

    private LoginResult createToken(UserAccount user) {
        JwtSessions.IssuedToken token = sessions.issue(user.getId(), user.getUsername());
        return new LoginResult(
                token.value(), token.expiresAt().atOffset(ZoneOffset.UTC),
                user.getId(), user.getUsername(), user.getRole());
    }

    private String normalizeUsername(String username) {
        String normalized = username.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() < 3 || normalized.length() > 64) {
            throw new IllegalArgumentException(
                    "Username must contain between 3 and 64 characters");
        }
        return normalized;
    }

    public record LoginResult(
            String token,
            OffsetDateTime expiresAt,
            Long userId,
            String username,
            UserRole role
    ) {}
}
