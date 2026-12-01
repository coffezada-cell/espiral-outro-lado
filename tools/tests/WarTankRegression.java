import dev.espiral.arsenal.system.DefensiveSkillBonuses;
import dev.espiral.arsenal.system.SkillDefinition;

public final class WarTankRegression {
    public static void main(String[] args) {
        var normal = DefensiveSkillBonuses.forWarTank(false);
        var tank = DefensiveSkillBonuses.forWarTank(true);
        near(70, normal.block(100));
        near(65.5, tank.block(100));
        near(0.10, normal.dodgeChance());
        near(0.115, tank.dodgeChance());
        if (0.11F < normal.dodgeChance() || !(0.11F < tank.dodgeChance()))
            throw new AssertionError("Tank improves dodge without granting the base skill");
        near(0.25, normal.counterCriticalChance());
        near(0.2875, tank.counterCriticalChance());
        near(2.5, 1.5 + normal.counterCriticalMultiplier());
        near(2.65, 1.5 + tank.counterCriticalMultiplier());
        near(70, DefensiveSkillBonuses.forWarTank(false).block(100));
        if (SkillDefinition.byId("tanque_de_guerra") != SkillDefinition.WAR_TANK
                || SkillDefinition.byId("tanque_de_guerra_defensivo") != SkillDefinition.WAR_TANK_DEFENSE
                || SkillDefinition.WAR_TANK.id().equals(SkillDefinition.WAR_TANK_DEFENSE.id()))
            throw new AssertionError("Existing Desgarrado saves must remain distinct from the new tank");
        System.out.println("PASS: defensive scaling, counter criticals, unequipping and distinct saved skills");
    }
    private static void near(double expected, double actual) {
        if (Math.abs(expected - actual) > 0.00001) throw new AssertionError(expected + " != " + actual);
    }
}
