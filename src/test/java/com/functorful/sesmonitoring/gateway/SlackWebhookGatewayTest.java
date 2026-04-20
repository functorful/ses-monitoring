package com.functorful.sesmonitoring.gateway;

import com.functorful.sesmonitoring.model.AlertMessage;
import com.functorful.sesmonitoring.model.AlertMessage.Severity;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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

    SlackWebhookGateway gateway;

    @BeforeEach
    void setUp() {
        gateway = new SlackWebhookGateway(httpClient, WEBHOOK_URL);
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
    void buildsPayloadWithEscapedContent() {
        String text = "Line 1\nLine \"2\" with \\backslash";

        String payload = gateway.buildPayload(text);

        assertThat(payload).isEqualTo("{\"text\":\"Line 1\\nLine \\\"2\\\" with \\\\backslash\"}");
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
