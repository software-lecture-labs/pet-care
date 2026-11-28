package com.petcare.exception;

public class VaccinationNotFoundException extends RuntimeException {

    public VaccinationNotFoundException(String message) {
        super(message);
    }
}
