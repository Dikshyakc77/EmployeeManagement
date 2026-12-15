package com.example.employeemanagement.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class EmployeeStatisticsResponse {

    private final Long totalEmployees;
    private final Long activeEmployees;
    private final Long inactiveEmployees;
    private final Long employeesOnLeave;

    public Long totalEmployees() {
        return totalEmployees;
    }

    public Long activeEmployees() {
        return activeEmployees;
    }

    public Long inactiveEmployees() {
        return inactiveEmployees;
    }

    public Long employeesOnLeave() {
        return employeesOnLeave;
    }
}
