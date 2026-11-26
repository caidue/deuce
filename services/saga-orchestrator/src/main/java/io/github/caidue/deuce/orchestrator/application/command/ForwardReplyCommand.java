package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.saga.Reply;
import java.util.UUID;

public record ForwardReplyCommand(String sagaType, UUID bookingId, Reply reply) {}
