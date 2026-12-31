package uk.co.pranobkalitalabs.auth.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

/** Returns {@code 403} as {@code application/problem+json}. */
public class ProblemDetailAccessDeniedHandler implements AccessDeniedHandler {

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
            throws IOException {
        ProblemDetailResponses.write(request, response, HttpStatus.FORBIDDEN, "forbidden", "Forbidden",
                "You do not have permission to access this resource.");
    }
}
