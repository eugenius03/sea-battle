package com.chnu.seabattle.dto.auth;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotBlank;
import org.hibernate.validator.constraints.Length;

public record PasswordResetConfirmRequest(
        @NotBlank(message = "Token is required")
        @Length(max = 128, message = "Token is too long")
        String token,

        @NotBlank(message = "Password is required")
        @Length(min = 6, max = 72,
                message = "Password must be 6 to 72 characters")
        @Pattern(regexp = "[\\x21-\\x7E]+", message = "Password may contain only English letters, digits and symbols, without spaces")
        String password
) {
}
