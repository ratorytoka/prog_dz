package domain;
import java.util.List;

public interface ReviewStore {
    SavedReview find(String id);
    void save(SavedReview review);
    List<SavedReview> pending();
    void markDelivered(String id);
}
