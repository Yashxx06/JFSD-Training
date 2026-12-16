package com.training.employeemanagement.service;

import com.training.employeemanagement.dto.EmployeeRequest;
import com.training.employeemanagement.dto.EmployeeResponse;
import com.training.employeemanagement.exception.DuplicateEmployeeException;
import com.training.employeemanagement.exception.ResourceNotFoundException;
import com.training.employeemanagement.model.Employee;
import com.training.employeemanagement.repository.EmployeeRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;

    private static final Set<String> DEPARTMENTS = Set.of(
            "IT", "HR", "FINANCE", "MARKETING", "SALES", "OPERATIONS"
    );
    private static final Set<String> GENDERS = Set.of("MALE", "FEMALE", "OTHER");
    private static final Set<String> TYPES = Set.of("FULL_TIME", "PART_TIME", "CONTRACT");

    public EmployeeService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    public EmployeeResponse createEmployee(EmployeeRequest request) {
        validateBusinessRules(request);
        checkDuplicates(request, null);

        Employee employee = new Employee(
                request.getFirstName().trim(),
                request.getLastName().trim(),
                normalize(request.getEmail()),
                request.getMobileNumber(),
                request.getDateOfBirth(),
                upper(request.getGender()),
                upper(request.getDepartment()),
                request.getDesignation().trim(),
                request.getSalary(),
                request.getJoiningDate(),
                upper(request.getEmploymentType()),
                request.getExperience(),
                List.copyOf(request.getSkills()),
                request.getPinCode(),
                request.getAddress().trim()
        );

        return toResponse(employeeRepository.save(employee));
    }

    public List<EmployeeResponse> getAllEmployees() {
        return employeeRepository.findAll().stream().map(this::toResponse).toList();
    }

    public EmployeeResponse getEmployeeById(String id) {
        return toResponse(findEmployee(id));
    }

    public EmployeeResponse updateEmployee(String id, EmployeeRequest request) {
        Employee employee = findEmployee(id);
        validateBusinessRules(request);
        checkDuplicates(request, id);

        employee.setFirstName(request.getFirstName().trim());
        employee.setLastName(request.getLastName().trim());
        employee.setEmail(normalize(request.getEmail()));
        employee.setMobileNumber(request.getMobileNumber());
        employee.setDateOfBirth(request.getDateOfBirth());
        employee.setGender(upper(request.getGender()));
        employee.setDepartment(upper(request.getDepartment()));
        employee.setDesignation(request.getDesignation().trim());
        employee.setSalary(request.getSalary());
        employee.setJoiningDate(request.getJoiningDate());
        employee.setEmploymentType(upper(request.getEmploymentType()));
        employee.setExperience(request.getExperience());
        employee.setSkills(List.copyOf(request.getSkills()));
        employee.setPinCode(request.getPinCode());
        employee.setAddress(request.getAddress().trim());

        return toResponse(employeeRepository.save(employee));
    }

    public void deleteEmployee(String id) {
        employeeRepository.delete(findEmployee(id));
    }

    public List<EmployeeResponse> getByDepartment(String department) {
        String dept = upper(department);
        if (!DEPARTMENTS.contains(dept)) {
            throw new IllegalArgumentException("Invalid department. Allowed: " + DEPARTMENTS);
        }
        return employeeRepository.findByDepartmentIgnoreCase(dept).stream()
                .map(this::toResponse)
                .toList();
    }

    public List<EmployeeResponse> getByType(String type) {
        String empType = upper(type);
        if (!TYPES.contains(empType)) {
            throw new IllegalArgumentException("Employment type must be FULL_TIME, PART_TIME or CONTRACT");
        }
        return employeeRepository.findByEmploymentTypeIgnoreCase(empType).stream()
                .map(this::toResponse)
                .toList();
    }

    private Employee findEmployee(String id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + id));
    }

    private void validateBusinessRules(EmployeeRequest request) {
        if (!GENDERS.contains(upper(request.getGender()))) {
            throw new IllegalArgumentException("Gender must be MALE, FEMALE or OTHER");
        }
        if (!DEPARTMENTS.contains(upper(request.getDepartment()))) {
            throw new IllegalArgumentException("Invalid department. Allowed: " + DEPARTMENTS);
        }
        if (!TYPES.contains(upper(request.getEmploymentType()))) {
            throw new IllegalArgumentException("Employment type must be FULL_TIME, PART_TIME or CONTRACT");
        }
        int age = Period.between(request.getDateOfBirth(), LocalDate.now()).getYears();
        if (age < 18) {
            throw new IllegalArgumentException("Employee must be at least 18 years old");
        }
    }

    private void checkDuplicates(EmployeeRequest request, String currentId) {
        String email = normalize(request.getEmail());
        boolean emailExists = currentId == null
                ? employeeRepository.existsByEmailIgnoreCase(email)
                : employeeRepository.existsByEmailIgnoreCaseAndEmployeeIdNot(email, currentId);
        if (emailExists) {
            throw new DuplicateEmployeeException("Email is already registered");
        }

        boolean mobileExists = currentId == null
                ? employeeRepository.existsByMobileNumber(request.getMobileNumber())
                : employeeRepository.existsByMobileNumberAndEmployeeIdNot(request.getMobileNumber(), currentId);
        if (mobileExists) {
            throw new DuplicateEmployeeException("Mobile number is already registered");
        }
    }

    private String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private String upper(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private EmployeeResponse toResponse(Employee employee) {
        return new EmployeeResponse(
                employee.getEmployeeId(),
                employee.getFirstName(),
                employee.getLastName(),
                employee.getEmail(),
                employee.getMobileNumber(),
                employee.getDateOfBirth(),
                employee.getGender(),
                employee.getDepartment(),
                employee.getDesignation(),
                employee.getSalary(),
                employee.getJoiningDate(),
                employee.getEmploymentType(),
                employee.getExperience(),
                employee.getSkills(),
                employee.getPinCode(),
                employee.getAddress()
        );
    }
}
