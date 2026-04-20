package com.functorful.sesmonitoring.service;

import com.functorful.sesmonitoring.model.AlertMessage;
import com.functorful.sesmonitoring.model.AlertMessage.Severity;
import com.functorful.sesmonitoring.model.SesEvent;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.stream.Collectors;

@Singleton
public class MessageFormatter {

    public AlertMessage format(SesEvent event) {
        return switch (event.eventType()) {
            case "Bounce" -> formatBounce(event);
            case "Complaint" -> formatComplaint(event);
            case "Reject" -> formatReject(event);
            case "DeliveryDelay" -> formatDeliveryDelay(event);
            case "Rendering Failure" -> formatRenderingFailure(event);
            default -> throw new IllegalArgumentException("Unsupported event type: " + event.eventType());
        };
    }

    private AlertMessage formatBounce(SesEvent event) {
        SesEvent.Bounce bounce = event.bounce();
        boolean permanent = "Permanent".equals(bounce.bounceType());
        Severity severity = permanent ? Severity.CRITICAL : Severity.WARNING;

        StringBuilder body = new StringBuilder();
        appendMailContext(body, event);
        body.append("*Type:* %s (%s)\n".formatted(bounce.bounceType(), bounce.bounceSubType()));

        if (bounce.bouncedRecipients() != null) {
            body.append("*Recipients:*\n");
            for (SesEvent.BouncedRecipient recipient : bounce.bouncedRecipients()) {
                body.append("  - %s".formatted(recipient.emailAddress()));
                if (recipient.diagnosticCode() != null) {
                    body.append(" — `%s`".formatted(recipient.diagnosticCode()));
                }
                body.append("\n");
            }
        }

        String title = permanent ? "Permanent Bounce" : "Transient Bounce";
        return new AlertMessage(title, body.toString().trim(), severity);
    }

    private AlertMessage formatComplaint(SesEvent event) {
        SesEvent.Complaint complaint = event.complaint();

        StringBuilder body = new StringBuilder();
        appendMailContext(body, event);

        if (complaint.complaintFeedbackType() != null) {
            body.append("*Feedback type:* %s\n".formatted(complaint.complaintFeedbackType()));
        }
        if (complaint.complaintSubType() != null) {
            body.append("*Sub-type:* %s\n".formatted(complaint.complaintSubType()));
        }

        if (complaint.complainedRecipients() != null) {
            String recipients = complaint.complainedRecipients().stream()
                    .map(SesEvent.ComplainedRecipient::emailAddress)
                    .collect(Collectors.joining(", "));
            body.append("*Recipients:* %s\n".formatted(recipients));
        }

        return new AlertMessage("Complaint", body.toString().trim(), Severity.CRITICAL);
    }

    private AlertMessage formatReject(SesEvent event) {
        SesEvent.Reject reject = event.reject();

        StringBuilder body = new StringBuilder();
        appendMailContext(body, event);
        body.append("*Reason:* %s\n".formatted(reject.reason()));

        return new AlertMessage("Rejected", body.toString().trim(), Severity.CRITICAL);
    }

    private AlertMessage formatDeliveryDelay(SesEvent event) {
        SesEvent.DeliveryDelay delay = event.deliveryDelay();

        StringBuilder body = new StringBuilder();
        appendMailContext(body, event);
        body.append("*Delay type:* %s\n".formatted(delay.delayType()));

        if (delay.delayedRecipients() != null) {
            body.append("*Recipients:*\n");
            for (SesEvent.DelayedRecipient recipient : delay.delayedRecipients()) {
                body.append("  - %s".formatted(recipient.emailAddress()));
                if (recipient.diagnosticCode() != null) {
                    body.append(" — `%s`".formatted(recipient.diagnosticCode()));
                }
                body.append("\n");
            }
        }

        return new AlertMessage("Delivery Delay", body.toString().trim(), Severity.WARNING);
    }

    private AlertMessage formatRenderingFailure(SesEvent event) {
        SesEvent.Failure failure = event.failure();

        StringBuilder body = new StringBuilder();
        appendMailContext(body, event);

        if (failure.templateName() != null) {
            body.append("*Template:* %s\n".formatted(failure.templateName()));
        }
        body.append("*Error:* %s\n".formatted(failure.errorMessage()));

        return new AlertMessage("Rendering Failure", body.toString().trim(), Severity.WARNING);
    }

    private void appendMailContext(StringBuilder body, SesEvent event) {
        if (event.mail() == null) {
            return;
        }
        SesEvent.Mail mail = event.mail();

        body.append("*From:* %s\n".formatted(mail.source()));

        if (mail.destination() != null && !mail.destination().isEmpty()) {
            body.append("*To:* %s\n".formatted(String.join(", ", mail.destination())));
        }

        if (mail.commonHeaders() != null && mail.commonHeaders().subject() != null) {
            body.append("*Subject:* %s\n".formatted(mail.commonHeaders().subject()));
        }

        body.append("*Message ID:* `%s`\n".formatted(mail.messageId()));
    }
}
