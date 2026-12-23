package com.invigi.service;

import com.invigi.dto.LoginRequest;
import com.invigi.dto.LoginResponse;
import com.invigi.exception.ApiException;
import com.invigi.model.Role;
import com.invigi.model.User;
import com.invigi.repository.UserRepository;
import com.invigi.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;

    private AuthService service;
    private User proctor;

    @BeforeEach
    void setUp() {
        service = new AuthService(userRepository, passwordEncoder, jwtService);
        proctor = new User();
        proctor.setId(7L);
        proctor.setFullName("Sara Ahmed");
        proctor.setEmail("proctor@invigi.com");
        proctor.setPassword("$2a$10$stored");
        proctor.setRole(Role.PROCTOR);
        proctor.setActive(true);
    }

    @Test
    @DisplayName("login: an unknown email returns 401 with the same message as a wrong password")
    void loginUnknownEmail() {
        when(userRepository.findByEmailIgnoreCase("nobody@invigi.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("nobody@invigi.com", "whatever")))
                .isInstanceOf(ApiException.class)
                .hasMessage("Invalid email or password")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("login: a wrong password returns 401")
    void loginWrongPassword() {
        when(userRepository.findByEmailIgnoreCase("proctor@invigi.com")).thenReturn(Optional.of(proctor));
        when(passwordEncoder.matches("wrong", "$2a$10$stored")).thenReturn(false);

        assertThatThrownBy(() -> service.login(new LoginRequest("proctor@invigi.com", "wrong")))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("login: a deactivated account returns 403 even with the right password")
    void loginInactiveAccount() {
        proctor.setActive(false);
        when(userRepository.findByEmailIgnoreCase("proctor@invigi.com")).thenReturn(Optional.of(proctor));
        when(passwordEncoder.matches("Proctor@12345", "$2a$10$stored")).thenReturn(true);

        assertThatThrownBy(() -> service.login(new LoginRequest("proctor@invigi.com", "Proctor@12345")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("inactive")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("login: a valid login returns the token and the profile")
    void loginSucceeds() {
        when(userRepository.findByEmailIgnoreCase("proctor@invigi.com")).thenReturn(Optional.of(proctor));
        when(passwordEncoder.matches("Proctor@12345", "$2a$10$stored")).thenReturn(true);
        when(jwtService.generateToken(proctor)).thenReturn("header.payload.signature");
        when(jwtService.getExpirationMinutes()).thenReturn(480L);

        LoginResponse response = service.login(new LoginRequest(" proctor@invigi.com ", "Proctor@12345"));

        assertThat(response.token()).isEqualTo("header.payload.signature");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresInMinutes()).isEqualTo(480L);
        assertThat(response.user().role()).isEqualTo(Role.PROCTOR);
        assertThat(response.user().email()).isEqualTo("proctor@invigi.com");
    }
}
