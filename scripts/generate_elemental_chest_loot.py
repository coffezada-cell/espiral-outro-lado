"""Build the mod's structure-only chest loot tables from the supplied rarity lists."""

import json
from pathlib import Path


# Each amount is the maximum for one chest; every listed item rolls independently.
# The two unclear names, "plantocha" and "óstraco de Jiao", await clarification.
LOOT = {
    "conhecimento": [
        "book:14 writable_book:2 paper:32 map:12 yellow_dye:11 gold_nugget:20 golden_carrot:4 raw_gold:1 "
        "espiral_arsenal:pergaminho_de_conhecimento:1 espiral_arsenal:tomo_de_conhecimento:4 "
        "espiral_arsenal:anel_do_conhecimento:4",
        "espiral_arsenal:pergaminho_de_conhecimento:1 espiral_arsenal:tomo_de_conhecimento:4 "
        "espiral_arsenal:anel_do_conhecimento:4 @potion:potion:invisibility @potion:splash_potion:invisibility "
        "@potion:potion:strength @potion:splash_potion:strength writable_book:4 book:22 paper:32 map:10 "
        "spyglass:1 compass:9 clock:3 raw_gold:8 gold_ingot:14 golden_carrot:11 bell:1 lantern:6",
        "@potion:potion:invisibility @potion:splash_potion:invisibility @potion:potion:strength "
        "@potion:splash_potion:strength raw_gold_block:2 glowstone:1 bell:1 gold_ingot:19 "
        "golden_carrot:30 raw_gold:20 book:21 paper:11 map:3 enchanted_golden_apple:1 golden_apple:10 "
        "glow_ink_sac:4 glistering_melon_slice:9 glowstone_dust:7 netherite_scrap:1 "
        "espiral_arsenal:pergaminho_de_conhecimento:2 espiral_arsenal:tomo_de_conhecimento:6 "
        "espiral_arsenal:anel_do_conhecimento:6",
    ],
    "energia": [
        "chorus_fruit:10 cake:1 @potion:lingering_potion:swiftness amethyst_shard:5 sweet_berries:4 "
        "pufferfish:1 espiral_arsenal:arcade_tetris:1 gunpowder:5 glowstone_dust:3 blaze_powder:1 "
        "purple_dye:11 espiral_arsenal:lsd:4 espiral_arsenal:lampada_led:4 espiral_arsenal:pilha_9v:1",
        "espiral_arsenal:arcade_tetris:1 espiral_arsenal:arcade_legumes_vs_esqueletos:1 "
        "espiral_arsenal:arcade_james_bones:1 espiral_arsenal:arcade_socos_furiosos:1 diamond:1 coal:11 "
        "@stew:night_vision @stew:jump_boost @stew:weakness @stew:blindness @stew:poison "
        "@stew:saturation @stew:fire_resistance @stew:regeneration chorus_fruit:10 glowstone_dust:5 "
        "@potion:potion:luck skull_pottery_sherd:1 shelter_pottery_sherd:1 mourner_pottery_sherd:1 "
        "howl_pottery_sherd:1 sheaf_pottery_sherd:1 blade_pottery_sherd:1 explorer_pottery_sherd:1 "
        "gunpowder:10 blaze_powder:10 glow_ink_sac:10 espiral_arsenal:lsd:4 "
        "espiral_arsenal:lampada_led:4 espiral_arsenal:pilha_9v:1",
        "espiral_arsenal:lsd:6 espiral_arsenal:lampada_led:6 espiral_arsenal:pilha_9v:3 "
        "glowstone_dust:8 gunpowder:20 blaze_powder:8 blaze_rod:2 dragon_breath:2 disc_fragment_5:2 "
        "tnt:10 redstone_lamp:12 turtle_helmet:1 flint:3 iron_ingot:13 diamond:2 netherite_scrap:1 "
        "copper_ingot:8 firework_rocket:10 glow_ink_sac:2",
    ],
    "morte": [
        "cobweb:12 bone:11 wheat_seeds:12 pumpkin_seeds:5 string:2 beetroot_seeds:6 melon_seeds:2 "
        "quartz:6 iron_nugget:11 dried_kelp:16 soul_sand:3 spider_eye:6 chain:7 black_dye:10 "
        "espiral_arsenal:frasco_de_lodo:1 espiral_arsenal:cranio_consumido:4 espiral_arsenal:osso_com_lodo:4",
        "dried_kelp:8 echo_shard:1 iron_ingot:5 iron_nugget:30 cobweb:12 quartz:9 string:4 "
        "wither_rose:4 bone:14 @potion:splash_potion:strong_poison @potion:splash_potion:long_poison "
        "@potion:splash_potion:weakness @potion:splash_potion:slowness soul_sand:9 spider_eye:7 chain:8 "
        "espiral_arsenal:frasco_de_lodo:1 espiral_arsenal:cranio_consumido:4 espiral_arsenal:osso_com_lodo:4",
        "@potion:splash_potion:long_weakness @potion:splash_potion:turtle_master "
        "@potion:splash_potion:long_slowness @potion:splash_potion:strong_harming bone:30 "
        "iron_ingot:18 echo_shard:3 copper_ingot:13 ghast_tear:3 cobweb:4 string:5 skeleton_skull:1 "
        "wither_rose:10 @potion:splash_potion:poison diamond:4 soul_soil:12 spider_eye:3 chain:21 "
        "ancient_debris:1 coal:15 charcoal:20 espiral_arsenal:frasco_de_lodo:3 "
        "espiral_arsenal:cranio_consumido:6 espiral_arsenal:osso_com_lodo:6",
    ],
    "sangue": [
        "string:7 redstone:3 beetroot:4 beef:7 iron_axe:1 rotten_flesh:10 cobweb:6 iron_sword:1 "
        "golden_sword:1 crimson_roots:6 chain:12 weeping_vines:5 red_dye:4 espiral_arsenal:rubra:2 "
        "espiral_arsenal:coracao_de_sangue:1 espiral_arsenal:olho_de_sangue:3 "
        "espiral_arsenal:carne_de_zumbi_de_sangue:3",
        "redstone:14 rotten_flesh:16 raw_copper:3 raw_iron:2 prismarine_shard:2 nether_wart:4 "
        "leather:3 magma_cream:5 chain:13 weeping_vines:5 red_dye:4 espiral_arsenal:rubra:4 "
        "espiral_arsenal:coracao_de_sangue:1 espiral_arsenal:olho_de_sangue:4 "
        "espiral_arsenal:carne_de_zumbi_de_sangue:4",
        "@potion:splash_potion:regeneration @potion:splash_potion:strong_healing beetroot:10 "
        "beetroot_soup:2 @potion:potion:strong_strength @potion:potion:long_strength rotten_flesh:13 "
        "redstone:20 netherite_scrap:1 raw_iron:12 raw_copper:30 chain:24 weeping_vines:10 "
        "crimson_roots:7 espiral_arsenal:rubra:4 nether_wart:4 redstone:20 "
        "espiral_arsenal:coracao_de_sangue:3 espiral_arsenal:olho_de_sangue:6 "
        "espiral_arsenal:carne_de_zumbi_de_sangue:6",
    ],
}


