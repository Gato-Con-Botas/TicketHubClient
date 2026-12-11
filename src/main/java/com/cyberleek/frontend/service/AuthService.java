package com.cyberleek.frontend.service;

import com.cyberleek.frontend.model.PageResult;
import com.cyberleek.frontend.model.SessionManager;
import com.cyberleek.frontend.model.User;
import com.fasterxml.jackson.databind.JsonNode;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AuthService {
    private final ApiClient api;

    public AuthService() {
        this(ApiClient.getInstance());
    }

    public AuthService(ApiClient api) {
        this.api = api;
    }

    public static class HealthStatus {
        public final String overallStatus;
        public final Map<String, String> services;

        public HealthStatus(String overallStatus, Map<String, String> services) {
            this.overallStatus = overallStatus;
            this.services = services;
        }
    }

    public static class CreatedWithEmailResult {
        public final User user;
        public final boolean credentialsEmailSent;

        public CreatedWithEmailResult(User user, boolean credentialsEmailSent) {
            this.user = user;
            this.credentialsEmailSent = credentialsEmailSent;
        }
    }

    public HealthStatus getHealth() throws Exception {
        JsonNode root = api.call(api.request("GET", "/health", null), 200);
        Map<String, String> services = new LinkedHashMap<>();
        JsonNode svcNode = root.path("services");
        if (svcNode.isObject()) {
            svcNode.fields().forEachRemaining(e -> services.put(e.getKey(), e.getValue().asText("DOWN")));
        }
        return new HealthStatus(root.path("status").asText("UNKNOWN"), services);
    }

    public User login(String email, String password, boolean rememberMe) throws Exception {
        api.setRememberMe(rememberMe);
        JsonNode root = api.call(api.request("POST", "/auth/login",
                Map.of("email", email, "password", password)), 200);
        api.setTokens(root.get("accessToken").asText(), root.get("refreshToken").asText());
        User user = api.getMapper().treeToValue(root.get("user"), User.class);
        SessionManager.getInstance().setCurrentUser(user);
        return user;
    }

    public User registerBuyer(String name, String email, String password) throws Exception {
        return registerBuyer(name, email, password, null, null, false);
    }

    public User registerBuyer(String name, String email, String password,
                              String phone, LocalDate birthDate, boolean acceptedTerms) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("email", email);
        body.put("password", password);
        putIfNotBlank(body, "phone", phone);
        if (birthDate != null) {
            body.put("birthDate", birthDate.toString());
        }
        if (acceptedTerms) {
            body.put("acceptedTerms", true);
        }
        JsonNode root = api.call(api.request("POST", "/auth/register", body), 201);
        return api.getMapper().treeToValue(root, User.class);
    }

    public void logout() {
        String rt = api.getRefreshToken();
        if (rt != null && !rt.isBlank()) {
            try {
                api.call(api.request("POST", "/auth/logout", Map.of("refreshToken", rt)), 204);
            } catch (Exception ignored) {
            }
        }
        api.clearTokens();
        SessionManager.getInstance().clear();
    }

    public User getMe() throws Exception {
        JsonNode root = api.call(api.request("GET", "/users/me", null), 200);
        User user = api.getMapper().treeToValue(root, User.class);
        SessionManager.getInstance().setCurrentUser(user);
        return user;
    }

    public User tryRestoreSession() {
        if (!api.hasSavedRefreshToken()) {
            return null;
        }
        try {
            if (api.refresh(false)) {
                return getMe();
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            api.clearTokens();
        } catch (Exception ignored) {
            api.clearTokens();
        }
        return null;
    }

    public static boolean isPasswordWithinByteLimit(String password) {
        if (password == null) {
            return false;
        }
        return password.length() >= 8 && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public void changePassword(String currentPassword, String newPassword) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("currentPassword", currentPassword);
        body.put("newPassword", newPassword);
        if (api.getRefreshToken() != null && !api.getRefreshToken().isBlank()) {
            body.put("refreshToken", api.getRefreshToken());
        }
        api.call(api.request("PUT", "/users/me/password", body), 204);
        User current = SessionManager.getInstance().getCurrentUser();
        if (current != null) {
            current.setMustChangePassword(false);
        }
    }

    public PageResult<User> adminListUsers(String role, String status, String q, boolean includeDeleted,
                                           int page, int pageSize) throws Exception {
        StringBuilder qs = new StringBuilder("?page=" + page + "&pageSize=" + pageSize);
        if (role != null && !role.isBlank()) qs.append("&role=").append(role);
        if (status != null && !status.isBlank()) qs.append("&status=").append(status);
        if (q != null && !q.isBlank()) qs.append("&q=").append(URLEncoder.encode(q, StandardCharsets.UTF_8));
        if (includeDeleted) qs.append("&includeDeleted=true");

        JsonNode root = api.call(api.request("GET", "/admin/users" + qs, null), 200);
        return parseUserPage(root);
    }

    public User adminChangeUserStatus(long userId, String status) throws Exception {
        JsonNode root = api.call(api.request("PATCH", "/admin/users/" + userId + "/status",
                Map.of("status", status)), 200);
        return api.getMapper().treeToValue(root, User.class);
    }

    public void adminDeleteUser(long userId) throws Exception {
        api.call(api.request("DELETE", "/admin/users/" + userId, null), 204);
    }

    public CreatedWithEmailResult adminRegisterOrganizer(String name, String email, String organizationName) throws Exception {
        return adminRegisterOrganizer(name, email, organizationName, null, null, null, null, null, null, null);
    }

    public CreatedWithEmailResult adminRegisterOrganizer(String name, String email, String organizationName,
                                                         String phone, String taxId, String businessName,
                                                         String businessAddress, String businessCity,
                                                         String websiteUrl, String organizerDescription) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("email", email);
        body.put("organizationName", organizationName);
        putIfNotBlank(body, "phone", phone);
        putIfNotBlank(body, "taxId", taxId);
        putIfNotBlank(body, "businessName", businessName);
        putIfNotBlank(body, "businessAddress", businessAddress);
        putIfNotBlank(body, "businessCity", businessCity);
        putIfNotBlank(body, "websiteUrl", websiteUrl);
        putIfNotBlank(body, "organizerDescription", organizerDescription);
        JsonNode root = api.call(api.request("POST", "/admin/organizers", body), 201);
        User user = api.getMapper().treeToValue(root.get("user"), User.class);
        boolean sent = root.path("credentialsEmailSent").asBoolean(false);
        return new CreatedWithEmailResult(user, sent);
    }

    public PageResult<User> listMyStaff(String status, int page, int pageSize) throws Exception {
        StringBuilder qs = new StringBuilder("?page=" + page + "&pageSize=" + pageSize);
        if (status != null && !status.isBlank()) qs.append("&status=").append(status);
        JsonNode root = api.call(api.request("GET", "/organizer/staff" + qs, null), 200);
        return parseUserPage(root);
    }

    public CreatedWithEmailResult registerMyStaff(String name, String email) throws Exception {
        return registerMyStaff(name, email, null, null);
    }

    public CreatedWithEmailResult registerMyStaff(String name, String email, String phone, String jobTitle) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("email", email);
        putIfNotBlank(body, "phone", phone);
        putIfNotBlank(body, "jobTitle", jobTitle);
        JsonNode root = api.call(api.request("POST", "/organizer/staff", body), 201);
        User user = api.getMapper().treeToValue(root.get("user"), User.class);
        boolean sent = root.path("credentialsEmailSent").asBoolean(false);
        return new CreatedWithEmailResult(user, sent);
    }

    private static void putIfNotBlank(Map<String, Object> map, String key, String value) {
        if (value != null && !value.isBlank()) {
            map.put(key, value.trim());
        }
    }

    private PageResult<User> parseUserPage(JsonNode root) throws Exception {
        List<User> items = new ArrayList<>();
        for (JsonNode n : root.path("items")) {
            items.add(api.getMapper().treeToValue(n, User.class));
        }
        return new PageResult<>(
                items,
                root.path("page").asInt(1),
                root.path("pageSize").asInt(20),
                root.path("totalItems").asInt(items.size()),
                root.path("totalPages").asInt(1)
        );
    }
}
