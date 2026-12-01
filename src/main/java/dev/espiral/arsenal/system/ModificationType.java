package dev.espiral.arsenal.system;

public enum ModificationType {
    DANGEROUS("perigoso"), BALANCED("balanceado"), PRECISE("preciso"), LETHAL("letal"),
    LAPIDARY("lapidadora"), AUTOMATIC_BOLT("ferrolho_automatico"), ARMORED("blindada"),
    EXTENDED_MAGAZINE("cargueira"), LUCKY("sortuda"), FURNACE("fornalha");

    private final String id;
    ModificationType(String id) { this.id = id; }
    public String id() { return id; }
    public String translationKey() { return "modification.espiral_arsenal." + id; }

    public static ModificationType byId(String id) {
        for (ModificationType value : values()) if (value.id.equals(id)) return value;
        return null;
    }
}
