package dev.espiral.arsenal.system;

import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.item.CommonFirearmItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.ArrayList;
import java.util.List;

public final class RewardChestLoot {
    private static final int REWARDS_PER_OPENING = 3;
    private static final int CREDIT_REWARD_WEIGHT = 3;

    private RewardChestLoot() {}

    public static List<ItemStack> roll(RandomSource random, ElementType element, int nex) {
        if (element == ElementType.FEAR) throw new IllegalArgumentException("Não existe baú de Medo");
        int category = rollCategory(random, nex);
        List<ItemStack> pool = switch (category) {
            case 0 -> skills(element);
            case 1 -> weapons(element);
            default -> rituals(element);
        };
        List<ItemStack> available = new ArrayList<>(pool);
        List<ItemStack> rewards = new ArrayList<>(REWARDS_PER_OPENING);
        for (int index = 0; index < REWARDS_PER_OPENING; index++) {
            if (available.isEmpty()) available.addAll(pool);
            rewards.add(available.remove(weightedIndex(random, available, category)).copy());
        }
        return rewards;
    }

    /** NEX 30 gives a 10% weapon-category chance, NEX 99 gives 33%. */
    public static double weaponCategoryChance(int nex) {
        return Math.max(0, Math.min(99, nex)) / 300.0D;
    }

    static int rollCategory(RandomSource random, int nex) {
        if (random.nextDouble() < weaponCategoryChance(nex)) return 1;
        return random.nextBoolean() ? 0 : 2;
    }

    private static int weightedIndex(RandomSource random, List<ItemStack> available, int category) {
        int total = 0;
        for (ItemStack stack : available) total += rewardWeight(stack, category);
        int roll = random.nextInt(total);
        for (int index = 0; index < available.size(); index++) {
            roll -= rewardWeight(available.get(index), category);
            if (roll < 0) return index;
        }
        throw new IllegalStateException("Baú elemental sem recompensa válida");
    }

    private static int rewardWeight(ItemStack stack, int category) {
        // Credits used to have the same weight as common loot in every category.
        if (stack.is(ModItems.CREDITOS)) return CREDIT_REWARD_WEIGHT;
        if (category == 1) return weaponWeight(stack);
        if (category == 2) {
            for (RitualDefinition ritual : RitualDefinition.values()) {
                if (stack.is(ModItems.ritualPaper(ritual))) return ritualWeight(ritual);
            }
        }
        return 12;
    }

    private static int weaponWeight(ItemStack stack) {
        Item item = stack.getItem();
        if (!WeaponData.isWeapon(stack)) return 12;
        // A probabilidade cai com o dano máximo da arma, inclusive modificações e encantamentos.
        double damage;
        if (item instanceof CommonFirearmItem firearm) damage = firearm.damage();
        else if (item == ModItems.ARCABUZ) damage = 25.0D;
        else if (item == ModItems.DOZE_BORIS) damage = 14.0D;
        else if (item == ModItems.DOZE_SANGUE) damage = 18.0D;
        else if (item == ModItems.DOZE_ALHEIA) damage = 16.0D;
        else if (item == Items.BOW) damage = 6.0D + EnchantmentHelper.getItemEnchantmentLevel(
                Enchantments.POWER_ARROWS, stack) * 1.5D;
        else damage = Math.max(1.0D, DamageCalculator.itemAttributeValue(stack, Attributes.ATTACK_DAMAGE, 1.0D));
        if (WeaponData.has(stack, ModificationType.LETHAL)) damage += 3.0D;
        if (WeaponData.has(stack, CurseType.ENERGETIC) || WeaponData.has(stack, CurseType.PREDATORY)
                || WeaponData.has(stack, CurseType.TIMELESS)) damage += 2.0D;
        return Math.max(1, Math.min(20, (int) Math.round(24.0D - damage * 1.1D)));
    }

    public static int ritualWeight(RitualDefinition ritual) {
        // Custo alto geralmente indica um ritual mais poderoso. As exceções abaixo
        // causam dano alto mesmo com custo menor.
        if (ritual.effortCost() >= 7 || ritual == RitualDefinition.BLOOD_LANCE
                || ritual == RitualDefinition.DISPEL_SPIRITS) return 1;
        if (ritual.effortCost() >= 5) return 4;
        return 12;
    }

