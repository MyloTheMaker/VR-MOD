package dev.herovr.neo.bus.api;

/** What happened, for whoever listens. */
public class Event {
    private boolean canceled;
    public void setCanceled(boolean c) { canceled = c; }
    public boolean isCanceled() { return canceled; }
}
