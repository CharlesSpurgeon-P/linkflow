package com.linkflow.service;

import com.linkflow.dto.auth.AuthResponse;
import com.linkflow.dto.auth.LoginRequest;
import com.linkflow.dto.auth.RegisterRequest;
import com.linkflow.entity.User;
import com.linkflow.exception.DuplicateResourceException;
import com.linkflow.exception.InvalidCredentialsException;
import com.linkflow.mapper.UserMapper;
import com.linkflow.repository.UserRepository;
import com.linkflow.security.AuthenticatedUser;
import com.linkflow.security.JwtService;
import com.linkflow.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final JwtService jwtService = new JwtService(TestFixtures.properties());
    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, jwtService, new UserMapper());
    }

    @Test
    void registerHashesPasswordAndReturnsToken() {
        when(userRepository.existsByEmail("charles@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(1L);
            return user;
        });

        AuthResponse response = authService.register(new RegisterRequest("Charles", " Charles@Example.com ", "secret123"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("charles@example.com");
        assertThat(saved.getValue().getPasswordHash()).isNotEqualTo("secret123");
        assertThat(passwordEncoder.matches("secret123", saved.getValue().getPasswordHash())).isTrue();
        assertThat(jwtService.parseToken(response.accessToken()))
                .contains(new AuthenticatedUser(1L, "charles@example.com"));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmail("charles@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("Charles", "charles@example.com", "secret123")))
                .isInstanceOf(DuplicateResourceException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginSucceedsWithCorrectPassword() {
        User user = TestFixtures.user(1L);
        user.setPasswordHash(passwordEncoder.encode("secret123"));
        when(userRepository.findByEmail("charles@example.com")).thenReturn(Optional.of(user));

        AuthResponse response = authService.login(new LoginRequest("charles@example.com", "secret123"));

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.user().email()).isEqualTo("charles@example.com");
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = TestFixtures.user(1L);
        user.setPasswordHash(passwordEncoder.encode("secret123"));
        when(userRepository.findByEmail("charles@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("charles@example.com", "wrong-pass")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginRejectsUnknownEmail() {
        when(userRepository.findByEmail("ghost@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("ghost@example.com", "secret123")))
                .isInstanceOf(InvalidCredentialsException.class);
    }
}
