package cl.duoc.fleurs.security;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import cl.duoc.fleurs.entity.Usuario;
import cl.duoc.fleurs.exception.UnauthorizedException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {

    public static final String TOKEN_TYPE_ACCESS = "ACCESS";
    public static final String TOKEN_TYPE_REFRESH = "REFRESH";

    private final SecretKey signingKey;
    private final long accessExpirationMs;
    private final long refreshExpirationMs;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms:1800000}") long accessExpirationMs,
            @Value("${app.jwt.refresh-expiration-ms:604800000}") long refreshExpirationMs) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessExpirationMs = accessExpirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    public String generateAccessToken(Usuario usuario) {
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(accessExpirationMs);

        return Jwts.builder()
            .subject(usuario.getEmail())
            .claim("userId", usuario.getId())
            .claim("email", usuario.getEmail())
            .claim("rol", usuario.getRol().name())
            .claim("type", TOKEN_TYPE_ACCESS)
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiry))
            .signWith(signingKey, Jwts.SIG.HS256)
            .compact();
    }

    public String generateRefreshToken(Usuario usuario) {
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(refreshExpirationMs);

        return Jwts.builder()
            .subject(usuario.getEmail())
            .claim("userId", usuario.getId())
            .claim("type", TOKEN_TYPE_REFRESH)
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiry))
            .signWith(signingKey, Jwts.SIG.HS256)
            .compact();
    }

    public Claims extractAllClaims(String token) {
        return Jwts.parser()
            .verifyWith(signingKey)
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

    public String extractEmailFromAccessTokenOrNull(String token) {
        try {
            Claims claims = extractAllClaims(token);
            String type = claims.get("type", String.class);
            if (!TOKEN_TYPE_ACCESS.equals(type)) {
                return null;
            }
            Date exp = claims.getExpiration();
            if (exp == null || exp.before(new Date())) {
                return null;
            }
            return claims.getSubject();
        } catch (JwtException | IllegalArgumentException ex) {
            return null;
        }
    }

    public boolean isAccessTokenValid(String token, UserDetails userDetails) {
        try {
            Claims claims = extractAllClaims(token);
            String type = claims.get("type", String.class);
            String subject = claims.getSubject();
            Date expiration = claims.getExpiration();

            return TOKEN_TYPE_ACCESS.equals(type)
                && subject != null
                && subject.equalsIgnoreCase(userDetails.getUsername())
                && userDetails.isEnabled()
                && expiration != null
                && expiration.after(new Date());
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    public String validateAndExtractEmailFromRefreshToken(String refreshToken) {
        try {
            Claims claims = extractAllClaims(refreshToken);
            String type = claims.get("type", String.class);
            if (!TOKEN_TYPE_REFRESH.equals(type)) {
                throw new UnauthorizedException("El token enviado no corresponde a un refresh token válido.");
            }
            Date expiration = claims.getExpiration();
            if (expiration == null || expiration.before(new Date())) {
                throw new UnauthorizedException("El refresh token ha expirado.");
            }
            String email = claims.getSubject();
            if (email == null || email.isBlank()) {
                throw new UnauthorizedException("El refresh token no contiene un sujeto válido.");
            }
            return email;
        } catch (UnauthorizedException ex) {
            throw ex;
        } catch (JwtException | IllegalArgumentException ex) {
            throw new UnauthorizedException("Refresh token inválido o expirado.");
        }
    }

    public long getAccessExpirationSeconds() {
        return accessExpirationMs / 1000L;
    }
}
