package com.krikbuzz.live.util;

import com.krikbuzz.live.entity.Ball;
import com.krikbuzz.live.entity.DeliveryType;
import java.util.*;

/** All statistics are calculated here from stored balls, never by the AI. */
public final class MatchStats {
    public final Map<String, int[]> batters = new LinkedHashMap<>();   // runs, balls faced
    public final Map<String, int[]> bowlers = new LinkedHashMap<>();   // wickets, runs conceded
    public int fours;
    public int sixes;
    public int extras;

    public static MatchStats of(List<Ball> balls) {
        MatchStats s = new MatchStats();
        for (Ball b : balls) {
            int[] bat = s.batters.computeIfAbsent(b.getBatter(), k -> new int[2]);
            bat[0] += b.getRunsBatter();
            if (b.getDeliveryType() != DeliveryType.WIDE) bat[1]++;
            int[] bowl = s.bowlers.computeIfAbsent(b.getBowler(), k -> new int[2]);
            if (b.isWicket()) bowl[0]++;
            bowl[1] += b.getDeliveryType() == DeliveryType.LEG_BYE ? 0 : b.total();
            if (b.getRunsBatter() == 4) s.fours++;
            if (b.getRunsBatter() == 6) s.sixes++;
            s.extras += b.getExtraRuns();
        }
        return s;
    }

    public String topScorer() {
        return batters.entrySet().stream().max(Comparator.comparingInt(e -> e.getValue()[0]))
                .map(e -> e.getKey() + " is the top scorer with " + e.getValue()[0] + " runs off "
                        + e.getValue()[1] + " balls.")
                .orElse("No batter has scored yet.");
    }

    public String bestBowler() {
        Comparator<Map.Entry<String, int[]>> order = Comparator.<Map.Entry<String, int[]>>comparingInt(e -> e.getValue()[0])
                .thenComparingInt(e -> -e.getValue()[1]);
        return bowlers.entrySet().stream().max(order)
                .map(e -> e.getKey() + " is the leading bowler with " + e.getValue()[0] + " wickets for "
                        + e.getValue()[1] + " runs.")
                .orElse("No bowling figures yet.");
    }
}
