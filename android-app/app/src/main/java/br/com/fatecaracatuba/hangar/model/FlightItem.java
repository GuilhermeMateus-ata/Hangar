package br.com.fatecaracatuba.hangar.model;

public final class FlightItem {
    public final long id;
    public final String aircraft;
    public final String pilot;
    public final String start;
    public final String end;
    public final double engineHours;
    public final String status;

    public FlightItem(long id, String aircraft, String pilot, String start, String end,
                      double engineHours, String status) {
        this.id = id;
        this.aircraft = aircraft;
        this.pilot = pilot;
        this.start = start;
        this.end = end;
        this.engineHours = engineHours;
        this.status = status;
    }
}
