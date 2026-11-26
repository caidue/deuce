package io.github.caidue.deuce.lab.application.live;

import java.util.List;
import java.util.UUID;

/** status QUEUED, RUNNING, FINISHED or ABORTED; outcome CONFIRMED or FAILED once finished. */
public record RunUpdate(UUID runId, String scenario, String sagaType, String status, UUID bookingId,
                        List<String> playerIds, String outcome, String failureReason, Boolean invariantsHold,
                        String error) {}
