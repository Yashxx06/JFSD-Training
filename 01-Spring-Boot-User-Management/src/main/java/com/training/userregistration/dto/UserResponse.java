package com.training.userregistration.dto;

import com.training.userregistration.model.User;

public record UserResponse(
        Integer id,
        String firstName,
        String lastName,
        String email,
        String mobileNumber
) {
    public static UserResponse fromUser(User user) {
        return new UserResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getMobileNumber()
        );
    }
}
