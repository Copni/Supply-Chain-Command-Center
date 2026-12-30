package com.example.SolvanaPharma.common;

import com.example.SolvanaPharma.common.ApiError.FieldError;

import java.util.List;

/** 400: some fields of the request are missing or invalid. */
public class ValidationException extends RuntimeException {
    private final List<FieldError> fieldErrors;

    public ValidationException(List<FieldError> fieldErrors) {
        super("Some fields are missing or invalid.");
        this.fieldErrors = List.copyOf(fieldErrors);
    }

    public List<FieldError> getFieldErrors() {
        return fieldErrors;
    }
}
