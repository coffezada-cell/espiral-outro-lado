package dev.espiral.arsenal.item;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.EffortManager;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.phys.Vec3;
import dev.espiral.arsenal.combat.CombatHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public enum WeaponAbility {
    GLAIVE(2, 1, 0), WAR_AXE(1, 4, 0), BLOOD_AXE(1, 4, 0), DEMON_AXE(2, 8, 0),
    CLUB(2, 4, 100), AXE(3, 1, 120), KATANA(4, 1, 240),
    DAGGER(3, 1, 120), HAMMER(5, 1, 60),
    PISTOL_1911(4, 4, 60), PISTOL(2, 1, 0), REVOLVER(3, 1, 80), RIFLE(1, 4, 0), SNIPER(5, 1, 0);

    private static final Map<Item, WeaponAbility> ITEMS = Map.ofEntries(
            Map.entry(ModItems.GLAIVE, GLAIVE), Map.entry(ModItems.COMMON_AXE, WAR_AXE), Map.entry(ModItems.MACHADO_DE_SANGUE, BLOOD_AXE),
            Map.entry(ModItems.MACHADO_DEMONIO, DEMON_AXE), Map.entry(ModItems.MACE, CLUB),
            Map.entry(ModItems.MACHADO, AXE), Map.entry(ModItems.KATANA_XENO, KATANA),
            Map.entry(ModItems.DAGGER, DAGGER), Map.entry(ModItems.SLEDGEHAMMER, HAMMER),
            Map.entry(ModItems.PISTOL_1911, PISTOL_1911), Map.entry(ModItems.PISTOL, PISTOL), Map.entry(ModItems.REVOLVER, REVOLVER),
            Map.entry(ModItems.RIFLE, RIFLE), Map.entry(ModItems.SNIPER, SNIPER));
    private static final String STACKS = "EspiralAbilityStacks";
    private static final String UNTIL = "EspiralAbilityUntil";
    private final int cost, maxStacks, duration;

    WeaponAbility(int cost, int maxStacks, int duration) {
        this.cost = cost;
        this.maxStacks = maxStacks;
        this.duration = duration;
    }

    public static boolean activate(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        WeaponAbility ability = ITEMS.get(stack.getItem());
        if (ability == null) return false;
        long now = player.level().getGameTime();
        int previous = ability.stacks(stack, now);
        if (previous == ability.maxStacks || (stack.getItem() instanceof CommonFirearmItem gun
                && gun.isReloading(stack))) return true;
        Vec3 dash = Vec3.ZERO;
        if (ability == GLAIVE) {
            var target = CombatHelper.aim(player, 6.0D).entity();
            if (!(target instanceof LivingEntity living) || !living.isAlive()) {
                player.displayClientMessage(Component.translatable("message.espiral_arsenal.glaive_target"), true);
                return true;
            }
            Vec3 offset = target.position().subtract(player.position()).multiply(1, 0, 1);
            double distance = offset.length();
            if (distance > 0.001D) dash = offset.scale(Math.min(1.2D, Math.max(0, distance - 0.8D)) / distance);
        }
        if (!EffortManager.consumeWeaponSkill(player, ability.cost)) return true;
        if (ability == GLAIVE) {
            player.setDeltaMovement(dash.x, player.getDeltaMovement().y, dash.z);
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }
        stack.getOrCreateTag().putInt(STACKS, previous + 1);
        if (ability.duration > 0) stack.getTag().putLong(UNTIL, now + ability.duration);
        if (ability == KATANA) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ability.duration, 1));
        }
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.weapon_ability",
                stack.getHoverName(), previous + 1, ability.maxStacks), true);
        return true;
    }

    public int stacks(ItemStack stack, long now) {
        if (ITEMS.get(stack.getItem()) != this || stack.getTag() == null) return 0;
        if (duration > 0 && stack.getTag().getLong(UNTIL) <= now) return 0;
        return Math.max(0, Math.min(maxStacks, stack.getTag().getInt(STACKS)));
    }

    public static void clearCharge(ItemStack stack) {
        stack.removeTagKey(STACKS);
        stack.removeTagKey(UNTIL);
    }

    public static int damageBonus(ItemStack stack, long now) {
        WeaponAbility ability = ITEMS.get(stack.getItem());
        if (ability == null) return 0;
        int perStack = switch (ability) {
            case WAR_AXE, BLOOD_AXE, RIFLE -> 3;
            case DEMON_AXE -> 4;
            case CLUB -> 1;
            case DAGGER, GLAIVE -> 2;
            case HAMMER -> 10;
            default -> 0;
        };
        return perStack * ability.stacks(stack, now);
    }

    public static double attackSpeedBonus(ItemStack stack, long now) {
        return CLUB.stacks(stack, now) * 0.1D + AXE.stacks(stack, now) * 0.4D;
    }

    public static boolean meleeHit(ServerPlayer player, Entity target, DamageSource source, float damage) {
        ItemStack stack = player.getMainHandItem();
        if (!(target instanceof LivingEntity) || stack.getItem() instanceof AimableFirearmItem)
            return target.hurt(source, damage);
        if (stack.is(ModItems.SPEAR)) {
            AttachmentTarget data = (AttachmentTarget) target;
            List<String> attackers = data.getAttachedOrCreate(ModAttachments.SPEAR_ATTACKERS);
            String id = player.getStringUUID();
            if (attackers.contains(id)) return target.hurt(source, damage);
            if (!target.hurt(source, damage + 5)) return false;
            var updated = new ArrayList<>(attackers);
            updated.add(id);
            data.setAttached(ModAttachments.SPEAR_ATTACKERS, List.copyOf(updated));
            return true;
        }

        int bonus = damageBonus(stack, player.level().getGameTime());
        boolean hit = target.hurt(source, damage + bonus);
        if (hit && bonus > 0 && (stack.is(ModItems.COMMON_AXE) || stack.is(ModItems.MACHADO_DE_SANGUE)
                || stack.is(ModItems.MACHADO_DEMONIO) || stack.is(ModItems.GLAIVE))) clearCharge(stack);
        return hit;
    }
}
