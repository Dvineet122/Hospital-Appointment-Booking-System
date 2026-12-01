package com.example.hospital.exception;

/** 409: the request clashes with existing data (duplicate email, slot already taken, ...). */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
