package dev.espiral.arsenal.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.*;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.entity.LivingEntity;
import java.util.Locale;
import net.minecraft.world.entity.ai.attributes.*;
import com.google.common.collect.Multimap;
import com.google.common.collect.ImmutableMultimap;

public enum Protection implements ArmorMaterial {
    COLETE_TIER_1(Type.CHESTPLATE, 1, 400, 7, 0, 0, 3, 0, 12),
    COLETE_TIER_2(Type.CHESTPLATE, 2, 450, 8, 0, 0, 5, 10, 16),
    COLETE_TIER_3(Type.CHESTPLATE, 2, 826, 9, 3, 2, 7, 35, 32),
    COLETE_DOS_5(Type.CHESTPLATE, 2, 500, 7, 0, 0, 9, 20, 26),
    SOBRETUDO(Type.CHESTPLATE, 1, 325, 4, 0, 0, 9, 0, 12),
    CAPACETE_DAS_MIL_JARDAS(Type.HELMET, 3, 356, 3, 3, 3, 0, -1, 22),
    CAPACETE_TATICO(Type.HELMET, 2, 356, 3, 3, 0, 0, 0, 16),
    MASCARA_DE_GAS(Type.HELMET, 1, 326, 3, 0, 0, 0, 10, 8),
    CAPACETE_DE_GUERRA(Type.HELMET, 2, 386, 4, 0, 0, 0, 10, 12),
    TROPA_DE_CHOQUE(Type.HELMET, 2, 356, 5, 4, 3, 0, 35, 20),
    FAIXAS_DA_VIDENCIA(Type.HELMET, 3, 413, 4, 4, 0, 0, -1, 30),
    CAPACETE_HELLHUNTER(Type.HELMET, 3, 466, 3, 3, 0, 0, 20, 20),
    VISLUMBRE_DO_FIM(Type.HELMET, 3, 256, 3, 4, 0, 0, -1, 32),
    MASCARA_DO_AARON(Type.HELMET, 3, 256, 3, 3, 0, 0, 35, 0),
    OCULOS_VISAO_NOTURNA(Type.HELMET, 1, 240, 2, 1, 0, 0, 0, 6),
    BOTA_HELLHUNTER(Type.BOOTS, 2, 312, 3, 4, 0, 0, 10, 14),
    BOTA_ORDEM(Type.BOOTS, 2, 256, 3, 0, 0, 1, 0, 8),
    BOTA_OBSCURITE(Type.BOOTS, 3, 356, 2, 0, 0, 0, 20, 14),
    TENIS_LEPIDOS(Type.BOOTS, 3, 413, 3, 3, 0, 0, -1, 28),
    SAPATO_CONSUMIDOR(Type.BOOTS, 3, 192, 0, 0, 0, 0, -1, 24),
    CANELEIRAS(Type.LEGGINGS, 1, 312, 5, 0, 0, 0, 10, 8),
    CALCA_TATICA(Type.LEGGINGS, 2, 312, 7, 3, 0, 5, 20, 20),
    CANELEIRA_DOS_5(Type.LEGGINGS, 3, 312, 6, 3, 0, 5, 10, 12),
    CALCA_CARGO(Type.LEGGINGS, 1, 200, 3, 0, 0, 7, 0, 12),
    CAPACETE_ROMANO(Type.HELMET, 3, 300, 3, 0, 1, 0, -1, 0);

    public final Type type;
    public final int category, durability, armor, toughness, knockback, slots, tier, price;

    Protection(Type type, int category, int durability, int armor, int toughness,
               int knockback, int slots, int tier, int price) {
        this.type = type;
        this.category = category;
        this.durability = durability;
        this.armor = armor;
        this.toughness = toughness;
        this.knockback = knockback;
        this.slots = slots;
        this.tier = tier;
        this.price = price;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public ArmorItem item() { return dev.espiral.arsenal.registry.ModItems.PROTECTIONS.get(this); }
    public boolean worn(LivingEntity entity) { return entity.getItemBySlot(type.getSlot()).is(item()); }
    public static Protection of(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem armor && armor.getMaterial() instanceof Protection p ? p : null;
    }
    public static boolean gasMask(LivingEntity entity) {
        return MASCARA_DE_GAS.worn(entity) || MASCARA_DO_AARON.worn(entity);
    }

    public static boolean isJenestor(ItemStack stack) {
        return stack.is(MASCARA_DE_GAS.item()) && stack.hasCustomHoverName()
                && stack.getHoverName().getString().strip().equalsIgnoreCase("jenestor");
    }

    public int aimedDamage() {
        return switch (this) {
            case CAPACETE_TATICO -> 1;
            case CAPACETE_HELLHUNTER -> 2;
            case MASCARA_DO_AARON -> 3;
            default -> 0;
        };
    }

    public void appendTooltip(List<Component> lines) {
        if (slots > 0) describe(lines, slots == 1 ? "slot" : "slots", slots);
        if (aimedDamage() > 0) describe(lines, "aim", aimedDamage());
        switch (this) {
            case CAPACETE_DAS_MIL_JARDAS -> {
                describe(lines, "effort_bonus");
                describe(lines, "desolated");
            }
            case TROPA_DE_CHOQUE -> describe(lines, "effort_penalty");
            case FAIXAS_DA_VIDENCIA -> {
                describe(lines, "resistance");
                describe(lines, "dodge");
            }
            case VISLUMBRE_DO_FIM -> {
                describe(lines, "health");
                describe(lines, "spirals");
            }
            case BOTA_OBSCURITE -> describe(lines, "restore_effort");
            case TENIS_LEPIDOS -> {
                describe(lines, "speed");
                describe(lines, "attack_speed");
            }
            case SAPATO_CONSUMIDOR -> {
                describe(lines, "webs");
                describe(lines, "low_health");
            }
            case CANELEIRAS, CANELEIRA_DOS_5 -> describe(lines, "unarmed");
            case CALCA_CARGO, SOBRETUDO -> describe(lines, "dyeable");
            case CAPACETE_ROMANO -> {
                describe(lines, "blood_guard");
                describe(lines, "broken");
            }
        }
        if (this == OCULOS_VISAO_NOTURNA || this == MASCARA_DO_AARON) describe(lines, "night_vision");
        if (this == MASCARA_DE_GAS || this == MASCARA_DO_AARON) describe(lines, "gas");
    }

    private static void describe(List<Component> lines, String key, Object... args) {
        lines.add(Component.translatable("tooltip.espiral_arsenal.protection." + key, args).withStyle(ChatFormatting.GRAY));
    }

    public Multimap<Attribute, AttributeModifier> attributes(Multimap<Attribute, AttributeModifier> base) {
        // Some Fabric setups already add the material's resistance to the armor slot.
        if (knockback == 0 || base.containsKey(Attributes.KNOCKBACK_RESISTANCE)) return base;
        var id = java.util.UUID.nameUUIDFromBytes(("espiral_knockback_" + type).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return ImmutableMultimap.<Attribute, AttributeModifier>builder().putAll(base)
                .put(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(id, "Armor knockback resistance",
                        getKnockbackResistance(), AttributeModifier.Operation.ADDITION)).build();
    }
    public int getDurabilityForType(Type type) { return durability; }
    public int getDefenseForType(Type type) { return armor; }
    public int getEnchantmentValue() { return 15; }
    public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_IRON; }
    public Ingredient getRepairIngredient() { return Ingredient.of(dev.espiral.arsenal.registry.ModItems.METAL_PLATE); }
    public String getName() { return "espiral_arsenal:" + id(); }
    public float getToughness() { return toughness; }
    public float getKnockbackResistance() { return knockback * .1F; }
}
