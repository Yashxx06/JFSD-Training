package com.training.employeemanagement;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class EmployeeManagementApplicationTests {

    @Autowired
    private MockMvc mockMvc;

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
                .andExpect(jsonPath("$.employeeId").value(1))
                .andExpect(jsonPath("$.email").value("arun.kumar@gmail.com"))
                .andExpect(jsonPath("$.department").value("IT"))
                .andExpect(jsonPath("$.employmentType").value("FULL_TIME"));

        mockMvc.perform(get("/api/employees"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/employees/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Arun"));

        mockMvc.perform(get("/api/employees/department/it"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/employees/type/full_time"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(put("/api/employees/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validEmployeeJson("arun.updated@gmail.com", "9876543210", "hr", "1998-05-15")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("arun.updated@gmail.com"))
                .andExpect(jsonPath("$.department").value("HR"));

        mockMvc.perform(delete("/api/employees/1"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/employees/1"))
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
