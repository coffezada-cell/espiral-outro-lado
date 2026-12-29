package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.system.EffortManager;
import dev.espiral.arsenal.system.FoodEffectManager;
import dev.espiral.arsenal.system.WeaponData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @Inject(method = "getMaxDamage", at = @At("RETURN"), cancellable = true)
    private void espiral$resistant(CallbackInfoReturnable<Integer> result) {
        if (result.getReturnValue() > 0 && WeaponData.has((ItemStack)(Object)this,
                dev.espiral.arsenal.system.ModificationType.RESISTANT)) result.setReturnValue(result.getReturnValue()+200);
    }

    // The old scroll used tomo_de_conhecimento; the new book now uses that ID.
    // This marker lets existing scrolls migrate without turning newly saved books into scrolls.
    @Unique private static final String ESPIRAL_ITEM_ID_REVISION = "EspiralArsenalItemIdRevision";

    @Inject(method = "of", at = @At("HEAD"))
    private static void espiral$migrateLegacyItemIds(CompoundTag serialized,
                                                     CallbackInfoReturnable<ItemStack> callback) {
        String oldId = serialized.getString("id");
        if ("espiral_arsenal:cartucho_sinalizador".equals(oldId)) {
            serialized.putString("id", "espiral_arsenal:cartucho");
            CompoundTag data = serialized.getCompound("tag");
            data.putString(dev.espiral.arsenal.item.AmmoModification.TAG, "SIGNAL");
            serialized.put("tag", data);
            return;
        }
        String newId = switch (oldId) {
            case "espiral_arsenal:cranio_de_macaco" -> "espiral_arsenal:cranio_consumido";
            case "espiral_arsenal:osso_de_macumba" -> "espiral_arsenal:osso_com_lodo";
            case "espiral_arsenal:coracao_menstruado" -> "espiral_arsenal:coracao_de_sangue";
            case "espiral_arsenal:livro_de_sao_cipriano" -> "espiral_arsenal:tomo_de_conhecimento";
            case "espiral_arsenal:tomo_de_conhecimento" ->
                    serialized.getInt(ESPIRAL_ITEM_ID_REVISION) >= 1
                            ? oldId : "espiral_arsenal:pergaminho_de_conhecimento";
            default -> oldId;
        };
        if (!newId.equals(oldId)) serialized.putString("id", newId);
    }

    @Inject(method = "save", at = @At("RETURN"))
    private void espiral$markNewTome(CompoundTag serialized,
                                    CallbackInfoReturnable<CompoundTag> callback) {
        ItemStack self = (ItemStack) (Object) this;
        if (EspiralArsenal.id("tomo_de_conhecimento")
                .equals(BuiltInRegistries.ITEM.getKey(self.getItem()))) {
            callback.getReturnValue().putInt(ESPIRAL_ITEM_ID_REVISION, 1);
        }
    }

    @Inject(method = "hurtAndBreak", at = @At("HEAD"), cancellable = true)
    private <T extends LivingEntity> void espiral$protectTimelessDurability(
            int amount, T entity, Consumer<T> onBroken, CallbackInfo callback) {
        if (WeaponData.has((ItemStack) (Object) this,
                dev.espiral.arsenal.system.CurseType.TIMELESS)) callback.cancel();
    }

    @Inject(method = "hurtAndBreak", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
    private <T extends LivingEntity> void espiral$releasePockets(int amount, T wearer,
            Consumer<T> onBroken, CallbackInfo callback) {
        var armor = (ItemStack)(Object)this;
        String key = dev.espiral.arsenal.menu.BackpackMenu.KEY;
        var contents = armor.getTagElement(key);
        if (contents == null || wearer.level().isClientSide) return;
        armor.removeTagKey(key);
        for (String slot : contents.getAllKeys()) {
            var stored = ItemStack.of(contents.getCompound(slot));
            if (!stored.isEmpty()) wearer.spawnAtLocation(stored);
        }
    }

    @Inject(method = "finishUsingItem", at = @At("HEAD"))
    private void espiral$restoreEffortFromFood(Level level, LivingEntity entity,
                                               CallbackInfoReturnable<ItemStack> callback) {
        ItemStack self = (ItemStack) (Object) this;
        if (!level.isClientSide && self.isEdible() && entity instanceof ServerPlayer player) {
            dev.espiral.arsenal.system.SkillManager.onFoodEaten(player);
            int nexBonus = FoodEffectManager.nexRecoveryBonus(player);
            if (FoodEffectManager.consumeSpecialFood(player, self)) {
                // Paçoca has its own exact diminishing recovery, including a zero-recovery floor.
                if (!self.is(dev.espiral.arsenal.registry.ModItems.PACOCA)) EffortManager.restore(player, nexBonus);
                return;
            }
            int change = effortFromFood(self);
            if (change == Integer.MAX_VALUE) {
                EffortManager.set(player, EffortManager.getMax(player), EffortManager.getMax(player));
            } else if (change >= 0) {
                EffortManager.restore(player, change + nexBonus);
            } else if (change < 0) {
                EffortManager.set(player, EffortManager.getCurrent(player) + change,
                        EffortManager.getMax(player));
            }
        }
    }

    private static int effortFromFood(ItemStack stack) {
        if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) return Integer.MAX_VALUE;
        if (stack.is(Items.GOLDEN_APPLE) || stack.is(Items.GOLDEN_CARROT)) return 4;

        if (Set.of(Items.ROTTEN_FLESH, Items.POISONOUS_POTATO,
                Items.PUFFERFISH, Items.SPIDER_EYE).contains(stack.getItem())) return -1;

        if (Set.of(Items.DRIED_KELP, Items.BEEF, Items.CHICKEN, Items.COD,
                Items.MUTTON, Items.PORKCHOP, Items.RABBIT, Items.SALMON,
                Items.TROPICAL_FISH, Items.CARROT, Items.POTATO, Items.BEETROOT,
                Items.MELON_SLICE, Items.SWEET_BERRIES, Items.GLOW_BERRIES).contains(stack.getItem())) {
            return 1;
        }

        if (Set.of(Items.COOKED_BEEF, Items.COOKED_CHICKEN, Items.COOKED_COD,
                Items.COOKED_MUTTON, Items.COOKED_PORKCHOP, Items.COOKED_RABBIT,
                Items.COOKED_SALMON, Items.BAKED_POTATO, Items.COOKIE, Items.BREAD,
                Items.MUSHROOM_STEW, Items.RABBIT_STEW, Items.BEETROOT_SOUP,
                Items.SUSPICIOUS_STEW, Items.PUMPKIN_PIE).contains(stack.getItem())) {
            return 2;
        }
        return 0;
    }

    @Inject(method = "getTooltipLines", at = @At("RETURN"))
    private void espiral$appendWeaponSystems(Player player, TooltipFlag flag,
                                             CallbackInfoReturnable<List<Component>> callback) {
        WeaponData.appendTooltip((ItemStack) (Object) this, callback.getReturnValue());
    }
}
