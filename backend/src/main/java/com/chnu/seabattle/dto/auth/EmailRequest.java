package com.chnu.seabattle.dto.auth;

import org.hibernate.validator.constraints.Length;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record EmailRequest(
        @NotBlank(message = "Email is required")
        @Email
        @Length(max = 254, message = "Email is too long")
        String email
) {
}
