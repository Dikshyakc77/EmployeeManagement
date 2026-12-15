package com.example.employeemanagement.validation;

import com.example.employeemanagement.exception.InvalidSortFieldException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.TreeSet;

/**
 * Prevents clients from sorting by arbitrary or non-existent entity properties,
 * which would otherwise surface as a PropertyReferenceException.
 */
@Component
public class SortValidator {

    private static final Set<String> ALLOWED_SORT_FIELDS = new TreeSet<>(Set.of(
            "id", "firstName", "lastName", "email", "department",
            "jobTitle", "salary", "dateOfJoining", "status", "createdAt", "updatedAt"
    ));

    public void validate(Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new InvalidSortFieldException(order.getProperty(), ALLOWED_SORT_FIELDS);
            }
        }
    }
}
