package dev.espiral.arsenal.system;

import dev.espiral.arsenal.item.BaseWeaponItem;
import dev.espiral.arsenal.item.CommonFirearmItem;
import dev.espiral.arsenal.item.FirearmController;
import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class WeaponData {
    private static final net.minecraft.tags.TagKey<Item> VANILLA_SWORDS = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM, dev.espiral.arsenal.EspiralArsenal.id("espadas_vanilla"));

    public static int baseCriticalPercent(ItemStack weapon) {
        if (weapon.is(Items.NETHERITE_SWORD)) return 20;
        return weapon.is(VANILLA_SWORDS) ? 10 : 5;
    }

    private static final String MODIFICATIONS_TAG = "EspiralModifications";
    private static final String CURSES_TAG = "EspiralCurses";
    private static final String RITUAL_ELEMENT_TAG = "EspiralTemporaryRitualElement";
    private static final String RITUAL_ELEMENT_UNTIL_TAG = "EspiralTemporaryRitualElementUntil";
    private static final String RITUAL_BONUS_TAG = "EspiralTemporaryRitualBonus";
    private static final String RITUAL_EFFECT_TAG = "EspiralTemporaryRitualEffect";
    private static final String SECONDARY_RITUAL_ELEMENT_TAG = "EspiralSecondaryRitualElement";
    private static final String SECONDARY_RITUAL_UNTIL_TAG = "EspiralSecondaryRitualUntil";
    private static final String SECONDARY_RITUAL_BONUS_TAG = "EspiralSecondaryRitualBonus";
    private static final String SECONDARY_RITUAL_EFFECT_TAG = "EspiralSecondaryRitualEffect";
    private static final String RITUAL_EFFECTS_TAG = "EspiralTemporaryRitualEffects";
    private static final String EFFECT_ELEMENT_TAG = "Element";
    private static final String EFFECT_UNTIL_TAG = "Until";
    private static final String EFFECT_BONUS_TAG = "Bonus";
    private static final String EFFECT_ID_TAG = "Effect";
    private static final String TEMPORARY_MODIFICATIONS_TAG = "EspiralTemporaryModifications";
    private static final String TEMPORARY_CURSES_TAG = "EspiralTemporaryCurses";
    private static final String ITEM_RITUAL_TAG = "EspiralItemRitual";

    private WeaponData() {}

    public static boolean isWeapon(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return item instanceof BaseWeaponItem || item instanceof CommonFirearmItem
                || item instanceof SwordItem || item instanceof AxeItem || item instanceof PickaxeItem
                || item instanceof BowItem || item instanceof CrossbowItem || item instanceof TridentItem
                || Set.of(
                "arcabuz", "doze_alheia", "doze_boris", "doze_sangue"
        ).contains(id);
    }

    public static boolean isMeleeWeapon(ItemStack stack) {
        // Mod melee weapons, including throwable axes, extend SwordItem.
        return !stack.isEmpty() && (stack.getItem() instanceof SwordItem
                || stack.getItem() instanceof AxeItem || stack.getItem() instanceof TridentItem);
    }

    public static boolean isRangedWeapon(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return stack.getItem() instanceof CommonFirearmItem
                || Set.of("arcabuz", "doze_alheia", "doze_boris", "doze_sangue", "aguiar", "aguiar_com_corda").contains(id);
    }

    @Nullable
    public static ElementType element(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (isWeapon(stack) && has(stack, CurseType.PREDATORY)) return ElementType.BLOOD;
        if (isWeapon(stack) && has(stack, CurseType.TIMELESS)) return ElementType.DEATH;
        if (isWeapon(stack) && has(stack, CurseType.VOLATILE)) return ElementType.ENERGY;
        var itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!itemId.getNamespace().equals("espiral_arsenal")) return null;
        String id = itemId.getPath();
        if (id.equals("lamina_do_medo")) return ElementType.FEAR;
        if (Set.of("machado", "katana_xeno", "1911", "pistola", "revolver", "sniper", "traje_aaron", "rifle", "fuzil",
                "espingarda", "punhal", "punhal_x", "espada", "lanca", "machado_comum",
                "massa", "marreta", "antena", "ereshkigal", "escudoskate",
                "leonora", "pistoladara", "taco", "machete", "soco_ingles", "facao", "canivete", "ak47", "uzi",
                "espingarda_cano_duplo", "espingarda_serrada", "glaive", "garrafa_quebrada", "bate_bucha", "sinalizador").contains(id)) return null;
        if (id.equals("kemi")) return ElementType.DEATH;
        if (Set.of("ademar", "machado_de_sangue", "machado_demonio", "figora", "doze_boris",
                "doze_sangue", "aguiar", "aguiar_com_corda", "bestial_contida", "bestial_descontrolada").contains(id)) {
            return ElementType.BLOOD;
        }
        if (Set.of("manoplas", "arcabuz", "doze_alheia", "katana_agata", "xenoblade").contains(id)) {
            return ElementType.ENERGY;
        }
        return ElementType.KNOWLEDGE;
    }

    public static int category(ItemStack stack) {
        return Math.max(0, Math.min(4, rawCategory(stack)));
    }

    private static int rawCategory(ItemStack stack) {
        int category = baseCategory(stack) + modifications(stack).size();
        int curses = curses(stack).size();
        if (curses > 0) category += 2 + curses - 1;
        return category;
    }

    public static int baseCategory(ItemStack stack) {
        var protection = dev.espiral.arsenal.item.Protection.of(stack);
        if (protection != null) return protection.category;
        var itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!itemId.getNamespace().equals("espiral_arsenal")) return vanillaCategory(stack.getItem());
        String id = itemId.getPath();
        if (Set.of("machete", "soco_ingles", "facao", "canivete", "traje_aaron", "garrafa_quebrada", "bate_bucha", "sinalizador").contains(id)) return 0;
        if (Set.of("ak47", "uzi", "espingarda_cano_duplo", "espingarda_serrada", "glaive").contains(id)) return 2;
        if (Set.of("kemi", "labirinto").contains(id)) return 4;
        if (Set.of("sniper", "antena", "ereshkigal").contains(id)) return 3;
        if (Set.of("rifle", "fuzil", "escudoskate", "pistoladara").contains(id)) return 2;
        if (Set.of("1911", "pistola", "revolver", "espingarda", "punhal", "espada",
                "lanca", "machado_comum", "massa", "marreta", "leonora", "taco").contains(id)) return 1;
        if (id.equals("katana_xeno")) return 1;
        if (Set.of("aguiar", "aguiar_com_corda", "manoplas", "machado", "katana_andre", "katana_agata", "alabarda_andre", "arcabuz", "doze_sangue", "punhal_x").contains(id)) return 2;
        if (Set.of("ademar", "machado_de_sangue", "figora", "doze_alheia", "xenoblade").contains(id)) return 3;
        if (id.equals("doze_boris")) return 4;
        return 4;
    }

    private static int vanillaCategory(Item item) {
        if (item instanceof TieredItem tiered) return tierCategory(tiered.getTier());
        if (item instanceof ArmorItem armor) {
            if (armor.getMaterial() == ArmorMaterials.NETHERITE
                    || armor.getMaterial() == ArmorMaterials.DIAMOND) return 1;
            return 0;
        }
        if (item instanceof BowItem) return 1;
        if (item instanceof CrossbowItem) return 2;
        if (item instanceof TridentItem) return 3;
        return 0;
    }

    private static int tierCategory(Tier tier) {
        if (tier == Tiers.WOOD || tier == Tiers.GOLD) return 0;
        if (tier == Tiers.STONE) return 0;
        if (tier == Tiers.IRON) return 1;
        if (tier == Tiers.DIAMOND) return 2;
        if (tier == Tiers.NETHERITE) return 3;
        return Math.max(0, Math.min(3, tier.getLevel() - 1));
    }

    public static EnumSet<ModificationType> modifications(ItemStack stack) {
        EnumSet<ModificationType> result = EnumSet.noneOf(ModificationType.class);
        for (String id : readStrings(stack, MODIFICATIONS_TAG)) {
            ModificationType type = ModificationType.byId(id);
            if (type != null) result.add(type);
        }
        return result;
    }

    public static EnumSet<CurseType> curses(ItemStack stack) {
        EnumSet<CurseType> result = EnumSet.noneOf(CurseType.class);
        for (String id : readStrings(stack, CURSES_TAG)) {
            CurseType type = CurseType.byId(id);
            if (type != null) result.add(type);
        }
        return result;
    }

    public static boolean has(ItemStack stack, ModificationType type) {
        return modifications(stack).contains(type)
                || readStrings(stack, TEMPORARY_MODIFICATIONS_TAG).contains(type.id());
    }
    public static boolean has(ItemStack stack, CurseType type) {
        return curses(stack).contains(type)
                || readStrings(stack, TEMPORARY_CURSES_TAG).contains(type.id());
    }

    public static boolean acceptsRitualPaper(ItemStack stack) {
        return stack.is(ModItems.SEVERED_FINGER) || has(stack, CurseType.RITUALISTIC);
    }

    public static int fingerBonus(ServerPlayer player, RitualDefinition ritual) {
        if (ritual == null) return 0;
        for (var hand : net.minecraft.world.InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (held.is(ModItems.SEVERED_FINGER) && itemRitual(held) == ritual) return 4;
        }
        return 0;
    }

    public static void setItemRitual(ItemStack stack, RitualDefinition ritual) {
        if (ritual == null) stack.getOrCreateTag().remove(ITEM_RITUAL_TAG);
        else stack.getOrCreateTag().putString(ITEM_RITUAL_TAG, ritual.id());
    }

    @Nullable
    public static RitualDefinition itemRitual(ItemStack stack) {
        if (stack.getTag() == null || !acceptsRitualPaper(stack)) return null;
        return RitualDefinition.byId(stack.getTag().getString(ITEM_RITUAL_TAG));
    }

    public static boolean isModificationTarget(ItemStack stack, ModificationType type) {
        var ammo = dev.espiral.arsenal.item.AmmoModification.from(type);
        if (dev.espiral.arsenal.item.AmmoModification.isAmmo(stack))
            return ammo != null && ammo.supports(stack);
        if (ammo != null) return false;
        return switch (type) {
            case LONG_STEP, FIRM_STEP -> stack.getItem() instanceof ArmorItem armor && armor.getType() == ArmorItem.Type.BOOTS;
            case MARINE, RESILIENT, SPIKED, SPACIOUS -> stack.getItem() instanceof ArmorItem;
            case RESISTANT -> stack.isDamageableItem();
            case DUCKBILL -> stack.getItem() instanceof CommonFirearmItem gun && gun.shotgun();
            case ARMORED -> stack.getItem() instanceof ArmorItem || stack.is(ModItems.SKATE);
            case AUTOMATIC_BOLT -> dev.espiral.arsenal.item.FirearmController.isFirearm(stack);
            case EXTENDED_MAGAZINE -> stack.getItem() instanceof CommonFirearmItem
                    && !(stack.getItem() instanceof dev.espiral.arsenal.item.DoubleBarrelShotgunItem)
                    && !stack.is(ModItems.SIGNAL_FLARE) && !stack.is(ModItems.BATE_BUCHA);
            case SAW_BARREL -> stack.is(ModItems.DOUBLE_BARREL_SHOTGUN);
            case LAPIDARY, LUCKY, FURNACE -> stack.getItem() instanceof DiggerItem;
            case BALANCED -> isWeapon(stack) && !isRangedWeapon(stack);
            default -> isWeapon(stack);
        };
    }

    public static boolean canAddModification(ItemStack stack, ModificationType type) {
        if (dev.espiral.arsenal.item.AmmoModification.isAmmo(stack))
            return isModificationTarget(stack, type) && stack.getCount() >= 4
                    && dev.espiral.arsenal.item.AmmoModification.get(stack) == null;
        return isModificationTarget(stack, type) && !has(stack, type) && hasRoomForModification(stack, type);
    }

    private static boolean hasRoomForModification(ItemStack stack, ModificationType type) {
        return type == ModificationType.SAW_BARREL || rawCategory(stack) < 4;
    }

    public static boolean canAddCurse(ItemStack stack, CurseType type) {
        if (!isCurseTarget(stack, type) || has(stack, type)) return false;
        for (CurseType existing : CurseType.values()) {
            if (has(stack, existing) && type.element().conflictsWith(existing.element())) return false;
        }
        int categoryIncrease = curses(stack).isEmpty() ? 2 : 1;
        return rawCategory(stack) + categoryIncrease <= 4;
    }

    public static boolean applyModification(ServerPlayer player, Container ingredients, int weaponSlot,
                                            ModificationType type) {
        ItemStack stack = ingredients.getItem(weaponSlot);
        if (dev.espiral.arsenal.item.AmmoModification.isAmmo(stack))
            return dev.espiral.arsenal.item.AmmoModification.modify(player, ingredients, weaponSlot, type);
        if (stack.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.invalid_weapon"), true);
            return false;
        }
        if (!isModificationTarget(stack, type)) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.modification_incompatible"), true);
            return false;
        }
        if (has(stack, type)) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.item_already_has_upgrade"), true);
            return false;
        }
        if (!hasRoomForModification(stack, type)) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.category_limit"), true);
            return false;
        }
        if (player.experienceLevel < 10 || count(ingredients, ModItems.METAL_PLATE) < 1) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.modification_cost"), true);
            return false;
        }
        player.giveExperienceLevels(-10);
        consume(ingredients, ModItems.METAL_PLATE, 1);
        if (type == ModificationType.SAW_BARREL) {
            ItemStack sawn = new ItemStack(ModItems.SAWED_OFF_SHOTGUN);
            if (stack.hasTag()) sawn.setTag(stack.getTag().copy());
            ingredients.setItem(weaponSlot, sawn);
        } else {
            addString(stack, MODIFICATIONS_TAG, type.id());
        }
        ingredients.setChanged();
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.modification_applied",
                Component.translatable(type.translationKey())), false);
        return true;
    }

    public static boolean removeModification(ServerPlayer player, ItemStack stack, ModificationType type) {
        if (type == ModificationType.SPACIOUS && stack.getTagElement(dev.espiral.arsenal.menu.BackpackMenu.KEY) != null) {
            player.displayClientMessage(Component.literal("Esvazie os bolsos desta armadura antes de remover Espaçosa."), true);
            return false;
        }
        boolean changed = removeString(stack, MODIFICATIONS_TAG, type.id());
        if (changed) player.displayClientMessage(Component.translatable("message.espiral_arsenal.modification_removed",
                Component.translatable(type.translationKey())), false);
        return changed;
    }

    public static boolean applyCurse(ServerPlayer player, ItemStack stack, CurseType type) {
        return applyCurse(player, stack, type, player.getInventory());
    }

    public static boolean applyCurseFromBench(ServerPlayer player, ItemStack stack,
                                               CurseType type, Container ingredients) {
        return applyCurse(player, stack, type, ingredients);
    }

    private static boolean applyCurse(ServerPlayer player, ItemStack stack,
                                      CurseType type, Container ingredients) {
        if (!isCurseTarget(stack, type)) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.invalid_weapon"), true);
            return false;
        }
        if (has(stack, type)) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.item_already_has_upgrade"), true);
            return false;
        }
        for (CurseType existing : CurseType.values()) {
            if (has(stack, existing) && type.element().conflictsWith(existing.element())) {
                player.displayClientMessage(Component.translatable(
                        "message.espiral_arsenal.opposed_curse_elements"), true);
                return false;
            }
        }
        int categoryIncrease = curses(stack).isEmpty() ? 2 : 1;
        if (rawCategory(stack) + categoryIncrease > 4) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.category_limit"), true);
            return false;
        }
        Item vial = ModItems.elementalFlask(type.element());
        if (player.experienceLevel < 15 || count(ingredients, ModItems.CURSED_PLATE) < 1
                || count(ingredients, vial) < 1) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.curse_cost",
                    Component.translatable(type.element().translationKey())), true);
            return false;
        }
        player.giveExperienceLevels(-15);
        consume(ingredients, ModItems.CURSED_PLATE, 1);
        consume(ingredients, vial, 1);
        addString(stack, CURSES_TAG, type.id());
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.curse_applied",
                Component.translatable(type.translationKey())), false);
        return true;
    }

    public static boolean removeCurse(ServerPlayer player, ItemStack stack, CurseType type) {
        boolean changed = removeString(stack, CURSES_TAG, type.id());
        if (changed) player.displayClientMessage(Component.translatable("message.espiral_arsenal.curse_removed",
                Component.translatable(type.translationKey())), false);
        return changed;
    }

    public static boolean isCurseTarget(ItemStack stack, CurseType type) {
        return !stack.isEmpty() && (type.armor()
                ? stack.getItem() instanceof ArmorItem : isWeapon(stack));
    }

    public static int adjustedCooldown(ServerPlayer player, ItemStack stack, int baseTicks) {
        double multiplier = 1.0D;
        if (dev.espiral.arsenal.item.Protection.TENIS_LEPIDOS.worn(player) && FirearmController.isFirearm(stack)) multiplier /= 1.05D;
        if (has(stack, ModificationType.BALANCED)) multiplier *= 0.85D;
        if (stack.getItem() instanceof CommonFirearmItem
                && has(stack, ModificationType.AUTOMATIC_BOLT)) multiplier *= 0.70D;
        if (SkillManager.has(player, SkillDefinition.HOLD_TRIGGER)) multiplier *= 0.70D;
        if (FirearmController.isFirearm(stack))
            multiplier *= ParanormalPowers.firearmCadenceMultiplier(player);
        if (stack.getItem() instanceof CommonFirearmItem && has(stack, CurseType.VOLATILE)) {
            multiplier *= 0.50D;
        }
        int mortalSpeedTier = RitualManager.mortalSpeedTier(player);
        if (mortalSpeedTier >= 0 && FirearmController.isFirearm(stack)) {
            multiplier *= mortalSpeedTier >= 2 ? 0.75D : mortalSpeedTier == 1 ? 0.85D : 0.95D;
        }
        int hateTier = RitualManager.hatredTier(player);
        if (hateTier >= 1 && FirearmController.isFirearm(stack)) {
            multiplier /= hateTier >= 2 ? 1.16D : 1.07D;
        }
        return Math.max(1, (int) Math.ceil(baseTicks * multiplier));
    }

    public static void applyTemporaryRitualElement(ItemStack stack, ElementType element, long untilTick) {
        applyTemporaryWeaponEffect(stack, element, 2.0F, "elemental", untilTick,
                List.of(), List.of());
    }

    public static void applyTemporaryWeaponEffect(ItemStack stack, ElementType element, float bonus,
                                                   String effect, long untilTick,
                                                   List<ModificationType> modifications,
                                                   List<CurseType> curses) {
        CompoundTag tag = stack.getOrCreateTag();
        boolean baseElementalCurse = "elemental".equals(effect);
        if (baseElementalCurse) {
            tag.putString(RITUAL_ELEMENT_TAG, element.id());
            tag.putLong(RITUAL_ELEMENT_UNTIL_TAG, untilTick);
            tag.putFloat(RITUAL_BONUS_TAG, Math.max(0.0F, bonus));
            tag.putString(RITUAL_EFFECT_TAG, effect);
            return;
        }

        migrateLegacySecondaryEffect(tag);
        ListTag effects = tag.getList(RITUAL_EFFECTS_TAG, 10);
        ListTag updated = new ListTag();
        for (int index = 0; index < effects.size(); index++) {
            CompoundTag existing = effects.getCompound(index);
            if (!effect.equals(existing.getString(EFFECT_ID_TAG))) updated.add(existing.copy());
        }
        CompoundTag entry = new CompoundTag();
        entry.putString(EFFECT_ELEMENT_TAG, element.id());
        entry.putLong(EFFECT_UNTIL_TAG, untilTick);
        entry.putFloat(EFFECT_BONUS_TAG, Math.max(0.0F, bonus));
        entry.putString(EFFECT_ID_TAG, effect);
        entry.putBoolean("Catalyzed", RitualCatalysts.enhanced());
        updated.add(entry);
        tag.put(RITUAL_EFFECTS_TAG, updated);

        if ("technology".equals(effect)) {
            writeStrings(stack, TEMPORARY_MODIFICATIONS_TAG,
                    modifications.stream().map(ModificationType::id).toList());
            writeStrings(stack, TEMPORARY_CURSES_TAG,
                    curses.stream().map(CurseType::id).toList());
        }
    }

    @Nullable
    public static ElementType temporaryRitualElement(ItemStack stack, long gameTick) {
        CompoundTag tag = stack.getTag();
        if (tag == null || tag.getLong(RITUAL_ELEMENT_UNTIL_TAG) <= gameTick
                || "greater_decay".equals(tag.getString(RITUAL_EFFECT_TAG))) return null;
        return ElementType.findById(tag.getString(RITUAL_ELEMENT_TAG));
    }

    public static float temporaryRitualBonus(ItemStack stack, long gameTick) {
        return temporaryRitualElement(stack, gameTick) == null || stack.getTag() == null
                ? 0.0F : stack.getTag().getFloat(RITUAL_BONUS_TAG);
    }

    @Nullable
    public static ElementType secondaryTemporaryRitualElement(ItemStack stack, long gameTick) {
        List<TemporaryWeaponEffect> effects = temporaryWeaponEffects(stack, gameTick);
        return effects.isEmpty() ? null : effects.get(effects.size() - 1).element();
    }

    public static float secondaryTemporaryRitualBonus(ItemStack stack, long gameTick) {
        float total = 0.0F;
        for (TemporaryWeaponEffect effect : temporaryWeaponEffects(stack, gameTick)) {
            total += effect.bonus();
        }
        return total;
    }

    public static boolean temporaryEffect(ItemStack stack, long gameTick, String effect) {
        CompoundTag tag = stack.getTag();
        if (tag != null && temporaryRitualElement(stack, gameTick) != null
                && effect.equals(tag.getString(RITUAL_EFFECT_TAG))) return true;
        return temporaryWeaponEffects(stack, gameTick).stream()
                .anyMatch(active -> effect.equals(active.effect()));
    }

    public static int atrociousTier(ItemStack stack, long gameTick) {
        if (temporaryEffect(stack, gameTick, "atrocious_verdadeiro")) return 2;
        if (temporaryEffect(stack, gameTick, "atrocious_discente")) return 1;
        return temporaryEffect(stack, gameTick, "atrocious") ? 0 : -1;
    }

    public static int desolatingTier(ItemStack stack, long gameTick) {
        if (temporaryEffect(stack, gameTick, "desolating_verdadeiro")) return 2;
        if (temporaryEffect(stack, gameTick, "desolating_discente")) return 1;
        return temporaryEffect(stack, gameTick, "desolating") ? 0 : -1;
    }

    public static boolean temporaryEffectCatalyzed(ItemStack stack, long gameTick, String effectPrefix) {
        if (!stack.hasTag()) return false;
        ListTag effects = stack.getTag().getList(RITUAL_EFFECTS_TAG, 10);
        for (int index = 0; index < effects.size(); index++) {
            CompoundTag effect = effects.getCompound(index);
            if (effect.getLong(EFFECT_UNTIL_TAG) > gameTick && effect.getBoolean("Catalyzed")
                    && effect.getString(EFFECT_ID_TAG).startsWith(effectPrefix)) return true;
        }
        return false;
    }

    public static void removeTemporaryEffect(ItemStack stack, String effect) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return;
        ListTag existing = tag.getList(RITUAL_EFFECTS_TAG, 10);
        ListTag kept = new ListTag();
        for (int index = 0; index < existing.size(); index++) {
            CompoundTag entry = existing.getCompound(index);
            if (!effect.equals(entry.getString(EFFECT_ID_TAG))) kept.add(entry.copy());
        }
        if (kept.isEmpty()) tag.remove(RITUAL_EFFECTS_TAG);
        else tag.put(RITUAL_EFFECTS_TAG, kept);
    }

    public static List<TemporaryWeaponEffect> temporaryWeaponEffects(ItemStack stack, long gameTick) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return List.of();
        List<TemporaryWeaponEffect> result = new ArrayList<>();
        ListTag effects = tag.getList(RITUAL_EFFECTS_TAG, 10);
        for (int index = 0; index < effects.size(); index++) {
            CompoundTag entry = effects.getCompound(index);
            ElementType element = ElementType.findById(entry.getString(EFFECT_ELEMENT_TAG));
            if (element == null || entry.getLong(EFFECT_UNTIL_TAG) <= gameTick
                    || "greater_decay".equals(entry.getString(EFFECT_ID_TAG))) continue;
            result.add(new TemporaryWeaponEffect(element,
                    Math.max(0.0F, entry.getFloat(EFFECT_BONUS_TAG)),
                    entry.getString(EFFECT_ID_TAG), entry.getLong(EFFECT_UNTIL_TAG)));
        }
        ElementType legacyElement = secondaryTemporaryRitualElementLegacy(stack, gameTick);
        if (legacyElement != null) {
            result.add(new TemporaryWeaponEffect(legacyElement,
                    Math.max(0.0F, tag.getFloat(SECONDARY_RITUAL_BONUS_TAG)),
                    tag.getString(SECONDARY_RITUAL_EFFECT_TAG),
                    tag.getLong(SECONDARY_RITUAL_UNTIL_TAG)));
        }
        return List.copyOf(result);
    }

    @Nullable
    public static ElementType effectiveElement(ItemStack stack, long gameTick) {
        List<TemporaryWeaponEffect> effects = temporaryWeaponEffects(stack, gameTick);
        if (!effects.isEmpty()) return effects.get(effects.size() - 1).element();
        ElementType cursed = temporaryRitualElement(stack, gameTick);
        return cursed != null ? cursed : element(stack);
    }

    public static void clearExpiredTemporaryRitualElement(ItemStack stack, long gameTick) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return;
        if (tag.contains(RITUAL_ELEMENT_UNTIL_TAG)
                && (tag.getLong(RITUAL_ELEMENT_UNTIL_TAG) <= gameTick
                    || "greater_decay".equals(tag.getString(RITUAL_EFFECT_TAG)))) {
            tag.remove(RITUAL_ELEMENT_TAG);
            tag.remove(RITUAL_ELEMENT_UNTIL_TAG);
            tag.remove(RITUAL_BONUS_TAG);
            tag.remove(RITUAL_EFFECT_TAG);
        }
        if (tag.contains(SECONDARY_RITUAL_UNTIL_TAG)
                && (tag.getLong(SECONDARY_RITUAL_UNTIL_TAG) <= gameTick
                    || "greater_decay".equals(tag.getString(SECONDARY_RITUAL_EFFECT_TAG)))) {
            tag.remove(SECONDARY_RITUAL_ELEMENT_TAG);
            tag.remove(SECONDARY_RITUAL_UNTIL_TAG);
            tag.remove(SECONDARY_RITUAL_BONUS_TAG);
            tag.remove(SECONDARY_RITUAL_EFFECT_TAG);
            tag.remove(TEMPORARY_MODIFICATIONS_TAG);
            tag.remove(TEMPORARY_CURSES_TAG);
        }
        ListTag effects = tag.getList(RITUAL_EFFECTS_TAG, 10);
        if (!effects.isEmpty()) {
            ListTag active = new ListTag();
            boolean technologyActive = false;
            for (int index = 0; index < effects.size(); index++) {
                CompoundTag entry = effects.getCompound(index);
                if (entry.getLong(EFFECT_UNTIL_TAG) <= gameTick
                        || "greater_decay".equals(entry.getString(EFFECT_ID_TAG))) continue;
                active.add(entry.copy());
                if ("technology".equals(entry.getString(EFFECT_ID_TAG))) technologyActive = true;
            }
            if (active.isEmpty()) tag.remove(RITUAL_EFFECTS_TAG);
            else tag.put(RITUAL_EFFECTS_TAG, active);
            if (!technologyActive) {
                tag.remove(TEMPORARY_MODIFICATIONS_TAG);
                tag.remove(TEMPORARY_CURSES_TAG);
            }
        }
        if (tag.isEmpty()) stack.setTag(null);
    }

    @Nullable
    private static ElementType secondaryTemporaryRitualElementLegacy(ItemStack stack, long gameTick) {
        CompoundTag tag = stack.getTag();
        if (tag == null || tag.getLong(SECONDARY_RITUAL_UNTIL_TAG) <= gameTick
                || "greater_decay".equals(tag.getString(SECONDARY_RITUAL_EFFECT_TAG))) return null;
        return ElementType.findById(tag.getString(SECONDARY_RITUAL_ELEMENT_TAG));
    }

    private static void migrateLegacySecondaryEffect(CompoundTag tag) {
        if (tag.contains(SECONDARY_RITUAL_UNTIL_TAG)) {
            ElementType element = ElementType.findById(tag.getString(SECONDARY_RITUAL_ELEMENT_TAG));
            if (element != null) {
                ListTag effects = tag.getList(RITUAL_EFFECTS_TAG, 10).copy();
                CompoundTag entry = new CompoundTag();
                entry.putString(EFFECT_ELEMENT_TAG, element.id());
                entry.putLong(EFFECT_UNTIL_TAG, tag.getLong(SECONDARY_RITUAL_UNTIL_TAG));
                entry.putFloat(EFFECT_BONUS_TAG, tag.getFloat(SECONDARY_RITUAL_BONUS_TAG));
                entry.putString(EFFECT_ID_TAG, tag.getString(SECONDARY_RITUAL_EFFECT_TAG));
                effects.add(entry);
                tag.put(RITUAL_EFFECTS_TAG, effects);
            }
        }
        tag.remove(SECONDARY_RITUAL_ELEMENT_TAG);
        tag.remove(SECONDARY_RITUAL_UNTIL_TAG);
        tag.remove(SECONDARY_RITUAL_BONUS_TAG);
        tag.remove(SECONDARY_RITUAL_EFFECT_TAG);
    }

    public record TemporaryWeaponEffect(ElementType element, float bonus, String effect,
                                        long untilTick) {}

    public static void appendTooltip(ItemStack stack, List<Component> tooltip) {
        boolean weapon = isWeapon(stack);
        boolean armor = stack.getItem() instanceof ArmorItem;
        if (!weapon && !armor && !has(stack, ModificationType.ARMORED)) return;
        if (weapon) {
            ElementType element = element(stack);
            if (element != null) {
                tooltip.add(Component.translatable("tooltip.espiral_arsenal.element",
                        Component.translatable(element.translationKey()).withStyle(element.color()))
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            tooltip.add(Component.translatable("tooltip.espiral_arsenal.category", category(stack))
                    .withStyle(ChatFormatting.AQUA));
        }
        if (armor) tooltip.add(Component.translatable("tooltip.espiral_arsenal.category", category(stack))
                .withStyle(ChatFormatting.AQUA));
        for (ModificationType type : modifications(stack)) {
            tooltip.add(Component.literal("◆ ").withStyle(ChatFormatting.GREEN)
                    .append(Component.translatable(type.translationKey()).withStyle(ChatFormatting.GREEN)));
        }
        for (CurseType type : curses(stack)) {
            tooltip.add(type.tooltipName());
        }
        for (String id : readStrings(stack, TEMPORARY_MODIFICATIONS_TAG)) {
            ModificationType type = ModificationType.byId(id);
            if (type != null) tooltip.add(Component.literal("◆ ").withStyle(ChatFormatting.GREEN)
                    .append(Component.translatable(type.translationKey()).withStyle(ChatFormatting.GREEN))
                    .append(Component.translatable("tooltip.espiral_arsenal.temporary_suffix")
                            .withStyle(ChatFormatting.DARK_GRAY)));
        }
        for (String id : readStrings(stack, TEMPORARY_CURSES_TAG)) {
            CurseType type = CurseType.byId(id);
            if (type != null) tooltip.add(type.tooltipName()
                    .append(Component.translatable("tooltip.espiral_arsenal.temporary_suffix")
                            .withStyle(ChatFormatting.DARK_GRAY)));
        }
        CompoundTag tag = stack.getTag();
        if (tag != null) {
            ElementType temporary = ElementType.findById(tag.getString(RITUAL_ELEMENT_TAG));
            if (temporary != null && tag.contains(RITUAL_ELEMENT_UNTIL_TAG)) {
                tooltip.add(Component.translatable("tooltip.espiral_arsenal.temporary_ritual_element",
                        Component.translatable(temporary.translationKey()).withStyle(temporary.color()),
                        formatNumber(tag.getFloat(RITUAL_BONUS_TAG)))
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    private static List<String> readStrings(ItemStack stack, String key) {
        List<String> result = new ArrayList<>();
        CompoundTag tag = stack.getTag();
        if (tag == null) return result;
        ListTag list = tag.getList(key, 8);
        for (int i = 0; i < list.size(); i++) result.add(list.getString(i));
        return result;
    }

    private static void addString(ItemStack stack, String key, String value) {
        List<String> values = readStrings(stack, key);
        if (!values.contains(value)) values.add(value);
        writeStrings(stack, key, values);
    }

    private static boolean removeString(ItemStack stack, String key, String value) {
        List<String> values = readStrings(stack, key);
        boolean changed = values.remove(value);
        if (changed) writeStrings(stack, key, values);
        return changed;
    }

    private static void writeStrings(ItemStack stack, String key, List<String> values) {
        if (values.isEmpty()) {
            CompoundTag tag = stack.getTag();
            if (tag != null) tag.remove(key);
            return;
        }
        ListTag list = new ListTag();
        values.forEach(value -> list.add(StringTag.valueOf(value)));
        stack.getOrCreateTag().put(key, list);
    }

    private static String formatNumber(float value) {
        return value == (int) value ? Integer.toString((int) value)
                : Float.toString(value).replace('.', ',');
    }

    private static int count(Container inventory, Item item) {
        int result = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) result += stack.getCount();
        }
        return result;
    }

    private static void consume(Container inventory, Item item, int amount) {
        for (int slot = 0; slot < inventory.getContainerSize() && amount > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(item)) continue;
            int removed = Math.min(amount, stack.getCount());
            stack.shrink(removed);
            amount -= removed;
        }
        inventory.setChanged();
    }
}
