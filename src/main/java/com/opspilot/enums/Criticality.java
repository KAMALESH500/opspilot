package com.opspilot.enums;

/** Business criticality of an IT service. */
public enum Criticality {
    LOW(1), MEDIUM(2), HIGH(3), CRITICAL(4);

    private final int weight;
    Criticality(int weight) { this.weight = weight; }
    public int getWeight() { return weight; }
}
