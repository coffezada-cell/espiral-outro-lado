package dev.espiral.arsenal.registry;

/*
 * Registro dos tipos de criaturas e seus atributos. Modelos e renderizadores ficam
 * no código cliente. Regras de geração também aparecem nos sistemas e arquivos de worldgen.
 */

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.AguiarProjectile;
import dev.espiral.arsenal.entity.OrderNpcEntity;
import dev.espiral.arsenal.entity.PacocaVendorEntity;
import dev.espiral.arsenal.entity.BloodZombieEntity;
import dev.espiral.arsenal.entity.AnarchicEntity;
import dev.espiral.arsenal.entity.AberradoEntity;
import dev.espiral.arsenal.entity.AfogadoEntity;
import dev.espiral.arsenal.entity.QuibungoEntity;
import dev.espiral.arsenal.entity.ShadowCrawlerEntity;
import dev.espiral.arsenal.entity.CarnicalEntity;
import dev.espiral.arsenal.entity.LurdeteEAninhaEntity;
import dev.espiral.arsenal.entity.MudTentacleEntity;
import dev.espiral.arsenal.entity.SludgeSkeletonEntity;
import dev.espiral.arsenal.entity.DeadSludgeSkeletonEntity;
import dev.espiral.arsenal.entity.ExistidoEntity;
import dev.espiral.arsenal.entity.DesovadaSpiderEntity;
import dev.espiral.arsenal.entity.AracnasitaEntity;
import dev.espiral.arsenal.entity.AracnasitaHurtbox;
import dev.espiral.arsenal.entity.VanChairSeatEntity;
import dev.espiral.arsenal.entity.BuffalinEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;

import dev.espiral.arsenal.entity.BloodVillagerEntity;
import dev.espiral.arsenal.entity.SludgeVillagerEntity;
import dev.espiral.arsenal.entity.AnarchicVillagerEntity;
import dev.espiral.arsenal.entity.ExistidoVillagerEntity;

