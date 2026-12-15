package com.example.employeemanagement.controller;

import com.example.employeemanagement.dto.request.CreateEmployeeRequest;
import com.example.employeemanagement.dto.request.EmployeeFilterCriteria;
import com.example.employeemanagement.dto.request.UpdateEmployeeRequest;
import com.example.employeemanagement.dto.response.ApiResponse;
import com.example.employeemanagement.dto.response.EmployeeResponse;
import com.example.employeemanagement.dto.response.EmployeeStatisticsResponse;
import com.example.employeemanagement.dto.response.PageResponse;
import com.example.employeemanagement.entity.EmployeeStatus;
import com.example.employeemanagement.exception.InvalidFilterException;
import com.example.employeemanagement.service.EmployeeService;
import javax.validation.Valid;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

@RestController
@RequestMapping("/api/v1/employees")
@RequiredArgsConstructor
@Validated
public class EmployeeController {

    private final EmployeeService employeeService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<EmployeeResponse> create(@Valid @RequestBody CreateEmployeeRequest request) {
        return ApiResponse.success("Employee created successfully", employeeService.create(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<EmployeeResponse> getById(@PathVariable @Positive Long id) {
        return ApiResponse.success("Employee retrieved successfully", employeeService.getById(id));
    }

    @GetMapping("/statistics")
    public ApiResponse<EmployeeStatisticsResponse> getStatistics() {
        return ApiResponse.success("Employee statistics retrieved successfully",
                employeeService.getStatistics());
    }

    @GetMapping
    public ApiResponse<PageResponse<EmployeeResponse>> getAll(
            @RequestParam(required = false) @Size(max = 100, message = "Keyword must not exceed 100 characters") String keyword,
            @RequestParam(required = false) @Size(max = 100, message = "Department must not exceed 100 characters") String department,
            @RequestParam(required = false) @Size(max = 100, message = "Job title must not exceed 100 characters") String jobTitle,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String minSalary,
            @RequestParam(required = false) String maxSalary,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {

        EmployeeFilterCriteria criteria = EmployeeFilterCriteria.builder()
                .keyword(trimToNull(keyword))
                .department(trimToNull(department))
                .jobTitle(trimToNull(jobTitle))
                .status(parseStatus(status))
                .minSalary(parseSalary(minSalary, "minSalary"))
                .maxSalary(parseSalary(maxSalary, "maxSalary"))
                .startDate(parseDate(startDate, "startDate"))
                .endDate(parseDate(endDate, "endDate"))
                .build();

        return ApiResponse.success("Employees retrieved successfully",
                PageResponse.from(employeeService.getAll(criteria, pageable)));
    }

    @GetMapping("/search")
    public ApiResponse<PageResponse<EmployeeResponse>> search(
            @RequestParam @NotBlank @Size(max = 100) String keyword,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return ApiResponse.success("Search completed successfully",
                PageResponse.from(employeeService.search(keyword, pageable)));
    }

    @PutMapping("/{id}")
    public ApiResponse<EmployeeResponse> update(@PathVariable @Positive Long id,
                                                @Valid @RequestBody UpdateEmployeeRequest request) {
        return ApiResponse.success("Employee updated successfully", employeeService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable @Positive Long id) {
        employeeService.delete(id);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private EmployeeStatus parseStatus(String status) {
        String normalized = trimToNull(status);
        if (normalized == null) {
            return null;
        }
        try {
            return EmployeeStatus.valueOf(normalized.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidFilterException("Invalid value for parameter 'status': " + status);
        }
    }

    private BigDecimal parseSalary(String value, String parameterName) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return null;
        }
        try {
            BigDecimal salary = new BigDecimal(normalized);
            if (salary.compareTo(BigDecimal.ZERO) < 0) {
                throw new InvalidFilterException("Invalid value for parameter '" + parameterName
                        + "': must be greater than or equal to 0");
            }
            return salary;
        } catch (NumberFormatException ex) {
            throw new InvalidFilterException("Invalid value for parameter '" + parameterName + "': " + value);
        }
    }

    private LocalDate parseDate(String value, String parameterName) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return null;
        }
        try {
            return LocalDate.parse(normalized);
        } catch (Exception ex) {
            throw new InvalidFilterException("Invalid value for parameter '" + parameterName
                    + "': expected ISO date (yyyy-MM-dd)");
        }
    }
}
