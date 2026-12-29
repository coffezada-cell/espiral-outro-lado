import dev.espiral.arsenal.system.QuestLedger;
import dev.espiral.arsenal.system.VerissimoMissionGate;
import java.util.List;

public final class QuestProgressRegression {
    public static void main(String[] args) {
        List<String> playerA = List.of();
        playerA = QuestLedger.advance(playerA, "sangue_inicio", 1, 1);
        playerA = QuestLedger.advance(playerA, "envelhecer_ferimento", 1, 1);
        playerA = QuestLedger.advance(playerA, "joelho_jogador", 1, 1);
        assertEquals(null, VerissimoMissionGate.available(3, false, false, false, false, false, false));
        playerA = QuestLedger.advance(playerA, "faca_sangrar", 10, 10);
        assertEquals("sanatorio", VerissimoMissionGate.available(4, false, false, false, false, false, false));
        playerA = QuestLedger.claim(playerA, "faca_sangrar", 10);
        assertEquals(playerA, QuestLedger.claim(playerA, "faca_sangrar", 10));
        assertEquals(true, QuestLedger.claimed(playerA, "faca_sangrar"));
        assertEquals(10, QuestLedger.progress(playerA, "faca_sangrar"));
        playerA = QuestLedger.advance(playerA, "sanatorio", 4, 4);
        assertEquals(null, VerissimoMissionGate.available(4, true, false, false, true, false, false));
        playerA = QuestLedger.advance(playerA, "amalgama_lodo", 1, 1);
        assertEquals("aracnasita", VerissimoMissionGate.available(6, true, true, false, true, false, false));
        assertEquals(null, VerissimoMissionGate.available(6, true, true, false, true, true, false));
        assertEquals("carnical", VerissimoMissionGate.available(7, true, true, true, true, true, false));
        assertEquals(null, VerissimoMissionGate.available(7, true, true, true, true, true, true));
        assertEquals(null, VerissimoMissionGate.available(0, true, true, true, false, false, false));
        assertEquals(null, VerissimoMissionGate.available(4, false, false, true, true, false, false));
        List<String> playerB = List.of();
        assertEquals(0, QuestLedger.progress(playerB, "sanatorio"));
        assertEquals(playerB, QuestLedger.claim(playerB, "sanatorio", 4));
        System.out.println("PASS: Samuel individual, reward once, Verissimo Sanatorio/Aracnasita/Carniçal gates");
    }
    private static void assertEquals(Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual))
            throw new AssertionError("Expected " + expected + " but got " + actual);
    }
}
