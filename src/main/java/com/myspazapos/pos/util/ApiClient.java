package com.myspazapos.pos.util;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import okhttp3.*;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

/**
 * Singleton API client for communicating with the MySpazaPOS backend.
 * Uses OkHttp for HTTP and Gson for JSON serialization/deserialization.
 */
public class ApiClient {

    private static ApiClient instance;
    private final OkHttpClient client;
    private final Gson gson;
    private String baseUrl = loadBaseUrl();
    /** Explicit opt-in for plain-HTTP loopback development; never set in a shipped build. */
    private static final boolean ALLOW_INSECURE_LOCAL =
            Boolean.getBoolean("spazahub.allowInsecure");

    private String token;
    /** Licence key the terminal was activated with; used to re-issue an expired token. */
    private String licenseKey;
private ApiClient() {
    this.client = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();
    this.gson = new Gson();
    this.baseUrl = loadBaseUrl();
}

    public static synchronized ApiClient getInstance() {
        if (instance == null) {
            instance = new ApiClient();
        }
        return instance;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getToken() {
        return token;
    }

    public void setLicenseKey(String licenseKey) {
        this.licenseKey = licenseKey;
    }

    /**
     * The site root, with the API path stripped.
     *
     * <p>Lets desktop screens link to pages on the same deployment (help, support) instead of
     * hardcoding a host that would be wrong for a self-hosted shop.
     */
    public String getServerOrigin() {
        if (baseUrl == null || baseUrl.isBlank()) {
            return null;
        }
        String origin = baseUrl.trim();
        int apiIndex = origin.indexOf("/api/");
        if (apiIndex > 0) {
            origin = origin.substring(0, apiIndex);
        }
        return origin.endsWith("/") ? origin.substring(0, origin.length() - 1) : origin;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    /**
     * Refuses to send a shop's data over an unencrypted connection.
     *
     * <p>Every request carries a bearer token, and the bodies include sales, stock and licence keys.
     * Over plain HTTP any of that is readable by anything sharing the network - which in a shop is
     * usually a customer's phone on the same Wi-Fi.
     *
     * <p>Local development is the one legitimate exception, and it has to be asked for explicitly
     * with {@code -Dspazahub.allowInsecure=true} so it cannot happen by accident in a shipped build.
     */
    private static void requireSecure(String url) {
        if (url == null) {
            return;
        }
        String lower = url.toLowerCase(java.util.Locale.ROOT);
        if (lower.startsWith("https://")) {
            return;
        }
        if (ALLOW_INSECURE_LOCAL && isLoopback(lower)) {
            return;
        }
        throw new IllegalStateException(
                "Refusing to send shop data over an unencrypted connection: " + url
                        + ". Use an https:// server URL. For local development only, start the till "
                        + "with -Dspazahub.allowInsecure=true and point it at a loopback address.");
    }

    /** True for the addresses a developer machine can legitimately use over plain HTTP. */
    private static boolean isLoopback(String url) {
        return url.startsWith("http://localhost") || url.startsWith("http://127.0.0.1")
                || url.startsWith("http://[::1]") || url.startsWith("http://10.0.2.2");
    }

    // ==================== AUTHENTICATION ====================

    public String login(String email, String password) throws IOException {
        JsonObject payload = new JsonObject();
        payload.addProperty("email", email);
        payload.addProperty("password", password);

        RequestBody body = RequestBody.create(payload.toString(), MediaType.parse("application/json"));
        String loginUrl = baseUrl + "/auth/login";
        // The body here is an email and a password. Sending it over plain HTTP hands both to anyone
        // listening, so the check is applied before the request is built, not after.
        requireSecure(loginUrl);
        Request request = new Request.Builder()
                .url(loginUrl)
                .post(body)
                .build();

        try (Response response = client.newCall(request).execute()) {
            String responseBody = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                throw new IOException("Login failed (" + response.code() + "): " + responseBody);
            }
            JsonObject json = gson.fromJson(responseBody, JsonObject.class);
            if (!json.has("token")) {
                throw new IOException("Invalid login response: missing 'token' field");
            }
            this.token = json.get("token").getAsString();
            return this.token;
        }
    }

    // ==================== GET REQUESTS ====================

    public <T> T get(String path, Class<T> responseType) throws IOException {
        try (Response response = execute(path, "GET", null)) {
            return handleResponse(response, responseType);
        }
    }

    public <T> List<T> getList(String path, Class<T> elementType) throws IOException {
        try (Response response = execute(path, "GET", null)) {
            String body = response.body() != null ? response.body().string() : "";
   
      
            if (!response.isSuccessful()) {
                throw new ApiHttpException(response.code(),
                        "GET " + path + " failed (" + response.code() + "): " + body);
            }
            if (body == null || body.trim().isEmpty() || body.trim().equals("null")) {
                return new ArrayList<>();
            }
            try {
                Type listType = TypeToken.getParameterized(List.class, elementType).getType();
                return gson.fromJson(body, listType);
            } catch (Exception e) {
                throw new IOException("Failed to parse JSON response: " + e.getMessage(), e);
            }
        }
    }

    // ==================== POST REQUESTS ====================

    public <T> T post(String path, Object bodyObject, Class<T> responseType) throws IOException {
        String jsonBody = gson.toJson(bodyObject);
        try (Response response = execute(path, "POST", jsonBody)) {
            return handleResponse(response, responseType);
        }
    }

    public void postVoid(String path, Object bodyObject) throws IOException {
        String jsonBody = gson.toJson(bodyObject);
        try (Response response = execute(path, "POST", jsonBody)) {
            if (!response.isSuccessful()) {
                String body = response.body() != null ? response.body().string() : "";
                throw new ApiHttpException(response.code(),
                        "POST " + path + " failed (" + response.code() + "): " + body);
            }
        }
    }

    // ==================== POST RAW ====================

    public String postRaw(String path, String jsonBody) throws IOException {
        try (Response response = execute(path, "POST", jsonBody)) {
            String body = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                throw new ApiHttpException(response.code(),
                        "POST " + path + " failed (" + response.code() + "): " + body);
            }
            return body;
        }
    }

