package com.agriBazaar.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SignupRequestDto {
    @NotBlank @Email @Size(max = 255)
    private String email;
    @NotBlank @Size(min = 3, max = 255)
    private String username;
    @NotBlank @Size(min = 12, max = 72)
    private String password;
}
