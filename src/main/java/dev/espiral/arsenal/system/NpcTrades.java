package dev.espiral.arsenal.system;

/*
 * Definição e montagem das ofertas dos NPCs. Procure aqui para alterar
 * preços ou itens vendidos e acompanhe o menu de troca para a transferência dos itens.
 */

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.OrderNpcKind;
import dev.espiral.arsenal.item.ElementalStructureMapItem;
import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.List;
import java.util.Arrays;

public final class NpcTrades {
    public static final List<ElementType> ELEMENTS = List.of(
            ElementType.KNOWLEDGE, ElementType.ENERGY, ElementType.DEATH, ElementType.BLOOD);

    private NpcTrades() {}

    public static MerchantOffers create(OrderNpcKind kind, int shop, RandomSource random, boolean alternateMaps) {
        return switch (kind) {
            case AGATHA -> shop == 0 ? agathaRituals(random) : agathaItems();
            case IVETE -> shop == 0 ? iveteSkills() : iveteWeapons();
            case IVETE_BARISTA -> shop == 0 ? iveteFoods() : new MerchantOffers();
            case VERISSIMO -> shop == 1 ? verissimoTrades(random) : new MerchantOffers();
            case MARCELA -> shop == 0 ? pharmacy() : new MerchantOffers();
            case SAMUEL -> shop == 1 ? samuelMaps(alternateMaps) : new MerchantOffers();
        };
    }

    private static MerchantOffers agathaRituals(RandomSource random) {
        MerchantOffers offers = new MerchantOffers();
        List<RitualDefinition> powerful = List.of(RitualDefinition.UNMAKE_SYNAPSE,
                RitualDefinition.DEFLAGRATION, RitualDefinition.DECAY, RitualDefinition.FLAY);
        buyOnce(offers, 20, ModItems.ritualPaper(powerful.get(random.nextInt(powerful.size()))));
        List<RitualDefinition> weaponCurses = List.of(RitualDefinition.CURSE_WEAPON_KNOWLEDGE,
                RitualDefinition.CURSE_WEAPON_ENERGY, RitualDefinition.CURSE_WEAPON_DEATH,
                RitualDefinition.CURSE_WEAPON_BLOOD);
        buyOnce(offers, 17, ModItems.ritualPaper(weaponCurses.get(random.nextInt(weaponCurses.size()))));
        for (SkillDefinition skill : List.of(SkillDefinition.SPECIALIST_KNOWLEDGE, SkillDefinition.SPECIALIST_ENERGY,
                SkillDefinition.SPECIALIST_DEATH, SkillDefinition.SPECIALIST_BLOOD,
                SkillDefinition.POTENT_RITUAL)) buy(offers, 14, ModItems.skillPaper(skill));
        buy(offers, 10, ModItems.skillPaper(SkillDefinition.PARANORMAL_TOOL));
        buy(offers, 20, ModItems.skillPaper(SkillDefinition.HIDDEN_KNOWLEDGE));
        return offers;
    }

    private static MerchantOffers agathaItems() {
        MerchantOffers offers = new MerchantOffers();
        for (ElementType element : ELEMENTS) buy(offers, 26, ModItems.elementalFlask(element));
        for (ElementType element : ELEMENTS) {
            add(offers, new ItemStack(Items.COPPER_INGOT, 4), ItemStack.EMPTY, new ItemStack(component(element)));
        }
        add(offers, credits(32), flask(ElementType.BLOOD, 1), new ItemStack(ModItems.AGUIAR));
        add(offers, credits(32), flask(ElementType.DEATH, 1), new ItemStack(ModItems.KEMI));
        add(offers, credits(32), flask(ElementType.ENERGY, 1), new ItemStack(ModItems.MANOPLAS));
        add(offers, credits(32), flask(ElementType.KNOWLEDGE, 1), new ItemStack(ModItems.PUNHAL_X));
        add(offers, credits(46), new ItemStack(Items.WITHER_ROSE), new ItemStack(ModItems.ANTENA));
        add(offers, flask(ElementType.KNOWLEDGE, 2), new ItemStack(ModItems.KATANA_XENO), new ItemStack(ModItems.KATANA_ANDRE));
        add(offers, flask(ElementType.BLOOD, 2), new ItemStack(ModItems.SHOTGUN), new ItemStack(ModItems.DOZE_SANGUE));
        return offers;
    }

