package adapters.out;

import adapters.Json;
import domain.DeliveryPort;
import domain.Review;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class HttpDelivery implements DeliveryPort {
    private final HttpClient client;
    private final URI qualityUrl;
    private final Duration timeout;

    public HttpDelivery(URI qualityUrl, Duration timeout) {
        this.qualityUrl = qualityUrl;
        this.timeout = timeout;
        client = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    @Override
    public void send(Review review) throws IOException, InterruptedException {
        String json = Json.write(Map.of("id", review.id(), "text", review.text(), "rating", review.rating()));
        HttpRequest req = request(qualityUrl.resolve(review.id())).PUT(HttpRequest.BodyPublishers.ofString(json)).build();
        HttpResponse<String> response = receive(req);
        checkStatus(response.statusCode());

        // подтв. должно быть с тем же id
        try {
            if (!review.id().equals(Json.read(response.body()).path("id").textValue())) {
                throw new IOException("Другой ID в подтверждении.");
            }
        } catch (IllegalArgumentException e) {
            throw new IOException("Неверный JSON в подтверждении.", e);
        }
    }

    private HttpResponse<String> receive(HttpRequest req) throws IOException, InterruptedException {
        CompletableFuture<HttpResponse<String>> reply = client.sendAsync(req, HttpResponse.BodyHandlers.ofString());
        try {
            // ждём весь ответ, включая тело
            return reply.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            reply.cancel(true);
            throw new IOException("Истекло время ожидания подтверждения.", e);
        } catch (ExecutionException e) {
            throw new IOException("Ошибка при отправке.", e.getCause());
        } catch (InterruptedException e) {
            reply.cancel(true);
            throw e;
        }
    }

    private HttpRequest.Builder request(URI uri) {
        return HttpRequest.newBuilder(uri).timeout(timeout).header("Content-Type", "application/json");
    }

    private void checkStatus(int status) throws IOException {
        if (status < 200 || status >= 300) {
            throw new IOException("Сервис вернул ошибку.");
        }
    }
}
