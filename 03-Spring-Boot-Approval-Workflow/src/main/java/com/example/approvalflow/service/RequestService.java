package com.example.approvalflow.service;

import com.example.approvalflow.dto.CreateRequestDto;
import com.example.approvalflow.dto.RequestDecisionDto;
import com.example.approvalflow.dto.RequestResponseDto;
import com.example.approvalflow.dto.SubmitRequestDto;
import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.enums.Role;
import com.example.approvalflow.exception.BadRequestException;
import com.example.approvalflow.exception.ConflictException;
import com.example.approvalflow.exception.ForbiddenException;
import com.example.approvalflow.exception.ResourceNotFoundException;
import com.example.approvalflow.model.ApprovalRequest;
import com.example.approvalflow.model.ApprovalRequest.Decision;
import com.example.approvalflow.model.ApprovalRequest.DecisionActor;
import com.example.approvalflow.model.ApprovalRequest.HistoryEntry;
import com.example.approvalflow.model.ApprovalRequest.SlaInfo;
import com.example.approvalflow.model.ApprovalRequest.UserSnapshot;
import com.example.approvalflow.model.User;
import com.example.approvalflow.repository.RequestRepository;
import com.example.approvalflow.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

@Service
public class RequestService {

    private final RequestRepository requestRepository;
    private final UserRepository userRepository;
    private final UserService userService;
    private final RequestNumberService requestNumberService;

    public RequestService(RequestRepository requestRepository,
                          UserRepository userRepository,
                          UserService userService,
                          RequestNumberService requestNumberService) {
        this.requestRepository = requestRepository;
        this.userRepository = userRepository;
        this.userService = userService;
        this.requestNumberService = requestNumberService;
    }

    public RequestResponseDto create(CreateRequestDto dto) {
        User creator = userService.findUserEntity(dto.createdByUserId());
        if (!creator.isActive()) {
            throw new BadRequestException("Creator is inactive");
        }

        Instant now = Instant.now();
        ApprovalRequest request = new ApprovalRequest();
        request.setRequestNo(requestNumberService.next());
        request.setTitle(dto.title().trim());
        request.setDescription(dto.description().trim());
        request.setCategory(dto.category());
        request.setPriority(dto.priority());
        request.setStatus(RequestStatus.DRAFT);
        request.setCreatedBy(new UserSnapshot(creator.getId(), creator.getName()));
        request.setCreatedAt(now);
        request.setUpdatedAt(now);
        request.setVersion(0);
        request.getHistory().add(new HistoryEntry(
                "CREATED",
                null,
                RequestStatus.DRAFT,
                new DecisionActor(creator.getId(), creator.getName(), creator.getRole().name()),
                null,
                now
        ));

        return toDto(requestRepository.save(request));
    }

    public Page<RequestResponseDto> getAll(RequestStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<ApprovalRequest> results = status == null
                ? requestRepository.findByDeletedFalse(pageable)
                : requestRepository.findByStatusAndDeletedFalse(status, pageable);
        return results.map(this::toDto);
    }

    public RequestResponseDto getById(String id) {
        return toDto(findActiveRequest(id));
    }

    public List<RequestResponseDto> getByUser(String userId) {
        userService.findUserEntity(userId);
        return requestRepository.findByCreatedByUserIdAndDeletedFalse(userId).stream()
                .map(this::toDto)
                .toList();
    }

    public RequestResponseDto submit(String id, SubmitRequestDto dto) {
        ApprovalRequest request = findActiveRequest(id);
        ensureNotArchived(request);

        if (request.getStatus() != RequestStatus.DRAFT) {
            throw new ConflictException("Only DRAFT requests can be submitted");
        }

        User actor = userService.findUserEntity(dto.userId());
        if (!actor.isActive()) {
            throw new BadRequestException("Submitting user is inactive");
        }
        if (request.getCreatedBy() == null || !actor.getId().equals(request.getCreatedBy().getUserId())) {
            throw new ForbiddenException("Only the creator can submit this request");
        }

        User reviewer = selectReviewer(dto.reviewerUserId());
        Instant now = Instant.now();
        Instant dueAt = now.plus(request.getPriority().getSlaHours(), ChronoUnit.HOURS);

        request.setStatus(RequestStatus.PENDING);
        request.setSubmittedAt(now);
        request.setAssignedReviewer(new UserSnapshot(reviewer.getId(), reviewer.getName()));
        request.setSla(new SlaInfo(dueAt, false, null));
        request.setUpdatedAt(now);
        request.setVersion(request.getVersion() + 1);
        request.getHistory().add(new HistoryEntry(
                "SUBMITTED",
                RequestStatus.DRAFT,
                RequestStatus.PENDING,
                new DecisionActor(actor.getId(), actor.getName(), actor.getRole().name()),
                "Assigned to " + reviewer.getName(),
                now
        ));

        actor.setActiveRequestCount(actor.getActiveRequestCount() + 1);
        actor.setUpdatedAt(now);
        userRepository.save(actor);

        return toDto(requestRepository.save(request));
    }

    public RequestResponseDto approve(String id, RequestDecisionDto dto) {
        return decide(id, dto, true);
    }

    public RequestResponseDto reject(String id, RequestDecisionDto dto) {
        if (dto.reason() == null || dto.reason().isBlank()) {
            throw new BadRequestException("Rejection reason is required");
        }
        return decide(id, dto, false);
    }

