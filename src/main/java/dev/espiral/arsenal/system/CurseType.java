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
    REFLECT_RITUAL("refletir_ritual", ElementType.KNOWLEDGE, true),
    INTELLECTUAL("intelectual", ElementType.KNOWLEDGE, true),
    ARMOR_TIMELESS("armadura_atemporal", ElementType.DEATH, true),
    RUBRIC("rubrica", ElementType.BLOOD, true),
    UNHAUNTED_BLOOD("desassombrado_sangue", ElementType.BLOOD, true),
    UNHAUNTED_DEATH("desassombrado_morte", ElementType.DEATH, true),
    UNHAUNTED_ENERGY("desassombrado_energia", ElementType.ENERGY, true),
    UNHAUNTED_KNOWLEDGE("desassombrado_conhecimento", ElementType.KNOWLEDGE, true),
    UNHAUNTED_FEAR("desassombrado_medo", ElementType.FEAR, true),
    ADAPTED("armadura_adaptada", ElementType.BLOOD, true),
    DEAD_TERRAIN("terreno_morto", ElementType.DEATH, true),
    ANCIENT_TERRAIN("terreno_anciao", ElementType.KNOWLEDGE, true),
    ANARCHIC_TERRAIN("terreno_anarquico", ElementType.ENERGY, true),
    HOSTILE_TERRAIN("terreno_hostil", ElementType.BLOOD, true);

    public boolean unhaunted() { return name().startsWith("UNHAUNTED_"); }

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
    public net.minecraft.network.chat.MutableComponent tooltipName() {
        String glyph = Character.toString((char) (0xE100 + element.ordinal()));
        var icon = net.minecraft.network.chat.Component.literal(glyph)
                .withStyle(style -> style.withFont(dev.espiral.arsenal.EspiralArsenal.id("ritual_symbols"))
                        .withColor(net.minecraft.ChatFormatting.WHITE));
        return net.minecraft.network.chat.Component.empty().append(icon).append(" ")
                .append(net.minecraft.network.chat.Component.translatable(translationKey()).withStyle(element.color()));
    }

    public String translationKey() { return "curse.espiral_arsenal." + id; }

    public static CurseType byId(String id) {
        for (CurseType value : values()) if (value.id.equals(id)) return value;
        return null;
    }
}
