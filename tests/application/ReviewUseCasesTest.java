package application;

import adapters.out.MemoryReviewStore;
import domain.Events;
import domain.Review;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReviewUseCasesTest {
    private final MemoryReviewStore store = new MemoryReviewStore();
    private final List<String> events = new ArrayList<>();
    private final Events log = (event, id) -> events.add(event + ":" + id);
    private final AcceptReview accept = new AcceptReview(store, log, 64, 4000, 1, 5, 2);

    // в очередь попадает только крит. отзыв
    @Test
    void queuesOnlyCriticalReviews() throws Exception {
        Review review = new Review("low", "всё хорошо", 2);
        assertEquals("pending", accept.execute(review));
        assertEquals("ignored", accept.execute(new Review("high", "всё плохо", 5)));
        assertEquals(1, store.pending().size());
        assertEquals(review, store.pending().getFirst().review());
        assertNull(store.find("high").review().text());
    }

    // тот же id и конфликт данных
    @Test
    void handlesRepeatedIds() throws Exception {
        Review review = new Review("r1", "текст", 2);
        assertEquals("pending", accept.execute(review));
        assertEquals("pending", accept.execute(review));
        assertThrows(AcceptReview.IdConflict.class, () -> accept.execute(new Review("r1", "другой", 2)));
        assertEquals(1, store.pending().size());
        assertEquals(List.of("review_pending:r1"), events);
    }

    // повтор после сбоя и очистка текста после подтв.
    @Test
    void retriesWithSameId() throws Exception {
        Review review = new Review("r1", "текст", 1);
        accept.execute(review);
        List<String> sent = new ArrayList<>();
        DeliverReviews delivery = new DeliverReviews(store, r -> {
            sent.add(r.id());
            if (sent.size() == 1) {
                throw new IOException("канал недоступен");
            }
        }, log);

        delivery.sendPending();
        assertEquals("pending", accept.execute(review));
        delivery.sendPending();
        delivery.sendPending();
        assertEquals(List.of("r1", "r1"), sent);
        assertEquals("delivered", accept.execute(review));
        assertNull(store.find("r1").review().text());
        assertTrue(store.pending().isEmpty());
        assertEquals(List.of("review_pending:r1", "delivery_failed:r1", "review_delivered:r1"), events);
    }

    // остановка отправки по прерыв.
    @Test
    void leavesPendingOnInterrupt() throws Exception {
        accept.execute(new Review("r1", "текст", 1));
        DeliverReviews delivery = new DeliverReviews(store, r -> {
            throw new InterruptedException();
        }, log);

        try {
            delivery.sendPending();
            assertTrue(Thread.currentThread().isInterrupted());
            assertEquals("pending", store.find("r1").status());
        } finally {
            Thread.interrupted();
        }
    }
}
