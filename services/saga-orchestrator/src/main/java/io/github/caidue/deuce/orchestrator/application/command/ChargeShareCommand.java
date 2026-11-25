package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.saga.ShareDue;
import java.util.UUID;

public record ChargeShareCommand(UUID bookingId, ShareDue share) {}
