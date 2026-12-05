package com.linkpulse.service;

import com.linkpulse.config.AppProperties;
import java.net.URI;
import java.net.URISyntaxException;
import org.springframework.stereotype.Component;

@Component
public class UrlValidator {

    public static final int MAX_LENGTH = 2048;

    private final String ownHost;

    public UrlValidator(AppProperties props) {
        String host = null;
        try {
            host = new URI(props.baseUrl()).getHost();
        } catch (URISyntaxException ignored) {
            // an unusable base URL simply disables the self-link check
        }
        this.ownHost = host;
    }

    /** Returns the cleaned URL or throws a 400 ApiException. */
    public String validate(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.badRequest("url is required");
        }
        String url = raw.trim();
        if (url.length() > MAX_LENGTH) {
            throw ApiException.badRequest("url must be at most " + MAX_LENGTH + " characters");
        }
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw ApiException.badRequest("url is not a valid URL");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw ApiException.badRequest("Only http and https URLs can be shortened");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw ApiException.badRequest("url must contain a host name");
        }
        if (ownHost != null && ownHost.equalsIgnoreCase(host)) {
            throw ApiException.badRequest("Cannot shorten a LinkPulse URL (redirect loop)");
        }
        return url;
    }
}
