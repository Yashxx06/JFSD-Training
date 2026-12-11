package com.training.userregistration.service;

import com.training.userregistration.dto.RegisterRequest;
import com.training.userregistration.dto.UpdateUserRequest;
import com.training.userregistration.dto.UserResponse;
import com.training.userregistration.exception.DuplicateEmailException;
import com.training.userregistration.exception.ResourceNotFoundException;
import com.training.userregistration.model.User;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final List<User> users = new ArrayList<>();
    private final PasswordEncoder passwordEncoder;
    private int nextId = 1;

    public UserService(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse register(RegisterRequest request) {
        String normalizedEmail = normalizeEmail(request.getEmail());
        ensureUniqueEmail(normalizedEmail, null);

        User created = new User(
                nextId++,
                request.getFirstName().trim(),
                request.getLastName().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.getPassword()),
                request.getMobileNumber().trim()
        );
        users.add(created);
        return UserResponse.fromUser(created);
    }

    public List<UserResponse> getAllUsers() {
        return users.stream()
                .map(UserResponse::fromUser)
                .toList();
    }

    public UserResponse getUserById(Integer id) {
        return UserResponse.fromUser(findUserOrThrow(id));
    }

    public UserResponse updateUser(Integer id, UpdateUserRequest request) {
        User existing = findUserOrThrow(id);
        String normalizedEmail = normalizeEmail(request.getEmail());
        ensureUniqueEmail(normalizedEmail, id);

        existing.setFirstName(request.getFirstName().trim());
        existing.setLastName(request.getLastName().trim());
        existing.setEmail(normalizedEmail);
        existing.setMobileNumber(request.getMobileNumber().trim());

        return UserResponse.fromUser(existing);
    }

    public void deleteUser(Integer id) {
        User existing = findUserOrThrow(id);
        users.remove(existing);
    }

    private User findUserOrThrow(Integer id) {
        return users.stream()
                .filter(user -> user.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    private void ensureUniqueEmail(String normalizedEmail, Integer excludedUserId) {
        boolean exists = users.stream()
                .anyMatch(user -> user.getEmail().equals(normalizedEmail)
                        && (excludedUserId == null || !user.getId().equals(excludedUserId)));
        if (exists) {
            throw new DuplicateEmailException("Email is already registered: " + normalizedEmail);
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
