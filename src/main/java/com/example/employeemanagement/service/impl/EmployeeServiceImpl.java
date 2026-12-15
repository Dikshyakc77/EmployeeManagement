package com.example.employeemanagement.service.impl;

import com.example.employeemanagement.dto.request.CreateEmployeeRequest;
import com.example.employeemanagement.dto.request.EmployeeFilterCriteria;
import com.example.employeemanagement.dto.request.UpdateEmployeeRequest;
import com.example.employeemanagement.dto.response.EmployeeResponse;
import com.example.employeemanagement.dto.response.EmployeeStatisticsResponse;
import com.example.employeemanagement.entity.Employee;
import com.example.employeemanagement.entity.EmployeeStatus;
import com.example.employeemanagement.exception.DuplicateEmailException;
import com.example.employeemanagement.exception.EmployeeNotFoundException;
import com.example.employeemanagement.exception.InvalidFilterException;
import com.example.employeemanagement.mapper.EmployeeMapper;
import com.example.employeemanagement.repository.EmployeeRepository;
import com.example.employeemanagement.service.EmployeeService;
import com.example.employeemanagement.specification.EmployeeSpecification;
import com.example.employeemanagement.validation.SortValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class EmployeeServiceImpl implements EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final EmployeeMapper employeeMapper;
    private final SortValidator sortValidator;

    @Override
    @Transactional
    public EmployeeResponse create(CreateEmployeeRequest request) {
        String email = normalizeEmail(request.getEmail());
        if (employeeRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateEmailException(email);
        }

        Employee employee = employeeMapper.toEntity(request);
        employee.setEmail(email);
        if (employee.getStatus() == null) {
            employee.setStatus(EmployeeStatus.ACTIVE);
        }
        if (employee.getDateOfJoining() == null) {
    employee.setDateOfJoining(LocalDate.now());
}

        Employee saved = employeeRepository.saveAndFlush(employee);
        log.info("Created employee with id={}", saved.getId());
        return employeeMapper.toResponse(saved);
    }

    @Override
    public EmployeeResponse getById(Long id) {
        log.debug("Fetching employee with id={}", id);
        return employeeMapper.toResponse(findEmployee(id));
    }

    @Override
    public EmployeeStatisticsResponse getStatistics() {
        return employeeRepository.getStatistics(
                EmployeeStatus.ACTIVE,
                EmployeeStatus.INACTIVE,
                EmployeeStatus.ON_LEAVE);
    }

    @Override
    public Page<EmployeeResponse> getAll(EmployeeFilterCriteria criteria, Pageable pageable) {
        sortValidator.validate(pageable);
        validateFilterCriteria(criteria);
        Specification<Employee> specification = EmployeeSpecification.build(criteria);
        return employeeRepository.findAll(specification, pageable).map(employeeMapper::toResponse);
    }

    @Override
    public Page<EmployeeResponse> search(String keyword, Pageable pageable) {
        sortValidator.validate(pageable);
        String normalizedKeyword = keyword.trim();
        return employeeRepository.searchByKeyword(normalizedKeyword, pageable)
                .map(employeeMapper::toResponse);
    }

    private void validateFilterCriteria(EmployeeFilterCriteria criteria) {
        if (criteria == null) {
            return;
        }
        BigDecimal minSalary = criteria.getMinSalary();
        BigDecimal maxSalary = criteria.getMaxSalary();
        if (minSalary != null && maxSalary != null && minSalary.compareTo(maxSalary) > 0) {
            throw new InvalidFilterException("minSalary must not exceed maxSalary");
        }

        LocalDate startDate = criteria.getStartDate();
        LocalDate endDate = criteria.getEndDate();
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new InvalidFilterException("startDate must not be after endDate");
        }
    }

    @Override
    @Transactional
    public EmployeeResponse update(Long id, UpdateEmployeeRequest request) {
        Employee employee = findEmployee(id);
        String email = normalizeEmail(request.getEmail());
        if (!email.equalsIgnoreCase(employee.getEmail())
                && employeeRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateEmailException(email);
        }

        employeeMapper.updateEntity(request, employee);
        employee.setEmail(email);

        Employee saved = employeeRepository.saveAndFlush(employee);
        log.info("Updated employee with id={}", saved.getId());
        return employeeMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Employee employee = findEmployee(id);
        employeeRepository.delete(employee);
        log.info("Deleted employee with id={}", id);
    }

    private Employee findEmployee(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new EmployeeNotFoundException(id));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
