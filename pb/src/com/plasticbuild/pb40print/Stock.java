package com.plasticbuild.pb40print;

/** Cross-feed width and feed length at 203 dpi, matching Android's PB40 media sizes. */
public final class Stock {
    public static final String[] NAMES = {
        "4 × 6 in", "100 × 150 mm", "4 × 4 in", "3 × 2 in", "2 × 1 in"
    };
    public static final int[][] DOTS = {
        {812, 1218}, {799, 1199}, {812, 812}, {609, 406}, {406, 203}
    };

    private Stock() {}
}
