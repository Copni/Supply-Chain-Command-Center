package com.example.SolvanaPharma.common;

/** The requested id does not exist. The message is shown to the user. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
