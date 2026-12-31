package dev.espiral.arsenal.system;

import dev.espiral.arsenal.item.Protection;
import dev.espiral.arsenal.data.ModAttachments;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import dev.espiral.arsenal.registry.ModEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import static dev.espiral.arsenal.item.Protection.*;

public final class EquipmentBonuses {
    private EquipmentBonuses() {}

    public static int extraEffort(Player p) {
        return CAPACETE_DAS_MIL_JARDAS.worn(p) ? 4 : TROPA_DE_CHOQUE.worn(p) ? -2 : 0;
    }
    public static int aim(Player p) {
        var helmet = Protection.of(p.getItemBySlot(EquipmentSlot.HEAD));
        return helmet == null ? 0 : helmet.aimedDamage();
    }
    public static int terrain(ServerPlayer p) {
        var b = p.level().getBiome(p.blockPosition());
        int n = 0;
        if (b.is(Biomes.DESERT) || b.is(Biomes.DRIPSTONE_CAVES) || b.is(Biomes.DARK_FOREST)
                || b.is(Biomes.SOUL_SAND_VALLEY) || (p.getY()<p.level().getSeaLevel() && !p.level().canSeeSky(p.blockPosition())
                    && p.level().dimension() == Level.OVERWORLD && !b.is(Biomes.DEEP_DARK) && !b.is(Biomes.LUSH_CAVES)))
            n += ArmorCurseSystem.count(p, CurseType.DEAD_TERRAIN);
        if (b.is(Biomes.DEEP_DARK) || b.is(Biomes.LUSH_CAVES) || b.is(BiomeTags.IS_MOUNTAIN)
                || b.is(Biomes.BIRCH_FOREST) || b.is(Biomes.OLD_GROWTH_BIRCH_FOREST))
            n += ArmorCurseSystem.count(p, CurseType.ANCIENT_TERRAIN);
        if (b.is(Biomes.FROZEN_PEAKS) || b.is(Biomes.WARPED_FOREST) || b.is(Biomes.FROZEN_OCEAN)
                || b.is(Biomes.DEEP_FROZEN_OCEAN) || b.is(Biomes.CHERRY_GROVE))
            n += ArmorCurseSystem.count(p, CurseType.ANARCHIC_TERRAIN);
        if (b.is(BiomeTags.IS_SAVANNA) || b.is(BiomeTags.IS_BADLANDS) || b.is(Biomes.CRIMSON_FOREST))
            n += ArmorCurseSystem.count(p, CurseType.HOSTILE_TERRAIN);
        return n;
    }

    private static void effect(Player p, MobEffect e, int duration) {
        p.addEffect(new MobEffectInstance(e, duration, 0, true, false, false));
    }
    public static void tick(ServerPlayer p) {
        if (p.tickCount % 10 != 0) return;
        if (CAPACETE_ROMANO.worn(p)) {
            var data = (AttachmentTarget) p;
            int wornTicks = data.getAttachedOrCreate(ModAttachments.ROMAN_HELMET_TICKS) + 10;
            if (wornTicks >= 5 * 60 * 20) {
                p.addEffect(new MobEffectInstance(ModEffects.BROKEN, 30 * 20));
                wornTicks = 0;
            }
            data.setAttached(ModAttachments.ROMAN_HELMET_TICKS, wornTicks);
        }
        if (CAPACETE_DAS_MIL_JARDAS.worn(p) && p.tickCount % 3600 == 0) effect(p,ModEffects.DESOLATED,1200);
        if (FAIXAS_DA_VIDENCIA.worn(p)) {
            effect(p,MobEffects.DARKNESS,50);
            effect(p,MobEffects.DAMAGE_RESISTANCE,30);
        }
        if (OCULOS_VISAO_NOTURNA.worn(p) || MASCARA_DO_AARON.worn(p)) effect(p,MobEffects.NIGHT_VISION,230);
        if (BOTA_OBSCURITE.worn(p) && p.tickCount%400==0 && EffortManager.getCurrent(p)*2 < EffortManager.getMax(p))
            EffortManager.restore(p,1);
        if (SAPATO_CONSUMIDOR.worn(p) && p.tickCount%160==0 && p.getHealth()*2 < p.getMaxHealth())
            EffortManager.restore(p,1);
        if (TENIS_LEPIDOS.worn(p)) {
            effect(p,MobEffects.MOVEMENT_SPEED,25);
            if (p.isShiftKeyDown()) effect(p,MobEffects.SLOW_FALLING,15);
        }
        if (p.isShiftKeyDown() && p.level().dimension()==Level.NETHER && ArmorCurseSystem.count(p,CurseType.ADAPTED)>0)
            effect(p,MobEffects.REGENERATION,60);
    }
}
