package uk.co.pranobkalitalabs.authserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Standalone core-auth server. All behaviour comes from {@code core-auth-starter}; this class only boots it.
 */
@SpringBootApplication
public class CoreAuthServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(CoreAuthServerApplication.class, args);
    }
}
