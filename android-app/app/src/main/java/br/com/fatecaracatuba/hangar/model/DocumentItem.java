package br.com.fatecaracatuba.hangar.model;

public final class DocumentItem {
    public final long id;
    public final String aircraft;
    public final String name;
    public final String uri;
    public final String mimeType;
    public final long size;
    public final String status;
    public final String reason;

    public DocumentItem(long id, String aircraft, String name, String uri, String mimeType,
                        long size, String status, String reason) {
        this.id = id;
        this.aircraft = aircraft;
        this.name = name;
        this.uri = uri;
        this.mimeType = mimeType;
        this.size = size;
        this.status = status;
        this.reason = reason;
    }
}
