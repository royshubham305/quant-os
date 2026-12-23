package com.nokia.mid.ui;

public class DeviceControl {
    private DeviceControl() {
    }

    public static void setLights(int num, int level) {
    }

    public static void flashLights(long ms) {
    }

    public static void startVibra(int freq, long ms) {
        quant.Ui.vibrate((int) ms);
    }

    public static void stopVibra() {
        quant.Ui.vibrate(0);
    }
}
