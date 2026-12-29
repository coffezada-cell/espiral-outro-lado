package dev.espiral.arsenal.system;

/*
 * Missões de Samuel, seus objetivos e recompensas. Integra os eventos
 * de progresso com o registro de cada jogador e a tela de missões do cliente.
 */

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.ElementalCreature;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModItems;





import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Missões próprias do Samuel; o Veríssimo consulta a conclusão destas tarefas. */
public final class SamuelQuests {
    private static final int DOCUMENTED_RITUAL_COUNT = (int) Arrays.stream(RitualDefinition.values())
            .filter(RitualVersion::documented).count();
    private static final Item[] ARCADE_ITEMS = {
            ModBlocks.ARCADE_TETRIS.asItem(), ModBlocks.ARCADE_JAMES_BONES.asItem(),
            ModBlocks.ARCADE_LEGUMES_VS_ESQUELETOS.asItem(), ModBlocks.ARCADE_SOCOS_FURIOSOS.asItem()
    };
    private static final Set<UUID> SYNCED_STRUCTURE_PLAYERS = new HashSet<>();
    private static final Set<UUID> SYNCED_ADVANCEMENT_PLAYERS = new HashSet<>();

    private SamuelQuests() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(SamuelQuests::syncInventoryQuests);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            SYNCED_STRUCTURE_PLAYERS.clear();
            SYNCED_ADVANCEMENT_PLAYERS.clear();
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
            if (source.getEntity() instanceof ServerPlayer player) {
                recordKill(player, victim, source);
                DailyQuests.kill(player, victim, source);
            }
            if (victim.getType() == ModEntities.UNCONTROLLED_ANARCHIC
                    && source.getDirectEntity() instanceof PrimedTnt tnt
                    && tnt.getOwner() instanceof ServerPlayer player) progress(player, "proprio_veneno");
        });
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world instanceof ServerLevel level && player instanceof ServerPlayer serverPlayer
                    && state.getBlock() instanceof DoorBlock
                    && StructureMobEntries.isInsideQuestStructure(level, pos))
                progress(serverPlayer, "joelho_jogador");
        });
    }

    public record QuestView(String key, String title, String task, String subtitle,
                            List<String> description, ItemStack icon, int progress, int target,
                            boolean completed, boolean claimed) {}

    public static List<QuestView> views(ServerPlayer player) {
        List<QuestView> views = new ArrayList<>();
        for (Mission mission : MISSIONS) {
            int progress = progressOf(player, mission.key);
            views.add(new QuestView(mission.key, mission.title, mission.taskTitle,
                    mission.subtitle, mission.description, icon(mission), progress, mission.count,
                    progress >= mission.count, claimed(player, mission.key)));
        }
        return views;
    }

    private static ItemStack icon(Mission mission) {
        ItemStack stack = new ItemStack(mission.icon);
        if (mission.key.equals("fim_linha")) stack.getOrCreateTag().putInt("CustomModelData", 4);
        if (mission.key.equals("tal_qual_kian")) stack.getOrCreateTag().putInt("CustomModelData", 1);
        if (mission.key.equals("aracnasita")) stack.getOrCreateTag().putInt("CustomModelData", 1);
        return stack;
    }

    private static List<String> state(ServerPlayer player) {
        return ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.SAMUEL_QUEST_PROGRESS);
    }

    private static int progressOf(ServerPlayer player, String key) {
        return QuestLedger.progress(state(player), key);
    }

    private static boolean claimed(ServerPlayer player, String key) {
        return QuestLedger.claimed(state(player), key);
    }

    public static int completedQuestCount(ServerPlayer player) {
        int completed = 0;
        for (Mission mission : MISSIONS) if (!mission.key.equals("envolto_odio")
                && progressOf(player, mission.key) >= mission.count) completed++;
        return completed;
    }

    public static boolean isQuestCompleted(ServerPlayer player, String key) {
        Mission mission = mission(key);
        return mission != null && progressOf(player, key) >= mission.count;
    }

    public static void reset(ServerPlayer player) {
        ((AttachmentTarget) player).setAttached(ModAttachments.SAMUEL_QUEST_PROGRESS, List.of());
        for (Mission mission : MISSIONS) QuestAdvancements.revoke(player, mission.key);
    }

    public static void completeAll(ServerPlayer player) {
        for (Mission mission : MISSIONS) {
            if (!mission.key.equals("envolto_odio"))
                syncProgress(player, mission.key, mission.count);
        }
    }

    public static void syncSanatoriumDocuments(ServerPlayer player, int count) {
        syncProgress(player, "sanatorio", count);
    }

    private static Mission mission(String key) {
        for (Mission value : MISSIONS) if (value.key.equals(key)) return value;
        return null;
    }

    public static void claim(ServerPlayer player, String key) {
        Mission mission = mission(key);
        if (mission == null || !isQuestCompleted(player, key) || claimed(player, key)) return;
        ((AttachmentTarget) player).setAttached(ModAttachments.SAMUEL_QUEST_PROGRESS,
                QuestLedger.claim(state(player), key, mission.count));
        reward(player, mission);
        String bonus = bonusElement(key);
        if (!bonus.isEmpty() && player.getRandom().nextInt(100) < 3) {
            Item[] keys = bonus.equals("aleatoria") ? new Item[]{ModItems.CHAVE_SANGUE,
                    ModItems.CHAVE_ENERGIA, ModItems.CHAVE_MORTE, ModItems.CHAVE_CONHECIMENTO}
                    : new Item[]{switch (bonus) {
                case "sangue" -> ModItems.CHAVE_SANGUE;
                case "energia" -> ModItems.CHAVE_ENERGIA;
                case "morte" -> ModItems.CHAVE_MORTE;
                default -> ModItems.CHAVE_CONHECIMENTO;
            }};
            give(player, new ItemStack(keys[player.getRandom().nextInt(keys.length)]));
        }
        player.sendSystemMessage(Component.literal("§aRecompensa recebida: " + mission.title));
        dev.espiral.arsenal.network.ModNetworking.openSamuelMonitor(player);
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.addItem(stack)) player.drop(stack, false);
    }

    private static void reward(ServerPlayer player, Mission mission) {
        switch (mission.reward) {
            case NONE -> { }
            case CREDITS -> give(player, new ItemStack(ModItems.CREDITOS, 10));
            case KEY -> {
                Item[] keys = {ModItems.CHAVE_SANGUE, ModItems.CHAVE_ENERGIA,
                        ModItems.CHAVE_MORTE, ModItems.CHAVE_CONHECIMENTO};
                give(player, new ItemStack(keys[player.getRandom().nextInt(keys.length)]));
            }
            case ARCADE -> give(player, new ItemStack(ARCADE_ITEMS[player.getRandom().nextInt(ARCADE_ITEMS.length)]));
            case XP, XP_TEN -> player.giveExperienceLevels(10);
            case XP_THREE -> player.giveExperienceLevels(3);
            case XP_FIVE -> player.giveExperienceLevels(5);
            case XP_TWO -> player.giveExperienceLevels(2);
            case BLOOD_FLASK -> give(player, new ItemStack(ModItems.elementalFlask(ElementType.BLOOD)));
            case HATRED_JEWEL -> give(player, new ItemStack(ModItems.JOIA_PRINCIPE_DO_ODIO));
            case REGENERATION -> { give(player, potion(Potions.REGENERATION)); player.giveExperienceLevels(3); }
            case NIGHT_VISION -> { give(player, potion(Potions.LONG_NIGHT_VISION)); player.giveExperienceLevels(1); }
            case HERO -> { player.giveExperienceLevels(5); give(player, new ItemStack(ModItems.CREDITOS, 5)); }
            case PACOCA -> give(player, new ItemStack(ModItems.PACOCA));
            case AXOLOTL -> give(player, new ItemStack(Items.AXOLOTL_BUCKET));
            case SHOCKWAVE -> give(player, new ItemStack(ModItems.ritualPaper(RitualDefinition.SHOCKWAVE)));
            case TNT_RANDOM -> {
                if (player.getRandom().nextInt(100) < 67) {
                    give(player, new ItemStack(Items.DIAMOND, 8));
                    player.giveExperienceLevels(10);
                } else {
                    give(player, new ItemStack(Items.NETHERITE_INGOT));
                    player.giveExperienceLevels(15);
                }
            }
        }
    }

    private static String bonusElement(String key) {
        return switch (key) {
            case "faca_sangrar", "machado_diabolico", "infeccionamento" -> "sangue";
            case "ritualistica" -> "conhecimento";
            case "casa_batista", "maniaco_lodo" -> "morte";
            case "desbravador" -> "aleatoria";
            default -> "";
        };
    }

    private static ItemStack potion(net.minecraft.world.item.alchemy.Potion potion) {
        return PotionUtils.setPotion(new ItemStack(Items.POTION), potion);
    }

    private static void recordKill(ServerPlayer player, LivingEntity victim, DamageSource source) {
        if (source.getDirectEntity() == player && player.getMainHandItem().is(ModItems.MACHADO))
            progress(player, "faca_sangrar");
        if (victim instanceof WitherBoss && source.getDirectEntity() == player
                && player.getMainHandItem().is(ModItems.MACHADO_DE_SANGUE))
            progress(player, "machado_diabolico");
        if (victim instanceof ElementalCreature elemental) {
            switch (elemental.element()) {
                case BLOOD -> {
                    progress(player, "carnificina");
                    progress(player, "sangue_inicio");
                }
                case ENERGY -> progress(player, "balburdia");
                case DEATH -> progress(player, "putrefacao");
                case KNOWLEDGE -> progress(player, "arrogancia");
                case FEAR -> { }
            }
            ElementType attack = DamageSystem.currentAttackElement(player, source);
            if (isOppressor(attack, elemental.element())) progress(player, "oprima_opressores");
        }
        if (victim.getType() == EntityType.ZOGLIN || victim.getType() == ModEntities.EWELIN
                || victim.getType() == ModEntities.BUFFALIN) progress(player, "corrupcao");
        if (victim instanceof Villager) recordVillagerKill(player);
        if (victim.getType() == ModEntities.LURDETE_E_ANINHA) progress(player, "amalgama_lodo");
        if (victim.getType() == ModEntities.ARACNASITA) progress(player, "aracnasita");
        if (victim instanceof net.minecraft.world.entity.monster.Enemy && frightenedVillagerNear(victim))
            progress(player, "heroi_vila");
    }

    private static boolean isOppressor(ElementType attack, ElementType target) {
        return attack == ElementType.DEATH && target == ElementType.BLOOD
                || attack == ElementType.BLOOD && target == ElementType.KNOWLEDGE
                || attack == ElementType.KNOWLEDGE && target == ElementType.ENERGY
                || attack == ElementType.ENERGY && target == ElementType.DEATH;
    }

    private static boolean frightenedVillagerNear(LivingEntity victim) {
        if (!(victim.level() instanceof ServerLevel level)) return false;
        for (Villager villager : level.getEntitiesOfClass(Villager.class,
                victim.getBoundingBox().inflate(16.0D))) {
            if (villager.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE)
                    .filter(hostile -> hostile.getUUID().equals(victim.getUUID())).isPresent()) return true;
        }
        return false;
    }

    private static void recordVillagerKill(ServerPlayer player) {
        recordVillagerKillLocal(player);
        ClanData.forNearbyMembers(player, SamuelQuests::recordVillagerKillLocal);
    }

    private static void recordVillagerKillLocal(ServerPlayer player) {
        AttachmentTarget data = (AttachmentTarget) player;
        long now = player.server.overworld().getGameTime();
        List<Long> updated = new ArrayList<>(data.getAttachedOrCreate(ModAttachments.SAMUEL_VILLAGER_KILL_TIMES)
                .stream().filter(time -> time > now - 5L * 60L * 20L && time <= now).toList());
        updated.add(now);
        data.setAttached(ModAttachments.SAMUEL_VILLAGER_KILL_TIMES, List.copyOf(updated));
        if (updated.size() >= 4) syncProgress(player, "destrua_membrana", 1);
    }

    public static void recordRitualCast(ServerPlayer player, RitualDefinition ritual) {
        if (ritual == RitualDefinition.CICATRIZATION) progress(player, "envelhecer_ferimento");
        if (ritual == RitualDefinition.UNCONTROLLABLE_HATE
                || ritual == RitualDefinition.BLOOD_ARMOR
                || ritual == RitualDefinition.ATROCIOUS_WEAPON) {
            long now = player.level().getGameTime();
            if (((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.HATE_UNTIL_TICK) > now
                    && player.hasEffect(ModEffects.BLOOD_ARMOR)) {
                for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                    if (WeaponData.temporaryEffect(player.getInventory().getItem(slot), now, "atrocious")) {
                        progress(player, "envolto_odio");
                        break;
                    }
                }
            }
        }
    }

    public static void recordFoodConsumed(ServerPlayer player, ItemStack stack) {
        if (stack.is(ModItems.GANJA)) progress(player, "tapa_pantera");
        if (stack.is(ModItems.PACOCA)) progress(player, "amante_pacoca");
    }

    public static void recordLanternLit(ServerPlayer player) {
        DailyQuests.lantern(player);
        progress(player, "faca_luz");
        progress(player, "iluminado");
    }

    public static void recordChestOpened(ServerPlayer player) {
        progress(player, "tigrinho");
    }

    public static void recordMembraneScan(ServerPlayer player, int stage) {
        if (stage >= 4) progress(player, "fim_linha");
        if (stage <= 0) return;
        recordMembraneArea(player, player);
        ClanData.forNearbyMembers(player, other -> recordMembraneArea(other, player));
    }

    private static void recordMembraneArea(ServerPlayer player, ServerPlayer scanner) {
        AttachmentTarget data = (AttachmentTarget) player;
        List<String> scanned = data.getAttachedOrCreate(ModAttachments.SAMUEL_SCANNED_AREAS);
        if (scanned.size() >= 3) return;
        BlockPos pos = scanner.blockPosition();
        String dimension = scanner.level().dimension().location().toString();
        for (String area : scanned) {
            String[] parts = area.split("\\|");
            if (parts.length != 3 || !dimension.equals(parts[0])) continue;
            try {
                long dx = pos.getX() - Long.parseLong(parts[1]);
                long dz = pos.getZ() - Long.parseLong(parts[2]);
                if (dx * dx + dz * dz < 64L * 64L) return;
            } catch (NumberFormatException ignored) {
                // Dados antigos ou inválidos não impedem um novo escaneamento.
            }
        }
        List<String> updated = new ArrayList<>(scanned);
        updated.add(dimension + "|" + pos.getX() + "|" + pos.getZ());
        data.setAttached(ModAttachments.SAMUEL_SCANNED_AREAS, List.copyOf(updated));
        syncProgress(player, "reconhecimento", progressOf(player, "reconhecimento") + 1);
        player.displayClientMessage(Component.literal("C.R.I.S: área com membrana danificada registrada ("
                + Math.min(updated.size(), 3) + "/3)"), true);
    }

    private static void progress(ServerPlayer player, String key) {
        syncProgress(player, key, progressOf(player, key) + 1);
        ClanData.forNearbyMembers(player, other ->
                syncProgress(other, key, progressOf(other, key) + 1));
    }

    public static void recordCicatrizationTarget(ServerPlayer player, LivingEntity target) {
        if (target.getType() == ModEntities.BLOOD_ZOMBIE
                || target.getType() == ModEntities.SPINY_BLOOD_ZOMBIE
                || target.getType() == ModEntities.BESTIAL_BLOOD_ZOMBIE)
            progress(player, "infeccionamento");
    }

    public static void syncCarnicalDocuments(ServerPlayer player) {
        syncProgress(player, "casa_batista", MissionProgress.countDocuments(player, "carnical"));
    }

    public static void syncStructureEntries(ServerPlayer player) {
        List<String> visited = ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.ENTERED_STRUCTURE_MOBS);
        int progress = 0;
        for (String element : List.of("sangue", "energia", "morte", "conhecimento")) {
            String prefix = "espiral_arsenal:" + element + "/";
            progress += Math.min(2, (int) visited.stream().filter(key -> key.startsWith(prefix)).count());
        }
        syncProgress(player, "desbravador", progress);
    }

    private static void syncInventoryQuests(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isAlive() && !isQuestCompleted(player, "o_inquebravel")
                    && ArmorQuestRequirements.fullyEnchanted(player::getItemBySlot))
                syncProgressShared(player, "o_inquebravel", 1);
            List<String> collected = new ArrayList<>(((AttachmentTarget) player)
                    .getAttachedOrCreate(ModAttachments.SAMUEL_COLLECTED_ITEMS));
            boolean changed = false;
            int lodoCount = 0;
            int[] arcadeCounts = new int[ARCADE_ITEMS.length];
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (stack.isEmpty()) continue;
                if (!stack.is(ModItems.SEVERED_FINGER) && WeaponData.itemRitual(stack) != null) syncProgressShared(player, "ritualistica", 1);
                if (stack.is(ModBlocks.LODO.asItem())) lodoCount += stack.getCount();
                String collectible = fiveItemKey(stack);
                if (collectible != null && !collected.contains(collectible)) {
                    collected.add(collectible);
                    changed = true;
                }
                for (int arcade = 0; arcade < ARCADE_ITEMS.length; arcade++) {
                    if (!stack.is(ARCADE_ITEMS[arcade])) continue;
                    arcadeCounts[arcade] += stack.getCount();
                }
            }
            for (int arcade = 0; arcade < ARCADE_ITEMS.length; arcade++) {
                for (int copy = 1; copy <= Math.min(2, arcadeCounts[arcade]); copy++) {
                    String key = "arcade_" + arcade + ":" + copy;
                    if (!collected.contains(key)) {
                        collected.add(key);
                        changed = true;
                    }
                }
            }
            if (changed) {
                List<String> previous = ((AttachmentTarget) player)
                        .getAttachedOrCreate(ModAttachments.SAMUEL_COLLECTED_ITEMS);
                List<String> additions = collected.stream().filter(key -> !previous.contains(key)).toList();
                ((AttachmentTarget) player).setAttached(ModAttachments.SAMUEL_COLLECTED_ITEMS,
                        List.copyOf(collected));
                ClanData.forNearbyMembers(player, other -> shareCollectedItems(other, additions));
            }
            syncProgress(player, "os_cinco", (int) collected.stream().filter(key -> key.startsWith("cinco_")).count());
            syncProgress(player, "retro_gamer", (int) collected.stream().filter(key -> key.startsWith("arcade_")).count());
            syncProgressShared(player, "maniaco_lodo", lodoCount);
            syncCarnicalDocuments(player);
            syncRitualLearning(player);
            if (SYNCED_STRUCTURE_PLAYERS.add(player.getUUID())) syncStructureEntries(player);
            if (SYNCED_ADVANCEMENT_PLAYERS.add(player.getUUID())) {
                QuestAdvancements.unlockRoot(player);
                for (Mission mission : MISSIONS) {
                    if (isQuestCompleted(player, mission.key)) QuestAdvancements.award(player, mission.key);
                }
            }
        }
    }

    private static void shareCollectedItems(ServerPlayer player, List<String> additions) {
        AttachmentTarget data = (AttachmentTarget) player;
        List<String> collected = new ArrayList<>(data.getAttachedOrCreate(ModAttachments.SAMUEL_COLLECTED_ITEMS));
        boolean changed = false;
        for (String key : additions) if (!collected.contains(key)) {
            collected.add(key);
            changed = true;
        }
        if (!changed) return;
        data.setAttached(ModAttachments.SAMUEL_COLLECTED_ITEMS, List.copyOf(collected));
        syncProgress(player, "os_cinco", (int) collected.stream().filter(key -> key.startsWith("cinco_")).count());
        syncProgress(player, "retro_gamer", (int) collected.stream().filter(key -> key.startsWith("arcade_")).count());
    }

    private static void syncRitualLearning(ServerPlayer player) {
        Set<String> learned = new HashSet<>(RitualManager.learnedIds(player));
        int standard = 0;
        int disciple = 0;
        int trueForm = 0;
        for (RitualDefinition ritual : RitualDefinition.values()) {
            int copies = RitualManager.paperCount(player, ritual);
            if (learned.contains(ritual.id()) && copies >=
                    (ritual.element() == ElementType.FEAR ? 3 : 1)) standard++;
            if (RitualVersion.documented(ritual) && learned.contains(ritual.id())) {
                if (copies >= RitualVersion.DISCENTE.papers()) disciple++;
                if (copies >= RitualVersion.VERDADEIRO.papers()) trueForm++;
            }
        }
        syncProgressShared(player, "catalogador", standard);
        syncProgressShared(player, "caligrafo", disciple);
        syncProgressShared(player, "tal_qual_kian", trueForm);
    }

    private static String fiveItemKey(ItemStack stack) {
        if (stack.is(ModItems.PISTOLA_DARA)) return "cinco_pistola";
        if (stack.is(ModItems.TACO)) return "cinco_taco";
        if (stack.is(ModItems.SKATE)) return "cinco_skate";
        if (stack.is(ModItems.LEONORA)) return "cinco_leonora";
        return null;
    }

    private static void syncProgress(ServerPlayer player, String key, int count) {
        Mission mission = mission(key);
        if (mission == null) return;
        int previous = progressOf(player, key);
        int next = Math.min(mission.count, Math.max(previous, count));
        if (next == previous) return;
        ((AttachmentTarget) player).setAttached(ModAttachments.SAMUEL_QUEST_PROGRESS,
                QuestLedger.advance(state(player), key, next, mission.count));
        if (next == mission.count) {
            QuestAdvancements.award(player, key);
            player.sendSystemMessage(Component.literal("§aMissão concluída: " + mission.title + ". Resgate com Samuel."));
        }
    }

    private static void syncProgressShared(ServerPlayer player, String key, int count) {
        int previous = progressOf(player, key);
        syncProgress(player, key, count);
        int gained = progressOf(player, key) - previous;
        if (gained > 0) ClanData.forNearbyMembers(player, other ->
                syncProgress(other, key, progressOf(other, key) + gained));
    }

    private enum RewardKind {
        NONE, CREDITS, KEY, ARCADE, XP, XP_THREE, XP_FIVE, XP_TEN,
        BLOOD_FLASK, HATRED_JEWEL, REGENERATION, NIGHT_VISION,
        XP_TWO, HERO, PACOCA, AXOLOTL, SHOCKWAVE, TNT_RANDOM
    }

    private record Mission(String key, String title, String taskTitle, int count, Item icon,
                           RewardKind reward, List<String> description, String subtitle) {
        private Mission(String key, String title, String taskTitle, int count, Item icon,
                        RewardKind reward, List<String> description) {
            this(key, title, taskTitle, count, icon, reward, description, "");
        }
    }

    private static final List<Mission> MISSIONS = List.of(
            new Mission("reconhecimento", "Reconhecimento de área", "Escaneie 3 áreas distintas", 3,
                    ModItems.MEMBRANE_METER, RewardKind.NONE, List.of(
                    "A membrana separa a realidade do Outro Lado. O medo a enfraquece e uma névoa toma os locais afetados.",
                    "Use o medidor de membrana em três locais danificados, separados por pelo menos 64 blocos.",
                    "§2Verde§0: sem influência paranormal.",
                    "§eAmarelo§0: a membrana está sendo afetada.",
                    "§6Alaranjado§0: criaturas recebem Regeneração.",
                    "§cLaranja§0: criaturas recebem Força.",
                    "§4Vermelho§0: criaturas causam mais dano e recebem Regeneração II.")),
            new Mission("corrupcao", "Corrupção da realidade", "Elimine 8 criaturas corrompidas", 8,
                    ModBlocks.BUFFALO_SKULL.asItem(), RewardKind.KEY,
                    List.of("Elimine Zoglins, Zamblins ou Zuffalins corrompidos pelo paranormal.",
                            "Recompensa: 1 chave elemental aleatória.")),
            new Mission("sanatorio", "Investigue o Sanatório", "Colete 4 documentos do Sanatório", 4,
                    ModItems.CHAVE_SANATORIO, RewardKind.XP,
                    List.of("Fale com Veríssimo e investigue os documentos do Sanatório.",
                            "Ative o totem com a Chave do Sanatório e encontre 4 documentos na estrutura.",
                            "Recompensa: 10 níveis de XP.")),
            new Mission("sangue_inicio", "Tudo começa pelo sangue", "Elimine 1 criatura de Sangue", 1,
                    ModBlocks.REWARD_CHEST_BLOOD.asItem(), RewardKind.BLOOD_FLASK,
                    List.of("A manifestação mais comum na realidade.", "Recompensa: 1 Frasco elemental de Sangue.")),
            new Mission("envolto_odio", "Envolto em ódio", "Use Ódio Incontrolável, Armadura de Sangue e Arma Atroz simultaneamente", 1,
                    ModItems.JOIA_PRINCIPE_DO_ODIO, RewardKind.HATRED_JEWEL,
                    List.of("Torne-se Um com o sangue.",
                            "Recompensa: Joia do Príncipe do Ódio.")),
            new Mission("envelhecer_ferimento", "Envelhecer ferimento", "Use o ritual Cicatrização", 1,
                    ModItems.BANDAGEM, RewardKind.REGENERATION,
                    List.of("Envelheça um ferimento para se curar.",
                            "Recompensa: Poção de Regeneração e 3 níveis de XP.")),
            new Mission("proprio_veneno", "Faça ele sentir do próprio veneno", "Exploda um Anárquico Descontrolado com TNT", 1,
                    Items.TNT, RewardKind.TNT_RANDOM,
                    List.of("HAH4haH4H4")),
            new Mission("destrua_membrana", "Destrua a membrana", "Mate 4 aldeões em menos de 5 minutos", 1,
                    Items.ENDER_EYE, RewardKind.XP_TWO,
                    List.of("Faça a névoa tomar conta de um vilarejo.",
                            "Os quatro abates precisam ocorrer dentro de uma janela de 5 minutos.",
                            "Recompensa: 2 níveis de XP.")),
            new Mission("heroi_vila", "Herói da vila", "Mate uma criatura que esteja causando medo em um aldeão", 1,
                    Items.EMERALD, RewardKind.HERO,
                    List.of("Acabe com o medo do vilarejo.",
                            "Recompensa: 5 níveis de XP e 5 créditos.")),
            new Mission("tapa_pantera", "Dê um tapa na pantera", "Fume uma Ganja", 1,
                    ModItems.GANJA, RewardKind.PACOCA,
                    List.of("Você pode encontrar essa erva natural rica em THC na venda do Chico.",
                            "Recompensa: 1 paçoca."), "Acende, puxa, prende e passa"),
            new Mission("amante_pacoca", "Amante de paçoca", "Coma 18 paçocas", 18,
                    ModItems.PACOCA, RewardKind.AXOLOTL,
                    List.of("Recompensa: 1 balde com axolote."), "Às vezes 18 paçocas é janta"),
            new Mission("amalgama_lodo", "Amálgama de Lodo", "Mate 1 Lurdete e Aninha", 1,
                    ModBlocks.TOTEM_SANATORIO.asItem(), RewardKind.SHOCKWAVE,
                    List.of("Converse com Veríssimo para receber a chave do Sanatório.",
                            "Use a chave no totem do Sanatório para iniciar a missão e derrote Lurdete e Aninha.",
                            "Recompensa: ritual Onda de Choque."), "Lurdete e Aninha"),
            new Mission("aracnasita", "Aracnasita", "Mate uma Aracnasita", 1,
                    ModBlocks.ARACNASITA_TOTEM.asItem(), RewardKind.XP_TEN,
                    List.of("Vá ao ninho de aranhas e ative o totem da Aracnasita com a chave recebida do Veríssimo.",
                            "Recompensa: 10 níveis de XP."), "Aranha gigante"),
            new Mission("ritualistica", "Ritualística", "Coloque um ritual em um item com Ritualística", 1,
                    ModItems.ANTENA, RewardKind.XP_THREE,
                    List.of("Imbua um item com a maldição Ritualística.", "Recompensa: 3 níveis de XP; 3% de chance de chave de Conhecimento.")),
            new Mission("infeccionamento", "Infeccionamento de feridas", "Use Cicatrização em um zumbi de sangue", 1,
                    Items.SKELETON_SKULL, RewardKind.XP_THREE,
                    List.of("Use Cicatrização em um zumbi de sangue.", "Recompensa: 3 níveis de XP; 3% de chance de chave de Sangue.")),
            new Mission("os_cinco", "Os cinco!", "Colete as quatro armas dos Cinco", 4,
                    ModItems.LEONORA, RewardKind.XP_TEN,
                    List.of("Colete a pistola da Dara, o taco e o skate do Xande e a Leonora.", "Recompensa: 10 níveis de XP.")),
            new Mission("casa_batista", "Investigue a casa da família Batista", "Colete 4 documentos da mansão", 4,
                    ModItems.CHAVE_CARNICAL, RewardKind.XP_TEN,
                    List.of("Encontre quatro documentos distintos na mansão do Carniçal.",
                            "Recompensa: 10 níveis de XP; 3% de chance de chave de Morte.")),
            new Mission("maniaco_lodo", "Maníaco do lodo", "Tenha 32 lodos no inventário", 32,
                    ModBlocks.LODO.asItem(), RewardKind.XP_FIVE,
                    List.of("Colete 32 blocos de lodo.", "Recompensa: 5 níveis de XP; 3% de chance de chave de Morte.")),
            new Mission("fim_linha", "Fim da linha", "Escaneie uma membrana no estágio 4 ou superior", 1,
                    ModItems.MEMBRANE_METER, RewardKind.XP_FIVE,
                    List.of("Escaneie um local em que a membrana esteja no estágio 4 ou superior.",
                            "Recompensa: 5 níveis de XP.")),
            new Mission("retro_gamer", "Retro gamer", "Adquira 2 de cada arcade", 8,
                    ModBlocks.ARCADE_TETRIS.asItem(), RewardKind.XP_TEN,
                    List.of("Adquira duas unidades de cada um dos quatro arcades.", "Recompensa: 10 níveis de XP.")),
            new Mission("iluminado", "O iluminado", "Acenda 50 lampiões apagados", 50,
                    Items.SHROOMLIGHT, RewardKind.XP_TEN,
                    List.of("Acenda cinquenta lampiões apagados.", "Recompensa: 10 níveis de XP.")),
            new Mission("desbravador", "Desbravador de membranas", "Entre em 2 estruturas de cada elemento", 8,
                    Items.COBWEB, RewardKind.XP_TEN,
                    List.of("Entre em duas estruturas de Sangue, Energia, Morte e Conhecimento.",
                            "Recompensa: 10 níveis de XP; 3% de chance de uma chave elemental.")),
            new Mission("faca_sangrar", "Faça eles sangrarem", "Mate 10 criaturas com o Machado", 10,
                    ModItems.MACHADO_DE_SANGUE, RewardKind.XP_FIVE,
                    List.of("Mate 10 criaturas usando o Machado.",
                            "Recompensa: 5 níveis de XP; 3% de chance de chave de Sangue."),
                    "Envolva seu machado em ódio"),
            new Mission("machado_diabolico", "Machado Diabólico", "Mate 1 Wither com o Machado de Sangue", 1,
                    ModItems.MACHADO_DEMONIO, RewardKind.XP_TEN,
                    List.of("Mate um Wither usando o Machado de Sangue.",
                            "Recompensa: 10 níveis de XP; 3% de chance de chave de Sangue."), "Carnificina…"),
            new Mission("catalogador", "Catalogador", "Aprenda todos os rituais Padrão",
                    RitualDefinition.values().length, ModItems.ritualPaper(RitualDefinition.FEAR_BLADE),
                    RewardKind.XP_TEN, List.of("Aprenda todos os rituais em suas versões Padrão.",
                            "Recompensa: 10 níveis de XP."), "Saber tudo nem sempre é perder tudo"),
            new Mission("caligrafo", "Calígrafo", "Aprenda todas as versões Discente",
                    DOCUMENTED_RITUAL_COUNT, ModBlocks.RITUAL_BENCH.asItem(), RewardKind.XP_TEN,
                    List.of("Aprenda a versão Discente de todos os rituais que possuem essa versão.",
                            "Recompensa: 10 níveis de XP."), "Mensageiro do Outro Lado"),
            new Mission("tal_qual_kian", "Tal qual Kian", "Aprenda todas as versões Verdadeiras",
                    DOCUMENTED_RITUAL_COUNT, ModBlocks.RITUAL_BENCH.asItem(), RewardKind.XP_TEN,
                    List.of("Aprenda a versão Verdadeira de todos os rituais que possuem essa versão.",
                            "Recompensa: 10 níveis de XP."), "O verdadeiro poder dos rituais"),
            new Mission("joelho_jogador", "Joelho de jogador", "Quebre uma porta de uma estrutura", 1,
                    Items.OAK_DOOR, RewardKind.XP_THREE,
                    List.of("Thiago? É você?", "Quebre uma porta de uma estrutura do mod.",
                    "Recompensa: 3 níveis de XP."), "Thiagão?"),
            new Mission("o_inquebravel", "O Inquebrável",
                    "Equipe as quatro peças de armadura com Proteção IV e Inquebrável III", 1,
                    Items.NETHERITE_CHESTPLATE, RewardKind.XP_TEN,
                    List.of("Tenha todas as peças de sua armadura encantadas com Proteção IV e Inquebrável III.",
                            "As quatro peças devem estar equipadas ao mesmo tempo.",
                            "Recompensa: 10 níveis de XP."), "Bran de Treb Ciach")
    );
}
