package dev.espiral.arsenal.registry;

/*
 * Catálogo de itens e das abas criativas. Para adicionar um item, acompanhe também
 * seu modelo, textura e tradução em resources. Os IDs registrados identificam itens nos saves.
 */

import net.minecraft.world.item.AxeItem;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.item.AdemarItem;
import dev.espiral.arsenal.item.AguiarItem;
import dev.espiral.arsenal.item.AlabardaAndreItem;
import dev.espiral.arsenal.item.ArcabuzItem;
import dev.espiral.arsenal.item.BaseWeaponItem;
import dev.espiral.arsenal.item.BestialDescontroladaItem;
import dev.espiral.arsenal.item.BomboroItem;
import dev.espiral.arsenal.item.ColossoItem;
import dev.espiral.arsenal.item.CasacoXItem;
import dev.espiral.arsenal.item.CommonAmmoType;
import dev.espiral.arsenal.item.CommonFirearmItem;
import dev.espiral.arsenal.item.Ak47Item;
import dev.espiral.arsenal.item.DoubleBarrelShotgunItem;
import dev.espiral.arsenal.item.CreditItem;
import dev.espiral.arsenal.item.CreditWalletItem;
import dev.espiral.arsenal.item.DozeAlheiaItem;
import dev.espiral.arsenal.item.DozeBorisItem;
import dev.espiral.arsenal.item.DozeSangueItem;
import dev.espiral.arsenal.item.FigoraItem;
import dev.espiral.arsenal.item.KatanaAndreItem;
import dev.espiral.arsenal.item.ManoplasItem;
import dev.espiral.arsenal.item.MutiladorNoturnoItem;
import dev.espiral.arsenal.item.MembraneMeterItem;
import dev.espiral.arsenal.item.RandomDamageWeaponItem;
import dev.espiral.arsenal.item.SkillPaperItem;
import dev.espiral.arsenal.item.RitualPaperItem;
import dev.espiral.arsenal.item.RitualComponentBagItem;
import dev.espiral.arsenal.item.RitualComponentItem;
import dev.espiral.arsenal.item.RitualBrushItem;
import dev.espiral.arsenal.item.ElementalFlaskItem;
import dev.espiral.arsenal.item.ElementalStructureMapItem;
import dev.espiral.arsenal.item.EreshkigalItem;
import dev.espiral.arsenal.item.KemiItem;
import dev.espiral.arsenal.item.LabirintoItem;
import dev.espiral.arsenal.item.FaixasFantasmaItem;
import dev.espiral.arsenal.item.FearBladeItem;
import dev.espiral.arsenal.item.HealingItem;
import dev.espiral.arsenal.item.SkateShieldItem;
import dev.espiral.arsenal.item.ModFoodItem;
import dev.espiral.arsenal.item.PunhalXItem;
import dev.espiral.arsenal.item.ProgressionResetItem;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.RitualDefinition;
import dev.espiral.arsenal.system.SkillDefinition;
import dev.espiral.arsenal.item.Protection;
import dev.espiral.arsenal.system.WeaponData;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.SpawnEggItem;

import java.util.List;
import java.util.EnumMap;
import java.util.Map;

public final class ModItems {
    public static final Item ADEMAR = register("ademar",
            new AdemarItem(Tiers.NETHERITE, tierDamage(9), speedModifier(1.6F), weaponProperties()));
    public static final Item MANOPLAS = register("manoplas",
            new ManoplasItem(Tiers.NETHERITE, tierDamage(6), speedModifier(1.7F), weaponProperties()));
    public static final Item COLOSSO = register("colosso",
            new ColossoItem(ModArmorMaterials.COLOSSO, ArmorItem.Type.HELMET, weaponProperties()));
    public static final Item MACHADO = register("machado",
            baseWeapon(9, 1.0F, "tooltip.espiral_arsenal.machado", durableWeaponProperties(650)));
    public static final Item MACHADO_DE_SANGUE = register("machado_de_sangue",
            baseWeapon(11, 1.3F, "tooltip.espiral_arsenal.machado_de_sangue", durableWeaponProperties(900)));
    public static final Item MACHADO_DEMONIO = register("machado_demonio",
            baseWeapon(15, 1.6F, "tooltip.espiral_arsenal.machado_demonio", durableWeaponProperties(1200)));
    public static final Item KATANA_ANDRE = register("katana_andre",
            new KatanaAndreItem(Tiers.NETHERITE, tierDamage(10), speedModifier(1.6F), weaponProperties()));
    public static final Item ALABARDA_ANDRE = register("alabarda_andre",
            new AlabardaAndreItem(Tiers.NETHERITE, tierDamage(15), speedModifier(1.28F), weaponProperties()));
    public static final Item AGUIAR = register("aguiar",
            new AguiarItem(Tiers.NETHERITE, tierDamage(8), speedModifier(1.7F), weaponProperties()));
    public static final Item AGUIAR_COM_CORDA = register("aguiar_com_corda",
            new AguiarItem(Tiers.NETHERITE, tierDamage(8), speedModifier(1.7F),
                    durableWeaponProperties(32),
                    "tooltip.espiral_arsenal.aguiar_com_corda"));
    public static final Item ARCABUZ = register("arcabuz", new ArcabuzItem(weaponProperties()));
    public static final Item DOZE_ALHEIA = register("doze_alheia", new DozeAlheiaItem(weaponProperties()));
    public static final Item KATANA_AGATA = register("katana_agata",
            new RandomDamageWeaponItem(Tiers.NETHERITE, tierDamage(7), speedModifier(1.6F), weaponProperties(),
                    "tooltip.espiral_arsenal.katana_agata", 3));
    public static final Item FIGORA = register("figora",
            new FigoraItem(Tiers.NETHERITE, tierDamage(13), speedModifier(1.2F), weaponProperties()));
    public static final Item DOZE_BORIS = register("doze_boris", new DozeBorisItem(weaponProperties()));
    public static final Item DOZE_SANGUE = register("doze_sangue", new DozeSangueItem(weaponProperties()));
    public static final Item KATANA_XENO = register("katana_xeno",
            baseWeapon(7, 1.6F, "tooltip.espiral_arsenal.katana_xeno", durableWeaponProperties(850)));
    public static final Item XENOBLADE = register("xenoblade",
            baseWeapon(11, 1.8F, "tooltip.espiral_arsenal.xenoblade", durableWeaponProperties(1200)));
    public static final Item BESTIAL_CONTIDA = register("bestial_contida",
            baseWeapon(14, 1.6F, "tooltip.espiral_arsenal.bestial_contida"));
    public static final Item BESTIAL_DESCONTROLADA = register("bestial_descontrolada",
            new BestialDescontroladaItem(Tiers.NETHERITE, tierDamage(16),
                    speedModifier(2.2F), weaponProperties()));
    public static final Item JOIA_PRINCIPE_DO_ODIO = register("joia_principe_do_odio",
            new Item(new Item.Properties().stacksTo(64)));

