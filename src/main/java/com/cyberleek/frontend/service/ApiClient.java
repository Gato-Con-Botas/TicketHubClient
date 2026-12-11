package com.cyberleek.frontend.service;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.prefs.Preferences;

public class ApiClient {
    private static final String FALLBACK_BASE_URL = "http://localhost:8080/api/v1";
    private static final String PREF_REFRESH_TOKEN = "refresh_token";
    private static ApiClient instance;

    private volatile String baseUrl;
    private final HttpClient http;
    private final ObjectMapper mapper;
    private volatile String accessToken;
    private volatile String refreshToken;
    private volatile boolean rememberMe;
    private volatile Runnable onSessionExpired;

    public ApiClient() {
        this(resolveBaseUrl());
    }

    public ApiClient(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

        String saved = Preferences.userNodeForPackage(ApiClient.class).get(PREF_REFRESH_TOKEN, null);
        if (saved != null && !saved.isBlank()) {
            this.refreshToken = saved;
            this.rememberMe = true;
        }
    }

    private static String resolveBaseUrl() {
        String prop = System.getProperty("tickethub.api.url");
        if (prop != null && !prop.isBlank()) return prop;
        String env = System.getenv("TICKETHUB_API_URL");
        if (env != null && !env.isBlank()) return env;
        try (InputStream in = ApiClient.class.getResourceAsStream("/com/cyberleek/frontend/app.properties")) {
            if (in != null) {
                Properties props = new Properties();
                props.load(in);
                String fromFile = props.getProperty("api.baseUrl");
                if (fromFile != null && !fromFile.isBlank()) return fromFile.trim();
            }
        } catch (IOException ignored) {
        }
        return FALLBACK_BASE_URL;
    }

    public static synchronized ApiClient getInstance() {
        if (instance == null) {
            instance = new ApiClient();
        }
        return instance;
    }

    public String getBaseUrl() { return baseUrl; }

    public void setBaseUrl(String newBaseUrl) {
        if (newBaseUrl == null || newBaseUrl.isBlank()) {
            throw new IllegalArgumentException("La URL del servidor no puede estar vacía.");
        }
        String trimmed = newBaseUrl.trim();
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            throw new IllegalArgumentException("La URL debe comenzar con http:// o https://");
        }
        this.baseUrl = trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    public ObjectMapper getMapper() { return mapper; }

    public void setOnSessionExpired(Runnable callback) {
        this.onSessionExpired = callback;
    }

    public String getRefreshToken() { return refreshToken; }
    public boolean hasSavedRefreshToken() { return refreshToken != null && !refreshToken.isBlank(); }

    public void setRememberMe(boolean rememberMe) {
        this.rememberMe = rememberMe;
        if (!rememberMe) {
            Preferences.userNodeForPackage(ApiClient.class).remove(PREF_REFRESH_TOKEN);
        }
    }

