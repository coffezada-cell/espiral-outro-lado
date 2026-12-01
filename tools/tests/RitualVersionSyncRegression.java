import dev.espiral.arsenal.client.ClientRitualState;
import dev.espiral.arsenal.system.RitualVersion;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import java.util.List;

public final class RitualVersionSyncRegression {
    public static void main(String[] args) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeVarInt(2);
            buffer.writeEnum(RitualVersion.DISCENTE);
            buffer.writeEnum(RitualVersion.VERDADEIRO);
            if (buffer.readVarInt() != 2) throw new AssertionError("Contagem");
            var versions = List.of(buffer.readEnum(RitualVersion.class), buffer.readEnum(RitualVersion.class));
            ClientRitualState.update(List.of("amaldicoar_arma_sangue", "armadura_de_sangue"),
                    List.of("4", "11"), versions, 0, false, false);
            expect("amaldicoar_arma_sangue", RitualVersion.DISCENTE);
            expect("armadura_de_sangue", RitualVersion.VERDADEIRO);
            ClientRitualState.select(1);
            expect("armadura_de_sangue", RitualVersion.VERDADEIRO);
            ClientRitualState.clear();
            expect("armadura_de_sangue", RitualVersion.PADRAO);
            ClientRitualState.update(List.of("amaldicoar_arma_sangue"), List.of("3"), List.of(), 0, false, false);
            expect("amaldicoar_arma_sangue", RitualVersion.PADRAO);
            System.out.println("PASS: versões na rede, seleção da roda e limpeza ao desconectar");
        } finally { buffer.release(); ClientRitualState.clear(); }
    }
    private static void expect(String id, RitualVersion expected) {
        if (ClientRitualState.version(id) != expected) throw new AssertionError(id + ": " + expected);
    }
}
