package dev.quant.os;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TorGateTest {
    private final TorGate gate = new TorGate();

    @Test
    public void startsClosed() {
        assertFalse(gate.isOpen());
    }

    @Test
    public void staysClosedUntilTheProxyIsApplied() {
        int t = gate.arm();
        assertFalse(gate.isOpen());
        assertTrue(gate.open(t));
        assertTrue(gate.isOpen());
    }

    @Test
    public void lateCallbackAfterStopCannotOpen() {
        int t = gate.arm();
        gate.close();
        assertFalse(gate.open(t));
        assertFalse(gate.isOpen());
    }

    @Test
    public void callbackFromAnEarlierStartCannotOpen() {
        int old = gate.arm();
        int now = gate.arm();
        assertFalse(gate.open(old));
        assertFalse(gate.isOpen());
        assertTrue(gate.open(now));
    }

    @Test
    public void closeReportsWhetherItWasOpen() {
        assertFalse(gate.close());
        gate.open(gate.arm());
        assertTrue(gate.close());
        assertFalse(gate.isOpen());
    }
}