    private static List<ItemStack> skills(ElementType element) {
        List<ItemStack> pool = new ArrayList<>();
        switch (element) {
            case KNOWLEDGE -> addSkills(pool, SkillDefinition.PARANORMAL_TOOL,
                    SkillDefinition.POTENT_RITUAL, SkillDefinition.SPECIALIST_KNOWLEDGE,
                    SkillDefinition.FIRST_IMPRESSION, SkillDefinition.OPPRESSIVE_STRIKE,
                    SkillDefinition.HIDDEN_KNOWLEDGE, SkillDefinition.APPLIED_BALLISTICS,
                    SkillDefinition.PERCEPTIVE_INVESTIGATOR, SkillDefinition.SHELL_LOADER);
            case ENERGY -> addSkills(pool, SkillDefinition.HIGH_SPEED,
                    SkillDefinition.FAST_ATTACK, SkillDefinition.COUNTER_ATTACKER,
                    SkillDefinition.SPECIALIST_ENERGY, SkillDefinition.DODGER,
                    SkillDefinition.PARANORMAL_TOOL, SkillDefinition.OPPRESSIVE_STRIKE,
                    SkillDefinition.POTENT_RITUAL, SkillDefinition.HOLD_TRIGGER);
            case DEATH -> addSkills(pool, SkillDefinition.SPECIALIST_DEATH,
                    SkillDefinition.POTENT_RITUAL, SkillDefinition.PARANORMAL_TOOL,
                    SkillDefinition.BLOCKER, SkillDefinition.HEAVY_ARMOR,
                    SkillDefinition.APPLIED_BALLISTICS, SkillDefinition.HOLD_TRIGGER,
                    SkillDefinition.OPPRESSIVE_STRIKE, SkillDefinition.ORDER_MEMBER, SkillDefinition.WAR_TANK_DEFENSE);
            case BLOOD -> addSkills(pool, SkillDefinition.FAST_ATTACK,
                    SkillDefinition.PARANORMAL_TOOL, SkillDefinition.HEAVY_STRIKE,
                    SkillDefinition.MARTIAL_ARTIST, SkillDefinition.BLOCKER,
                    SkillDefinition.HEAVY_ARMOR, SkillDefinition.SPECIALIST_BLOOD,
                    SkillDefinition.OUTCAST, SkillDefinition.COUNTER_ATTACKER, SkillDefinition.WAR_TANK_DEFENSE);
            case FEAR -> throw new IllegalArgumentException("Não existe baú de Medo");
        }
        addCredits(pool, 16, 12, 8, 6);
        pool.add(stack(ModItems.elementalFlask(element), 1));
        switch (element) {
            case KNOWLEDGE -> addComponents(pool, 3, "tomo_de_conhecimento",
                    "anel_do_conhecimento", "pergaminho_de_conhecimento");
            case ENERGY -> addComponents(pool, 3, "lsd", "pilha_9v", "lampada_led");
            case DEATH -> addComponents(pool, 3, "cranio_consumido", "osso_com_lodo", "frasco_de_lodo");
            case BLOOD -> addComponents(pool, 3, "carne_de_zumbi_de_sangue",
                    "coracao_de_sangue", "olho_de_sangue");
            case FEAR -> throw new IllegalArgumentException("Não existe baú de Medo");
        }
        return pool;
    }