    public static final Item SHORT_AMMO = register("municao_curta",
            new dev.espiral.arsenal.item.ModifiedAmmoItem(new Item.Properties().stacksTo(64)));
    public static final Item LONG_AMMO = register("municao_longa",
            new dev.espiral.arsenal.item.ModifiedAmmoItem(new Item.Properties().stacksTo(64)));
    public static final Item SHELL = register("cartucho",
            new dev.espiral.arsenal.item.ModifiedAmmoItem(new Item.Properties().stacksTo(64)));

    public static final Item FRAG = register("granada", new dev.espiral.arsenal.item.GrenadeItem(dev.espiral.arsenal.item.GrenadeItem.Kind.FRAG));
    public static final Item GERMAN_GRENADE = register("granada_alema", new dev.espiral.arsenal.item.GrenadeItem(dev.espiral.arsenal.item.GrenadeItem.Kind.GERMAN));
    public static final Item SMOKE_GRENADE = register("granada_de_fumaca", new dev.espiral.arsenal.item.GrenadeItem(dev.espiral.arsenal.item.GrenadeItem.Kind.SMOKE));
    public static final Item FLASHBANG = register("flashbang", new dev.espiral.arsenal.item.GrenadeItem(dev.espiral.arsenal.item.GrenadeItem.Kind.FLASH));
    public static final Item POISON_GRENADE = register("veneno", new dev.espiral.arsenal.item.GrenadeItem(dev.espiral.arsenal.item.GrenadeItem.Kind.POISON));
    public static final Item MOLOTOV = register("molotov", new dev.espiral.arsenal.item.GrenadeItem(dev.espiral.arsenal.item.GrenadeItem.Kind.MOLOTOV));
    public static final Item GAS_CAN = register("galao_gasolina", new dev.espiral.arsenal.item.GasCanItem(true));
    public static final Item EMPTY_CAN = register("galao_vazia", new dev.espiral.arsenal.item.GasCanItem(false));
    public static final Item BATE_BUCHA = register("bate_bucha",
            new dev.espiral.arsenal.item.BateBuchaItem(weaponProperties()));
    public static final Item SIGNAL_FLARE = register("sinalizador",
            new dev.espiral.arsenal.item.SignalFlareItem(weaponProperties()));

    public static final Item PISTOL = register("pistola",
            new CommonFirearmItem(8.0F, 20.0D, 22, 40, 12, CommonAmmoType.SHORT,
                    false, false, false, 2.1F, "tooltip.espiral_arsenal.pistola", weaponProperties()));
    public static final Item PISTOL_1911 = register("1911",
            new CommonFirearmItem(12.0F, 20.0D, 24, 40, 8, CommonAmmoType.SHORT,
                    false, false, false, 2.1F, "tooltip.espiral_arsenal.1911", weaponProperties()));
    public static final Item WOOD_MACHETE = register("machete",
            new AxeItem(Tiers.IRON, 3, speedModifier(1.6F), durableWeaponProperties(648)));
    public static final Item BRASS_KNUCKLES = register("soco_ingles",
            new BaseWeaponItem(Tiers.IRON, 1, speedModifier(1.9F), weaponProperties(), "", true));
    public static final Item REVOLVER = register("revolver",
            new CommonFirearmItem(12.0F, 20.0D, 22, 10, 7, CommonAmmoType.SHORT,
                    false, false, true, 3.0F, "tooltip.espiral_arsenal.revolver", weaponProperties()));
    public static final Item SNIPER = register("sniper",
            new CommonFirearmItem(30.0F, 1024.0D, 40, 70, 4, CommonAmmoType.LONG,
                    false, false, false, 5.2F, "tooltip.espiral_arsenal.sniper", weaponProperties()));
    public static final Item AARON_OUTFIT = register("traje_aaron",
            new ArmorItem(ModArmorMaterials.AARON_OUTFIT, ArmorItem.Type.CHESTPLATE, new Item.Properties().stacksTo(1)));
    public static final Item RIFLE = register("rifle",
            new CommonFirearmItem(13.0F, 30.0D, 22, 10, 8, CommonAmmoType.SHORT,
                    false, false, true, 3.1F, "tooltip.espiral_arsenal.rifle", weaponProperties()));
    public static final Item ASSAULT_RIFLE = register("fuzil",
            new CommonFirearmItem(8.0F, 25.0D, 4, 40, 24, CommonAmmoType.LONG,
                    false, true, false, 1.45F, "tooltip.espiral_arsenal.fuzil", weaponProperties()));
    public static final Item SHOTGUN = register("espingarda",
            new CommonFirearmItem(2.5F, 14.0D, 26, 10, 8, CommonAmmoType.SHELL,
                    true, false, true, 4.3F, "tooltip.espiral_arsenal.espingarda", weaponProperties()));

    public static final Item AK47 = register("ak47", new Ak47Item(weaponProperties()));
    public static final Item UZI = register("uzi",
            new CommonFirearmItem(5.0F, 20.0D, 4, 40, 30, CommonAmmoType.SHORT,
                    false, true, false, 1.1F, "tooltip.espiral_arsenal.uzi", weaponProperties()));
    public static final Item DOUBLE_BARREL_SHOTGUN = register("espingarda_cano_duplo",
            new DoubleBarrelShotgunItem(2.0F, 2.5F, 14.0D,
                    "tooltip.espiral_arsenal.espingarda_cano_duplo", weaponProperties()));
    public static final Item SAWED_OFF_SHOTGUN = register("espingarda_serrada",
            new DoubleBarrelShotgunItem(2.5F, 3.0F, 9.0D,
                    "tooltip.espiral_arsenal.espingarda_serrada", weaponProperties()));

