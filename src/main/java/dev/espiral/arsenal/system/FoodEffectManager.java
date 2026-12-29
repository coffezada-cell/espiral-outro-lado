package dev.espiral.arsenal.system;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModItems;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class FoodEffectManager {
    private static final int TICKS_PER_SECOND = 20;

    private FoodEffectManager() {
    }

    public static int nexRecoveryBonus(int nex) {
        return Math.max(0, Math.min(5, nex / 15));
    }

    public static int nexRecoveryBonus(ServerPlayer player) {
        return nexRecoveryBonus(NexSystem.nex(player));
    }

    public static boolean consumeSpecialFood(ServerPlayer player, ItemStack stack) {
        if (player.getAbilities().instabuild) return false;

        if (stack.is(ModItems.DESERTICA)) {
            EffortManager.restore(player, 4);
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 3 * TICKS_PER_SECOND));
        } else if (stack.is(ModItems.RUBRA)) {
            consumeRubra(player);
        } else if (stack.is(ModItems.GANJA)) {
            SamuelQuests.recordFoodConsumed(player, stack);
            EffortManager.restore(player, 8);
            AttachmentTarget data = (AttachmentTarget) player;
            int uses = Math.max(0, data.getAttachedOrCreate(ModAttachments.GANJA_USES_BEFORE_SLEEP));
            int seconds = (int) Math.min(10L + uses, Integer.MAX_VALUE / TICKS_PER_SECOND);
            data.setAttached(ModAttachments.GANJA_USES_BEFORE_SLEEP,
                    (int) Math.min((long) uses + 1L, Integer.MAX_VALUE));
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, seconds * TICKS_PER_SECOND));
            player.addEffect(new MobEffectInstance(MobEffects.HUNGER, seconds * TICKS_PER_SECOND, 1));
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, seconds * TICKS_PER_SECOND, 1));
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, seconds * TICKS_PER_SECOND, 1));
        } else if (stack.is(ModItems.MAISER)) {
            EffortManager.restore(player, 4);
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 4 * TICKS_PER_SECOND));
            player.hurt(ModDeathMessages.selfInflicted(player, ModDeathMessages.Cause.MAISER), 1.0F);
        } else if (stack.is(ModItems.COROTINHO_SDOL)) {
            EffortManager.restore(player, player.getRandom().nextInt(2, 7));
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 7 * TICKS_PER_SECOND));
            player.hurt(ModDeathMessages.selfInflicted(player, ModDeathMessages.Cause.COROTINHO_SDOL), 2.0F);
        } else if (stack.is(ModItems.MANTEIGA_NA_MANTEIGA)) {
            EffortManager.restore(player, 5);
            AttachmentTarget data = (AttachmentTarget) player;
            List<Long> aftereffects = new ArrayList<>(data.getAttachedOrCreate(
                    ModAttachments.MANTEIGA_AFTEREFFECTS));
            aftereffects.add(player.server.overworld().getGameTime() + 5L * 60L * TICKS_PER_SECOND);
            data.setAttached(ModAttachments.MANTEIGA_AFTEREFFECTS, List.copyOf(aftereffects));
        } else if (stack.is(ModItems.PEANUT)) {
            EffortManager.restore(player, 1);
        } else if (stack.is(ModItems.COFFEE)) {
            EffortManager.restore(player, 1);
            for (var effect : List.of(MobEffects.MOVEMENT_SPEED, MobEffects.NIGHT_VISION, MobEffects.DIG_SPEED))
                player.addEffect(new MobEffectInstance(effect, 200));
        } else if (stack.is(ModItems.FURY_LARVA)) {
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 1000, 1));
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 1000));
            RitualManager.applyLarvaHatred(player);
        } else if (stack.is(ModItems.BRIZADEIRO) || stack.is(ModItems.THC_LOLLIPOP)) {
            EffortManager.restore(player, 4);
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100));
        } else if (stack.is(ModItems.PIZZA_FOUR_CHEESE) || stack.is(ModItems.PIZZA_CALABRESA)
                || stack.is(ModItems.PIZZA_CHICKEN) || stack.is(ModItems.PIZZA_MOZZARELLA)
                || stack.is(ModItems.PIZZA_ARUGULA)) {
            EffortManager.restore(player, 4);
        } else if (stack.is(ModItems.PACOCA)) {
            SamuelQuests.recordFoodConsumed(player, stack);
            AttachmentTarget data = (AttachmentTarget) player;
            long now = player.server.overworld().getGameTime();
            long end = data.getAttachedOrCreate(ModAttachments.PACOCA_WINDOW_END);
            int uses = Math.max(0, Math.min(5, data.getAttachedOrCreate(ModAttachments.PACOCA_WINDOW_USES)));
            if (end < 0L || now >= end) {
                uses = 0;
                data.setAttached(ModAttachments.PACOCA_WINDOW_END, now + 5L * 60L * TICKS_PER_SECOND);
            }
            EffortManager.restore(player, uses == 0 ? 8 : Math.max(0, 5 - uses));
            data.setAttached(ModAttachments.PACOCA_WINDOW_USES, Math.min(5, uses + 1));
        } else if (stack.is(ModItems.COXINHA) || stack.is(ModItems.PASTEL)
                || stack.is(ModItems.HOT_DOG) || stack.is(ModItems.BRIGADEIRO)
                || stack.is(ModItems.ENROLADINHO) || stack.is(ModItems.ENROLADINHO_DE_SALCICHA)
                || stack.is(ModItems.PAO_DE_QUEIJO)) {
            EffortManager.restore(player, 6);
        } else {
            return false;
        }
        return true;
    }

    public static void smokeBomboro(ServerPlayer player) {
        if (player.getAbilities().instabuild) return;
        AttachmentTarget data = (AttachmentTarget) player;
        int recovery = data.getAttachedOrCreate(ModAttachments.BOMBORO_EFFORT);
        EffortManager.set(player, EffortManager.getCurrent(player) + recovery,
                EffortManager.getMax(player));
        data.setAttached(ModAttachments.BOMBORO_EFFORT, recovery - 1);
        player.hurt(ModDeathMessages.selfInflicted(player, ModDeathMessages.Cause.BOMBORO), 1.0F);
    }

    private static void consumeRubra(ServerPlayer player) {
        EffortManager.restore(player, 4);
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 3 * TICKS_PER_SECOND));
        player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 3 * TICKS_PER_SECOND));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * TICKS_PER_SECOND));
        player.removeEffect(ModEffects.DEPENDENT);

        long now = player.level().getGameTime();
        AttachmentTarget data = (AttachmentTarget) player;
        data.setAttached(ModAttachments.DEPENDENCE_NEXT_DRAIN_TICK, -1L);
        data.setAttached(ModAttachments.HATE_UNTIL_TICK, now + 20L * TICKS_PER_SECOND);
        data.setAttached(ModAttachments.HATE_LAST_ATTACK_TICK, now);
        data.setAttached(ModAttachments.HATE_NEXT_DRAIN_TICK, now + 40L);

        int dependence = Math.max(20 * TICKS_PER_SECOND,
                data.getAttachedOrCreate(ModAttachments.RUBRA_NEXT_DEPENDENCE_TICKS));
        int existingPending = data.getAttachedOrCreate(ModAttachments.RUBRA_PENDING_DEPENDENCE_TICKS);
        data.setAttached(ModAttachments.RUBRA_PENDING_DEPENDENCE_TICKS,
                Math.max(dependence, existingPending));
        data.setAttached(ModAttachments.RUBRA_NEXT_DEPENDENCE_TICKS, dependence + 30 * TICKS_PER_SECOND);
        data.setAttached(ModAttachments.RUBRA_DEPENDENCE_AT, now + 20L * TICKS_PER_SECOND);
    }

    public static void tick(MinecraftServer server, ServerPlayer player) {
        AdrenalineManager.tick(player);
        MedicationManager.tick(player);
        AttachmentTarget data = (AttachmentTarget) player;
        long worldTick = player.level().getGameTime();
        long nextDrain = data.getAttachedOrCreate(ModAttachments.DEPENDENCE_NEXT_DRAIN_TICK);
        if (player.hasEffect(ModEffects.DEPENDENT)) {
            if (nextDrain < 0L) {
                data.setAttached(ModAttachments.DEPENDENCE_NEXT_DRAIN_TICK, worldTick + 60L);
            } else if (worldTick >= nextDrain) {
                EffortManager.set(player, EffortManager.getCurrent(player) - 1, EffortManager.getMax(player));
                data.setAttached(ModAttachments.DEPENDENCE_NEXT_DRAIN_TICK, worldTick + 60L);
            }
        } else if (nextDrain >= 0L) {
            data.setAttached(ModAttachments.DEPENDENCE_NEXT_DRAIN_TICK, -1L);
        }

        long dependenceAt = data.getAttachedOrCreate(ModAttachments.RUBRA_DEPENDENCE_AT);
        if (dependenceAt >= 0L && worldTick >= dependenceAt) {
            int duration = data.getAttachedOrCreate(ModAttachments.RUBRA_PENDING_DEPENDENCE_TICKS);
            if (duration > 0) {
                player.addEffect(new MobEffectInstance(ModEffects.DEPENDENT, duration));
                data.setAttached(ModAttachments.DEPENDENCE_NEXT_DRAIN_TICK, worldTick + 60L);
            }
            data.setAttached(ModAttachments.RUBRA_PENDING_DEPENDENCE_TICKS, 0);
            data.setAttached(ModAttachments.RUBRA_DEPENDENCE_AT, -1L);
        }

        List<Long> scheduled = data.getAttachedOrCreate(ModAttachments.MANTEIGA_AFTEREFFECTS);
        if (scheduled.isEmpty()) return;
        long overworldTick = server.overworld().getGameTime();
        List<Long> pending = new ArrayList<>(scheduled.size());
        boolean triggered = false;
        for (long deadline : scheduled) {
            if (overworldTick >= deadline) {
                EffortManager.set(player, EffortManager.getCurrent(player) - 10, EffortManager.getMax(player));
                triggered = true;
            } else {
                pending.add(deadline);
            }
        }
        if (triggered) player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 4 * TICKS_PER_SECOND, 1));
        data.setAttached(ModAttachments.MANTEIGA_AFTEREFFECTS, List.copyOf(pending));
    }

    public static void resetDependence(ServerPlayer player) {
        AttachmentTarget data = (AttachmentTarget) player;
        data.setAttached(ModAttachments.RUBRA_NEXT_DEPENDENCE_TICKS, 20 * TICKS_PER_SECOND);
        if (data.getAttachedOrCreate(ModAttachments.RUBRA_PENDING_DEPENDENCE_TICKS) > 0) {
            data.setAttached(ModAttachments.RUBRA_PENDING_DEPENDENCE_TICKS, 20 * TICKS_PER_SECOND);
        }
        if (player.hasEffect(ModEffects.DEPENDENT)) {
            player.addEffect(new MobEffectInstance(ModEffects.DEPENDENT, 20 * TICKS_PER_SECOND));
            data.setAttached(ModAttachments.DEPENDENCE_NEXT_DRAIN_TICK,
                    player.level().getGameTime() + 60L);
        }
    }
}
