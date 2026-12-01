package dev.espiral.arsenal.system;

import dev.espiral.arsenal.entity.ElementalCreature;
import dev.espiral.arsenal.entity.VillagerCorruptionProgress;
import dev.espiral.arsenal.registry.ModEntities;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import java.util.ArrayList;
import java.util.EnumMap;

/** Death-triggered conversion; only loaded entities in the membrane's 32-block measurement area count. */
public final class VillagerCorruptionEvents {
    private static final String PENDING = "EspiralVillagerCorruption:";
    public static final float CHANCE = 0.38F;
    private VillagerCorruptionEvents() {}

    public static void register() {
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, damage) -> {
            if (entity instanceof Villager villager && entity.level() instanceof ServerLevel level) {
                // Also clears a prior attempt if another mod vetoed that death.
                villager.getTags().stream().filter(tag -> tag.startsWith(PENDING)).toList().forEach(villager::removeTag);
                if (MembraneManager.stageAt(level, villager.position()) > 0
                        && level.random.nextFloat() < CHANCE)
                    villager.addTag(PENDING + dominantElement(level, villager).id());
            }
            return true;
        });
    }

    public static boolean hasPending(Villager villager) {
        return villager.getTags().stream().anyMatch(tag -> tag.startsWith(PENDING));
    }

    public static void finishDeath(Villager villager) {
        if (!(villager.level() instanceof ServerLevel level)) return;
        String planned = villager.getTags().stream().filter(tag -> tag.startsWith(PENDING)).findFirst().orElse(null);
        if (planned == null) return;
        villager.removeTag(planned);
        ElementType element = ElementType.findById(planned.substring(PENDING.length()));
        if (element == null || element == ElementType.FEAR) return;
        EntityType<? extends Mob> type = switch (element) {
            case BLOOD -> ModEntities.BLOOD_VILLAGER;
            case DEATH -> ModEntities.SLUDGE_VILLAGER;
            case ENERGY -> ModEntities.ANARCHIC_VILLAGER;
            case KNOWLEDGE -> ModEntities.EXISTIDO_VILLAGER;
            case FEAR -> throw new IllegalStateException();
        };
        Mob transformed = type.create(level);
        if (transformed == null) return;
        transformed.moveTo(villager.getX(), villager.getY(), villager.getZ(), villager.getYRot(), 0);
        if (villager.hasCustomName()) {
            transformed.setCustomName(villager.getCustomName());
            transformed.setCustomNameVisible(villager.isCustomNameVisible());
        }
        if (level.addFreshEntity(transformed)) villager.discard();
    }

    public static ElementType dominantElement(ServerLevel level, LivingEntity center) {
        var counts = new EnumMap<ElementType, Integer>(ElementType.class);
        for (ElementType type : ElementType.values()) if (type != ElementType.FEAR) counts.put(type, 0);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class,
                center.getBoundingBox().inflate(32), living -> living.isAlive() && living.distanceToSqr(center) <= 1024)) {
            ElementType type = living instanceof ElementalCreature elemental ? elemental.element()
                    : living.getType() == EntityType.ZOGLIN ? ElementType.BLOOD : null;
            if (type != null && type != ElementType.FEAR) counts.merge(type, 1, Integer::sum);
        }
        int largest = counts.values().stream().max(Integer::compareTo).orElse(0);
        var tied = new ArrayList<ElementType>();
        counts.forEach((type, count) -> { if (count == largest) tied.add(type); });
        return tied.get(level.random.nextInt(tied.size()));
    }
}
