package com.devtrack.dto;

public class AuthResponseDto {
    private String accessToken;
    private String tokenType;
    private long expiresIn;

    public AuthResponseDto(String token, String tokenType, long expiresIn) {
        this.accessToken = token;
        this.tokenType = tokenType;
        this.expiresIn = expiresIn;
    }

    public AuthResponseDto() {
    }

    public String getAccessToken() {
        return accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public String getTokenType() {
        return tokenType;
    }

    public void setTokenType(String tokenType) {
        this.tokenType = tokenType;
    }

    public long getExpiresIn() {
        return expiresIn;
    }

    public void setExpiresIn(long expiresIn) {
        this.expiresIn = expiresIn;
    }
}
