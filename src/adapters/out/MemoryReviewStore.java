package adapters.out;

import domain.Review;
import domain.ReviewStore;
import domain.SavedReview;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MemoryReviewStore implements ReviewStore {
    private final Map<String, SavedReview> reviews = new LinkedHashMap<>();

    public synchronized SavedReview find(String id) {
        return reviews.get(id);
    }

    public synchronized void save(SavedReview review) {
        reviews.put(review.review().id(), review);
    }

    public synchronized List<SavedReview> pending() {
        List<SavedReview> list = new ArrayList<>();
        for (SavedReview r : reviews.values()) {
            if (r.pending()) {
                list.add(r);
            }
        }
        return list;
    }

    public synchronized void markDelivered(String id) {
        SavedReview old = reviews.get(id);
        // после подтв. оставляем статус и хеш
        Review review = new Review(id, null, 0);
        reviews.put(id, new SavedReview(review, old.fingerprint(), SavedReview.DELIVERED));
    }
}
