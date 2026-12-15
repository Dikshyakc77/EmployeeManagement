package com.example.employeemanagement.dto.response;

import com.example.employeemanagement.entity.EmployeeStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
public class EmployeeResponse {

    private final Long id;
    private final String firstName;
    private final String lastName;
    private final String email;
    private final String phoneNumber;
    private final String department;
    private final String jobTitle;
    private final BigDecimal salary;
    private final LocalDate dateOfJoining;
    private final EmployeeStatus status;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public Long id() {
        return id;
    }

    public String firstName() {
        return firstName;
    }

    public String lastName() {
        return lastName;
    }

    public String email() {
        return email;
    }

    public String phoneNumber() {
        return phoneNumber;
    }

    public String department() {
        return department;
    }

    public String jobTitle() {
        return jobTitle;
    }

    public BigDecimal salary() {
        return salary;
    }

    public LocalDate dateOfJoining() {
        return dateOfJoining;
    }

    public EmployeeStatus status() {
        return status;
    }

    public LocalDateTime createdAt() {
        return createdAt;
    }

    public LocalDateTime updatedAt() {
        return updatedAt;
    }
}