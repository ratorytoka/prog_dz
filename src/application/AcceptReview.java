package application;
import domain.Events;
import domain.Review;
import domain.ReviewStore;
import domain.SavedReview;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class AcceptReview {
    private final ReviewStore store;
    private final Events events;
    private final int maxId;
    private final int maxText;
    private final int minRating;
    private final int maxRating;
    private final int threshold;

    public AcceptReview(ReviewStore store, Events events, int maxId, int maxText, int minRating, int maxRating, int threshold) {
        this.store = store;
        this.events = events;
        this.maxId = maxId;
        this.maxText = maxText;
        this.minRating = minRating;
        this.maxRating = maxRating;
        this.threshold = threshold;
    }




    public synchronized String execute(Review review) throws IdConflict {
        review.validate(maxId, maxText, minRating, maxRating);
        String fingerprint = fingerprint(review);
        SavedReview saved = store.find(review.id());
        // для повтора отдаём тек. рез-т
        if (saved != null) {
            if (!saved.fingerprint().equals(fingerprint)) {throw new IdConflict();}
            return saved.status();
        }

        String status = SavedReview.IGNORED;
        Review data = new Review(review.id(), null, 0);
        if (review.isCritical(threshold)) {
            status = SavedReview.PENDING;
            data = review;
        }
        store.save(new SavedReview(data, fingerprint, status));
        events.log("review_" + status, review.id());
        return status;
    }

    public boolean validId(String id) {
        return Review.validId(id, maxId);
    }




    private String fingerprint(Review review) {
        try {
            String data = review.rating() + "\n" + review.text();
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static final class IdConflict extends Exception {}
}
