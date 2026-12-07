package br.com.fatecaracatuba.hangar.model;

public final class AircraftItem {
    public final long id;
    public final String registration;
    public final String model;
    public final String manufacturer;
    public final int year;
    public final String engineType;
    public final String fuelType;
    public final String status;
    public final double engineHours;
    public final double engineLimit;
    public final String manual;
    public final String photo;
    public final long qualificationId;

    public AircraftItem(long id, String registration, String model, String manufacturer,
                        int year, String engineType, String fuelType, String status,
                        double engineHours, double engineLimit, String manual, String photo, long qualificationId) {
        this.id = id;
        this.registration = registration;
        this.model = model;
        this.manufacturer = manufacturer;
        this.year = year;
        this.engineType = engineType;
        this.fuelType = fuelType;
        this.status = status;
        this.engineHours = engineHours;
        this.engineLimit = engineLimit;
        this.manual = manual;
        this.photo = photo;
        this.qualificationId = qualificationId;
    }
}