    private static MerchantOffers iveteSkills() {
        MerchantOffers offers = new MerchantOffers();
        SkillDefinition[] skills = {SkillDefinition.HIGH_SPEED, SkillDefinition.HEAVY_ARMOR,
                SkillDefinition.MARTIAL_ARTIST, SkillDefinition.FAST_ATTACK, SkillDefinition.APPLIED_BALLISTICS,
                SkillDefinition.BLOCKER, SkillDefinition.SHELL_LOADER, SkillDefinition.COUNTER_ATTACKER,
                SkillDefinition.OUTCAST, SkillDefinition.DODGER, SkillDefinition.OPPRESSIVE_STRIKE,
                SkillDefinition.HEAVY_STRIKE, SkillDefinition.PERCEPTIVE_INVESTIGATOR, SkillDefinition.ORDER_MEMBER,
                SkillDefinition.FIRST_IMPRESSION, SkillDefinition.HOLD_TRIGGER};
        int[] prices = {11, 13, 9, 16, 14, 10, 9, 10, 10, 10, 14, 14, 9, 9, 16, 16};
        for (int index = 0; index < skills.length; index++) buy(offers, prices[index], ModItems.skillPaper(skills[index]));
        buy(offers, 16, ModItems.skillPaper(SkillDefinition.PARAMEDIC));
        buy(offers, 18, ModItems.skillPaper(SkillDefinition.HARD_TO_FALL));
        buy(offers, 14, ModItems.skillPaper(SkillDefinition.SMOOTH_TALKER));
        return offers;
    }

    private static MerchantOffers iveteWeapons() {
        MerchantOffers offers = new MerchantOffers();
        for (Item item : List.of(ModItems.MACE, ModItems.COMMON_SWORD, ModItems.KATANA_XENO, ModItems.SPEAR,
                ModItems.MACHADO, ModItems.COMMON_AXE, ModItems.SLEDGEHAMMER, ModItems.DAGGER, ModItems.SHOTGUN)) {
            buy(offers, 4, item);
        }
        buy(offers, 6, ModItems.GLAIVE);
        buy(offers, 4, ModItems.PISTOL_1911);
        buy(offers, 2, ModItems.WOOD_MACHETE);
        buy(offers, 2, ModItems.BRASS_KNUCKLES);
        buy(offers, 2, ModItems.MACHETE);
        buy(offers, 2, ModItems.POCKET_KNIFE);
        buy(offers, 8, ModItems.ASSAULT_RIFLE);
        buy(offers, 4, ModItems.PISTOL);
        buy(offers, 4, ModItems.REVOLVER);
        buy(offers, 8, ModItems.RIFLE);
        buy(offers, 12, ModItems.SNIPER);
        add(offers, credits(1), ItemStack.EMPTY, new ItemStack(ModItems.SHORT_AMMO, 6));
        add(offers, credits(1), ItemStack.EMPTY, new ItemStack(ModItems.LONG_AMMO, 4));
        add(offers, credits(1), ItemStack.EMPTY, new ItemStack(ModItems.SHELL, 5));
        return offers;
    }

    private static MerchantOffers iveteFoods() {
        MerchantOffers offers = new MerchantOffers();
        for (Item food : List.of(ModItems.COXINHA, ModItems.PASTEL, ModItems.ENROLADINHO,
                ModItems.ENROLADINHO_DE_SALCICHA, ModItems.PAO_DE_QUEIJO,
                ModItems.PACOCA, ModItems.MAISER, ModItems.DESERTICA,
                ModItems.DOLA_COLA, ModItems.PEPS_SODA, ModItems.GUARANA,
                ModItems.COROTINHO_SDOL, ModItems.BOMBORO)) {
            add(offers, new ItemStack(Items.IRON_INGOT, 3), ItemStack.EMPTY, new ItemStack(food));
        }
        return offers;
    }

