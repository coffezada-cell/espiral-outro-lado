package dev.espiral.arsenal.client;

import dev.espiral.arsenal.system.RitualDefinition;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class RitualParticleRenderer {
    private static final DustParticleOptions BLOOD = dust(0.72F, 0.015F, 0.025F, 0.78F);
    private static final DustParticleOptions BLOOD_BRIGHT = dust(1.0F, 0.06F, 0.08F, 0.62F);
    private static final DustParticleOptions PLAGUE_CORE = dust(0.78F, 0.03F, 0.06F, 0.46F);
    private static final DustParticleOptions PLAGUE_EDGE = dust(0.96F, 0.10F, 0.13F, 0.30F);
    private static final DustParticleOptions DEATH = dust(0.11F, 0.12F, 0.15F, 0.82F);
    private static final DustParticleOptions DEATH_PALE = dust(0.43F, 0.45F, 0.50F, 0.58F);
    private static final DustParticleOptions ENERGY = dust(0.64F, 0.08F, 0.96F, 0.70F);
    private static final DustParticleOptions ENERGY_BLUE = dust(0.10F, 0.72F, 0.94F, 0.55F);
    private static final DustParticleOptions KNOWLEDGE = dust(1.0F, 0.69F, 0.07F, 0.68F);
    private static final DustParticleOptions KNOWLEDGE_DARK = dust(0.43F, 0.22F, 0.015F, 0.58F);
    private static final DustParticleOptions FEAR = dust(0.30F, 0.025F, 0.43F, 0.72F);
    private static final DustParticleOptions FEAR_PALE = dust(0.60F, 0.20F, 0.72F, 0.52F);
    private static final Map<Integer, GlowState> GLOWING_ENTITIES = new HashMap<>();
    private static ClientLevel glowingLevel;
    private static final int MAX_ACTIVE_VISUALS = 32;
    private static final int VISUAL_LIFETIME = 14;
    private static final Deque<ActiveVisual> ACTIVE_VISUALS = new ArrayDeque<>();
    private static ClientLevel visualLevel;
    private static ActiveVisual renderingVisual;

    private RitualParticleRenderer() {}

    public static void markGlowing(ClientLevel level, List<Integer> entityIds, int durationTicks) {
        ensureGlowLevel(level);
        long untilTick = level.getGameTime() + Math.max(1, durationTicks);
        for (int entityId : entityIds) {
            Entity entity = level.getEntity(entityId);
            if (entity == null) continue;
            GlowState current = GLOWING_ENTITIES.get(entityId);
            boolean previouslyGlowing = current != null
                    ? current.previouslyGlowing : entity.isCurrentlyGlowing();
            GLOWING_ENTITIES.put(entityId,
                    new GlowState(previouslyGlowing, Math.max(untilTick,
                            current == null ? 0L : current.untilTick)));
            entity.setGlowingTag(true);
        }
    }

    public static void tick(ClientLevel level) {
        if (level == null) {
            clearGlowState();
            ACTIVE_VISUALS.clear();
            visualLevel = null;
            return;
        }
        ensureGlowLevel(level);
        if (visualLevel != level) {
            ACTIVE_VISUALS.clear();
            visualLevel = level;
        }
        long now = level.getGameTime();
        Iterator<Map.Entry<Integer, GlowState>> iterator = GLOWING_ENTITIES.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Integer, GlowState> entry = iterator.next();
            if (now <= entry.getValue().untilTick) continue;
            Entity entity = level.getEntity(entry.getKey());
            if (entity != null && !entry.getValue().previouslyGlowing) entity.setGlowingTag(false);
            iterator.remove();
        }

        Iterator<ActiveVisual> visuals = ACTIVE_VISUALS.iterator();
        while (visuals.hasNext()) {
            ActiveVisual visual = visuals.next();
            RandomSource random = RandomSource.create(visual.seed + visual.age * 31L);
            renderingVisual = visual;
            try {
                if (visual.ritual == RitualDefinition.GUIDED_BY_WHISPERS) {
                    if (visual.age < 10) guidedByWhispers(level, visual.center, random);
                } else if (visual.age < 5) {
                    preparation(level, visual, random);
                } else if (visual.age == 5) {
                    activate(level, visual.ritual, visual.source, visual.center, visual.targets, random);
                } else {
                    finalization(level, visual, random);
                }
            } finally {
                renderingVisual = null;
            }
            visual.age++;
            if (visual.age >= VISUAL_LIFETIME) visuals.remove();
        }
    }

    private static void ensureGlowLevel(ClientLevel level) {
        if (glowingLevel == level) return;
        clearGlowState();
        glowingLevel = level;
    }

    private static void clearGlowState() {
        if (glowingLevel != null) {
            for (Map.Entry<Integer, GlowState> entry : GLOWING_ENTITIES.entrySet()) {
                Entity entity = glowingLevel.getEntity(entry.getKey());
                if (entity != null && !entry.getValue().previouslyGlowing) entity.setGlowingTag(false);
            }
        }
        GLOWING_ENTITIES.clear();
        glowingLevel = null;
    }

    public static void spawn(ClientLevel level, String ritualId, Vec3 source, Vec3 center, List<Vec3> targets) {
        RitualDefinition ritual = RitualDefinition.byId(ritualId);
        if (ritual == null) return;
        if (Minecraft.getInstance().player != null
                && Minecraft.getInstance().player.position().distanceToSqr(center) > 64.0D * 64.0D) return;
        if (visualLevel != level) {
            ACTIVE_VISUALS.clear();
            visualLevel = level;
        }
        while (ACTIVE_VISUALS.size() >= MAX_ACTIVE_VISUALS) ACTIVE_VISUALS.removeFirst();
        long seed = level.getGameTime() * 31L
                ^ Double.doubleToLongBits(center.x * 17.0D + center.y * 7.0D + center.z);
        ACTIVE_VISUALS.addLast(new ActiveVisual(ritual, source, center,
                List.copyOf(targets.subList(0, Math.min(8, targets.size()))), seed));
    }

    private static void activate(ClientLevel level, RitualDefinition ritual, Vec3 source,
                                 Vec3 center, List<Vec3> targets, RandomSource random) {
        switch (ritual) {
            case BLOOD_LANCE -> bloodLance(level, source, center, random);
            case DEATH_TOUCH -> deathTouch(level, source, center, random);
            case ENERGY_BLAST -> energyBlast(level, source, center, random);
            case CURSE_WEAPON_BLOOD, CURSE_WEAPON_DEATH,
                    CURSE_WEAPON_ENERGY, CURSE_WEAPON_KNOWLEDGE ->
                    curseWeapon(level, center, ritual.element());
            case OCCULT_SIGHT -> occultSight(level, center, targets);
            case UNMAKE_SYNAPSE -> unmakeSynapse(level, source, center, random);
            case FLAY -> flay(level, source, center, random);
            case PURGATORY -> purgatory(level, center, targets);
            case DECAY -> decay(level, center, random);
            case CICATRIZATION -> cicatrization(level, center, random);
            case DEFLAGRATION -> deflagration(level, center, random);
            case SHOCKWAVE -> shockwave(level, center, targets);
            case SHADOW_TELEPORT -> shadowTeleport(level, source, center, random);
            case PHANTOM_LEAP -> phantomLeap(level, source, center, targets);
            case ABSORB_ENTROPY -> absorbEntropy(level, center, random);
            case LACERATE -> lacerate(level, source, center, random);
            case UNCONTROLLABLE_HATE -> uncontrollableHate(level, center);
            case BLOOD_ARMOR -> bloodArmor(level, center);
            case MUD_TENTACLES -> mudTentacles(level, center, random);
            case MORTAL_SPEED -> mortalSpeed(level, center);
            case GUIDED_BY_WHISPERS -> { }
            case WHISPER_ZONE -> whisperZone(level, center, targets, random);
            case VOMIT_PLAGUE -> vomitPlague(level, center);
            case OTHER_SIDE_STRENGTH -> otherSideStrength(level, center);
            case DESOLATING -> desolating(level, center);
            case ATROCIOUS_WEAPON -> atrociousWeapon(level, center);
            case CURSE_TECHNOLOGY -> curseTechnology(level, center, random);
            case CINERARIA -> cineraria(level, center, random);
            case TERRIFY -> terrify(level, source, center, random);
            case FEAR_BLADE -> otherSideStrength(level, center);
            case NOISE_SCREEN -> noiseScreen(level, center);
            case ENTROPIC_MIASMA -> entropicMiasma(level, center, targets, random);
            case DISTURBANCE -> unmakeSynapse(level, source, center, random);
            case CHAOS_BREATHS -> otherSideStrength(level, center);
            case DISPEL_SPIRITS -> dispelSpirits(level, center, random);
            case MUD_WEBS, TEMPORAL_LEAP -> {
                for (int i = 0; i < 24; i++) {
                    double angle = i * Math.PI / 12;
                    add(level, ParticleTypes.ENCHANT, center.add(Math.cos(angle) * 1.5D,
                            random.nextDouble() * 0.5D, Math.sin(angle) * 1.5D),
                            new Vec3(0.0D, 0.025D, 0.0D));
                }
            }
        }
    }

    private static void preparation(ClientLevel level, ActiveVisual visual, RandomSource random) {
        float progress = (visual.age + 1) / 5.0F;
        ParticleOptions primary = primary(visual.ritual);
        ParticleOptions secondary = secondary(visual.ritual);
        switch (visualKind(visual.ritual)) {
            case PROJECTILE -> {
                Vec3 direction = direction(visual.source, visual.center);
                Vec3 right = horizontalRight(direction);
                for (int side : new int[]{-1, 0, 1}) {
                    Vec3 point = visual.source.lerp(visual.center, progress * 0.48D)
                            .add(right.scale(side * (1.0D - progress) * 0.16D));
                    add(level, side == 0 ? secondary : primary, point, direction.scale(0.02D));
                }
            }
            case AREA -> {
                double radius = areaRadius(visual.ritual);
                double formingRadius = radius * (1.42D - progress * 0.42D);
                for (int point = 0; point < 4; point++) {
                    double angle = visual.age * 0.48D + point * Math.PI / 2.0D;
                    Vec3 inward = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
                    addRitual(level, visual.ritual, (point & 1) == 0 ? primary : secondary,
                            visual.center.add(inward.scale(formingRadius)).add(0.0D, 0.05D, 0.0D),
                            inward.scale(-0.025D));
                }
            }
            case WEAPON, SELF -> {
                for (int arm = 0; arm < 3; arm++) {
                    double angle = visual.age * 0.72D + arm * Math.PI * 2.0D / 3.0D;
                    double radius = 0.72D - progress * 0.30D;
                    Vec3 point = visual.center.add(Math.cos(angle) * radius,
                            -0.58D + progress * 1.18D, Math.sin(angle) * radius);
                    add(level, arm == 0 ? secondary : primary, point,
                            new Vec3(0.0D, 0.018D, 0.0D));
                    if (visual.ritual == RitualDefinition.OTHER_SIDE_STRENGTH) {
                        add(level, ModParticles.MIND_SOUL, point, new Vec3(0.0D, 0.025D, 0.0D));
                    }
                }
            }
            case MOBILITY -> {
                Vec3 right = horizontalRight(direction(visual.source, visual.center));
                Vec3 base = visual.source.lerp(visual.center, progress * 0.62D);
                add(level, primary, base.add(right.scale(0.22D)), Vec3.ZERO);
                add(level, secondary, base.add(right.scale(-0.22D)), Vec3.ZERO);
            }
            case TARGET -> {
                Vec3 target = visual.targets.isEmpty() ? visual.center : visual.targets.get(0);
                double radius = 0.88D * (1.0D - progress * 0.68D);
                for (int corner = 0; corner < 4; corner++) {
                    double angle = corner * Math.PI / 2.0D + Math.PI / 4.0D;
                    addRitual(level, visual.ritual, (corner & 1) == 0 ? primary : secondary,
                            target.add(Math.cos(angle) * radius, progress * 0.5D,
                                    Math.sin(angle) * radius), Vec3.ZERO);
                }
            }
        }
    }

    private static void finalization(ClientLevel level, ActiveVisual visual, RandomSource random) {
        float progress = (visual.age - 5) / (float) (VISUAL_LIFETIME - 5);
        ParticleOptions primary = primary(visual.ritual);
        ParticleOptions secondary = secondary(visual.ritual);
        switch (visualKind(visual.ritual)) {
            case AREA -> {
                double radius = areaRadius(visual.ritual) * (1.0D + progress * 0.18D);
                for (int point = 0; point < 3; point++) {
                    double angle = visual.age * 0.31D + point * Math.PI * 2.0D / 3.0D;
                    Vec3 outward = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
                    addRitual(level, visual.ritual, point == 0 ? secondary : primary,
                            visual.center.add(outward.scale(radius)).add(0.0D, 0.06D, 0.0D),
                            outward.scale(0.012D));
                }
            }
            case PROJECTILE, TARGET -> {
                List<Vec3> points = visual.targets.isEmpty() ? List.of(visual.center) : visual.targets;
                for (int index = 0; index < Math.min(3, points.size()); index++) {
                    Vec3 velocity = randomVector(random, 0.025D).add(0.0D, -0.012D, 0.0D);
                    addRitual(level, visual.ritual, index == 0 ? secondary : primary,
                            points.get(index).add(randomVector(random, 0.18D)), velocity);
                }
            }
            case WEAPON, SELF -> {
                double angle = visual.age * 0.66D;
                Vec3 outward = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
                add(level, primary, visual.center.add(outward.scale(0.42D + progress * 0.45D))
                        .add(0.0D, progress * 0.9D, 0.0D),
                        outward.scale(0.018D).add(0.0D, 0.018D, 0.0D));
                add(level, secondary, visual.center.add(outward.scale(-0.36D - progress * 0.3D))
                        .add(0.0D, progress * 0.7D, 0.0D), new Vec3(0.0D, 0.012D, 0.0D));
                if (visual.ritual == RitualDefinition.OTHER_SIDE_STRENGTH) {
                    add(level, ModParticles.MIND_SOUL,
                            visual.center.add(outward.scale(0.3D)).add(0.0D, progress * 0.5D, 0.0D),
                            new Vec3(0.0D, 0.025D, 0.0D));
                }
            }
            case MOBILITY -> {
                Vec3 point = visual.source.lerp(visual.center, Math.min(1.0D, progress + 0.18D));
                add(level, primary, point.add(randomVector(random, 0.20D)),
                        new Vec3(0.0D, 0.018D, 0.0D));
                add(level, secondary, point.add(randomVector(random, 0.20D)),
                        new Vec3(0.0D, 0.012D, 0.0D));
            }
        }
    }

    private static VisualKind visualKind(RitualDefinition ritual) {
        return switch (ritual) {
            case BLOOD_LANCE, ENERGY_BLAST, UNMAKE_SYNAPSE, FLAY, DEFLAGRATION, LACERATE ->
                    VisualKind.PROJECTILE;
            case OCCULT_SIGHT, GUIDED_BY_WHISPERS, PURGATORY, SHOCKWAVE, WHISPER_ZONE,
                    VOMIT_PLAGUE, CINERARIA, ENTROPIC_MIASMA, DISPEL_SPIRITS, TEMPORAL_LEAP, MUD_WEBS -> VisualKind.AREA;
            case CURSE_WEAPON_BLOOD, CURSE_WEAPON_DEATH, CURSE_WEAPON_ENERGY,
                    CURSE_WEAPON_KNOWLEDGE, DESOLATING,
                    ATROCIOUS_WEAPON, CURSE_TECHNOLOGY -> VisualKind.WEAPON;
            case SHADOW_TELEPORT, PHANTOM_LEAP -> VisualKind.MOBILITY;
            case ABSORB_ENTROPY, UNCONTROLLABLE_HATE, MORTAL_SPEED, FEAR_BLADE,
                    OTHER_SIDE_STRENGTH, NOISE_SCREEN, BLOOD_ARMOR, CHAOS_BREATHS -> VisualKind.SELF;
            case DEATH_TOUCH, DECAY, CICATRIZATION, MUD_TENTACLES, TERRIFY,
                    DISTURBANCE -> VisualKind.TARGET;
        };
    }

    private static double areaRadius(RitualDefinition ritual) {
        return switch (ritual) {
            case OCCULT_SIGHT -> 8.0D;
            case GUIDED_BY_WHISPERS -> 7.0D;
            case CINERARIA -> 7.0D;
            case SHOCKWAVE -> 4.0D;
            case PURGATORY, WHISPER_ZONE -> 2.5D;
            case ENTROPIC_MIASMA -> 1.75D;
            case DISPEL_SPIRITS -> 1.5D;
            case VOMIT_PLAGUE -> 1.5D;
            default -> 2.0D;
        };
    }

    private static void dispelSpirits(ClientLevel level, Vec3 center, RandomSource random) {
        ring(level, center.add(0.0D, 0.08D, 0.0D), 1.5D, 24, ENERGY, 0.01D);
        for (int index = 0; index < 36; index++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double radius = Math.sqrt(random.nextDouble()) * 1.5D;
            Vec3 petal = center.add(Math.cos(angle) * radius,
                    1.7D + random.nextDouble() * 2.0D, Math.sin(angle) * radius);
            add(level, ParticleTypes.CHERRY_LEAVES, petal,
                    new Vec3(0.0D, -0.02D, 0.0D));
        }
    }

    private static void bloodLance(ClientLevel level, Vec3 source, Vec3 center, RandomSource random) {
        Vec3 direction = direction(source, center);
        Vec3 right = horizontalRight(direction);
        double distance = Math.min(16.0D, source.distanceTo(center));
        int segments = Math.max(7, Math.min(13, (int) Math.ceil(distance * 0.82D)));

        for (int index = 1; index <= segments; index++) {
            double progress = index / (double) segments;
            Vec3 point = source.lerp(center, progress);
            add(level, (index & 1) == 0 ? BLOOD_BRIGHT : BLOOD, point, direction.scale(0.012D));
        }
        for (int side : new int[]{-1, 1}) {
            for (int step = 1; step <= 3; step++) {
                Vec3 point = center.subtract(direction.scale(step * 0.18D))
                        .add(right.scale(side * step * 0.13D));
                add(level, BLOOD_BRIGHT, point, Vec3.ZERO);
            }
        }
        ring(level, center.add(0.0D, 0.10D, 0.0D), 2.55D, 12, BLOOD, 0.012D);
        for (int index = 0; index < 4; index++) {
            Vec3 velocity = randomVector(random, 0.045D).add(0.0D, 0.035D, 0.0D);
            add(level, ParticleTypes.DAMAGE_INDICATOR, center.add(0.0D, 0.28D, 0.0D), velocity);
        }
    }

    private static void deathTouch(ClientLevel level, Vec3 source, Vec3 center, RandomSource random) {
        Vec3 forward = direction(source, center);
        Vec3 right = horizontalRight(forward);
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 palm = center.add(0.0D, 0.46D, 0.0D);

        for (int point = 0; point < 8; point++) {
            double angle = point * Math.PI * 2.0D / 8.0D;
            Vec3 position = palm.add(right.scale(Math.cos(angle) * 0.48D))
                    .add(up.scale(Math.sin(angle) * 0.31D));
            add(level, point % 3 == 0 ? DEATH_PALE : DEATH, position, new Vec3(0.0D, 0.006D, 0.0D));
        }
        double[] lengths = {0.46D, 0.68D, 0.82D, 0.66D, 0.43D};
        for (int finger = 0; finger < lengths.length; finger++) {
            double lateral = (finger - 2) * 0.22D;
            for (int joint = 1; joint <= 3; joint++) {
                Vec3 position = palm.add(right.scale(lateral))
                        .add(up.scale(0.22D + lengths[finger] * joint / 3.0D));
                add(level, finger == 2 ? DEATH_PALE : DEATH, position, new Vec3(0.0D, 0.008D, 0.0D));
            }
        }
        ring(level, center.add(0.0D, 0.08D, 0.0D), 2.48D, 9, DEATH, -0.008D);
        for (int index = 0; index < 4; index++) {
            Vec3 position = center.add(randomVector(random, 0.48D)).add(0.0D, 0.22D, 0.0D);
            add(level, index == 0 ? ParticleTypes.SOUL : ParticleTypes.ASH,
                    position, new Vec3(0.0D, 0.025D + random.nextDouble() * 0.018D, 0.0D));
        }
    }

    private static void energyBlast(ClientLevel level, Vec3 source, Vec3 center, RandomSource random) {
        add(level, ParticleTypes.SONIC_BOOM, center.add(0.0D, 0.34D, 0.0D), Vec3.ZERO);
        add(level, ModParticles.ENERGY_RAY, center.add(0.0D, 0.34D, 0.0D), Vec3.ZERO);
        for (int step = 1; step <= 6; step++) {
            Vec3 point = source.lerp(center, step / 7.0D);
            add(level, step % 2 == 0 ? ENERGY_BLUE : ENERGY, point, Vec3.ZERO);
        }
        for (int point = 0; point < 12; point++) {
            double angle = point * Math.PI * 2.0D / 12.0D;
            Vec3 outward = new Vec3(Math.cos(angle), 0.12D, Math.sin(angle));
            Vec3 position = center.add(outward.scale(0.84D)).add(0.0D, 0.20D, 0.0D);
            add(level, point % 2 == 0 ? ENERGY_BLUE : ENERGY, position, outward.scale(0.028D));
        }
        for (int index = 0; index < 6; index++) {
            add(level, ParticleTypes.ELECTRIC_SPARK, center.add(0.0D, 0.32D, 0.0D),
                    randomVector(random, 0.13D).add(0.0D, random.nextDouble() * 0.045D, 0.0D));
        }
    }

    private static void curseWeapon(ClientLevel level, Vec3 center, ElementType element) {
        ParticleOptions primary = primary(element);
        ParticleOptions secondary = secondary(element);
        for (int point = 0; point < 16; point++) {
            double angle = point * Math.PI * 0.42D;
            double y = -0.62D + point * 0.085D;
            Vec3 radial = new Vec3(Math.cos(angle) * 0.34D, y, Math.sin(angle) * 0.34D);
            add(level, (point & 1) == 0 ? primary : secondary, center.add(radial),
                    radial.scale(-0.015D));
        }
        ring(level, center.add(0.0D, -0.58D, 0.0D), 0.43D, 8, primary, 0.0D);
        ring(level, center.add(0.0D, 0.68D, 0.0D), 0.43D, 8, secondary, 0.0D);
        add(level, ParticleTypes.ENCHANT, center, new Vec3(0.0D, 0.025D, 0.0D));
        switch (element) {
            case BLOOD -> {
                for (int spike = 0; spike < 6; spike++) {
                    double angle = spike * Math.PI / 3.0D;
                    Vec3 outward = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
                    add(level, BLOOD_BRIGHT, center.add(outward.scale(0.72D)), outward.scale(0.025D));
                }
            }
            case DEATH -> {
                for (int drop = 0; drop < 6; drop++) {
                    add(level, drop % 2 == 0 ? ParticleTypes.ASH : DEATH_PALE,
                            center.add(0.0D, 0.85D - drop * 0.25D, 0.0D),
                            new Vec3(0.0D, -0.02D, 0.0D));
                }
            }
            case ENERGY -> {
                for (int arc = 0; arc < 5; arc++) {
                    double angle = arc * Math.PI * 0.8D;
                    add(level, ParticleTypes.ELECTRIC_SPARK,
                            center.add(Math.cos(angle) * 0.58D, (arc - 2) * 0.20D,
                                    Math.sin(angle) * 0.58D), Vec3.ZERO);
                }
            }
            case KNOWLEDGE -> {
                ring(level, center, 0.72D, 4, KNOWLEDGE, 0.0D);
                add(level, ParticleTypes.ENCHANT, center.add(0.0D, 0.9D, 0.0D), Vec3.ZERO);
            }
            case FEAR -> ring(level, center, 0.82D, 3, FEAR_PALE, -0.02D);
        }
    }

    private static void occultSight(ClientLevel level, Vec3 center, List<Vec3> targets) {
        ring(level, center, 8.0D, 24, KNOWLEDGE_DARK, 0.0D);
        ring(level, center.add(0.0D, 0.16D, 0.0D), 1.15D, 12, KNOWLEDGE, 0.008D);
        for (int point = -3; point <= 3; point++) {
            add(level, point == 0 ? ParticleTypes.END_ROD : KNOWLEDGE,
                    center.add(point * 0.13D, 0.28D - Math.abs(point) * 0.035D, 0.0D), Vec3.ZERO);
        }
        for (int index = 0; index < Math.min(8, targets.size()); index++) {
            Vec3 target = targets.get(index);
            ring(level, target, 0.38D, 5, KNOWLEDGE, 0.006D);
            add(level, ParticleTypes.ENCHANTED_HIT, target, Vec3.ZERO);
        }
    }

    private static void unmakeSynapse(ClientLevel level, Vec3 source, Vec3 center, RandomSource random) {
        Vec3 forward = direction(source, center);
        Vec3 right = horizontalRight(forward);
        for (int step = 1; step <= 10; step++) {
            double progress = step / 11.0D;
            double offset = (step % 2 == 0 ? 1.0D : -1.0D) * 0.16D;
            add(level, step % 3 == 0 ? ParticleTypes.ENCHANTED_HIT : ModParticles.MIND_SOUL,
                    source.lerp(center, progress).add(right.scale(offset)), Vec3.ZERO);
        }
        for (int side : new int[]{-1, 1}) {
            for (int point = 0; point < 7; point++) {
                double angle = -Math.PI * 0.55D + point * Math.PI * 0.18D;
                Vec3 position = center.add(right.scale(side * (0.25D + Math.cos(angle) * 0.34D)))
                        .add(0.0D, 0.30D + Math.sin(angle) * 0.42D, 0.0D);
                add(level, ModParticles.MIND_SOUL, position, Vec3.ZERO);
            }
        }
        for (int index = 0; index < 4; index++) {
            add(level, ParticleTypes.CRIT, center, randomVector(random, 0.10D));
        }
    }

    private static void flay(ClientLevel level, Vec3 source, Vec3 center, RandomSource random) {
        Vec3 right = horizontalRight(direction(source, center));
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);
        for (int slash = -1; slash <= 1; slash++) {
            for (int step = -4; step <= 4; step++) {
                Vec3 position = center.add(right.scale(step * 0.16D + slash * 0.24D))
                        .add(up.scale(step * 0.12D - slash * 0.08D));
                add(level, step % 2 == 0 ? BLOOD_BRIGHT : BLOOD, position,
                        new Vec3(0.0D, -0.012D, 0.0D));
            }
        }
        for (int drop = 0; drop < 5; drop++) {
            add(level, ParticleTypes.DAMAGE_INDICATOR,
                    center.add(randomVector(random, 0.35D)), new Vec3(0.0D, -0.035D, 0.0D));
        }
    }

    private static void purgatory(ClientLevel level, Vec3 center, List<Vec3> targets) {
        double half = 2.5D;
        for (int step = 0; step <= 10; step++) {
            double axis = -half + step * 0.5D;
            add(level, BLOOD, center.add(axis, 0.05D, -half), Vec3.ZERO);
            add(level, BLOOD, center.add(axis, 0.05D, half), Vec3.ZERO);
            add(level, BLOOD_BRIGHT, center.add(-half, 0.05D, axis), Vec3.ZERO);
            add(level, BLOOD_BRIGHT, center.add(half, 0.05D, axis), Vec3.ZERO);
        }
        for (int x : new int[]{-1, 1}) {
            for (int z : new int[]{-1, 1}) {
                for (int height = 1; height <= 3; height++) {
                    add(level, BLOOD, center.add(x * half, height * 0.46D, z * half),
                            new Vec3(0.0D, 0.008D, 0.0D));
                }
            }
        }
        for (int index = 0; index < Math.min(8, targets.size()); index++) {
            add(level, ParticleTypes.DAMAGE_INDICATOR, targets.get(index), Vec3.ZERO);
        }
    }

    private static void decay(ClientLevel level, Vec3 center, RandomSource random) {
        for (int point = 0; point < 18; point++) {
            double angle = point * 0.72D;
            double radius = 0.72D * (1.0D - point / 22.0D);
            Vec3 position = center.add(Math.cos(angle) * radius,
                    0.92D - point * 0.065D, Math.sin(angle) * radius);
            addColoredSpell(level, RitualDefinition.DECAY, position);
        }
        for (int index = 0; index < 6; index++) {
            add(level, index % 2 == 0 ? ParticleTypes.ASH : ParticleTypes.MYCELIUM,
                    center.add(randomVector(random, 0.42D)), new Vec3(0.0D, -0.015D, 0.0D));
        }
    }

    private static void cicatrization(ClientLevel level, Vec3 center, RandomSource random) {
        for (int stitch = -4; stitch <= 4; stitch++) {
            double y = stitch * 0.14D;
            add(level, DEATH_PALE, center.add(-0.24D, y, 0.0D), new Vec3(0.012D, 0.0D, 0.0D));
            add(level, DEATH_PALE, center.add(0.24D, y, 0.0D), new Vec3(-0.012D, 0.0D, 0.0D));
            if ((stitch & 1) == 0) {
                add(level, KNOWLEDGE, center.add(0.0D, y + 0.07D, 0.0D), Vec3.ZERO);
            }
        }
        for (int index = 0; index < 3; index++) {
            add(level, ParticleTypes.HEART, center.add(randomVector(random, 0.22D)),
                    new Vec3(0.0D, 0.025D, 0.0D));
        }
    }

    private static void deflagration(ClientLevel level, Vec3 center, RandomSource random) {
        for (int ray = 0; ray < 8; ray++) {
            double angle = ray * Math.PI / 4.0D;
            Vec3 outward = new Vec3(Math.cos(angle), 0.10D, Math.sin(angle));
            for (int step = 1; step <= 3; step++) {
                add(level, (step & 1) == 0 ? ENERGY_BLUE : ENERGY,
                        center.add(outward.scale(step * 0.38D)), outward.scale(0.035D));
            }
        }
        add(level, ParticleTypes.EXPLOSION, center.add(0.0D, 0.22D, 0.0D), Vec3.ZERO);
        for (int index = 0; index < 6; index++) {
            add(level, ParticleTypes.ELECTRIC_SPARK, center, randomVector(random, 0.16D));
        }
    }

    private static void shockwave(ClientLevel level, Vec3 center, List<Vec3> targets) {
        add(level, ParticleTypes.SONIC_BOOM, center.add(0.0D, 0.48D, 0.0D), Vec3.ZERO);
        for (int wave = 1; wave <= 4; wave++) {
            ring(level, center.add(0.0D, wave * 0.055D, 0.0D), wave, 8 + wave * 2,
                    wave % 2 == 0 ? ENERGY_BLUE : ENERGY, 0.022D);
        }
        for (int index = 0; index < Math.min(8, targets.size()); index++) {
            add(level, ParticleTypes.ELECTRIC_SPARK, targets.get(index), new Vec3(0.0D, 0.05D, 0.0D));
        }
    }

    private static void shadowTeleport(ClientLevel level, Vec3 source, Vec3 center, RandomSource random) {
        for (int step = 0; step <= 12; step++) {
            Vec3 point = source.lerp(center, step / 12.0D);
            add(level, step % 3 == 0 ? KNOWLEDGE : KNOWLEDGE_DARK, point,
                    new Vec3(0.0D, 0.006D, 0.0D));
        }
        ring(level, source, 0.48D, 7, ParticleTypes.REVERSE_PORTAL, -0.015D);
        ring(level, center, 0.62D, 9, KNOWLEDGE, 0.012D);
        for (int index = 0; index < 6; index++) {
            add(level, ParticleTypes.PORTAL, center.add(randomVector(random, 0.38D)),
                    new Vec3(0.0D, 0.045D, 0.0D));
        }
    }

    private static void phantomLeap(ClientLevel level, Vec3 source, Vec3 center, List<Vec3> targets) {
        Vec3 forward = direction(source, center);
        Vec3 right = horizontalRight(forward);
        for (int step = 1; step <= 9; step++) {
            Vec3 base = source.lerp(center, step / 10.0D);
            double side = step % 2 == 0 ? 0.24D : -0.24D;
            add(level, ENERGY, base.add(right.scale(side)), new Vec3(0.0D, 0.018D, 0.0D));
            if (step % 3 == 0) add(level, ParticleTypes.WITCH, base, Vec3.ZERO);
        }
        add(level, ParticleTypes.REVERSE_PORTAL, source, Vec3.ZERO);
        add(level, ParticleTypes.REVERSE_PORTAL, center, Vec3.ZERO);
        for (int index = 0; index < Math.min(8, targets.size()); index++) {
            add(level, ParticleTypes.CRIT, targets.get(index), Vec3.ZERO);
        }
    }

    private static void absorbEntropy(ClientLevel level, Vec3 center, RandomSource random) {
        for (int point = 0; point < 18; point++) {
            double angle = point * 0.82D;
            double radius = 1.35D - point * 0.055D;
            Vec3 radial = new Vec3(Math.cos(angle) * radius,
                    -0.55D + point * 0.065D, Math.sin(angle) * radius);
            add(level, ParticleTypes.ENTITY_EFFECT, center.add(radial), Vec3.ZERO);
        }
        for (int index = 0; index < 3; index++) {
            add(level, ParticleTypes.SOUL, center.add(randomVector(random, 0.24D)),
                    new Vec3(0.0D, 0.035D, 0.0D));
        }
    }

    private static void lacerate(ClientLevel level, Vec3 source, Vec3 center, RandomSource random) {
        Vec3 right = horizontalRight(direction(source, center));
        for (int step = -6; step <= 6; step++) {
            double tooth = (step & 1) == 0 ? 0.15D : -0.15D;
            Vec3 position = center.add(right.scale(step * 0.13D)).add(0.0D, step * 0.075D, tooth);
            add(level, step % 3 == 0 ? BLOOD_BRIGHT : BLOOD, position,
                    new Vec3(0.0D, -0.018D, 0.0D));
        }
        for (int index = 0; index < 4; index++) {
            add(level, ParticleTypes.DAMAGE_INDICATOR, center.add(randomVector(random, 0.28D)),
                    new Vec3(0.0D, -0.04D, 0.0D));
        }
    }

    private static void uncontrollableHate(ClientLevel level, Vec3 center) {
        ring(level, center.add(0.0D, 0.15D, 0.0D), 0.78D, 12, BLOOD, 0.018D);
        ring(level, center.add(0.0D, 0.72D, 0.0D), 0.52D, 8, BLOOD_BRIGHT, -0.015D);
        for (int spike = 0; spike < 8; spike++) {
            double angle = spike * Math.PI / 4.0D;
            Vec3 outward = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
            add(level, BLOOD_BRIGHT, center.add(outward.scale(1.02D)).add(0.0D, 0.42D, 0.0D),
                    outward.scale(0.045D));
        }
        add(level, ParticleTypes.ANGRY_VILLAGER, center.add(0.0D, 1.05D, 0.0D), Vec3.ZERO);
    }

    private static void mudTentacles(ClientLevel level, Vec3 center, RandomSource random) {
        Vec3 ground = center.add(0.0D, -0.78D, 0.0D);
        for (int index = 0; index < 4; index++) {
            add(level, index == 0 ? ParticleTypes.SOUL : ParticleTypes.ASH,
                    ground.add(randomVector(random, 0.38D)), new Vec3(0.0D, 0.025D, 0.0D));
        }
    }

    private static void mortalSpeed(ClientLevel level, Vec3 center) {
        ring(level, center.add(0.0D, 0.08D, 0.0D), 0.82D, 12, DEATH, 0.032D);
        ring(level, center.add(0.0D, 0.62D, 0.0D), 0.54D, 8, DEATH_PALE, -0.026D);
        for (int tick = 0; tick < 12; tick++) {
            double angle = tick * Math.PI / 6.0D;
            double length = tick % 3 == 0 ? 0.72D : 0.47D;
            Vec3 outward = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
            add(level, tick % 3 == 0 ? ParticleTypes.SOUL : DEATH_PALE,
                    center.add(outward.scale(length)).add(0.0D, 0.64D, 0.0D),
                    outward.scale(0.026D));
        }
    }

    private static void guidedByWhispers(ClientLevel level, Vec3 center, RandomSource random) {
        for (int index = 0; index < 6; index++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double radius = Math.sqrt(random.nextDouble()) * 7.0D;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            BlockPos column = BlockPos.containing(x, center.y - 1.0D, z);
            for (int offset = 2; offset >= -5; offset--) {
                BlockPos surface = column.offset(0, offset, 0);
                VoxelShape collision = level.getBlockState(surface).getCollisionShape(level, surface);
                if (collision.isEmpty()) continue;
                double groundY = surface.getY() + collision.max(Direction.Axis.Y);
                if (groundY <= center.y + 0.25D) {
                    add(level, ModParticles.MIND_SOUL,
                            new Vec3(x, groundY + 0.06D, z), Vec3.ZERO);
                    break;
                }
            }
        }
    }

    private static void whisperZone(ClientLevel level, Vec3 center, List<Vec3> targets, RandomSource random) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (((x + z) & 1) != 0) continue;
                Vec3 point = center.add(x, 0.06D, z);
                for (int side : new int[]{-1, 1}) {
                    addColoredSpell(level, RitualDefinition.WHISPER_ZONE,
                            point.add(0.14D * side, 0.0D, 0.14D));
                    addColoredSpell(level, RitualDefinition.WHISPER_ZONE,
                            point.add(0.14D * side, 0.0D, -0.14D));
                }
            }
        }
        for (int index = 0; index < 6; index++) {
            Vec3 point = center.add(randomVector(random, 2.2D)).add(0.0D,
                    0.25D + random.nextDouble() * 1.1D, 0.0D);
            addColoredSpell(level, RitualDefinition.WHISPER_ZONE, point);
        }
    }

    private static void vomitPlague(ClientLevel level, Vec3 center) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                add(level, PLAGUE_CORE, center.add(x, 0.28D, z), Vec3.ZERO);
            }
        }
        for (int edge = 0; edge < 4; edge++) {
            for (int step = 0; step <= 3; step++) {
                double offset = -1.5D + step;
                double x = edge < 2 ? offset : edge == 2 ? -1.5D : 1.5D;
                double z = edge >= 2 ? offset : edge == 0 ? -1.5D : 1.5D;
                add(level, PLAGUE_EDGE, center.add(x, 0.12D, z), Vec3.ZERO);
            }
        }
    }

    private static void otherSideStrength(ClientLevel level, Vec3 center) {
        for (int eye : new int[]{-1, 1}) {
            Vec3 eyeCenter = center.add(eye * 0.52D, 0.38D, 0.0D);
            for (int point = 0; point < 8; point++) {
                double angle = point * Math.PI / 4.0D;
                add(level, KNOWLEDGE, eyeCenter.add(Math.cos(angle) * 0.34D,
                        Math.sin(angle) * 0.18D, 0.0D), Vec3.ZERO);
            }
            add(level, KNOWLEDGE_DARK, eyeCenter, Vec3.ZERO);
        }
        add(level, ParticleTypes.ENCHANT, center.add(0.0D, 0.85D, 0.0D), Vec3.ZERO);
        for (int point = 0; point < 10; point++) {
            double angle = point * Math.PI * 2.0D / 10.0D;
            add(level, ModParticles.MIND_SOUL,
                    center.add(Math.cos(angle) * 0.45D, -0.55D + point * 0.12D,
                            Math.sin(angle) * 0.45D),
                    new Vec3(0.0D, 0.025D, 0.0D));
        }
    }

    private static void desolating(ClientLevel level, Vec3 center) {
        for (int point = 0; point < 16; point++) {
            if (point % 4 == 3) continue;
            double angle = point * Math.PI / 8.0D;
            Vec3 outward = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
            add(level, point % 3 == 0 ? KNOWLEDGE : KNOWLEDGE_DARK,
                    center.add(outward.scale(0.78D)).add(0.0D, 0.25D, 0.0D),
                    outward.scale(-0.018D));
        }
        add(level, ParticleTypes.LARGE_SMOKE, center.add(0.0D, 0.30D, 0.0D), Vec3.ZERO);
    }

    private static void atrociousWeapon(ClientLevel level, Vec3 center) {
        for (int tooth = -6; tooth <= 6; tooth++) {
            double side = (tooth & 1) == 0 ? 0.38D : -0.38D;
            add(level, (tooth & 1) == 0 ? BLOOD_BRIGHT : BLOOD,
                    center.add(side, tooth * 0.11D, 0.0D),
                    new Vec3(-Math.signum(side) * 0.018D, 0.0D, 0.0D));
        }
        ring(level, center, 0.58D, 7, BLOOD, 0.016D);
    }

    private static void curseTechnology(ClientLevel level, Vec3 center, RandomSource random) {
        for (int node = 0; node < 6; node++) {
            double angle = node * Math.PI / 3.0D;
            Vec3 position = center.add(Math.cos(angle) * 0.74D,
                    node % 2 == 0 ? 0.36D : -0.22D, Math.sin(angle) * 0.74D);
            add(level, node % 2 == 0 ? ENERGY_BLUE : ENERGY, position, Vec3.ZERO);
            add(level, ParticleTypes.ELECTRIC_SPARK, position, randomVector(random, 0.045D));
        }
        add(level, ParticleTypes.SONIC_BOOM, center.add(0.0D, 0.18D, 0.0D), Vec3.ZERO);
        add(level, ModParticles.ENERGY_RAY, center.add(0.0D, 0.18D, 0.0D), Vec3.ZERO);
    }

    private static void terrify(ClientLevel level, Vec3 source, Vec3 center, RandomSource random) {
        Vec3 right = horizontalRight(direction(source, center));
        for (int side : new int[]{-1, 1}) {
            for (int point = 0; point < 4; point++) {
                add(level, FEAR_PALE, center.add(right.scale(side * (0.18D + point * 0.11D)))
                        .add(0.0D, 0.58D - point * 0.07D, 0.0D), Vec3.ZERO);
            }
            add(level, ParticleTypes.SCULK_SOUL,
                    center.add(right.scale(side * 0.34D)).add(0.0D, 0.48D, 0.0D), Vec3.ZERO);
        }
        for (int point = -3; point <= 3; point++) {
            add(level, point == 0 ? FEAR_PALE : FEAR,
                    center.add(right.scale(point * 0.13D))
                            .add(0.0D, 0.05D - Math.abs(point) * 0.045D, 0.0D),
                    randomVector(random, 0.015D));
        }
    }

    private static void cineraria(ClientLevel level, Vec3 center, RandomSource random) {
        ring(level, center, 7.0D, 28, FEAR, -0.006D);
        for (int index = 0; index < 28; index++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double radius = Math.sqrt(random.nextDouble()) * 6.6D;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            BlockPos surface = BlockPos.containing(x, center.y + 3.0D, z);
            for (int depth = 0; depth < 10; depth++, surface = surface.below()) {
                VoxelShape collision = level.getBlockState(surface).getCollisionShape(level, surface);
                if (collision.isEmpty()) continue;
                double y = surface.getY() + collision.max(Direction.Axis.Y) + 0.82D;
                level.addParticle(ModParticles.MEMBRANE_MIST, x, y, z,
                        0.003D + random.nextDouble() * 0.0015D, 1.0D,
                        0.001D + random.nextDouble() * 0.0015D);
                break;
            }
        }
    }

    private static void bloodArmor(ClientLevel level, Vec3 center) {
        for (int height = 0; height < 3; height++) {
            ring(level, center.add(0.0D, height * 0.36D, 0.0D),
                    0.44D, 10, height == 1 ? BLOOD_BRIGHT : BLOOD, 0.0D);
        }
    }

    private static void noiseScreen(ClientLevel level, Vec3 center) {
        for (int ring = 1; ring <= 3; ring++) {
            ring(level, center.add(0.0D, ring * 0.28D, 0.0D), 0.38D + ring * 0.18D,
                    8 + ring * 2, ring % 2 == 0 ? ENERGY_BLUE : ENERGY, 0.015D);
        }
        add(level, ParticleTypes.ELECTRIC_SPARK, center.add(0.0D, 1.0D, 0.0D), Vec3.ZERO);
    }

    private static void entropicMiasma(ClientLevel level, Vec3 center, List<Vec3> targets,
                                        RandomSource random) {
        ring(level, center.add(0.0D, 0.08D, 0.0D), 1.75D, 18, DEATH, -0.02D);
        for (int index = 0; index < 14; index++) {
            add(level, index % 3 == 0 ? ParticleTypes.SOUL : ParticleTypes.ASH,
                    center.add(randomVector(random, 1.55D)),
                    new Vec3(0.0D, 0.02D, 0.0D));
        }
        for (Vec3 target : targets) {
            add(level, DEATH_PALE, target, new Vec3(0.0D, 0.03D, 0.0D));
        }
    }

    private static ParticleOptions primary(RitualDefinition ritual) {
        return switch (ritual) {
            case WHISPER_ZONE, DECAY -> ParticleTypes.ENTITY_EFFECT;
            case ABSORB_ENTROPY -> ParticleTypes.ENTITY_EFFECT;
            case UNMAKE_SYNAPSE -> ModParticles.MIND_SOUL;
            default -> primary(ritual.element());
        };
    }

    private static ParticleOptions secondary(RitualDefinition ritual) {
        return switch (ritual) {
            case WHISPER_ZONE, DECAY -> ParticleTypes.ENTITY_EFFECT;
            case ABSORB_ENTROPY -> ParticleTypes.ENTITY_EFFECT;
            case UNMAKE_SYNAPSE -> ModParticles.MIND_SOUL;
            default -> secondary(ritual.element());
        };
    }

    private static ParticleOptions primary(ElementType element) {
        return switch (element) {
            case BLOOD -> BLOOD;
            case DEATH -> DEATH;
            case ENERGY -> ENERGY;
            case KNOWLEDGE -> KNOWLEDGE;
            case FEAR -> FEAR;
        };
    }

    private static ParticleOptions secondary(ElementType element) {
        return switch (element) {
            case BLOOD -> BLOOD_BRIGHT;
            case DEATH -> DEATH_PALE;
            case ENERGY -> ENERGY_BLUE;
            case KNOWLEDGE -> KNOWLEDGE_DARK;
            case FEAR -> FEAR_PALE;
        };
    }

    private static void ring(ClientLevel level, Vec3 center, double radius, int points,
                             ParticleOptions particle, double radialSpeed) {
        for (int point = 0; point < points; point++) {
            double angle = point * Math.PI * 2.0D / points;
            Vec3 outward = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
            add(level, particle, center.add(outward.scale(radius)), outward.scale(radialSpeed));
        }
    }

    private static Vec3 direction(Vec3 source, Vec3 center) {
        Vec3 result = center.subtract(source);
        return result.lengthSqr() < 1.0E-5D ? new Vec3(0.0D, 0.0D, 1.0D) : result.normalize();
    }

    private static Vec3 horizontalRight(Vec3 direction) {
        Vec3 right = direction.cross(new Vec3(0.0D, 1.0D, 0.0D));
        return right.lengthSqr() < 1.0E-5D ? new Vec3(1.0D, 0.0D, 0.0D) : right.normalize();
    }

    private static Vec3 randomVector(RandomSource random, double scale) {
        return new Vec3(random.nextDouble() - 0.5D, random.nextDouble() - 0.5D,
                random.nextDouble() - 0.5D).scale(scale * 2.0D);
    }

    private static ParticleOptions genericParticle(ParticleOptions original) {
        if (renderingVisual == null) return original;
        boolean generic = original instanceof DustParticleOptions || original == ParticleTypes.ENTITY_EFFECT
                || original == ParticleTypes.SMOKE || original == ParticleTypes.LARGE_SMOKE
                || original == ParticleTypes.ASH || original == ParticleTypes.SOUL
                || original == ParticleTypes.ELECTRIC_SPARK || original == ParticleTypes.ENCHANT
                || original == ParticleTypes.PORTAL || original == ParticleTypes.REVERSE_PORTAL
                || original == ParticleTypes.END_ROD || original == ParticleTypes.SONIC_BOOM;
        if (!generic) return original;
        if (renderingVisual.ritual.element() == ElementType.ENERGY) return ModParticles.ENERGY_RAY;
        if (renderingVisual.ritual.element() == ElementType.DEATH
                && (renderingVisual.genericParticles++ & 1) == 0) return ModParticles.DEATH_SMOKE;
        return original;
    }

    private static void add(ClientLevel level, ParticleOptions particle, Vec3 position, Vec3 velocity) {
        particle = genericParticle(particle);
        if (particle == ParticleTypes.ENTITY_EFFECT) {
            // ENTITY_EFFECT interpreta estes três valores como RGB, não como velocidade.
            level.addParticle(particle, position.x, position.y, position.z, 0.055D, 0.055D, 0.055D);
            return;
        }
        level.addParticle(particle, position.x, position.y, position.z, velocity.x, velocity.y, velocity.z);
    }

    private static void addRitual(ClientLevel level, RitualDefinition ritual,
                                  ParticleOptions particle, Vec3 position, Vec3 velocity) {
        if (ritual == RitualDefinition.WHISPER_ZONE || ritual == RitualDefinition.DECAY) {
            addColoredSpell(level, ritual, position);
        } else {
            add(level, particle, position, velocity);
        }
    }

    private static void addColoredSpell(ClientLevel level, RitualDefinition ritual, Vec3 position) {
        ParticleOptions selected = genericParticle(ParticleTypes.ENTITY_EFFECT);
        if (selected != ParticleTypes.ENTITY_EFFECT) {
            level.addParticle(selected, position.x, position.y, position.z, 0.0D, 0.02D, 0.0D);
            return;
        }
        if (ritual == RitualDefinition.WHISPER_ZONE) {
            level.addParticle(ParticleTypes.ENTITY_EFFECT,
                    position.x, position.y, position.z, 1.0D, 0.68D, 0.06D);
        } else {
            level.addParticle(ParticleTypes.ENTITY_EFFECT,
                    position.x, position.y, position.z, 0.035D, 0.035D, 0.04D);
        }
    }

    private static DustParticleOptions dust(float red, float green, float blue, float scale) {
        return new DustParticleOptions(new Vector3f(red, green, blue), scale);
    }

    private enum VisualKind { PROJECTILE, AREA, WEAPON, SELF, MOBILITY, TARGET }

    private static final class ActiveVisual {
        private final RitualDefinition ritual;
        private final Vec3 source;
        private final Vec3 center;
        private final List<Vec3> targets;
        private final long seed;
        private int age;
        private int genericParticles;

        private ActiveVisual(RitualDefinition ritual, Vec3 source, Vec3 center,
                             List<Vec3> targets, long seed) {
            this.ritual = ritual;
            this.source = source;
            this.center = center;
            this.targets = targets;
            this.seed = seed;
        }
    }

    private record GlowState(boolean previouslyGlowing, long untilTick) {}
}
