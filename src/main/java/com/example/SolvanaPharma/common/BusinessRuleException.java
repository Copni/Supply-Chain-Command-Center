package com.example.SolvanaPharma.common;

/** 422: the request is valid but breaks a business rule. The message is shown to the user. */
public class BusinessRuleException extends RuntimeException {
    private final String code;

    public BusinessRuleException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
