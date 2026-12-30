package com.example.SolvanaPharma.common;

import java.time.LocalDateTime;
import java.util.List;

/** Error body shared by the whole API. The message is shown to the user. */
public record ApiError(
        LocalDateTime timestamp,
        int status,
        String error,
        String code,
        String message,
        String path,
        List<FieldError> fieldErrors
) {
    public record FieldError(String field, String message) {
    }
}
