package com.otoviser.backend.user.service;

import com.otoviser.backend.auth.service.RefreshTokenService;
import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.user.dto.StaffCreateRequest;
import com.otoviser.backend.user.dto.StaffUpdateRequest;
import com.otoviser.backend.user.dto.UserResponse;
import com.otoviser.backend.user.model.Role;
import com.otoviser.backend.user.model.User;
import com.otoviser.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StaffService {

    private static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;

    public List<UserResponse> list() {
        return userRepository.findAllByRoleInOrderByActiveDescFullNameAsc(Role.WORKSHOP).stream()
                .map(UserResponse::from).toList();
    }

    public UserResponse get(Long id) {
        return UserResponse.from(getStaff(id));
    }

    /** A workshop account; OtoViser customers and providers are not staff and stay invisible here. */
    public User getStaff(Long id) {
        return userRepository.findById(id)
                .filter(user -> user.getRole().isWorkshop())
                .orElseThrow(() -> new ResourceNotFoundException("user"));
    }

    public User getUser(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("user"));
    }

    @Transactional
    public UserResponse create(Long adminId, StaffCreateRequest request) {
        requireWorkshopRole(request.role());
        User admin = getUser(adminId);
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_REGISTERED);
        }
        User user = userRepository.save(User.builder()
                .businessUuid(admin.getBusinessUuid())
                .email(email)
                .passwordHash(passwordEncoder.encode(request.password()))
                .fullName(request.fullName().trim())
                .phone(clean(request.phone()))
                .position(clean(request.position()))
                .role(request.role())
                .annualLeaveDays(request.annualLeaveDays())
                .build());
        return UserResponse.from(user);
    }

    /** An admin cannot demote or deactivate themselves, so the workshop never ends up without an admin. */
    @Transactional
    public UserResponse update(Long actingUserId, Long id, StaffUpdateRequest request) {
        requireWorkshopRole(request.role());
        User user = getStaff(id);
        boolean self = user.getId().equals(actingUserId);
        if (self && (request.role() != user.getRole() || !request.active())) {
            throw new ApiException(ErrorCode.CANNOT_CHANGE_OWN_ACCOUNT);
        }
        user.setFullName(request.fullName().trim());
        user.setPhone(clean(request.phone()));
        user.setPosition(clean(request.position()));
        user.setRole(request.role());
        user.setAnnualLeaveDays(request.annualLeaveDays());
        boolean signOut = user.isActive() && !request.active();
        user.setActive(request.active());
        if (StringUtils.hasText(request.newPassword())) {
            if (request.newPassword().length() < MIN_PASSWORD_LENGTH) {
                throw new ApiException(ErrorCode.VALIDATION_FAILED);
            }
            user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
            signOut = true;
        }
        if (signOut) {
            refreshTokenService.revokeAll(user.getId());
        }
        return UserResponse.from(user);
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String clean(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private static void requireWorkshopRole(Role role) {
        if (!role.isWorkshop()) {
            throw new ApiException(ErrorCode.STAFF_ROLE_INVALID);
        }
    }
}