    private static List<ItemStack> weapons(ElementType element) {
        List<ItemStack> pool = new ArrayList<>();
        switch (element) {
            case KNOWLEDGE -> {
                pool.add(stack(ModItems.ANTENA, 1));
                pool.add(weapon(ModItems.KATANA_XENO, CurseType.USURPER, CurseType.SNEAKY));
                pool.add(weapon(Items.IRON_SWORD, CurseType.USURPER, CurseType.SNEAKY));
                pool.add(stack(ModItems.KATANA_ANDRE, 1));
                pool.add(weapon(ModItems.MACE, CurseType.SNEAKY));
                pool.add(weapon(ModItems.DAGGER, CurseType.SNEAKY, CurseType.SHADOWY));
                pool.add(weapon(ModItems.COMMON_SWORD, ModificationType.LETHAL, CurseType.SHADOWY));
                pool.add(modified(Items.DIAMOND_AXE, ModificationType.DANGEROUS, ModificationType.PRECISE));
                pool.add(weapon(ModItems.RIFLE, CurseType.SNEAKY));
                pool.add(weapon(Items.GOLDEN_AXE, CurseType.RITUALISTIC, CurseType.SHADOWY));
                pool.add(stack(ModItems.PUNHAL_X, 1));
                pool.add(modified(Items.DIAMOND_PICKAXE, ModificationType.LAPIDARY, ModificationType.LUCKY));
                pool.add(weapon(ModItems.COMMON_SWORD, CurseType.RITUALISTIC));
                pool.add(weapon(Items.GOLDEN_SWORD, CurseType.RITUALISTIC,
                        CurseType.SHADOWY, CurseType.SNEAKY));
                addWeaponComponents(pool, "tomo_de_conhecimento", "anel_do_conhecimento",
                        "pergaminho_de_conhecimento");
            }
            case ENERGY -> {
                pool.add(stack(ModItems.ARCABUZ, 1));
                pool.add(weapon(ModItems.RIFLE, CurseType.SCORCHING));
                pool.add(stack(ModItems.MANOPLAS, 1));
                pool.add(weapon(Items.DIAMOND_PICKAXE, CurseType.ENERGETIC));
                pool.add(weapon(ModItems.KATANA_XENO, CurseType.VOLATILE, CurseType.LUCKY_STRIKE));
                pool.add(weapon(ModItems.REVOLVER, CurseType.ENERGETIC, CurseType.SCORCHING));
                pool.add(weapon(ModItems.MACE, CurseType.VOLATILE, CurseType.SCORCHING));
                pool.add(stack(Items.NETHERITE_HOE, 1));
                pool.add(weapon(ModItems.PISTOL, CurseType.VOLATILE, CurseType.ENERGETIC));
                pool.add(weapon(Items.DIAMOND_SWORD, CurseType.LUCKY_STRIKE));
                pool.add(weapon(ModItems.SHOTGUN, CurseType.ENERGETIC, CurseType.SCORCHING));
                pool.add(weapon(ModItems.ASSAULT_RIFLE, CurseType.ENERGETIC));
                pool.add(weapon(ModItems.DAGGER, ModificationType.BALANCED, CurseType.VOLATILE));
                addWeaponComponents(pool, "lsd", "pilha_9v", "lampada_led");
            }
            case DEATH -> {
                pool.add(weapon(ModItems.PISTOL, CurseType.TIMELESS));
                pool.add(weapon(ModItems.REVOLVER, CurseType.EROSIVE));
                pool.add(weapon(Items.DIAMOND_AXE, CurseType.VITAL));
                pool.add(weapon(ModItems.SHOTGUN, CurseType.VITAL, CurseType.EROSIVE));
                pool.add(weapon(ModItems.DAGGER, CurseType.PARALYZING));
                pool.add(weapon(Items.IRON_SWORD, CurseType.VITAL));
                pool.add(modified(ModItems.MACHADO, ModificationType.PRECISE, ModificationType.DANGEROUS));
                pool.add(weapon(ModItems.SLEDGEHAMMER, CurseType.PARALYZING, CurseType.EROSIVE));
                pool.add(weapon(Items.DIAMOND_SWORD, CurseType.EROSIVE));
                pool.add(weapon(ModItems.COMMON_AXE, CurseType.TIMELESS, CurseType.EROSIVE));
                pool.add(stack(ModItems.KEMI, 1));
                pool.add(weapon(Items.STONE_SWORD, CurseType.VITAL,
                        CurseType.TIMELESS, CurseType.EROSIVE));
                pool.add(weapon(ModItems.REVOLVER, CurseType.PARALYZING, CurseType.TIMELESS));
                pool.add(weapon(ModItems.SPEAR, CurseType.PARALYZING, CurseType.TIMELESS));
                addWeaponComponents(pool, "cranio_consumido", "osso_com_lodo", "frasco_de_lodo");
            }
            case BLOOD -> {
                pool.add(stack(ModItems.AGUIAR, 1));
                pool.add(weapon(ModItems.COMMON_SWORD, ModificationType.LETHAL, CurseType.DEVOURING));
                pool.add(weapon(Items.IRON_AXE, CurseType.PREDATORY));
                pool.add(stack(ModItems.DOZE_SANGUE, 1));
                pool.add(weapon(ModItems.SHOTGUN, CurseType.PREDATORY, CurseType.BLOODTHIRSTY));
                pool.add(weapon(Items.GOLDEN_AXE, CurseType.PREDATORY,
                        CurseType.DEVOURING, CurseType.BLOODTHIRSTY));
                pool.add(weapon(ModItems.MACHADO, CurseType.DEVOURING));
                pool.add(weapon(Items.IRON_SWORD, CurseType.DEVOURING, CurseType.BLOODTHIRSTY));
                pool.add(modified(Items.TRIDENT, ModificationType.PRECISE));
                ItemStack bow = weapon(Items.BOW, CurseType.DEVOURING, CurseType.BLOODTHIRSTY);
                bow.enchant(Enchantments.VANISHING_CURSE, 1);
                bow.enchant(Enchantments.POWER_ARROWS, 5);
                bow.enchant(Enchantments.FLAMING_ARROWS, 1);
                bow.enchant(Enchantments.UNBREAKING, 2);
                bow.enchant(Enchantments.MENDING, 1);
                pool.add(bow);
                pool.add(weapon(ModItems.REVOLVER, CurseType.BLOODTHIRSTY));
                pool.add(weapon(ModItems.REVOLVER, CurseType.PREDATORY));
                pool.add(weapon(ModItems.MACE, CurseType.DEVOURING, CurseType.VITALITY));
                pool.add(weapon(ModItems.RIFLE, CurseType.VITALITY));
                addWeaponComponents(pool, "carne_de_zumbi_de_sangue",
                        "olho_de_sangue", "coracao_de_sangue");
            }
            case FEAR -> throw new IllegalArgumentException("Não existe baú de Medo");
        }
        pool.add(stack(ModItems.elementalFlask(element), 1));
        pool.add(stack(Items.NETHERITE_SCRAP, 1));
        addCredits(pool, 10, 8);
        return pool;
    }

