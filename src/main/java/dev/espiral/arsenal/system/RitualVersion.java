package dev.espiral.arsenal.system;

/** Version requirements from the NEX design documents. Unlisted rituals keep their original form. */
public enum RitualVersion {
    PADRAO(1), DISCENTE(3), VERDADEIRO(6);

    private final int papers;

    RitualVersion(int papers) { this.papers = papers; }
    public int papers() { return papers; }
    public String translationKey() { return "ritual_version.espiral_arsenal." + name().toLowerCase(); }

    public static RitualVersion forCopies(int copies) {
        return copies >= 6 ? VERDADEIRO : copies >= 3 ? DISCENTE : PADRAO;
    }

    public static RitualVersion byIndex(int index) {
        return values()[Math.max(0, Math.min(values().length - 1, index))];
    }

    public static boolean documented(RitualDefinition ritual) {
        return switch (ritual) {
            case BLOOD_LANCE, DEATH_TOUCH, ENERGY_BLAST, CURSE_WEAPON_BLOOD,
                    CURSE_WEAPON_DEATH, CURSE_WEAPON_ENERGY, CURSE_WEAPON_KNOWLEDGE,
                    UNMAKE_SYNAPSE, FLAY, PURGATORY, DECAY, CICATRIZATION,
                    DEFLAGRATION, SHOCKWAVE, SHADOW_TELEPORT, PHANTOM_LEAP,
                    ABSORB_ENTROPY, LACERATE, UNCONTROLLABLE_HATE, BLOOD_ARMOR,
                    MUD_TENTACLES, MORTAL_SPEED, GUIDED_BY_WHISPERS, VOMIT_PLAGUE,
                    OTHER_SIDE_STRENGTH, DESOLATING, NOISE_SCREEN, CURSE_TECHNOLOGY,
                    ENTROPIC_MIASMA, ATROCIOUS_WEAPON, DISTURBANCE, CHAOS_BREATHS,
                    DISPEL_SPIRITS, OCCULT_SIGHT, WHISPER_ZONE, TEMPORAL_LEAP -> true;
            default -> false;
        };
    }

    public static RitualVersion nextAvailable(RitualDefinition ritual, RitualVersion current,
                                              int direction, int papers, int availableCircle) {
        if (ritual == null || current == null || !documented(ritual)
                || direction != -1 && direction != 1) return null;
        for (int index = current.ordinal() + direction;
             index >= 0 && index < values().length; index += direction) {
            RitualVersion candidate = values()[index];
            if (papers >= candidate.papers() && candidate.circle(ritual) <= availableCircle)
                return candidate;
        }
        return null;
    }

    public int circle(RitualDefinition ritual) {
        int[] circles = switch (ritual) {
            case CURSE_WEAPON_BLOOD, CURSE_WEAPON_DEATH, CURSE_WEAPON_ENERGY,
                    CURSE_WEAPON_KNOWLEDGE -> new int[]{1, 1, 3};
            case ATROCIOUS_WEAPON, BLOOD_ARMOR, UNCONTROLLABLE_HATE,
                    DECAY, CURSE_TECHNOLOGY, UNMAKE_SYNAPSE -> new int[]{1, 2, 3};
            case OTHER_SIDE_STRENGTH -> new int[]{1, 2, 4};
            case DISTURBANCE, TEMPORAL_LEAP -> new int[]{2, 3, 4};
            case FLAY, ENTROPIC_MIASMA, MUD_TENTACLES,
                    DESOLATING -> new int[]{2, 2, 4};
            case LACERATE -> new int[]{1, 1, 3};
            case BLOOD_LANCE, DEATH_TOUCH -> new int[]{1, 1, 2};
            case PURGATORY -> new int[]{3, 4, 3};
            case VOMIT_PLAGUE -> new int[]{2, 3, 4};
            case CICATRIZATION -> new int[]{1, 2, 3};
            case ABSORB_ENTROPY -> new int[]{2, 3, 3};
            case MORTAL_SPEED, DISPEL_SPIRITS, PHANTOM_LEAP, CHAOS_BREATHS,
                    NOISE_SCREEN -> new int[]{2, 2, 3};
            case DEFLAGRATION -> new int[]{1, 3, 4};
            case SHOCKWAVE -> new int[]{3, 3, 4};
            case ENERGY_BLAST -> new int[]{1, 2, 3};
            case GUIDED_BY_WHISPERS -> new int[]{1, 2, 3};
            case OCCULT_SIGHT -> new int[]{1, 2, 3};
            case WHISPER_ZONE -> new int[]{2, 3, 3};
            case SHADOW_TELEPORT -> new int[]{2, 3, 3};
            default -> new int[]{ritual.circle(), ritual.circle(), ritual.circle()};
        };
        return circles[ordinal()];
    }

