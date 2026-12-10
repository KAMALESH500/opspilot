package com.opspilot.enums;

/** Technical severity reported by the monitoring source. */
public enum Severity {
    LOW(1), MEDIUM(2), HIGH(3), CRITICAL(4);

    private final int weight;
    Severity(int weight) { this.weight = weight; }
    public int getWeight() { return weight; }

    public static Severity max(Severity a, Severity b) { return a.weight >= b.weight ? a : b; }
}