    private static List<ItemStack> rituals(ElementType element) {
        List<ItemStack> pool = new ArrayList<>();
        for (RitualDefinition ritual : RitualDefinition.values()) {
            if (ritual.element() == element) pool.add(stack(ModItems.ritualPaper(ritual), 1));
        }
        switch (element) {
            case KNOWLEDGE -> addRitualComponents(pool, "tomo_de_conhecimento",
                    "anel_do_conhecimento", "pergaminho_de_conhecimento");
            case ENERGY -> addRitualComponents(pool, "lsd", "pilha_9v", "lampada_led");
            case DEATH -> addRitualComponents(pool, "cranio_consumido", "osso_com_lodo", "frasco_de_lodo");
            case BLOOD -> addRitualComponents(pool, "carne_de_zumbi_de_sangue",
                    "olho_de_sangue", "coracao_de_sangue");
            case FEAR -> throw new IllegalArgumentException("Não existe baú de Medo");
        }
        pool.add(stack(ModItems.elementalFlask(element), 1));
        addCredits(pool, 12, 8);
        return pool;
    }

    private static void addSkills(List<ItemStack> pool, SkillDefinition... skills) {
        for (SkillDefinition skill : skills) pool.add(stack(ModItems.skillPaper(skill), 1));
    }

    private static void addCredits(List<ItemStack> pool, int... amounts) {
        for (int amount : amounts) pool.add(stack(ModItems.CREDITOS, amount));
    }

    private static void addComponents(List<ItemStack> pool, int count, String... ids) {
        for (String id : ids) pool.add(component(id, count));
    }

    private static void addWeaponComponents(List<ItemStack> pool, String first, String second, String third) {
        pool.add(component(third, 2));
        for (int count = 3; count <= 5; count++) addComponents(pool, count, first, second, third);
    }

    private static void addRitualComponents(List<ItemStack> pool, String first, String second, String third) {
        pool.add(component(third, 3));
        for (int count = 4; count <= 5; count++) addComponents(pool, count, first, second, third);
        addComponents(pool, 6, first, second);
    }

    private static ItemStack component(String id, int count) {
        Item item = ModItems.RITUAL_COMPONENTS.stream()
                .filter(candidate -> BuiltInRegistries.ITEM.getKey(candidate).getPath().equals(id))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Componente inexistente: " + id));
        return stack(item, count);
    }

    private static ItemStack stack(Item item, int count) {
        return new ItemStack(item, count);
    }

    private static ItemStack modified(Item item, ModificationType... modifications) {
        return upgraded(item, modifications, new CurseType[0]);
    }

    private static ItemStack weapon(Item item, CurseType... curses) {
        return upgraded(item, new ModificationType[0], curses);
    }

    private static ItemStack weapon(Item item, ModificationType modification, CurseType... curses) {
        return upgraded(item, new ModificationType[]{modification}, curses);
    }

    private static ItemStack upgraded(Item item, ModificationType[] modifications, CurseType[] curses) {
        ItemStack stack = new ItemStack(item);
        if (modifications.length > 0) {
            ListTag tags = new ListTag();
            for (ModificationType modification : modifications) tags.add(StringTag.valueOf(modification.id()));
            stack.getOrCreateTag().put("EspiralModifications", tags);
        }
        if (curses.length > 0) {
            ListTag tags = new ListTag();
            for (CurseType curse : curses) tags.add(StringTag.valueOf(curse.id()));
            stack.getOrCreateTag().put("EspiralCurses", tags);
        }
        return stack;
    }
}
