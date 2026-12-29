package dev.espiral.arsenal.system;

/*
 * Definições dos rituais usadas pelos sistemas e interfaces.
 * Confira círculo, elemento, custo e descrição ao ajustar um ritual, além de seu efeito em RitualManager.
 */

public enum RitualDefinition {
    BLOOD_LANCE("lanca_de_sangue_teste", ElementType.BLOOD, 3),
    DEATH_TOUCH("toque_da_morte_teste", ElementType.DEATH, 2),
    ENERGY_BLAST("rajada_de_energia_teste", ElementType.ENERGY, 2),

    CURSE_WEAPON_BLOOD("amaldicoar_arma_sangue", ElementType.BLOOD, 3),
    CURSE_WEAPON_DEATH("amaldicoar_arma_morte", ElementType.DEATH, 3),
    CURSE_WEAPON_ENERGY("amaldicoar_arma_energia", ElementType.ENERGY, 3),
    CURSE_WEAPON_KNOWLEDGE("amaldicoar_arma_conhecimento", ElementType.KNOWLEDGE, 3),
    OCCULT_SIGHT("visao_do_oculto", ElementType.KNOWLEDGE, 2),
    UNMAKE_SYNAPSE("desfazer_sinapse", ElementType.KNOWLEDGE, 3),
    FLAY("descarnar", ElementType.BLOOD, 3),
    PURGATORY("purgatorio", ElementType.BLOOD, 8),
    DECAY("decadencia", ElementType.DEATH, 3),
    CICATRIZATION("cicatrizacao", ElementType.DEATH, 3),
    DEFLAGRATION("deflagracao", ElementType.ENERGY, 1),
    SHOCKWAVE("onda_de_choque", ElementType.ENERGY, 7),
    SHADOW_TELEPORT("teletransporte_das_sombras", ElementType.KNOWLEDGE, 5),
    PHANTOM_LEAP("salto_fantasma", ElementType.ENERGY, 5),
    ABSORB_ENTROPY("absorver_entropia", ElementType.DEATH, 4),
    LACERATE("dilacerar", ElementType.BLOOD, 2),
    UNCONTROLLABLE_HATE("odio_incontrolavel", ElementType.BLOOD, 9),
    BLOOD_ARMOR("armadura_de_sangue", ElementType.BLOOD, 8),
    MUD_TENTACLES("tentaculos_de_lodo", ElementType.DEATH, 5),
    MORTAL_SPEED("velocidade_mortal", ElementType.DEATH, 3),
    GUIDED_BY_WHISPERS("guiado_pelos_sussurros", ElementType.KNOWLEDGE, 3),
    WHISPER_ZONE("zona_dos_sussurros", ElementType.KNOWLEDGE, 4),
    VOMIT_PLAGUE("vomitar_peste", ElementType.BLOOD, 6),
    OTHER_SIDE_STRENGTH("forca_do_outro_lado", ElementType.KNOWLEDGE, 3),
    DESOLATING("desoladora", ElementType.KNOWLEDGE, 5),
    CINERARIA("cineraria", ElementType.FEAR, 8),
    TERRIFY("apavorar", ElementType.FEAR, 15),
    FEAR_BLADE("lamina_do_medo", ElementType.FEAR, 20),
    NOISE_SCREEN("tela_de_ruido", ElementType.ENERGY, 8),
    CURSE_TECHNOLOGY("amaldicoar_tecnologia", ElementType.ENERGY, 6),
    ENTROPIC_MIASMA("miasma_entropico", ElementType.DEATH, 10),
    ATROCIOUS_WEAPON("arma_atroz", ElementType.BLOOD, 7),
    DISTURBANCE("perturbacao", ElementType.KNOWLEDGE, 8),
    CHAOS_BREATHS("sopros_do_caos", ElementType.ENERGY, 4),
    DISPEL_SPIRITS("dissipar_espiritos", ElementType.ENERGY, 4),
    TEMPORAL_LEAP("salto_temporal", ElementType.DEATH, 8),
    MUD_WEBS("teias_de_lodo", ElementType.DEATH, 4);

    private final String id;
    private final ElementType element;
    private final int effortCost;
    RitualDefinition(String id, ElementType element, int effortCost) {
        this.id = id; this.element = element; this.effortCost = effortCost;
    }
    public String id() { return id; }
    public ElementType element() { return element; }
    public int effortCost() { return effortCost; }
    /** Base ritual circle; alternate versions will have their own circles when implemented. */
    public int circle() {
        return switch (this) {
            case BLOOD_LANCE, DEATH_TOUCH, ENERGY_BLAST,
                    CURSE_WEAPON_BLOOD, CURSE_WEAPON_DEATH, CURSE_WEAPON_ENERGY,
                    CURSE_WEAPON_KNOWLEDGE, OCCULT_SIGHT, UNMAKE_SYNAPSE,
                    LACERATE, DECAY, CICATRIZATION, DEFLAGRATION, UNCONTROLLABLE_HATE,
                    BLOOD_ARMOR, GUIDED_BY_WHISPERS, OTHER_SIDE_STRENGTH,
                    ATROCIOUS_WEAPON, CURSE_TECHNOLOGY -> 1;
            case FLAY, SHADOW_TELEPORT, PHANTOM_LEAP, ABSORB_ENTROPY,
                    MUD_TENTACLES, MORTAL_SPEED, DESOLATING, VOMIT_PLAGUE,
                    NOISE_SCREEN, DISTURBANCE, CHAOS_BREATHS, DISPEL_SPIRITS,
                    WHISPER_ZONE, ENTROPIC_MIASMA, TEMPORAL_LEAP, MUD_WEBS -> 2;
            case PURGATORY, SHOCKWAVE -> 3;
            case CINERARIA -> 2;
            case TERRIFY -> 3;
            case FEAR_BLADE -> 4;
        };
    }
    public String effortCostText() { return this == DEFLAGRATION ? "1–4" : Integer.toString(effortCost); }
    public String translationKey() { return "ritual.espiral_arsenal." + id; }
    public String sortKey() {
        if (this == ABSORB_ENTROPY) return "consumir_manancial";
        return id.replace("_teste", "");
    }

    public static RitualDefinition byId(String id) {
        for (RitualDefinition value : values()) if (value.id.equals(id)) return value;
        return null;
    }
}
