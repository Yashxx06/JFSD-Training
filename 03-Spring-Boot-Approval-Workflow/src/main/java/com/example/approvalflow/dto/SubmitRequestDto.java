package com.example.approvalflow.dto;

import jakarta.validation.constraints.NotBlank;

public record SubmitRequestDto(
        @NotBlank(message = "User ID is required") String userId,
        String reviewerUserId
) {
}
