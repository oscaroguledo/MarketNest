package com.marketnest.identity.internal.service;

import java.util.Collection;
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

    public static class RoleAlreadyExistsException extends RuntimeException {

        public RoleAlreadyExistsException(String name) {
            super("Role already exists: " + name);
        }
    }

    public static class RoleInUseException extends RuntimeException {

        public RoleInUseException(String name) {
            super("Role " + name + " is still assigned to staff");
        }
    }

    public static class ProtectedRoleException extends RuntimeException {

        public ProtectedRoleException(String name) {
            super("Role " + name + " can't be changed or deleted");
        }
    }

    public static class UnknownPermissionsException extends RuntimeException {

        public UnknownPermissionsException(Collection<String> codes) {
            super("Unknown permissions: " + String.join(", ", codes));
        }
    }
}
