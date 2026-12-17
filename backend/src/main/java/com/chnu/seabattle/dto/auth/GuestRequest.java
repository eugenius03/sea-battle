package com.chnu.seabattle.dto.auth;

import org.hibernate.validator.constraints.Length;
import jakarta.validation.constraints.NotBlank;

public record GuestRequest(
        @NotBlank(message = "Username is required")
        @Length(max = 30, message = "Username is too long")
        String username
) {
}
