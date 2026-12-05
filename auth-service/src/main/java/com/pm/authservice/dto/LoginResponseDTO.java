package com.pm.authservice.dto;

/**
 * @param accessToken  sent as "Authorization: Bearer ..." with every request
 * @param refreshToken sent to /refresh for new tokens when the access token expires; works once
 * @param expiresIn    seconds until the access token expires
 */
public record LoginResponseDTO(String accessToken, String refreshToken, long expiresIn) {
}
