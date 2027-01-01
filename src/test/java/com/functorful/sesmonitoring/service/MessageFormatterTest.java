package com.functorful.sesmonitoring.service;

import com.functorful.sesmonitoring.model.AlertMessage;
import com.functorful.sesmonitoring.model.AlertMessage.Severity;
import com.functorful.sesmonitoring.model.SesEvent;
import com.functorful.sesmonitoring.util.TextTruncator;
import io.micronaut.json.JsonMapper;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@MicronautTest
class MessageFormatterTest {

    private static final String MESSAGE_ID = "msg-1";
    private static final String DIAGNOSTIC_CODE = "550 5.1.1";
    private static final String SENDER = "sender@example.com";
    private static final String RECIPIENT = "recipient@example.com";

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

    @Test
    void escapesSlackMarkupInUntrustedFields() {
        SesEvent event = bounceEvent(
                MESSAGE_ID,
                "Hello <!channel> <https://evil.example|click> & more",
                "550 <!here> & <bad>"
        );

        AlertMessage alert = formatter.format(event);

        assertThat(alert.body())
                .contains("*Subject:* `Hello &lt;!channel&gt; &lt;https://evil.example|click&gt; &amp; more`")
                .contains("— `550 &lt;!here&gt; &amp; &lt;bad&gt;`")
                .doesNotContain("<!channel>")
                .doesNotContain("<!here>")
                .doesNotContain("<https://evil.example");
    }

    @Test
    void wrapsUntrustedFormattingCharactersInCodeSpans() {
        SesEvent event = bounceEvent(MESSAGE_ID, "*Fake:* _label_ ~strike~", DIAGNOSTIC_CODE);

        AlertMessage alert = formatter.format(event);

        assertThat(alert.body()).contains("*Subject:* `*Fake:* _label_ ~strike~`");
    }

    @Test
    void replacesBackticksInInlineCodeFields() {
        SesEvent event = bounceEvent("msg`id", "Subject", "550 `code` injection");

        AlertMessage alert = formatter.format(event);

        assertThat(alert.body())
                .contains("*Message ID:* `msg'id`")
                .contains("— `550 'code' injection`")
                .doesNotContain("`code`");
    }

    @Test
    void normalizesControlCharactersInFields() {
        SesEvent event = bounceEvent(MESSAGE_ID, "Hello\r\n*Fake:*\tline", DIAGNOSTIC_CODE);

        AlertMessage alert = formatter.format(event);

        assertThat(alert.body()).contains("*Subject:* `Hello *Fake:* line`");
    }

    @Test
    void normalizesUnicodeControlAndFormatCharactersInFields() {
        SesEvent event = bounceEvent(MESSAGE_ID, "Hello\u0085\u2028\u2029\u202Eworld", DIAGNOSTIC_CODE);

        AlertMessage alert = formatter.format(event);

        assertThat(alert.body()).contains("*Subject:* `Hello world`");
    }

    @Test
    void truncatesOversizedFields() {
        String subject = "a".repeat(MessageFormatter.MAX_FIELD_LENGTH + 100);
        SesEvent event = bounceEvent(MESSAGE_ID, subject, DIAGNOSTIC_CODE);

        AlertMessage alert = formatter.format(event);

        assertThat(alert.body())
                .contains("*Subject:* `"
                        + "a".repeat(MessageFormatter.MAX_FIELD_LENGTH - 1)
                        + TextTruncator.TRUNCATION_MARKER + "`");
    }

    @Test
    void truncatesWithoutSplittingSurrogatePairs() {
        String subject = "a".repeat(MessageFormatter.MAX_FIELD_LENGTH - 2) + "😀tail";
        SesEvent event = bounceEvent(MESSAGE_ID, subject, DIAGNOSTIC_CODE);

        AlertMessage alert = formatter.format(event);

        assertThat(alert.body())
                .contains("*Subject:* `"
                        + "a".repeat(MessageFormatter.MAX_FIELD_LENGTH - 2)
                        + TextTruncator.TRUNCATION_MARKER + "`")
                .doesNotContain("\uD83D");
    }

    @Test
    void escapesMarkupInRenderingFailureError() {
        SesEvent event = new SesEvent(
                "Rendering Failure",
                null,
                null,
                null,
                null,
                null,
                new SesEvent.Failure("Missing <!channel> & value", "template")
        );

        AlertMessage alert = formatter.format(event);

        assertThat(alert.body())
                .contains("*Error:* `Missing &lt;!channel&gt; &amp; value`")
                .doesNotContain("<!channel>");
    }

    private SesEvent bounceEvent(String messageId, String subject, String diagnosticCode) {
        return new SesEvent(
                "Bounce",
                new SesEvent.Mail(
                        messageId,
                        SENDER,
                        List.of(RECIPIENT),
                        new SesEvent.CommonHeaders(
                                List.of(SENDER),
                                List.of(RECIPIENT),
                                subject
                        )
                ),
                new SesEvent.Bounce(
                        "Permanent",
                        "General",
                        List.of(new SesEvent.BouncedRecipient(
                                RECIPIENT,
                                "5.1.1",
                                diagnosticCode
                        ))
                ),
                null,
                null,
                null,
                null
        );
    }

    private SesEvent loadEvent(String path) throws IOException {
        try (var stream = getClass().getResourceAsStream(path)) {
            assertThat(stream).as("Fixture file %s must exist", path).isNotNull();
            String json = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            return jsonMapper.readValue(json, SesEvent.class);
        }
    }
}
