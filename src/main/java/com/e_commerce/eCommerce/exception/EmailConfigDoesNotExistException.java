package com.e_commerce.eCommerce.exception;

public class EmailConfigDoesNotExistException extends RuntimeException {

    public EmailConfigDoesNotExistException(String message) {
        super(message);
    }
}