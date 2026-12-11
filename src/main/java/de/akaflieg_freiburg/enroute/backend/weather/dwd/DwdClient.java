package de.akaflieg_freiburg.enroute.backend.weather.dwd;

import de.akaflieg_freiburg.enroute.backend.weather.config.WeatherProperties;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Reads directory listings and downloads files from the DWD open data server (or its mock). */
@Slf4j
@Component
public class DwdClient {

    /** Entries of an Apache-style listing; skips "../" and absolute or query links. */
    private static final Pattern LINK = Pattern.compile("href=\"([^\"/.?][^\"/?]*/?)\"");

    private final RestClient restClient;
    private final String modelPath;
    private final long pauseMillis;

    public DwdClient(WeatherProperties properties) {
        var dwd = properties.dwd();
        var httpClient = HttpClient.newBuilder()
                .connectTimeout(dwd.timeout())
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        var requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(dwd.timeout());
        this.restClient = RestClient.builder()
                .baseUrl(dwd.baseUrl())
                .requestFactory(requestFactory)
                .defaultHeader("User-Agent", "enroute-backend")
                .build();
        this.modelPath = dwd.modelPath();
        this.pauseMillis = dwd.downloadPause().toMillis();
        log.info("DWD base Url: {}", dwd.baseUrl());
    }

    /**
     * Names in a directory listing, relative to the model path: files as they are, directories
     * without the trailing slash. Empty if the directory does not exist.
     */
    public Optional<Set<String>> list(String directory) {
        return restClient.get()
                .uri(modelPath + "/" + directory)
                .exchange((request, response) -> {
                    if (response.getStatusCode() == HttpStatus.NOT_FOUND) {
                        return Optional.empty();
                    }
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        throw new DwdException("Listing " + directory + " failed: " + response.getStatusCode());
                    }
                    String html = new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
                    return Optional.of(parseListing(html));
                });
    }

    static Set<String> parseListing(String html) {
        var names = new LinkedHashSet<String>();
        LINK.matcher(html).results()
                .map(match -> URLDecoder.decode(match.group(1), StandardCharsets.UTF_8))
                .map(name -> name.endsWith("/") ? name.substring(0, name.length() - 1) : name)
                .forEach(names::add);
        return names;
    }

    /** Downloads one file (path relative to the model path) after a short pause, to be gentle to the server. */
    public void download(String path, Path target) {
        pause();
        restClient.get()
                .uri(modelPath + "/" + path)
                .exchange((request, response) -> {
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        throw new DwdException("Download of " + path + " failed: " + response.getStatusCode());
                    }
                    try (var body = response.getBody()) {
                        Files.copy(body, target, StandardCopyOption.REPLACE_EXISTING);
                    }
                    return null;
                });
    }

    private void pause() {
        if (pauseMillis <= 0) {
            return;
        }
        try {
            Thread.sleep(pauseMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DwdException("Interrupted while waiting between downloads", e);
        }
    }

    public static class DwdException extends RuntimeException {
        public DwdException(String message) {
            super(message);
        }

        public DwdException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
