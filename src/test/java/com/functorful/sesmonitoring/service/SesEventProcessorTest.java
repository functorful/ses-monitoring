package com.functorful.sesmonitoring.service;

import com.functorful.sesmonitoring.gateway.MessageGateway;
import com.functorful.sesmonitoring.model.AlertMessage;
import com.functorful.sesmonitoring.model.AlertMessage.Severity;
import io.micronaut.test.annotation.MockBean;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@MicronautTest
class SesEventProcessorTest {

    @Inject
    SesEventProcessor processor;

    @Inject
    MessageGateway messageGateway;

    @MockBean(MessageGateway.class)
    MessageGateway messageGateway() {
        return mock(MessageGateway.class);
    }

    @MockBean(HttpClient.class)
    HttpClient httpClient() {
        return mock(HttpClient.class);
    }

    @Test
    void processesBounceEvent() throws IOException {
        String json = loadFixture("/fixtures/ses-bounce-permanent.json");

        processor.process(json);

        ArgumentCaptor<AlertMessage> captor = ArgumentCaptor.forClass(AlertMessage.class);
        verify(messageGateway).send(captor.capture());
        assertThat(captor.getValue().title()).isEqualTo("Permanent Bounce");
        assertThat(captor.getValue().severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test
    void processesTransientBounceEvent() throws IOException {
        String json = loadFixture("/fixtures/ses-bounce-transient.json");

        processor.process(json);

        ArgumentCaptor<AlertMessage> captor = ArgumentCaptor.forClass(AlertMessage.class);
        verify(messageGateway).send(captor.capture());
        assertThat(captor.getValue().title()).isEqualTo("Transient Bounce");
        assertThat(captor.getValue().severity()).isEqualTo(Severity.WARNING);
    }

    @Test
    void processesComplaintEvent() throws IOException {
        String json = loadFixture("/fixtures/ses-complaint.json");

        processor.process(json);

        ArgumentCaptor<AlertMessage> captor = ArgumentCaptor.forClass(AlertMessage.class);
        verify(messageGateway).send(captor.capture());
        assertThat(captor.getValue().title()).isEqualTo("Complaint");
        assertThat(captor.getValue().severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test
    void processesRejectEvent() throws IOException {
        String json = loadFixture("/fixtures/ses-reject.json");

        processor.process(json);

        ArgumentCaptor<AlertMessage> captor = ArgumentCaptor.forClass(AlertMessage.class);
        verify(messageGateway).send(captor.capture());
        assertThat(captor.getValue().title()).isEqualTo("Rejected");
        assertThat(captor.getValue().severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test
    void processesDeliveryDelayEvent() throws IOException {
        String json = loadFixture("/fixtures/ses-delivery-delay.json");

        processor.process(json);

        ArgumentCaptor<AlertMessage> captor = ArgumentCaptor.forClass(AlertMessage.class);
        verify(messageGateway).send(captor.capture());
        assertThat(captor.getValue().title()).isEqualTo("Delivery Delay");
        assertThat(captor.getValue().severity()).isEqualTo(Severity.WARNING);
    }

    @Test
    void processesRenderingFailureEvent() throws IOException {
        String json = loadFixture("/fixtures/ses-rendering-failure.json");

        processor.process(json);

        ArgumentCaptor<AlertMessage> captor = ArgumentCaptor.forClass(AlertMessage.class);
        verify(messageGateway).send(captor.capture());
        assertThat(captor.getValue().title()).isEqualTo("Rendering Failure");
        assertThat(captor.getValue().severity()).isEqualTo(Severity.WARNING);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Send", "Delivery", "Open", "Click", "Subscription"})
    void skipsUnsupportedEventTypes(String eventType) {
        String json = "{\"eventType\":\"%s\",\"mail\":{\"messageId\":\"test\"}}".formatted(eventType);

        processor.process(json);

        verify(messageGateway, never()).send(any());
    }

    @Test
    void skipsInvalidJson() {
        processor.process("not valid json");

        verify(messageGateway, never()).send(any());
    }

    private String loadFixture(String path) throws IOException {
        try (var stream = getClass().getResourceAsStream(path)) {
            assertThat(stream).as("Fixture file %s must exist", path).isNotNull();
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
