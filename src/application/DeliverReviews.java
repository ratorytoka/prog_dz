package application;
import domain.DeliveryPort;
import domain.Events;
import domain.ReviewStore;
import domain.SavedReview;
import java.io.IOException;

public final class DeliverReviews {
    private final ReviewStore store;
    private final DeliveryPort delivery;
    private final Events events;
    public DeliverReviews(ReviewStore store, DeliveryPort delivery, Events events) {
        this.store = store;
        this.delivery = delivery;
        this.events = events;
    }

    public void sendPending() {
        for (SavedReview r : store.pending()) {
            String id = r.review().id();
            try {

                delivery.send(r.review());
                store.markDelivered(id);
                events.log("review_delivered", id);
            } catch (IOException e) {
                // повтор с тем же id при след. проверке
                events.log("delivery_failed", id);
            } catch (InterruptedException e) {
                
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

}