def item_entry(token):
    parts = token.split(":")
    if parts[0] == "@potion":
        _, item, potion = parts
        name, maximum = f"minecraft:{item}", 1
        functions = [{"function": "minecraft:set_potion", "id": f"minecraft:{potion}"}]
    elif parts[0] == "@stew":
        _, effect = parts
        name, maximum = "minecraft:suspicious_stew", 1
        functions = [{"function": "minecraft:set_stew_effect", "effects": [
            {"type": f"minecraft:{effect}", "duration": {
                "type": "minecraft:uniform", "min": 10, "max": 10
            }}
        ]}]
    else:
        name, amount = token.rsplit(":", 1)
        name = name if ":" in name else f"minecraft:{name}"
        maximum = int(amount)
        functions = []
    if maximum > 1:
        functions.append({"function": "minecraft:set_count", "count": {
            "type": "minecraft:uniform", "min": 1, "max": maximum
        }})
    return {"type": "minecraft:item", "name": name,
            "conditions": [{"condition": "minecraft:random_chance", "chance": 0.5}],
            **({"functions": functions} if functions else {})}


def main():
    out = Path(__file__).resolve().parents[1] / "src/main/resources/data/espiral_arsenal/loot_tables/chests"
    out.mkdir(parents=True, exist_ok=True)
    for element, tiers in LOOT.items():
        for rarity, items in enumerate(tiers, 1):
            table = {"type": "minecraft:chest", "pools": [
                {"rolls": 1, "entries": [item_entry(token)]} for token in items.split()
            ]}
            (out / f"{element}_nivel_{rarity}.json").write_text(
                json.dumps(table, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
            )


if __name__ == "__main__":
    main()
