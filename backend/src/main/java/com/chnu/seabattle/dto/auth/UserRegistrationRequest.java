package com.chnu.seabattle.dto.auth;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.hibernate.validator.constraints.Length;

public record UserRegistrationRequest(
        @NotBlank(message = "Username is required")
        @Length(max = 30, message = "Username is too long")
        String username,

        @Email
        @Length(max = 254, message = "Email is too long")
        String email,

        @NotBlank(message = "Password is required")
        @Length(min = 6, max = 72,
                message = "Password must be 6 to 72 characters")
        @Pattern(regexp = "[\\x21-\\x7E]+", message = "Password may contain only English letters, digits and symbols, without spaces")
        String password
) {


}
