package com.example.employeemanagement.service;

import com.example.employeemanagement.dto.request.CreateEmployeeRequest;
import com.example.employeemanagement.dto.request.EmployeeFilterCriteria;
import com.example.employeemanagement.dto.request.UpdateEmployeeRequest;
import com.example.employeemanagement.dto.response.EmployeeResponse;
import com.example.employeemanagement.dto.response.EmployeeStatisticsResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface EmployeeService {

    EmployeeResponse create(CreateEmployeeRequest request);

    EmployeeResponse getById(Long id);

    EmployeeStatisticsResponse getStatistics();

    Page<EmployeeResponse> getAll(EmployeeFilterCriteria criteria, Pageable pageable);

    Page<EmployeeResponse> search(String keyword, Pageable pageable);

    EmployeeResponse update(Long id, UpdateEmployeeRequest request);

    void delete(Long id);
}