    // ==================== PRIVATE HELPERS ====================

    /**
     * Runs an authenticated call, renewing the token once if the server rejects it.
     *
     * <p>Tokens live for 24 hours. Without this, a till that stayed open overnight - or simply the
     * next morning - got a 401 on every call and could not load products or record a sale, with no
     * way back except deleting the licence file.
     */
    private Response execute(String path, String method, String jsonBody) throws IOException {
        checkToken();
        Response response = client.newCall(buildRequest(path, method, jsonBody)).execute();
        if (response.code() == 401 && renewToken()) {
            response.close();
            return client.newCall(buildRequest(path, method, jsonBody)).execute();
        }
        return response;
    }

    /**
     * Exchanges the stored licence key for a fresh token.
     *
     * @return true when a new token was obtained and installed
     */
    public synchronized boolean renewToken() {
        if (licenseKey == null || licenseKey.isEmpty()) {
            return false;
        }
        try {
            JsonObject payload = new JsonObject();
            payload.addProperty("licenseKey", licenseKey);
            // Public endpoint: goes straight to the client so it cannot recurse through execute().
            String body = postRawPublic("/auth/token", payload.toString());
            JsonObject result = gson.fromJson(body, JsonObject.class);
            if (result == null || !result.has("token")) {
                return false;
            }
            this.token = result.get("token").getAsString();
            LicenseManager.updateApiToken(this.token);
            Log.info("🔄 API token renewed.");
            return true;
        } catch (Exception e) {
            Log.info("⚠️ Token renewal failed: " + e.getMessage());
            return false;
        }
    }

    private Request buildRequest(String path, String method, String jsonBody) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException(
                    "No server URL is configured. Set it in " + System.getProperty("user.home")
                            + "/.spazahub/config.properties, config.properties, or -Dspazahub.server.url.");
        }
        String target = baseUrl + path;
        requireSecure(target);
        Request.Builder builder = new Request.Builder()
                .url(target)
                // Without this the server cannot tell a fetch() from a page request, so it answers
                // with an HTML redirect instead of the JSON error the till can actually read.
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + token);
        if ("POST".equalsIgnoreCase(method)) {
            RequestBody body = RequestBody.create(
                    jsonBody != null ? jsonBody : "",
                    MediaType.parse("application/json")
            );
            builder.post(body);
        } else {
            builder.get();
        }
        return builder.build();
    }

    private <T> T handleResponse(Response response, Class<T> responseType) throws IOException {
        String body = response.body() != null ? response.body().string() : "";
        if (!response.isSuccessful()) {
            // Typed so callers can tell a refusal from a dead connection: only the latter is
            // something an offline till should queue and retry.
            throw new ApiHttpException(response.code(),
                    "HTTP " + response.code() + ": " + (body.isEmpty() ? response.message() : body));
        }
        if (body == null || body.trim().isEmpty() || body.trim().equals("null")) {
            return null;
        }
        try {
            return gson.fromJson(body, responseType);
        } catch (Exception e) {
            throw new IOException("Failed to parse JSON response: " + e.getMessage(), e);
        }
    }

    private void checkToken() {
        if (token == null || token.isEmpty()) {
            throw new IllegalStateException("Not authenticated. Call login() first.");
        }
    }
    
    /**
 * Send a POST request to a public endpoint (no token required).
 * Used for /auth/token and /auth/login.
     * @param path
     * @param jsonBody
     * @return 
     * @throws java.io.IOException 
 */
