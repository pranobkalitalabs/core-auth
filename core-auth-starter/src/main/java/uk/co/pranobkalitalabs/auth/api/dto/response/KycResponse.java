package uk.co.pranobkalitalabs.auth.api.dto.response;

import java.time.Instant;
import uk.co.pranobkalitalabs.auth.domain.enums.KycStatus;

/**
 * Result of the automated KYC check.
 *
 * @param reason rejection reason, {@code null} when verified
 */
public record KycResponse(KycStatus kycStatus, Instant kycVerifiedAt, String reason) {
}
