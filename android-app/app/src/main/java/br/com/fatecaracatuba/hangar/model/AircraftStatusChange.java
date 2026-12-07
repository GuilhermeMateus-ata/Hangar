package br.com.fatecaracatuba.hangar.model;

public final class AircraftStatusChange {
    public final String previousStatus;
    public final String newStatus;
    public final String author;
    public final String changedAt;
    public final String reason;
    public final String expectedReturn;

    public AircraftStatusChange(String previousStatus, String newStatus, String author,
                                String changedAt, String reason, String expectedReturn) {
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.author = author;
        this.changedAt = changedAt;
        this.reason = reason;
        this.expectedReturn = expectedReturn;
    }
}
