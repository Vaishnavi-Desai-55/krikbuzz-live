package com.krikbuzz.live.simulator;

import com.krikbuzz.live.entity.DeliveryType;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

@Component
public class DeliveryGenerator {
    /** ran = runs physically run, used to rotate the strike. */
    public record Delivery(DeliveryType type, int runsBatter, int extraRuns, boolean wicket, int ran) {}

    public Delivery next() {
        int r = ThreadLocalRandom.current().nextInt(100);
        if (r < 3) return new Delivery(DeliveryType.WIDE, 0, 1, false, 0);
        if (r < 4) return new Delivery(DeliveryType.NO_BALL, 1, 1, false, 1);
        if (r < 6) return new Delivery(DeliveryType.LEG_BYE, 0, 1, false, 1);
        if (r < 11) return new Delivery(DeliveryType.NORMAL, 0, 0, true, 0);
        int runs = r < 42 ? 0 : r < 70 ? 1 : r < 78 ? 2 : r < 79 ? 3 : r < 92 ? 4 : 6;
        return new Delivery(DeliveryType.NORMAL, runs, 0, false, runs < 4 ? runs : 0);
    }
}
