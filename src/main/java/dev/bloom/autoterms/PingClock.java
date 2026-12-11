package dev.bloom.autoterms;

public final class PingClock {

    private static final long HEALTHY_WINDOW_NANOS = 500_000_000L;

    private static final int HEALTHY_MIN = 3;

    private final long[] arrivals = new long[HEALTHY_MIN];
    private int head;
    private int filled;
    private long ticks;

    public synchronized void onPing(long nanos) {
        arrivals[head] = nanos;
        head = (head + 1) % arrivals.length;
        filled = Math.min(filled + 1, arrivals.length);
        ticks++;
    }

    public synchronized long ticks() {
        return ticks;
    }

    public synchronized boolean healthy() {
        if (filled < HEALTHY_MIN) {
            return false;
        }
        long floor = System.nanoTime() - HEALTHY_WINDOW_NANOS;
        for (long at : arrivals) {
            if (at < floor) {
                return false;
            }
        }
        return true;
    }

    public synchronized void reset() {
        head = 0;
        filled = 0;
        ticks = 0L;
    }
}
