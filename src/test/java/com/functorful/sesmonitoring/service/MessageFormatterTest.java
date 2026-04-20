package com.functorful.sesmonitoring.service;

import com.functorful.sesmonitoring.model.AlertMessage;
import com.functorful.sesmonitoring.model.AlertMessage.Severity;
import com.functorful.sesmonitoring.model.SesEvent;
import io.micronaut.json.JsonMapper;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@MicronautTest
class MessageFormatterTest {

    @Inject
    MessageFormatter formatter;

    @Inject
    JsonMapper jsonMapper;

    @Test
    void formatsPermanentBounce() throws IOException {
        SesEvent event = loadEvent("/fixtures/ses-bounce-permanent.json");

        AlertMessage alert = formatter.format(event);

        assertThat(alert.title()).isEqualTo("Permanent Bounce");
        assertThat(alert.severity()).isEqualTo(Severity.CRITICAL);
        assertThat(alert.body()).contains("noreply@functorful.net");
        assertThat(alert.body()).contains("invalid@example.com");
        assertThat(alert.body()).contains("Permanent");
        assertThat(alert.body()).contains("General");
        assertThat(alert.body()).contains("550 5.1.1");
        assertThat(alert.body()).contains("msg-bounce-perm-001");
    }

    @Test
    void formatsTransientBounce() throws IOException {
        SesEvent event = loadEvent("/fixtures/ses-bounce-transient.json");

        AlertMessage alert = formatter.format(event);

        assertThat(alert.title()).isEqualTo("Transient Bounce");
        assertThat(alert.severity()).isEqualTo(Severity.WARNING);
        assertThat(alert.body()).contains("Transient");
        assertThat(alert.body()).contains("MailboxFull");
        assertThat(alert.body()).contains("full-mailbox@example.com");
    }

    @Test
    void formatsComplaint() throws IOException {
        SesEvent event = loadEvent("/fixtures/ses-complaint.json");

        AlertMessage alert = formatter.format(event);

        assertThat(alert.title()).isEqualTo("Complaint");
        assertThat(alert.severity()).isEqualTo(Severity.CRITICAL);
        assertThat(alert.body()).contains("newsletter@functorful.net");
        assertThat(alert.body()).contains("user@example.com");
        assertThat(alert.body()).contains("abuse");
    }

    @Test
    void formatsReject() throws IOException {
        SesEvent event = loadEvent("/fixtures/ses-reject.json");

        AlertMessage alert = formatter.format(event);

        assertThat(alert.title()).isEqualTo("Rejected");
        assertThat(alert.severity()).isEqualTo(Severity.CRITICAL);
        assertThat(alert.body()).contains("Bad content");
        assertThat(alert.body()).contains("noreply@functorful.net");
    }

    @Test
    void formatsDeliveryDelay() throws IOException {
        SesEvent event = loadEvent("/fixtures/ses-delivery-delay.json");

        AlertMessage alert = formatter.format(event);

        assertThat(alert.title()).isEqualTo("Delivery Delay");
        assertThat(alert.severity()).isEqualTo(Severity.WARNING);
        assertThat(alert.body()).contains("TransientCommunicationFailure");
        assertThat(alert.body()).contains("slow@example.com");
        assertThat(alert.body()).contains("Connection timed out");
    }

    @Test
    void formatsRenderingFailure() throws IOException {
        SesEvent event = loadEvent("/fixtures/ses-rendering-failure.json");

        AlertMessage alert = formatter.format(event);

        assertThat(alert.title()).isEqualTo("Rendering Failure");
        assertThat(alert.severity()).isEqualTo(Severity.WARNING);
        assertThat(alert.body()).contains("invoice-template-v2");
        assertThat(alert.body()).contains("invoiceNumber");
    }

    @Test
    void rejectsUnsupportedEventType() {
        SesEvent event = new SesEvent("Send", null, null, null, null, null, null);

        assertThatThrownBy(() -> formatter.format(event))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported event type: Send");
    }

    private SesEvent loadEvent(String path) throws IOException {
        try (var stream = getClass().getResourceAsStream(path)) {
            assertThat(stream).as("Fixture file %s must exist", path).isNotNull();
            String json = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            return jsonMapper.readValue(json, SesEvent.class);
        }
    }
}
