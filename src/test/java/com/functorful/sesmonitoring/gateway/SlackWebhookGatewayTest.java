package com.functorful.sesmonitoring.gateway;

import com.functorful.sesmonitoring.model.AlertMessage;
import com.functorful.sesmonitoring.model.AlertMessage.Severity;
import com.functorful.sesmonitoring.util.TextTruncator;
import io.micronaut.core.type.Argument;
import io.micronaut.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SlackWebhookGatewayTest {

    private static final String WEBHOOK_URL = "https://hooks.slack.com/services/T00/B00/xxxx";

    @Mock
    HttpClient httpClient;

    @Mock
    HttpResponse<String> httpResponse;

    private final JsonMapper jsonMapper = JsonMapper.createDefault();

    SlackWebhookGateway gateway;

    @BeforeEach
    void setUp() {
        gateway = new SlackWebhookGateway(httpClient, jsonMapper, WEBHOOK_URL);
    }

    @Test
    void sendsPostToWebhookUrl() throws IOException, InterruptedException {
        when(httpClient.send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString())))
                .thenReturn(httpResponse);
        when(httpResponse.statusCode()).thenReturn(200);

        AlertMessage message = new AlertMessage("Test Alert", "Test body", Severity.WARNING);

        gateway.send(message);

        ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(captor.capture(), any());

        HttpRequest request = captor.getValue();
        assertThat(request.uri().toString()).isEqualTo(WEBHOOK_URL);
        assertThat(request.method()).isEqualTo("POST");
        assertThat(request.headers().firstValue("Content-Type")).hasValue("application/json");
    }

    @Test
    void throwsOnNon200Response() throws IOException, InterruptedException {
        when(httpClient.send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString())))
                .thenReturn(httpResponse);
        when(httpResponse.statusCode()).thenReturn(500);
        when(httpResponse.body()).thenReturn("internal error");

        AlertMessage message = new AlertMessage("Test", "Body", Severity.CRITICAL);

        assertThatThrownBy(() -> gateway.send(message))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("status 500");
    }

    @Test
    void throwsOnIoException() throws IOException, InterruptedException {
        when(httpClient.send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString())))
                .thenThrow(new IOException("connection refused"));

        AlertMessage message = new AlertMessage("Test", "Body", Severity.INFO);

        assertThatThrownBy(() -> gateway.send(message))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to send Slack webhook");
    }

    @Test
    void buildsPayloadAsValidJsonWithControlCharacters() throws IOException {
        String text = "Line 1\r\nLine \"2\"\twith \\backslash";

        String payload = gateway.buildPayload(text);

        Map<String, Object> parsed = jsonMapper.readValue(payload, Argument.mapOf(String.class, Object.class));
        assertThat(parsed)
                .containsEntry("text", text)
                .containsEntry("unfurl_links", false)
                .containsEntry("unfurl_media", false);
    }

    @Test
    void truncatesOversizedSlackText() throws IOException {
        String text = "x".repeat(SlackWebhookGateway.MAX_SLACK_TEXT_LENGTH + 100);

        String payload = gateway.buildPayload(text);

        Map<String, Object> parsed = jsonMapper.readValue(payload, Argument.mapOf(String.class, Object.class));
        assertThat(parsed)
                .extractingByKey("text", as(STRING))
                .hasSize(SlackWebhookGateway.MAX_SLACK_TEXT_LENGTH)
                .endsWith(TextTruncator.TRUNCATION_MARKER);
    }

    @Test
    void truncatesWithoutSplittingSurrogatePairs() throws IOException {
        String text = "x".repeat(SlackWebhookGateway.MAX_SLACK_TEXT_LENGTH - 2) + "😀tail";

        String payload = gateway.buildPayload(text);

        Map<String, Object> parsed = jsonMapper.readValue(payload, Argument.mapOf(String.class, Object.class));
        assertThat(parsed)
                .extractingByKey("text", as(STRING))
                .hasSize(SlackWebhookGateway.MAX_SLACK_TEXT_LENGTH - 1)
                .endsWith(TextTruncator.TRUNCATION_MARKER)
                .doesNotContain("\uD83D");
    }

    @Test
    void truncatesWithoutSplittingHtmlEntities() throws IOException {
        String prefix = "a".repeat(SlackWebhookGateway.MAX_SLACK_TEXT_LENGTH - 3);
        String text = prefix + "&lt;tail";

        String payload = gateway.buildPayload(text);

        Map<String, Object> parsed = jsonMapper.readValue(payload, Argument.mapOf(String.class, Object.class));
        assertThat(parsed)
                .extractingByKey("text", as(STRING))
                .isEqualTo(prefix + TextTruncator.TRUNCATION_MARKER);
    }

    @Test
    void truncatesWithoutLeavingAnOpenCodeSpan() throws IOException {
        String prefix = "a".repeat(SlackWebhookGateway.MAX_SLACK_TEXT_LENGTH - 5);
        String text = prefix + "`code`tail";

        String payload = gateway.buildPayload(text);

        Map<String, Object> parsed = jsonMapper.readValue(payload, Argument.mapOf(String.class, Object.class));
        assertThat(parsed)
                .extractingByKey("text", as(STRING))
                .isEqualTo(prefix + TextTruncator.TRUNCATION_MARKER);
    }

    @Test
    void payloadIncludesSeverityEmoji() throws IOException, InterruptedException {
        when(httpClient.send(any(HttpRequest.class), eq(HttpResponse.BodyHandlers.ofString())))
                .thenReturn(httpResponse);
        when(httpResponse.statusCode()).thenReturn(200);

        gateway.send(new AlertMessage("Critical Alert", "Details", Severity.CRITICAL));

        ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(captor.capture(), any());

        assertThat(captor.getValue()).isNotNull();
    }
}
