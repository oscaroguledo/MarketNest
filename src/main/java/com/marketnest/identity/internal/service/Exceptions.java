package com.marketnest.identity.internal.service;

import java.util.UUID;

public final class Exceptions {

    private Exceptions() {
    }

    public static class NotFoundException extends RuntimeException {

        public NotFoundException(String what, UUID id) {
            super(what + " " + id + " not found");
        }
    }

    public static class EmailAlreadyUsedException extends RuntimeException {

        public EmailAlreadyUsedException(String email) {
            super("Email already in use: " + email);
        }
    }

    public static class InvalidPasswordException extends RuntimeException {

        public InvalidPasswordException() {
            super("Current password is wrong");
        }
    }
}
