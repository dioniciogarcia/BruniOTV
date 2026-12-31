package com.miflix.native2.data;

/** Main-thread policy: restart only after an interruption, never on initial Play or normal buffering. */
public final class BluetoothRecoveryRP324 {
    private boolean started, suppressed;
    private long pausedAt = -1, lastRestart = -1;

    public void started() { started = true; }
    public boolean playIntent(boolean play, long now) {
        if (!play) {
            if (started && pausedAt < 0) pausedAt = now;
            return false;
        }
        boolean resume = started && pausedAt >= 0 && now - pausedAt >= 1000;
        pausedAt = -1;
        return resume;
    }
    public boolean suppression(boolean active) {
        boolean resumed = started && suppressed && !active;
        suppressed = active;
        return resumed;
    }
    public boolean audioStall(long elapsedSinceLastFeedMs) {
        return started && elapsedSinceLastFeedMs >= 1000;
    }
    public boolean allowRestart(long now) {
        return lastRestart < 0 || now - lastRestart >= 12000;
    }
    public void restarted(long now) {
        lastRestart = now;
        pausedAt = -1;
        suppressed = false;
    }
}
