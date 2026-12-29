package dev.espiral.arsenal.system;

/** Pure progression rule shared by gameplay and regression checks. */
public final class VerissimoMissionGate {
    private VerissimoMissionGate() {}
    public static String available(int completedSamuelQuests, boolean sanatorioCompleted,
                                   boolean amalgamaCompleted, boolean aracnasitaCompleted,
                                   boolean sanatorioIssued, boolean aracnasitaIssued,
                                   boolean carnicalIssued) {
        if (!sanatorioIssued && completedSamuelQuests >= 4) return "sanatorio";
        if (sanatorioIssued && sanatorioCompleted && amalgamaCompleted && !aracnasitaIssued) return "aracnasita";
        if (aracnasitaIssued && aracnasitaCompleted && !carnicalIssued) return "carnical";
        return null;
    }
}
