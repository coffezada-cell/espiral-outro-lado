package dev.espiral.arsenal.system;

/** Scales only each defensive skill's bonus, leaving the baseline critical multiplier unchanged. */
public record DefensiveSkillBonuses(float dodgeChance, float blockReduction,
                                    float counterCriticalChance, float counterCriticalMultiplier) {
    private static final DefensiveSkillBonuses NORMAL = scaled(1.0F);
    private static final DefensiveSkillBonuses TANK = scaled(1.15F);

    public static DefensiveSkillBonuses forWarTank(boolean equipped) { return equipped ? TANK : NORMAL; }

    private static DefensiveSkillBonuses scaled(float factor) {
        return new DefensiveSkillBonuses(0.10F * factor, 0.30F * factor, 0.25F * factor, factor);
    }

    public float block(float incoming) { return incoming * (1.0F - blockReduction); }
}
