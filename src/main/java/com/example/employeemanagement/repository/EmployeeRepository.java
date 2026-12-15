package com.example.employeemanagement.repository;

import com.example.employeemanagement.dto.response.EmployeeStatisticsResponse;
import com.example.employeemanagement.entity.Employee;
import com.example.employeemanagement.entity.EmployeeStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmployeeRepository extends JpaRepository<Employee, Long>, JpaSpecificationExecutor<Employee> {

    boolean existsByEmailIgnoreCase(String email);

    @Query("SELECT new com.example.employeemanagement.dto.response.EmployeeStatisticsResponse("
            + "COUNT(e), "
            + "COUNT(CASE WHEN e.status = :activeStatus THEN e.id ELSE NULL END), "
            + "COUNT(CASE WHEN e.status = :inactiveStatus THEN e.id ELSE NULL END), "
            + "COUNT(CASE WHEN e.status = :onLeaveStatus THEN e.id ELSE NULL END)) "
            + "FROM Employee e")
    EmployeeStatisticsResponse getStatistics(
            @Param("activeStatus") EmployeeStatus activeStatus,
            @Param("inactiveStatus") EmployeeStatus inactiveStatus,
            @Param("onLeaveStatus") EmployeeStatus onLeaveStatus);

    @Query("SELECT e FROM Employee e "
            + "WHERE LOWER(e.firstName) LIKE LOWER(CONCAT('%', :keyword, '%')) "
            + "OR LOWER(e.lastName) LIKE LOWER(CONCAT('%', :keyword, '%')) "
            + "OR LOWER(CONCAT(e.firstName, ' ', e.lastName)) LIKE LOWER(CONCAT('%', :keyword, '%')) "
            + "OR LOWER(e.email) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    Page<Employee> searchByKeyword(@Param("keyword") String keyword, Pageable pageable);
}