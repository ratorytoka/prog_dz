package infrastructure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class ConfigTest {
    @TempDir
    Path dir;

    // чтение настроек из файла
    @Test
    void readsSettings() throws Exception {
        Path file = dir.resolve("test.properties");
        Files.writeString(file, "seconds=3\nlog=logs/reviews.jsonl\nurl=http://localhost/reviews/\n");
        Config config = new Config(file);

        assertEquals(Duration.ofSeconds(3), config.seconds("seconds"));
        assertEquals(Path.of("logs/reviews.jsonl"), config.path("log"));
        assertEquals("/reviews/", config.endpoint("url").getPath());
    }

    // пропуск и неверные значения настр.
    @Test
    void rejectsBadSettings() throws Exception {
        Path file = dir.resolve("bad.properties");
        Files.writeString(file, "seconds=0\nurl=http://localhost/reviews\n");
        Config config = new Config(file);

        assertThrows(IllegalArgumentException.class, () -> config.get("port"));
        assertThrows(IllegalArgumentException.class, () -> config.number("seconds"));
        assertThrows(IllegalArgumentException.class, () -> config.endpoint("url"));
    }
}
