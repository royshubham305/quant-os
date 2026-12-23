package dev.quant.os;

/**
 * The one answer to "may a page use the network right now?".
 *
 * Applying a WebView proxy is asynchronous, so opening is two steps: arm()
 * before the proxy is requested, open(ticket) from its completion callback.
 * close() invalidates every outstanding ticket, so a late callback from a
 * start that was stopped or failed can never open the gate again.
 */
final class TorGate {
    private int ticket;
    private boolean open;

    synchronized int arm() {
        open = false;
        return ++ticket;
    }

    /** True when this ticket is still current and the gate is now open. */
    synchronized boolean open(int forTicket) {
        if (forTicket != ticket) return false;
        open = true;
        return true;
    }

    /** True when the gate was open before this call. */
    synchronized boolean close() {
        boolean was = open;
        open = false;
        ticket++;
        return was;
    }

    synchronized boolean isOpen() {
        return open;
    }
}