    public static final Item ANTENA = register("antena",
            baseWeapon(7, 1.6F, "tooltip.espiral_arsenal.antena"));
    public static final Item ERESHKIGAL = register("ereshkigal",
            new EreshkigalItem(Tiers.NETHERITE, tierDamage(8), speedModifier(1.5F), weaponProperties()));
    public static final Item SKATE = register("escudoskate",
            new SkateShieldItem(Tiers.NETHERITE, tierDamage(6), speedModifier(1.7F),
                    durableWeaponProperties(413)));
    public static final Item KEMI = register("kemi", new KemiItem(weaponProperties()));
    public static final Item LABIRINTO = register("labirinto",
            new LabirintoItem(ModArmorMaterials.LABIRINTO, ArmorItem.Type.HELMET, weaponProperties()));
    public static final Item FAIXAS_FANTASMA = register("faixas_fantasma",
            new FaixasFantasmaItem(ModArmorMaterials.FAIXAS_FANTASMA, ArmorItem.Type.HELMET, weaponProperties()));
    public static final Item MUTILADOR_NOTURNO = register("mutilador_noturno",
            new MutiladorNoturnoItem(ModArmorMaterials.MUTILADOR_NOTURNO, ArmorItem.Type.HELMET, weaponProperties()));
    public static final Item CASACO_X = register("casaco_x",
            new CasacoXItem(ModArmorMaterials.CASACO_X, ArmorItem.Type.CHESTPLATE, weaponProperties()));
    public static final Item FEAR_BLADE = register("lamina_do_medo",
            new FearBladeItem(Tiers.NETHERITE, tierDamage(60), speedModifier(2.0F), weaponProperties()));
    public static final Item LEONORA = register("leonora",
            baseWeapon(9, 1.3F, "tooltip.espiral_arsenal.leonora"));
    public static final Item PISTOLA_DARA = register("pistoladara",
            new CommonFirearmItem(6.0F, 16.0D, 7, 40, 20, CommonAmmoType.SHORT,
                    false, true, false, 1.7F, "tooltip.espiral_arsenal.pistoladara", weaponProperties()));
    public static final Item TACO = register("taco",
            baseWeapon(8, 1.6F, "tooltip.espiral_arsenal.taco"));

    public static final Item BROKEN_BOTTLE = register("garrafa_quebrada",
            new SwordItem(Tiers.DIAMOND, 3, speedModifier(1.6F), new Item.Properties().durability(15)));
    public static final Item DESERTICA = register("desertica",
            new ModFoodItem(foodProperties(0, 0.0F, 64), "tooltip.espiral_arsenal.desertica", UseAnim.DRINK));
    public static final Item RUBRA = register("rubra",
            new ModFoodItem(foodProperties(0, 0.0F, 64), "tooltip.espiral_arsenal.rubra", UseAnim.BOW));
    public static final Item GANJA = register("ganja",
            new ModFoodItem(durableFoodProperties(0, 0.0F, 2), "tooltip.espiral_arsenal.ganja", true, UseAnim.BOW));
    public static final Item MAISER = register("maiser",
            new ModFoodItem(foodProperties(0, 0.0F, 64), "tooltip.espiral_arsenal.maiser", UseAnim.DRINK));
    public static final Item COROTINHO_SDOL = register("corotinho_sdol",
            new ModFoodItem(foodProperties(0, 0.0F, 64), "tooltip.espiral_arsenal.corotinho_sdol", UseAnim.DRINK));
    public static final Item BOMBORO = register("bomboro",
            new BomboroItem(new Item.Properties()));
    public static final Item MANTEIGA_NA_MANTEIGA = register("manteiga_na_manteiga",
            new ModFoodItem(foodProperties(20, 0.5F, 1), "tooltip.espiral_arsenal.manteiga_na_manteiga"));
    public static final Item DOLA_COLA = register("dola_cola", new dev.espiral.arsenal.item.SodaItem(
            foodProperties(0, 0.0F, 64), "tooltip.espiral_arsenal.dola_cola"));
    public static final Item PEPS_SODA = register("peps_soda", new dev.espiral.arsenal.item.SodaItem(
            foodProperties(0, 0.0F, 64), "tooltip.espiral_arsenal.peps_soda"));
    public static final Item GUARANA = register("guarana", new dev.espiral.arsenal.item.SodaItem(
            foodProperties(0, 0.0F, 64), "tooltip.espiral_arsenal.guarana"));
    public static final Item PEANUT = register("amendoim",
            new net.minecraft.world.item.ItemNameBlockItem(ModBlocks.PEANUT_CROP, foodProperties(2, 0.5F, 64)));
    public static final Item GANJA_SEEDS = register("semente_de_maconha",
            new net.minecraft.world.item.ItemNameBlockItem(ModBlocks.GANJA_CROP, new Item.Properties()));
    public static final Item GANJA_FLOWER = register("flor_de_maconha",
            new Item(new Item.Properties()));
    public static final Item GANJA_LEAF = register("folha_de_maconha",
            new Item(new Item.Properties()));
    public static final Item GANJA_COMPONENT = register("maconha_descarboxilada",
            new Item(new Item.Properties()));
    public static final Item COFFEE = register("cafe",
            new ModFoodItem(foodProperties(0, 0, 64), "tooltip.espiral_arsenal.cafe", UseAnim.DRINK));
    public static final Item HOT_DOG = register("cachorro_quente",
            new Item(fillingFoodProperties()));
    public static final Item BRIGADEIRO = register("brigadeiro",
            new Item(fillingFoodProperties()));
    public static final Item BRIZADEIRO = register("brizadeiro",
            new Item(fillingFoodProperties()));
    public static final Item THC_LOLLIPOP = register("pirulito_thc",
            new Item(foodProperties(2, 0.5F, 64)));
    public static final Item FURY_LARVA = register("larva_da_furia",
            new ModFoodItem(foodProperties(2, 0.5F, 16), "tooltip.espiral_arsenal.larva_da_furia"));
    public static final Item PIZZA_FOUR_CHEESE = register("pizza_4queijos",
            new ModFoodItem(foodProperties(16, 15F / 32, 64), "tooltip.espiral_arsenal.pizza_4queijos"));
    public static final Item PIZZA_CALABRESA = register("pizza_calabresa",
            new ModFoodItem(foodProperties(14, 14.4F / 28, 64), "tooltip.espiral_arsenal.pizza_calabresa"));
    public static final Item PIZZA_CHICKEN = register("pizza_frango",
            new ModFoodItem(foodProperties(14, 14.4F / 28, 64), "tooltip.espiral_arsenal.pizza_frango"));
    public static final Item PIZZA_MOZZARELLA = register("pizza_mussarela",
            new ModFoodItem(foodProperties(12, 14F / 24, 64), "tooltip.espiral_arsenal.pizza_mussarela"));
    public static final Item PIZZA_ARUGULA = register("pizza_rucula",
            new ModFoodItem(foodProperties(14, 14.4F / 28, 64), "tooltip.espiral_arsenal.pizza_rucula"));
    public static final Item SEVERED_FINGER = register("dedo_decepado", new dev.espiral.arsenal.item.SeveredFingerItem(new Item.Properties().stacksTo(1)));
    public static final Item PACOCA = register("pacoca",
            new ModFoodItem(foodProperties(2, 2.5F, 64), "tooltip.espiral_arsenal.pacoca"));
    public static final Item COXINHA = register("coxinha", new Item(fillingFoodProperties()));
    public static final Item PASTEL = register("pastel", new Item(fillingFoodProperties()));
    public static final Item ENROLADINHO = register("enroladinho", new Item(fillingFoodProperties()));
    public static final Item ENROLADINHO_DE_SALCICHA = register("enroladinho_de_salcicha",
            new Item(fillingFoodProperties()));
    public static final Item PAO_DE_QUEIJO = register("pao_de_queijo", new Item(fillingFoodProperties()));
    public static final Item NEX_RESETER = register("nex_reseter",
            new ProgressionResetItem(ProgressionResetItem.Kind.NEX));
    public static final Item CLASS_RESETER = register("class_reseter",
            new ProgressionResetItem(ProgressionResetItem.Kind.CLASS));
    public static final Item TRANSCENDER_RESETER = register("trancender_reseter",
            new ProgressionResetItem(ProgressionResetItem.Kind.TRANSCEND));

