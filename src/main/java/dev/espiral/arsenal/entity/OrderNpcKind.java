package dev.espiral.arsenal.entity;

public enum OrderNpcKind {
    AGATHA("agatha", "Agatha"),
    IVETE("ivete", "Ivete"),
    IVETE_BARISTA("ivete_barista", "Ivete Barista"),
    VERISSIMO("verissimo", "Sr. Veríssimo"),
    MARCELA("marcela", "Marcela"),
    SAMUEL("samuel", "Samuel"),
    AARON("aaron", "Aaron");

    private final String id;
    private final String displayName;

    OrderNpcKind(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String id() { return id; }
    public String displayName() { return displayName; }
}
