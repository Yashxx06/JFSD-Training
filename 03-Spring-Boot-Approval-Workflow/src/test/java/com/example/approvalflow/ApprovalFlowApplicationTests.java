package com.example.approvalflow;

import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.enums.Role;
import com.example.approvalflow.model.ApprovalRequest;
import com.example.approvalflow.model.User;
import com.example.approvalflow.repository.RequestRepository;
import com.example.approvalflow.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ApprovalFlowApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private RequestRepository requestRepository;

    private final Map<String, User> userStore = new LinkedHashMap<>();
    private final Map<String, ApprovalRequest> requestStore = new LinkedHashMap<>();
    private final AtomicInteger seq = new AtomicInteger(1);

    @BeforeEach
    void setUpStores() {
        userStore.clear();
        requestStore.clear();
        seq.set(1);

        User admin = new User("Priya Sharma", "admin@approvalflow.test", "$2a$10$hash", Role.ADMIN, true);
        admin.setId("6744b0a1f1a2b3c4d5e6f001");
        User reviewer = new User("Ravi Kumar", "ravi.reviewer@approvalflow.test", "$2a$10$hash", Role.REVIEWER, true);
        reviewer.setId("6744b0a1f1a2b3c4d5e6f002");
        User requester = new User("Asha Nair", "asha@approvalflow.test", "$2a$10$hash", Role.USER, true);
        requester.setId("6744b0a1f1a2b3c4d5e6f004");
        User inactiveUser = new User("Suresh Babu", "suresh@approvalflow.test", "$2a$10$hash", Role.USER, false);
        inactiveUser.setId("6744b0a1f1a2b3c4d5e6f007");

        userStore.put(admin.getId(), admin);
        userStore.put(reviewer.getId(), reviewer);
        userStore.put(requester.getId(), requester);
        userStore.put(inactiveUser.getId(), inactiveUser);

        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getId() == null) {
                u.setId("6744b0a1f1a2b3c4d5e6f1" + String.format("%02x", seq.getAndIncrement()));
            }
            userStore.put(u.getId(), u);
            return u;
        });
        when(userRepository.findAll()).thenAnswer(inv -> new ArrayList<>(userStore.values()));
        when(userRepository.findById(anyString())).thenAnswer(inv ->
                Optional.ofNullable(userStore.get(inv.getArgument(0))));
        when(userRepository.existsByEmail(anyString())).thenAnswer(inv -> {
            String email = inv.getArgument(0);
            return userStore.values().stream().anyMatch(u -> u.getEmail().equalsIgnoreCase(email));
        });
        when(userRepository.findByRoleAndActiveTrue(any(Role.class))).thenAnswer(inv -> {
            Role role = inv.getArgument(0);
            return userStore.values().stream()
                    .filter(u -> u.isActive() && u.getRole() == role)
                    .toList();
        });

        when(requestRepository.save(any(ApprovalRequest.class))).thenAnswer(inv -> {
            ApprovalRequest r = inv.getArgument(0);
            if (r.getId() == null) {
                r.setId("6744c0a1f1a2b3c4d5e6f8" + String.format("%02x", seq.getAndIncrement()));
            }
            requestStore.put(r.getId(), r);
            return r;
        });
        when(requestRepository.findById(anyString())).thenAnswer(inv ->
                Optional.ofNullable(requestStore.get(inv.getArgument(0))));
        when(requestRepository.existsByRequestNo(anyString())).thenAnswer(inv -> {
            String reqNo = inv.getArgument(0);
            return requestStore.values().stream().anyMatch(r -> reqNo.equals(r.getRequestNo()));
        });
        when(requestRepository.findTopByRequestNoStartingWithOrderByRequestNoDesc(anyString())).thenAnswer(inv -> {
            String prefix = inv.getArgument(0);
            return requestStore.values().stream()
                    .filter(r -> r.getRequestNo() != null && r.getRequestNo().startsWith(prefix))
                    .max(Comparator.comparing(ApprovalRequest::getRequestNo));
        });
        when(requestRepository.findByDeletedFalse(any(Pageable.class))).thenAnswer(inv -> {
            Pageable p = inv.getArgument(0);
            List<ApprovalRequest> list = requestStore.values().stream()
                    .filter(r -> !r.isDeleted())
                    .toList();
            return new PageImpl<>(list, p, list.size());
        });
        when(requestRepository.findByStatusAndDeletedFalse(any(RequestStatus.class), any(Pageable.class))).thenAnswer(inv -> {
            RequestStatus status = inv.getArgument(0);
            Pageable p = inv.getArgument(1);
            List<ApprovalRequest> list = requestStore.values().stream()
                    .filter(r -> !r.isDeleted() && r.getStatus() == status)
                    .toList();
            return new PageImpl<>(list, p, list.size());
        });
        when(requestRepository.findByCreatedByUserIdAndDeletedFalse(anyString())).thenAnswer(inv -> {
            String uid = inv.getArgument(0);
            return requestStore.values().stream()
                    .filter(r -> !r.isDeleted() && r.getCreatedBy() != null && uid.equals(r.getCreatedBy().getUserId()))
                    .toList();
        });
        when(requestRepository.findByAssignedReviewerUserIdAndStatusAndDeletedFalse(anyString(), any(RequestStatus.class)))
                .thenAnswer(inv -> {
                    String rid = inv.getArgument(0);
                    RequestStatus st = inv.getArgument(1);
                    return requestStore.values().stream()
                            .filter(r -> !r.isDeleted()
                                    && r.getStatus() == st
                                    && r.getAssignedReviewer() != null
                                    && rid.equals(r.getAssignedReviewer().getUserId()))
                            .toList();
                });
    }

    @Test
    void contextLoads() {
    }

    @Test
    void usersNeverExposePasswordHashAndToggleActiveWorks() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(4))
                .andExpect(jsonPath("$.data[0].passwordHash").doesNotExist());

        mockMvc.perform(patch("/api/users/6744b0a1f1a2b3c4d5e6f007/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));
    }

    @Test
    void fullCreateSubmitApproveWorkflow() throws Exception {
        String createBody = """
                {
                  "title": "New monitor for design team",
                  "description": "A 27-inch monitor for the design workstation.",
                  "category": "IT",
                  "priority": "MEDIUM",
                  "createdByUserId": "6744b0a1f1a2b3c4d5e6f004"
                }
                """;

        mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.createdBy.name").value("Asha Nair"))
                .andExpect(jsonPath("$.data.history[0].action").value("CREATED"));

        String createdId = requestStore.keySet().iterator().next();

        mockMvc.perform(post("/api/requests/" + createdId + "/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\": \"6744b0a1f1a2b3c4d5e6f004\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.assignedReviewer.userId").value("6744b0a1f1a2b3c4d5e6f002"))
                .andExpect(jsonPath("$.data.sla.dueAt").exists());

        // Non-reviewer cannot approve PENDING request
        mockMvc.perform(post("/api/requests/" + createdId + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewerUserId\": \"6744b0a1f1a2b3c4d5e6f004\", \"reason\": \"Self approve\"}"))
                .andExpect(status().isForbidden());

        // Assigned reviewer approves
        mockMvc.perform(post("/api/requests/" + createdId + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewerUserId\": \"6744b0a1f1a2b3c4d5e6f002\", \"reason\": \"Budget available\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.decision.outcome").value("APPROVED"))
                .andExpect(jsonPath("$.data.history.length()").value(3));

        // Approving finalized request fails with 409
        mockMvc.perform(post("/api/requests/" + createdId + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewerUserId\": \"6744b0a1f1a2b3c4d5e6f002\", \"reason\": \"Again\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void negativeCasesAndSoftDeleteExclusion() throws Exception {
        // Inactive creator rejected
        String inactiveCreate = """
                {
                  "title": "Laptop request",
                  "description": "Need replacement laptop",
                  "category": "IT",
                  "priority": "HIGH",
                  "createdByUserId": "6744b0a1f1a2b3c4d5e6f007"
                }
                """;
        mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inactiveCreate))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Creator is inactive"));

        // Unknown creator -> 404
        String unknownCreate = """
                {
                  "title": "Laptop request",
                  "description": "Need replacement laptop",
                  "category": "IT",
                  "priority": "HIGH",
                  "createdByUserId": "000000000000000000000000"
                }
                """;
        mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unknownCreate))
                .andExpect(status().isNotFound());

        // Create and soft delete a DRAFT request
        String validCreate = """
                {
                  "title": "Temp draft",
                  "description": "Will be soft deleted",
                  "category": "GENERAL",
                  "priority": "LOW",
                  "createdByUserId": "6744b0a1f1a2b3c4d5e6f004"
                }
                """;
        mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreate))
                .andExpect(status().isCreated());

        String draftId = requestStore.keySet().iterator().next();

        mockMvc.perform(delete("/api/requests/" + draftId + "?userId=6744b0a1f1a2b3c4d5e6f004"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/requests/" + draftId))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(0));

        // Escalated request can only be decided by ADMIN, reject requires reason
        ApprovalRequest escalated = new ApprovalRequest();
        escalated.setId("6744c0a1f1a2b3c4d5e6f705");
        escalated.setRequestNo("REQ-2026-000005");
        escalated.setStatus(RequestStatus.ESCALATED);
        escalated.setCreatedBy(new ApprovalRequest.UserSnapshot("6744b0a1f1a2b3c4d5e6f004", "Asha Nair"));
        escalated.setEscalatedAt(Instant.now());
        requestStore.put(escalated.getId(), escalated);

        mockMvc.perform(post("/api/requests/" + escalated.getId() + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewerUserId\": \"6744b0a1f1a2b3c4d5e6f001\", \"reason\": \"\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/requests/" + escalated.getId() + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewerUserId\": \"6744b0a1f1a2b3c4d5e6f002\", \"reason\": \"Reviewer try\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/requests/" + escalated.getId() + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewerUserId\": \"6744b0a1f1a2b3c4d5e6f001\", \"reason\": \"Over budget\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.decision.by.role").value("ADMIN"));
    }
}
