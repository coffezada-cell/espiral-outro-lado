package dev.espiral.arsenal.system;

import java.util.Locale;

public enum ParanormalPower {
    IRON_BLOOD("Sangue de Ferro", ElementType.BLOOD),
    LIVING_BLOOD("Sangue Vivo", ElementType.BLOOD),
    BOILING_BLOOD("Sangue Fervente", ElementType.BLOOD),
    INSANE_ANATOMY("Anatomia Insana", ElementType.BLOOD),
    KNOWLEDGE_EXPANSION("Expansão de Conhecimento", ElementType.KNOWLEDGE),
    HIDDEN_PERCEPTION("Percepção Oculta", ElementType.KNOWLEDGE),
    PRECOGNITION("Precognição", ElementType.KNOWLEDGE),
    FAITH_RITUAL("Ritual de Fé", ElementType.KNOWLEDGE),
    DEATH_WRAPPED("Envolto em Morte", ElementType.DEATH),
    ESCAPE_DEATH("Escapar da Morte", ElementType.DEATH),
    IMPROVED_POTENTIAL("Potencial Aprimorado", ElementType.DEATH),
    TEMPORAL_SURGE("Surto Temporal", ElementType.DEATH),
    FORTUNATE("Afortunado", ElementType.ENERGY),
    LUCKY_BLOW("Golpe de Sorte", ElementType.ENERGY),
    PROTECTIVE_FIELD("Campo Protetor", ElementType.ENERGY),
    SHOCKING("Chocante", ElementType.ENERGY);

    private final String title;
    private final ElementType element;

    ParanormalPower(String title, ElementType element) {
        this.title = title;
        this.element = element;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public String title() { return title; }
    public ElementType element() { return element; }

    public String description() {
        return switch (this) {
            case IRON_BLOOD -> "+1 PV a cada 10% NEX; afinidade dobra o bônus.";
            case LIVING_BLOOD -> "Abaixo de metade da vida: Regeneração II; afinidade IV.";
            case BOILING_BLOOD -> "Abaixo de metade da vida: Força I; afinidade II.";
            case INSANE_ANATOMY -> "+2 de dano corpo a corpo e imunidade a Veneno; afinidade amplia imunidades.";
            case KNOWLEDGE_EXPANSION -> "+1 espaço de ritual; afinidade concede +2 no total.";
            case HIDDEN_PERCEPTION -> "Agachado: Visão Noturna e revela seres próximos; afinidade aumenta dano e crítico.";
            case PRECOGNITION -> "Parado por 2 s: +4 armadura; afinidade ativa em 1 s e concede +10.";
            case FAITH_RITUAL -> "30% de chance de preservar componente ritual; afinidade preserva sempre.";
            case DEATH_WRAPPED -> "Imune a lodo e teias; afinidade regenera ao pisar em lodo.";
            case ESCAPE_DEATH -> "Com até 3 PV: Regeneração IV uma vez a cada 3 min; afinidade evita morte uma vez a cada 10 min.";
            case IMPROVED_POTENTIAL -> "Recupera 1 PE a cada 10 s abaixo de metade; afinidade remove o limite.";
            case TEMPORAL_SURGE -> "Velocidade, Pressa e cadência de tiro; afinidade aumenta os efeitos.";
            case FORTUNATE -> "Sorte V; afinidade aumenta para Sorte X.";
            case LUCKY_BLOW -> "+5% de chance crítica; afinidade acrescenta +1 ao multiplicador.";
            case PROTECTIVE_FIELD -> "Ao sofrer dano: 10% de chance de Tela de Ruído II; afinidade aumenta a III.";
            case SHOCKING -> "Ao sofrer ataque: 5% de atingir o agressor com raio; afinidade 14%.";
        };
    }

    public static ParanormalPower byId(String id) {
        for (ParanormalPower power : values()) if (power.id().equals(id)) return power;
        return null;
    }
}
