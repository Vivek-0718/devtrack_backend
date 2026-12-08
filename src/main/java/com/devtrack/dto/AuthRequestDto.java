package com.devtrack.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class AuthRequestDto {
    @NotBlank(message = "email should not be empty")
    @Email(message = "enter a valid E-mail")
    private String email;
    @NotBlank(message = "password should not be empty")
    private String password;

    public AuthRequestDto(String email, String password) {
        this.email = email;
        this.password = password;
    }

    public AuthRequestDto() {
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
