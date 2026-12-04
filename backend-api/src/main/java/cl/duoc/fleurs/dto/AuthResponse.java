package cl.duoc.fleurs.dto;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        UserProfileResponse usuario
) {
    public static AuthResponse of(
            String accessToken,
            String refreshToken,
            long expiresIn,
            UserProfileResponse usuario) {
        return new AuthResponse(accessToken, refreshToken, "Bearer", expiresIn, usuario);
    }
}
