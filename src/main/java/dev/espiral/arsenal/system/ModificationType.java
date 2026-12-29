package dev.espiral.arsenal.system;

public enum ModificationType {
    DANGEROUS("perigoso"), BALANCED("balanceado"), PRECISE("preciso"), LETHAL("letal"),
    LAPIDARY("lapidadora"), AUTOMATIC_BOLT("ferrolho_automatico"), ARMORED("blindada"),
    EXTENDED_MAGAZINE("cargueira"), LUCKY("sortuda"), FURNACE("fornalha"), SAW_BARREL("serrar_cano"),
    AMMO_EXPLOSIVE("municao_explosiva"),
    AMMO_INCENDIARY("municao_incendiaria"),
    AMMO_SLUG("municao_balote"),
    AMMO_RUBBER("municao_borracha"),
    AMMO_SIGNAL("municao_sinalizadora"),
    AMMO_PIERCING("municao_perfurante"),
    AMMO_HOLLOW_POINT("municao_ponta_oca"),
    AMMO_BLANK("municao_festim"),
    AMMO_BIRDSHOT("municao_birdshot"), AMMO_BLOOD("municao_sangue"),
    LONG_STEP("passo_largo"), FIRM_STEP("passo_firme"), MARINE("marinha"),
    RESILIENT("resiliente"), SPIKED("espinhenta"), SPACIOUS("espacosa"),
    RESISTANT("resistente"), DUCKBILL("bico_de_pato");

    private final String id;
    ModificationType(String id) { this.id = id; }
    public String id() { return id; }
    public String translationKey() { return "modification.espiral_arsenal." + id; }

    public static ModificationType byId(String id) {
        for (ModificationType value : values()) if (value.id.equals(id)) return value;
        return null;
    }
}