    public static final Item CHAVE_CONHECIMENTO = register("chave_conhecimento", new Item(new Item.Properties().stacksTo(64)));
    public static final Item CHAVE_ENERGIA = register("chave_energia", new Item(new Item.Properties().stacksTo(64)));
    public static final Item CHAVE_MORTE = register("chave_morte", new Item(new Item.Properties().stacksTo(64)));
    public static final Item CHAVE_SANGUE = register("chave_sangue", new Item(new Item.Properties().stacksTo(64)));
    public static final Item CHAVE_CARNICAL = register("chave_carnical", new Item(new Item.Properties().stacksTo(64)));
    public static final Item CHAVE_SANATORIO = register("chave_sanatorio", new Item(new Item.Properties().stacksTo(64)));
    public static final Item DOCUMENTO_SANATORIO = register("documento_sanatorio",
            new dev.espiral.arsenal.item.MissionDocumentItem(ModBlocks.DOCUMENTO_SANATORIO,
                    new Item.Properties().stacksTo(1)));
    public static final Item DOCUMENTO_CARNICAL = register("documento_carnical",
            new dev.espiral.arsenal.item.MissionDocumentItem(ModBlocks.DOCUMENTO_CARNICAL,
                    new Item.Properties().stacksTo(1)));
    public static final Item MAPA_MISSAO_SANATORIO = register("mapa_missao_sanatorio",
            new dev.espiral.arsenal.item.MissionMapItem("sanatorio", new Item.Properties().stacksTo(1)));
    public static final Item MAPA_MISSAO_CARNICAL = register("mapa_missao_carnical",
            new dev.espiral.arsenal.item.MissionMapItem("carnical", new Item.Properties().stacksTo(1)));
    public static final Item MAPA_MISSAO_ARACNASITA = register("mapa_missao_aracnasita",
            new dev.espiral.arsenal.item.MissionMapItem("aracnasita", new Item.Properties().stacksTo(1)));
    public static final Item SCRAP = register("sucata", new Item(new Item.Properties()));
    public static final Item METAL_PLATE = register("chapa_de_metal", new Item(new Item.Properties()));
    public static final Item CURSED_PLATE = register("placa_de_sucata_amaldicoada", new Item(new Item.Properties()));
    public static final Item CREDITOS = register("creditos", new CreditItem());
    public static final Item CARTEIRA = register("carteira", new CreditWalletItem());
    public static final Item SELO_COMUNIDADE = register("selo_comunidade", new Item(new Item.Properties()
            .stacksTo(1).food(new FoodProperties.Builder().nutrition(1).saturationMod(0.0F).build())));
    public static final Item WALK_QUEST = register("walk_quest", new dev.espiral.arsenal.item.WalkQuestItem());
    public static final Item BUSSOLA_DA_ORDEM = register("bussola_da_ordem", new dev.espiral.arsenal.item.OrdoCompassItem());
    public static final Item BANDAGEM = register("bandagem", new HealingItem(HealingItem.Kind.BANDAGE));
    public static final Item BANDAGEM_SUJA = register("bandagem_suja", new HealingItem(HealingItem.Kind.DIRTY_BANDAGE));
    public static final Item KIT_MEDICO = register("kit_medico", new HealingItem(HealingItem.Kind.MEDICAL_KIT));
    public static final Item CICATRIZANTE = register("cicatrizante", new HealingItem(HealingItem.Kind.HEALING_AGENT));
    public static final Item MELATONINA = register("melatonina", new dev.espiral.arsenal.item.MedicationItem(
            dev.espiral.arsenal.item.MedicationItem.Kind.MELATONIN));
    public static final Item LISDEXANFETAMINA = register("lisdexanfetamina", new dev.espiral.arsenal.item.MedicationItem(
            dev.espiral.arsenal.item.MedicationItem.Kind.LISDEXAMFETAMINE));
    public static final Item ANTIEMETICO = register("antiemetico", new dev.espiral.arsenal.item.MedicationItem(
            dev.espiral.arsenal.item.MedicationItem.Kind.ANTIEMETIC));
    public static final Item ADRENALINA = register("adrenalina", new HealingItem(HealingItem.Kind.ADRENALINE));
    public static final Item MAPA_CONHECIMENTO = register("mapa_conhecimento", new ElementalStructureMapItem("conhecimento"));
    public static final Item MAPA_ENERGIA = register("mapa_energia", new ElementalStructureMapItem("energia"));
    public static final Item MAPA_MORTE = register("mapa_morte", new ElementalStructureMapItem("morte"));
    public static final Item MAPA_SANGUE = register("mapa_sangue", new ElementalStructureMapItem("sangue"));
    public static final Item MEMBRANE_METER = register("medidor_de_membrana",
            new MembraneMeterItem(new Item.Properties()));
    public static final Item RELATORIO_DE_MISSAO = register("relatorio_de_missao", new Item(new Item.Properties().stacksTo(64)));
    public static final Item AARON_SPAWN_EGG = register("aaron_spawn_egg",
            new SpawnEggItem(ModEntities.AARON, 0x2B2A28, 0xFF5555, new Item.Properties()));
    public static final Item AGATHA_SPAWN_EGG = register("agatha_spawn_egg",
            new SpawnEggItem(ModEntities.AGATHA, 0x292222, 0x9B191E, new Item.Properties()));
    public static final Item IVETE_SPAWN_EGG = register("ivete_spawn_egg",
            new SpawnEggItem(ModEntities.IVETE, 0x344E5A, 0xD8D6E1, new Item.Properties()));
    public static final Item IVETE_BARISTA_SPAWN_EGG = register("ivete_barista_spawn_egg",
            new SpawnEggItem(ModEntities.IVETE_BARISTA, 0x344E5A, 0xD8D6E1, new Item.Properties()));
    public static final Item VERISSIMO_SPAWN_EGG = register("verissimo_spawn_egg",
            new SpawnEggItem(ModEntities.VERISSIMO, 0x292929, 0xC0BBB2, new Item.Properties()));
    public static final Item MARCELA_SPAWN_EGG = register("marcela_spawn_egg",
            new SpawnEggItem(ModEntities.MARCELA, 0xBD946A, 0xE6C7A0, new Item.Properties()));
    public static final Item PACOCA_VENDOR_SPAWN_EGG = register("vendedor_de_pacocas_spawn_egg",
            new SpawnEggItem(ModEntities.PACOCA_VENDOR, 0x794A30, 0xE8C080, new Item.Properties()));
    public static final Item SAMUEL_SPAWN_EGG = register("samuel_spawn_egg",
            new SpawnEggItem(ModEntities.SAMUEL, 0x24472E, 0x654A36, new Item.Properties()));
    public static final Item BLOOD_VILLAGER_SPAWN_EGG = register("aldeao_de_sangue_spawn_egg",
            new SpawnEggItem(ModEntities.BLOOD_VILLAGER, 0x5C3831, 0xA01A20, new Item.Properties()));
    public static final Item SLUDGE_VILLAGER_SPAWN_EGG = register("aldeao_de_lodo_spawn_egg",
            new SpawnEggItem(ModEntities.SLUDGE_VILLAGER, 0x504838, 0x202323, new Item.Properties()));
    public static final Item ANARCHIC_VILLAGER_SPAWN_EGG = register("aldeao_anarquico_spawn_egg",
            new SpawnEggItem(ModEntities.ANARCHIC_VILLAGER, 0x554338, 0xA240CB, new Item.Properties()));
    public static final Item EXISTIDO_VILLAGER_SPAWN_EGG = register("aldeao_existido_spawn_egg",
            new SpawnEggItem(ModEntities.EXISTIDO_VILLAGER, 0x504333, 0xDBC34B, new Item.Properties()));
    public static final Item BLOOD_ZOMBIE_SPAWN_EGG = register("zumbi_de_sangue_spawn_egg",
            new SpawnEggItem(ModEntities.BLOOD_ZOMBIE, 0x3C0B0B, 0xB21D1D, new Item.Properties()));
    public static final Item SPINY_BLOOD_ZOMBIE_SPAWN_EGG = register("zumbi_espinhento_spawn_egg",
            new SpawnEggItem(ModEntities.SPINY_BLOOD_ZOMBIE, 0x2B0808, 0xD04928, new Item.Properties()));
    public static final Item BESTIAL_BLOOD_ZOMBIE_SPAWN_EGG = register("zumbi_bestial_spawn_egg",
            new SpawnEggItem(ModEntities.BESTIAL_BLOOD_ZOMBIE, 0x380808, 0xB72C22, new Item.Properties()));
    public static final Item ANARCHIC_SPAWN_EGG = register("anarquico_spawn_egg",
            new SpawnEggItem(ModEntities.ANARCHIC, 0x1C1723, 0xB882C9, new Item.Properties()));
    public static final Item UNCONTROLLED_ANARCHIC_SPAWN_EGG = register("anarquico_descontrolado_spawn_egg",
            new SpawnEggItem(ModEntities.UNCONTROLLED_ANARCHIC, 0x250D2E, 0xEC58CB, new Item.Properties()));
    public static final Item ABERRADO_SPAWN_EGG = register("aberrado_spawn_egg",
            new SpawnEggItem(ModEntities.ABERRADO, 0x15181D, 0x59C9E7, new Item.Properties()));
    public static final Item QUIBUNGO_SPAWN_EGG = register("quibungo_spawn_egg",
            new SpawnEggItem(ModEntities.QUIBUNGO, 0x54211D, 0xA44B3D, new Item.Properties()));
    public static final Item SHADOW_CRAWLER_SPAWN_EGG = register("rastejador_sombrio_spawn_egg",
            new SpawnEggItem(ModEntities.SHADOW_CRAWLER, 0x18171B, 0xA31B25, new Item.Properties()));
    public static final Item CARNICAL_SPAWN_EGG = register("carnical_spawn_egg",
            new SpawnEggItem(ModEntities.CARNICAL, 0x171616, 0xA52C22, new Item.Properties()));
    public static final Item LURDETE_E_ANINHA_SPAWN_EGG = register("lurdete_e_aninha_spawn_egg",
            new SpawnEggItem(ModEntities.LURDETE_E_ANINHA, 0x242322, 0xB9B2A8, new Item.Properties()));
    public static final Item BUFFALIN_SPAWN_EGG = register("buffalin_spawn_egg",
            new SpawnEggItem(ModEntities.BUFFALIN, 0x573C32, 0xC8A489, new Item.Properties()));
    public static final Item EWELIN_SPAWN_EGG = register("ewelin_spawn_egg",
            new SpawnEggItem(ModEntities.EWELIN, 0x7B625E, 0xD9B8B0, new Item.Properties()));
    public static final Item SLUDGE_SKELETON_SPAWN_EGG = register("esqueleto_de_lodo_spawn_egg",
            new SpawnEggItem(ModEntities.SLUDGE_SKELETON, 0x1B2222, 0x697E67, new Item.Properties()));
    public static final Item ROOTED_SPAWN_EGG = register("enraizado_spawn_egg",
            new SpawnEggItem(ModEntities.ROOTED, 0x151B18, 0x47634D, new Item.Properties()));
    public static final Item AFOGADO_SPAWN_EGG = register("afogado_spawn_egg",
            new SpawnEggItem(ModEntities.AFOGADO, 0x273633, 0x729184, new Item.Properties()));
    public static final Item CRAWLING_AFOGADO_SPAWN_EGG = register("afogado_rastejante_spawn_egg",
            new SpawnEggItem(ModEntities.CRAWLING_AFOGADO, 0x1E2926, 0x87A697, new Item.Properties()));
    public static final Item EXISTIDO_SPAWN_EGG = register("existido_spawn_egg",
            new SpawnEggItem(ModEntities.EXISTIDO, 0x29271B, 0xA69856, new Item.Properties()));
    public static final Item LEMBRADO_SPAWN_EGG = register("lembrado_spawn_egg",
            new SpawnEggItem(ModEntities.LEMBRADO, 0x2A281B, 0xE2D071, new Item.Properties()));
    public static final Item ARACNASITA_SPAWN_EGG = register("aracnasita_spawn_egg",
            new SpawnEggItem(ModEntities.ARACNASITA, 0x211A1E, 0x8B1729, new Item.Properties()));
    public static final Item CHAVE_ARACNASITA = register("chave_aracnasita",
            new Item(new Item.Properties().stacksTo(64)));
    public static final Item DESOVADA_SPIDER_SPAWN_EGG = register("aranha_desovada_spawn_egg",
            new SpawnEggItem(ModEntities.DESOVADA_SPIDER, 0x171719, 0xA4121C, new Item.Properties()));

