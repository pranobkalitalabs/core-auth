package uk.co.pranobkalitalabs.auth.domain.exception;

import org.springframework.http.HttpStatus;

/** 409 – the request conflicts with the current KYC state (already decided, or identity locked). */
public class KycStateConflictException extends CoreAuthException {

    public KycStateConflictException(String detail) {
        super(HttpStatus.CONFLICT, "kyc-state-conflict", "KYC state conflict", detail);
    }
}
