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
    /** Explicit opt-in for plain-HTTP development; never set in a shipped build. */
    private static final boolean ALLOW_INSECURE = AppHome.flag("allowInsecure");

    private static final java.util.concurrent.atomic.AtomicBoolean INSECURE_WARNED =
            new java.util.concurrent.atomic.AtomicBoolean(false);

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
     * <p>Development is the one legitimate exception, and it has to be asked for. The previous rule
     * only allowed loopback, which broke the normal way this is developed: the till on a laptop,
     * the Hub on another machine at a 192.168.x address. A private network address is now accepted
     * too, but only with the opt-in, and never a public host over plain HTTP.
     *
     * <p>The opt-in is read from {@code -Dmyspazapos.allowInsecure=true}, {@code allow.insecure=true}
     * in config.properties, or {@code MYSPAZAPOS_ALLOW_INSECURE=true}. It is logged loudly whenever it
     * takes effect, because a shipped till running with it would be a silent downgrade.
     */
    private static void requireSecure(String url) {
        if (url == null) {
            return;
        }
        String lower = url.toLowerCase(java.util.Locale.ROOT);
        if (lower.startsWith("https://")) {
            return;
        }
        if (insecureAllowed() && isPrivateAddress(lower)) {
            warnOnceAboutInsecure();
            return;
        }
        if (insecureAllowed()) {
            throw new IllegalStateException(
                    "Refusing to send shop data over plain HTTP to a public address: " + url
                            + ". Use an https:// server URL, or point the till at a local or private "
                            + "network address while developing.");
        }
        throw new IllegalStateException(
                "Refusing to send shop data over an unencrypted connection: " + url
                        + ". Use an https:// server URL. While developing against a local or LAN "
                        + "server, set allow.insecure=true in " + AppConfig.file()
                        + " (or start with -Dmyspazapos.allowInsecure=true).");
    }

    /** True when the operator has explicitly said plain HTTP is acceptable on this machine. */
    private static boolean insecureAllowed() {
        return ALLOW_INSECURE
                || AppHome.flag("allowInsecure")
                || AppConfig.getBool("allow.insecure", false)
                || "true".equalsIgnoreCase(AppHome.env("ALLOW_INSECURE"));
    }

    /**
     * True for addresses that only exist on the machine or its own network.
     *
     * <p>Loopback, the emulator host alias, the private IPv4 ranges, single-label hostnames such as
     * {@code devbox}, and the mDNS {@code .local} suffix. Anything else is reachable from the
     * internet and must be TLS.
     */
    private static boolean isPrivateAddress(String url) {
        String host = url.replaceFirst("^https?://", "");
        int slash = host.indexOf('/');
        if (slash >= 0) {
            host = host.substring(0, slash);
        }
        int at = host.indexOf('@');
        if (at >= 0) {
            host = host.substring(at + 1);
        }
        int colon = host.lastIndexOf(':');
        if (colon > 0 && host.indexOf(']') < colon) {
            host = host.substring(0, colon);
        }
        host = host.replace("[", "").replace("]", "");

        if (host.equals("localhost") || host.equals("::1") || host.equals("0.0.0.0")) {
            return true;
        }
        if (host.startsWith("127.") || host.equals("10.0.2.2")) {
            return true;
        }
        if (host.endsWith(".local") || host.endsWith(".localhost")) {
            return true;
        }
        if (!host.contains(".")) {
            // A bare machine name, e.g. "devbox" or "till-server" on the office LAN.
            return true;
        }
        if (host.startsWith("10.") || host.startsWith("192.168.")) {
            return true;
        }
        // 172.16.0.0 - 172.31.255.255
        if (host.startsWith("172.")) {
            String[] parts = host.split("\\.");
            if (parts.length == 4) {
                try {
                    int second = Integer.parseInt(parts[1]);
                    return second >= 16 && second <= 31;
                } catch (NumberFormatException ignored) {
                    return false;
                }
            }
        }
        return false;
    }

    private static void warnOnceAboutInsecure() {
        if (INSECURE_WARNED.compareAndSet(false, true)) {
            Log.warn("Plain HTTP is allowed on this machine (allow.insecure is set). Shop data and "
                    + "the session token are not encrypted - use this for development only.");
        }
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
                            + "/.myspazapos/config.properties, config.properties, or -Dmyspazapos.server.url.");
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

/**
 * Environment variable that points a terminal at its backend. Set per deployment.
 *
 * <p>Read through {@link AppHome#env} so the pre-rename spelling keeps working on machines whose
 * shortcuts were written before the product was renamed.
 */
    private static final String SERVER_URL_ENV = "SERVER_URL";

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
    // without editing the jar, e.g. MYSPAZAPOS_SERVER_URL=https://myspazapos.co.za/api/desktop
    String fromEnv = AppHome.env(SERVER_URL_ENV);
    if (fromEnv != null && !fromEnv.isBlank()) {
        Log.info("🌐 Using server URL from " + SERVER_URL_ENV + ": " + fromEnv);
        return normalizeUrl(fromEnv);
    }

    String url = AppHome.property("server.url");
    if (url != null && !url.isEmpty()) {
        Log.info("🌐 Using server URL from system property: " + url);
        return normalizeUrl(url);
    }

    // The settings screen writes here, so a change takes effect on the next start without editing
    // a file by hand.
    // The user's own configuration outranks anything baked into a package. An installer that
    // shipped with a production address baked in as a system property silently overrode this file,
    // so a developer pointing it at a local server found themselves talking to production - and the
    // payment buttons degraded to "Card payment" because that shop has no gateways there.
    String fromUserConfig = AppConfig.get("server.url", null);
    if (fromUserConfig != null) {
        Log.info("🌐 Using server URL from " + AppConfig.file().getFileName() + ": " + fromUserConfig);
        return normalizeUrl(fromUserConfig);
    }

    // Last resort: the address the package was built with. Named separately from the override so it
    // can only ever be a default, never a decision.
    String packaged = AppHome.property("server.default");
    if (packaged != null && !packaged.isBlank()) {
        Log.info("🌐 Using the server URL this build shipped with: " + packaged);
        return normalizeUrl(packaged);
    }

    // A config.properties beside the working directory, for a portable install.
    Path localConfig = Paths.get("config.properties");
    if (Files.exists(localConfig)) {
        try (InputStream is = Files.newInputStream(localConfig)) {
            Properties props = new Properties();
            props.load(is);
            String serverUrl = props.getProperty("server.url");
            if (serverUrl != null && !serverUrl.isEmpty()) {
                Log.info("🌐 Using server URL from bundled config: " + serverUrl);
                return normalizeUrl(serverUrl);
            }
        } catch (IOException ignored) {
            // A malformed bundled config is not fatal; the next source is tried.
        }
    }

    // No silent localhost fallback: a build that ships without a configured server should stop
    // with an explanation instead of quietly sending a shop's sales to a machine that is not there.
    Log.info("❌ No server URL configured.");
    return null;
}
}
