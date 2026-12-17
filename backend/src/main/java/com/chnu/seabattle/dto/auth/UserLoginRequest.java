package com.chnu.seabattle.dto.auth;

import jakarta.validation.constraints.NotBlank;
import org.hibernate.validator.constraints.Length;

public record UserLoginRequest(
        @NotBlank(message = "Username is required")
        @Length(max = 255, message = "Username is too long")
        String username,

        @NotBlank(message = "Password is required")
        @Length(min = 6, max = 72,
                message = "Password must be 6 to 72 characters")
        String password
) {


}
