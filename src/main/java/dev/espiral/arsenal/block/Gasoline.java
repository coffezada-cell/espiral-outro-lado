package dev.espiral.arsenal.block;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.entity.GrenadeProjectile;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.*;

public abstract class Gasoline extends WaterFluid {
    public static final FlowingFluid STILL=Registry.register(BuiltInRegistries.FLUID,EspiralArsenal.id("gasolina"),new Source());
    public static final FlowingFluid FLOW=Registry.register(BuiltInRegistries.FLUID,EspiralArsenal.id("gasolina_corrente"),new Stream());
    public static final LiquidBlock POOL=Registry.register(BuiltInRegistries.BLOCK,EspiralArsenal.id("gasolina"),
            new LiquidBlock(STILL,BlockBehaviour.Properties.copy(Blocks.WATER)) {
                @Override public void neighborChanged(BlockState state,Level world,BlockPos pos,Block changed,BlockPos other,boolean moving) {
                    super.neighborChanged(state,world,pos,changed,other,moving);
                    if (!world.isClientSide && hot(world.getBlockState(other))) world.scheduleTick(pos,this,1);
                }
                @Override public void onPlace(BlockState state,Level world,BlockPos pos,BlockState old,boolean moving) {
                    super.onPlace(state,world,pos,old,moving);
                    if(!world.isClientSide) world.scheduleTick(pos,this,1);
                }
                @Override public void tick(BlockState state,ServerLevel world,BlockPos pos,RandomSource rng) {
                    for (var direction:Direction.values()) if(hot(world.getBlockState(pos.relative(direction)))) {
                        ignite(world,pos); break;
                    }
                }
                @Override public ItemStack pickupBlock(LevelAccessor level,BlockPos pos,BlockState state) { return ItemStack.EMPTY; }
            });
    public static final Block FLAME=Registry.register(BuiltInRegistries.BLOCK,EspiralArsenal.id("fogo_gasolina"),
            new BaseFireBlock(BlockBehaviour.Properties.copy(Blocks.SOUL_FIRE),2) {
                @Override protected boolean canBurn(BlockState state){return false;}
                @Override public void onPlace(BlockState state,Level world,BlockPos pos,BlockState old,boolean moving) {
                    if(!world.isClientSide)world.scheduleTick(pos,this,80+world.random.nextInt(61));
                }
                @Override public void tick(BlockState state,ServerLevel world,BlockPos pos,RandomSource rng) {
                    world.removeBlock(pos,false);
                }
            });
    public static final Block FULL=can("galao_cheio");
    public static final Block EMPTY=can("galao_vazio");
    private static Block can(String id) {
        return Registry.register(BuiltInRegistries.BLOCK,EspiralArsenal.id(id),new Block(BlockBehaviour.Properties.of()
                .strength(1).sound(SoundType.METAL).noOcclusion()) {
            @Override public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,
                    net.minecraft.world.phys.shapes.CollisionContext ctx){return Block.box(4,0,4,12,13,12);}
        });
    }

    private static boolean hot(BlockState s) {return s.is(FLAME)||s.is(BlockTags.FIRE)||s.is(Blocks.LAVA);}
    private static void ignite(ServerLevel l,BlockPos p) {
        if(l.getBlockState(p).is(POOL)) l.setBlockAndUpdate(p,FLAME.defaultBlockState());
    }

    public static void shot(ServerPlayer shooter,Vec3 end) {
        var world=shooter.serverLevel();
        var from=shooter.getEyePosition();
        var last=end.add(end.subtract(from).normalize().scale(.01));
        var hit=world.clip(new ClipContext(from,last,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,shooter));
        var pos=hit.getBlockPos();
        if(world.getBlockState(pos).is(POOL)) ignite(world,pos);
        else if(world.getBlockState(pos).is(FULL) && world.removeBlock(pos,false))
            GrenadeProjectile.blast(world,Vec3.atCenterOf(pos),shooter,40,2);
    }

    public static void register() {}
    @Override public Fluid getSource(){return STILL;}
    @Override public Fluid getFlowing(){return FLOW;}
    @Override public boolean isSame(Fluid other){return other instanceof Gasoline;}
    @Override public Item getBucket(){return ModItems.GAS_CAN;}
    @Override protected boolean canConvertToSource(Level level){return false;}
    @Override public int getSlopeFindDistance(LevelReader level){return 5;}
    @Override protected FluidState getNewLiquid(Level level,BlockPos pos,BlockState state){
        var result=super.getNewLiquid(level,pos,state);
        return result.getAmount()<3 ? Fluids.EMPTY.defaultFluidState() : result;
    }
    @Override public BlockState createLegacyBlock(FluidState state){
        return POOL.defaultBlockState().setValue(LiquidBlock.LEVEL,getLegacyLevel(state));
    }
    private static final class Source extends Gasoline {
        public int getAmount(FluidState state){return 8;}
        public boolean isSource(FluidState state){return true;}
    }
    private static final class Stream extends Gasoline {
        @Override protected void createFluidStateDefinition(StateDefinition.Builder<Fluid,FluidState> builder) {
            super.createFluidStateDefinition(builder);builder.add(LEVEL);
        }
        public int getAmount(FluidState state){return state.getValue(LEVEL);}
        public boolean isSource(FluidState state){return false;}
    }
}
