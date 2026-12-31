package uk.co.pranobkalitalabs.auth.domain.exception;

import org.springframework.http.HttpStatus;

/** 422 – the KYC submission is syntactically valid but cannot be processed (e.g. missing profile data). */
public class KycValidationException extends CoreAuthException {

    public KycValidationException(String detail) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "kyc-unprocessable", "KYC submission cannot be processed", detail);
    }
}
