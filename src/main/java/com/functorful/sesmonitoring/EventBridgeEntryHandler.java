package com.functorful.sesmonitoring;

import com.functorful.sesmonitoring.service.SesEventProcessor;
import io.micronaut.context.ApplicationContext;
import io.micronaut.function.aws.MicronautRequestHandler;
import io.micronaut.json.JsonMapper;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.util.Map;

@Slf4j
public class EventBridgeEntryHandler extends MicronautRequestHandler<Map<String, Object>, Void> {

    @Inject
    SesEventProcessor sesEventProcessor;

    @Inject
    JsonMapper jsonMapper;

    public EventBridgeEntryHandler() {}

    EventBridgeEntryHandler(ApplicationContext applicationContext) {
        super(applicationContext);
    }

    @Override
    public Void execute(Map<String, Object> input) {
        Object detail = input.get("detail");
        if (detail == null) {
            log.warn("EventBridge event has no 'detail' field, skipping");
            return null;
        }

        log.debug("Processing EventBridge event, detail-type: {}", input.get("detail-type"));

        String detailJson = serializeDetail(detail);
        if (detailJson != null) {
            sesEventProcessor.process(detailJson);
        }

        return null;
    }

    private String serializeDetail(Object detail) {
        try {
            return jsonMapper.writeValueAsString(detail);
        } catch (IOException e) {
            log.error("Failed to serialize EventBridge detail: {}", e.getMessage());
            return null;
        }
    }
}
