package com.example.approvalflow.controller;

import com.example.approvalflow.common.ApiResponse;
import com.example.approvalflow.dto.CreateRequestDto;
import com.example.approvalflow.dto.RequestDecisionDto;
import com.example.approvalflow.dto.RequestResponseDto;
import com.example.approvalflow.dto.SubmitRequestDto;
import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.service.RequestService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/requests")
public class RequestController {

    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    @Operation(summary = "Create a new DRAFT approval request")
    @PostMapping
    public ResponseEntity<ApiResponse<RequestResponseDto>> create(@Valid @RequestBody CreateRequestDto dto) {
        RequestResponseDto saved = requestService.create(dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Request created", saved));
    }

    @Operation(summary = "List non-deleted requests with optional status filter and pagination")
    @GetMapping
    public ResponseEntity<ApiResponse<Page<RequestResponseDto>>> getAll(
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success("Requests fetched", requestService.getAll(status, page, size)));
    }

    @Operation(summary = "Get a request by ID")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RequestResponseDto>> getById(@PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.success("Request fetched", requestService.getById(id)));
    }

    @Operation(summary = "List non-deleted requests created by a user")
    @GetMapping("/by-user/{userId}")
    public ResponseEntity<ApiResponse<List<RequestResponseDto>>> getByUser(@PathVariable String userId) {
        return ResponseEntity.ok(ApiResponse.success("User requests fetched", requestService.getByUser(userId)));
    }

    @Operation(summary = "Submit a DRAFT request for approval")
    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<RequestResponseDto>> submit(
            @PathVariable String id,
            @Valid @RequestBody SubmitRequestDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request submitted", requestService.submit(id, dto)));
    }

    @Operation(summary = "Approve a PENDING or ESCALATED request")
    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<RequestResponseDto>> approve(
            @PathVariable String id,
            @Valid @RequestBody RequestDecisionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request approved", requestService.approve(id, dto)));
    }

    @Operation(summary = "Reject a PENDING or ESCALATED request")
    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<RequestResponseDto>> reject(
            @PathVariable String id,
            @Valid @RequestBody RequestDecisionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request rejected", requestService.reject(id, dto)));
    }

    @Operation(summary = "Soft-delete a DRAFT request")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable String id,
            @RequestParam String userId) {
        requestService.softDelete(id, userId);
        return ResponseEntity.ok(ApiResponse.success("Request deleted", null));
    }
}
