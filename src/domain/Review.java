package domain;
public record Review(String id, String text, int rating) {
    public void validate(int maxId, int maxText, int minRating, int maxRating) {
        if (!validId(id, maxId)) {
            throw new IllegalArgumentException("Неверный ID отзыва.");
        }

        if (text == null || text.isEmpty() || text.codePointCount(0, text.length()) > maxText) {
            throw new IllegalArgumentException("Неверная длина текста.");
        }
        
        if (rating < minRating || rating > maxRating) {
            throw new InvalidRating("Оценка вне допустимого диапазона.");
        }
    }




    

    public static boolean validId(String id, int maxId) {
        return id != null && id.length() <= maxId && id.matches("[A-Za-z0-9_-]+");
    }

    public boolean isCritical(int threshold) {
        return rating <= threshold;
    }

    public static final class InvalidRating extends IllegalArgumentException {
        public InvalidRating(String message) {
            super(message);
        }
    }
}
