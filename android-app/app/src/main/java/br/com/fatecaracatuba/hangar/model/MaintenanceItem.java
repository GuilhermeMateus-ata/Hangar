package br.com.fatecaracatuba.hangar.model;

public final class MaintenanceItem {
    public final long id;
    public final String aircraft;
    public final String mechanic;
    public final String type;
    public final String date;
    public final String issue;
    public final String description;
    public final String status;

    public MaintenanceItem(long id, String aircraft, String mechanic, String type, String date,
                           String issue, String description, String status) {
        this.id = id;
        this.aircraft = aircraft;
        this.mechanic = mechanic;
        this.type = type;
        this.date = date;
        this.issue = issue;
        this.description = description;
        this.status = status;
    }
}
