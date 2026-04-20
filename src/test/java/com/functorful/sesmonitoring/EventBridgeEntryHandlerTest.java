package com.functorful.sesmonitoring;

import com.functorful.sesmonitoring.gateway.MessageGateway;
import com.functorful.sesmonitoring.service.SesEventProcessor;
import io.micronaut.context.ApplicationContext;
import io.micronaut.test.annotation.MockBean;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.net.http.HttpClient;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@MicronautTest
class EventBridgeEntryHandlerTest {

    @Inject
    ApplicationContext applicationContext;

    @Inject
    SesEventProcessor sesEventProcessor;

    EventBridgeEntryHandler handler;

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
        handler = new EventBridgeEntryHandler(applicationContext);
    }

    @Test
    void extractsDetailAndDelegatesToProcessor() {
        Map<String, Object> eventBridgeEvent = Map.of(
                "detail-type", "SES Email Sending Events",
                "source", "aws.ses",
                "detail", Map.of("eventType", "Bounce", "mail", Map.of("messageId", "test-123"))
        );

        handler.execute(eventBridgeEvent);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sesEventProcessor).process(captor.capture());

        assertThat(captor.getValue()).contains("Bounce");
        assertThat(captor.getValue()).contains("test-123");
    }

    @Test
    void skipsMissingDetail() {
        Map<String, Object> eventBridgeEvent = Map.of(
                "detail-type", "SES Email Sending Events",
                "source", "aws.ses"
        );

        handler.execute(eventBridgeEvent);

        verify(sesEventProcessor, never()).process(org.mockito.ArgumentMatchers.anyString());
    }
}
