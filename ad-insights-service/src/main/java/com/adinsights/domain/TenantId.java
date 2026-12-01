package com.adinsights.domain;

import java.util.regex.Pattern;

/** Comes from our own auth layer, so a bad value is a bug (IllegalArgumentException), not a client error. */
public record TenantId(String value) {

    private static final Pattern VALID = Pattern.compile("[a-z0-9][a-z0-9-]{0,62}");

    public TenantId {
        if (value == null || !VALID.matcher(value).matches()) {
            throw new IllegalArgumentException("invalid tenant id");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
