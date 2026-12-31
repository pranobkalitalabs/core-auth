package uk.co.pranobkalitalabs.auth.domain.enums;

/** Coarse-grained role, exposed in the JWT {@code roles} claim and mapped to {@code ROLE_*} authorities. */
public enum Role {
    USER,
    ADMIN
}
