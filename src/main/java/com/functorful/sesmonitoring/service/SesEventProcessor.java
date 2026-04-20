package com.functorful.sesmonitoring.service;

import com.functorful.sesmonitoring.gateway.MessageGateway;
import com.functorful.sesmonitoring.model.AlertMessage;
import com.functorful.sesmonitoring.model.SesEvent;
import io.micronaut.json.JsonMapper;
import jakarta.inject.Singleton;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.util.Set;

@Slf4j
@Singleton
public class SesEventProcessor {

    static final Set<String> SUPPORTED_EVENT_TYPES = Set.of(
            "Bounce",
            "Complaint",
            "Reject",
            "DeliveryDelay",
            "Rendering Failure"
    );

    private final JsonMapper jsonMapper;
    private final MessageFormatter messageFormatter;
    private final MessageGateway messageGateway;

    public SesEventProcessor(
            JsonMapper jsonMapper,
            MessageFormatter messageFormatter,
            MessageGateway messageGateway
    ) {
        this.jsonMapper = jsonMapper;
        this.messageFormatter = messageFormatter;
        this.messageGateway = messageGateway;
    }

    public void process(String sesEventJson) {
        SesEvent event = deserialize(sesEventJson);
        if (event == null) {
            return;
        }

        String eventType = event.eventType();
        if (!SUPPORTED_EVENT_TYPES.contains(eventType)) {
            log.warn("Skipping unsupported SES event type: {}", eventType);
            return;
        }

        log.debug("Processing SES {} event for message: {}", eventType, messageId(event));

        AlertMessage alert = messageFormatter.format(event);
        messageGateway.send(alert);

        log.info("Sent {} alert for message: {}", eventType, messageId(event));
    }

    private SesEvent deserialize(String json) {
        try {
            return jsonMapper.readValue(json, SesEvent.class);
        } catch (IOException e) {
            log.error("Failed to parse SES event JSON: {}", e.getMessage());
            return null;
        }
    }

    private String messageId(SesEvent event) {
        return event.mail() != null ? event.mail().messageId() : "unknown";
    }
}