    public int effortCost(RitualDefinition ritual) {
        int[] costs = switch (ritual) {
            case CURSE_WEAPON_BLOOD, CURSE_WEAPON_DEATH, CURSE_WEAPON_ENERGY,
                    CURSE_WEAPON_KNOWLEDGE -> new int[]{3, 4, 6};
            case ATROCIOUS_WEAPON -> new int[]{5, 7, 10};
            case BLOOD_ARMOR -> new int[]{4, 7, 11};
            case FLAY -> new int[]{4, 6, 8};
            case LACERATE -> new int[]{2, 6, 7};
            case BLOOD_LANCE -> new int[]{3, 6, 7};
            case UNCONTROLLABLE_HATE -> new int[]{5, 9, 12};
            case PURGATORY -> new int[]{6, 9, 12};
            case VOMIT_PLAGUE -> new int[]{6, 8, 12};
            case CICATRIZATION -> new int[]{3, 4, 6};
            case ABSORB_ENTROPY -> new int[]{6, 8, 6};
            case DECAY -> new int[]{3, 7, 7};
            case ENTROPIC_MIASMA -> new int[]{3, 5, 10};
            case MUD_TENTACLES -> new int[]{5, 7, 9};
            case DEATH_TOUCH -> new int[]{3, 5, 6};
            case MORTAL_SPEED -> new int[]{5, 7, 9};
            case CURSE_TECHNOLOGY -> new int[]{4, 6, 7};
            case DEFLAGRATION -> new int[]{1, 2, 25};
            case DISPEL_SPIRITS -> new int[]{3, 4, 8};
            case SHOCKWAVE -> new int[]{6, 10, 15};
            case ENERGY_BLAST -> new int[]{3, 4, 7};
            case PHANTOM_LEAP -> new int[]{5, 7, 9};
            case CHAOS_BREATHS -> new int[]{4, 8, 10};
            case NOISE_SCREEN -> new int[]{6, 8, 10};
            case UNMAKE_SYNAPSE -> new int[]{4, 5, 7};
            case DESOLATING -> new int[]{4, 6, 8};
            case OTHER_SIDE_STRENGTH -> new int[]{3, 7, 12};
            case GUIDED_BY_WHISPERS -> new int[]{3, 5, 7};
            case DISTURBANCE -> new int[]{6, 8, 8};
            case SHADOW_TELEPORT -> new int[]{5, 6, 8};
            case OCCULT_SIGHT -> new int[]{2, 5, 6};
            case WHISPER_ZONE -> new int[]{5, 8, 11};
            default -> new int[]{ritual.effortCost(), ritual.effortCost(), ritual.effortCost()};
        };
        return costs[ordinal()];
    }

    public boolean requiresAffinity(RitualDefinition ritual) {
        if (this != VERDADEIRO) return false;
        return switch (ritual) {
            case CURSE_WEAPON_BLOOD, CURSE_WEAPON_DEATH, CURSE_WEAPON_ENERGY,
                    CURSE_WEAPON_KNOWLEDGE, ATROCIOUS_WEAPON, BLOOD_ARMOR,
                    UNCONTROLLABLE_HATE, PURGATORY, VOMIT_PLAGUE,
                    CICATRIZATION, ABSORB_ENTROPY, DECAY, ENTROPIC_MIASMA,
                    MUD_TENTACLES, CURSE_TECHNOLOGY, DEFLAGRATION,
                    DISPEL_SPIRITS, SHOCKWAVE, PHANTOM_LEAP, CHAOS_BREATHS,
                    NOISE_SCREEN, UNMAKE_SYNAPSE, OTHER_SIDE_STRENGTH,
                    SHADOW_TELEPORT -> true;
            default -> false;
        };
    }
}