public String postRawPublic(String path, String jsonBody) throws IOException {
    RequestBody body = RequestBody.create(jsonBody, MediaType.parse("application/json"));
    String target = baseUrl + path;
    requireSecure(target);
    Request request = new Request.Builder()
            .url(target)
            .post(body)
            .build();
    try (Response response = client.newCall(request).execute()) {
        String responseBody = response.body() != null ? response.body().string() : "";
        if (!response.isSuccessful()) {
            throw new IOException("HTTP " + response.code() + ": " + response.message() + " - Body: " + responseBody);
        }
        return responseBody;
    }
}

/** Environment variable that points a terminal at its backend. Set per deployment. */
    private static final String SERVER_URL_ENV = "SPAZAHUB_SERVER_URL";

/**
 * Trims a configured URL and drops a trailing slash, so paths can be appended safely.
 *
 * <p>A pasted value ending in "/" used to produce "//sales", which some proxies reject.
 */
private static String normalizeUrl(String url) {
    String trimmed = url == null ? null : url.trim();
    if (trimmed == null || trimmed.isEmpty()) {
        return trimmed;
    }
    while (trimmed.endsWith("/")) {
        trimmed = trimmed.substring(0, trimmed.length() - 1);
    }
    return trimmed;
}

private static String loadBaseUrl() {
    // An explicit override always wins: it is how a packaged terminal is pointed at production
    // without editing the jar, e.g. SPAZAHUB_SERVER_URL=https://myspazapos.co.za/api/desktop
    String fromEnv = System.getenv(SERVER_URL_ENV);
    if (fromEnv != null && !fromEnv.isBlank()) {
        Log.info("🌐 Using server URL from " + SERVER_URL_ENV + ": " + fromEnv);
        return normalizeUrl(fromEnv);
    }

    String url = System.getProperty("spazahub.server.url");
    if (url != null && !url.isEmpty()) {
        Log.info("🌐 Using server URL from system property: " + url);
        return normalizeUrl(url);
    }

    // 
    Path userConfig = Paths.get(System.getProperty("user.home"), ".spazahub", "config.properties");
    if (Files.exists(userConfig)) {
        try (InputStream is = Files.newInputStream(userConfig)) {
            Properties props = new Properties();
            props.load(is);
            String serverUrl = props.getProperty("server.url");
            if (serverUrl != null && !serverUrl.isEmpty()) {
                Log.info("🌐 Using server URL from user config: " + serverUrl);
                return normalizeUrl(serverUrl);
            }
        } catch (IOException ignored) {}
    }

    //local config (./config.properties)
    Path localConfig = Paths.get("config.properties");
    if (Files.exists(localConfig)) {
        try (InputStream is = Files.newInputStream(localConfig)) {
            Properties props = new Properties();
            props.load(is);
            String serverUrl = props.getProperty("server.url");
            if (serverUrl != null && !serverUrl.isEmpty()) {
                Log.info("🌐 Using server URL from local config: " + serverUrl);
                return normalizeUrl(serverUrl);
            }
        } catch (IOException ignored) {}
    }

    //  Fallback to bundled config (inside the JAR)
    try (InputStream is = ApiClient.class.getResourceAsStream("/config/config.properties")) {
        if (is != null) {
            Properties props = new Properties();
            props.load(is);
            String serverUrl = props.getProperty("server.url");
            if (serverUrl != null && !serverUrl.isEmpty()) {
                Log.info("🌐 Using server URL from bundled config: " + serverUrl);
                return serverUrl;
            }
        }
    } catch (IOException ignored) {}

    // No silent localhost fallback: a build that ships without a configured server should stop
    // with an explanation instead of quietly sending a shop's sales to a machine that is not there.
    Log.info("❌ No server URL configured.");
    return null;
}

}