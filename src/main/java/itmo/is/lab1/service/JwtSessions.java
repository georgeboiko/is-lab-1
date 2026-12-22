package itmo.is.lab1.service;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import itmo.is.lab1.model.AuthenticatedUser;
import jakarta.enterprise.context.ApplicationScoped;

import java.security.SecureRandom;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@ApplicationScoped
public class JwtSessions {

    private static final String ISSUER = "lab1";
    private static final String AUDIENCE = "lab1-api";
    private static final String USERNAME_CLAIM = "preferred_username";
    private static final Duration LIFETIME = Duration.ofHours(24);
    private static final JWSHeader HEADER = new JWSHeader.Builder(JWSAlgorithm.HS256)
            .type(JOSEObjectType.JWT)
            .build();

    private final Clock clock;
    private final MACSigner signer;
    private final MACVerifier verifier;
    private final ConcurrentMap<String, Instant> revokedTokens = new ConcurrentHashMap<>();

    public JwtSessions() {
        this(Clock.systemUTC());
    }

    JwtSessions(Clock clock) {
        this.clock = clock;
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        try {
            signer = new MACSigner(key);
            verifier = new MACVerifier(key);
        } catch (JOSEException exception) {
            throw new IllegalStateException("Could not initialize JWT signing", exception);
        }
    }

    public IssuedToken issue(long userId, String username) {
        Instant issuedAt = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plus(LIFETIME);
        SignedJWT jwt = new SignedJWT(HEADER, new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .audience(AUDIENCE)
                .subject(Long.toString(userId))
                .claim(USERNAME_CLAIM, username)
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(expiresAt))
                .build());
        try {
            jwt.sign(signer);
            return new IssuedToken(jwt.serialize(), expiresAt);
        } catch (JOSEException exception) {
            throw new IllegalStateException("Could not sign JWT", exception);
        }
    }

    public Optional<AuthenticatedUser> authenticate(String value) {
        return verify(value)
                .filter(token -> !revokedTokens.containsKey(token.id()))
                .map(VerifiedToken::user);
    }

    public void revoke(String value) {
        verify(value).ifPresent(token -> {
            Instant now = clock.instant();
            revokedTokens.entrySet().removeIf(entry -> !entry.getValue().isAfter(now));
            revokedTokens.put(token.id(), token.expiresAt());
        });
    }

    private Optional<VerifiedToken> verify(String value) {
        if (value == null || value.length() > 4096 || value.isBlank()) {
            return Optional.empty();
        }
        try {
            SignedJWT jwt = SignedJWT.parse(value);
            if (!HEADER.getAlgorithm().equals(jwt.getHeader().getAlgorithm())
                    || !HEADER.getType().equals(jwt.getHeader().getType()) || !jwt.verify(verifier)) {
                return Optional.empty();
            }

            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            Date expiration = claims.getExpirationTime();
            String id = claims.getJWTID();
            String username = claims.getStringClaim(USERNAME_CLAIM);
            long userId = Long.parseLong(claims.getSubject());
            if (!ISSUER.equals(claims.getIssuer()) || !List.of(AUDIENCE).equals(claims.getAudience())
                    || expiration == null || !expiration.toInstant().isAfter(clock.instant())
                    || id == null || id.isBlank() || userId <= 0 || username == null || username.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new VerifiedToken(id, expiration.toInstant(), new AuthenticatedUser(userId, username)));
        } catch (ParseException | JOSEException | NumberFormatException exception) {
            return Optional.empty();
        }
    }

    public record IssuedToken(String value, Instant expiresAt) {}

    private record VerifiedToken(String id, Instant expiresAt, AuthenticatedUser user) {}
}
