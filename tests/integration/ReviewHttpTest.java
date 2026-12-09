package integration;

import adapters.Json;
import adapters.http.ReviewHandler;
import adapters.out.HttpDelivery;
import adapters.out.JsonLog;
import adapters.out.MemoryReviewStore;
import application.AcceptReview;
import application.DeliverReviews;
import com.sun.net.httpserver.HttpServer;
import domain.Review;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ReviewHttpTest {
    @TempDir
    Path dir;

    private final HttpClient client = HttpClient.newHttpClient();
    private final AtomicInteger attempts = new AtomicInteger();
    private HttpServer api;
    private HttpServer quality;
    private JsonLog log;
    private DeliverReviews delivery;
    private volatile int qualityStatus = 200;
    private volatile String ackBody = "{\"id\":\"r1\"}";
    private volatile String received;

    @BeforeEach
    void start() throws IOException {
        quality = server();
        quality.createContext("/critical-reviews/", exchange -> {
            try (exchange) {
                attempts.incrementAndGet();
                received = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                byte[] body = ackBody.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(qualityStatus, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        quality.start();

        log = new JsonLog(dir.resolve("reviews.jsonl"));
        MemoryReviewStore store = new MemoryReviewStore();
        AcceptReview accept = new AcceptReview(store, log, 64, 4000, 1, 5, 2);
        HttpDelivery sender = new HttpDelivery(uri(quality, "/critical-reviews/"), Duration.ofSeconds(3));
        delivery = new DeliverReviews(store, sender, log);
        api = server();
        api.createContext("/", new ReviewHandler(accept, log, 300));
        api.start();
    }

    @AfterEach
    void stop() {
        if (api != null) {
            api.stop(0);
        }
        if (quality != null) {
            quality.stop(0);
        }
        if (log != null) {
            log.close();
        }
    }

    // приём, подтв. по id и повторный post
    @Test
    void sendsCriticalReviewAndKeepsStatus() throws Exception {
        String review = "{\"id\":\"r1\",\"text\":\"имя и адрес\",\"rating\":2}";
        HttpResponse<String> response = post(review);
        assertEquals(200, response.statusCode());
        assertEquals("pending", Json.read(response.body()).path("status").asText());
        delivery.sendPending();

        assertEquals("r1", Json.read(received).path("id").asText());
        assertEquals("имя и адрес", Json.read(received).path("text").asText());
        assertEquals(2, Json.read(received).path("rating").asInt());
        assertEquals("delivered", Json.read(post(review).body()).path("status").asText());
        delivery.sendPending();
        assertEquals(1, attempts.get());

        String logs = Files.readString(dir.resolve("reviews.jsonl"));
        assertTrue(logs.contains("review_pending"));
        assertTrue(logs.contains("review_delivered"));
        assertTrue(logs.contains("r1"));
        assertFalse(logs.contains("имя и адрес"));
    }

    // ошибка службы и чужой id в подтв.
    @Test
    void waitsForCorrectAcknowledgement() throws Exception {
        String review = "{\"id\":\"r1\",\"text\":\"брак\",\"rating\":1}";
        post(review);
        qualityStatus = 503;
        delivery.sendPending();
        assertEquals("pending", Json.read(post(review).body()).path("status").asText());

        qualityStatus = 200;
        ackBody = "{\"id\":\"other\"}";
        delivery.sendPending();
        assertEquals("pending", Json.read(post(review).body()).path("status").asText());

        ackBody = "broken";
        delivery.sendPending();
        assertEquals("pending", Json.read(post(review).body()).path("status").asText());

        ackBody = "{\"id\":\"r1\"}";
        delivery.sendPending();
        assertEquals("delivered", Json.read(post(review).body()).path("status").asText());
        assertEquals(4, attempts.get());
    }

    // обычная оценка и неверные запросы
    @Test
    void ignoresHighRatingAndRejectsInvalidRequests() throws Exception {
        assertEquals("ignored", Json.read(post("{\"id\":\"r1\",\"text\":\"текст\",\"rating\":5}").body())
                .path("status").asText());
        assertEquals("id_conflict", Json.read(post("{\"id\":\"r1\",\"text\":\"другой\",\"rating\":5}").body())
                .path("code").asText());
        assertEquals(400, post("{\"id\":\"r2\",\"text\":\"текст\",\"rating\":2.5}").statusCode());
        assertEquals(400, post("{\"id\":").statusCode());
        assertEquals(400, post("{\"id\":\"r2\",\"text\":\"" + "x".repeat(300) + "\",\"rating\":2}").statusCode());

        delivery.sendPending();
        assertEquals(0, attempts.get());
    }

    // неверный метод, путь и тип тела
    @Test
    void rejectsWrongMethodPathAndContentType() throws Exception {
        HttpRequest get = HttpRequest.newBuilder(uri(api, "/reviews")).GET().build();
        HttpRequest wrongPath = HttpRequest.newBuilder(uri(api, "/wrong")).GET().build();
        HttpRequest wrongType = HttpRequest.newBuilder(uri(api, "/reviews"))
                .POST(HttpRequest.BodyPublishers.ofString("{}")).build();

        assertEquals(405, client.send(get, HttpResponse.BodyHandlers.discarding()).statusCode());
        assertEquals(404, client.send(wrongPath, HttpResponse.BodyHandlers.discarding()).statusCode());
        assertEquals(400, client.send(wrongType, HttpResponse.BodyHandlers.discarding()).statusCode());
    }

    // таймаут, если тело подтв. не пришло
    @Test
    @Timeout(5)
    void timesOutWhenBodyStalls() throws Exception {
        CountDownLatch headers = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(1);
        quality.createContext("/slow/", exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200, 20);
                exchange.getResponseBody().write('{');
                exchange.getResponseBody().flush();
                headers.countDown();
                done.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        HttpDelivery sender = new HttpDelivery(uri(quality, "/slow/"), Duration.ofSeconds(1));
        try {
            assertThrows(IOException.class, () -> sender.send(new Review("r1", "текст", 2)));
            assertEquals(0, headers.getCount());
        } finally {
            done.countDown();
        }
    }

    private HttpResponse<String> post(String body) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri(api, "/reviews"))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(3))
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpServer server() throws IOException {
        return HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    }

    private URI uri(HttpServer server, String path) {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + path);
    }
}
