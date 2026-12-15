package com.example.employeemanagement.exception;

import java.util.Set;

public class InvalidSortFieldException extends RuntimeException {

    public InvalidSortFieldException(String field, Set<String> allowedFields) {
        super("Invalid sort field '" + field + "'. Allowed fields: " + String.join(", ", allowedFields));
    }
}
