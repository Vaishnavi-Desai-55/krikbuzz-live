package com.krikbuzz.live.util;

import java.util.List;

public final class Cricket {
    private static final List<String> BUCKETS = List.of("0-5", "6-10", "11+");

    private Cricket() {}

    public static String overs(int legalBalls) {
        return (legalBalls / 6) + "." + (legalBalls % 6);
    }

    public static double runRate(int runs, int legalBalls) {
        return legalBalls == 0 ? 0 : Math.round(runs * 600.0 / legalBalls) / 100.0;
    }

    public static String bucket(int runsInOver) {
        return runsInOver <= 5 ? "0-5" : runsInOver <= 10 ? "6-10" : "11+";
    }

    public static int points(String predicted, int runsInOver) {
        int gap = Math.abs(BUCKETS.indexOf(predicted) - BUCKETS.indexOf(bucket(runsInOver)));
        return gap == 0 ? 10 : gap == 1 ? 3 : 0;
    }
}
