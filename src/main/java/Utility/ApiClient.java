package Utility;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import okhttp3.*;

import java.io.IOException;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ApiClient {

    private static ApiClient instance;
    private final OkHttpClient client;
    private final Gson gson;
    private String baseUrl = "http://localhost:8081/api/desktop";
    private String token;

    private ApiClient() {
        client = new OkHttpClient.Builder()
                .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .build();
        gson = new Gson();
    }

    public static synchronized ApiClient getInstance() {
        if (instance == null) instance = new ApiClient();
        return instance;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getToken() {
        return token;
    }

    // ---------- AUTHENTICATION ----------
    public String login(String email, String password) throws IOException {
        JsonObject json = new JsonObject();
        json.addProperty("email", email);
        json.addProperty("password", password);
        RequestBody body = RequestBody.create(json.toString(), MediaType.parse("application/json"));
        Request request = new Request.Builder()
                .url(baseUrl + "/auth/login")  // ✅ Use baseUrl, not hardcoded URL
                .post(body)
                .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("Login failed: " + response.code() + " - " + response.message());
            }
            String resp = response.body().string();
            JsonObject obj = gson.fromJson(resp, JsonObject.class);
            String token = obj.get("token").getAsString();
            this.token = token;  // ✅ Auto-set the token
            return token;
        }
    }

    // ---------- GENERIC GET ----------
    public <T> T get(String path, Class<T> responseType) throws IOException {
        Request request = new Request.Builder()
                .url(baseUrl + path)
                .header("Authorization", "Bearer " + token)
                .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("HTTP " + response.code() + ": " + response.message());
            }
            String body = response.body().string();
            return gson.fromJson(body, responseType);
        }
    }

    // ---------- POST RAW ----------
  public String postRaw(String path, String jsonBody) throws IOException {
    RequestBody body = RequestBody.create(jsonBody, MediaType.parse("application/json"));
    Request request = new Request.Builder()
            .url(baseUrl + path)
            .post(body)
            .build();
    try (Response response = client.newCall(request).execute()) {
        String responseBody = response.body() != null ? response.body().string() : "";
        
        // Log the response for debugging
        System.out.println("Response code: " + response.code());
        System.out.println("Response body: " + responseBody);
        
        if (!response.isSuccessful()) {
            throw new IOException("HTTP " + response.code() + ": " + response.message() + " - Body: " + responseBody);
        }
        return responseBody;
    }
}

    // ---------- GENERIC GET FOR LISTS ----------
  public <T> List<T> getList(String path, Class<T> elementType) throws IOException {
    Request request = new Request.Builder()
            .url(baseUrl + path)
            .header("Authorization", "Bearer " + token)
            .build();
    try (Response response = client.newCall(request).execute()) {
        String body = response.body() != null ? response.body().string() : "";
        
        // Debug
        System.out.println("GET " + path + " - Response code: " + response.code());
        System.out.println("Response body: " + (body.length() > 200 ? body.substring(0, 200) + "..." : body));
        
        if (!response.isSuccessful()) {
            throw new IOException("HTTP " + response.code() + ": " + response.message() + " - Body: " + body);
        }
        
        // Check if response is empty
        if (body == null || body.trim().isEmpty()) {
            return new ArrayList<>();
        }
        
        // Try to parse
        try {
            Type listType = TypeToken.getParameterized(List.class, elementType).getType();
            return gson.fromJson(body, listType);
        } catch (Exception e) {
            System.err.println("Failed to parse JSON: " + e.getMessage());
            System.err.println("Raw response: " + body);
            return new ArrayList<>(); // Return empty list instead of failing
        }
    }
}

    // ---------- GENERIC POST ----------
 // In ApiClient.java - update the post method
public <T> T post(String path, Object bodyObject, Class<T> responseType) throws IOException {
    String json = gson.toJson(bodyObject);
    System.out.println("📤 POST " + path + " - Request: " + json);
    
    RequestBody body = RequestBody.create(json, MediaType.parse("application/json"));
    Request request = new Request.Builder()
            .url(baseUrl + path)
            .post(body)
            .header("Authorization", "Bearer " + token)
            .build();
    
    try (Response response = client.newCall(request).execute()) {
        String respBody = response.body() != null ? response.body().string() : "";
        
        System.out.println("📥 POST " + path + " - Response code: " + response.code());
        System.out.println("📥 Response body: " + (respBody.length() > 200 ? respBody.substring(0, 200) + "..." : respBody));
        
        if (!response.isSuccessful()) {
            throw new IOException("HTTP " + response.code() + ": " + response.message() + " - Body: " + respBody);
        }
        
        // Check if response is empty
        if (respBody == null || respBody.trim().isEmpty()) {
            return null;
        }
        
        try {
            // Try to parse as JSON
            return gson.fromJson(respBody, responseType);
        } catch (Exception e) {
            System.err.println("Failed to parse JSON response: " + e.getMessage());
            System.err.println("Raw response: " + respBody);
            return null;
        }
    }
}

    // ---------- POST WITHOUT RESPONSE ----------
    public void postVoid(String path, Object bodyObject) throws IOException {
        String json = gson.toJson(bodyObject);
        RequestBody body = RequestBody.create(json, MediaType.parse("application/json"));
        Request request = new Request.Builder()
                .url(baseUrl + path)
                .post(body)
                .header("Authorization", "Bearer " + token)
                .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("HTTP " + response.code() + ": " + response.message());
            }
        }
    }
}