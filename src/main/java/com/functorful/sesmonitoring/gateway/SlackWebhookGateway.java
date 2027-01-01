package com.functorful.sesmonitoring.gateway;

import com.functorful.sesmonitoring.model.AlertMessage;
import com.functorful.sesmonitoring.util.TextTruncator;
import io.micronaut.context.annotation.Value;
import io.micronaut.json.JsonMapper;
import jakarta.inject.Singleton;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Singleton
public class SlackWebhookGateway implements MessageGateway {

    private static final String SEVERITY_CRITICAL = ":red_circle:";
    private static final String SEVERITY_WARNING = ":warning:";
    private static final String SEVERITY_INFO = ":information_source:";
    static final int MAX_SLACK_TEXT_LENGTH = 4000;

    private final HttpClient httpClient;
    private final JsonMapper jsonMapper;
    private final String webhookUrl;

    public SlackWebhookGateway(
            HttpClient httpClient,
            JsonMapper jsonMapper,
            @Value("${ses-monitoring.slack.webhook-url}") String webhookUrl
    ) {
        this.httpClient = httpClient;
        this.jsonMapper = jsonMapper;
        this.webhookUrl = webhookUrl;
    }

    @Override
    public void send(AlertMessage message) {
        String emoji = severityEmoji(message.severity());
        String slackText = "%s *%s*\n%s".formatted(emoji, message.title(), message.body());
        String payload;
        try {
            payload = buildPayload(slackText);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to serialize Slack webhook payload", e);
        }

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

    String buildPayload(String text) throws IOException {
        String truncated = truncateSlackText(text);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("text", truncated);
        payload.put("unfurl_links", false);
        payload.put("unfurl_media", false);
        return jsonMapper.writeValueAsString(payload);
    }

    private String truncateSlackText(String text) {
        if (text.length() <= MAX_SLACK_TEXT_LENGTH) {
            return text;
        }

        String candidate = TextTruncator.truncate(text, MAX_SLACK_TEXT_LENGTH);
        int cut = candidate.length() - TextTruncator.TRUNCATION_MARKER.length();
        cut = adjustForOpenCodeSpan(text, cut);
        cut = adjustForHtmlEntity(text, cut);
        return text.substring(0, cut) + TextTruncator.TRUNCATION_MARKER;
    }

    private int adjustForOpenCodeSpan(String text, int cut) {
        int backticks = 0;
        int lastBacktick = -1;
        for (int i = 0; i < cut; i++) {
            if (text.charAt(i) == '`') {
                backticks++;
                lastBacktick = i;
            }
        }
        return backticks % 2 == 1 ? lastBacktick : cut;
    }

    private int adjustForHtmlEntity(String text, int cut) {
        int amp = text.lastIndexOf('&', cut - 1);
        if (amp >= 0 && cut - amp <= 4) {
            int semicolon = text.indexOf(';', amp);
            if (semicolon >= cut) {
                return amp;
            }
        }
        return cut;
    }

    private String severityEmoji(AlertMessage.Severity severity) {
        return switch (severity) {
            case CRITICAL -> SEVERITY_CRITICAL;
            case WARNING -> SEVERITY_WARNING;
            case INFO -> SEVERITY_INFO;
        };
    }
}
