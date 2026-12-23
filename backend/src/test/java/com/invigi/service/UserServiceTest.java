package com.invigi.service;

import com.invigi.dto.CreateUserRequest;
import com.invigi.dto.PageResponse;
import com.invigi.dto.UpdateUserRequest;
import com.invigi.dto.UserResponse;
import com.invigi.exception.ApiException;
import com.invigi.model.Role;
import com.invigi.model.User;
import com.invigi.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private ActivityLogService activityLogService;

    private UserService service;
    private User admin;

    @BeforeEach
    void setUp() {
        service = new UserService(userRepository, passwordEncoder, activityLogService);
        admin = new User();
        admin.setId(1L);
        admin.setFullName("Yassen Samer");
        admin.setEmail("admin@invigi.com");
        admin.setRole(Role.ADMIN);
    }

    private User user(long id, String email, boolean active) {
        User user = new User();
        user.setId(id);
        user.setFullName("Sara Ahmed");
        user.setEmail(email);
        user.setRole(Role.PROCTOR);
        user.setActive(active);
        return user;
    }

    @Test
    @DisplayName("create: an email that is already used returns 409")
    void createDuplicateEmail() {
        when(userRepository.existsByEmailIgnoreCase("proctor@invigi.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(
                new CreateUserRequest("Sara", "proctor@invigi.com", "Password123", Role.PROCTOR), admin))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already used")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("create: the email is lowercased and the password is hashed before saving")
    void createNormalisesAndHashes() {
        when(userRepository.existsByEmailIgnoreCase("sara@invigi.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123")).thenReturn("$2a$10$hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(9L);
            return saved;
        });

        UserResponse response = service.create(
                new CreateUserRequest("  Sara Ahmed  ", "  Sara@Invigi.com ", "Password123", Role.PROCTOR), admin);

        assertThat(response.id()).isEqualTo(9L);
        assertThat(response.email()).isEqualTo("sara@invigi.com");
        assertThat(response.fullName()).isEqualTo("Sara Ahmed");
        assertThat(response.active()).isTrue();

        org.mockito.ArgumentCaptor<User> captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getPassword()).isEqualTo("$2a$10$hash");
        verify(activityLogService).log(eq(admin), contains("Created user sara@invigi.com"));
    }

    @Test
    @DisplayName("update: moving to an email that another user owns returns 409")
    void updateEmailTakenByAnotherUser() {
        when(userRepository.findById(9L)).thenReturn(Optional.of(user(9L, "sara@invigi.com", true)));
        when(userRepository.existsByEmailIgnoreCase("other@invigi.com")).thenReturn(true);

        assertThatThrownBy(() -> service.update(9L,
                new UpdateUserRequest("Sara", "other@invigi.com", Role.PROCTOR), admin))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("update: keeping the same email is allowed")
    void updateKeepsOwnEmail() {
        User existing = user(9L, "sara@invigi.com", true);
        when(userRepository.findById(9L)).thenReturn(Optional.of(existing));

        UserResponse response = service.update(9L,
                new UpdateUserRequest("Sara Ahmed Ali", "SARA@invigi.com", Role.ADMIN), admin);

        assertThat(response.email()).isEqualTo("sara@invigi.com");
        assertThat(response.fullName()).isEqualTo("Sara Ahmed Ali");
        assertThat(response.role()).isEqualTo(Role.ADMIN);
        verify(activityLogService).log(eq(admin), contains("Updated user sara@invigi.com"));
    }

    @Test
    @DisplayName("updateStatus: an admin cannot deactivate their own account")
    void cannotDeactivateSelf() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.updateStatus(1L, false, admin))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("cannot deactivate your own account")
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateStatus: deactivating another user succeeds and is logged")
    void deactivateAnotherUser() {
        User target = user(9L, "sara@invigi.com", true);
        when(userRepository.findById(9L)).thenReturn(Optional.of(target));

        UserResponse response = service.updateStatus(9L, false, admin);

        assertThat(response.active()).isFalse();
        verify(activityLogService).log(eq(admin), contains("Deactivated user sara@invigi.com"));
    }

    @Test
    @DisplayName("get: an unknown user returns 404")
    void getUnknownUser() {
        when(userRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(42L))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("list: users are mapped to responses with their role and status")
    void listMapsUsers() {
        when(userRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(user(9L, "sara@invigi.com", false))));

        PageResponse<UserResponse> page = service.list("sara", Role.PROCTOR, 0, 8);

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).active()).isFalse();
        assertThat(page.content().get(0).role()).isEqualTo(Role.PROCTOR);
    }
}
