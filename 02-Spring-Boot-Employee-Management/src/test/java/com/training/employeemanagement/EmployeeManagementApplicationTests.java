package com.training.employeemanagement;

import com.training.employeemanagement.model.Employee;
import com.training.employeemanagement.repository.EmployeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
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
class EmployeeManagementApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmployeeRepository employeeRepository;

    private final Map<String, Employee> store = new LinkedHashMap<>();
    private final AtomicInteger seq = new AtomicInteger(1);

    @BeforeEach
    void setUpStore() {
        store.clear();
        seq.set(1);

        when(employeeRepository.save(any(Employee.class))).thenAnswer(inv -> {
            Employee e = inv.getArgument(0);
            if (e.getEmployeeId() == null) {
                e.setEmployeeId("675b2a1c9c8e7d6a5b4c3e" + String.format("%02x", seq.getAndIncrement()));
            }
            store.put(e.getEmployeeId(), e);
            return e;
        });

        when(employeeRepository.findAll()).thenAnswer(inv -> new ArrayList<>(store.values()));

        when(employeeRepository.findById(anyString())).thenAnswer(inv ->
                Optional.ofNullable(store.get(inv.getArgument(0))));

        when(employeeRepository.existsByEmailIgnoreCase(anyString())).thenAnswer(inv -> {
            String email = inv.getArgument(0);
            return store.values().stream().anyMatch(e -> e.getEmail().equalsIgnoreCase(email));
        });

        when(employeeRepository.existsByEmailIgnoreCaseAndEmployeeIdNot(anyString(), anyString())).thenAnswer(inv -> {
            String email = inv.getArgument(0);
            String id = inv.getArgument(1);
            return store.values().stream()
                    .anyMatch(e -> e.getEmail().equalsIgnoreCase(email) && !e.getEmployeeId().equals(id));
        });

        when(employeeRepository.existsByMobileNumber(anyString())).thenAnswer(inv -> {
            String mobile = inv.getArgument(0);
            return store.values().stream().anyMatch(e -> e.getMobileNumber().equals(mobile));
        });

        when(employeeRepository.existsByMobileNumberAndEmployeeIdNot(anyString(), anyString())).thenAnswer(inv -> {
            String mobile = inv.getArgument(0);
            String id = inv.getArgument(1);
            return store.values().stream()
                    .anyMatch(e -> e.getMobileNumber().equals(mobile) && !e.getEmployeeId().equals(id));
        });

        when(employeeRepository.findByDepartmentIgnoreCase(anyString())).thenAnswer(inv -> {
            String dept = inv.getArgument(0);
            return store.values().stream()
                    .filter(e -> e.getDepartment().equalsIgnoreCase(dept))
                    .toList();
        });

        when(employeeRepository.findByEmploymentTypeIgnoreCase(anyString())).thenAnswer(inv -> {
            String type = inv.getArgument(0);
            return store.values().stream()
                    .filter(e -> e.getEmploymentType().equalsIgnoreCase(type))
                    .toList();
        });

        doAnswer(inv -> {
            Employee e = inv.getArgument(0);
            store.remove(e.getEmployeeId());
            return null;
        }).when(employeeRepository).delete(any(Employee.class));
    }

    private String validEmployeeJson(String email, String mobile, String department, String dob) {
        String joiningDate = LocalDate.now().plusDays(10).toString();
        return """
                {
                  "firstName": "Arun",
                  "lastName": "Kumar",
                  "email": "%s",
                  "mobileNumber": "%s",
                  "dateOfBirth": "%s",
                  "gender": "male",
                  "department": "%s",
                  "designation": "Software Developer",
                  "salary": 45000.00,
                  "joiningDate": "%s",
                  "employmentType": "full_time",
                  "experience": 3,
                  "skills": ["Java", "Spring Boot", "MongoDB"],
                  "pinCode": "600119",
                  "address": "Sholinganallur, Chennai, Tamil Nadu"
                }
                """.formatted(email, mobile, dob, department, joiningDate);
    }

    @Test
    void contextLoads() {
    }

    @Test
    void fullCrudAndFilterFlow() throws Exception {
        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validEmployeeJson("Arun.Kumar@gmail.com", "9876543210", "it", "1998-05-15")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.employeeId").value("675b2a1c9c8e7d6a5b4c3e01"))
                .andExpect(jsonPath("$.email").value("arun.kumar@gmail.com"))
                .andExpect(jsonPath("$.department").value("IT"))
                .andExpect(jsonPath("$.employmentType").value("FULL_TIME"));

        mockMvc.perform(get("/api/employees"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/employees/675b2a1c9c8e7d6a5b4c3e01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Arun"));

        mockMvc.perform(get("/api/employees/department/it"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/employees/type/full_time"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(put("/api/employees/675b2a1c9c8e7d6a5b4c3e01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validEmployeeJson("arun.updated@gmail.com", "9876543210", "hr", "1998-05-15")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("arun.updated@gmail.com"))
                .andExpect(jsonPath("$.department").value("HR"));

        mockMvc.perform(delete("/api/employees/675b2a1c9c8e7d6a5b4c3e01"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/employees/675b2a1c9c8e7d6a5b4c3e01"))
                .andExpect(status().isNotFound());
    }

    @Test
    void duplicateEmailOrMobileReturnsConflict() throws Exception {
        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validEmployeeJson("arun@gmail.com", "9876543210", "IT", "1998-05-15")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validEmployeeJson("arun@gmail.com", "9123456789", "IT", "1998-05-15")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email is already registered"));

        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validEmployeeJson("other@gmail.com", "9876543210", "IT", "1998-05-15")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Mobile number is already registered"));
    }

    @Test
    void invalidPayloadAndBusinessRulesReturnBadRequest() throws Exception {
        String invalidPayload = """
                {
                  "firstName": "A",
                  "lastName": "",
                  "email": "bad-email",
                  "mobileNumber": "123",
                  "dateOfBirth": "1998-05-15",
                  "gender": "MALE",
                  "department": "IT",
                  "designation": "SE",
                  "salary": 5000.00,
                  "joiningDate": "2020-01-01",
                  "employmentType": "FULL_TIME",
                  "experience": 50,
                  "skills": [],
                  "pinCode": "12",
                  "address": "short"
                }
                """;

        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation Failed"))
                .andExpect(jsonPath("$.messages.email").exists());

        String minorDob = LocalDate.now().minusYears(16).toString();
        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validEmployeeJson("minor@gmail.com", "9876543211", "IT", minorDob)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Employee must be at least 18 years old"));
    }
}
