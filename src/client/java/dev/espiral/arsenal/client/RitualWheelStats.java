package dev.espiral.arsenal.client;

import com.google.gson.*;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.system.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Compact, version-specific presentation data; never changes ritual mechanics or prices. */
final class RitualWheelStats {
    static final int MAX_WIDTH = 104;
    static final int GAP = 7;
    enum Icon {
        DAMAGE("dano",12), BLOOD("dano_de_sangue",13), DEATH("dano_de_morte",12),
        ENERGY("dano_de_energia",12), KNOWLEDGE("dano_de_conhecimento",12),
        BONUS("mais_dano",12), HEALTH("vida",12), ARMOR("armadura",12),
        ATTACK_SPEED("velocidade_ataque",12), FIRE_RATE("cadencia",12),
        CRITICAL("chance_critica",12), MULTIPLIER("multiplicador_critico",12),
        AREA("area",12), RADIUS("raio",12), EFFECT("efeito",12);
        final String id;
        final int width;
        final ResourceLocation texture;
        Icon(String id,int width) { this.id=id;this.width=width;texture=EspiralArsenal.id("textures/gui/ritual_stats/"+id+".png"); }
        static Icon byId(String id) {
            for (Icon icon:values()) if (icon.id.equals(id)) return icon;
            throw new IllegalArgumentException("Unknown ritual stat icon: "+id);
        }
    }
    record Stat(Icon icon, Component value) {}
    record Cell(Stat stat, List<FormattedCharSequence> lines, int width, int height) {}
    record Row(List<Cell> cells, int width, int height) {}
    record Layout(List<FormattedCharSequence> name, Component version, List<Row> rows,
                  Component cost, int width, int height, float scale) {}
    private record CacheKey(RitualDefinition ritual,RitualVersion version,String cost,float bonus,float weaponBonus,Language language) {}
    private static final Map<RitualDefinition,Map<RitualVersion,List<Stat>>> PROFILES=load();
    // Only the last selected card is cached. Neither player data nor unbounded cost strings accumulate.
    private static CacheKey lastKey;
    private static Layout lastLayout;
    private RitualWheelStats() {}

    private static Map<RitualDefinition,Map<RitualVersion,List<Stat>>> load() {
        var profiles=new EnumMap<RitualDefinition,Map<RitualVersion,List<Stat>>>(RitualDefinition.class);
        String path="/assets/espiral_arsenal/ritual_wheel_stats.json";
        try(var stream=RitualWheelStats.class.getResourceAsStream(path)) {
            if(stream==null) throw new IllegalStateException("Missing "+path);
            JsonObject root=JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();
            for(RitualDefinition ritual:RitualDefinition.values()) {
                JsonObject versions=root.getAsJsonObject(ritual.id());
                if(versions==null) throw new IllegalArgumentException("Missing ritual summary "+ritual.id());
                var entries=new EnumMap<RitualVersion,List<Stat>>(RitualVersion.class);
                for(RitualVersion version:RitualVersion.values()) {
                    JsonArray items=versions.getAsJsonArray(version.name().toLowerCase(Locale.ROOT));
                    if(items==null||items.size()==0) throw new IllegalArgumentException("Missing version "+ritual+" "+version);
                    List<Stat> stats=new ArrayList<>();
                    for(JsonElement raw:items) {
                        JsonObject item=raw.getAsJsonObject();
                        Icon icon=Icon.byId(item.get("icon").getAsString());
                        Component value;
                        if(item.has("key")) {
                            var args=item.getAsJsonArray("args");
                            Object[] values=args==null?new Object[0]:new Object[args.size()];
                            for(int i=0;i<values.length;i++)values[i]=args.get(i).getAsString();
                            value=Component.translatable(item.get("key").getAsString(),values);
                        } else value=Component.literal(item.get("value").getAsString());
                        stats.add(new Stat(icon,value));
                    }
                    entries.put(version,List.copyOf(stats));
                }
                profiles.put(ritual,Map.copyOf(entries));
            }
            return Map.copyOf(profiles);
        }catch(Exception error){throw new IllegalStateException("Unable to load compact ritual summaries",error);}
    }

    static List<Stat> profile(RitualDefinition ritual,RitualVersion version) {
        return PROFILES.get(ritual).get(version);
    }

