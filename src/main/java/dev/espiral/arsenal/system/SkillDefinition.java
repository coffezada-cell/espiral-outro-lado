package dev.espiral.arsenal.system;

public enum SkillDefinition {
    APPLIED_BALLISTICS("balistica_aplicada"),
    HEAVY_STRIKE("golpe_pesado"),
    POTENT_RITUAL("ritual_potente"),
    OPPRESSIVE_STRIKE("golpe_opressor"),
    MARTIAL_ARTIST("artista_marcial"),
    SPECIALIST_BLOOD("especialista_sangue"),
    SPECIALIST_DEATH("especialista_morte"),
    SPECIALIST_ENERGY("especialista_energia"),
    SPECIALIST_KNOWLEDGE("especialista_conhecimento"),
    HOLD_TRIGGER("segurar_gatilho"),
    FAST_ATTACK("ataque_rapido"),
    HEAVY_ARMOR("armadura_pesada"),
    FIRST_IMPRESSION("primeira_impressao"),
    PARANORMAL_TOOL("ferramenta_paranormal"),
    PERCEPTIVE_INVESTIGATOR("investigador_perspicaz"),
    DODGER("esquivante"),
    BLOCKER("bloqueador"),
    COUNTER_ATTACKER("contra_atacante"),
    HIGH_SPEED("alta_velocidade"),
    HIDDEN_KNOWLEDGE("saber_oculto"),
    ORDER_MEMBER("membro_da_ordem"),
    OUTCAST("desgarrado"),
    SHELL_LOADER("cartucheiro"),
    WAR_TANK("tanque_de_guerra"),
    PARAMEDIC("paramedico"),
    HARD_TO_FALL("duro_de_cair"),
    SMOOTH_TALKER("papo_dez"),
    WAR_TANK_DEFENSE("tanque_de_guerra_defensivo"),
    ORGANIZED("inventario_organizado"), WIDE_POCKETS("bolsos_largos");

    private final String id;
    SkillDefinition(String id) { this.id = id; }
    public String id() { return id; }
    public String translationKey() { return "skill.espiral_arsenal." + id; }

    public static SkillDefinition byId(String id) {
        for (SkillDefinition value : values()) if (value.id.equals(id)) return value;
        return null;
    }
}
