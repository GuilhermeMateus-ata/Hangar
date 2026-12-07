package br.com.fatecaracatuba.hangar.model;

public final class ScheduleItem {
    public final long id;
    public final long pilotId;
    public final String aircraft;
    public final String pilot;
    public final String start;
    public final String end;
    public final String purpose;
    public final String origin;
    public final String destination;
    public final String status;
    public final int passengerCount;

    public ScheduleItem(long id, long pilotId, String aircraft, String pilot, String start,
                        String end, String purpose, String origin, String destination, String status, int passengerCount) {
        this.id = id;
        this.pilotId = pilotId;
        this.aircraft = aircraft;
        this.pilot = pilot;
        this.start = start;
        this.end = end;
        this.purpose = purpose;
        this.origin = origin;
        this.destination = destination;
        this.status = status;
        this.passengerCount = passengerCount;
    }
}
