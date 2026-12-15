package com.example.employeemanagement.specification;

import com.example.employeemanagement.dto.request.EmployeeFilterCriteria;
import com.example.employeemanagement.entity.Employee;
import org.springframework.data.jpa.domain.Specification;

import javax.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class EmployeeSpecification {

    private EmployeeSpecification() {
    }

    public static Specification<Employee> build(EmployeeFilterCriteria criteria) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            String keyword = normalize(criteria.getKeyword());
            if (keyword != null) {
                String pattern = "%" + keyword.toLowerCase(Locale.ROOT) + "%";
                Predicate firstNameMatch = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("firstName")), pattern);
                Predicate lastNameMatch = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("lastName")), pattern);
                Predicate fullNameMatch = criteriaBuilder.like(
                        criteriaBuilder.lower(criteriaBuilder.concat(
                                criteriaBuilder.concat(root.get("firstName"), " "),
                                root.get("lastName"))),
                        pattern);
                Predicate emailMatch = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("email")), pattern);
                predicates.add(criteriaBuilder.or(firstNameMatch, lastNameMatch, fullNameMatch, emailMatch));
            }

            String department = normalize(criteria.getDepartment());
            if (department != null) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("department")),
                        "%" + department.toLowerCase(Locale.ROOT) + "%"));
            }

            String jobTitle = normalize(criteria.getJobTitle());
            if (jobTitle != null) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("jobTitle")),
                        "%" + jobTitle.toLowerCase(Locale.ROOT) + "%"));
            }

            if (criteria.getStatus() != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), criteria.getStatus()));
            }

            if (criteria.getMinSalary() != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("salary"), criteria.getMinSalary()));
            }

            if (criteria.getMaxSalary() != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("salary"), criteria.getMaxSalary()));
            }

            if (criteria.getStartDate() != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(
                        root.get("dateOfJoining"), criteria.getStartDate()));
            }

            if (criteria.getEndDate() != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(
                        root.get("dateOfJoining"), criteria.getEndDate()));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