    private static Stat adjusted(RitualDefinition ritual, Stat stat) {
        if (stat.icon.ordinal() > Icon.KNOWLEDGE.ordinal() || ritual == RitualDefinition.FEAR_BLADE) return stat;
        String value = stat.value.getString();
        float bonus = ClientRitualState.damageBonus(ritual.id(), value.startsWith("+"));
        if (bonus == 0) return stat;
        // Avoid changing a wave count or a damage interval such as "4/0,5s".
        var matcher = java.util.regex.Pattern.compile("[0-9]+(?:[.,][0-9]+)?").matcher(value);
        var result = new StringBuffer();
        while (matcher.find()) {
            boolean waveCount = matcher.end() < value.length() && value.charAt(matcher.end()) == '×';
            boolean seconds = value.substring(matcher.end()).startsWith("s");
            String number = matcher.group();
            if (!waveCount && !seconds) {
                double adjusted = Double.parseDouble(number.replace(',', '.')) + bonus;
                number = java.math.BigDecimal.valueOf(adjusted).stripTrailingZeros().toPlainString();
            }
            matcher.appendReplacement(result, java.util.regex.Matcher.quoteReplacement(number));
        }
        matcher.appendTail(result);
        return new Stat(stat.icon, Component.literal(result.toString()));
    }

    static Layout layout(Minecraft client,RitualDefinition ritual,RitualVersion version,String effortCost) {
        var font=client.font;
        var name=font.split(Component.translatable(ritual.translationKey()),MAX_WIDTH);
        Component versionLabel=Component.translatable(version.translationKey()).append(" · "+version.circle(ritual)+"º");
        Component cost=Component.translatable("hud.espiral_arsenal.ritual_effort_compact",effortCost);
        List<Row> rows=new ArrayList<>();List<Cell> cells=new ArrayList<>();int rowWidth=0,rowHeight=0;
        int widest=Math.max(font.width(versionLabel),font.width(cost));
        for(var line:name)widest=Math.max(widest,font.width(line));
        for(Stat base:profile(ritual,version)) {
            Stat stat = adjusted(ritual, base);
            var lines=font.split(stat.value,MAX_WIDTH-stat.icon.width-3);
            int textWidth=0;for(var line:lines)textWidth=Math.max(textWidth,font.width(line));
            int width=stat.icon.width+3+textWidth;
            int height=Math.max(12,lines.size()*font.lineHeight);
            if(!cells.isEmpty()&&rowWidth+GAP+width>MAX_WIDTH) {
                rows.add(new Row(List.copyOf(cells),rowWidth,rowHeight));
                widest=Math.max(widest,rowWidth);cells.clear();rowWidth=0;rowHeight=0;
            }
            if(!cells.isEmpty())rowWidth+=GAP;
            cells.add(new Cell(stat,lines,width,height));rowWidth+=width;rowHeight=Math.max(rowHeight,height);
        }
        if(!cells.isEmpty()){rows.add(new Row(List.copyOf(cells),rowWidth,rowHeight));widest=Math.max(widest,rowWidth);}
        int height=name.size()*font.lineHeight+font.lineHeight+4+font.lineHeight+3;
        for(Row row:rows)height+=row.height+3;
        float fit=(float)Math.min(1,108D/Math.hypot(widest,height));
        return new Layout(name,versionLabel,List.copyOf(rows),cost,widest,height,fit);
    }

    static void render(GuiGraphics graphics,Minecraft client,RitualDefinition ritual,String effortCost) {
        RitualVersion version=ClientRitualState.version(ritual.id());
        CacheKey key=new CacheKey(ritual,version,effortCost,ClientRitualState.damageBonus(ritual.id(), false),ClientRitualState.damageBonus(ritual.id(), true),Language.getInstance());
        if(!key.equals(lastKey)){lastKey=key;lastLayout=layout(client,ritual,version,effortCost);}
        Layout card=lastLayout;
        graphics.pose().pushPose();graphics.pose().scale(card.scale,card.scale,1);
        int y=-card.height/2;
        for(var line:card.name){center(graphics,client,line,y);y+=client.font.lineHeight;}
        center(graphics,client,card.version.getVisualOrderText(),y);y+=client.font.lineHeight+4;
        for(Row row:card.rows) {
            int x=-row.width/2;
            for(Cell cell:row.cells) {
                RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.setShaderColor(1,1,1,1);
                graphics.blit(cell.stat.icon.texture,x,y+(row.height-12)/2,0,0,cell.stat.icon.width,12,cell.stat.icon.width,12);
                int textY=y+(row.height-cell.lines.size()*client.font.lineHeight)/2;
                for(var line:cell.lines){graphics.drawString(client.font,line,x+cell.stat.icon.width+3,textY,0xFFFFFFFF,false);textY+=client.font.lineHeight;}
                x+=cell.width+GAP;
            }
            y+=row.height+3;
        }
        center(graphics,client,card.cost.getVisualOrderText(),y+3);
        graphics.pose().popPose();RenderSystem.setShaderColor(1,1,1,1);RenderSystem.disableBlend();
    }
    private static void center(GuiGraphics g,Minecraft c,FormattedCharSequence line,int y){g.drawString(c.font,line,-c.font.width(line)/2,y,0xFFFFFFFF,false);}
}
