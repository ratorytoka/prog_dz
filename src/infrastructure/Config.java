package infrastructure;

import java.io.BufferedReader;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;

final class Config {
    private final Properties values = new Properties();
    Config(Path path) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(path)) 
        {
            values.load(reader);
        }
    }

    Path path(String key) {return Path.of(get(key));}

    String get(String key) {
        String value = values.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Нет настройки " + key);
        }
        return value.strip();
    }

    int number(String key) {
        int value = Integer.parseInt(get(key));
        if (value < 1 || value == Integer.MAX_VALUE) 
        {
            throw new IllegalArgumentException("Неверное число в " + key);
        }
        return value;
    }

    Duration seconds(String key) {return Duration.ofSeconds(number(key));}

    URI endpoint(String key) {
        URI uri = URI.create(get(key));
        if (!("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())) || uri.getHost() == null || !uri.getPath().endsWith("/") || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("Неверный адрес в " + key);
        }
        return uri;
    }
}
