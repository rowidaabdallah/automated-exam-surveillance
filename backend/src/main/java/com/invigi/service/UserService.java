package com.invigi.service;

import com.invigi.dto.CreateUserRequest;
import com.invigi.dto.PageResponse;
import com.invigi.dto.UpdateUserRequest;
import com.invigi.dto.UserResponse;
import com.invigi.exception.ApiException;
import com.invigi.model.Role;
import com.invigi.model.User;
import com.invigi.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ActivityLogService activityLogService;

    public UserService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       ActivityLogService activityLogService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.activityLogService = activityLogService;
    }

    public PageResponse<UserResponse> list(String search, Role role, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by("id").descending());

        Specification<User> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String like = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), like),
                        cb.like(cb.lower(root.get("email")), like)));
            }
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return PageResponse.from(userRepository.findAll(specification, pageable).map(UserService::toResponse));
    }

    public UserResponse get(Long id) {
        return toResponse(findUser(id));
    }

    @Transactional
    public UserResponse create(CreateUserRequest request, User actor) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already used by another user");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setActive(true);
        user.setCreatedAt(Instant.now());
        userRepository.save(user);

        activityLogService.log(actor, "Created user " + user.getEmail() + " with role " + user.getRole().name());
        return toResponse(user);
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request, User actor) {
        User user = findUser(id);
        String email = request.email().trim().toLowerCase();

        if (!user.getEmail().equalsIgnoreCase(email) && userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already used by another user");
        }

        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setRole(request.role());
        userRepository.save(user);

        activityLogService.log(actor, "Updated user " + user.getEmail());
        return toResponse(user);
    }

    @Transactional
    public UserResponse updateStatus(Long id, boolean active, User actor) {
        User user = findUser(id);

        if (actor.getId().equals(user.getId()) && !active) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot deactivate your own account");
        }

        user.setActive(active);
        userRepository.save(user);

        activityLogService.log(actor, (active ? "Activated user " : "Deactivated user ") + user.getEmail());
        return toResponse(user);
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
    }

    public static UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.getCreatedAt());
    }
}
