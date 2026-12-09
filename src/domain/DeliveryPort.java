package domain;
import java.io.IOException;

public interface DeliveryPort {
    void send(Review review) throws IOException, InterruptedException;
}
