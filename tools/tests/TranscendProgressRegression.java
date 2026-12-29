import dev.espiral.arsenal.system.TranscendProgress;
import dev.espiral.arsenal.system.SkillDefinition;
import dev.espiral.arsenal.client.ClientSkillState;
import java.util.List;

public final class TranscendProgressRegression {
    public static void main(String[] args) {
        for (int nex = 0; nex <= 99; nex++) {
            int earned = 0, next = -1;
            for (int threshold : new int[]{25, 35, 50, 60, 75, 90}) {
                if (nex >= threshold) earned++;
                else if (next < 0) next = threshold;
            }
            if (TranscendProgress.nextPointNex(nex) != next) throw new AssertionError("next milestone " + nex);
            for (int spent = 0; spent <= 8; spent++)
                if (TranscendProgress.availablePoints(nex, spent) != Math.max(0, earned - spent))
                    throw new AssertionError("points at " + nex + " with purchases " + spent);
        }
        ClientSkillState.update(List.of(), 2);
        ClientSkillState.updatePermanent(List.of(SkillDefinition.HOLD_TRIGGER.id()));
        if (!ClientSkillState.has(SkillDefinition.HOLD_TRIGGER) || !ClientSkillState.activeIds().isEmpty())
            throw new AssertionError("permanent skill recognition");
        ClientSkillState.update(List.of(SkillDefinition.FAST_ATTACK.id()), 2);
        if (!ClientSkillState.has(SkillDefinition.HOLD_TRIGGER)) throw new AssertionError("deck changed");
        ClientSkillState.updatePermanent(List.of());
        if (ClientSkillState.has(SkillDefinition.HOLD_TRIGGER) || !ClientSkillState.has(SkillDefinition.FAST_ATTACK))
            throw new AssertionError("reset and separate active skills");
        System.out.println("PASS: every NEX 0..99, six milestones, prior purchases, next milestone, permanent trigger skill, deck change and reset");
    }
}
