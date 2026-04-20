package com.functorful.sesmonitoring.gateway;

import com.functorful.sesmonitoring.model.AlertMessage;
import io.micronaut.context.annotation.Value;
import jakarta.inject.Singleton;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@Slf4j
@Singleton
public class SlackWebhookGateway implements MessageGateway {

    private static final String SEVERITY_CRITICAL = ":red_circle:";
    private static final String SEVERITY_WARNING = ":warning:";
    private static final String SEVERITY_INFO = ":information_source:";

    private final HttpClient httpClient;
    private final String webhookUrl;

    public SlackWebhookGateway(
            HttpClient httpClient,
            @Value("${ses-monitoring.slack.webhook-url}") String webhookUrl
    ) {
        this.httpClient = httpClient;
        this.webhookUrl = webhookUrl;
    }

    @Override
    public void send(AlertMessage message) {
        String emoji = severityEmoji(message.severity());
        String slackText = "%s *%s*\n%s".formatted(emoji, message.title(), message.body());
        String payload = buildPayload(slackText);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(webhookUrl))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.error("Slack webhook returned status {}: {}", response.statusCode(), response.body());
                throw new IllegalStateException("Slack webhook returned status " + response.statusCode());
            }
            log.info("Sent alert to Slack: {}", message.title());
        } catch (IOException e) {
            throw new IllegalStateException("Failed to send Slack webhook", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Slack webhook request interrupted", e);
        }
    }

    String buildPayload(String text) {
        String escaped = text.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n");
        return "{\"text\":\"%s\"}".formatted(escaped);
    }

    private String severityEmoji(AlertMessage.Severity severity) {
        return switch (severity) {
            case CRITICAL -> SEVERITY_CRITICAL;
            case WARNING -> SEVERITY_WARNING;
            case INFO -> SEVERITY_INFO;
        };
    }
}
