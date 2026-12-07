package br.com.fatecaracatuba.hangar.model;

public final class UserItem {
    public final long id;
    public final String name;
    public final String email;
    public final String profile;
    public final boolean active;

    public UserItem(long id, String name, String email, String profile, boolean active) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.profile = profile;
        this.active = active;
    }
}
