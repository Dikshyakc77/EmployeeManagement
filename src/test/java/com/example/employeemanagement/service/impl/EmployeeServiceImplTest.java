package com.example.employeemanagement.service.impl;

import com.example.employeemanagement.dto.request.CreateEmployeeRequest;
import com.example.employeemanagement.dto.request.UpdateEmployeeRequest;
import com.example.employeemanagement.dto.response.EmployeeResponse;
import com.example.employeemanagement.entity.Employee;
import com.example.employeemanagement.entity.EmployeeStatus;
import com.example.employeemanagement.exception.DuplicateEmailException;
import com.example.employeemanagement.exception.EmployeeNotFoundException;
import com.example.employeemanagement.exception.InvalidSortFieldException;
import com.example.employeemanagement.mapper.EmployeeMapper;
import com.example.employeemanagement.repository.EmployeeRepository;
import com.example.employeemanagement.validation.SortValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceImplTest {

    @Mock
    private EmployeeRepository employeeRepository;

    private final EmployeeMapper employeeMapper = new EmployeeMapper();
    private final SortValidator sortValidator = new SortValidator();
    private EmployeeServiceImpl employeeService;

    @BeforeEach
    void setUp() {
        employeeService = new EmployeeServiceImpl(employeeRepository, employeeMapper, sortValidator);
    }

    @Test
    void createEmployee_normalizesEmailAndDefaultsStatusToActive() {
        CreateEmployeeRequest request = createRequest("  Jane.Doe@Example.com ");
        when(employeeRepository.existsByEmailIgnoreCase("jane.doe@example.com")).thenReturn(false);
        when(employeeRepository.saveAndFlush(any(Employee.class))).thenAnswer(invocation -> {
            Employee employee = invocation.getArgument(0);
            ReflectionTestUtils.setField(employee, "id", 1L);
            return employee;
        });

        EmployeeResponse response = employeeService.create(request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.email()).isEqualTo("jane.doe@example.com");
        assertThat(response.status()).isEqualTo(EmployeeStatus.ACTIVE);
    }

    @Test
    void createEmployee_withExistingEmail_throwsDuplicateEmailException() {
        CreateEmployeeRequest request = createRequest("jane.doe@example.com");
        when(employeeRepository.existsByEmailIgnoreCase("jane.doe@example.com")).thenReturn(true);

        assertThatThrownBy(() -> employeeService.create(request))
                .isInstanceOf(DuplicateEmailException.class)
                .hasMessageContaining("jane.doe@example.com");

        verify(employeeRepository, never()).saveAndFlush(any(Employee.class));
    }

    @Test
    void getEmployeeById_whenMissing_throwsEmployeeNotFoundException() {
        when(employeeRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> employeeService.getById(42L))
                .isInstanceOf(EmployeeNotFoundException.class)
                .hasMessage("Employee not found with id: 42");
    }

    @Test
    void updateEmployee_appliesChangesAndPreservesStatusWhenOmitted() {
        Employee existing = employeeMapper.toEntity(createRequest("jane.doe@example.com"));
        ReflectionTestUtils.setField(existing, "id", 7L);
        existing.setStatus(EmployeeStatus.ON_LEAVE);
        when(employeeRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(employeeRepository.existsByEmailIgnoreCase("janet.doe@example.com")).thenReturn(false);
        when(employeeRepository.saveAndFlush(any(Employee.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateEmployeeRequest update = updateRequest("Janet", "Doe", "Janet.Doe@Example.com");
        update.setStatus(null);

        EmployeeResponse response = employeeService.update(7L, update);

        assertThat(response.firstName()).isEqualTo("Janet");
        assertThat(response.email()).isEqualTo("janet.doe@example.com");
        assertThat(response.status()).isEqualTo(EmployeeStatus.ON_LEAVE);
    }

    @Test
    void deleteEmployee_whenMissing_throwsEmployeeNotFoundException() {
        when(employeeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> employeeService.delete(99L))
                .isInstanceOf(EmployeeNotFoundException.class);

        verify(employeeRepository, never()).delete(any(Employee.class));
    }

    @Test
    void getAllEmployees_withUnsupportedSortField_throwsInvalidSortFieldException() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("password"));

        assertThatThrownBy(() -> employeeService.getAll(null, pageable))
                .isInstanceOf(InvalidSortFieldException.class)
                .hasMessageContaining("password");
    }

    @Test
    void getAllEmployees_withReversedSalaryRange_throwsInvalidFilterException() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("id"));
        com.example.employeemanagement.dto.request.EmployeeFilterCriteria criteria =
                com.example.employeemanagement.dto.request.EmployeeFilterCriteria.builder()
                        .minSalary(new BigDecimal("90000"))
                        .maxSalary(new BigDecimal("50000"))
                        .build();

        assertThatThrownBy(() -> employeeService.getAll(criteria, pageable))
                .isInstanceOf(com.example.employeemanagement.exception.InvalidFilterException.class)
                .hasMessageContaining("minSalary must not exceed maxSalary");
    }

    @Test
    void getAllEmployees_withReversedDateRange_throwsInvalidFilterException() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("id"));
        com.example.employeemanagement.dto.request.EmployeeFilterCriteria criteria =
                com.example.employeemanagement.dto.request.EmployeeFilterCriteria.builder()
                        .startDate(LocalDate.of(2025, 5, 1))
                        .endDate(LocalDate.of(2025, 1, 1))
                        .build();

        assertThatThrownBy(() -> employeeService.getAll(criteria, pageable))
                .isInstanceOf(com.example.employeemanagement.exception.InvalidFilterException.class)
                .hasMessageContaining("startDate must not be after endDate");
    }

    private CreateEmployeeRequest createRequest(String email) {
        CreateEmployeeRequest request = new CreateEmployeeRequest();
        request.setFirstName("Jane");
        request.setLastName("Doe");
        request.setEmail(email);
        request.setPhoneNumber("+1-555-0100");
        request.setDepartment("Engineering");
        request.setJobTitle("Developer");
        request.setSalary(new BigDecimal("85000.00"));
        request.setDateOfJoining(LocalDate.of(2025, 1, 15));
        return request;
    }

    private UpdateEmployeeRequest updateRequest(String firstName, String lastName, String email) {
        UpdateEmployeeRequest request = new UpdateEmployeeRequest();
        request.setFirstName(firstName);
        request.setLastName(lastName);
        request.setEmail(email);
        request.setPhoneNumber("+1-555-0100");
        request.setDepartment("Engineering");
        request.setJobTitle("Senior Developer");
        request.setSalary(new BigDecimal("95000.00"));
        request.setDateOfJoining(LocalDate.of(2025, 1, 15));
        return request;
    }
}
