package com.functorful.sesmonitoring;

import com.amazonaws.services.lambda.runtime.events.SNSEvent;
import com.functorful.sesmonitoring.gateway.MessageGateway;
import com.functorful.sesmonitoring.service.SesEventProcessor;
import io.micronaut.context.ApplicationContext;
import io.micronaut.test.annotation.MockBean;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.http.HttpClient;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@MicronautTest
class SnsEntryHandlerTest {

    private static final String SES_EVENT_JSON = "{\"eventType\":\"Bounce\"}";

    @Inject
    ApplicationContext applicationContext;

    @Inject
    SesEventProcessor sesEventProcessor;

    SnsEntryHandler handler;

    @MockBean(SesEventProcessor.class)
    SesEventProcessor sesEventProcessor() {
        return mock(SesEventProcessor.class);
    }

    @MockBean(MessageGateway.class)
    MessageGateway messageGateway() {
        return mock(MessageGateway.class);
    }

    @MockBean(HttpClient.class)
    HttpClient httpClient() {
        return mock(HttpClient.class);
    }

    @BeforeEach
    void setUp() {
        handler = new SnsEntryHandler(applicationContext);
    }

    @Test
    void delegatesEachRecordToProcessor() {
        SNSEvent event = createSnsEvent(SES_EVENT_JSON);

        handler.execute(event);

        verify(sesEventProcessor).process(SES_EVENT_JSON);
    }

    @Test
    void handlesMultipleRecords() {
        String secondMessage = "{\"eventType\":\"Complaint\"}";
        SNSEvent event = createSnsEvent(SES_EVENT_JSON, secondMessage);

        handler.execute(event);

        verify(sesEventProcessor).process(SES_EVENT_JSON);
        verify(sesEventProcessor).process(secondMessage);
        verify(sesEventProcessor, times(2)).process(anyString());
    }

    private SNSEvent createSnsEvent(String... messages) {
        List<SNSEvent.SNSRecord> records = java.util.Arrays.stream(messages)
                .map(msg -> {
                    SNSEvent.SNS sns = new SNSEvent.SNS();
                    sns.setMessage(msg);
                    sns.setMessageId("test-id");
                    SNSEvent.SNSRecord record = new SNSEvent.SNSRecord();
                    record.setSns(sns);
                    return record;
                })
                .toList();

        SNSEvent event = new SNSEvent();
        event.setRecords(records);
        return event;
    }
}
