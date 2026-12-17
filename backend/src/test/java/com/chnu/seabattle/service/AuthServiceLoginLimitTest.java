package com.chnu.seabattle.service;

import com.chnu.seabattle.converter.UserConverter;
import com.chnu.seabattle.dto.auth.UserLoginRequest;
import com.chnu.seabattle.exception.RateLimitException;
import com.chnu.seabattle.repository.redis.LoginRateLimitRedisRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceLoginLimitTest {

    private static final String IP = "203.0.113.7";
    private final UserLoginRequest request = new UserLoginRequest("alice", "secret123");

    @Mock
    private UserConverter userConverter;
    @Mock
    private UserService userService;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private LoginRateLimitRedisRepository loginRateLimitRepository;

    @InjectMocks
    private AuthService authService;

    @Test
    void blockedAttemptNeverChecksThePassword() {
        when(loginRateLimitRepository.reserve("alice", IP)).thenReturn(Duration.ofSeconds(60));

        assertThrows(RateLimitException.class, () -> authService.login(request, IP));
        verifyNoInteractions(authenticationManager);
    }

    @Test
    void failedAttemptStaysCounted() {
        when(loginRateLimitRepository.reserve("alice", IP)).thenReturn(Duration.ZERO);
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThrows(BadCredentialsException.class, () -> authService.login(request, IP));
        verify(loginRateLimitRepository, never()).clear(any(), any());
    }
}
