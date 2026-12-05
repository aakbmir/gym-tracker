package com.gymtracker.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Hosting platforms and database providers (Render, Neon, Supabase, Fly.io...) hand out the database as
 * DATABASE_URL=postgres://user:password@host:5432/dbname?sslmode=require. Spring wants a JDBC URL with
 * the credentials separate, so this converts it before the app starts. Nothing happens when DATABASE_URL
 * is not set: the app keeps its embedded H2 database.
 */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment env, SpringApplication app) {
        String url = env.getProperty("DATABASE_URL");
        if (!StringUtils.hasText(url)) return;
        env.getPropertySources().addFirst(new MapPropertySource("databaseUrl", convert(url)));
    }

    static Map<String, Object> convert(String databaseUrl) {
        String url = databaseUrl.trim();
        Map<String, Object> props = new LinkedHashMap<>();
        if (url.startsWith("jdbc:")) {
            props.put("spring.datasource.url", url);
            return props;
        }
        URI uri = URI.create(url);
        String scheme = uri.getScheme();
        if (!"postgres".equals(scheme) && !"postgresql".equals(scheme)) {
            throw new IllegalArgumentException("DATABASE_URL must be a postgres:// URL, got scheme " + scheme);
        }
        StringBuilder jdbc = new StringBuilder("jdbc:postgresql://").append(uri.getHost());
        if (uri.getPort() > 0) jdbc.append(':').append(uri.getPort());
        jdbc.append(uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/postgres" : uri.getRawPath());
        String query = jdbcQuery(uri.getRawQuery());
        if (!query.isEmpty()) jdbc.append('?').append(query);
        props.put("spring.datasource.url", jdbc.toString());
        if (uri.getRawUserInfo() != null) {
            String[] parts = uri.getRawUserInfo().split(":", 2);
            props.put("spring.datasource.username", decode(parts[0]));
            props.put("spring.datasource.password", parts.length > 1 ? decode(parts[1]) : "");
        }
        // Small machine, pooled (PgBouncer) connection: keep the pool modest.
        props.put("spring.datasource.hikari.maximum-pool-size", "5");
        return props;
    }

    /** Keeps query parameters, renaming libpq's channel_binding to the JDBC driver's channelBinding. */
    private static String jdbcQuery(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        StringBuilder out = new StringBuilder();
        for (String pair : raw.split("&")) {
            if (pair.isEmpty()) continue;
            if (pair.startsWith("channel_binding=")) pair = "channelBinding=" + pair.substring("channel_binding=".length());
            if (!out.isEmpty()) out.append('&');
            out.append(pair);
        }
        return out.toString();
    }

    private static String decode(String s) { return URLDecoder.decode(s.replace("+", "%2B"), StandardCharsets.UTF_8); }

    @Override
    public int getOrder() { return Ordered.LOWEST_PRECEDENCE; }
}
