package domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReviewTest {
    // отбор по границам крит. оценок
    @Test
    void classifiesByRating() {
        assertTrue(new Review("r1", "отзыв", 1).isCritical(2));
        assertTrue(new Review("r2", "отзыв", 2).isCritical(2));
        assertFalse(new Review("r3", "отзыв", 3).isCritical(2));
        assertFalse(new Review("r5", "отзыв", 5).isCritical(2));
    }

    // проверка id и длины текста
    @Test
    void checksIdAndText() {
        assertDoesNotThrow(() -> new Review("r-01", "ёж🐈", 5).validate(4, 3, 1, 5));
        assertThrows(IllegalArgumentException.class, () -> new Review("r 1", "текст", 2).validate(4, 5, 1, 5));
        assertThrows(IllegalArgumentException.class, () -> new Review("r1234", "текст", 2).validate(4, 5, 1, 5));
        assertThrows(IllegalArgumentException.class, () -> new Review("r", "", 2).validate(4, 5, 1, 5));
        assertThrows(IllegalArgumentException.class, () -> new Review("r", "длинный", 2).validate(4, 5, 1, 5));
    }

    // оценка вне доп. диапазона
    @Test
    void rejectsOutOfRangeRating() {
        assertThrows(Review.InvalidRating.class, () -> new Review("r", "текст", 0).validate(4, 5, 1, 5));
        assertThrows(Review.InvalidRating.class, () -> new Review("r", "текст", 6).validate(4, 5, 1, 5));
    }
}