    public void softDelete(String id, String userId) {
        ApprovalRequest request = findActiveRequest(id);
        ensureNotArchived(request);

        if (request.getStatus() != RequestStatus.DRAFT) {
            throw new ConflictException("Only DRAFT requests can be deleted");
        }
        User actor = userService.findUserEntity(userId);
        if (request.getCreatedBy() == null || !actor.getId().equals(request.getCreatedBy().getUserId())) {
            throw new ForbiddenException("Only the creator can delete this request");
        }

        Instant now = Instant.now();
        request.setDeleted(true);
        request.setDeletedAt(now);
        request.setUpdatedAt(now);
        request.setVersion(request.getVersion() + 1);
        request.getHistory().add(new HistoryEntry(
                "DELETED",
                RequestStatus.DRAFT,
                RequestStatus.DRAFT,
                new DecisionActor(actor.getId(), actor.getName(), actor.getRole().name()),
                null,
                now
        ));
        requestRepository.save(request);
    }

    private RequestResponseDto decide(String id, RequestDecisionDto dto, boolean approve) {
        ApprovalRequest request = findActiveRequest(id);
        ensureNotArchived(request);

        User actor = userService.findUserEntity(dto.reviewerUserId());
        if (!actor.isActive()) {
            throw new BadRequestException("Reviewer account is inactive");
        }

        RequestStatus fromStatus = request.getStatus();
        if (fromStatus == RequestStatus.APPROVED || fromStatus == RequestStatus.REJECTED || fromStatus == RequestStatus.CLOSED) {
            throw new ConflictException("Request is already finalized");
        }
        if (fromStatus != RequestStatus.PENDING && fromStatus != RequestStatus.ESCALATED) {
            throw new ConflictException("Cannot decide request in status " + fromStatus);
        }

        if (fromStatus == RequestStatus.PENDING) {
            if (actor.getRole() != Role.REVIEWER) {
                throw new ForbiddenException("Only an assigned REVIEWER can decide a PENDING request");
            }
            if (request.getAssignedReviewer() == null
                    || !actor.getId().equals(request.getAssignedReviewer().getUserId())) {
                throw new ForbiddenException("Request is not assigned to this reviewer");
            }
        } else if (actor.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Only an ADMIN can decide an ESCALATED request");
        }

        Instant now = Instant.now();
        RequestStatus toStatus = approve ? RequestStatus.APPROVED : RequestStatus.REJECTED;
        String outcome = approve ? "APPROVED" : "REJECTED";
        DecisionActor decisionActor = new DecisionActor(actor.getId(), actor.getName(), actor.getRole().name());

        request.setStatus(toStatus);
        request.setDecision(new Decision(outcome, decisionActor, dto.reason(), now));
        request.setUpdatedAt(now);
        request.setVersion(request.getVersion() + 1);
        request.getHistory().add(new HistoryEntry(
                outcome,
                fromStatus,
                toStatus,
                decisionActor,
                dto.reason(),
                now
        ));

        if (request.getCreatedBy() != null) {
            userRepository.findById(request.getCreatedBy().getUserId()).ifPresent(creator -> {
                creator.setActiveRequestCount(Math.max(0, creator.getActiveRequestCount() - 1));
                creator.setUpdatedAt(now);
                userRepository.save(creator);
            });
        }

        return toDto(requestRepository.save(request));
    }

    private User selectReviewer(String reviewerUserId) {
        if (reviewerUserId != null && !reviewerUserId.isBlank()) {
            User reviewer = userService.findUserEntity(reviewerUserId);
            if (!reviewer.isActive() || reviewer.getRole() != Role.REVIEWER) {
                throw new BadRequestException("Assigned reviewer must be an active REVIEWER");
            }
            return reviewer;
        }

        List<User> reviewers = userRepository.findByRoleAndActiveTrue(Role.REVIEWER);
        if (reviewers.isEmpty()) {
            throw new ConflictException("No active reviewer is available");
        }

        return reviewers.stream()
                .min(Comparator.comparingInt(r ->
                        requestRepository.findByAssignedReviewerUserIdAndStatusAndDeletedFalse(
                                r.getId(), RequestStatus.PENDING).size()))
                .orElseThrow();
    }

    private ApprovalRequest findActiveRequest(String id) {
        ApprovalRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found with id: " + id));
        if (request.isDeleted()) {
            throw new ResourceNotFoundException("Request not found with id: " + id);
        }
        return request;
    }

    private void ensureNotArchived(ApprovalRequest request) {
        if (request.isArchived()) {
            throw new ConflictException("Archived requests are read-only");
        }
    }

    private RequestResponseDto toDto(ApprovalRequest request) {
        return new RequestResponseDto(
                request.getId(),
                request.getRequestNo(),
                request.getTitle(),
                request.getDescription(),
                request.getCategory(),
                request.getPriority(),
                request.getStatus(),
                request.getCreatedBy(),
                request.getAssignedReviewer(),
                request.getSubmittedAt(),
                request.getSla(),
                request.getEscalatedAt(),
                request.getDecision(),
                request.getClosedAt(),
                request.isArchived(),
                request.getArchivedAt(),
                request.getHistory(),
                request.getCreatedAt(),
                request.getUpdatedAt(),
                request.getVersion()
        );
    }
}