    public static final Item GLAIVE = register("glaive",
            baseWeapon(8, 1.5F, "tooltip.espiral_arsenal.glaive"));
    public static final Item MACHETE = register("facao",
            baseWeapon(6, 1.7F, ""));
    public static final Item POCKET_KNIFE = register("canivete",
            baseWeapon(5, 1.9F, ""));

    public static final Item DAGGER = register("punhal",
            baseWeapon(6, 1.8F, "tooltip.espiral_arsenal.punhal"));
    public static final Item PUNHAL_X = register("punhal_x",
            new PunhalXItem(Tiers.NETHERITE, tierDamage(6), speedModifier(1.6F), weaponProperties()));
    public static final Item COMMON_SWORD = register("espada",
            baseWeapon(7, 1.6F, "tooltip.espiral_arsenal.espada"));
    public static final Item SPEAR = register("lanca",
            baseWeapon(8, 1.3F, "tooltip.espiral_arsenal.lanca"));
    public static final Item COMMON_AXE = register("machado_comum",
            baseWeapon(8, 1.3F, "tooltip.espiral_arsenal.machado_comum"));
    public static final Item MACE = register("massa",
            baseWeapon(9, 1.0F, "tooltip.espiral_arsenal.massa"));
    public static final Item SLEDGEHAMMER = register("marreta",
            baseWeapon(10, 0.8F, "tooltip.espiral_arsenal.marreta"));

