package uk.co.pranobkalitalabs.auth.domain.event;

import java.time.Instant;
import java.util.UUID;
import uk.co.pranobkalitalabs.auth.domain.enums.KycStatus;

/**
 * Published whenever the automated KYC check moves a user out of {@code UNVERIFIED}.
 *
 * <p>Typical use: a ledger service opening an account once {@link #isVerified()} is {@code true}.
 */
public class KycStatusChangedEvent extends CoreAuthEvent {

    private final KycStatus previousStatus;
    private final KycStatus newStatus;
    private final String reason;

    public KycStatusChangedEvent(Object source, UUID userId, String email, KycStatus previousStatus,
                                 KycStatus newStatus, String reason, Instant occurredAt) {
        super(source, userId, email, occurredAt);
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.reason = reason;
    }

    public KycStatus getPreviousStatus() {
        return previousStatus;
    }

    public KycStatus getNewStatus() {
        return newStatus;
    }

    /** Human-readable rejection reason; {@code null} when verified. */
    public String getReason() {
        return reason;
    }

    public boolean isVerified() {
        return newStatus == KycStatus.VERIFIED;
    }

    @Override
    public String toString() {
        return "KycStatusChangedEvent[userId=" + getUserId() + ", " + previousStatus + " -> " + newStatus + "]";
    }
}
