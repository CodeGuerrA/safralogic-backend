package com.safralogic.backend.shared.sync;

import org.hibernate.exception.ConstraintViolationException;

/** Reconhece, na cadeia de causas, a violação de uma constraint única pelo nome. */
public final class ClientRequestConstraints {

    private ClientRequestConstraints() {
    }

    public static boolean violates(Throwable error, String constraintName) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve && cve.getConstraintName() != null
                    && cve.getConstraintName().toLowerCase().contains(constraintName.toLowerCase())) {
                return true;
            }
        }
        return false;
    }
}
