package dev.espiral.arsenal.client;

/*
 * Ponto de entrada do cliente. Registra renderizadores, teclas e elementos do HUD.
 * Telas e animações apresentam o estado recebido pelos pacotes de ModNetworking.
 */

import dev.espiral.arsenal.client.firearm.FirearmAnimations;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.espiral.arsenal.menu.UpgradeBenchMenu;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.item.CommonFirearmItem;
import dev.espiral.arsenal.item.FirearmController;
import dev.espiral.arsenal.item.WeaponAbility;
import dev.espiral.arsenal.item.GauntletController;
import dev.espiral.arsenal.item.CasacoXItem;
import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.registry.ModBlockEntities;
import dev.espiral.arsenal.registry.ModParticles;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.CurseType;
import dev.espiral.arsenal.system.ArmorCurseSystem;
import dev.espiral.arsenal.system.NexClass;
import dev.espiral.arsenal.system.DamageCalculator;
import dev.espiral.arsenal.system.ModificationType;
import dev.espiral.arsenal.system.RitualDefinition;
import dev.espiral.arsenal.system.SkillDefinition;
import dev.espiral.arsenal.system.WeaponData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import dev.espiral.arsenal.registry.VigiliaWood;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.FoliageColor;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import org.joml.Vector3f;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class EspiralArsenalClient implements ClientModInitializer {
    private static int clientNex;
    private static NexClass clientNexClass;

    private static final boolean BETTER_COMBAT_LOADED = FabricLoader.getInstance().isModLoaded("bettercombat");
    private static float ademarRenderSwingProgress = -1.0F;
    private static final ResourceLocation EFFORT_BAR = EspiralArsenal.id("textures/gui/effort_bar.png");
    private static final ResourceLocation HATRED_OVERLAY = EspiralArsenal.id("textures/gui/odio_incontrolavel.png");
    private static final ResourceLocation COLOSSO_OVERLAY = EspiralArsenal.id("textures/gui/colosso_misc.png");
    private static final ResourceLocation LABIRINTO_OVERLAY = EspiralArsenal.id("textures/gui/labirinto_misc.png");
    private static final ResourceLocation FAIXAS_FANTASMA_OVERLAY = EspiralArsenal.id("textures/gui/faixas_fantasma_misc.png");
    private static final ResourceLocation MUTILADOR_NOTURNO_OVERLAY = EspiralArsenal.id("textures/gui/mutilador_noturno_misc.png");
    private static final ResourceLocation CASACO_X_OVERLAY = EspiralArsenal.id("textures/gui/casaco_x_capuz_misc.png");
    private static final ResourceLocation SNIPER_SCOPE = EspiralArsenal.id("textures/gui/sniper_scope.png");
    private static final ResourceLocation KEMI_SCOPE = EspiralArsenal.id("textures/gui/kemi_scope.png");
    private static final ResourceLocation CATEGORY_ICON = statIcon("categoria");
    private static final ResourceLocation DAMAGE_TYPE_ICON = statIcon("tipo_de_dano");
    private static final ResourceLocation DAMAGE_ICON = statIcon("dano");
    private static final ResourceLocation ATTACK_SPEED_ICON = statIcon("velocidade_ataque");
    private static final ResourceLocation RANGE_ICON = statIcon("alcance");
    private static boolean powderReloadHeld;
    private static final ResourceLocation RELOAD_ICON = statIcon("recarga");
    private static final ResourceLocation CRITICAL_ICON = statIcon("chance_critica");
    private static final Pattern STAT_NUMBER = Pattern.compile("\\d+(?:[,.]\\d+)?");
    private static final int WEAPON_PANEL_HEIGHT = 60;
    private static final float WEAPON_HUD_SCALE = 1.0F;
    private static int weaponHudMode;
    private static boolean weaponHudChordWasDown;
    private static boolean ritualWheelWasOpen;
    private static int ritualWheelHoverIndex = -1;
    private static int bestialLockedSlot = -1;
    private static final int BESTIAL_RELEASE_TICKS = 100;
    private static final int BESTIAL_RESTRAIN_TICKS = 200;
    private static int bestialTransformTicks;
    private static boolean bestialTransformSent;
    private static boolean bestialChannelSent;
    private static boolean hatredActive;
    private static boolean commonFirearmAttackWasDown;
    private static float pendingRecoilPitch;
    private static float pendingRecoilYaw;
    private static float appliedRecoilPitch;
    private static float appliedRecoilYaw;
    private static final KeyMapping ACTIVATE_SKILL = new KeyMapping(
            "key.espiral_arsenal.activate_skill",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_X,
            "category.espiral_arsenal"
    );
    private static final KeyMapping CYCLE_RITUAL = new KeyMapping(
            "key.espiral_arsenal.cycle_ritual", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_ALT, "category.espiral_arsenal");
    private static final KeyMapping CAST_RITUAL = new KeyMapping(
            "key.espiral_arsenal.cast_ritual", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V, "category.espiral_arsenal");
    private static final KeyMapping RELOAD_GUN = new KeyMapping(
            "key.espiral_arsenal.reload_gun", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R, "category.espiral_arsenal");
    private static final KeyMapping TOGGLE_NEX_HUD = new KeyMapping(
            "key.espiral_arsenal.toggle_nex_hud", InputConstants.Type.KEYSYM,
            InputConstants.UNKNOWN.getValue(), "category.espiral_arsenal");
    private static final KeyMapping TOGGLE_WEAPON_HUD = new KeyMapping(
            "key.espiral_arsenal.toggle_weapon_hud", InputConstants.Type.KEYSYM,
            InputConstants.UNKNOWN.getValue(), "category.espiral_arsenal");

    @Override
    public void onInitializeClient() {
        EquipmentIcons.register();
        dev.espiral.arsenal.block.Gasoline.register();
        net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry.INSTANCE.register(
                dev.espiral.arsenal.block.Gasoline.STILL, dev.espiral.arsenal.block.Gasoline.FLOW,
                net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler.coloredWater(0xFFD947));
        net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putFluids(
                net.minecraft.client.renderer.RenderType.translucent(),
                dev.espiral.arsenal.block.Gasoline.STILL, dev.espiral.arsenal.block.Gasoline.FLOW);
        net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(
                dev.espiral.arsenal.block.Gasoline.FLAME,net.minecraft.client.renderer.RenderType.cutout());
        ParticleFactoryRegistry.getInstance().register(ModParticles.GRENADE_SMOKE, AuthoredEffectParticle::grenade);
        ParticleFactoryRegistry.getInstance().register(ModParticles.POISON_SMOKE, AuthoredEffectParticle::grenade);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.GRENADE,
                ctx -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<dev.espiral.arsenal.entity.GrenadeProjectile>(ctx) {
                    @Override public boolean shouldRender(dev.espiral.arsenal.entity.GrenadeProjectile grenade,
                            net.minecraft.client.renderer.culling.Frustum camera, double x, double y, double z) {
                        return !grenade.isInvisible() && super.shouldRender(grenade, camera, x, y, z);
                    }
                });
        ProgressFeedback.register();
        CampaignScreen.register();
        ItemProperties.register(ModItems.GANJA, EspiralArsenal.id("aceso"),
                (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1F : 0F);
        ItemProperties.register(ModItems.SEVERED_FINGER, EspiralArsenal.id("elemento"), (stack, level, entity, seed) -> {
            var ritual = dev.espiral.arsenal.system.WeaponData.itemRitual(stack);
            return ritual == null ? 0 : (ritual.element().ordinal() + 1) / 8.0F;
        });
        for (var ammo : java.util.List.of(ModItems.SHORT_AMMO, ModItems.LONG_AMMO, ModItems.SHELL)) {
            ItemProperties.register(ammo, EspiralArsenal.id("municao_modificada"), (stack, level, entity, seed) -> {
                var modification = dev.espiral.arsenal.item.AmmoModification.get(stack);
                return modification == null ? 0 : (modification.ordinal() + 1) / 16F;
            });
        }
        ClientNpcShopCycle.register();
        MeshModelLoader.register();
        for (var bag : ModItems.RITUAL_COMPONENT_BAGS.values()) {
            ItemProperties.register(bag, EspiralArsenal.id("empty"),
                    (stack, level, entity, seed) -> bag.isDepleted(stack) ? 1.0F : 0.0F);
        }
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (type == EntityType.PLAYER && renderer instanceof PlayerRenderer playerRenderer) {
                helper.register(new BloodArmorRenderLayer(playerRenderer));
            }
        });
        GuidedBlockOutlineRenderer.register();
        OreVisionRenderer.register();
        PurgatorySymbolRenderer.register();
        ClientAmmoProjectiles.register();
        FirearmAnimations.register();
        RitualPlayerAnimations.register();
        BlockEntityRenderers.register(ModBlockEntities.CURSE_BENCH, ctx -> (bench, tick, pose, buffers, light, overlay) -> {
            var facing = bench.getBlockState().getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
            pose.pushPose();
            pose.translate(.5,0,.5);
            pose.mulPose(Axis.YP.rotationDegrees(180-facing.toYRot()));
            for (int i=0; i<bench.items.getContainerSize(); i++) {
                var stack = bench.items.getItem(i);
                if (stack.isEmpty()) continue;
                pose.pushPose();
                boolean equipment = i == UpgradeBenchMenu.WEAPON_SLOT;
                if (equipment) {
                    // Match the hotbar icon, facing the player standing in front of the bench.
                    pose.translate(0, 1.025, -.125);
                    pose.mulPose(Axis.XP.rotationDegrees(90));
                    pose.mulPose(Axis.YP.rotationDegrees(180));
                    pose.scale(.74F, .74F, .035F);
                } else {
                    boolean flask = i == UpgradeBenchMenu.FLASK_SLOT;
                    pose.translate(flask ? -.66 : .66, flask ? 1.63 : 1.04, flask ? .25 : -.125);
                    if (!flask) pose.mulPose(Axis.XP.rotationDegrees(90));
                    pose.scale(.5F, .5F, .5F);
                }
                Minecraft.getInstance().getItemRenderer().renderStatic(stack, equipment ? ItemDisplayContext.GUI : ItemDisplayContext.FIXED,
                        light,overlay,pose,buffers,bench.getLevel(),0);
                pose.popPose();
            }
            pose.popPose();
        });
        BlockEntityRenderers.register(ModBlockEntities.REWARD_CHEST, RewardChestRenderer::new);
        ParticleFactoryRegistry.getInstance().register(ModParticles.DEATH_SMOKE, AuthoredEffectParticle::deathSmoke);
        ParticleFactoryRegistry.getInstance().register(ModParticles.LONG_AMMO_MUZZLE, AuthoredEffectParticle::longMuzzle);
        ParticleFactoryRegistry.getInstance().register(ModParticles.SHORT_AMMO_MUZZLE, AuthoredEffectParticle::shortMuzzle);
        ParticleFactoryRegistry.getInstance().register(ModParticles.X_MARK, AnimatedGlyphParticle::xMark);
        ParticleFactoryRegistry.getInstance().register(ModParticles.ENERGY_RAY, AuthoredEffectParticle::energyRay);
        ParticleFactoryRegistry.getInstance().register(ModParticles.BLOOD_LANCE_SPIKE,
                BloodLanceSpikeParticle::provider);
        ParticleFactoryRegistry.getInstance().register(ModParticles.MIND_SOUL,
                MindSoulParticle::provider);
        ParticleFactoryRegistry.getInstance().register(ModParticles.MEMBRANE_MIST,
                MembraneMistParticle::provider);
        ParticleFactoryRegistry.getInstance().register(ModParticles.PROTECTIVE_FLAME_SIGIL,
                ProtectiveFlameSigilParticle::provider);
        ItemProperties.register(ModItems.ADEMAR, EspiralArsenal.id("ademar_animation"),
                EspiralArsenalClient::ademarAnimationFrame);
        ItemProperties.register(ModItems.BUSSOLA_DA_ORDEM, new ResourceLocation("minecraft", "angle"),
                new net.minecraft.client.renderer.item.CompassItemPropertyFunction((level, stack, entity) ->
                        stack.hasTag() ? net.minecraft.world.item.CompassItem.getLodestonePosition(stack.getTag()) : null));
        ItemProperties.register(ModItems.SKATE, EspiralArsenal.id("blocking"),
                (stack, level, entity, seed) -> entity != null && entity.isUsingItem()
                        && entity.getUseItem() == stack ? 1.0F : 0.0F);
        ItemProperties.register(ModItems.SNIPER, EspiralArsenal.id("cobra_model"),
                (stack, level, entity, seed) -> {
                    if (!stack.hasCustomHoverName()) return 0.0F;
                    String name = stack.getHoverName().getString().trim().toLowerCase(Locale.ROOT);
                    return name.equals("cobra") || name.equals("carrack 300") ? 1.0F : 0.0F;
                });
        MenuScreens.register(dev.espiral.arsenal.registry.ModMenus.RITUAL_LIBRARY, RitualLibraryScreen::new);
        MenuScreens.register(dev.espiral.arsenal.registry.ModMenus.SKILL_LOADOUT, SkillLoadoutScreen::new);
        MenuScreens.register(dev.espiral.arsenal.registry.ModMenus.NPC_DIALOGUE, NpcDialogueScreen::new);
        MenuScreens.register(dev.espiral.arsenal.registry.ModMenus.MODIFICATION_BENCH, UpgradeBenchScreen::new);
        MenuScreens.register(dev.espiral.arsenal.registry.ModMenus.MELEE_MODIFICATION_BENCH, UpgradeBenchScreen::new);
        MenuScreens.register(dev.espiral.arsenal.registry.ModMenus.CURSE_BENCH, UpgradeBenchScreen::new);
        KeyBindingHelper.registerKeyBinding(ACTIVATE_SKILL);
        KeyBindingHelper.registerKeyBinding(CYCLE_RITUAL);
        KeyBindingHelper.registerKeyBinding(CAST_RITUAL);
        KeyBindingHelper.registerKeyBinding(RELOAD_GUN);
        KeyBindingHelper.registerKeyBinding(TOGGLE_NEX_HUD);
        KeyBindingHelper.registerKeyBinding(TOGGLE_WEAPON_HUD);
        AimCrosshair.register();

        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (client.player == null || !client.player.getMainHandItem().is(ModItems.BESTIAL_DESCONTROLADA)) {
                return;
            }
            while (client.options.keySwapOffhand.consumeClick()) {                                     }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientMembraneState.tick(client);
            if (client.player == null || !client.player.isAlive()) ClientNexHud.clear();
            if (client.player == null) {
                hatredActive = false;
                ClientSkillState.update(java.util.List.of());
                ClientRitualState.clear();
            }
            RitualParticleRenderer.tick(client.level);
            AnarchicFlames.tick(client);
            applyCameraRecoil(client);
            keepBestialSelected(client);
            GauntletClientController.tick(client);
            tickBestialTransformation(client);
            tickCommonFirearmInput(client);
            while (ACTIVATE_SKILL.consumeClick()) {
                if (client.player != null && (bestialHeld(client).isEmpty()
                        || (client.player.isShiftKeyDown() && client.player.getItemBySlot(EquipmentSlot.CHEST)
                        .is(ModItems.CASACO_X)))) {
                    ClientPlayNetworking.send(ModNetworking.ACTIVATE_SKILL, PacketByteBufs.empty());
                }
            }
            while (CYCLE_RITUAL.consumeClick()) {                                                            }
            handleRitualSelection(client);
            while (CAST_RITUAL.consumeClick()) {
                if (client.player != null) ClientPlayNetworking.send(ModNetworking.CAST_RITUAL, PacketByteBufs.empty());
            }
            while (RELOAD_GUN.consumeClick()) {
                if (client.player != null
                        && client.player.getMainHandItem().getItem() instanceof CommonFirearmItem) {
                    ClientPlayNetworking.send(ModNetworking.RELOAD_GUN, PacketByteBufs.empty());
                }
            }
            if (client.getConnection() == null) powderReloadHeld = false;
            boolean loadingPowder = client.player != null && client.screen == null && RELOAD_GUN.isDown()
                    && client.player.getMainHandItem().getItem() instanceof dev.espiral.arsenal.item.BateBuchaItem;
            if (client.getConnection() != null && (loadingPowder != powderReloadHeld || loadingPowder && client.player.tickCount % 5 == 0)) {
                var input = PacketByteBufs.create();
                input.writeBoolean(loadingPowder);
                ClientPlayNetworking.send(ModNetworking.POWDER_RELOAD_INPUT, input);
                powderReloadHeld = loadingPowder;
            }
            long window = client.getWindow().getWindow();
            while (TOGGLE_NEX_HUD.consumeClick()) {
                if (client.player != null && client.screen == null) ClientNexHud.togglePinned(clientNex);
            }
            while (TOGGLE_WEAPON_HUD.consumeClick()) {
                if (client.player != null && client.screen == null) weaponHudMode = weaponHudMode == 2 ? 0 : 2;
            }
            boolean control = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_CONTROL)
                    || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_CONTROL);
            boolean enter = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_ENTER)
                    || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_KP_ENTER);
            // Keep the legacy chord until a replacement shortcut is assigned, without double toggles.
            boolean hudChordDown = TOGGLE_WEAPON_HUD.isUnbound() && client.screen == null && control && enter;
            if (hudChordDown && !weaponHudChordWasDown) {
                weaponHudMode = (weaponHudMode + 1) % 3;
            }
            weaponHudChordWasDown = hudChordDown;
        });

        net.minecraft.client.gui.screens.MenuScreens.register(dev.espiral.arsenal.menu.BackpackMenu.TYPE, BackpackScreen::new);
        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SYNC_EFFORT,
                (client, handler, buffer, responseSender) -> {
                    int current = buffer.readVarInt();
                    int maximum = buffer.readVarInt();
                    client.execute(() -> ClientEffortState.update(current, maximum));
                });

        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SYNC_NEX,
                (client, handler, buffer, responseSender) -> {
                    int nex = buffer.readVarInt();
                    NexClass playerClass = NexClass.byId(buffer.readUtf());
                    ElementType affinity = buffer.isReadable() ? ElementType.findById(buffer.readUtf(32)) : null;
                    client.execute(() -> {
                        ProgressFeedback.nex(nex);
                        clientNex = Mth.clamp(nex, 0, 99);
                        ClientNexHud.update(clientNex);
                        clientNexClass = playerClass;
                        ClientAffinityHearts.update(affinity);
                    });
                });
        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SHOW_NEX_HUD,
                (client, handler, buffer, responseSender) -> {
                    int nex = buffer.readVarInt();
                    client.execute(() -> {
                        ProgressFeedback.nex(nex);
                        clientNex = Mth.clamp(nex, 0, 99);
                        ClientNexHud.show(clientNex);
                    });
                });
        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SYNC_POWERS,
                (client, handler, buffer, responseSender) -> {
                    int count = buffer.readVarInt();
                    java.util.Set<String> powers = new java.util.HashSet<>();
                    for (int i = 0; i < count; i++) powers.add(buffer.readUtf(64));
                    java.util.List<String> permanentSkills = new java.util.ArrayList<>();
                    int skillCount = buffer.isReadable() ? buffer.readVarInt() : 0;
                    for (int i = 0; i < skillCount; i++) permanentSkills.add(buffer.readUtf(64));
                    client.execute(() -> {
                        ProgressFeedback.powers(powers);
                        ClientPowerState.update(powers);
                        ClientSkillState.updatePermanent(permanentSkills);
                    });
                });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            clientNex = 0;
            clientNexClass = null;
            ClientAffinityHearts.update(null);
            ClientNexHud.clear();
            ClientPowerState.clear();
            ProgressFeedback.clear();
            ClientSkillState.updatePermanent(java.util.List.of());
        });

        WalkQuestScreen.register();

        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.OPEN_NEX_CLASS_SELECTION,
                (client, handler, buffer, responseSender) ->
                        client.execute(() -> client.setScreen(new NexClassSelectionScreen())));

        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.OPEN_NEX_AFFINITY_SELECTION,
                (client, handler, buffer, responseSender) -> {
                    int points = buffer.readVarInt();
                    boolean affinityAvailable = buffer.readBoolean();
                    java.util.Set<String> powers = new java.util.HashSet<>();
                    java.util.Set<String> skills = new java.util.HashSet<>();
                    int count = buffer.readVarInt();
                    for (int i = 0; i < count && i < 64; i++) powers.add(buffer.readUtf(64));
                    count = buffer.readVarInt();
                    for (int i = 0; i < count && i < 64; i++) skills.add(buffer.readUtf(64));
                    int nextPointNex = buffer.isReadable() ? buffer.readVarInt()
                            : dev.espiral.arsenal.system.TranscendProgress.nextPointNex(clientNex);
                    client.execute(() -> client.setScreen(new NexTranscendScreen(
                            points, affinityAvailable, powers, skills, nextPointNex)));
                });

        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.MEMBRANE_STAGE,
                (client, handler, buffer, responseSender) -> {
                    int stage = buffer.readUnsignedByte();
                    var zones = new java.util.ArrayList<ClientMembraneState.MistZone>();
                    if (buffer.isReadable()) {
                        int count = buffer.readVarInt();
                        for (int index = 0; index < count; index++) {
                            var center = new net.minecraft.world.phys.Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
                            float radius = buffer.readFloat();
                            int zoneStage = buffer.readUnsignedByte();
                            if (index < 32) zones.add(new ClientMembraneState.MistZone(center, radius, zoneStage));
                        }
                    }
                    client.execute(() -> { ClientMembraneState.update(stage); ClientMembraneState.setZones(zones); });
                });

        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SYNC_RITUALS,
                (client, handler, buffer, responseSender) -> {
                    int declaredSize = buffer.readVarInt();
                    java.util.List<String> rituals = new java.util.ArrayList<>(Math.min(declaredSize, 64));
                    java.util.List<String> costs = new java.util.ArrayList<>(Math.min(declaredSize, 64));
                    for (int index = 0; index < declaredSize; index++) {
                        String id = buffer.readUtf(64);
                        String cost = buffer.readUtf(16);
                        if (index < 64) {
                            rituals.add(id);
                            costs.add(cost);
                        }
                    }
                    int selected = buffer.readVarInt();
                    int skillCount = Math.min(64, buffer.readVarInt());
                    java.util.List<String> skills = new java.util.ArrayList<>(skillCount);
                    for (int index = 0; index < skillCount; index++) skills.add(buffer.readUtf(64));
                    int skillSlots = Mth.clamp(buffer.readVarInt(), 2, 8);
                    boolean whisperZone = buffer.readBoolean();
                    boolean otherSideStrength = buffer.readBoolean();
                    java.util.List<dev.espiral.arsenal.system.RitualVersion> versions = new java.util.ArrayList<>();
                    if (buffer.isReadable()) {
                        int versionCount = buffer.readVarInt();
                        for (int index = 0; index < versionCount; index++) {
                            var version = buffer.readEnum(dev.espiral.arsenal.system.RitualVersion.class);
                            if (index < 64) versions.add(version);
                        }
                    }
                    java.util.List<Float> bonuses = new java.util.ArrayList<>();
                    java.util.List<Float> weaponBonuses = new java.util.ArrayList<>();
                    if (buffer.isReadable()) {
                        int count = buffer.readVarInt();
                        for (int index = 0; index < count; index++) {
                            float damage = buffer.readFloat();
                            float weapon = buffer.readFloat();
                            if (index < 64) { bonuses.add(damage); weaponBonuses.add(weapon); }
                        }
                    }
                    client.execute(() -> {
                        ClientRitualState.update(rituals, costs, versions, selected, whisperZone, otherSideStrength);
                        ClientRitualState.updateDamage(bonuses, weaponBonuses);
                        ClientSkillState.update(skills, skillSlots);
                    });
                });

        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SYNC_COUNTER_ATTACK,
                (client, handler, buffer, responseSender) -> {
                    boolean ready = buffer.readBoolean();
                    client.execute(() -> ClientSkillState.setCounterAttackReady(ready));
                });

        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.CAMERA_RECOIL,
                (client, handler, buffer, responseSender) -> {
                    float pitch = buffer.readFloat();
                    float yaw = buffer.readFloat();
                    client.execute(() -> queueCameraRecoil(pitch, yaw));
                });

        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.HATRED_STATE,
                (client, handler, buffer, responseSender) -> {
                    boolean active = buffer.readBoolean();
                    client.execute(() -> hatredActive = active);
                });

        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.RITUAL_VISUAL,
                (client, handler, buffer, responseSender) -> {
                    String ritualId = buffer.readUtf(64);
                    Vec3 source = readVec3(buffer);
                    Vec3 center = readVec3(buffer);
                    int targetCount = Math.min(8, buffer.readVarInt());
                    java.util.List<Vec3> targets = new java.util.ArrayList<>(targetCount);
                    for (int index = 0; index < targetCount; index++) targets.add(readVec3(buffer));
                    client.execute(() -> {
                        if (client.level != null) RitualParticleRenderer.spawn(
                                client.level, ritualId, source, center, java.util.List.copyOf(targets));
                    });
                });

        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.PURGATORY_SYMBOL,
                (client, handler, buffer, responseSender) -> {
                    Vec3 center = readVec3(buffer);
                    int duration = buffer.readVarInt();
                    client.execute(() -> {
                        if (client.level != null) PurgatorySymbolRenderer.show(client.level, center, duration);
                    });
                });

        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.ENTITY_GLOW,
                (client, handler, buffer, responseSender) -> {
                    int duration = buffer.readVarInt();
                    int declaredCount = buffer.readVarInt();
                    java.util.List<Integer> entityIds = new java.util.ArrayList<>(Math.min(32, declaredCount));
                    for (int index = 0; index < declaredCount; index++) {
                        int entityId = buffer.readVarInt();
                        if (index < 32) entityIds.add(entityId);
                    }
                    client.execute(() -> {
                        if (client.level != null) {
                            RitualParticleRenderer.markGlowing(client.level, entityIds, duration);
                        }
                    });
                });

        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.GUIDED_BLOCKS,
                (client, handler, buffer, responseSender) -> {
                    int duration = buffer.readVarInt();
                    int count = buffer.readVarInt();
                    java.util.List<net.minecraft.core.BlockPos> positions = new java.util.ArrayList<>(
                            Math.min(count, 4096));
                    for (int index = 0; index < count; index++) {
                        var pos = buffer.readBlockPos();
                        if (index < 4096) positions.add(pos);
                    }
                    client.execute(() -> {
                        if (client.level != null) GuidedBlockOutlineRenderer.mark(
                                client.level, positions, duration);
                    });
                });

        HudRenderCallback.EVENT.register(EspiralArsenalClient::renderHud);
        for (var block : ModBlocks.RITUAL_CATALYST_FLOORS.values())
            BlockRenderLayerMap.INSTANCE.putBlock(block, RenderType.cutout());
        for (var block : ModBlocks.RITUAL_CATALYST_WALLS.values())
            BlockRenderLayerMap.INSTANCE.putBlock(block, RenderType.cutout());
        for (var block : ModBlocks.MEMBRANE_THINNERS)
            BlockRenderLayerMap.INSTANCE.putBlock(block, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutoutMipped(), VigiliaWood.LEAVES, VigiliaWood.ROOTS);
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), VigiliaWood.SAPLING, VigiliaWood.DOOR, VigiliaWood.TRAPDOOR);
        ColorProviderRegistry.BLOCK.register((state, world, pos, tint) -> world == null || pos == null
                ? FoliageColor.getDefaultColor() : BiomeColors.getAverageFoliageColor(world, pos), VigiliaWood.LEAVES);
        ColorProviderRegistry.ITEM.register((stack, tint) -> FoliageColor.getMangroveColor(), VigiliaWood.LEAVES);
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), ModBlocks.PEANUT_CROP, ModBlocks.GANJA_CROP);
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CAFES_PIZZERIA_BENCH, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(),
                ModBlocks.TRAINING_BENCH, ModBlocks.RITUAL_BENCH,
                ModBlocks.MODIFICATION_BENCH, ModBlocks.MELEE_MODIFICATION_BENCH, ModBlocks.CURSE_BENCH, ModBlocks.CUP,
                ModBlocks.ARCADE_LEGUMES_VS_ESQUELETOS, ModBlocks.ARCADE_TETRIS,
                ModBlocks.ARCADE_JAMES_BONES, ModBlocks.ARCADE_SOCOS_FURIOSOS,
                ModBlocks.REWARD_CHEST_BLOOD, ModBlocks.REWARD_CHEST_DEATH,
                ModBlocks.REWARD_CHEST_ENERGY, ModBlocks.REWARD_CHEST_KNOWLEDGE,
                ModBlocks.DOCUMENTO_SANATORIO, ModBlocks.DOCUMENTO_CARNICAL,
                ModBlocks.PROTECTIVE_FLAME, ModBlocks.CONSUMING_FLAME, ModBlocks.PROTECTIVE_TORCH, ModBlocks.WALL_PROTECTIVE_TORCH,
                ModBlocks.MONITOR, ModBlocks.MUD_WEB, ModBlocks.ARACNASITA_TOTEM);
        ArmorRenderer.register((matrices, vertexConsumers, stack, entity, slot, light, contextModel) -> {
            if (slot != EquipmentSlot.HEAD
                    || (stack.is(ModItems.FAIXAS_FANTASMA) && entity.isShiftKeyDown())) {
                return;
            }

            HumanoidModel<?> humanoidModel = contextModel;
            matrices.pushPose();
            humanoidModel.head.translateAndRotate(matrices);
            ItemStack rendered = stack;
            if (stack.is(ModItems.FAIXAS_FANTASMA)) {
                rendered = stack.copy();
                rendered.getOrCreateTag().putInt("CustomModelData", 1);
            }
            Minecraft.getInstance().getItemRenderer().renderStatic(rendered, ItemDisplayContext.HEAD, light,
                    OverlayTexture.NO_OVERLAY, matrices, vertexConsumers, entity.level(), entity.getId());
            matrices.popPose();
        }, ModItems.COLOSSO, ModItems.LABIRINTO, ModItems.FAIXAS_FANTASMA,
                ModItems.MUTILADOR_NOTURNO, ModBlocks.BUFFALO_SKULL.asItem());
        ArmorRenderer.register(new CasacoXArmorRenderer(), ModItems.CASACO_X);

        CorruptedVillagerRenderer.register();
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.AGUIAR_PROJECTILE,
                AguiarProjectileRenderer::new);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.AGATHA, context -> new OrderNpcRenderer(context, true));
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.IVETE, context -> new OrderNpcRenderer(context, true));
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.IVETE_BARISTA, context -> new OrderNpcRenderer(context, true));
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.VERISSIMO, context -> new OrderNpcRenderer(context, false));
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.MARCELA, context -> new OrderNpcRenderer(context, true));
        ColorProviderRegistry.ITEM.register((stack, index) -> AaronOutfitRenderer.clothingColor(stack),
                dev.espiral.arsenal.item.Protection.CALCA_CARGO.item());
        ArmorRenderer.register(new AaronOutfitRenderer(), ModItems.AARON_OUTFIT);
        ModItems.PROTECTIONS.forEach((p, item) -> ArmorRenderer.register(new AaronOutfitRenderer(p.id()), item));
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.AARON, context -> new OrderNpcRenderer(context, false, true));
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.SAMUEL, context -> new OrderNpcRenderer(context, false));
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.PACOCA_VENDOR, PacocaVendorRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(BloodZombieRenderer.LAYER, BloodZombieModel::createBodyLayer);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.BLOOD_ZOMBIE,
                BloodZombieRenderer::new);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.SPINY_BLOOD_ZOMBIE,
                BloodZombieRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(BestialBloodZombieRenderer.LAYER,
                BestialBloodZombieModel::createBodyLayer);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.BESTIAL_BLOOD_ZOMBIE,
                BestialBloodZombieRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(AnarchicRenderer.LAYER, AnarchicModel::createBodyLayer);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.ANARCHIC,
                AnarchicRenderer::new);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.UNCONTROLLED_ANARCHIC,
                AnarchicRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(AberradoRenderer.LAYER, AberradoModel::createBodyLayer);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.ABERRADO,
                AberradoRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(AfogadoRenderer.STANDING, () -> AfogadoModel.createBodyLayer(false));
        EntityModelLayerRegistry.registerModelLayer(AfogadoRenderer.CRAWLING, () -> AfogadoModel.createBodyLayer(true));
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.AFOGADO,
                context -> new AfogadoRenderer(context, false));
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.CRAWLING_AFOGADO,
                context -> new AfogadoRenderer(context, true));
        EntityModelLayerRegistry.registerModelLayer(QuibungoRenderer.LAYER, QuibungoModel::createBodyLayer);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.QUIBUNGO,
                QuibungoRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(ShadowCrawlerRenderer.LAYER, ShadowCrawlerModel::createBodyLayer);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.SHADOW_CRAWLER,
                ShadowCrawlerRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(AracnasitaRenderer.LAYER, AracnasitaModel::createBodyLayer);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.ARACNASITA,
                AracnasitaRenderer::new);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.ARACNASITA_HURTBOX,
                net.minecraft.client.renderer.entity.NoopRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(CarnicalRenderer.LAYER, CarnicalModel::createBodyLayer);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.CARNICAL_HEAD,
                net.minecraft.client.renderer.entity.NoopRenderer::new);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.CARNICAL,
                CarnicalRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(LurdeteEAninhaRenderer.LAYER,
                LurdeteEAninhaModel::createBodyLayer);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.LURDETE_E_ANINHA,
                LurdeteEAninhaRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(BuffalinRenderer.BUFFALIN_LAYER,
                BuffalinModel::createBuffalinLayer);
        EntityModelLayerRegistry.registerModelLayer(BuffalinRenderer.EWELIN_LAYER,
                BuffalinModel::createEwelinLayer);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.BUFFALIN,
                context -> new BuffalinRenderer(context, false));
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.EWELIN,
                context -> new BuffalinRenderer(context, true));
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.VAN_CHAIR_SEAT,
                net.minecraft.client.renderer.entity.NoopRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(SludgeSkeletonRenderer.LAYER,
                SludgeSkeletonModel::createBodyLayer);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.SLUDGE_SKELETON,
                SludgeSkeletonRenderer::new);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.ROOTED,
                SludgeSkeletonRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(ExistidoRenderer.LAYER,
                ExistidoModel::createBodyLayer);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.EXISTIDO,
                ExistidoRenderer::new);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.LEMBRADO,
                ExistidoRenderer::new);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.DESOVADA_SPIDER,
                DesovadaSpiderRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(DeadSludgeSkeletonRenderer.LAYER,
                DeadSludgeSkeletonModel::createBodyLayer);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.DEAD_SLUDGE_SKELETON,
                DeadSludgeSkeletonRenderer::new);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.DEAD_ROOTED,
                DeadSludgeSkeletonRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(MudTentacleRenderer.LAYER, MudTentacleModel::createBodyLayer);
        EntityRendererRegistry.register(dev.espiral.arsenal.registry.ModEntities.MUD_TENTACLE,
                MudTentacleRenderer::new);
    }

    private static float ademarAnimationFrame(ItemStack stack, ClientLevel level,
                                               LivingEntity entity, int seed) {
        if (entity == null) return 0.91F;
        boolean firstPerson = ademarRenderSwingProgress >= 0.0F;
        if (entity.isUsingItem() && entity.getUseItem().is(ModItems.ADEMAR)) {
            int elapsed = Math.max(0, stack.getUseDuration() - entity.getUseItemRemainingTicks());
            int frame = Math.floorMod((elapsed * 12) / 20, 12);
            return 0.41F + frame * 0.01F;
        }

        float attack = ademarRenderSwingProgress >= 0.0F
                ? ademarRenderSwingProgress
                : entity.getAttackAnim(0.0F);
        if (!BETTER_COMBAT_LOADED && attack > 0.001F) {
            int frame = Math.min(5, Mth.floor(Mth.clamp(attack, 0.0F, 1.0F) * 6.0F));
            return (firstPerson ? 0.31F : 0.21F) + frame * 0.01F;
        }

        long gameTime = level == null ? entity.tickCount : level.getGameTime();
        int frame = Math.floorMod(Mth.floor(gameTime * 8.0D / 17.5D), 8);
        return (firstPerson ? 0.11F : 0.01F) + frame * 0.01F;
    }

    public static void beginAdemarHandRender(float swingProgress) {
        ademarRenderSwingProgress = swingProgress;
    }

    public static void endAdemarHandRender() {
        ademarRenderSwingProgress = -1.0F;
    }

    private static void handleRitualSelection(Minecraft client) {
        boolean open = isRitualSelectorOpen();
        if (!open) {
            if (ritualWheelWasOpen && client.screen == null && client.player != null) {
                ClientRitualState.showSelectedHud();
                client.mouseHandler.grabMouse();
            }
            ritualWheelWasOpen = false;
            ritualWheelHoverIndex = -1;
            return;
        }

        if (!ritualWheelWasOpen) {
            ritualWheelWasOpen = true;
            ritualWheelHoverIndex = ClientRitualState.selected();
            client.mouseHandler.releaseMouse();
            GLFW.glfwSetCursorPos(client.getWindow().getWindow(),
                    client.getWindow().getScreenWidth() / 2.0D,
                    client.getWindow().getScreenHeight() / 2.0D);
        }

        var rituals = ClientRitualState.active();
        if (rituals.isEmpty()) return;
        double screenWidth = Math.max(1, client.getWindow().getScreenWidth());
        double screenHeight = Math.max(1, client.getWindow().getScreenHeight());
        double mouseX = client.mouseHandler.xpos() * client.getWindow().getGuiScaledWidth() / screenWidth;
        double mouseY = client.mouseHandler.ypos() * client.getWindow().getGuiScaledHeight() / screenHeight;
        var geometry = RitualWheelLayout.geometry(client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight());
        double dx = mouseX - geometry.centerX();
        double dy = mouseY - geometry.centerY();
        int hovered = RitualWheelLayout.hoveredIndex(rituals.size(), dx, dy);
        if (hovered < 0) return;
        if (hovered != ritualWheelHoverIndex) {
            ritualWheelHoverIndex = hovered;
            ClientRitualState.select(hovered);
            var buffer = PacketByteBufs.create();
            buffer.writeVarInt(hovered);
            ClientPlayNetworking.send(ModNetworking.SELECT_RITUAL, buffer);
        }
    }

    private static void tickCommonFirearmInput(Minecraft client) {
        if (client.player == null || client.screen != null || client.player.isSpectator()
                || !FirearmController.isFirearm(client.player.getMainHandItem())) {
            commonFirearmAttackWasDown = false;
            return;
        }

        boolean automatic = client.player.getMainHandItem().getItem() instanceof CommonFirearmItem firearm
                && firearm.automatic();
        boolean attackDown = client.options.keyAttack.isDown();
        if (attackDown && (!commonFirearmAttackWasDown || automatic)) {
            ClientPlayNetworking.send(ModNetworking.FIRE_GUN, PacketByteBufs.empty());
        }
        commonFirearmAttackWasDown = attackDown;
    }

    public static boolean isRitualSelectorOpen() {
        Minecraft client = Minecraft.getInstance();
        return client.player != null && client.screen == null && CYCLE_RITUAL.isDown();
    }

    public static boolean handleRitualScroll(double verticalAmount) {
        return isRitualSelectorOpen();
    }

    private static Vec3 readVec3(net.minecraft.network.FriendlyByteBuf buffer) {
        return new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
    }

    private static void queueCameraRecoil(float pitch, float yaw) {
        pendingRecoilPitch = Mth.clamp(pendingRecoilPitch + Math.max(0.0F, pitch), 0.0F, 16.0F);
        pendingRecoilYaw = Mth.clamp(pendingRecoilYaw + yaw, -5.0F, 5.0F);
    }

    private static void applyCameraRecoil(Minecraft client) {
        if (client.player == null) {
            pendingRecoilPitch = 0.0F;
            pendingRecoilYaw = 0.0F;
            appliedRecoilPitch = 0.0F;
            appliedRecoilYaw = 0.0F;
            return;
        }
        if (Math.abs(pendingRecoilPitch) < 0.001F && Math.abs(pendingRecoilYaw) < 0.001F
                && Math.abs(appliedRecoilPitch) < 0.001F && Math.abs(appliedRecoilYaw) < 0.001F) return;

        float pitchKick = pendingRecoilPitch * 0.68F;
        float yawKick = pendingRecoilYaw * 0.62F;
        pendingRecoilPitch -= pitchKick;
        pendingRecoilYaw -= yawKick;
        if (Math.abs(pendingRecoilPitch) < 0.001F) pendingRecoilPitch = 0.0F;
        if (Math.abs(pendingRecoilYaw) < 0.001F) pendingRecoilYaw = 0.0F;

        float pitchReturn = appliedRecoilPitch * 0.14F;
        float yawReturn = appliedRecoilYaw * 0.18F;
        float requestedPitchDelta = pitchKick - pitchReturn;
        float requestedYawDelta = yawKick - yawReturn;

        float oldPitch = client.player.getXRot();
        float newPitch = Mth.clamp(oldPitch - requestedPitchDelta, -90.0F, 90.0F);
        client.player.setXRot(newPitch);
        appliedRecoilPitch += oldPitch - newPitch;

        client.player.setYRot(client.player.getYRot() + requestedYawDelta);
        appliedRecoilYaw += requestedYawDelta;

        if (pendingRecoilPitch == 0.0F && Math.abs(appliedRecoilPitch) < 0.01F) {
            client.player.setXRot(Mth.clamp(client.player.getXRot() + appliedRecoilPitch, -90.0F, 90.0F));
            appliedRecoilPitch = 0.0F;
        }
        if (pendingRecoilYaw == 0.0F && Math.abs(appliedRecoilYaw) < 0.01F) {
            client.player.setYRot(client.player.getYRot() - appliedRecoilYaw);
            appliedRecoilYaw = 0.0F;
        }
    }

    private static void renderHud(GuiGraphics graphics, float tickDelta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || minecraft.player.isSpectator()
                || minecraft.screen instanceof NexClassSelectionScreen) {
            return;
        }

        CustomBossBars.render(graphics);
        CampaignScreen.hud(graphics,minecraft);
        renderHatredOverlay(graphics);
        int maximum = Math.max(1, ClientEffortState.maximum());
        int current = Mth.clamp(ClientEffortState.current(), 0, maximum);
        int width = 128;
        var bar = minecraft.player.hasEffect(dev.espiral.arsenal.registry.ModEffects.BROKEN)
                ? EspiralArsenal.id("textures/gui/alquebrado_bar.png") : EFFORT_BAR;
        if (current * 20L <= maximum) {
            boolean empty = current == 0;
            float opacity = (empty ? .775F : .375F) + .125F * Mth.sin((minecraft.player.tickCount + tickDelta) * .13F);
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            graphics.setColor(1, 1, 1, opacity);
            graphics.blit(EspiralArsenal.id(empty ? "textures/gui/insano.png" : "textures/gui/biruleibe.png"),
                    0, 0, graphics.guiWidth(), graphics.guiHeight(), 0, 0, 256, 144, 256, 144);
            graphics.setColor(1, 1, 1, 1);
            com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        }
        var flash = minecraft.player.getEffect(dev.espiral.arsenal.registry.ModEffects.FLASH);
        if (flash != null) graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(),
                (Math.min(255, flash.getDuration() * 9) << 24) | 0xffffff);
        int filled = Math.round(width * (current / (float) maximum));
        int x = Math.max(4, graphics.guiWidth() - width - 5);
        int y = graphics.guiHeight() - 20;

        graphics.blit(bar, x, y, 0.0F, 8.0F, width, 8, 128, 16);
        if (filled > 0) graphics.blit(bar, x, y, 0.0F, 0.0F, filled, 8, 128, 16);
        graphics.drawString(minecraft.font,
                Component.translatable("hud.espiral_arsenal.effort", current, maximum),
                x + 2, y - 10, 0xFFFFD75A, true);

        ClientNexHud.render(graphics, minecraft);

        renderWeaponStatus(graphics, minecraft);
        if (!isRitualSelectorOpen()) renderSelectedRitual(graphics, minecraft);
        renderBestialTransformation(graphics, minecraft);
        if (isRitualSelectorOpen()) renderRitualSelector(graphics, minecraft);
    }

    public static boolean isAimingSniper(Minecraft minecraft) {
        return sniperAimProgress(minecraft, minecraft.getFrameTime()) >= 0.98F;
    }

    public static float sniperAimProgress(Minecraft minecraft, float partial) {
        if (minecraft.player == null || !minecraft.options.getCameraType().isFirstPerson()) return 0;
        var held = minecraft.player.getMainHandItem();
        if (!held.is(ModItems.SNIPER) && !held.is(ModItems.KEMI)) return 0;
        return FirearmAnimations.aimProgress(minecraft.player, partial);
    }

    public static void renderHelmetOverlay(GuiGraphics graphics, Minecraft minecraft) {
        if (!minecraft.options.getCameraType().isFirstPerson()) return;
        ItemStack helmet = minecraft.player.getItemBySlot(EquipmentSlot.HEAD);
        ResourceLocation texture = CasacoXItem.isActive(minecraft.player.getItemBySlot(EquipmentSlot.CHEST))
                ? CASACO_X_OVERLAY
                : helmet.is(ModItems.LABIRINTO) ? LABIRINTO_OVERLAY
                : helmet.is(ModItems.COLOSSO) ? COLOSSO_OVERLAY
                : helmet.is(ModItems.FAIXAS_FANTASMA) ? FAIXAS_FANTASMA_OVERLAY
                : helmet.is(ModItems.MUTILADOR_NOTURNO) ? MUTILADOR_NOTURNO_OVERLAY : null;
        if (texture == null) return;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0.0F, 0.0F, -100.0F);
            graphics.blit(texture, 0, 0, graphics.guiWidth(), graphics.guiHeight(),
                    0.0F, 0.0F, 144, 80, 144, 80);
            graphics.flush();
        } finally {
            graphics.pose().popPose();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }
    }

    public static void renderSniperScope(GuiGraphics graphics, Minecraft minecraft) {
        if (minecraft.options.hideGui || !isAimingSniper(minecraft)) return;

        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        int size = Math.min(screenWidth, screenHeight);
        int left = (screenWidth - size) / 2;
        int top = (screenHeight - size) / 2;

        graphics.pose().pushPose();
        try {
            // A hotbar do Minecraft desenha sua moldura em Z=-90; a mira deve ficar atrás dela.
            graphics.pose().translate(0.0F, 0.0F, -100.0F);
            graphics.fill(0, 0, left, screenHeight, 0xFF000000);
            graphics.fill(left + size, 0, screenWidth, screenHeight, 0xFF000000);
            graphics.fill(left, 0, left + size, top, 0xFF000000);
            graphics.fill(left, top + size, left + size, screenHeight, 0xFF000000);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            graphics.blit(minecraft.player.getMainHandItem().is(ModItems.KEMI) ? KEMI_SCOPE : SNIPER_SCOPE,
                    left, top, size, size,
                    0.0F, 0.0F, 256, 256, 256, 256);

            if (AimCrosshair.hidden(minecraft)) return;
            int centerX = screenWidth / 2;
            int centerY = screenHeight / 2;
            int color = 0xE6E8E8E8;
            graphics.fill(centerX - 9, centerY, centerX - 2, centerY + 1, color);
            graphics.fill(centerX + 3, centerY, centerX + 10, centerY + 1, color);
            graphics.fill(centerX, centerY - 9, centerX + 1, centerY - 2, color);
            graphics.fill(centerX, centerY + 3, centerX + 1, centerY + 10, color);
            graphics.fill(centerX, centerY, centerX + 1, centerY + 1, 0xFFF05A5A);
            graphics.flush();
        } finally {
            graphics.pose().popPose();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }
    }

    private static void tickBestialTransformation(Minecraft minecraft) {
        ItemStack held = bestialHeld(minecraft);
        if (minecraft.player == null) {
            bestialChannelSent = false;
            bestialTransformTicks = 0;
            bestialTransformSent = false;
            return;
        }
        if (minecraft.screen != null || held.isEmpty() || !ACTIVATE_SKILL.isDown()) {
            setBestialChannel(false);
            bestialTransformTicks = 0;
            bestialTransformSent = false;
            return;
        }

        setBestialChannel(true);
        int requiredTicks = held.is(ModItems.BESTIAL_DESCONTROLADA)
                ? BESTIAL_RESTRAIN_TICKS : BESTIAL_RELEASE_TICKS;
        bestialTransformTicks = Math.min(requiredTicks, bestialTransformTicks + 1);
        spawnBestialBandParticles(minecraft, held.is(ModItems.BESTIAL_CONTIDA));
        if (bestialTransformTicks >= requiredTicks) {
            long gameTick = minecraft.level == null ? 0L : minecraft.level.getGameTime();
            if (!bestialTransformSent || gameTick % 10L == 0L) {
                ClientPlayNetworking.send(ModNetworking.TRANSFORM_BESTIAL, PacketByteBufs.empty());
                bestialTransformSent = true;
            }
        }
    }

    private static void setBestialChannel(boolean channeling) {
        if (bestialChannelSent == channeling) return;
        bestialChannelSent = channeling;
        var buffer = PacketByteBufs.create();
        buffer.writeBoolean(channeling);
        ClientPlayNetworking.send(ModNetworking.BESTIAL_CHANNEL, buffer);
    }

    public static boolean isBestialTransforming() {
        return bestialChannelSent;
    }

    private static void renderHatredOverlay(GuiGraphics graphics) {
        if (!hatredActive) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.blit(HATRED_OVERLAY, 0, 0, graphics.guiWidth(), graphics.guiHeight(),
                0.0F, 0.0F, 144, 80, 144, 80);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
    }

    private static ItemStack bestialHeld(Minecraft minecraft) {
        if (minecraft.player == null) return ItemStack.EMPTY;
        ItemStack main = minecraft.player.getMainHandItem();
        if (main.is(ModItems.BESTIAL_CONTIDA) || main.is(ModItems.BESTIAL_DESCONTROLADA)) return main;
        ItemStack offhand = minecraft.player.getOffhandItem();
        return offhand.is(ModItems.BESTIAL_CONTIDA) || offhand.is(ModItems.BESTIAL_DESCONTROLADA)
                ? offhand : ItemStack.EMPTY;
    }

    private static void spawnBestialBandParticles(Minecraft minecraft, boolean releasing) {
        if (minecraft.level == null || minecraft.player == null || bestialTransformTicks % 2 != 0) return;
        ItemStack held = bestialHeld(minecraft);
        int requiredTicks = held.is(ModItems.BESTIAL_DESCONTROLADA)
                ? BESTIAL_RESTRAIN_TICKS : BESTIAL_RELEASE_TICKS;
        float progress = bestialTransformTicks / (float) requiredTicks;
        double angle = bestialTransformTicks * 0.48D;
        double radius = releasing ? 0.18D + progress * 0.48D : 0.66D - progress * 0.45D;
        double x = minecraft.player.getX() + Math.cos(angle) * radius;
        double y = minecraft.player.getY() + 0.75D + progress * 0.8D
                + Math.sin(angle * 0.45D) * 0.12D;
        double z = minecraft.player.getZ() + Math.sin(angle) * radius;
        double radialSpeed = releasing ? 0.012D : -0.012D;
        minecraft.level.addParticle(new DustParticleOptions(new Vector3f(0.82F, 0.72F, 0.55F), 0.75F),
                x, y, z, Math.cos(angle) * radialSpeed, 0.015D, Math.sin(angle) * radialSpeed);
        if (bestialTransformTicks % 8 == 0) {
            minecraft.level.addParticle(ParticleTypes.WHITE_ASH, x, y, z, 0.0D, 0.025D, 0.0D);
        }
    }

    private static void renderBestialTransformation(GuiGraphics graphics, Minecraft minecraft) {
        if (bestialTransformTicks <= 0 || bestialTransformSent) return;
        ItemStack held = bestialHeld(minecraft);
        if (held.isEmpty()) return;

        int width = 112;
        int x = graphics.guiWidth() / 2 - width / 2;
        int y = graphics.guiHeight() / 2 + 34;
        int requiredTicks = held.is(ModItems.BESTIAL_DESCONTROLADA)
                ? BESTIAL_RESTRAIN_TICKS : BESTIAL_RELEASE_TICKS;
        int filled = Math.round((width - 4) * bestialTransformTicks / (float) requiredTicks);
        Component text = Component.translatable(held.is(ModItems.BESTIAL_CONTIDA)
                ? "hud.espiral_arsenal.bestial_releasing"
                : "hud.espiral_arsenal.bestial_restraining");
        graphics.fill(x, y, x + width, y + 15, 0xC0100C16);
        graphics.fill(x + 2, y + 11, x + width - 2, y + 13, 0xFF3B3028);
        graphics.fill(x + 2, y + 11, x + 2 + filled, y + 13,
                held.is(ModItems.BESTIAL_CONTIDA) ? 0xFFC8AA74 : 0xFF8D7354);
        graphics.drawCenteredString(minecraft.font, text, graphics.guiWidth() / 2, y + 2, 0xFFE8DCC5);
    }

    private static void renderWeaponStatus(GuiGraphics graphics, Minecraft minecraft) {
        if (weaponHudMode == 2) return;
        graphics.pose().pushPose();
        graphics.pose().translate(graphics.guiWidth(), graphics.guiHeight(), 0.0F);
        graphics.pose().scale(WEAPON_HUD_SCALE, WEAPON_HUD_SCALE, 1.0F);
        graphics.pose().translate(-graphics.guiWidth(), -graphics.guiHeight(), 0.0F);
        renderScaledWeaponStatus(graphics, minecraft, weaponHudMode == 0);
        graphics.pose().popPose();
    }

    private static void renderScaledWeaponStatus(GuiGraphics graphics, Minecraft minecraft,
                                                  boolean showPanelAndIcons) {
        ItemStack stack = minecraft.player.getMainHandItem();
        if (!WeaponData.isWeapon(stack)) stack = minecraft.player.getOffhandItem();
        if (!WeaponData.isWeapon(stack)) return;

        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        CommonFirearmItem commonFirearm = stack.getItem() instanceof CommonFirearmItem firearm ? firearm : null;
        WeaponHudStats stats = weaponStats(minecraft, stack, id);
        long gameTick = minecraft.level == null ? 0L : minecraft.level.getGameTime();
        ElementType element = WeaponData.effectiveElement(stack, gameTick);
        String damage = commonFirearm != null && commonFirearm.shotgun() ? stats.damage() : currentDamage(minecraft, stack, stats.damage(), stats.ranged(), gameTick);
        String speed = !stats.ranged() && stack == minecraft.player.getMainHandItem()
                ? formatStat(minecraft.player.getAttributeValue(Attributes.ATTACK_SPEED))
                : stats.speed();
        String critical = Integer.toString(currentCriticalChance(minecraft, stack));
        Component category = Component.translatable("hud.espiral_arsenal.weapon_category",
                WeaponData.category(stack));
        Component damageType = element == null
                ? Component.translatable("hud.espiral_arsenal.damage_normal")
                : Component.translatable(element.translationKey());
        Component typeLine = Component.translatable("hud.espiral_arsenal.stat_damage_type", damageType);
        Component damageLine = Component.translatable("hud.espiral_arsenal.stat_damage", damage);
        Component speedLine = Component.translatable(stats.ranged()
                ? "hud.espiral_arsenal.stat_fire_interval"
                : "hud.espiral_arsenal.stat_attack_speed", speed);
        Component rangeLine = Component.translatable("hud.espiral_arsenal.stat_range", stats.range());
        Component reloadLine = Component.translatable("hud.espiral_arsenal.stat_reload",
                commonFirearm == null ? stats.speed() : commonFirearm.reloadSecondsText(stack));
        Component criticalLine = Component.translatable("hud.espiral_arsenal.stat_critical", critical)
                .append(ClientSkillState.isCounterAttackReady() ? " (+25%)" : "");
        Component magazineLine = commonFirearm == null ? Component.empty()
                : Component.translatable(commonFirearm.isReloading(stack)
                        ? "hud.espiral_arsenal.stat_magazine_reloading"
                        : "hud.espiral_arsenal.stat_magazine",
                commonFirearm.getLoadedAmmo(stack), commonFirearm.magazineSize(stack));

        if (!showPanelAndIcons) {
            renderCompactWeaponStatus(graphics, minecraft, stack, commonFirearm, element,
                    damage, speed, critical, stats.range());
            return;
        }

        int rowTwo = statWidth(minecraft, category) + statWidth(minecraft, typeLine) + 12;
        int rowThree = statWidth(minecraft, damageLine)
                + statWidth(minecraft, stats.ranged() ? rangeLine : speedLine) + 12;
        int rowFour = statWidth(minecraft, commonFirearm != null ? speedLine
                : stats.ranged() ? speedLine : rangeLine)
                + statWidth(minecraft, criticalLine) + 12;
        if (commonFirearm != null) {
            rowFour = statWidth(minecraft, speedLine) + statWidth(minecraft, reloadLine) + 12;
        }
        int rowFive = commonFirearm == null ? 0
                : statWidth(minecraft, magazineLine) + statWidth(minecraft, criticalLine) + 12;
        int width = Math.max(164, Math.max(minecraft.font.width(stack.getHoverName()) + 12,
                Math.max(rowTwo, Math.max(rowThree, Math.max(rowFour, rowFive))) + 12));
        width = Math.min(width, 260);
        int panelHeight = commonFirearm == null ? WEAPON_PANEL_HEIGHT : 73;
        int x = graphics.guiWidth() - width - 5;
        int y = graphics.guiHeight() - 35 - panelHeight;
        if (showPanelAndIcons) {
            graphics.fill(x, y, x + width, y + panelHeight, 0xC0100C16);
            graphics.fill(x, y, x + width, y + 2,
                    element == null ? 0xFFB9B9B9 : 0xFF000000 | element.rgb());
        }
        graphics.drawString(minecraft.font, stack.getHoverName(), x + 6, y + 6, 0xFFF2EDF5, true);
        drawWeaponStat(graphics, minecraft, showPanelAndIcons, CATEGORY_ICON,
                category, x + 6, y + 18, 0xFF8EDBFF);
        drawWeaponStatRight(graphics, minecraft, showPanelAndIcons, DAMAGE_TYPE_ICON, typeLine,
                x + width - 6, y + 18, element == null ? 0xFFCECECE : element.rgb());
        drawWeaponStat(graphics, minecraft, showPanelAndIcons, DAMAGE_ICON,
                damageLine, x + 6, y + 31, 0xFFD8CFDC);
        drawWeaponStatRight(graphics, minecraft, showPanelAndIcons,
                stats.ranged() ? RANGE_ICON : ATTACK_SPEED_ICON,
                stats.ranged() ? rangeLine : speedLine, x + width - 6, y + 31, 0xFFD8CFDC);
        if (commonFirearm != null) {
            drawWeaponStat(graphics, minecraft, showPanelAndIcons, ATTACK_SPEED_ICON,
                    speedLine, x + 6, y + 44, 0xFFD8CFDC);
            drawWeaponStatRight(graphics, minecraft, showPanelAndIcons, RELOAD_ICON, reloadLine,
                    x + width - 6, y + 44, 0xFFD8CFDC);
            drawMagazine(graphics, minecraft, commonFirearm.nextAmmoIcon(stack), magazineLine, x + 6, y + 57);
            drawWeaponStatRight(graphics, minecraft, showPanelAndIcons, CRITICAL_ICON, criticalLine,
                    x + width - 6, y + 57, 0xFFFFE78F);
        } else if (stats.ranged()) {
            drawWeaponStat(graphics, minecraft, showPanelAndIcons, ATTACK_SPEED_ICON,
                    speedLine, x + 6, y + 44, 0xFFD8CFDC);
        } else if (!"—".equals(stats.range())) {
            drawWeaponStat(graphics, minecraft, showPanelAndIcons, RANGE_ICON,
                    rangeLine, x + 6, y + 44, 0xFFD8CFDC);
        }
        if (commonFirearm == null) {
            drawWeaponStatRight(graphics, minecraft, showPanelAndIcons, CRITICAL_ICON, criticalLine,
                    x + width - 6, y + 44, 0xFFFFE78F);
        }
    }

    private static void renderSelectedRitual(GuiGraphics graphics, Minecraft minecraft) {
        if (!ClientRitualState.isSelectedHudVisible()) return;
        var rituals = ClientRitualState.active();
        if (rituals.isEmpty()) return;
        int selected = Math.floorMod(ClientRitualState.selected(), rituals.size());
        RitualDefinition ritual = RitualDefinition.byId(rituals.get(selected));
        if (ritual == null) return;

        Component label = Component.translatable("hud.espiral_arsenal.selected_ritual");
        Component name = Component.translatable(ritual.translationKey());
        int width = Math.max(112, Math.max(minecraft.font.width(label), minecraft.font.width(name)) + 16);
        int x = graphics.guiWidth() - width - 5;
        int y = weaponPanelTop(graphics, minecraft) - 30;
        graphics.fill(x, y, x + width, y + 26, 0xB0100C16);
        graphics.fill(x, y, x + width, y + 2, 0xFF000000 | ritual.element().rgb());
        graphics.drawCenteredString(minecraft.font, label, x + width / 2, y + 5, 0xFFB9AFC0);
        graphics.drawCenteredString(minecraft.font, name, x + width / 2, y + 15,
                ritual.element().rgb());
    }

    private static WeaponHudStats weaponStats(Minecraft minecraft, ItemStack stack, String id) {
        if (stack.getItem() instanceof CommonFirearmItem firearm) {
            boolean aiming = minecraft.player != null && FirearmController.isAiming(minecraft.player)
                    && minecraft.player.getUseItem() == stack;
            double cooldownTicks = firearm.shotIntervalTicks(aiming);
            if (WeaponData.has(stack, ModificationType.BALANCED)) cooldownTicks *= 0.85D;
            if (WeaponData.has(stack, ModificationType.AUTOMATIC_BOLT)) cooldownTicks *= 0.70D;
            if (dev.espiral.arsenal.item.Protection.TENIS_LEPIDOS.worn(minecraft.player)) cooldownTicks /= 1.05D;
            if (ClientSkillState.has(SkillDefinition.HOLD_TRIGGER)) cooldownTicks *= 0.70D;
            if (WeaponData.has(stack, CurseType.VOLATILE)) cooldownTicks *= 0.50D;
            cooldownTicks = Math.max(1.0D, Math.ceil(cooldownTicks));
            boolean cartucheiro = firearm.shotgun()
                    && ClientSkillState.has(SkillDefinition.SHELL_LOADER);
            float damage = firearm.shotDamage(stack, minecraft.level.getGameTime(), aiming);
            String displayDamage = formatStat(damage);
            if (dev.espiral.arsenal.item.AmmoModification.get(stack) == dev.espiral.arsenal.item.AmmoModification.RUBBER)
                displayDamage = firearm.shotgun() ? displayDamage + " × n − 3" : formatStat(Math.max(0, damage - 3));
            return new WeaponHudStats(displayDamage,
                    formatStat(cooldownTicks / 20.0D),
                    cartucheiro ? formatStat(firearm.shotRange(stack) + 2.0D) : firearm.rangeText(stack), true);
        }
        return switch (id) {
            case "ademar" -> new WeaponHudStats("9 / 25", "1,6", "6,5", false);
            case "manoplas" -> new WeaponHudStats("6", formatStat(1.7D
                    + (minecraft.player != null && GauntletController.isPairEquipped(minecraft.player) ? 0.3D : 0.0D)
                    + (minecraft.player != null && minecraft.player.getItemBySlot(EquipmentSlot.HEAD)
                            .is(ModItems.COLOSSO) ? 0.6D : 0.0D)), "—", false);
            case "machado" -> new WeaponHudStats("9", "1,0", "—", false);
            case "machado_de_sangue" -> new WeaponHudStats("11", "1,3", "—", false);
            case "machado_demonio" -> new WeaponHudStats("15", "1,6", "—", false);
            case "katana_andre" -> new WeaponHudStats("10", "1,6", "—", false);
            case "alabarda_andre" -> new WeaponHudStats("15", "1,28", "4,5", false);
            case "aguiar", "aguiar_com_corda" -> new WeaponHudStats("8 / " + formatStat(dev.espiral.arsenal.item.AguiarItem.THROW_DAMAGE), "1,7", "—", false);
            case "arcabuz" -> legacyRangedStats(stack, "4–25", 25, FirearmController.isAiming(minecraft.player) ? "15" : "7");
            case "doze_alheia" -> legacyRangedStats(stack, "13", 26,
                    ClientSkillState.has(SkillDefinition.SHELL_LOADER) ? "22" : "20");
            case "katana_agata" -> new WeaponHudStats(
                    minecraft.player != null && minecraft.player.isShiftKeyDown() ? "10–13" : "7–10",
                    "1,6", "—", false);
            case "figora" -> new WeaponHudStats("13", "1,2", "—", false);
            case "doze_boris" -> legacyRangedStats(stack, "14", 30,
                    ClientSkillState.has(SkillDefinition.SHELL_LOADER) ? "18" : "16");
            case "doze_sangue" -> legacyRangedStats(stack, "13", 26,
                    ClientSkillState.has(SkillDefinition.SHELL_LOADER) ? "15" : "13");
            case "katana_xeno" -> new WeaponHudStats("7", "1,6", "—", false);
            case "xenoblade" -> new WeaponHudStats("11", "1,8", "—", false);
            case "bestial_contida" -> new WeaponHudStats("14", "1,6", "—", false);
            case "bestial_descontrolada" -> new WeaponHudStats("16", "2,5", "—", false);
            default -> vanillaWeaponStats(stack);
        };
    }

    private static WeaponHudStats legacyRangedStats(ItemStack stack, String damage,
                                                      int baseTicks, String range) {
        double multiplier = 1.0D;
        if (WeaponData.has(stack, ModificationType.AUTOMATIC_BOLT)) multiplier *= 0.70D;
        if (ClientSkillState.has(SkillDefinition.HOLD_TRIGGER)) multiplier *= 0.70D;
        if (WeaponData.has(stack, CurseType.VOLATILE)) multiplier *= 0.50D;
        int ticks = Math.max(1, (int) Math.ceil(baseTicks * multiplier));
        return new WeaponHudStats(damage, formatStat(ticks / 20.0D), range, true);
    }

    private static String currentDamage(Minecraft minecraft, ItemStack stack,
                                        String baseDamage, boolean displayedAsRanged, long gameTick) {
        boolean combatRanged = WeaponData.isRangedWeapon(stack);
        DamageCalculator.Bonus bonus = DamageCalculator.bonuses(
                minecraft.player, null, stack, combatRanged, false, WeaponData.element(stack), gameTick,
                ClientSkillState::has, hatredActive, !displayedAsRanged, !displayedAsRanged);
        int nexBonus = clientNexClass == NexClass.COMBATENTE ? clientNex / 16
                : clientNexClass == NexClass.ESPECIALISTA && minecraft.player.isCrouching()
                ? clientNex / 19 : 0;
        double sharedBonus = bonus.fixed() + nexBonus + WeaponAbility.damageBonus(stack, gameTick)
                + ArmorCurseSystem.count(minecraft.player, CurseType.FORTITUDE);
        if (combatRanged && FirearmController.isAiming(minecraft.player))
            sharedBonus += dev.espiral.arsenal.system.EquipmentBonuses.aim(minecraft.player);
        // The calculator already includes attribute effects (Strength/Weakness) and
        // enchantments for melee weapons. Add them only once, including Aguiar's two values.
        String result = addDamageBonus(baseDamage, sharedBonus);
        if (bonus.randomMaximum() > 0.0001D) {
            result += " (+" + formatStat(bonus.randomMinimum()) + "–"
                    + formatStat(bonus.randomMaximum()) + ")";
        }
        return result;
    }

    private static String addDamageBonus(String value, double bonus) {
        if (Math.abs(bonus) < 0.0001D) return value;
        Matcher matcher = STAT_NUMBER.matcher(value);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            double number = Double.parseDouble(matcher.group().replace(',', '.')) + bonus;
            matcher.appendReplacement(result, Matcher.quoteReplacement(formatStat(number)));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static int currentCriticalChance(Minecraft minecraft, ItemStack stack) {
        int chance = WeaponData.baseCriticalPercent(stack) + 15 * WeaponAbility.SNIPER.stacks(stack, minecraft.level.getGameTime())
                + 5 * WeaponAbility.PISTOL_1911.stacks(stack, minecraft.level.getGameTime());
        if (ClientSkillState.isCounterAttackReady()) chance += 25;
        if (stack.is(ModItems.DOZE_SANGUE)) chance += 10;
        if (stack.is(ModItems.KEMI)) chance += 15;
        if (stack.is(ModItems.PUNHAL_X)) chance += 5;
        if (CasacoXItem.isActive(minecraft.player.getItemBySlot(EquipmentSlot.CHEST))) chance += 10;
        if (minecraft.player.isInvisible() || minecraft.player.hasEffect(MobEffects.INVISIBILITY)) chance += 25;
        if (WeaponData.has(stack, ModificationType.PRECISE)) chance += 10;
        if (WeaponData.has(stack, CurseType.DEVOURING)) chance += 15;
        long gameTick = minecraft.level == null ? 0L : minecraft.level.getGameTime();
        if (stack.is(ModItems.BESTIAL_DESCONTROLADA)
                || WeaponData.temporaryEffect(stack, gameTick, "atrocious")) chance += 5;
        if (ClientRitualState.insideWhisperZone() && minecraft.player.isShiftKeyDown()) chance *= 2;
        return chance;
    }

    private static int weaponPanelTop(GuiGraphics graphics, Minecraft minecraft) {
        ItemStack stack = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getMainHandItem();
        if (!WeaponData.isWeapon(stack) && minecraft.player != null) stack = minecraft.player.getOffhandItem();
        if (weaponHudMode == 2 || !WeaponData.isWeapon(stack)) return graphics.guiHeight() - 35;
        int height = stack.getItem() instanceof CommonFirearmItem ? 73 : WEAPON_PANEL_HEIGHT;
        return Math.round(graphics.guiHeight() - WEAPON_HUD_SCALE * (35 + height));
    }

    private static int statWidth(Minecraft minecraft, Component text) {
        return 13 + minecraft.font.width(text);
    }

    private static void renderCompactWeaponStatus(GuiGraphics graphics, Minecraft minecraft,
                                                   ItemStack stack, CommonFirearmItem firearm,
                                                   ElementType element, String damage, String speed,
                                                   String critical, String range) {
        int right = graphics.guiWidth() - 6;
        int y = graphics.guiHeight() - 48;
        ResourceLocation elementTexture = element == null ? DAMAGE_TYPE_ICON
                : EspiralArsenal.id("textures/item/ritual_" + element.id() + ".png");
        graphics.blit(elementTexture, right - 11, y - 1, 0.0F, 0.0F,
                11, 11, element == null ? 11 : 32, element == null ? 11 : 32);
        y -= 13;
        drawStatRight(graphics, minecraft, CATEGORY_ICON,
                Component.literal(Integer.toString(WeaponData.category(stack))), right, y, 0xFF8EDBFF);
        y -= 13;
        drawStatRight(graphics, minecraft, DAMAGE_ICON, Component.literal(damage), right, y, 0xFFD8CFDC);
        y -= 13;
        drawStatRight(graphics, minecraft, ATTACK_SPEED_ICON,
                Component.literal(speed), right, y, 0xFFD8CFDC);
        if (!"—".equals(range)) {
            y -= 13;
            drawStatRight(graphics, minecraft, RANGE_ICON,
                    Component.literal(range), right, y, 0xFFD8CFDC);
        }
        if (firearm != null) {
            y -= 13;
            var count = Component.literal(firearm.getLoadedAmmo(stack) + "/" + firearm.magazineSize(stack));
            drawMagazine(graphics, minecraft, firearm.nextAmmoIcon(stack), count, right - statWidth(minecraft, count), y);
        }
        y -= 13;
        drawStatRight(graphics, minecraft, CRITICAL_ICON,
                Component.literal(critical + "%"
                        + (ClientSkillState.isCounterAttackReady() ? " (+25%)" : "")), right, y, 0xFFFFE78F);
    }

    private static void drawMagazine(GuiGraphics graphics, Minecraft mc, ItemStack icon, Component count, int x, int y) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y - 1, 0);
        graphics.pose().scale(.6875F, .6875F, 1);
        graphics.renderItem(icon, 0, 0);
        graphics.pose().popPose();
        graphics.drawString(mc.font, count, x + 13, y, 0xFFFFD67A, false);
    }

    private static void drawStat(GuiGraphics graphics, Minecraft minecraft, ResourceLocation icon,
                                 Component text, int x, int y, int color) {
        graphics.blit(icon, x, y - 1, 0.0F, 0.0F, 11, 11, 11, 11);
        graphics.drawString(minecraft.font, text, x + 13, y, color, false);
    }

    private static void drawStatRight(GuiGraphics graphics, Minecraft minecraft, ResourceLocation icon,
                                      Component text, int right, int y, int color) {
        drawStat(graphics, minecraft, icon, text, right - statWidth(minecraft, text), y, color);
    }

    private static void drawWeaponStat(GuiGraphics graphics, Minecraft minecraft, boolean withIcon,
                                       ResourceLocation icon, Component text, int x, int y, int color) {
        if (withIcon) drawStat(graphics, minecraft, icon, text, x, y, color);
        else graphics.drawString(minecraft.font, text, x, y, color, true);
    }

    private static void drawWeaponStatRight(GuiGraphics graphics, Minecraft minecraft, boolean withIcon,
                                            ResourceLocation icon, Component text,
                                            int right, int y, int color) {
        if (withIcon) drawStatRight(graphics, minecraft, icon, text, right, y, color);
        else graphics.drawString(minecraft.font, text, right - minecraft.font.width(text), y, color, true);
    }

    private static ResourceLocation statIcon(String name) {
        return EspiralArsenal.id("textures/gui/stats/" + name + ".png");
    }

    private static void keepBestialSelected(Minecraft minecraft) {
        if (minecraft.player == null) {
            bestialLockedSlot = -1;
            return;
        }

        if (bestialLockedSlot < 0) {
            if (minecraft.player.getMainHandItem().is(ModItems.BESTIAL_DESCONTROLADA)) {
                bestialLockedSlot = minecraft.player.getInventory().selected;
            }
            return;
        }

        if (bestialLockedSlot >= 9 || !minecraft.player.getInventory().getItem(bestialLockedSlot)
                .is(ModItems.BESTIAL_DESCONTROLADA)) {
            bestialLockedSlot = -1;
            return;
        }

        if (minecraft.player.getInventory().selected != bestialLockedSlot) {
            minecraft.player.getInventory().selected = bestialLockedSlot;
        }
    }

    private static WeaponHudStats vanillaWeaponStats(ItemStack stack) {
        if (stack.getItem() instanceof BowItem) {
            return new WeaponHudStats(Component.translatable(
                    "hud.espiral_arsenal.variable").getString(), "1", Component.translatable(
                    "hud.espiral_arsenal.variable").getString(), true);
        }
        if (stack.getItem() instanceof CrossbowItem) {
            return new WeaponHudStats(Component.translatable(
                    "hud.espiral_arsenal.variable").getString(),
                    formatStat(CrossbowItem.getChargeDuration(stack) / 20.0D), Component.translatable(
                    "hud.espiral_arsenal.variable").getString(), true);
        }

        double damage = DamageCalculator.itemAttributeValue(stack, Attributes.ATTACK_DAMAGE, 1.0D);
        double speed = DamageCalculator.itemAttributeValue(stack, Attributes.ATTACK_SPEED, 4.0D);
        return new WeaponHudStats(formatStat(damage), formatStat(speed), "—", false);
    }

    private static String formatStat(double value) {
        String formatted = String.format(Locale.ROOT, "%.2f", value)
                .replaceAll("0+$", "").replaceAll("\\.$", "");
        return formatted.replace('.', ',');
    }

    private static void renderRitualSelector(GuiGraphics graphics, Minecraft minecraft) {
        var rituals = ClientRitualState.active();
        var slots = RitualWheelLayout.slots(rituals.size());
        var geometry = RitualWheelLayout.geometry(graphics.guiWidth(), graphics.guiHeight());
        int centerX = geometry.centerX();
        int centerY = geometry.centerY();
        float scale = geometry.scale();
        int size = geometry.size();
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0x840A0810);
        // Keep the artwork, frames and icons in one coordinate space at every GUI scale.
        graphics.pose().pushPose();
        graphics.pose().translate(centerX, centerY, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.pose().translate(-RitualWheelLayout.CENTER, -RitualWheelLayout.CENTER, 0);
        graphics.blit(RitualWheelLayout.texture(),
                0, 0, RitualWheelLayout.SIZE, RitualWheelLayout.SIZE,
                0.0F, 0.0F, RitualWheelLayout.SIZE, RitualWheelLayout.SIZE,
                RitualWheelLayout.SIZE, RitualWheelLayout.SIZE);

        int selectedIndex = rituals.isEmpty() ? -1 : Math.floorMod(ClientRitualState.selected(), rituals.size());
        int frameSize = RitualWheelLayout.FRAME_SIZE;
        for (int index = 0; index < slots.size(); index++) {
            RitualDefinition ritual = RitualDefinition.byId(rituals.get(index));
            if (ritual == null) continue;
            var slot = slots.get(index);
            graphics.pose().pushPose();
            graphics.pose().translate(slot.x() - frameSize / 2.0F, slot.y() - frameSize / 2.0F, 0);
            graphics.blit(RitualWheelLayout.frame(index == selectedIndex),
                    0, 0, frameSize, frameSize,
                    0.0F, 0.0F, 32, 32, 32, 32);
            float iconScale = RitualWheelLayout.ICON_SIZE / 16.0F;
            graphics.pose().pushPose();
            float inset = (frameSize - RitualWheelLayout.ICON_SIZE) / 2.0F;
            graphics.pose().translate(inset, inset, 0);
            graphics.pose().scale(iconScale, iconScale, 1);
            graphics.renderItem(new ItemStack(ModItems.ritualPaper(ritual)), 0, 0);
            graphics.pose().popPose();
            graphics.pose().popPose();
        }
        graphics.pose().popPose();

        RitualDefinition selected = selectedIndex < 0 ? null : RitualDefinition.byId(rituals.get(selectedIndex));
        if (selected != null) {
            graphics.pose().pushPose();
            graphics.pose().translate(centerX, centerY, 0);
            graphics.pose().scale(scale, scale, 1);
            renderDesignedRitualDetails(graphics, minecraft, selected,
                    ClientRitualState.effortCost(selectedIndex));
            graphics.pose().popPose();
        } else {
            drawRitualLine(graphics, minecraft,
                    Component.translatable("message.espiral_arsenal.no_ritual_equipped").getVisualOrderText(),
                    centerX, centerY - 4);
        }

        graphics.drawCenteredString(minecraft.font,
                Component.translatable("hud.espiral_arsenal.ritual_selector"),
                centerX, centerY - size / 2 - 15, 0xFFF1D9FF);
        graphics.drawCenteredString(minecraft.font,
                Component.translatable("hud.espiral_arsenal.ritual_selector_help"),
                centerX, centerY + size / 2 + 7, 0xFFE5DDEA);
    }

    private static void renderDesignedRitualDetails(GuiGraphics graphics, Minecraft minecraft,
                                                    RitualDefinition ritual, String effortCost) {
        RitualWheelStats.render(graphics, minecraft, ritual, effortCost);
    }

    private static void drawRitualLine(GuiGraphics graphics, Minecraft minecraft,
                                       FormattedCharSequence text, int centerX, int y) {
        int x = centerX - minecraft.font.width(text) / 2;
        graphics.drawString(minecraft.font, text, x, y, 0xFFFFFFFF, false);
    }

    private static Component shortened(Minecraft minecraft, Component text, int maximumWidth) {
        if (minecraft.font.width(text) <= maximumWidth) return text;
        return Component.literal(minecraft.font.plainSubstrByWidth(text.getString(), maximumWidth - 6) + "…");
    }

    private static void drawScaledCenteredString(GuiGraphics graphics, Minecraft minecraft,
                                                   Component text, int centerX, int y,
                                                   float scale, int color) {
        graphics.pose().pushPose();
        graphics.pose().translate(centerX, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(minecraft.font, text, -minecraft.font.width(text) / 2, 0, color, true);
        graphics.pose().popPose();
    }

    private static void fillCircle(GuiGraphics graphics, int centerX, int centerY,
                                   int radius, int color) {
        for (int offsetY = -radius; offsetY <= radius; offsetY++) {
            int halfWidth = (int) Math.sqrt(radius * radius - offsetY * offsetY);
            graphics.fill(centerX - halfWidth, centerY + offsetY,
                    centerX + halfWidth + 1, centerY + offsetY + 1, color);
        }
    }

    private static void drawRadialLine(GuiGraphics graphics, int fromX, int fromY,
                                       int toX, int toY, int color) {
        int distance = Math.max(Math.abs(toX - fromX), Math.abs(toY - fromY));
        if (distance <= 0) return;
        for (int step = 0; step <= distance; step += 2) {
            float progress = step / (float) distance;
            int x = Math.round(Mth.lerp(progress, fromX, toX));
            int y = Math.round(Mth.lerp(progress, fromY, toY));
            graphics.fill(x, y, x + 2, y + 2, color);
        }
    }

    private record WeaponHudStats(String damage, String speed, String range, boolean ranged) {}
}
