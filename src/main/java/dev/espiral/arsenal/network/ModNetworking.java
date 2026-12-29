package dev.espiral.arsenal.network;

/*
 * Ponte entre as telas/teclas do cliente e os sistemas do servidor.
 * Ao criar uma ação, registre o pacote e mantenha a validação de permissões, custos e estado no servidor.
 */

import dev.espiral.arsenal.item.WeaponAbility;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.item.SkillItem;
import dev.espiral.arsenal.entity.AguiarProjectile;
import dev.espiral.arsenal.item.CasacoXItem;
import dev.espiral.arsenal.item.FirearmController;
import dev.espiral.arsenal.item.GauntletController;
import dev.espiral.arsenal.combat.CombatHelper;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.EffortManager;
import dev.espiral.arsenal.system.RitualManager;
import dev.espiral.arsenal.system.RitualDefinition;
import dev.espiral.arsenal.system.RitualVersion;
import dev.espiral.arsenal.system.SkillManager;
import dev.espiral.arsenal.system.CurseType;
import dev.espiral.arsenal.system.NexSystem;
import dev.espiral.arsenal.system.WeaponData;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.List;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ModNetworking {
    public static final ResourceLocation SYNC_NPC_SHOP_CYCLE = EspiralArsenal.id("npc_shop_cycle");
    public static final ResourceLocation OPEN_WALK_QUEST = EspiralArsenal.id("open_walk_quest");
    public static final ResourceLocation OPEN_DAILY_QUESTS = EspiralArsenal.id("open_daily_quests");
    public static final ResourceLocation OPEN_SAMUEL_MONITOR = EspiralArsenal.id("open_samuel_monitor");
    public static final ResourceLocation CLAIM_SAMUEL_QUEST = EspiralArsenal.id("claim_samuel_quest");
    public static final ResourceLocation SYNC_EFFORT = EspiralArsenal.id("sync_effort");
    public static final ResourceLocation SYNC_NEX = EspiralArsenal.id("sync_nex");
    public static final ResourceLocation SHOW_NEX_HUD = EspiralArsenal.id("show_nex_hud");
    public static final ResourceLocation OPEN_NEX_CLASS_SELECTION = EspiralArsenal.id("open_nex_class_selection");
    public static final ResourceLocation CHOOSE_NEX_CLASS = EspiralArsenal.id("choose_nex_class");
    public static final ResourceLocation OPEN_NEX_AFFINITY_SELECTION = EspiralArsenal.id("open_nex_affinity_selection");
    public static final ResourceLocation CHOOSE_NEX_AFFINITY = EspiralArsenal.id("choose_nex_affinity");
    public static final ResourceLocation CHOOSE_NEX_POWER = EspiralArsenal.id("choose_nex_power");
    public static final ResourceLocation SYNC_POWERS = EspiralArsenal.id("sync_powers");
    public static final ResourceLocation ACTIVATE_SKILL = EspiralArsenal.id("activate_skill");
    public static final ResourceLocation CYCLE_RITUAL = EspiralArsenal.id("cycle_ritual");
    public static final ResourceLocation SELECT_RITUAL = EspiralArsenal.id("select_ritual");
    public static final ResourceLocation CAST_RITUAL = EspiralArsenal.id("cast_ritual");
    public static final ResourceLocation SYNC_RITUALS = EspiralArsenal.id("sync_rituals");
    public static final ResourceLocation SYNC_COUNTER_ATTACK = EspiralArsenal.id("sync_counter_attack");
    public static final ResourceLocation FIRE_GUN = EspiralArsenal.id("fire_gun");
    public static final ResourceLocation POWDER_RELOAD_INPUT = EspiralArsenal.id("powder_reload_input");
    public static final ResourceLocation RELOAD_GUN = EspiralArsenal.id("reload_gun");
    public static final ResourceLocation GAUNTLET_PUNCH = EspiralArsenal.id("gauntlet_punch");
    public static final ResourceLocation CAMERA_RECOIL = EspiralArsenal.id("camera_recoil");
    public static final ResourceLocation RITUAL_VISUAL = EspiralArsenal.id("ritual_visual");
    public static final ResourceLocation PURGATORY_SYMBOL = EspiralArsenal.id("purgatory_symbol");
    public static final ResourceLocation ENTITY_GLOW = EspiralArsenal.id("entity_glow");
    public static final ResourceLocation GUIDED_BLOCKS = EspiralArsenal.id("guided_blocks");
    public static final ResourceLocation TRANSFORM_BESTIAL = EspiralArsenal.id("transform_bestial");
    public static final ResourceLocation BESTIAL_CHANNEL = EspiralArsenal.id("bestial_channel");
    public static final ResourceLocation HATRED_STATE = EspiralArsenal.id("hatred_state");
    public static final ResourceLocation MEMBRANE_STAGE = EspiralArsenal.id("membrane_stage");
    private static final Map<UUID, Long> BESTIAL_CHANNELING = new HashMap<>();
    private static final Set<UUID> HATRED_SYNCED_ACTIVE = new HashSet<>();

    private ModNetworking() {
    }

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            BESTIAL_CHANNELING.remove(handler.player.getUUID());
            HATRED_SYNCED_ACTIVE.remove(handler.player.getUUID());
            EffortManager.sync(handler.player);
            syncRituals(handler.player);
            syncNex(handler.player);
            syncPowers(handler.player);
            NexSystem.applyClassAttributes(handler.player);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            BESTIAL_CHANNELING.remove(handler.player.getUUID());
            HATRED_SYNCED_ACTIVE.remove(handler.player.getUUID());
            NexSystem.onDisconnect(handler.player);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (alive) EffortManager.sync(newPlayer);
            else {
                int maximum = EffortManager.getMax(newPlayer);
                EffortManager.set(newPlayer, maximum / 2, maximum);
                newPlayer.displayClientMessage(Component.translatable(
                        "message.espiral_arsenal.effort_after_death", maximum / 2, maximum), false);
            }
            syncRituals(newPlayer);
            syncNex(newPlayer);
            syncPowers(newPlayer);
            NexSystem.applyClassAttributes(newPlayer);
        });

        ServerPlayNetworking.registerGlobalReceiver(CLAIM_SAMUEL_QUEST,
                (server, player, handler, buffer, responseSender) -> {
                    String key = buffer.readUtf(64);
                    server.execute(() -> dev.espiral.arsenal.system.SamuelQuests.claim(player, key));
                });
        ServerPlayNetworking.registerGlobalReceiver(CHOOSE_NEX_CLASS,
                (server, player, handler, buffer, responseSender) -> {
                    String id = buffer.readUtf(24);
                    server.execute(() -> NexSystem.chooseClass(player, id));
                });
        ServerPlayNetworking.registerGlobalReceiver(CHOOSE_NEX_AFFINITY,
                (server, player, handler, buffer, responseSender) -> {
                    String id = buffer.readUtf(24);
                    server.execute(() -> NexSystem.chooseAffinity(player, id));
                });
        ServerPlayNetworking.registerGlobalReceiver(CHOOSE_NEX_POWER,
                (server, player, handler, buffer, responseSender) -> {
                    String kind = buffer.readUtf(16);
                    String id = buffer.readUtf(64);
                    server.execute(() -> {
                        if (kind.equals("power")) NexSystem.choosePower(player, id);
                        else if (kind.equals("skill")) NexSystem.choosePermanentSkill(player, id);
                    });
                });

        ServerPlayNetworking.registerGlobalReceiver(ACTIVATE_SKILL, (server, player, handler, buffer, responseSender) ->
                server.execute(() -> activateHeldSkill(player)));
        ServerPlayNetworking.registerGlobalReceiver(CYCLE_RITUAL, (server, player, handler, buffer, responseSender) -> {
            int direction = buffer.readByte() < 0 ? -1 : 1;
            server.execute(() -> RitualManager.cycle(player, direction));
        });
        ServerPlayNetworking.registerGlobalReceiver(SELECT_RITUAL,
                (server, player, handler, buffer, responseSender) -> {
                    int selected = buffer.readVarInt();
                    server.execute(() -> RitualManager.select(player, selected));
                });
        ServerPlayNetworking.registerGlobalReceiver(CAST_RITUAL, (server, player, handler, buffer, responseSender) ->
                server.execute(() -> RitualManager.castSelected(player)));
        ServerPlayNetworking.registerGlobalReceiver(FIRE_GUN, (server, player, handler, buffer, responseSender) ->
                server.execute(() -> FirearmController.fireMainHand(player)));
        ServerPlayNetworking.registerGlobalReceiver(POWDER_RELOAD_INPUT, (server, player, handler, buffer, sender) -> {
            boolean held = buffer.readBoolean();
            server.execute(() -> {
                if (player.getMainHandItem().getItem() instanceof dev.espiral.arsenal.item.BateBuchaItem gun)
                    gun.reloadInput(player, player.getMainHandItem(), held);
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(RELOAD_GUN, (server, player, handler, buffer, responseSender) ->
                server.execute(() -> FirearmController.reloadMainHand(player)));
        ServerPlayNetworking.registerGlobalReceiver(GAUNTLET_PUNCH, (server, player, handler, buffer, responseSender) -> {
            boolean offhandPunch = buffer.readBoolean();
            server.execute(() -> GauntletController.punch(player, offhandPunch));
        });
        ServerPlayNetworking.registerGlobalReceiver(TRANSFORM_BESTIAL,
                (server, player, handler, buffer, responseSender) ->
                        server.execute(() -> transformBestial(player)));
        ServerPlayNetworking.registerGlobalReceiver(BESTIAL_CHANNEL,
                (server, player, handler, buffer, responseSender) -> {
                    boolean channeling = buffer.readBoolean();
                    server.execute(() -> setBestialChanneling(player, channeling));
                });
    }

    private static void setBestialChanneling(ServerPlayer player, boolean channeling) {
        boolean holdingBestial = player.getMainHandItem().is(ModItems.BESTIAL_CONTIDA)
                || player.getMainHandItem().is(ModItems.BESTIAL_DESCONTROLADA)
                || player.getOffhandItem().is(ModItems.BESTIAL_CONTIDA)
                || player.getOffhandItem().is(ModItems.BESTIAL_DESCONTROLADA);
        if (channeling && holdingBestial) {
            BESTIAL_CHANNELING.putIfAbsent(player.getUUID(), player.level().getGameTime());
        } else BESTIAL_CHANNELING.remove(player.getUUID());
    }

    public static boolean isBestialChanneling(ServerPlayer player) {
        if (!BESTIAL_CHANNELING.containsKey(player.getUUID())) return false;
        boolean stillHolding = player.getMainHandItem().is(ModItems.BESTIAL_CONTIDA)
                || player.getMainHandItem().is(ModItems.BESTIAL_DESCONTROLADA)
                || player.getOffhandItem().is(ModItems.BESTIAL_CONTIDA)
                || player.getOffhandItem().is(ModItems.BESTIAL_DESCONTROLADA);
        if (stillHolding) return true;
        BESTIAL_CHANNELING.remove(player.getUUID());
        return false;
    }

    public static void syncHatredState(ServerPlayer player, boolean active) {
        boolean previous = HATRED_SYNCED_ACTIVE.contains(player.getUUID());
        if (active == previous) return;
        if (active) HATRED_SYNCED_ACTIVE.add(player.getUUID());
        else HATRED_SYNCED_ACTIVE.remove(player.getUUID());
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeBoolean(active);
        ServerPlayNetworking.send(player, HATRED_STATE, buffer);
    }

    private static void transformBestial(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            boolean releasing = held.is(ModItems.BESTIAL_CONTIDA);
            boolean restraining = held.is(ModItems.BESTIAL_DESCONTROLADA);
            if (!releasing && !restraining) continue;

            Long started = BESTIAL_CHANNELING.get(player.getUUID());
            int requiredTicks = restraining ? 200 : 100;
            if (started == null || player.level().getGameTime() - started + 2L < requiredTicks) return;
            BESTIAL_CHANNELING.remove(player.getUUID());

            ItemStack transformed = CombatHelper.copyAs(held,
                    releasing ? ModItems.BESTIAL_DESCONTROLADA : ModItems.BESTIAL_CONTIDA);
            player.setItemInHand(hand, transformed);

            ServerLevel level = player.serverLevel();
            level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 1.15D, player.getZ(),
                    14, 0.35D, 0.45D, 0.35D, 0.035D);
            level.sendParticles(ParticleTypes.WHITE_ASH, player.getX(), player.getY() + 1.0D, player.getZ(),
                    22, 0.45D, 0.55D, 0.45D, 0.018D);
            if (releasing) {
                level.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1.0D, player.getZ(),
                        10, 0.3D, 0.45D, 0.3D, 0.035D);
                level.playSound(null, player.blockPosition(), SoundEvents.SHEEP_SHEAR,
                        SoundSource.PLAYERS, 1.0F, 0.65F);
                level.playSound(null, player.blockPosition(), SoundEvents.WITHER_AMBIENT,
                        SoundSource.PLAYERS, 0.55F, 1.35F);
                player.displayClientMessage(Component.translatable(
                        "message.espiral_arsenal.bestial_released"), true);
            } else {
                level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER,
                        SoundSource.PLAYERS, 1.0F, 0.75F);
                player.displayClientMessage(Component.translatable(
                        "message.espiral_arsenal.bestial_restrained"), true);
            }
            player.containerMenu.broadcastChanges();
            return;
        }
    }

    private static void activateHeldSkill(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return;
        if (player.isShiftKeyDown() && player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)
                .is(ModItems.CASACO_X)) {
            CasacoXItem.toggle(player);
            return;
        }
        if (AguiarProjectile.recallFor(player)) return;
        if (WeaponAbility.activate(player)) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof SkillItem skillItem) {
                skillItem.activateSkill(player, hand, stack);
                return;
            }
        }

        player.displayClientMessage(Component.translatable("message.espiral_arsenal.no_skill_item"), true);
    }

    public static void syncEffort(ServerPlayer player, int current, int maximum) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeVarInt(current);
        buffer.writeVarInt(maximum);
        ServerPlayNetworking.send(player, SYNC_EFFORT, buffer);
    }

    public static void syncNex(ServerPlayer player) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeVarInt(NexSystem.nex(player));
        var playerClass = NexSystem.playerClass(player);
        buffer.writeUtf(playerClass == null ? "" : playerClass.id());
        var affinity = NexSystem.affinity(player);
        buffer.writeUtf(affinity == null ? "" : affinity.id(), 32);
        ServerPlayNetworking.send(player, SYNC_NEX, buffer);
    }

    public static void showNexHud(ServerPlayer player) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeVarInt(NexSystem.nex(player));
        ServerPlayNetworking.send(player, SHOW_NEX_HUD, buffer);
    }

    public static void syncNpcShopCycle(ServerPlayer player, long nextRefreshTick) {
        if (!(player.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu)) return;
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeVarInt(player.containerMenu.containerId);
        buffer.writeLong(nextRefreshTick);
        ServerPlayNetworking.send(player, SYNC_NPC_SHOP_CYCLE, buffer);
    }

    /** One read-only snapshot on item use. No client-supplied NPC or quest identifiers. */
    public static void openWalkQuest(ServerPlayer player) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        writeDailyQuests(player, buffer);
        writeSamuelMonitor(player, buffer);
        dev.espiral.arsenal.system.Campaign.writeProgress(player, buffer);
        ServerPlayNetworking.send(player, OPEN_WALK_QUEST, buffer);
    }

    public static void openDailyQuests(ServerPlayer player) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        writeDailyQuests(player, buffer);
        ServerPlayNetworking.send(player, OPEN_DAILY_QUESTS, buffer);
    }

    private static void writeDailyQuests(ServerPlayer player, FriendlyByteBuf buffer) {
        var views = dev.espiral.arsenal.system.DailyQuests.views(player);
        buffer.writeVarInt(views.size());
        for (var view : views) {
            buffer.writeUtf(view.title(), 256);
            buffer.writeVarInt(view.progress());
            buffer.writeVarInt(view.target());
        }
        buffer.writeLong(dev.espiral.arsenal.system.DailyQuests.millisUntilNextCycle());
    }

    public static void openSamuelMonitor(ServerPlayer player) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        writeSamuelMonitor(player, buffer);
        ServerPlayNetworking.send(player, OPEN_SAMUEL_MONITOR, buffer);
    }

    private static void writeSamuelMonitor(ServerPlayer player, FriendlyByteBuf buffer) {
        var views = dev.espiral.arsenal.system.SamuelQuests.views(player);
        buffer.writeVarInt(views.size());
        for (var view : views) {
            buffer.writeUtf(view.key(), 64);
            buffer.writeUtf(view.title(), 128);
            buffer.writeUtf(view.task(), 256);
            buffer.writeUtf(view.subtitle(), 256);
            buffer.writeVarInt(view.description().size());
            for (String line : view.description()) buffer.writeUtf(line, 512);
            buffer.writeItem(view.icon());
            buffer.writeVarInt(view.progress());
            buffer.writeVarInt(view.target());
            buffer.writeBoolean(view.completed());
            buffer.writeBoolean(view.claimed());
        }
    }

    public static void openNexClassSelection(ServerPlayer player) {
        ServerPlayNetworking.send(player, OPEN_NEX_CLASS_SELECTION, PacketByteBufs.empty());
    }

    public static void openNexAffinitySelection(ServerPlayer player) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeVarInt(NexSystem.availablePowerPoints(player));
        buffer.writeBoolean(NexSystem.canChooseAffinity(player));
        var target = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) player;
        for (var attachment : List.of(dev.espiral.arsenal.data.ModAttachments.PARANORMAL_POWERS,
                dev.espiral.arsenal.data.ModAttachments.PERMANENT_SKILLS)) {
            List<String> ids = target.getAttachedOrCreate(attachment);
            buffer.writeVarInt(ids.size());
            for (String id : ids) buffer.writeUtf(id, 64);
        }
        buffer.writeVarInt(dev.espiral.arsenal.system.TranscendProgress.nextPointNex(NexSystem.nex(player)));
        ServerPlayNetworking.send(player, OPEN_NEX_AFFINITY_SELECTION, buffer);
    }

    public static void syncPowers(ServerPlayer player) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        var target = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) player;
        List<String> ids = target.getAttachedOrCreate(dev.espiral.arsenal.data.ModAttachments.PARANORMAL_POWERS);
        buffer.writeVarInt(ids.size());
        for (String id : ids) buffer.writeUtf(id, 64);
        List<String> skills = target.getAttachedOrCreate(dev.espiral.arsenal.data.ModAttachments.PERMANENT_SKILLS);
        buffer.writeVarInt(skills.size());
        for (String id : skills) buffer.writeUtf(id, 64);
        ServerPlayNetworking.send(player, SYNC_POWERS, buffer);
    }

    public static void sendMembraneStage(ServerPlayer player, int stage) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeByte(stage);
        dev.espiral.arsenal.system.MembraneManager.writeMistZones(player, buffer);
        ServerPlayNetworking.send(player, MEMBRANE_STAGE, buffer);
    }

    public static void syncRituals(ServerPlayer player) {
        var active = RitualManager.activeIds(player);
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeVarInt(active.size());
        for (String id : active) {
            buffer.writeUtf(id, 64);
            RitualDefinition ritual = RitualDefinition.byId(id);
            buffer.writeUtf(ritual == null ? "—" : ritualEffortCost(player, ritual), 16);
        }
        buffer.writeVarInt(RitualManager.selectedIndex(player));
        var skills = SkillManager.activeIds(player);
        buffer.writeVarInt(skills.size());
        for (String id : skills) buffer.writeUtf(id, 64);
        buffer.writeVarInt(SkillManager.slots(player));
        buffer.writeBoolean(RitualManager.isInsideWhisperZone(player));
        buffer.writeBoolean(RitualManager.isOtherSideStrengthActive(player));
        buffer.writeVarInt(active.size());
        for (String id : active) {
            RitualDefinition ritual = RitualDefinition.byId(id);
            buffer.writeEnum(ritual == null || RitualManager.isItemOnlyRitual(player, ritual)
                    ? RitualVersion.PADRAO : RitualManager.selectedVersion(player, ritual));
        }
        var nearbySymbols = new java.util.EnumMap<dev.espiral.arsenal.system.ElementType, Boolean>(
                dev.espiral.arsenal.system.ElementType.class);
        buffer.writeVarInt(active.size());
        for (String id : active) {
            RitualDefinition ritual = RitualDefinition.byId(id);
            boolean enhanced = ritual != null && nearbySymbols.computeIfAbsent(ritual.element(),
                    element -> dev.espiral.arsenal.system.RitualCatalysts.isNearby(player, element));
            buffer.writeFloat(ritual == null ? 0 : dev.espiral.arsenal.system.RitualDamagePreview.bonus(player, ritual, enhanced));
            buffer.writeFloat(enhanced ? 2 : 0);
        }
        ServerPlayNetworking.send(player, SYNC_RITUALS, buffer);
        syncCounterAttack(player);
    }

    public static void syncCounterAttack(ServerPlayer player) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeBoolean(SkillManager.isCounterAttackReady(player));
        ServerPlayNetworking.send(player, SYNC_COUNTER_ATTACK, buffer);
    }

    private static String ritualEffortCost(ServerPlayer player, RitualDefinition ritual) {
        RitualVersion version = RitualManager.isItemOnlyRitual(player, ritual)
                ? RitualVersion.PADRAO : RitualManager.selectedVersion(player, ritual);
        int surcharge = RitualManager.isItemOnlyRitual(player, ritual) ? 1 : 0;
        int discounted = SkillManager.ritualCost(player, ritual, version.effortCost(ritual)) + surcharge;
        if (ritual != RitualDefinition.DEFLAGRATION) {
            return Integer.toString(EffortManager.effectiveCost(player, discounted));
        }
        if (version == RitualVersion.VERDADEIRO) {
            return Integer.toString(EffortManager.effectiveCost(player, discounted));
        }
        int rawMinimum = version == RitualVersion.DISCENTE ? 2 : 1;
        int rawMaximum = version == RitualVersion.DISCENTE ? 6 : 4;
        int discount = rawMinimum - SkillManager.ritualCost(player, ritual, rawMinimum);
        int minimum = Math.max(0, rawMinimum - discount);
        int maximum = Math.max(0, rawMaximum - discount);
        minimum = EffortManager.effectiveCost(player, minimum + surcharge);
        maximum = EffortManager.effectiveCost(player, maximum + surcharge);
        return minimum == maximum ? Integer.toString(minimum) : minimum + "–" + maximum;
    }

    public static void sendCameraRecoil(ServerPlayer player, float pitch, float yaw) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeFloat(pitch);
        buffer.writeFloat(yaw);
        ServerPlayNetworking.send(player, CAMERA_RECOIL, buffer);
    }

    public static void sendRitualVisual(ServerLevel level, RitualDefinition ritual, Vec3 source, Vec3 center,
                                        List<Vec3> targetPositions) {
        int targetCount = Math.min(8, targetPositions.size());
        for (ServerPlayer viewer : PlayerLookup.around(level, center, 48.0D)) {
            FriendlyByteBuf buffer = PacketByteBufs.create();
            buffer.writeUtf(ritual.id(), 64);
            writeVec3(buffer, source);
            writeVec3(buffer, center);
            buffer.writeVarInt(targetCount);
            for (int index = 0; index < targetCount; index++) writeVec3(buffer, targetPositions.get(index));
            ServerPlayNetworking.send(viewer, RITUAL_VISUAL, buffer);
        }
    }

    public static void sendPurgatorySymbol(ServerLevel level, Vec3 center, int durationTicks) {
        for (ServerPlayer viewer : PlayerLookup.around(level, center, 48.0D)) {
            FriendlyByteBuf buffer = PacketByteBufs.create();
            writeVec3(buffer, center);
            buffer.writeVarInt(durationTicks);
            ServerPlayNetworking.send(viewer, PURGATORY_SYMBOL, buffer);
        }
    }

    public static void sendEntityGlow(ServerLevel level, Vec3 center, List<Integer> entityIds,
                                      int durationTicks) {
        if (entityIds.isEmpty()) return;
        int count = Math.min(32, entityIds.size());
        for (ServerPlayer viewer : PlayerLookup.around(level, center, 48.0D)) {
            FriendlyByteBuf buffer = PacketByteBufs.create();
            buffer.writeVarInt(Math.max(1, Math.min(20 * 60, durationTicks)));
            buffer.writeVarInt(count);
            for (int index = 0; index < count; index++) buffer.writeVarInt(entityIds.get(index));
            ServerPlayNetworking.send(viewer, ENTITY_GLOW, buffer);
        }
    }

    public static void sendGuidedBlocks(ServerPlayer player, List<BlockPos> positions,
                                        int durationTicks) {
        if (positions.isEmpty()) return;
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeVarInt(Math.max(1, Math.min(20 * 60, durationTicks)));
        buffer.writeVarInt(positions.size());
        for (BlockPos pos : positions) buffer.writeBlockPos(pos);
        ServerPlayNetworking.send(player, GUIDED_BLOCKS, buffer);
    }

    private static void writeVec3(FriendlyByteBuf buffer, Vec3 position) {
        buffer.writeDouble(position.x);
        buffer.writeDouble(position.y);
        buffer.writeDouble(position.z);
    }
}
