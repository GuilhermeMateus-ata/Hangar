package br.com.fatecaracatuba.hangar.model;

public final class AlertItem {
    public final long id;
    public final String aircraft;
    public final String level;
    public final double percentage;
    public final double hoursRemaining;
    public final String createdAt;

    public AlertItem(long id, String aircraft, String level, double percentage,
                     double hoursRemaining, String createdAt) {
        this.id = id;
        this.aircraft = aircraft;
        this.level = level;
        this.percentage = percentage;
        this.hoursRemaining = hoursRemaining;
        this.createdAt = createdAt;
    }
}
