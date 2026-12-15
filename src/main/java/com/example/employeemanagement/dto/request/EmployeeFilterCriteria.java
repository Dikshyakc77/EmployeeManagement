package com.example.employeemanagement.dto.request;

import com.example.employeemanagement.entity.EmployeeStatus;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Builder
public class EmployeeFilterCriteria {

    private final String keyword;
    private final String department;
    private final String jobTitle;
    private final EmployeeStatus status;
    private final BigDecimal minSalary;
    private final BigDecimal maxSalary;
    private final LocalDate startDate;
    private final LocalDate endDate;
}
