package com.rasoikatta.rasoitrack.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class ResetPasswordRequest {

    @NotBlank(message = "Reset token is required")
    private String token;

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72,
            message = "Password must contain 8 to 72 characters")
    @Pattern(
        regexp = "^[A-Z](?=.*\\d)(?=.*[^A-Za-z0-9\\s]).{7,}$",
        message = "Password must start with an uppercase letter and contain at least one number and one special character."
    )
    private String password;

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}