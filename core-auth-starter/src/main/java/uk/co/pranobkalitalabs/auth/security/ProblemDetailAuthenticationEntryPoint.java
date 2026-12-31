package uk.co.pranobkalitalabs.auth.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

/** Returns {@code 401} as {@code application/problem+json} with a {@code WWW-Authenticate: Bearer} header. */
public class ProblemDetailAuthenticationEntryPoint implements AuthenticationEntryPoint {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
            throws IOException {
        boolean invalidToken = ex instanceof OAuth2AuthenticationException;
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE,
                invalidToken ? "Bearer error=\"invalid_token\"" : "Bearer");
        ProblemDetailResponses.write(request, response, HttpStatus.UNAUTHORIZED,
                invalidToken ? "invalid-token" : "unauthorized",
                "Unauthorized",
                invalidToken
                        ? "The bearer token is invalid or has expired."
                        : "Full authentication is required to access this resource.");
    }
}
