package com.yks.shop.agent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 读取本机 backend/.env。这个文件不进 git，用来把密钥交给接口进程。
 */
public class DotEnvLoader implements EnvironmentPostProcessor, Ordered {

    public static void applyToSystemProperties() {
        Path file = new DotEnvLoader().locate();
        if (file == null) {
            return;
        }
        Map<String, Object> values = read(file);
        values.forEach((key, value) -> System.setProperty(key, String.valueOf(value)));
        if (!values.isEmpty()) {
            System.err.println("dotenv loaded " + file.toAbsolutePath() + " keys=" + values.keySet());
        }
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Path file = locate();
        if (file == null) {
            return;
        }
        Map<String, Object> values = read(file);
        if (!values.isEmpty()) {
            environment.getPropertySources().addFirst(new SystemEnvironmentPropertySource("dotenv", values));
            System.err.println("dotenv loaded " + file.toAbsolutePath() + " keys=" + values.keySet());
        }
    }

    private static Map<String, Object> read(Path file) {
        Map<String, Object> values = new LinkedHashMap<>();
        try {
            for (String line : Files.readAllLines(file)) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#") || !trimmed.contains("=")) {
                    continue;
                }
                int split = trimmed.indexOf('=');
                String key = trimmed.substring(0, split).trim();
                String value = stripQuotes(trimmed.substring(split + 1).trim());
                String existing = System.getenv(key);
                String property = System.getProperty(key);
                boolean missing = (existing == null || existing.isBlank()) && (property == null || property.isBlank());
                if (!key.isEmpty() && missing) {
                    values.put(key, value);
                }
            }
        } catch (IOException ex) {
            return Map.of();
        }
        return values;
    }

    private Path locate() {
        for (Path path : List.of(Path.of(".env"), Path.of("backend/.env"))) {
            if (Files.isRegularFile(path)) {
                return path;
            }
        }
        return null;
    }

    private static String stripQuotes(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
