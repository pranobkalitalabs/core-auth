package uk.co.pranobkalitalabs.auth.security;

import java.util.List;

/** Paths that core-auth always leaves open. Extend them with {@code core-auth.public-paths}. */
public final class CoreAuthSecurityPaths {

    public static final List<String> DEFAULT_PUBLIC_PATHS = List.of(
            "/v1/auth/register",
            "/v1/auth/login",
            "/v1/auth/username-available",
            "/oauth2/authorization/**",
            "/login/oauth2/code/**",
            "/error");

    private CoreAuthSecurityPaths() {
    }
}
