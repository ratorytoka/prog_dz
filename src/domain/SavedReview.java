package domain;
public record SavedReview(Review review, String fingerprint, String status) {
    public static final String PENDING = "pending";
    public static final String DELIVERED = "delivered";
    public static final String IGNORED = "ignored";
    public boolean pending() {
        return PENDING.equals(status);
    }

}
