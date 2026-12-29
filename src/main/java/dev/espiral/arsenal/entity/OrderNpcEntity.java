package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.menu.NpcDialogueMenu;
import dev.espiral.arsenal.menu.NpcTradeSession;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.system.NpcDialogueManager;
import dev.espiral.arsenal.system.NpcTrades;
import dev.espiral.arsenal.system.MissionProgress;
import dev.espiral.arsenal.system.NexSystem;
import dev.espiral.arsenal.system.SamuelQuests;
import dev.espiral.arsenal.item.RitualPaperItem;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class OrderNpcEntity extends AbstractVillager {
    public static final long MISSION_REFRESH_TICKS = 20L * 60L * 20L;
    private static final int SHOP_VERSION = 13;
    private static final double MAX_HEALTH = 100.0D;
    private static final float TURN_SPEED = 10.0F;
    private final MerchantOffers[] shops = new MerchantOffers[2];
    private long nextMissionRefresh;
    private boolean samuelAlternateMaps;
    private final Map<UUID, Map<String, Long>> agathaRitualCooldowns = new HashMap<>();

    @Override
    public boolean canBeSeenAsEnemy() {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return source.getEntity() instanceof Mob || super.isInvulnerableTo(source);
    }

    public OrderNpcEntity(EntityType<? extends OrderNpcEntity> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        setHealth(getMaxHealth());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.0D).add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    public OrderNpcKind kind() {
        if (getType() == ModEntities.AGATHA) return OrderNpcKind.AGATHA;
        if (getType() == ModEntities.IVETE) return OrderNpcKind.IVETE;
        if (getType() == ModEntities.IVETE_BARISTA) return OrderNpcKind.IVETE_BARISTA;
        if (getType() == ModEntities.MARCELA) return OrderNpcKind.MARCELA;
        if (getType() == ModEntities.SAMUEL) return OrderNpcKind.SAMUEL;
        if (getType() == ModEntities.AARON) return OrderNpcKind.AARON;
        return OrderNpcKind.VERISSIMO;
    }

    @Override public Component getName() {
        Component name = super.getName();
        return kind() == OrderNpcKind.AARON ? name.copy().withStyle(net.minecraft.ChatFormatting.RED) : name;
    }

    @Override protected void registerGoals() {}
    @Override
    public void travel(Vec3 input) {
        setDeltaMovement(Vec3.ZERO);
        // Taking damage also starts the limb animation. Decay it even though movement is disabled.
        updateWalkAnimation(0.0F);
    }
    @Override public void move(MoverType type, Vec3 movement) {}
    @Override public void push(Entity other) {}
    @Override public void push(double x, double y, double z) {}
    @Override public void knockback(double strength, double x, double z) {}
    // Boats only collect nearby mobs that report themselves as pushable.
    // The push/move overrides above still keep NPCs stationary outside a boat.
    @Override public boolean isPushable() { return true; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean startRiding(Entity vehicle, boolean force) {
        return vehicle instanceof Boat && super.startRiding(vehicle, force);
    }
    @Override public boolean canBeLeashed(Player player) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isBaby() { return false; }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return null; }
    @Override public boolean showProgressBar() { return false; }
    @Override protected void rewardTradeXp(MerchantOffer offer) {}
    @Override protected void updateTrades() {}

    @Override
    public void tick() {
        setDeltaMovement(Vec3.ZERO);
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (!level().isClientSide) {
            if (isAlive()) {
                maintainRegeneration();
                faceNearestPlayer();
            }
            refreshMissionsIfNeeded();
        }
        // Body yaw is not synchronized separately; follow the interpolated entity yaw on the client too.
        setYBodyRot(getYRot());
    }

    private void maintainRegeneration() {
        if (!hasEffect(MobEffects.REGENERATION)) {
            addEffect(new MobEffectInstance(MobEffects.REGENERATION, -1, 0, true, false, false));
        }
    }

    private void faceNearestPlayer() {
        Player nearest = level().getNearestPlayer(getX(), getY(), getZ(), -1.0D,
                entity -> entity.isAlive() && !entity.isSpectator());
        if (nearest == null) return;
        double dx = nearest.getX() - getX();
        double dz = nearest.getZ() - getZ();
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
        if (horizontalDistance > 1.0E-5D) {
            float targetYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            setYRot(Mth.approachDegrees(getYRot(), targetYaw, TURN_SPEED));
        }
        float targetPitch = (float) (-Mth.atan2(nearest.getEyeY() - getEyeY(), horizontalDistance) * Mth.RAD_TO_DEG);
        setXRot(Mth.approachDegrees(getXRot(), Mth.clamp(targetPitch, -60.0F, 60.0F), TURN_SPEED));
        setYHeadRot(getYRot());
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            if (NpcDialogueManager.isTalking(serverPlayer)) {
                serverPlayer.displayClientMessage(Component.translatable("message.espiral_arsenal.npc_talking"), true);
            } else {
                boolean introduced = NpcDialogueManager.introduced(serverPlayer, kind());
                serverPlayer.openMenu(new ExtendedScreenHandlerFactory() {
                    @Override public void writeScreenOpeningData(ServerPlayer openingPlayer, FriendlyByteBuf buffer) {
                        buffer.writeVarInt(getId());
                        buffer.writeEnum(kind());
                        buffer.writeBoolean(introduced);
                        buffer.writeBoolean(kind() == OrderNpcKind.VERISSIMO
                                && MissionProgress.availableVerissimoMission(openingPlayer) != null);
                        buffer.writeBoolean(kind() == OrderNpcKind.VERISSIMO
                                && introduced && NexSystem.canTrain(openingPlayer));
                        buffer.writeBoolean(kind() == OrderNpcKind.AGATHA
                                && introduced && NexSystem.canTranscend(openingPlayer));
                    }
                    @Override public Component getDisplayName() { return OrderNpcEntity.this.getName(); }
                    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player openingPlayer) {
                        return new NpcDialogueMenu(id, inventory, getId(), kind(), introduced,
                                kind() == OrderNpcKind.VERISSIMO
                                        && MissionProgress.availableVerissimoMission(serverPlayer) != null,
                                kind() == OrderNpcKind.VERISSIMO
                                        && introduced && NexSystem.canTrain(serverPlayer),
                                kind() == OrderNpcKind.AGATHA
                                        && introduced && NexSystem.canTranscend(serverPlayer));
                    }
                });
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public boolean select(ServerPlayer player, int choice) {
        if (choice < 0 || (choice > (kind() == OrderNpcKind.AARON || kind() == OrderNpcKind.AGATHA ? 3 : 2)
                && (choice < 10 || choice > 12)) || !isAlive() || player.level() != level()
                || distanceToSqr(player) > 64.0D || NpcDialogueManager.isTalking(player)) return false;
        if (kind() == OrderNpcKind.MARCELA && choice == 1) return false;
        if (kind() == OrderNpcKind.VERISSIMO && choice == 3) return false;
        if (kind() == OrderNpcKind.IVETE_BARISTA && choice != 0) return false;
        boolean transcend = kind() == OrderNpcKind.AGATHA && choice == 3;
        if (choice != 2 && !transcend && !NpcDialogueManager.introduced(player, kind())) return false;
        if (choice >= 10 && choice < 13
                && choice - 10 >= dev.espiral.arsenal.system.NpcDialogueData.helpLabels(kind()).size()) return false;
        player.closeContainer();
        if (choice >= 10) {
            NpcDialogueManager.speak(player, this, dev.espiral.arsenal.system.NpcDialogueData.help(kind(), choice - 10));
        } else if (kind() == OrderNpcKind.AARON && choice == 1) {
            dev.espiral.arsenal.network.ModNetworking.openDailyQuests(player);
        } else if (kind() == OrderNpcKind.AARON && choice == 3) {
            var container = new dev.espiral.arsenal.menu.PlayerLinkedContainer(player, dev.espiral.arsenal.menu.PlayerLinkedContainer.Type.SKILLS);
            player.openMenu(new ExtendedScreenHandlerFactory() {
                public void writeScreenOpeningData(ServerPlayer openingPlayer, FriendlyByteBuf buffer) {
                    buffer.writeBlockPos(blockPosition()); buffer.writeVarInt(container.unlockedSlots());
                }
                public Component getDisplayName() { return Component.translatable("menu.espiral_arsenal.training"); }
                public AbstractContainerMenu createMenu(int id, Inventory inventory, Player openingPlayer) {
                    return dev.espiral.arsenal.menu.PlayerLinkedMenu.forNpc(id, inventory, container, OrderNpcEntity.this);
                }
            });
        } else if (kind() == OrderNpcKind.SAMUEL && choice == 0) {
            dev.espiral.arsenal.network.ModNetworking.openSamuelMonitor(player);
        } else if (kind() == OrderNpcKind.VERISSIMO && choice == 0) {
            if (NexSystem.canTrain(player)) NexSystem.beginTraining(player, this);
            else dev.espiral.arsenal.system.Campaign.open(player, this);
        } else if (kind() == OrderNpcKind.AGATHA && choice == 3) {
            NexSystem.beginTranscend(player, this);
        } else if (choice == 2) {
            dev.espiral.arsenal.system.DailyQuests.npc(player, kind());
            NpcDialogueManager.talk(player, this);
        } else {
            refreshMissionsIfNeeded();
            boolean iveteArmory = kind() == OrderNpcKind.IVETE;
            boolean items = kind() == OrderNpcKind.AGATHA && choice == 1;
            if (items) offersForShop(0);
            long deadline = nextMissionRefresh;
            int nex = NexSystem.nex(player);
            boolean aaronSkills = kind() == OrderNpcKind.AARON && choice == 0;
            var discount = dev.espiral.arsenal.system.DailyQuests.discountState(player);
            int tier = iveteArmory ? NpcTrades.iveteWeaponTier(NexSystem.nex(player)) : 0;
            // Weapon offers belong to the buyer, including for NPCs with an older saved catalog.
            MerchantOffers catalog = aaronSkills ? NpcTrades.aaronSkills(discount.completed(), discount.allCompleted())
                    : items ? NpcTrades.rotatingItems(nex, deadline ^ getUUID().getLeastSignificantBits())
                    : iveteArmory ? (choice == 0 ? NpcTrades.protections(tier) : NpcTrades.iveteWeapons(tier))
                    : offersForShop(choice);
            NpcTradeSession session = new NpcTradeSession(player, catalog,
                    () -> isAlive() && player.isAlive() && player.level() == level()
                            && distanceToSqr(player) <= 64.0D
                            && (!items || (level().getGameTime() < deadline && NexSystem.nex(player) == nex))
                            && (!iveteArmory || tier == NpcTrades.iveteWeaponTier(NexSystem.nex(player)))
                            && (!aaronSkills || discount.equals(dev.espiral.arsenal.system.DailyQuests.discountState(player))),
                    offer -> notifySessionTrade(player, choice, offer), this::notifyTradeUpdated,
                    getNotifyTradeSound());
            applyPlayerCooldowns(player, choice, session.getOffers());
            session.openTradingScreen(player,
                    Component.translatable("menu.espiral_arsenal.npc_" + kind().id() + "_" + choice), 1);
            if (kind() == OrderNpcKind.AGATHA || kind() == OrderNpcKind.VERISSIMO)
                dev.espiral.arsenal.network.ModNetworking.syncNpcShopCycle(player, shopRefreshDeadline(choice));
        }
        return true;
    }

    /** Negative means this catalog is fixed. Positive values are authoritative world game ticks. */
    public long shopRefreshDeadline(int shop) {
        return kind() == OrderNpcKind.AGATHA
                || kind() == OrderNpcKind.VERISSIMO && shop == 1 ? nextMissionRefresh : -1L;
    }

    private void refreshMissionsIfNeeded() {
        if (level().getGameTime() >= nextMissionRefresh) {
            if (kind() == OrderNpcKind.VERISSIMO) shops[1] = null;
            if (kind() == OrderNpcKind.SAMUEL) shops[1] = null;
            if (kind() == OrderNpcKind.AGATHA) shops[0] = null;
        }
    }

    @Override
    public MerchantOffers getOffers() {
        return offersForShop(0);
    }

    private MerchantOffers offersForShop(int shop) {
        if (shops[shop] == null) {
            shops[shop] = NpcTrades.create(kind(), shop, random, samuelAlternateMaps);
            if (kind() == OrderNpcKind.VERISSIMO && shop == 1) {
                nextMissionRefresh = level().getGameTime() + MISSION_REFRESH_TICKS;
            } else if (kind() == OrderNpcKind.SAMUEL && shop == 1) {
                nextMissionRefresh = level().getGameTime() + MISSION_REFRESH_TICKS;
                samuelAlternateMaps = !samuelAlternateMaps;
            } else if (kind() == OrderNpcKind.AGATHA && shop == 0) {
                nextMissionRefresh = level().getGameTime() + MISSION_REFRESH_TICKS;
            }
        }
        return shops[shop];
    }

    private final Map<UUID, Map<String, Integer>> baristaPurchases = new HashMap<>();

    private void applyPlayerCooldowns(ServerPlayer player, int shop, MerchantOffers offers) {
        if (kind() == OrderNpcKind.IVETE_BARISTA && shop == 0) {
            Map<String, Integer> purchases = baristaPurchases.getOrDefault(player.getUUID(), Map.of());
            for (MerchantOffer offer : offers) {
                int used = purchases.getOrDefault(BuiltInRegistries.ITEM.getKey(offer.getResult().getItem()).toString(), 0);
                for (int i = offer.getUses(); i < Math.min(3, used); i++) offer.increaseUses();
            }
        }
        if (kind() == OrderNpcKind.AGATHA && shop == 0) {
            Map<String, Long> cooldowns = agathaRitualCooldowns.get(player.getUUID());
            if (cooldowns != null) {
                long now = level().getGameTime();
                for (MerchantOffer offer : offers) {
                    String itemId = BuiltInRegistries.ITEM.getKey(offer.getResult().getItem()).toString();
                    if (cooldowns.getOrDefault(itemId, 0L) > now) offer.setToOutOfStock();
                }
            }
        }
    }

    private void notifySessionTrade(ServerPlayer player, int shop, MerchantOffer offer) {
        super.notifyTrade(offer);
        if (kind() == OrderNpcKind.IVETE_BARISTA && shop == 0) {
            String id = BuiltInRegistries.ITEM.getKey(offer.getResult().getItem()).toString();
            baristaPurchases.computeIfAbsent(player.getUUID(), ignored -> new HashMap<>())
                    .merge(id, 1, (previous, added) -> Math.min(3, previous + added));
        }
        net.minecraft.advancements.CriteriaTriggers.TRADE.trigger(player, this, offer.getResult());
        if (kind() == OrderNpcKind.AGATHA && shop == 0
                && offer.getResult().getItem() instanceof RitualPaperItem) {
            String itemId = BuiltInRegistries.ITEM.getKey(offer.getResult().getItem()).toString();
            agathaRitualCooldowns.computeIfAbsent(player.getUUID(), ignored -> new HashMap<>())
                    .put(itemId, level().getGameTime() + MISSION_REFRESH_TICKS);
            offer.setToOutOfStock();
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        for (int index = 0; index < shops.length; index++) {
            if (shops[index] != null) tag.put("EspiralShop" + index, shops[index].createTag());
        }
        CompoundTag foodPurchases = new CompoundTag();
        for (var entry : baristaPurchases.entrySet()) {
            CompoundTag purchases = new CompoundTag();
            entry.getValue().forEach(purchases::putInt);
            foodPurchases.put(entry.getKey().toString(), purchases);
        }
        tag.put("EspiralBaristaPurchases", foodPurchases);
        tag.putInt("EspiralNpcShopVersion", SHOP_VERSION);
        tag.putLong("EspiralMissionRefresh", nextMissionRefresh);
        tag.putBoolean("EspiralSamuelAlternateMaps", samuelAlternateMaps);
        CompoundTag cooldowns = new CompoundTag();
        for (var entry : agathaRitualCooldowns.entrySet()) {
            CompoundTag playerCooldowns = new CompoundTag();
            for (var ritual : entry.getValue().entrySet()) playerCooldowns.putLong(ritual.getKey(), ritual.getValue());
            cooldowns.put(entry.getKey().toString(), playerCooldowns);
        }
        tag.put("EspiralAgathaRitualCooldowns", cooldowns);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // Saved NPCs from the 20-health version retain their attributes. Upgrade without healing on every reload.
        var maxHealth = getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null && maxHealth.getBaseValue() != MAX_HEALTH) {
            float healthFraction = getHealth() / getMaxHealth();
            maxHealth.setBaseValue(MAX_HEALTH);
            setHealth(Mth.clamp(healthFraction * getMaxHealth(), 0.0F, getMaxHealth()));
        }
        for (int index = 0; index < shops.length; index++) {
            shops[index] = tag.contains("EspiralShop" + index, 10)
                    ? new MerchantOffers(tag.getCompound("EspiralShop" + index)) : null;
        }
        if (kind() == OrderNpcKind.SAMUEL && shops[1] != null && tag.getInt("EspiralNpcShopVersion") < 13
                && shops[1].stream().noneMatch(offer -> offer.getResult().is(dev.espiral.arsenal.registry.ModItems.WALK_QUEST))) {
            NpcTrades.addWalkQuest(shops[1]);
        }
        nextMissionRefresh = tag.getLong("EspiralMissionRefresh");
        samuelAlternateMaps = tag.getBoolean("EspiralSamuelAlternateMaps");
        baristaPurchases.clear();
        CompoundTag foodPurchases = tag.getCompound("EspiralBaristaPurchases");
        for (String playerId : foodPurchases.getAllKeys()) {
            try {
                Map<String, Integer> purchases = new HashMap<>();
                CompoundTag saved = foodPurchases.getCompound(playerId);
                for (String item : saved.getAllKeys()) purchases.put(item, Mth.clamp(saved.getInt(item), 0, 3));
                baristaPurchases.put(UUID.fromString(playerId), purchases);
            } catch (IllegalArgumentException ignored) { }
        }
        if (kind() == OrderNpcKind.MARCELA && tag.getInt("EspiralNpcShopVersion") < 11)
            shops[0] = null;
        if (kind() == OrderNpcKind.IVETE_BARISTA && tag.getInt("EspiralNpcShopVersion") < 12)
            shops[0] = null;
        agathaRitualCooldowns.clear();
        CompoundTag cooldowns = tag.getCompound("EspiralAgathaRitualCooldowns");
        for (String playerId : cooldowns.getAllKeys()) {
            try {
                UUID uuid = UUID.fromString(playerId);
                CompoundTag playerCooldowns = cooldowns.getCompound(playerId);
                Map<String, Long> rituals = new HashMap<>();
                for (String ritual : playerCooldowns.getAllKeys()) {
                    if (playerCooldowns.contains(ritual, Tag.TAG_LONG))
                        rituals.put(ritual, playerCooldowns.getLong(ritual));
                }
                agathaRitualCooldowns.put(uuid, rituals);
            } catch (IllegalArgumentException ignored) {
                // Ignore malformed cooldown data instead of breaking NPC loading.
            }
        }
        if (kind() == OrderNpcKind.VERISSIMO && tag.getInt("EspiralNpcShopVersion") < 4) {
            // Replace cached offers from the previous Missions/Supplies menu in existing worlds.
            shops[0] = null;
            shops[1] = null;
            nextMissionRefresh = 0L;
        }
        if (kind() == OrderNpcKind.AGATHA && tag.getInt("EspiralNpcShopVersion") < 5) {
            // Rebuild the item shop so old NPCs no longer offer the two removed helmets.
            shops[1] = null;
        }
        if (tag.getInt("EspiralNpcShopVersion") < 6) {
            if (kind() == OrderNpcKind.AGATHA) shops[0] = null;
            if (kind() == OrderNpcKind.VERISSIMO) shops[1] = null;
            nextMissionRefresh = 0L;
        }
        if (tag.getInt("EspiralNpcShopVersion") < 7
                && (kind() == OrderNpcKind.IVETE || kind() == OrderNpcKind.IVETE_BARISTA)) {
            shops[0] = null;
        }
        if (tag.getInt("EspiralNpcShopVersion") < 8) {
            if (kind() == OrderNpcKind.IVETE) shops[1] = null;
            if (kind() == OrderNpcKind.IVETE_BARISTA) shops[0] = null;
        }
        if (tag.getInt("EspiralNpcShopVersion") < 9) {
            // Discard cached catalogs that may contain the removed ritual.
            if (kind() == OrderNpcKind.AGATHA) shops[0] = null;
            if (kind() == OrderNpcKind.VERISSIMO) shops[1] = null;
            if (kind() == OrderNpcKind.AGATHA || kind() == OrderNpcKind.VERISSIMO)
                nextMissionRefresh = 0L;
        }
        setNoAi(true);
        setNoGravity(true);
        setPersistenceRequired();
        setCanPickUpLoot(false);
    }
}
