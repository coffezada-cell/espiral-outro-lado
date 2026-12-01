package dev.espiral.arsenal.system;

public enum NexClass {
    COMBATENTE("combatente"),
    ESPECIALISTA("especialista"),
    OCULTISTA("ocultista");

    private final String id;

    NexClass(String id) { this.id = id; }

    public String id() { return id; }

    public static NexClass byId(String id) {
        for (NexClass value : values()) if (value.id.equals(id)) return value;
        return null;
    }
}
