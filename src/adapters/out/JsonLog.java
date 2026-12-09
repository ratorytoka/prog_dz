package adapters.out;

import adapters.Json;
import domain.Events;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.ConsoleHandler;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

public final class JsonLog implements Events, AutoCloseable {
    private final Logger logger = Logger.getAnonymousLogger();
    private final Handler handler;

    public JsonLog(Path path) {
        Handler output;
        try {
            Files.createDirectories(path.toAbsolutePath().getParent());
            output = new FileHandler(path.toString().replace("%", "%%"), true);
            output.setEncoding(StandardCharsets.UTF_8.name());
        } catch (IOException e) {
            output = new ConsoleHandler();
        }

        handler = output;
        handler.setFormatter(new Formatter() {
            @Override
            public String format(LogRecord row) {
                return row.getMessage() + "\n";
            }
        });
        logger.setUseParentHandlers(false);
        logger.addHandler(handler);
        if (handler instanceof ConsoleHandler) {
            log("log_open_failed", null);
        }
    }

    @Override
    public void log(String event, String id) {
        // в лог идут только служ. поля
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("time", Instant.now().toString());
        fields.put("event", event);
        if (id != null) {
            fields.put("id", id);
        }
        logger.info(Json.write(fields));
    }

    @Override
    public void close() {
        logger.removeHandler(handler);
        handler.close();
    }
}
