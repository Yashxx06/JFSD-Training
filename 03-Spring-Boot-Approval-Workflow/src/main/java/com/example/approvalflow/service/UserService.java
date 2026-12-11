package com.example.approvalflow.service;

import com.example.approvalflow.dto.CreateUserDto;
import com.example.approvalflow.dto.UserResponseDto;
import com.example.approvalflow.exception.ConflictException;
import com.example.approvalflow.exception.ResourceNotFoundException;
import com.example.approvalflow.model.User;
import com.example.approvalflow.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<UserResponseDto> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::toDto)
                .toList();
    }

    public UserResponseDto getUserById(String id) {
        return toDto(findUserEntity(id));
    }

    public UserResponseDto createUser(CreateUserDto dto) {
        String email = dto.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email is already registered: " + email);
        }

        User user = new User(
                dto.name().trim(),
                email,
                passwordEncoder.encode(dto.password()),
                dto.role(),
                true
        );
        return toDto(userRepository.save(user));
    }

    public UserResponseDto setActive(String id, boolean active) {
        User user = findUserEntity(id);
        user.setActive(active);
        user.setUpdatedAt(Instant.now());
        user.setVersion(user.getVersion() + 1);
        return toDto(userRepository.save(user));
    }

    public User findUserEntity(String id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    private UserResponseDto toDto(User user) {
        // passwordHash is intentionally excluded from all response DTOs.
        return new UserResponseDto(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.getActiveRequestCount()
        );
    }
}
