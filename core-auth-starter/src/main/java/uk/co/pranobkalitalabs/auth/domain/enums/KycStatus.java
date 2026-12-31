package uk.co.pranobkalitalabs.auth.domain.enums;

/**
 * Automated KYC state machine.
 *
 * <pre>
 *   UNVERIFIED ──(age ≥ minimum)──▶ VERIFIED
 *        │
 *        └──────(age &lt; minimum)──▶ REJECTED
 * </pre>
 *
 * {@code VERIFIED} and {@code REJECTED} are terminal states.
 */
public enum KycStatus {
    UNVERIFIED,
    VERIFIED,
    REJECTED;

    public boolean canTransitionTo(KycStatus target) {
        return this == UNVERIFIED && (target == VERIFIED || target == REJECTED);
    }
}
