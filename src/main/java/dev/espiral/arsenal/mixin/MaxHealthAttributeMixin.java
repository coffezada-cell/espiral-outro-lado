package dev.espiral.arsenal.mixin;

import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Vanilla's 1024-HP ceiling would truncate the Carniçal's 2000 HP and mission NEX bonus. */
@Mixin(Attributes.class)
public abstract class MaxHealthAttributeMixin {
    @ModifyConstant(method = "<clinit>", constant = @Constant(doubleValue = 1024.0D))
    private static double espiral$allowScaledBossHealth(double vanillaLimit) {
        return 65536.0D;
    }
}
