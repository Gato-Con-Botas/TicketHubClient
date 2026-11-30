package com.cyberleek.frontend.service;

import com.fasterxml.jackson.databind.JsonNode;

public class ApiException extends Exception {
    private final int status;
    private final String code;
    private final JsonNode details;

    public ApiException(int status, JsonNode body) {
        super(extractMessage(status, body));
        this.status = status;
        this.code = body != null ? body.path("code").asText("UNKNOWN") : "UNKNOWN";
        this.details = body != null ? body.get("details") : null;
    }

    public ApiException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = null;
    }

    private static String extractMessage(int status, JsonNode body) {
        if (body != null && body.hasNonNull("message") && !body.get("message").asText().isBlank()) {
            return body.get("message").asText();
        }
        return "Error HTTP " + status;
    }

    public int getStatus() { return status; }
    public String getCode() { return code; }
    public JsonNode getDetails() { return details; }
}
