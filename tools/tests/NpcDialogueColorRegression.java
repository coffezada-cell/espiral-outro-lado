import dev.espiral.arsenal.entity.OrderNpcKind;
import dev.espiral.arsenal.system.NpcDialogueManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Checks effective inherited colors, not just the component's local style. */
public final class NpcDialogueColorRegression {
    public static void main(String[] args) throws Exception {
        var method = NpcDialogueManager.class.getDeclaredMethod("styledLine", OrderNpcKind.class, String.class);
        method.setAccessible(true);
        for (OrderNpcKind kind : OrderNpcKind.values()) {
            Component result = (Component) method.invoke(null, kind, "<" + kind.displayName() + ">: §cOlá, agente.");
            List<Integer> colors = new ArrayList<>();
            result.visit((style, text) -> {
                if (!text.isBlank()) colors.add(style.getColor() == null ? null : style.getColor().getValue());
                return Optional.empty();
            }, Style.EMPTY);
            if (!result.getString().equals("<" + kind.displayName() + "> Olá, agente."))
                throw new AssertionError("Fala alterada: " + result.getString());
            if (colors.size() != 2 || colors.get(0) == null
                    || colors.get(0).equals(ChatFormatting.WHITE.getColor())
                    || !colors.get(1).equals(ChatFormatting.WHITE.getColor()))
                throw new AssertionError(kind + ": cores efetivas incorretas " + colors);
        }
        Component plain = (Component) method.invoke(null, OrderNpcKind.AGATHA, "§cMensagem sem prefixo");
        if (plain.getStyle().getColor().getValue() != ChatFormatting.WHITE.getColor())
            throw new AssertionError("Mensagem sem prefixo não está branca");
        System.out.println("PASS: nomes coloridos e falas brancas nos seis tipos de NPC, sem herança de cor");
    }
}
