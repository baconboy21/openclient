package com.openclient;

/** While a loading screen is up. (1.21.11 already spreads its loading work over many pictures, so 1.8.9's own helper is not needed.) */
final class Smooth {
    private Smooth() {}
    private static volatile long seen = 0L;
    static void drawn() { seen = System.nanoTime(); }
    static boolean busy() { return seen != 0L && System.nanoTime() - seen < 1500000000L; }
}
