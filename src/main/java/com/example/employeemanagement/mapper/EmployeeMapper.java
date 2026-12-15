package com.example.employeemanagement.mapper;

import com.example.employeemanagement.dto.request.CreateEmployeeRequest;
import com.example.employeemanagement.dto.request.UpdateEmployeeRequest;
import com.example.employeemanagement.dto.response.EmployeeResponse;
import com.example.employeemanagement.entity.Employee;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

@Component
public class EmployeeMapper {

    public Employee toEntity(CreateEmployeeRequest request) {
        Employee employee = new Employee();
        applyCommonFields(employee, request.getFirstName(), request.getLastName(), request.getEmail(),
                request.getPhoneNumber(), request.getDepartment(), request.getJobTitle(), request.getSalary(),
                request.getDateOfJoining());
        employee.setStatus(request.getStatus());
        return employee;
    }

   public void updateEntity(UpdateEmployeeRequest request, Employee employee) {
    LocalDate existingDate = employee.getDateOfJoining();
    applyCommonFields(employee, request.getFirstName(), request.getLastName(), request.getEmail(),
            request.getPhoneNumber(), request.getDepartment(), request.getJobTitle(), request.getSalary(),
            request.getDateOfJoining());
    if (request.getDateOfJoining() == null) {
        employee.setDateOfJoining(existingDate);
    }
    if (request.getStatus() != null) {
        employee.setStatus(request.getStatus());
    }
}

    public EmployeeResponse toResponse(Employee employee) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getFirstName(),
                employee.getLastName(),
                employee.getEmail(),
                employee.getPhoneNumber(),
                employee.getDepartment(),
                employee.getJobTitle(),
                employee.getSalary(),
                employee.getDateOfJoining(),
                employee.getStatus(),
                employee.getCreatedAt(),
                employee.getUpdatedAt()
        );
    }

    private void applyCommonFields(Employee employee,
                                   String firstName,
                                   String lastName,
                                   String email,
                                   String phoneNumber,
                                   String department,
                                   String jobTitle,
                                   BigDecimal salary,
                                   LocalDate dateOfJoining) {
        employee.setFirstName(firstName);
        employee.setLastName(lastName);
        employee.setEmail(email);
        employee.setPhoneNumber(phoneNumber);
        employee.setDepartment(department);
        employee.setJobTitle(jobTitle);
        employee.setSalary(salary);
        employee.setDateOfJoining(dateOfJoining);
    }
}
