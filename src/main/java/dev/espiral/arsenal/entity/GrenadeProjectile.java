package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.item.*;
import dev.espiral.arsenal.registry.*;
import dev.espiral.arsenal.system.ElementType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.*;

public final class GrenadeProjectile extends ThrowableItemProjectile {
    private int cloudTicks;
    public GrenadeProjectile(EntityType<? extends GrenadeProjectile> type, Level world) { super(type,world); }
    public GrenadeProjectile(Player owner, Level world, ItemStack item) {
        super(ModEntities.GRENADE,owner,world);
        setItem(item);
    }
    @Override protected Item getDefaultItem() { return ModItems.FRAG; }

    private static final ThreadLocal<net.minecraft.world.damagesource.DamageSource> BLOCK_BLAST = new ThreadLocal<>();
    public static boolean blockBlast(net.minecraft.world.damagesource.DamageSource source) {
        return source == BLOCK_BLAST.get();
    }

    public static void blast(ServerLevel world, Vec3 at, Entity source, float damage, int strength) {
        for (var victim:world.getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(2))) {
            if (victim.getBoundingBox().distanceToSqr(at)<=4)
                victim.hurt(world.damageSources().explosion(source,source),damage);
        }
        // Let the explosion break blocks with its own strength without applying damage twice.
        var calculator=new net.minecraft.world.level.ExplosionDamageCalculator();
        var blast = world.damageSources().explosion(source,source);
        var previous = BLOCK_BLAST.get();
        BLOCK_BLAST.set(blast);
        try {
            world.explode(source,blast,calculator,at.x,at.y,at.z,strength,false,Level.ExplosionInteraction.TNT);
        } finally {
            if (previous == null) BLOCK_BLAST.remove();
            else BLOCK_BLAST.set(previous);
        }
    }
    private boolean blood(Mob mob) { return mob instanceof ElementalCreature e && e.element()==ElementType.BLOOD; }
    @Override public void tick() {
        if (cloudTicks<=0) {
            super.tick();
            if (!level().isClientSide && tickCount>1200) discard();
            return;
        }
        if (!(level() instanceof ServerLevel world)) return;
        if (--cloudTicks<=0) { discard(); return; }
        boolean poison=getItem().is(ModItems.POISON_GRENADE);
        if (cloudTicks%4==0) world.sendParticles(poison?ModParticles.POISON_SMOKE:ModParticles.GRENADE_SMOKE,
                getX(),getY()+.7,getZ(),poison?14:9,1.35,.7,1.35,.02);
        if (cloudTicks%5!=0) return;
        if (poison) {
            for (var target:world.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(3)))
                if (target.distanceToSqr(this)<=9 && !Protection.gasMask(target))
                    target.addEffect(new MobEffectInstance(MobEffects.POISON,80,1));
        } else {
            for (var mob:world.getEntitiesOfClass(Mob.class,getBoundingBox().inflate(32))) {
                if (mob.getTarget() instanceof Player p && !blood(mob)
                        && (distanceToSqr(mob)<=16 || distanceToSqr(p)<=16)) {
                    mob.setTarget(null);
                    mob.getNavigation().stop();
                }
            }
        }
    }
    @Override protected void onHit(HitResult hit) {
        if (!(level() instanceof ServerLevel world) || cloudTicks>0 || isRemoved()) return;
        Vec3 at=hit.getLocation().subtract(getDeltaMovement().normalize().scale(.05));
        if (!(getItem().getItem() instanceof GrenadeItem item)) {discard();return;}
        switch(item.kind) {
            case GERMAN, FRAG -> {
                boolean german=item.kind==GrenadeItem.Kind.GERMAN;
                blast(world,at,getOwner(),german?42:40,german?3:2);
            }
            case MOLOTOV -> {
                var center=BlockPos.containing(at);
                for(var pos:BlockPos.betweenClosed(center.offset(-2,-2,-2),center.offset(2,2,2))) {
                    if(pos.distSqr(center)>4 || !world.isEmptyBlock(pos)) continue;
                    var fire=BaseFireBlock.getState(world,pos);
                    if(fire.canSurvive(world,pos)) world.setBlockAndUpdate(pos.immutable(),fire);
                }
                world.getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(2)).stream()
                        .filter(e->e.distanceToSqr(at)<4).forEach(e->e.setSecondsOnFire(5));
            }
            case FLASH -> {
                world.sendParticles(ParticleTypes.FLASH,at.x,at.y,at.z,1,0,0,0,0);
                world.playSound(null,BlockPos.containing(at),SoundEvents.FIREWORK_ROCKET_BLAST,SoundSource.PLAYERS,2,1.8F);
                for (var target:world.getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(6))) {
                    if(target.distanceToSqr(at)>36) continue;
                    if(target instanceof Player) target.addEffect(new MobEffectInstance(ModEffects.FLASH,80));
                    else if (target instanceof ElementalCreature e && (e.element()==ElementType.KNOWLEDGE || e.element()==ElementType.ENERGY))
                        target.addEffect(new MobEffectInstance(ModEffects.PARALYZED,80));
                }
            }
            case SMOKE, POISON -> {
                cloudTicks=160;
                setPos(at); setNoGravity(true); setInvisible(true); setDeltaMovement(Vec3.ZERO);
                return;
            }
        }
        discard();
    }
    @Override public void addAdditionalSaveData(CompoundTag n) {super.addAdditionalSaveData(n);n.putInt("Cloud",cloudTicks);}
    @Override public void readAdditionalSaveData(CompoundTag n) {super.readAdditionalSaveData(n);cloudTicks=n.getInt("Cloud");}
}
