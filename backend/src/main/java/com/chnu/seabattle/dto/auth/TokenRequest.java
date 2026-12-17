package com.chnu.seabattle.dto.auth;

import org.hibernate.validator.constraints.Length;
import jakarta.validation.constraints.NotBlank;

public record TokenRequest(
        @NotBlank(message = "Token is required")
        @Length(max = 128, message = "Token is too long")
        String token
) {
}
