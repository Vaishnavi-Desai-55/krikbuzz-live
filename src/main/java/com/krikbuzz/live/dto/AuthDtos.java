package com.krikbuzz.live.dto;

import com.krikbuzz.live.entity.User;
import jakarta.validation.constraints.*;

public final class AuthDtos {
    private AuthDtos() {}

    public record SignupRequest(@NotBlank @Size(max = 60) String name,
                                @NotBlank @Email @Size(max = 150) String email,
                                @NotBlank @Size(min = 8, max = 72) String password) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank @Size(max = 72) String password) {}

    public record UserDto(Long id, String name, String email, String role) {
        public static UserDto of(User u) {
            return new UserDto(u.getId(), u.getName(), u.getEmail(), u.getRole().name());
        }
    }

    public record AuthResponse(String token, UserDto user) {}
}