    private static MerchantOffers verissimoTrades(RandomSource random) {
        MerchantOffers offers = new MerchantOffers();
        add(offers, new ItemStack(ModItems.RELATORIO_DE_MISSAO), ItemStack.EMPTY, credits(3));
        for (ElementType element : ELEMENTS) {
            add(offers, flask(element, 1), ItemStack.EMPTY, credits(20));
        }
        SkillDefinition[] skills = SkillDefinition.values();
        RitualDefinition[] rituals = Arrays.stream(RitualDefinition.values())
                .filter(ritual -> ritual.element() != ElementType.FEAR)
                .toArray(RitualDefinition[]::new);
        buy(offers, 11, ModItems.skillPaper(skills[random.nextInt(skills.length)]));
        buy(offers, 24, ModItems.ritualPaper(rituals[random.nextInt(rituals.length)]));
        return offers;
    }

    private static MerchantOffers samuelMaps(boolean alternate) {
        MerchantOffers offers = new MerchantOffers();
        add(offers, credits(1), ItemStack.EMPTY,
                specificMap(ModItems.MAPA_CONHECIMENTO, "conhecimento", "labirinto_conhecimento", alternate));
        add(offers, credits(1), ItemStack.EMPTY,
                specificMap(ModItems.MAPA_ENERGIA, "energia", "game_house", alternate));
        add(offers, credits(1), ItemStack.EMPTY,
                specificMap(ModItems.MAPA_MORTE, "morte", "vala_espiral", alternate));
        add(offers, credits(1), ItemStack.EMPTY,
                specificMap(ModItems.MAPA_SANGUE, "sangue", "igreja_sangue", alternate));
        for (Item map : List.of(ModItems.MAPA_CONHECIMENTO, ModItems.MAPA_ENERGIA,
                ModItems.MAPA_MORTE, ModItems.MAPA_SANGUE)) {
            add(offers, new ItemStack(Items.IRON_INGOT, 8), ItemStack.EMPTY, new ItemStack(map));
        }
        return offers;
    }

    private static ItemStack specificMap(Item item, String element, String landmark, boolean alternate) {
        ItemStack stack = new ItemStack(item);
        stack.getOrCreateTag().putString(ElementalStructureMapItem.REQUESTED_STRUCTURE_TAG,
                EspiralArsenal.id(element + "/" + (alternate ? "masmorra_" + element : landmark)).toString());
        return stack;
    }

    private static MerchantOffers pharmacy() {
        MerchantOffers offers = new MerchantOffers();
        add(offers, credits(1), ItemStack.EMPTY, new ItemStack(ModItems.BANDAGEM, 2));
        add(offers, credits(1), ItemStack.EMPTY, new ItemStack(ModItems.KIT_MEDICO, 2));
        add(offers, credits(1), ItemStack.EMPTY, new ItemStack(ModItems.CICATRIZANTE));
        add(offers, credits(3), ItemStack.EMPTY, new ItemStack(ModItems.ADRENALINA));
        return offers;
    }

    public static Item component(ElementType element) {
        String id = switch (element) {
            case KNOWLEDGE -> "pergaminho_de_conhecimento";
            case ENERGY -> "pilha_9v";
            case DEATH -> "frasco_de_lodo";
            case BLOOD -> "olho_de_sangue";
            default -> throw new IllegalArgumentException("No component for " + element);
        };
        return BuiltInRegistries.ITEM.get(EspiralArsenal.id(id));
    }

    private static ItemStack credits(int count) { return new ItemStack(ModItems.CREDITOS, count); }
    private static ItemStack flask(ElementType element, int count) {
        return new ItemStack(ModItems.elementalFlask(element), count);
    }
    private static void buy(MerchantOffers offers, int price, Item item) {
        add(offers, credits(price), ItemStack.EMPTY, new ItemStack(item));
    }
    private static void buyOnce(MerchantOffers offers, int price, Item item) {
        offers.add(new MerchantOffer(credits(price), ItemStack.EMPTY, new ItemStack(item), 1, 0, 0.0F));
    }
    private static void add(MerchantOffers offers, ItemStack cost, ItemStack secondCost, ItemStack result) {
        offers.add(new MerchantOffer(cost, secondCost, result, Integer.MAX_VALUE, 0, 0.0F));
    }
}
