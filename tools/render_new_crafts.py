"""Render the five new crafting recipes using their actual Minecraft textures."""

from io import BytesIO
import json
from pathlib import Path
from zipfile import ZipFile

from PIL import Image, ImageDraw, ImageFont


ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "src/main/resources/data/espiral_arsenal"
TEXTURES = ROOT / "src/main/resources/assets/espiral_arsenal/textures"
OUTPUT = ROOT / "build/recipe-previews"
VANILLA_JAR = Path("/home/yuri/.gradle/caches/fabric-loom/1.20.1/minecraft-client.jar")

RECIPES = [
    ("chiseled_stone_brick_tiles", "Ladrilho de tijolo de pedra talhado", "chiseled_stone_bricks", "chiseled_stone_brick_tiles", "4 blocos", (160, 166, 177)),
    ("bolsa_componentes_sangue", "Bolsa de Componentes de Sangue", "coracao_de_sangue", "bolsa_componentes_sangue", "Qualquer componente de Sangue", (227, 77, 77)),
    ("bolsa_componentes_morte", "Bolsa de Componentes de Morte", "frasco_de_lodo", "bolsa_componentes_morte", "Qualquer componente de Morte", (143, 103, 190)),
    ("bolsa_componentes_energia", "Bolsa de Componentes de Energia", "lampada_led", "bolsa_componentes_energia", "Qualquer componente de Energia", (86, 211, 211)),
    ("bolsa_componentes_conhecimento", "Bolsa de Componentes de Conhecimento", "pergaminho_de_conhecimento", "bolsa_componentes_conhecimento", "Qualquer componente de Conhecimento", (237, 199, 83)),
]

FONT_PATH = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
FONT_BOLD_PATH = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
TITLE_FONT = ImageFont.truetype(FONT_BOLD_PATH, 23)
LABEL_FONT = ImageFont.truetype(FONT_PATH, 18)
SMALL_FONT = ImageFont.truetype(FONT_PATH, 16)


def mod_texture(kind, name):
    return Image.open(TEXTURES / kind / f"{name}.png").convert("RGBA")


def vanilla_texture(kind, name):
    with ZipFile(VANILLA_JAR) as jar:
        data = jar.read(f"assets/minecraft/textures/{kind}/{name}.png")
    return Image.open(BytesIO(data)).convert("RGBA")


def draw_texture(card, texture, x, y, size):
    width, height = texture.size
    # Animated textures stack frames vertically; the first frame is the icon.
    if height > width:
        texture = texture.crop((0, 0, width, width))
    icon = texture.resize((size, size), Image.Resampling.NEAREST)
    card.alpha_composite(icon, (x, y))


def draw_slot(draw, x, y, size):
    draw.rounded_rectangle((x, y, x + size, y + size), radius=5,
                           fill=(65, 69, 78), outline=(139, 145, 156), width=2)
    draw.rectangle((x + 4, y + 4, x + size - 4, y + size - 4), fill=(51, 54, 62))


def render(recipe_id, title, component_icon, output_icon, detail, accent):
    recipe_path = DATA / "recipes" / f"{recipe_id}.json"
    recipe = json.loads(recipe_path.read_text(encoding="utf-8"))
    assert recipe["type"] == "minecraft:crafting_shaped"
    assert recipe["result"]["item"] == f"espiral_arsenal:{recipe_id}"

    card = Image.new("RGBA", (670, 330), (29, 31, 39, 255))
    draw = ImageDraw.Draw(card)
    draw.rounded_rectangle((7, 7, 663, 323), radius=18,
                           fill=(40, 43, 53), outline=accent, width=3)
    draw.text((29, 25), title, font=TITLE_FONT, fill=(245, 245, 247))
    draw.text((29, 58), "Bancada de fabricação 3 × 3", font=SMALL_FONT, fill=(186, 191, 201))

    grid_x, grid_y, slot, gap = 37, 91, 64, 5
    for row in range(3):
        for column in range(3):
            draw_slot(draw, grid_x + column * (slot + gap),
                      grid_y + row * (slot + gap), slot)

    if recipe_id == "chiseled_stone_brick_tiles":
        ingredient = vanilla_texture("block", "chiseled_stone_bricks")
        positions = [(1, 0), (1, 1), (2, 0), (2, 1)]
        assert recipe["pattern"] == ["CC", "CC"]
        result_texture = mod_texture("block", output_icon)
    else:
        leather = vanilla_texture("item", "leather")
        ingredient = mod_texture("item", component_icon)
        positions = [(0, 1), (2, 0), (2, 1), (2, 2)]
        assert recipe["pattern"] == [" L ", " C ", "LLL"]
        assert recipe["key"]["C"]["tag"] == f"espiral_arsenal:ritual_components_{recipe_id.removeprefix('bolsa_componentes_')}"
        for row, column in positions:
            x = grid_x + column * (slot + gap) + 8
            y = grid_y + row * (slot + gap) + 8
            draw_texture(card, leather, x, y, 48)
        positions = [(1, 1)]
        result_texture = mod_texture("item", output_icon)

    for row, column in positions:
        x = grid_x + column * (slot + gap) + 8
        y = grid_y + row * (slot + gap) + 8
        draw_texture(card, ingredient, x, y, 48)

    draw.polygon([(297, 170), (347, 170), (347, 151), (374, 194),
                  (347, 237), (347, 218), (297, 218)], fill=(173, 179, 192))
    result_x, result_y, result_size = 433, 139, 108
    draw_slot(draw, result_x, result_y, result_size)
    draw_texture(card, result_texture, result_x + 14, result_y + 14, 80)
    count = recipe["result"].get("count", 1)
    if count > 1:
        draw.text((result_x + 72, result_y + 74), str(count),
                  font=TITLE_FONT, fill=(255, 255, 255), stroke_width=2,
                  stroke_fill=(0, 0, 0))
    draw.text((385, 258), f"Resultado: {count}×", font=LABEL_FONT, fill=(240, 241, 244))
    draw.text((29, 303), detail, font=SMALL_FONT, fill=accent)

    OUTPUT.mkdir(parents=True, exist_ok=True)
    path = OUTPUT / f"{recipe_id}.png"
    card.convert("RGB").save(path)
    return path


if __name__ == "__main__":
    for specification in RECIPES:
        print(render(*specification))
