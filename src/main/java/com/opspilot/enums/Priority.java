package com.opspilot.enums;

/** Incident priority. Lower rank() = more urgent. */
public enum Priority {
    P1("Critical", 4), P2("High", 3), P3("Medium", 2), P4("Low", 1);

    private final String label;
    private final int workloadWeight;
    Priority(String label, int workloadWeight) { this.label = label; this.workloadWeight = workloadWeight; }
    public String getLabel() { return label; }
    /** How much an open incident of this priority counts towards an engineer's workload. */
    public int getWorkloadWeight() { return workloadWeight; }
    public int rank() { return ordinal(); }
    public boolean isMoreUrgentThan(Priority other) { return rank() < other.rank(); }
}
