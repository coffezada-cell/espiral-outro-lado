package dev.espiral.arsenal.system;

/*
 * Conecta eventos Fabric aos sistemas de combate e progressão.
 * Procure aqui as chamadas disparadas por mortes, interações e ticks antes de criar outro evento equivalente.
 */

import dev.espiral.arsenal.item.WeaponAbility;
import dev.espiral.arsenal.combat.CombatHelper;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.item.AlabardaAndreItem;
import dev.espiral.arsenal.item.CasacoXItem;
import dev.espiral.arsenal.item.GauntletController;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.network.ModNetworking;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.entity.player.Player;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.UUID;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class GameplayEvents {
    private static final UUID COLOSSO_HEALTH_ID = UUID.fromString("3d12a9d4-c131-4ee3-9a65-a80a7e87fc01");
    private static final UUID MANOPLAS_SPEED_ID = UUID.fromString("ab207374-1a37-4bd1-a29b-63ba965c1102");
    private static final UUID SYSTEM_SPEED_ID = UUID.fromString("f8ed4ec2-932f-4a3f-84dd-734a0aa1db5a");
    private static final UUID HEAVY_ARMOR_ID = UUID.fromString("e35246ca-d72c-45df-88e3-d100dc33fc90");
    private static final UUID ARMORED_MODIFICATION_ID = UUID.fromString("86f6b3b6-e3e0-4391-a3da-e48945317eb1");
    private static final UUID SKATE_ARMOR_ID = UUID.fromString("2d673196-c623-44db-9ce3-4b087c60c9b4");
    private static final UUID VITALITY_HEALTH_ID = UUID.fromString("3112a6cc-85bc-4fe8-8439-474f6a180413");
    private static final UUID WAR_TANK_HEALTH_ID = UUID.fromString("7ccf43a8-49c9-45e8-bb5f-0b59e895136e");
    private static final UUID WAR_TANK_ARMOR_ID = UUID.fromString("13e6e22d-0f69-4995-932b-4c5b7a28f99b");
    private static final UUID NOISE_SCREEN_HEALTH_ID = UUID.fromString("83f6f2f4-e216-4382-b4b2-4ed9af8c0fac");
    private static final UUID ARMOR_CURSE_DEFENSE_ID = UUID.fromString("342cc5ad-ef05-42a3-a811-649269a41ff1");
    private static final UUID ARMOR_VITAL_HEALTH_ID = UUID.fromString("b26b57f2-2dc9-4ef2-8e22-263c6a76c08b");
    private static final String HOSTILE_KILLS_TAG = "EspiralHostileKills";
    private static final Set<UUID> DESOLATED_PLAYERS = new HashSet<>();
    private static final Set<UUID> CINERARIA_PLAYERS = new HashSet<>();
    private static final Map<UUID, Integer> FAIXAS_WEAR_TICKS = new HashMap<>();
    private static final Map<UUID, Integer> MUTILADOR_WEAR_TICKS = new HashMap<>();
    private static final Map<UUID, Integer> CASACO_X_ACTIVE_TICKS = new HashMap<>();

    private GameplayEvents() {
    }

    public static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((target, source, amount) -> {
            if (dev.espiral.arsenal.entity.GrenadeProjectile.blockBlast(source)) return false;
            if (target instanceof ServerPlayer defender && defender.isShiftKeyDown()
                    && dev.espiral.arsenal.item.Protection.FAIXAS_DA_VIDENCIA.worn(defender)
                    && source.getEntity() instanceof LivingEntity && defender.getRandom().nextFloat()<.1F) return false;
            if (source.getEntity() instanceof ServerPlayer attacker
                    && source.getDirectEntity() == attacker
                    && attacker.getMainHandItem().is(ModItems.FEAR_BLADE)
                    && target.isBlocking()
                    && target.getUseItem().getUseAnimation() == UseAnim.BLOCK) {
                ItemStack shield = target.getUseItem();
                target.stopUsingItem();
                if (target instanceof Player defender)
                    defender.getCooldowns().addCooldown(shield.getItem(), 100);
                target.level().playSound(null, target.blockPosition(), SoundEvents.SHIELD_BREAK,
                        target.getSoundSource(), 1.0F, 1.0F);
            }
            return true;
        });
        // Remove BlockDisplay markers left in worlds by earlier versions of Guiado pelos Sussurros.
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity.getTags().contains("espiral_guided_marker")) entity.discard();
        });
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((world, killer, killed) -> {
            if (killer instanceof ServerPlayer player) {
                handleWeaponProgression(player, killed);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((killed, source) -> {
            if (killed instanceof ServerPlayer deceased) {
                MentalExhaustion.clear(deceased);
                MentalStrain.onDeath(deceased);
            }
            if (source.getEntity() instanceof ServerPlayer player) {
                ProgressionManager.recordKill(player, killed);
                if (killed instanceof net.minecraft.world.entity.Mob
                        && !(killed instanceof dev.espiral.arsenal.entity.OrderNpcEntity)
                        && !(killed instanceof dev.espiral.arsenal.entity.PacocaVendorEntity)) {
                    ModNetworking.showNexHud(player);
                }
                awakenKatana(player, killed, source);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            MentalExhaustion.clear(handler.player);
            DESOLATED_PLAYERS.remove(handler.player.getUUID());
            CINERARIA_PLAYERS.remove(handler.player.getUUID());
            FAIXAS_WEAR_TICKS.remove(handler.player.getUUID());
            MUTILADOR_WEAR_TICKS.remove(handler.player.getUUID());
            CASACO_X_ACTIVE_TICKS.remove(handler.player.getUUID());
            ArmorCurseSystem.clear(handler.player);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            MentalExhaustion.clearAll();
            DESOLATED_PLAYERS.clear();
            CINERARIA_PLAYERS.clear();
            FAIXAS_WEAR_TICKS.clear();
            MUTILADOR_WEAR_TICKS.clear();
            CASACO_X_ACTIVE_TICKS.clear();
            ArmorCurseSystem.clearAll();
            RitualManager.clearRuntimeState();
            PunhalXMarks.clear();
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                updateWeaponBonuses(player);
                updateColossoBonuses(player);
                GauntletController.updateAttackSpeed(player);
                updateColossoDrain(player);
                updateLabirintoDrain(player);
                updateFaixasFantasma(player);
                updateMutiladorNoturno(player);
                updateCasacoXDrain(player);
                AlabardaAndreItem.tickHeld(player, InteractionHand.MAIN_HAND);
                AlabardaAndreItem.tickHeld(player, InteractionHand.OFF_HAND);
                EquipmentBonuses.tick(player);
                updateSystemBonuses(player);
                NexSystem.tick(player);
                MentalStrain.tick(player);
                ParanormalPowers.tick(player);
                ArmorCurseSystem.tick(player);
                if (player.tickCount % 5 == 0) dev.espiral.arsenal.menu.BackpackMenu.reconcile(player);
                updateDesolated(player);
                FoodEffectManager.tick(server, player);
                syncCinerariaState(player);
                if (player.tickCount % 100 == 0) EffortManager.auditCompletedAdvancements(player);
                if (player.tickCount % 20 == 0) {
                    clearExpiredTemporaryWeaponEffects(player);
                    if (!RitualManager.activeIds(player).isEmpty()) ModNetworking.syncRituals(player);
                }
                if (player.isFallFlying()) ProgressionManager.recordElytraFlight(player);
            }
            RitualManager.tick(server);
            PunhalXMarks.tick(server);
        });
    }

    private static void clearExpiredTemporaryWeaponEffects(ServerPlayer player) {
        long gameTick = player.level().getGameTime();
        for (ItemStack stack : player.getInventory().items) {
            WeaponData.clearExpiredTemporaryRitualElement(stack, gameTick);
        }
        for (ItemStack stack : player.getInventory().armor) {
            WeaponData.clearExpiredTemporaryRitualElement(stack, gameTick);
        }
        for (ItemStack stack : player.getInventory().offhand) {
            WeaponData.clearExpiredTemporaryRitualElement(stack, gameTick);
        }
    }

    private static void handleWeaponProgression(ServerPlayer player, LivingEntity killed) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.is(ModItems.MACHADO) && killed instanceof Enemy) {
                int kills = stack.getOrCreateTag().getInt(HOSTILE_KILLS_TAG) + 1;
                stack.getOrCreateTag().putInt(HOSTILE_KILLS_TAG, kills);
                if (kills >= 10) {
                    player.setItemInHand(hand, CombatHelper.copyAs(stack, ModItems.MACHADO_DE_SANGUE));
                    player.displayClientMessage(Component.translatable("message.espiral_arsenal.blood_axe"), false);
                }
                return;
            }

            if (stack.is(ModItems.MACHADO_DE_SANGUE) && killed.getType() == EntityType.WITHER) {
                player.setItemInHand(hand, CombatHelper.copyAs(stack, ModItems.MACHADO_DEMONIO));
                player.displayClientMessage(Component.translatable("message.espiral_arsenal.demon_axe"), false);
                return;
            }

        }
    }

    private static void awakenKatana(ServerPlayer player, LivingEntity killed, DamageSource finalBlow) {
        if (killed.getType() != ModEntities.UNCONTROLLED_ANARCHIC
                || !finalBlow.is(DamageTypes.PLAYER_ATTACK)) return;
        ItemStack katana = player.getMainHandItem();
        if (!katana.is(ModItems.KATANA_XENO)) return;
        player.setItemInHand(InteractionHand.MAIN_HAND, CombatHelper.copyAs(katana, ModItems.XENOBLADE));
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.xenoblade_awakened"), false);
    }

    private static void updateColossoBonuses(ServerPlayer player) {
        boolean wearingColosso = player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.COLOSSO);
        boolean holdingGauntlets = player.getMainHandItem().is(ModItems.MANOPLAS)
                || player.getOffhandItem().is(ModItems.MANOPLAS);

        updateModifier(player.getAttribute(Attributes.MAX_HEALTH), COLOSSO_HEALTH_ID,
                "Colosso bonus de vida", 10.0D, wearingColosso);
        updateModifier(player.getAttribute(Attributes.ATTACK_SPEED), MANOPLAS_SPEED_ID,
                "Colosso velocidade das manoplas", 0.6D, wearingColosso && holdingGauntlets);

        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static void updateColossoDrain(ServerPlayer player) {
        AttachmentTarget data = (AttachmentTarget) player;
        if (!player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.COLOSSO)) {
            if (data.getAttachedOrCreate(ModAttachments.COLOSSO_WEAR_TICKS) != 0) {
                data.setAttached(ModAttachments.COLOSSO_WEAR_TICKS, 0);
            }
            return;
        }

        if (EffortManager.getCurrent(player) <= 0) {
            dropColosso(player);
            return;
        }
        int ticks = data.getAttachedOrCreate(ModAttachments.COLOSSO_WEAR_TICKS) + 1;
        if (ticks < 40) {
            data.setAttached(ModAttachments.COLOSSO_WEAR_TICKS, ticks);
            return;
        }
        data.setAttached(ModAttachments.COLOSSO_WEAR_TICKS, 0);
        EffortManager.set(player, EffortManager.getCurrent(player) - 1, EffortManager.getMax(player));
        if (EffortManager.getCurrent(player) <= 0) dropColosso(player);
    }

    private static void dropColosso(ServerPlayer player) {
        ItemStack colosso = player.getItemBySlot(EquipmentSlot.HEAD).copy();
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        if (!colosso.isEmpty()) player.drop(colosso, false);
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.colosso_no_effort"), false);
    }

    private static void updateLabirintoDrain(ServerPlayer player) {
        AttachmentTarget data = (AttachmentTarget) player;
        if (!player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.LABIRINTO)) {
            if (data.getAttachedOrCreate(ModAttachments.LABIRINTO_WEAR_TICKS) != 0) {
                data.setAttached(ModAttachments.LABIRINTO_WEAR_TICKS, 0);
            }
            return;
        }

        if (EffortManager.getCurrent(player) <= 0) {
            dropLabirinto(player);
            return;
        }

        int ticks = data.getAttachedOrCreate(ModAttachments.LABIRINTO_WEAR_TICKS) + 1;
        if (ticks < 20) {
            data.setAttached(ModAttachments.LABIRINTO_WEAR_TICKS, ticks);
            return;
        }
        data.setAttached(ModAttachments.LABIRINTO_WEAR_TICKS, 0);
        EffortManager.set(player, EffortManager.getCurrent(player) - 1, EffortManager.getMax(player));
        if (EffortManager.getCurrent(player) <= 0) dropLabirinto(player);
    }

    private static void dropLabirinto(ServerPlayer player) {
        ItemStack labirinto = player.getItemBySlot(EquipmentSlot.HEAD).copy();
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        if (!labirinto.isEmpty()) player.drop(labirinto, false);
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.labirinto_no_effort"), false);
    }

    private static void updateFaixasFantasma(ServerPlayer player) {
        UUID id = player.getUUID();
        if (!player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.FAIXAS_FANTASMA)) {
            FAIXAS_WEAR_TICKS.remove(id);
            return;
        }
        if (EffortManager.getCurrent(player) <= 0) {
            dropFaixasFantasma(player);
            return;
        }

        boolean crouching = player.isShiftKeyDown();
        if (crouching && (!player.hasEffect(MobEffects.INVISIBILITY)
                || player.getEffect(MobEffects.INVISIBILITY).getDuration() <= 5)) {
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 10, 0,
                    false, false, false));
        }
        int ticks = FAIXAS_WEAR_TICKS.getOrDefault(id, 0) + 1;
        int interval = crouching ? 20 : 60;
        if (ticks < interval) {
            FAIXAS_WEAR_TICKS.put(id, ticks);
            return;
        }
        FAIXAS_WEAR_TICKS.put(id, 0);
        EffortManager.set(player, EffortManager.getCurrent(player) - 1, EffortManager.getMax(player));
        if (EffortManager.getCurrent(player) <= 0) dropFaixasFantasma(player);
    }

    private static void dropFaixasFantasma(ServerPlayer player) {
        FAIXAS_WEAR_TICKS.remove(player.getUUID());
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD).copy();
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        if (!helmet.isEmpty()) player.drop(helmet, false);
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.faixas_fantasma_no_effort"), false);
    }

    private static void updateMutiladorNoturno(ServerPlayer player) {
        UUID id = player.getUUID();
        if (!player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.MUTILADOR_NOTURNO)) {
            MUTILADOR_WEAR_TICKS.remove(id);
            return;
        }
        if (EffortManager.getCurrent(player) <= 0) {
            dropMutiladorNoturno(player);
            return;
        }

        if (player.tickCount % 10 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20, 1,
                    false, false, true));
        }
        int ticks = MUTILADOR_WEAR_TICKS.getOrDefault(id, 0) + 1;
        if (ticks < 40) {
            MUTILADOR_WEAR_TICKS.put(id, ticks);
            return;
        }
        MUTILADOR_WEAR_TICKS.put(id, 0);
        EffortManager.set(player, EffortManager.getCurrent(player) - 1, EffortManager.getMax(player));
        if (EffortManager.getCurrent(player) <= 0) dropMutiladorNoturno(player);
    }

    private static void dropMutiladorNoturno(ServerPlayer player) {
        MUTILADOR_WEAR_TICKS.remove(player.getUUID());
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD).copy();
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        if (!helmet.isEmpty()) player.drop(helmet, false);
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.mutilador_noturno_no_effort"), false);
    }

    private static void updateCasacoXDrain(ServerPlayer player) {
        UUID id = player.getUUID();
        if (!CasacoXItem.isActive(player.getItemBySlot(EquipmentSlot.CHEST))) {
            CASACO_X_ACTIVE_TICKS.remove(id);
            return;
        }
        if (EffortManager.getCurrent(player) <= 0) {
            CASACO_X_ACTIVE_TICKS.remove(id);
            CasacoXItem.toggle(player);
            return;
        }
        int ticks = CASACO_X_ACTIVE_TICKS.getOrDefault(id, 0) + 1;
        if (ticks < 40) {
            CASACO_X_ACTIVE_TICKS.put(id, ticks);
            return;
        }
        CASACO_X_ACTIVE_TICKS.put(id, 0);
        EffortManager.set(player, EffortManager.getCurrent(player) - 1, EffortManager.getMax(player));
        if (EffortManager.getCurrent(player) <= 0) CasacoXItem.toggle(player);
    }

    private static void updateSystemBonuses(ServerPlayer player) {
        ItemStack weapon = player.getMainHandItem();
        double speed = dev.espiral.arsenal.item.Protection.TENIS_LEPIDOS.worn(player) ? .05D : 0.0D;
        if (WeaponData.isWeapon(weapon) && WeaponData.has(weapon, ModificationType.BALANCED)) speed += 0.15D;
        if (WeaponData.isWeapon(weapon) && WeaponData.has(weapon, CurseType.VOLATILE)) speed += 0.30D;
        if (SkillManager.has(player, SkillDefinition.FAST_ATTACK)) speed += 0.20D;
        if (RitualManager.isHatredActive(player)) {
            speed += RitualManager.hatredTier(player) >= 2 ? 0.60D
                    : RitualManager.hatredTier(player) >= 1 ? 0.30D
                    : RitualManager.hatredTier(player) == 0 ? 0.20D : 0.30D;
        }
        if (RitualManager.isMortalSpeedActive(player)) {
            int tier = ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) player)
                    .getAttachedOrCreate(ModAttachments.MORTAL_SPEED_TIER);
            speed += tier >= 2 ? 0.40D : tier == 1 ? 0.30D : 0.20D;
        }
        boolean casacoXActive = CasacoXItem.isActive(player.getItemBySlot(EquipmentSlot.CHEST));
        if (casacoXActive) speed += 0.30D;
        if (SkillManager.has(player, SkillDefinition.MARTIAL_ARTIST)) {
            if (weapon.isEmpty()) speed -= 2.10D;
            else if (weapon.is(ModItems.BRASS_KNUCKLES)) speed += 0.20D;
        }
        updateModifier(player.getAttribute(Attributes.ATTACK_SPEED), SYSTEM_SPEED_ID,
                "Espiral velocidade de ataque", speed, Math.abs(speed) > 0.0001D);

        int armorPieces = 0;
        for (ItemStack armor : player.getArmorSlots()) if (!armor.isEmpty()) armorPieces++;
        double armorBonus = SkillManager.has(player, SkillDefinition.HEAVY_ARMOR) ? armorPieces : 0.0D;
        armorBonus += EquipmentBonuses.terrain(player);
        if (player.getHealth()*4 < player.getMaxHealth())
            for (var piece : player.getArmorSlots()) if (WeaponData.has(piece,ModificationType.RESILIENT)) armorBonus+=2;
        updateModifier(player.getAttribute(Attributes.ARMOR), HEAVY_ARMOR_ID,
                "Espiral armadura pesada", armorBonus, armorBonus > 0.0D);
        updateModifier(player.getAttribute(Attributes.ARMOR), WAR_TANK_ARMOR_ID,
                "Espiral Tanque de Guerra", 2.0D,
                SkillManager.has(player, SkillDefinition.WAR_TANK_DEFENSE));

        boolean skateOffhand = player.getOffhandItem().is(ModItems.SKATE);
        updateModifier(player.getAttribute(Attributes.ARMOR), SKATE_ARMOR_ID,
                "Skate do Xande", 2.0D, skateOffhand);

        ItemStack offhand = player.getOffhandItem();
        boolean vitality = (WeaponData.isWeapon(weapon) && WeaponData.has(weapon, CurseType.VITALITY))
                || (WeaponData.isWeapon(offhand) && WeaponData.has(offhand, CurseType.VITALITY));
        updateModifier(player.getAttribute(Attributes.MAX_HEALTH), VITALITY_HEALTH_ID,
                "Espiral maldição Vitalidade", 2.0D, vitality);
        updateModifier(player.getAttribute(Attributes.MAX_HEALTH), WAR_TANK_HEALTH_ID,
                "Espiral Desgarrado", 2.0D,
                SkillManager.has(player, SkillDefinition.WAR_TANK));
        updateModifier(player.getAttribute(Attributes.MAX_HEALTH), NOISE_SCREEN_HEALTH_ID,
                "Espiral Tela de Ruído Verdadeiro", 6.0D,
                RitualManager.hasNoiseScreenHealth(player));
        int armorVitalPieces = ArmorCurseSystem.count(player, CurseType.ARMOR_VITAL);
        updateModifier(player.getAttribute(Attributes.MAX_HEALTH), ARMOR_VITAL_HEALTH_ID,
                "Espiral maldição Vital de armadura", armorVitalPieces, armorVitalPieces > 0);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());

        int curseArmor = ArmorCurseSystem.count(player, CurseType.ARMOR_TIMELESS)
                + 2 * ArmorCurseSystem.count(player, CurseType.RUBRIC);
        updateModifier(player.getAttribute(Attributes.ARMOR), ARMOR_CURSE_DEFENSE_ID,
                "Espiral maldições de armadura", curseArmor, curseArmor > 0);
        int armoredPieces = 0;
        for (ItemStack armor : player.getArmorSlots()) {
            if (WeaponData.has(armor, ModificationType.ARMORED)) armoredPieces++;
        }
        if (skateOffhand && WeaponData.has(player.getOffhandItem(), ModificationType.ARMORED)) armoredPieces++;
        updateModifier(player.getAttribute(Attributes.ARMOR), ARMORED_MODIFICATION_ID,
                "Espiral modificação blindada", armoredPieces, armoredPieces > 0);

        if (player.tickCount % 20 == 0) {
            if (casacoXActive)
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, 1,
                        false, false, true));
            if (SkillManager.has(player, SkillDefinition.OPPRESSIVE_STRIKE))
                player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 60, 0, true, false, false));
            if (SkillManager.has(player, SkillDefinition.SMOOTH_TALKER))
                player.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 60,
                        SkillManager.has(player, SkillDefinition.FIRST_IMPRESSION) ? 2 : 0,
                        true, false, false));
            else if (SkillManager.has(player, SkillDefinition.FIRST_IMPRESSION))
                player.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 60, 0,
                        true, false, false));
            if (SkillManager.has(player, SkillDefinition.PERCEPTIVE_INVESTIGATOR))
                player.addEffect(new MobEffectInstance(MobEffects.LUCK, 60, 2, true, false, false));
            if (SkillManager.has(player, SkillDefinition.HIGH_SPEED))
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0, true, false, false));
            if (WeaponData.isWeapon(weapon) && WeaponData.has(weapon, CurseType.SHADOWY)
                    && player.isShiftKeyDown()) {
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 30, 0,
                        true, false, false));
            }
        }
    }

    private static void updateDesolated(ServerPlayer player) {
        MobEffectInstance effect = player.getEffect(ModEffects.DESOLATED);
        if (EffortManager.getCurrent(player) <= 0) {
            if (effect == null || effect.getDuration() < 1_000_000) {
                player.addEffect(new MobEffectInstance(ModEffects.DESOLATED,
                        Integer.MAX_VALUE, 0, false, true, true));
            }
        } else if (effect != null && effect.getDuration() > 200) {
            player.removeEffect(ModEffects.DESOLATED);
            player.addEffect(new MobEffectInstance(ModEffects.DESOLATED, 200, 0,
                    false, true, true));
        }
        boolean active = player.hasEffect(ModEffects.DESOLATED);
        boolean tracked = DESOLATED_PLAYERS.contains(player.getUUID());
        if (active != tracked) {
            if (active) DESOLATED_PLAYERS.add(player.getUUID());
            else DESOLATED_PLAYERS.remove(player.getUUID());
            ModNetworking.syncRituals(player);
        }
    }

    private static void syncCinerariaState(ServerPlayer player) {
        boolean active = player.hasEffect(ModEffects.CINERARIA);
        boolean tracked = CINERARIA_PLAYERS.contains(player.getUUID());
        if (active == tracked) return;
        if (active) CINERARIA_PLAYERS.add(player.getUUID());
        else CINERARIA_PLAYERS.remove(player.getUUID());
        ModNetworking.syncRituals(player);
    }

    private static final UUID HELD_WEAPON_SPEED = UUID.fromString("059e3df7-53e2-47be-812e-40056c721db2");
    private static final UUID HELD_SWORD_ARMOR = UUID.fromString("76506f14-347f-4567-9b31-87078f7f8df4");

    private static void updateWeaponBonuses(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        double speed = WeaponAbility.attackSpeedBonus(held, player.level().getGameTime());
        updateModifier(player.getAttribute(Attributes.ATTACK_SPEED), HELD_WEAPON_SPEED,
                "Weapon ability speed", speed, speed > 0);
        updateModifier(player.getAttribute(Attributes.ARMOR), HELD_SWORD_ARMOR,
                "Sword guard", 1, held.is(ModItems.COMMON_SWORD));
    }

    private static void updateModifier(AttributeInstance attribute, UUID id, String name, double amount, boolean active) {
        if (attribute == null) {
            return;
        }
        AttributeModifier existing = attribute.getModifier(id);
        if (active && existing != null && Math.abs(existing.getAmount() - amount) > 0.0001D) {
            attribute.removeModifier(id);
            existing = null;
        }
        if (active && existing == null) {
            attribute.addTransientModifier(new AttributeModifier(id, name, amount, AttributeModifier.Operation.ADDITION));
        } else if (!active && existing != null) {
            attribute.removeModifier(id);
        }
    }
}