    public static final Map<Protection, ArmorItem> PROTECTIONS = new java.util.EnumMap<>(Protection.class);
    static {
        for (var p : Protection.values()) {
            if (p == Protection.CALCA_CARGO) {
                PROTECTIONS.put(p, register(p.id(), new net.minecraft.world.item.DyeableArmorItem(p, p.type, new Item.Properties()) {
                    @Override public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level world,
                            List<net.minecraft.network.chat.Component> lines, net.minecraft.world.item.TooltipFlag flag) {
                        lines.add(net.minecraft.network.chat.Component.literal("Mochila +" + p.slots));
                    }
                }));
                continue;
            }
            PROTECTIONS.put(p, register(p.id(), new ArmorItem(p, p.type, new Item.Properties()) {
                private final com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier> equipped = p.attributes(super.getDefaultAttributeModifiers(p.type.getSlot()));

                @Override public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier> getDefaultAttributeModifiers(net.minecraft.world.entity.EquipmentSlot slot) {
                    return slot == p.type.getSlot() ? equipped : super.getDefaultAttributeModifiers(slot);
                }

                @Override public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level world,
                        List<net.minecraft.network.chat.Component> lines, net.minecraft.world.item.TooltipFlag flag) {
                    if (p.slots > 0) lines.add(net.minecraft.network.chat.Component.literal("Mochila +" + p.slots));
                    if (p == Protection.FAIXAS_DA_VIDENCIA) lines.add(net.minecraft.network.chat.Component.literal(
                            "Melhora seus reflexos, mas afeta sua visão. Agache para ter chance de ignorar o dano."));
                    if (p == Protection.VISLUMBRE_DO_FIM) lines.add(net.minecraft.network.chat.Component.literal(
                            "Cuidado pra onde olha, as espirais podem ser sua perdição."));
                }
            }));
        }
    }

    public static final Map<SkillDefinition, Item> SKILL_PAPERS = registerSkillPapers();
    public static final Map<RitualDefinition, Item> RITUAL_PAPERS = registerRitualPapers();
    public static final Map<ElementType, Item> ELEMENTAL_FLASKS = registerElementalFlasks();
    public static final Map<ElementType, RitualBrushItem> RITUAL_BRUSHES = registerRitualBrushes();
    public static final Map<ElementType, RitualComponentBagItem> RITUAL_COMPONENT_BAGS = registerRitualComponentBags();
    public static final List<RitualComponentItem> RITUAL_COMPONENTS = List.of(
            ritualComponent("anel_do_conhecimento", ElementType.KNOWLEDGE),
            ritualComponent("carne_de_zumbi_de_sangue", ElementType.BLOOD),
            ritualComponent("coracao_de_sangue", ElementType.BLOOD),
            ritualComponent("cranio_consumido", ElementType.DEATH),
            ritualComponent("frasco_de_lodo", ElementType.DEATH),
            ritualComponent("lampada_led", ElementType.ENERGY),
            ritualComponent("tomo_de_conhecimento", ElementType.KNOWLEDGE),
            ritualComponent("pergaminho_de_conhecimento", ElementType.KNOWLEDGE),
            ritualComponent("lsd", ElementType.ENERGY),
            ritualComponent("olho_de_sangue", ElementType.BLOOD),
            ritualComponent("osso_com_lodo", ElementType.DEATH),
            ritualComponent("pilha_9v", ElementType.ENERGY));
    public static final Item LOCKED_SLOT = register("slot_bloqueado", new Item(new Item.Properties().stacksTo(1)));

    private static final List<Item> WEAPON_ITEMS = createWeaponItems();
    private static final List<Item> MISSION_ITEMS = List.of(
            CHAVE_CONHECIMENTO, CHAVE_ENERGIA, CHAVE_MORTE, CHAVE_SANGUE,
            CHAVE_CARNICAL, CHAVE_SANATORIO, CHAVE_ARACNASITA, DOCUMENTO_SANATORIO, DOCUMENTO_CARNICAL,
            MAPA_MISSAO_SANATORIO, MAPA_MISSAO_CARNICAL, MAPA_MISSAO_ARACNASITA,
            MAPA_CONHECIMENTO, MAPA_ENERGIA, MAPA_MORTE, MAPA_SANGUE, MEMBRANE_METER,
            RELATORIO_DE_MISSAO, SCRAP, METAL_PLATE, CURSED_PLATE, CREDITOS, CARTEIRA, SELO_COMUNIDADE, BUSSOLA_DA_ORDEM, WALK_QUEST, JOIA_PRINCIPE_DO_ODIO,
            NEX_RESETER, CLASS_RESETER, TRANSCENDER_RESETER,
            BANDAGEM, BANDAGEM_SUJA,
            KIT_MEDICO, CICATRIZANTE, ADRENALINA, MELATONINA, LISDEXANFETAMINA, ANTIEMETICO,
            AARON_SPAWN_EGG, AARON_OUTFIT, AGATHA_SPAWN_EGG, IVETE_SPAWN_EGG, IVETE_BARISTA_SPAWN_EGG,
            VERISSIMO_SPAWN_EGG, MARCELA_SPAWN_EGG,
            SAMUEL_SPAWN_EGG, PACOCA_VENDOR_SPAWN_EGG,
            BLOOD_VILLAGER_SPAWN_EGG, SLUDGE_VILLAGER_SPAWN_EGG, ANARCHIC_VILLAGER_SPAWN_EGG, EXISTIDO_VILLAGER_SPAWN_EGG,
            BLOOD_ZOMBIE_SPAWN_EGG, SPINY_BLOOD_ZOMBIE_SPAWN_EGG,
            BESTIAL_BLOOD_ZOMBIE_SPAWN_EGG,
            ANARCHIC_SPAWN_EGG, UNCONTROLLED_ANARCHIC_SPAWN_EGG, ABERRADO_SPAWN_EGG,
            QUIBUNGO_SPAWN_EGG, SHADOW_CRAWLER_SPAWN_EGG, CARNICAL_SPAWN_EGG, LURDETE_E_ANINHA_SPAWN_EGG,
            BUFFALIN_SPAWN_EGG, EWELIN_SPAWN_EGG,
            SLUDGE_SKELETON_SPAWN_EGG, ROOTED_SPAWN_EGG,
            AFOGADO_SPAWN_EGG, CRAWLING_AFOGADO_SPAWN_EGG,
            EXISTIDO_SPAWN_EGG, LEMBRADO_SPAWN_EGG, DESOVADA_SPIDER_SPAWN_EGG, ARACNASITA_SPAWN_EGG);

    private ModItems() {
    }

    private static BaseWeaponItem baseWeapon(int displayedDamage, float displayedSpeed, String descriptionKey) {
        return baseWeapon(displayedDamage, displayedSpeed, descriptionKey, weaponProperties());
    }

    private static BaseWeaponItem baseWeapon(int displayedDamage, float displayedSpeed, String descriptionKey,
                                             Item.Properties properties) {
        return new BaseWeaponItem(Tiers.NETHERITE, tierDamage(displayedDamage), speedModifier(displayedSpeed),
                properties, descriptionKey, true);
    }

    private static int tierDamage(int displayedDamage) {
        return Math.max(0, displayedDamage - 5);
    }

    private static float speedModifier(float displayedSpeed) {
        return displayedSpeed - 4.0F;
    }

    private static Item.Properties weaponProperties() {
        return new Item.Properties().stacksTo(1).fireResistant();
    }

    private static Item.Properties durableWeaponProperties(int durability) {
        return new Item.Properties().durability(durability).fireResistant();
    }

    private static Item.Properties foodProperties(int nutrition, float saturation, int stackSize) {
        return new Item.Properties().stacksTo(stackSize).food(new FoodProperties.Builder()
                .nutrition(nutrition).saturationMod(saturation).alwaysEat().build());
    }

    private static Item.Properties fillingFoodProperties() {
        // Four drumsticks are 8 hunger points.
        return new Item.Properties().stacksTo(64).food(new FoodProperties.Builder()
                .nutrition(8).saturationMod(13.0F / 16.0F).build());
    }

    private static Item.Properties durableFoodProperties(int nutrition, float saturation, int durability) {
        return new Item.Properties().durability(durability).food(new FoodProperties.Builder()
                .nutrition(nutrition).saturationMod(saturation).alwaysEat().build());
    }

    private static <T extends Item> T register(String name, T item) {
        return Registry.register(BuiltInRegistries.ITEM, EspiralArsenal.id(name), item);
    }

    public static void register() {
        var washing = net.minecraft.core.cauldron.CauldronInteraction.WATER;
        washing.put(Protection.CALCA_CARGO.item(), washing.get(net.minecraft.world.item.Items.LEATHER_LEGGINGS));
        CompostingChanceRegistry.INSTANCE.add(GANJA_LEAF, 0.3F);
    }

    public static void addWeaponsToCreativeTab(CreativeModeTab.Output output) {
        WEAPON_ITEMS.forEach(output::accept);
        PROTECTIONS.values().forEach(output::accept);
        List.of(FRAG, GERMAN_GRENADE, FLASHBANG, SMOKE_GRENADE, POISON_GRENADE, MOLOTOV, GAS_CAN, EMPTY_CAN).forEach(output::accept);
        for (Item ammo : List.of(SHORT_AMMO, LONG_AMMO, SHELL)) {
            for (var modification : dev.espiral.arsenal.item.AmmoModification.values()) {
                ItemStack stack = new ItemStack(ammo);
                if (modification.supports(stack)) {
                    modification.apply(stack);
                    output.accept(stack);
                }
            }
        }
    }

    public static List<Item> rewardableWeapons() {
        return WEAPON_ITEMS.stream()
                .filter(item -> item != BROKEN_BOTTLE)
                .filter(item -> WeaponData.isWeapon(item.getDefaultInstance()))
                .toList();
    }

    public static void addSkillsToCreativeTab(CreativeModeTab.Output output) {
        for (SkillDefinition skill : SkillDefinition.values()) output.accept(skillPaper(skill));
    }

    public static void addFoodsToCreativeTab(CreativeModeTab.Output output) {
        output.accept(DESERTICA);
        output.accept(RUBRA);
        output.accept(GANJA);
        output.accept(MAISER);
        output.accept(COROTINHO_SDOL);
        output.accept(BOMBORO);
        output.accept(DOLA_COLA);
        output.accept(PEPS_SODA);
        output.accept(GUARANA);
        output.accept(MANTEIGA_NA_MANTEIGA);
        output.accept(PEANUT);
        output.accept(GANJA_SEEDS);
        output.accept(GANJA_FLOWER);
        output.accept(GANJA_LEAF);
        output.accept(GANJA_COMPONENT);
        output.accept(COFFEE);
        output.accept(HOT_DOG);
        output.accept(BRIGADEIRO);
        output.accept(BRIZADEIRO);
        output.accept(THC_LOLLIPOP);
        output.accept(FURY_LARVA);
        output.accept(PIZZA_FOUR_CHEESE);
        output.accept(PIZZA_CALABRESA);
        output.accept(PIZZA_CHICKEN);
        output.accept(PIZZA_MOZZARELLA);
        output.accept(PIZZA_ARUGULA);
        output.accept(PACOCA);
        output.accept(COXINHA);
        output.accept(PASTEL);
        output.accept(ENROLADINHO);
        output.accept(ENROLADINHO_DE_SALCICHA);
        output.accept(PAO_DE_QUEIJO);
    }

    public static void addMissionItemsToCreativeTab(CreativeModeTab.Output output) {
        MISSION_ITEMS.forEach(output::accept);
    }

    public static void addRitualsToCreativeTab(CreativeModeTab.Output output) {
        output.accept(SEVERED_FINGER);
        for (ElementType element : ElementType.values()) {
            for (RitualDefinition ritual : RitualDefinition.values()) {
                if (ritual.element() == element) output.accept(ritualPaper(ritual));
            }
            Item flask = elementalFlask(element);
            if (flask != null) output.accept(flask);
            Item brush = RITUAL_BRUSHES.get(element);
            if (brush != null) output.accept(brush);
            RitualComponentBagItem bag = RITUAL_COMPONENT_BAGS.get(element);
            if (bag != null) output.accept(bag);
            for (RitualComponentItem component : RITUAL_COMPONENTS) {
                if (component.element() == element) output.accept(component);
            }
        }
    }

    private static Map<ElementType, RitualBrushItem> registerRitualBrushes() {
        Map<ElementType, RitualBrushItem> brushes = new EnumMap<>(ElementType.class);
        for (ElementType element : ElementType.values()) {
            if (element == ElementType.FEAR) continue;
            brushes.put(element, register("pincel_" + element.id(),
                    new RitualBrushItem(element, new Item.Properties())));
        }
        return Map.copyOf(brushes);
    }

    public static Item elementalFlask(ElementType element) { return ELEMENTAL_FLASKS.get(element); }
    public static Item skillPaper(SkillDefinition skill) { return SKILL_PAPERS.get(skill); }
    public static Item ritualPaper(RitualDefinition ritual) { return RITUAL_PAPERS.get(ritual); }

    @org.jetbrains.annotations.Nullable
    public static RitualComponentBagItem ritualComponentBag(RitualDefinition ritual) {
        return RITUAL_COMPONENT_BAGS.get(ritual.element());
    }

    private static Map<SkillDefinition, Item> registerSkillPapers() {
        Map<SkillDefinition, Item> result = new EnumMap<>(SkillDefinition.class);
        for (SkillDefinition skill : SkillDefinition.values()) {
            result.put(skill, register("habilidade_" + skill.id(),
                    new SkillPaperItem(skill, new Item.Properties().stacksTo(1))));
        }
        return Map.copyOf(result);
    }

    private static Map<RitualDefinition, Item> registerRitualPapers() {
        Map<RitualDefinition, Item> result = new EnumMap<>(RitualDefinition.class);
        for (RitualDefinition ritual : RitualDefinition.values()) {
            result.put(ritual, register("ritual_" + ritual.id(),
                    new RitualPaperItem(ritual, new Item.Properties().stacksTo(1))));
        }
        return Map.copyOf(result);
    }

    private static Map<ElementType, Item> registerElementalFlasks() {
        Map<ElementType, Item> result = new EnumMap<>(ElementType.class);
        for (ElementType element : ElementType.values()) {
            if (element == ElementType.FEAR) continue;
            result.put(element, register("frasco_elemental_" + element.id(),
                    new ElementalFlaskItem(element, new Item.Properties().durability(3))));
        }
        return Map.copyOf(result);
    }

    private static Map<ElementType, RitualComponentBagItem> registerRitualComponentBags() {
        Map<ElementType, RitualComponentBagItem> result = new EnumMap<>(ElementType.class);
        for (ElementType element : ElementType.values()) {
            if (element == ElementType.FEAR) continue;
            result.put(element, register("bolsa_componentes_" + element.id(),
                    new RitualComponentBagItem(element, new Item.Properties().stacksTo(1))));
        }
        return Map.copyOf(result);
    }

    private static RitualComponentItem ritualComponent(String id, ElementType element) {
        return register(id, new RitualComponentItem(element, new Item.Properties().stacksTo(64)));
    }

    private static List<Item> createWeaponItems() {
        return List.of(
                ADEMAR, FIGORA, DOZE_BORIS, BESTIAL_CONTIDA, BESTIAL_DESCONTROLADA,
                DOZE_SANGUE, DOZE_ALHEIA, KATANA_AGATA, KATANA_ANDRE, ALABARDA_ANDRE,
                MANOPLAS, ANTENA, LABIRINTO, FAIXAS_FANTASMA, MUTILADOR_NOTURNO, CASACO_X,
                AGUIAR, AGUIAR_COM_CORDA, KEMI, ERESHKIGAL, XENOBLADE,
                ARCABUZ, MACE, COMMON_SWORD, KATANA_XENO, MACHADO, COMMON_AXE,
                SLEDGEHAMMER, DAGGER, PUNHAL_X, SHOTGUN, ASSAULT_RIFLE, PISTOL, REVOLVER,
                PISTOL_1911, WOOD_MACHETE, BRASS_KNUCKLES, AK47, UZI, DOUBLE_BARREL_SHOTGUN, SAWED_OFF_SHOTGUN, MACHETE, POCKET_KNIFE, GLAIVE,
                RIFLE, SNIPER, LEONORA, PISTOLA_DARA, SKATE, TACO, BROKEN_BOTTLE,
                MACHADO_DE_SANGUE, MACHADO_DEMONIO,
                SPEAR, COLOSSO,
                SHORT_AMMO, LONG_AMMO, SHELL, BATE_BUCHA, SIGNAL_FLARE);
    }
}