    public void setTokens(String accessToken, String refreshToken) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        Preferences prefs = Preferences.userNodeForPackage(ApiClient.class);
        if (rememberMe && refreshToken != null) {
            prefs.put(PREF_REFRESH_TOKEN, refreshToken);
        } else {
            prefs.remove(PREF_REFRESH_TOKEN);
        }
    }

    public void clearTokens() {
        this.accessToken = null;
        this.refreshToken = null;
        Preferences.userNodeForPackage(ApiClient.class).remove(PREF_REFRESH_TOKEN);
    }

    public HttpRequest.Builder request(String method, String path, Object body) throws IOException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json");
        if (body == null) {
            return builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        HttpRequest.BodyPublisher pub = HttpRequest.BodyPublishers.ofString(
                mapper.writeValueAsString(body), StandardCharsets.UTF_8);
        return builder.header("Content-Type", "application/json").method(method, pub);
    }

    private HttpRequest withToken(HttpRequest.Builder b) {
        HttpRequest.Builder copy = b.copy();
        String token = this.accessToken;
        if (token != null && !token.isBlank()) {
            copy.setHeader("Authorization", "Bearer " + token);
        }
        return copy.build();
    }

    public synchronized boolean refresh() throws IOException, InterruptedException {
        return refresh(true);
    }

    public synchronized boolean refresh(boolean notifyOnExpired) throws IOException, InterruptedException {
        String currentRefresh = this.refreshToken;
        if (currentRefresh == null || currentRefresh.isBlank()) {
            return false;
        }
        HttpRequest req = request("POST", "/auth/refresh", Map.of("refreshToken", currentRefresh)).build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() != 200) {
            clearTokens();
            Runnable cb = this.onSessionExpired;
            if (notifyOnExpired && cb != null) {
                cb.run();
            }
            return false;
        }
        JsonNode n = mapper.readTree(res.body());
        setTokens(n.get("accessToken").asText(), n.get("refreshToken").asText());
        return true;
    }

    public HttpResponse<String> send(HttpRequest.Builder b) throws IOException, InterruptedException {
        HttpResponse<String> res = http.send(withToken(b), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() == 401 && "UNAUTHORIZED".equals(codeOf(res.body())) && refresh()) {
            res = http.send(withToken(b), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        }
        return res;
    }

    public JsonNode call(HttpRequest.Builder b, int expectedStatus) throws Exception {
        HttpResponse<String> res = send(b);
        String raw = res.body();
        if (res.statusCode() != expectedStatus) {
            throw new ApiException(res.statusCode(), parseJsonSafely(raw));
        }
        return (raw == null || raw.isBlank()) ? mapper.createObjectNode() : parseJsonSafely(raw);
    }

    public byte[] downloadBytes(String urlOrPath) throws Exception {
        String fullUrl = urlOrPath.startsWith("http://") || urlOrPath.startsWith("https://")
                ? urlOrPath
                : baseUrl + urlOrPath;
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(fullUrl))
                .timeout(Duration.ofSeconds(30))
                .GET();

        HttpResponse<byte[]> res = http.send(withToken(b), HttpResponse.BodyHandlers.ofByteArray());
        if (res.statusCode() == 401 && "UNAUTHORIZED".equals(codeOfBytes(res.body())) && refresh()) {
            res = http.send(withToken(b), HttpResponse.BodyHandlers.ofByteArray());
        }
        if (res.statusCode() != 200) {
            JsonNode errBody = parseBytesSafely(res.body());
            throw new ApiException(res.statusCode(), errBody);
        }
        return res.body();
    }

    public JsonNode uploadMultipartFile(String path, String fieldName, Path filePath, String mimeType) throws Exception {
        String boundary = "----TicketHubBoundary" + UUID.randomUUID().toString().replace("-", "");
        byte[] fileBytes = Files.readAllBytes(filePath);
        String fileName = filePath.getFileName().toString();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        String header = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"" + fieldName + "\"; filename=\"" + fileName + "\"\r\n"
                + "Content-Type: " + mimeType + "\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.UTF_8));
        out.write(fileBytes);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        byte[] payload = out.toByteArray();

        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(60))
                .header("Accept", "application/json")
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .PUT(HttpRequest.BodyPublishers.ofByteArray(payload));

        return call(b, 200);
    }

    private String codeOf(String raw) {
        if (raw == null || raw.isBlank()) return "";
        try {
            return mapper.readTree(raw).path("code").asText("");
        } catch (Exception e) {
            return "";
        }
    }

    private String codeOfBytes(byte[] raw) {
        if (raw == null || raw.length == 0) return "";
        return codeOf(new String(raw, StandardCharsets.UTF_8));
    }

    private JsonNode parseJsonSafely(String raw) {
        if (raw == null || raw.isBlank()) return mapper.createObjectNode();
        try {
            return mapper.readTree(raw);
        } catch (Exception e) {
            return mapper.createObjectNode();
        }
    }

    private JsonNode parseBytesSafely(byte[] raw) {
        if (raw == null || raw.length == 0) return mapper.createObjectNode();
        return parseJsonSafely(new String(raw, StandardCharsets.UTF_8));
    }
}
