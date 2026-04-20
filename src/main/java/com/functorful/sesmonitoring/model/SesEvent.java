package com.functorful.sesmonitoring.model;

import io.micronaut.serde.annotation.Serdeable;

import java.util.List;

@Serdeable
public record SesEvent(
        String eventType,
        Mail mail,
        Bounce bounce,
        Complaint complaint,
        Reject reject,
        DeliveryDelay deliveryDelay,
        Failure failure
) {

    @Serdeable
    public record Mail(
            String messageId,
            String source,
            List<String> destination,
            CommonHeaders commonHeaders
    ) {}

    @Serdeable
    public record CommonHeaders(
            List<String> from,
            List<String> to,
            String subject
    ) {}

    @Serdeable
    public record Bounce(
            String bounceType,
            String bounceSubType,
            List<BouncedRecipient> bouncedRecipients
    ) {}

    @Serdeable
    public record BouncedRecipient(
            String emailAddress,
            String status,
            String diagnosticCode
    ) {}

    @Serdeable
    public record Complaint(
            List<ComplainedRecipient> complainedRecipients,
            String complaintSubType,
            String complaintFeedbackType
    ) {}

    @Serdeable
    public record ComplainedRecipient(String emailAddress) {}

    @Serdeable
    public record Reject(String reason) {}

    @Serdeable
    public record DeliveryDelay(
            String delayType,
            List<DelayedRecipient> delayedRecipients
    ) {}

    @Serdeable
    public record DelayedRecipient(
            String emailAddress,
            String status,
            String diagnosticCode
    ) {}

    @Serdeable
    public record Failure(
            String errorMessage,
            String templateName
    ) {}
}
