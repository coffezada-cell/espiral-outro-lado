package dev.espiral.arsenal.system;

public enum CurseType {
    PREDATORY("predadora", ElementType.BLOOD),
    DEVOURING("devoradora", ElementType.BLOOD),
    PARALYZING("paralisadora", ElementType.DEATH),
    VITAL("vital", ElementType.DEATH),
    VOLATILE("volatil", ElementType.ENERGY),
    ENERGETIC("energetica", ElementType.ENERGY),
    USURPER("usurpador", ElementType.KNOWLEDGE),
    RITUALISTIC("ritualistico", ElementType.KNOWLEDGE),
    LUCKY_STRIKE("golpe_de_sorte", ElementType.ENERGY),
    SCORCHING("chamuscante", ElementType.ENERGY),
    SNEAKY("sorrateira", ElementType.KNOWLEDGE),
    SHADOWY("sombria", ElementType.KNOWLEDGE),
    TIMELESS("atemporal", ElementType.DEATH),
    EROSIVE("erosiva", ElementType.DEATH),
    BLOODTHIRSTY("sanguinaria", ElementType.BLOOD),
    VITALITY("vitalidade", ElementType.BLOOD),
    ARMOR_VITAL("armadura_vital", ElementType.BLOOD, true),
    FORTITUDE("fortitude", ElementType.BLOOD, true),
    IMPETUS("impeto", ElementType.BLOOD, true),
    REGENERATIVE("regenerativa", ElementType.BLOOD, true),
    IMMORTAL_SPEED("velocidade_imortal", ElementType.DEATH, true),
    MORTAL_HASTE("pressa_mortal", ElementType.DEATH, true),
    LETHARGIC("letargica", ElementType.DEATH, true),
    ADDITIONAL_EFFORT("esforco_adicional", ElementType.DEATH, true),
    TELEPORTER("teletransportador", ElementType.ENERGY, true),
    LIGHTNING_ROD("para_raio", ElementType.ENERGY, true),
    PYROMANIAC("piromaniaco", ElementType.ENERGY, true),
    ASTRONAUTICAL("astronautica", ElementType.ENERGY, true),
    VISIONARY("visionario", ElementType.KNOWLEDGE, true),
    GREEDY("ganancioso", ElementType.KNOWLEDGE, true),
    HATRED("odio", ElementType.KNOWLEDGE, true),
    REFLECT_RITUAL("refletir_ritual", ElementType.KNOWLEDGE, true);

    private final String id;
    private final ElementType element;
    private final boolean armor;
    CurseType(String id, ElementType element) { this(id, element, false); }
    CurseType(String id, ElementType element, boolean armor) {
        this.id = id;
        this.element = element;
        this.armor = armor;
    }
    public String id() { return id; }
    public ElementType element() { return element; }
    public boolean armor() { return armor; }
    public String translationKey() { return "curse.espiral_arsenal." + id; }

    public static CurseType byId(String id) {
        for (CurseType value : values()) if (value.id.equals(id)) return value;
        return null;
    }
}
