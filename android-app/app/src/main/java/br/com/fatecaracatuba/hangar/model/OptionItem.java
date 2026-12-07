package br.com.fatecaracatuba.hangar.model;

public final class OptionItem {
    public final long id;
    public final String label;

    public OptionItem(long id, String label) {
        this.id = id;
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