public final class ModEntities {
    public static final EntityType<BloodVillagerEntity> BLOOD_VILLAGER = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("aldeao_de_sangue"),
            FabricEntityTypeBuilder.<BloodVillagerEntity>create(MobCategory.MONSTER, BloodVillagerEntity::new)
                    .dimensions(EntityDimensions.fixed(0.54F, 1.755F)).trackRangeChunks(8).build());
    public static final EntityType<SludgeVillagerEntity> SLUDGE_VILLAGER = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("aldeao_de_lodo"),
            FabricEntityTypeBuilder.<SludgeVillagerEntity>create(MobCategory.MONSTER, SludgeVillagerEntity::new)
                    .dimensions(EntityDimensions.fixed(0.54F, 1.755F)).trackRangeChunks(8).build());
    public static final EntityType<AnarchicVillagerEntity> ANARCHIC_VILLAGER = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("aldeao_anarquico"),
            FabricEntityTypeBuilder.<AnarchicVillagerEntity>create(MobCategory.MONSTER, AnarchicVillagerEntity::new)
                    .dimensions(EntityDimensions.fixed(0.54F, 1.755F)).trackRangeChunks(8).build());
    public static final EntityType<ExistidoVillagerEntity> EXISTIDO_VILLAGER = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("aldeao_existido"),
            FabricEntityTypeBuilder.<ExistidoVillagerEntity>create(MobCategory.MONSTER, ExistidoVillagerEntity::new)
                    .dimensions(EntityDimensions.fixed(0.54F, 1.755F)).trackRangeChunks(8).build());
    public static final EntityType<OrderNpcEntity> AGATHA = npc("agatha");
    public static final EntityType<OrderNpcEntity> IVETE = npc("ivete");
    public static final EntityType<OrderNpcEntity> IVETE_BARISTA = npc("ivete_barista");
    public static final EntityType<OrderNpcEntity> VERISSIMO = npc("verissimo");
    public static final EntityType<OrderNpcEntity> MARCELA = npc("marcela");
    public static final EntityType<OrderNpcEntity> SAMUEL = npc("samuel");
    public static final EntityType<OrderNpcEntity> AARON = npc("aaron");
    public static final EntityType<PacocaVendorEntity> PACOCA_VENDOR = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("vendedor_de_pacocas"),
            FabricEntityTypeBuilder.<PacocaVendorEntity>create(MobCategory.CREATURE, PacocaVendorEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6F, 1.8F)).trackRangeChunks(8).build());
    public static final EntityType<BloodZombieEntity> BLOOD_ZOMBIE = bloodZombie("zumbi_de_sangue");
    public static final EntityType<BloodZombieEntity> SPINY_BLOOD_ZOMBIE = bloodZombie("zumbi_espinhento");
    public static final EntityType<BloodZombieEntity> BESTIAL_BLOOD_ZOMBIE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("zumbi_bestial"),
            FabricEntityTypeBuilder.<BloodZombieEntity>create(MobCategory.MONSTER, BloodZombieEntity::new)
                    .dimensions(EntityDimensions.fixed(1.98F, 1.89F)).trackRangeChunks(8).build());
    public static final EntityType<AnarchicEntity> ANARCHIC = anarchic("anarquico");
    public static final EntityType<AnarchicEntity> UNCONTROLLED_ANARCHIC = anarchic("anarquico_descontrolado");
    public static final EntityType<AberradoEntity> ABERRADO = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("aberrado"),
            FabricEntityTypeBuilder.<AberradoEntity>create(MobCategory.MONSTER, AberradoEntity::new)
                    .dimensions(EntityDimensions.fixed(0.81F, 1.62F)).trackRangeChunks(8).build());
    public static final EntityType<QuibungoEntity> QUIBUNGO = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("quibungo"),
            FabricEntityTypeBuilder.<QuibungoEntity>create(MobCategory.CREATURE, QuibungoEntity::new)
                    .dimensions(EntityDimensions.fixed(6.84F, 13.68F)).trackRangeChunks(8).build());
    public static final EntityType<ShadowCrawlerEntity> SHADOW_CRAWLER = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("rastejador_sombrio"),
            FabricEntityTypeBuilder.<ShadowCrawlerEntity>create(MobCategory.MONSTER, ShadowCrawlerEntity::new)
                    .dimensions(EntityDimensions.fixed(0.54F, 1.62F)).trackRangeChunks(8).build());
    public static final EntityType<CarnicalEntity> CARNICAL = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("carnical"),
            FabricEntityTypeBuilder.<CarnicalEntity>create(MobCategory.MONSTER, CarnicalEntity::new)
                    .dimensions(EntityDimensions.fixed(0.81F,
                            dev.espiral.arsenal.combat.CarnicalCombatGeometry.TORSO_HEIGHT)).trackRangeChunks(8).build());
    public static final EntityType<LurdeteEAninhaEntity> LURDETE_E_ANINHA = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("lurdete_e_aninha"),
            FabricEntityTypeBuilder.<LurdeteEAninhaEntity>create(MobCategory.CREATURE, LurdeteEAninhaEntity::new)
                    .dimensions(EntityDimensions.fixed(0.72F, 0.72F)).trackRangeChunks(8).build());
    public static final EntityType<BuffalinEntity> BUFFALIN = zoglinVariant("buffalin");
    public static final EntityType<BuffalinEntity> EWELIN = zoglinVariant("ewelin");
    public static final EntityType<SludgeSkeletonEntity> SLUDGE_SKELETON = sludgeSkeleton("esqueleto_de_lodo");
    public static final EntityType<SludgeSkeletonEntity> ROOTED = sludgeSkeleton("enraizado");
    public static final EntityType<AfogadoEntity> AFOGADO = afogado("afogado", false);
    public static final EntityType<AfogadoEntity> CRAWLING_AFOGADO = afogado("afogado_rastejante", true);
    public static final EntityType<ExistidoEntity> EXISTIDO = existido("existido", MobCategory.CREATURE);
    public static final EntityType<ExistidoEntity> LEMBRADO = existido("lembrado", MobCategory.MONSTER);
    public static final EntityType<AracnasitaEntity> ARACNASITA = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("aracnasita"),
            FabricEntityTypeBuilder.<AracnasitaEntity>create(MobCategory.MONSTER, AracnasitaEntity::new)
                    .dimensions(EntityDimensions.fixed(1.5F, 1.5F)).trackRangeChunks(10).build());
    public static final EntityType<dev.espiral.arsenal.entity.CarnicalHeadHurtbox> CARNICAL_HEAD = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("carnical_head"),
            EntityType.Builder.<dev.espiral.arsenal.entity.CarnicalHeadHurtbox>of(
                    dev.espiral.arsenal.entity.CarnicalHeadHurtbox::new, MobCategory.MISC)
                    .sized(0.97F, dev.espiral.arsenal.combat.CarnicalCombatGeometry.HEAD_HEIGHT)
                    .noSave().clientTrackingRange(10).updateInterval(1)
                    .build("carnical_head"));
    public static final EntityType<AracnasitaHurtbox> ARACNASITA_HURTBOX = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("aracnasita_hurtbox"),
            EntityType.Builder.<AracnasitaHurtbox>of(AracnasitaHurtbox::new, MobCategory.MISC)
                    .sized(3.0F, 1.5F).noSave().clientTrackingRange(10).updateInterval(1)
                    .build("aracnasita_hurtbox"));
    public static final EntityType<DesovadaSpiderEntity> DESOVADA_SPIDER = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("aranha_desovada"),
            FabricEntityTypeBuilder.<DesovadaSpiderEntity>create(MobCategory.MONSTER,
                            DesovadaSpiderEntity::new)
                    .dimensions(EntityDimensions.fixed(0.63F, 0.45F)).trackRangeChunks(8).build());
    public static final EntityType<DeadSludgeSkeletonEntity> DEAD_SLUDGE_SKELETON = deadSludgeSkeleton("esqueleto_de_lodo_morto");
    public static final EntityType<DeadSludgeSkeletonEntity> DEAD_ROOTED = deadSludgeSkeleton("enraizado_morto");
    public static final EntityType<MudTentacleEntity> MUD_TENTACLE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("tentaculo_de_lodo"),
            EntityType.Builder.<MudTentacleEntity>of(MudTentacleEntity::new, MobCategory.MISC)
                    .sized(0.9F, 1.8F).noSave().clientTrackingRange(8).updateInterval(1)
                    .build("tentaculo_de_lodo"));
    public static final EntityType<VanChairSeatEntity> VAN_CHAIR_SEAT = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("cadeira_van_assento"),
            EntityType.Builder.<VanChairSeatEntity>of(VanChairSeatEntity::new, MobCategory.MISC)
                    .sized(0.01F, 0.01F).noSave().clientTrackingRange(8).updateInterval(1)
                    .build("cadeira_van_assento"));

    private static EntityType<AnarchicEntity> anarchic(String name) {
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id(name),
                FabricEntityTypeBuilder.<AnarchicEntity>create(MobCategory.MONSTER, AnarchicEntity::new)
                        .dimensions(EntityDimensions.fixed(0.585F, 1.62F)).trackRangeChunks(8).build());
    }

    private static EntityType<BuffalinEntity> zoglinVariant(String name) {
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id(name),
                FabricEntityTypeBuilder.<BuffalinEntity>create(MobCategory.MONSTER, BuffalinEntity::new)
                        .dimensions(EntityDimensions.fixed(1.26F, 1.62F)).trackRangeChunks(8).build());
    }

    private static EntityType<SludgeSkeletonEntity> sludgeSkeleton(String name) {
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id(name),
                FabricEntityTypeBuilder.<SludgeSkeletonEntity>create(MobCategory.MONSTER,
                                SludgeSkeletonEntity::new)
                        .dimensions(EntityDimensions.fixed(0.63F, 1.62F)).trackRangeChunks(8).build());
    }

    private static EntityType<AfogadoEntity> afogado(String name, boolean crawling) {
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id(name),
                FabricEntityTypeBuilder.<AfogadoEntity>create(MobCategory.MONSTER, AfogadoEntity::new)
                        .dimensions(EntityDimensions.fixed(crawling ? 0.9F : 0.63F,
                                crawling ? 0.72F : 1.62F)).trackRangeChunks(8).build());
    }

    private static EntityType<DeadSludgeSkeletonEntity> deadSludgeSkeleton(String name) {
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id(name),
                FabricEntityTypeBuilder.<DeadSludgeSkeletonEntity>create(MobCategory.MONSTER,
                                DeadSludgeSkeletonEntity::new)
                        .dimensions(EntityDimensions.fixed(0.9F, 0.45F)).trackRangeChunks(8).build());
    }

    private static EntityType<BloodZombieEntity> bloodZombie(String name) {
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id(name),
                FabricEntityTypeBuilder.<BloodZombieEntity>create(MobCategory.MONSTER, BloodZombieEntity::new)
                        .dimensions(EntityDimensions.fixed(0.765F, 1.62F)).trackRangeChunks(8).build());
    }

    private static EntityType<ExistidoEntity> existido(String name, MobCategory category) {
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id(name),
                FabricEntityTypeBuilder.<ExistidoEntity>create(category, ExistidoEntity::new)
                        .dimensions(EntityDimensions.fixed(0.585F, 1.62F)).trackRangeChunks(8).build());
    }

    private static EntityType<OrderNpcEntity> npc(String name) {
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id(name),
                FabricEntityTypeBuilder.<OrderNpcEntity>create(MobCategory.MISC, OrderNpcEntity::new)
                        .dimensions(EntityDimensions.fixed(0.6F, 1.8F)).trackRangeChunks(8).build());
    }
    public static final EntityType<AguiarProjectile> AGUIAR_PROJECTILE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            EspiralArsenal.id("aguiar_projectile"),
            FabricEntityTypeBuilder.<AguiarProjectile>create(MobCategory.MISC, AguiarProjectile::new)
                    .dimensions(EntityDimensions.fixed(.45F, .45F)).trackRangeChunks(8).trackedUpdateRate(10).build()
    );

    public static final EntityType<dev.espiral.arsenal.entity.GrenadeProjectile> GRENADE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EspiralArsenal.id("granada"),
            FabricEntityTypeBuilder.<dev.espiral.arsenal.entity.GrenadeProjectile>create(
                    MobCategory.MISC, dev.espiral.arsenal.entity.GrenadeProjectile::new)
                    .dimensions(EntityDimensions.fixed(.25F,.25F)).trackRangeChunks(6).trackedUpdateRate(2).build());

    private ModEntities() {
    }

    public static void register() {
        FabricDefaultAttributeRegistry.register(BLOOD_VILLAGER, BloodVillagerEntity.createVillagerAttributes());
        FabricDefaultAttributeRegistry.register(SLUDGE_VILLAGER, SludgeVillagerEntity.createVillagerAttributes());
        FabricDefaultAttributeRegistry.register(ANARCHIC_VILLAGER, AnarchicVillagerEntity.createVillagerAttributes());
        FabricDefaultAttributeRegistry.register(EXISTIDO_VILLAGER, ExistidoVillagerEntity.createVillagerAttributes());

        FabricDefaultAttributeRegistry.register(AGATHA, OrderNpcEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(IVETE, OrderNpcEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(IVETE_BARISTA, OrderNpcEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(VERISSIMO, OrderNpcEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(MARCELA, OrderNpcEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(SAMUEL, OrderNpcEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(AARON, OrderNpcEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(PACOCA_VENDOR, PacocaVendorEntity.createVendorAttributes());
        FabricDefaultAttributeRegistry.register(BLOOD_ZOMBIE, BloodZombieEntity.createBloodAttributes());
        FabricDefaultAttributeRegistry.register(SPINY_BLOOD_ZOMBIE, BloodZombieEntity.createSpinyAttributes());
        FabricDefaultAttributeRegistry.register(BESTIAL_BLOOD_ZOMBIE, BloodZombieEntity.createBestialAttributes());
        FabricDefaultAttributeRegistry.register(ANARCHIC, AnarchicEntity.createStandardAttributes());
        FabricDefaultAttributeRegistry.register(UNCONTROLLED_ANARCHIC, AnarchicEntity.createUncontrolledAttributes());
        FabricDefaultAttributeRegistry.register(ABERRADO, AberradoEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(QUIBUNGO, QuibungoEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(SHADOW_CRAWLER, ShadowCrawlerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CARNICAL, CarnicalEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(LURDETE_E_ANINHA, LurdeteEAninhaEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(BUFFALIN, net.minecraft.world.entity.monster.Zoglin.createAttributes());
        FabricDefaultAttributeRegistry.register(EWELIN, net.minecraft.world.entity.monster.Zoglin.createAttributes());
        FabricDefaultAttributeRegistry.register(SLUDGE_SKELETON, SludgeSkeletonEntity.createSludgeAttributes());
        FabricDefaultAttributeRegistry.register(ROOTED, SludgeSkeletonEntity.createRootedAttributes());
        FabricDefaultAttributeRegistry.register(DEAD_SLUDGE_SKELETON, DeadSludgeSkeletonEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(DEAD_ROOTED, DeadSludgeSkeletonEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(AFOGADO, AfogadoEntity.createAttributes(false));
        FabricDefaultAttributeRegistry.register(CRAWLING_AFOGADO, AfogadoEntity.createAttributes(true));
        SpawnPlacements.register(AFOGADO, SpawnPlacements.Type.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, AfogadoEntity::checkWaterSpawnRules);
        SpawnPlacements.register(CRAWLING_AFOGADO, SpawnPlacements.Type.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, AfogadoEntity::checkWaterSpawnRules);
        FabricDefaultAttributeRegistry.register(EXISTIDO, ExistidoEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(LEMBRADO, ExistidoEntity.createRememberedAttributes());
        FabricDefaultAttributeRegistry.register(ARACNASITA, AracnasitaEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(DESOVADA_SPIDER, DesovadaSpiderEntity.createAttributes());
    }
}
