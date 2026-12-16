package com.training.userregistration;

import com.training.userregistration.model.User;
import com.training.userregistration.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class UserRegistrationApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    private final Map<String, User> store = new LinkedHashMap<>();
    private final AtomicInteger seq = new AtomicInteger(1);

    @BeforeEach
    void setUpStore() {
        store.clear();
        seq.set(1);

        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User user = inv.getArgument(0);
            if (user.getId() == null) {
                user.setId("675a1f2b9c8e7d6a5b4c3d" + String.format("%02x", seq.getAndIncrement()));
            }
            store.put(user.getId(), user);
            return user;
        });

        when(userRepository.findAll()).thenAnswer(inv -> new ArrayList<>(store.values()));

        when(userRepository.findById(anyString())).thenAnswer(inv ->
                Optional.ofNullable(store.get(inv.getArgument(0))));

        when(userRepository.existsByEmailIgnoreCase(anyString())).thenAnswer(inv -> {
            String email = inv.getArgument(0);
            return store.values().stream().anyMatch(u -> u.getEmail().equalsIgnoreCase(email));
        });

        when(userRepository.existsByEmailIgnoreCaseAndIdNot(anyString(), anyString())).thenAnswer(inv -> {
            String email = inv.getArgument(0);
            String id = inv.getArgument(1);
            return store.values().stream()
                    .anyMatch(u -> u.getEmail().equalsIgnoreCase(email) && !u.getId().equals(id));
        });

        doAnswer(inv -> {
            User user = inv.getArgument(0);
            store.remove(user.getId());
            return null;
        }).when(userRepository).delete(any(User.class));
    }

    @Test
    void contextLoads() {
    }

    @Test
    void registerGetUpdateAndDeleteUserFlow() throws Exception {
        String registerPayload = """
                {
                  "firstName": "Aarav",
                  "lastName": "Sharma",
                  "email": "Aarav.Sharma@example.com",
                  "password": "Password123",
                  "mobileNumber": "9876543210"
                }
                """;

        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value("675a1f2b9c8e7d6a5b4c3d01"))
                .andExpect(jsonPath("$.data.firstName").value("Aarav"))
                .andExpect(jsonPath("$.data.email").value("aarav.sharma@example.com"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.password").doesNotExist());

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(get("/api/users/675a1f2b9c8e7d6a5b4c3d01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mobileNumber").value("9876543210"));

        String updatePayload = """
                {
                  "firstName": "Aarav",
                  "lastName": "Verma",
                  "email": "aarav.verma@example.com",
                  "mobileNumber": "9123456789",
                  "status": "INACTIVE"
                }
                """;

        mockMvc.perform(put("/api/users/675a1f2b9c8e7d6a5b4c3d01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lastName").value("Verma"))
                .andExpect(jsonPath("$.data.email").value("aarav.verma@example.com"))
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));

        mockMvc.perform(delete("/api/users/675a1f2b9c8e7d6a5b4c3d01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/users/675a1f2b9c8e7d6a5b4c3d01"))
                .andExpect(status().isNotFound());
    }

    @Test
    void duplicateEmailReturnsConflict() throws Exception {
        String payload = """
                {
                  "firstName": "Priya",
                  "lastName": "Nair",
                  "email": "priya@example.com",
                  "password": "Password123",
                  "mobileNumber": "9876543210"
                }
                """;

        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("An account with this email already exists"));
    }

    @Test
    void invalidPayloadReturnsBadRequest() throws Exception {
        String invalidPayload = """
                {
                  "firstName": "",
                  "lastName": "Nair",
                  "email": "not-an-email",
                  "password": "123",
                  "mobileNumber": "999"
                }
                """;

        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"))
                .andExpect(jsonPath("$.details.firstName").exists())
                .andExpect(jsonPath("$.details.email").exists())
                .andExpect(jsonPath("$.details.password").exists())
                .andExpect(jsonPath("$.details.mobileNumber").exists());
    }
}
