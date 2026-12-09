package adapters.http;

import adapters.Json;
import application.AcceptReview;
import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import domain.Events;
import domain.Review;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class ReviewHandler implements HttpHandler {
    private final AcceptReview useCase;
    private final Events events;
    private final int maxBody;

    public ReviewHandler(AcceptReview useCase, Events events, int maxBody) {
        this.useCase = useCase;
        this.events = events;
        this.maxBody = maxBody;
    }

    @Override
    public void handle(HttpExchange exchange) {
        try (exchange) {
            if (!"/reviews".equals(exchange.getRequestURI().getPath())) {
                error(exchange, 404, "not_found", "Такого пути нет.");
            } else if (!"POST".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "POST");
                error(exchange, 405, "method_not_allowed", "Нужен POST.");
            } else {
                accept(exchange);
            }
        } catch (IOException e) {
            events.log("http_io_error", null);
        }
    }

    private void accept(HttpExchange exchange) throws IOException {
        String id = null;
        String response;
        try {
            JsonNode fields = Json.read(readBody(exchange));
            String requestId = fields.path("id").textValue();
            if (useCase.validId(requestId)) {
                id = requestId;
            }
            Review review = toReview(fields);
            String status = useCase.execute(review);
            response = Json.write(Map.of("id", review.id(), "status", status));
        } catch (AcceptReview.IdConflict e) {
            events.log("id_conflict", id);
            error(exchange, 400, "id_conflict", "Этот ID уже использован для другого отзыва.");
            return;
        } catch (IllegalArgumentException e) {
            String event = "invalid_review";
            if (e instanceof Review.InvalidRating) {
                event = "invalid_rating";
            }
            events.log(event, id);
            error(exchange, 400, "invalid_review", e.getMessage());
            return;
        } catch (IOException | RuntimeException e) {
            events.log("internal_error", id);
            error(exchange, 500, "internal_error", "Не удалось обработать отзыв.");
            return;
        }
        respond(exchange, 200, response);
    }

    private String readBody(HttpExchange exchange) throws IOException {
        String type = exchange.getRequestHeaders().getFirst("Content-Type");
        if (type == null || !type.split(";", 2)[0].trim().equalsIgnoreCase("application/json")) {
            throw new IllegalArgumentException("Нужен Content-Type application/json.");
        }
        byte[] bytes = exchange.getRequestBody().readNBytes(maxBody + 1);
        if (bytes.length > maxBody) {
            throw new IllegalArgumentException("Слишком большой запрос.");
        }
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            throw new IllegalArgumentException("Запрос должен быть в UTF-8.");
        }
    }

    private Review toReview(JsonNode fields) {
        JsonNode rating = fields.path("rating");
        if (!rating.isIntegralNumber() || !rating.canConvertToInt()) {
            throw new Review.InvalidRating("Оценка должна быть целым числом.");
        }
        String id = fields.path("id").textValue();
        String text = fields.path("text").textValue();
        if (fields.size() != 3 || id == null || text == null) {
            throw new IllegalArgumentException("Нужны id, text и целая оценка rating.");
        }
        if (!StandardCharsets.UTF_8.newEncoder().canEncode(text)) {
            throw new IllegalArgumentException("Неверные символы в тексте.");
        }
        return new Review(id, text, rating.intValue());
    }

    private void error(HttpExchange exchange, int status, String code, String message) throws IOException {
        respond(exchange, status, Json.write(Map.of("code", code, "message", message)));
    }

    private void respond(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
