package com.moodland.infrastructure.http;

import com.moodland.infrastructure.json.Json;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

/** Small JSON-over-HTTPS client shared by every public API adapter. */
public final class HttpJsonClient {

    private static final String USER_AGENT = "moodland/1.0.0 (desktop modpack manager)";
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public JsonNode get(URI uri) {
        return getOptional(uri).orElseThrow(() -> new ApiException("No encontrado: " + uri, 404, null));
    }

    /** Empty for 204/404 answers. */
    public Optional<JsonNode> getOptional(URI uri) {
        var response = send(request(uri).GET().build());
        if (response.statusCode() == 204 || response.statusCode() == 404) {
            close(response.body());
            return Optional.empty();
        }
        return Optional.of(parse(uri, response));
    }

    public JsonNode post(URI uri, Object body) {
        var json = Json.mapper().writeValueAsString(body);
        var request = request(uri).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
        return parse(uri, send(request));
    }

    /** Opens a download stream; the caller must close it. */
    public InputStream download(URI uri) {
        var response = send(request(uri).timeout(Duration.ofMinutes(5)).GET().build());
        if (response.statusCode() >= 400) {
            close(response.body());
            throw new ApiException("Descarga fallida (" + response.statusCode() + ")", response.statusCode(), null);
        }
        return response.body();
    }

    private static HttpRequest.Builder request(URI uri) {
        if (!"https".equals(uri.getScheme())) {
            throw new IllegalArgumentException("Solo se permite HTTPS: " + uri);
        }
        return HttpRequest.newBuilder(uri).timeout(TIMEOUT).header("User-Agent", USER_AGENT).header("Accept", "application/json");
    }

    private HttpResponse<InputStream> send(HttpRequest request) {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (IOException e) {
            throw new ApiException("Sin conexión con " + request.uri().getHost(), 0, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException("Petición cancelada", 0, e);
        }
    }

    private static JsonNode parse(URI uri, HttpResponse<InputStream> response) {
        try (var body = response.body()) {
            if (response.statusCode() >= 400) {
                throw new ApiException("%s respondió %d".formatted(uri.getHost(), response.statusCode()), response.statusCode(), null);
            }
            return Json.mapper().readTree(body);
        } catch (IOException | JacksonException e) {
            throw new ApiException("Respuesta inválida de " + uri.getHost(), response.statusCode(), e);
        }
    }

    private static void close(InputStream body) {
        try {
            body.close();
        } catch (IOException _) {
            // nothing to do
        }
    }
}
