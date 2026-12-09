package infrastructure;
import adapters.http.ReviewHandler;
import adapters.out.MemoryReviewStore;
import adapters.out.HttpDelivery;
import adapters.out.JsonLog;
import application.AcceptReview;
import application.DeliverReviews;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

public final class Main {
    public static void main(String[] args) {
        try {
            if (args.length != 1) {throw new IllegalArgumentException("Передайте путь к файлу настроек.");}
            start(new Config(Path.of(args[0])));
        } catch (IOException | IllegalArgumentException e) {
            Logger.getLogger(Main.class.getName()).severe("Ошибка запуска: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void start(Config cfg) throws IOException {
        HttpDelivery client = new HttpDelivery(cfg.endpoint("quality.url"), cfg.seconds("http.timeout.seconds"));
        int minRating = cfg.number("rating.min");
        int maxRating = cfg.number("rating.max");
        int threshold = cfg.number("rating.critical.max");
        if (minRating > threshold || threshold >= maxRating) { throw new IllegalArgumentException("Проверьте диапазон оценок.");}
        int port = cfg.number("server.port");
        int workers = cfg.number("server.threads");
        int maxBody = cfg.number("request.max.bytes");
        long poll = cfg.seconds("poll.seconds").toSeconds();

        JsonLog log = new JsonLog(cfg.path("log.path"));
        MemoryReviewStore store = new MemoryReviewStore();
        HttpServer server = HttpServer.create(new InetSocketAddress(cfg.get("server.host"), port), 0);
        // передаём адаптеры в сценарии при запуске
        AcceptReview accept = new AcceptReview(store, log, cfg.number("id.max.length"), cfg.number("text.max.length"), minRating, maxRating, threshold);
        DeliverReviews deliver = new DeliverReviews(store, client, log);
        ExecutorService httpPool = Executors.newFixedThreadPool(workers);
        ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
        server.createContext("/", new ReviewHandler(accept, log, maxBody));
        server.setExecutor(httpPool);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop(0);
            timer.shutdownNow();
            httpPool.shutdownNow();
            log.close();
        }));

        server.start();
        // пробуем отправить всё со статусом pending
        timer.scheduleWithFixedDelay(deliver::sendPending, 0, poll, TimeUnit.SECONDS);
        Logger.getLogger(Main.class.getName()).info("Сервис запущен на порту " + port);
    }
}
