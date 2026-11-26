package io.github.caidue.deuce.orchestrator.application.saga;

/** The commands the async orchestrated sagas send over Kafka (contracts/commands, ADR 0012). */
public enum ParticipantCommand {
    RESERVE_QUOTA,
    RELEASE_QUOTA,
    CHARGE_SHARES,
    REFUND_BOOKING,
    CONFIRM_BOOKING,
    FAIL_BOOKING
}
