package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.firearm.FirearmPlayerPose;
import dev.espiral.arsenal.client.RitualPlayerAnimations;
import dev.espiral.arsenal.item.FirearmController;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.IdentityHashMap;
import java.util.Map;

@Mixin(PlayerModel.class)
public abstract class FirearmPlayerModelMixin {
    @Unique private final Map<ModelPart,PartPose> espiral$previous=new IdentityHashMap<>();
    @Inject(method="setupAnim",at=@At("HEAD"))
    private void espiral$restore(LivingEntity entity,float swing,float amount,float age,float yaw,float pitch,CallbackInfo callback){
        espiral$previous.forEach(ModelPart::loadPose);espiral$previous.clear();
    }
    @Inject(method="setupAnim",at=@At("TAIL"))
    private void espiral$animate(LivingEntity entity,float swing,float amount,float age,float yaw,float pitch,CallbackInfo callback){
        if(!(entity instanceof AbstractClientPlayer player)||(!FirearmController.isFirearm(player.getMainHandItem())
                && !player.getMainHandItem().is(dev.espiral.arsenal.registry.ModItems.ADEMAR)
                && !RitualPlayerAnimations.isPlaying(player)))return;
        PlayerModel<?> model=(PlayerModel<?>)(Object)this;
        for(ModelPart part:new ModelPart[]{model.head,model.hat,model.body,model.rightArm,model.leftArm,model.rightLeg,
                model.leftLeg,model.jacket,model.rightSleeve,model.leftSleeve,model.rightPants,model.leftPants})
            espiral$previous.put(part,part.storePose());
        if (!RitualPlayerAnimations.apply(model, player, age)) FirearmPlayerPose.apply(model,player,age);
    }
}
