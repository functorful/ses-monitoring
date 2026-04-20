package com.functorful.sesmonitoring.model;

public record AlertMessage(String title, String body, Severity severity) {

    public enum Severity {
        CRITICAL,
        WARNING,
        INFO
    }
}
