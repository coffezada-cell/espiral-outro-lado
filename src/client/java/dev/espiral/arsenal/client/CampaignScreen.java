package dev.espiral.arsenal.client;

import com.mojang.math.Axis;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.system.Campaign;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class CampaignScreen extends Screen {
    private static final String[] NAMES={"Sanatório","Aracnasita","Casa da Família Batista"};
    private static final String[] CAPTIONS={"SANATÓRIO","ARACNASITA","FAMÍLIA BATISTA"};
    private static final int CARD_WIDTH=96, CARD_HEIGHT=80, BOARD_LEFT=16, COLUMN_STEP=128;
    private static final int MISSION_X=BOARD_LEFT+COLUMN_STEP;
    private static final String[] BOSSES={"Lurdete e Aninha","Aracnasita","Carniçal"};
    private static final int[] FIRST={0,10,15};
    private static final int[][] SIZES={{710,690},{465,435},{375,592},{838,946},{573,751},{598,522},{640,852},{656,920},{413,646},{425,471},{238,275},{254,306},{653,929},{627,872},{324,197},{1000,1248},{535,673},{639,801},{619,777},{782,1006},{649,818},{641,784},{553,690},{1000,1301},{536,678},{643,801},{501,632},{637,801},{425,530},{526,643},{290,176}};
    private static int tracked=-1;
    private static int clueCount = -1;
    private static final int PIN_X=186, PIN_Y=249;
    private final Screen parent;
    private final int npc, quests;
    private final int[] states;
    private int mission=-1, page, pin, scroll, maxScroll;
    private float scale,ox,oy;
    private boolean zoom, moved;
    private double magnification=1, panX, panY;

    private CampaignScreen(int npc,int[] states,int pin,int quests,Screen parent) {
        super(Component.literal("Missões do Veríssimo"));
        this.parent=parent;
        this.npc=npc; this.states=states; this.pin=pin; this.quests=quests;
    }
    @Override public void onClose() { minecraft.setScreen(parent); }

    static java.util.function.Function<Screen, CampaignScreen> read(net.minecraft.network.FriendlyByteBuf b, int id) {
        int[] data={b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte()};
        int selected=b.readByte(), quests=b.readVarInt();
        return parent -> new CampaignScreen(id,data,selected,quests,parent);
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Campaign.OPEN,(client,handler,b,sender)-> {
            var screen = read(b, b.readVarInt());
            client.execute(()-> { if(client.getConnection()==handler) client.setScreen(screen.apply(null)); });
        });
        ClientPlayNetworking.registerGlobalReceiver(Campaign.PIN,(client,handler,b,sender)-> {
            int value=b.readInt();
            client.execute(()-> { if(client.getConnection()==handler) tracked=value; });
        });
        ClientPlayNetworking.registerGlobalReceiver(Campaign.CLUE,(client,handler,b,sender)-> {
            int count = b.readByte();
            client.execute(() -> {
                if (client.getConnection() == handler) clueCount = count;
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,client) -> { tracked = -1; clueCount = -1; });
    }
    private static String objective(int i,int state) {
        if ((state&3)==3) return "Missão concluída";
        return (i==1?"":"Documentos "+Math.min(4,state>>3)+"/4  ")+BOSSES[i]+((state&4)!=0?" 1/1":" 0/1");
    }
    public static void hud(GuiGraphics g,Minecraft client) {
        if (client.screen instanceof CampaignScreen) return;
        if (clueCount >= 0) {
            int y = g.guiHeight() - 30;
            art(g, "pista_hud", 6, y, 24, 24);
            g.drawString(client.font, clueCount + "/4", 33, y + (24 - client.font.lineHeight) / 2, 0xffffff);
        }
        if(tracked<0 || tracked/64>=3)return;
        int i=tracked/64, state=tracked%64;
        var text=(state&3)==1?"Aceite com o Veríssimo":objective(i,state);
        int x=g.guiWidth()-Math.max(client.font.width(text),client.font.width(NAMES[i]))-12;
        g.fill(x-4,28,g.guiWidth()-4,55,0xa0100c12);
        g.drawString(client.font,NAMES[i],x,32,0xffe597);
        g.drawString(client.font,text,x,43,0xffffff);
    }
    protected void init() {
        scale=Math.min(width/512f,height/288f);
        ox=(width-512*scale)/2; oy=(height-288*scale)/2;
        if (zoom) clampPan();
    }
    private int x(double mx){return (int)((mx-ox)/scale);}
    private int y(double my){return (int)((my-oy)/scale);}
    private static boolean over(int x,int y,int l,int t,int w,int h){return x>=l&&x<l+w&&y>=t&&y<t+h;}
    private static void art(GuiGraphics g,String name,int x,int y,int w,int h) {
        g.blit(EspiralArsenal.id("textures/gui/campanha/"+name+".png"),x,y,w,h,0,0,w,h,w,h);
    }
    private int count() {
        int state=states[mission];
        return switch(mission) {
            case 0 -> new int[]{4,5,6,8,9,10}[state>>3];
            case 1 -> (state&3)==3?5:4;
            default -> new int[]{0,4,8,13,16,16}[state>>3];
        };
    }
    private static void cover(GuiGraphics g, int index, int x, int y, int w, int h) {
        int textureWidth = index == 0 ? 2843 : 854;
        int textureHeight = index == 0 ? 1597 : 480;
        // Keep the full group in the Sanatório cover, preserving the other photos' zoom.
        int sourceWidth = switch(index) {
            case 0 -> Math.min(textureWidth, textureHeight * w / h);
            case 1 -> 760;
            default -> 780;
        };
        int sourceHeight = sourceWidth * h / w;
        g.blit(EspiralArsenal.id("textures/gui/campanha/local_" + index + ".png"),
                x, y, w, h, (textureWidth - sourceWidth) / 2f, (textureHeight - sourceHeight) / 2f,
                sourceWidth, sourceHeight, textureWidth, textureHeight);
    }
    private void photo(GuiGraphics g,int id,int cx,int cy,int width,int height) {
        int[] size=SIZES[id];
        double factor=Math.min(width/(double)size[0],height/(double)size[1]);
        int w=(int)(size[0]*factor), h=(int)(size[1]*factor);
        art(g,"pista_"+id,cx-w/2,cy-h/2,w,h);
    }
    private void text(GuiGraphics g,String str,int x,int y,int color) {
        g.drawString(font,str,x-font.width(str)/2,y,color,false);
    }
    private static int cardTop(int index) { return 9 + index * 92; }

    private static int cardAt(int x, int y) {
        for (int i=0; i<CAPTIONS.length; i++) {
            if (over(x,y,MISSION_X,cardTop(i),CARD_WIDTH,CARD_HEIGHT)) return i;
        }
        return -1;
    }

    private void drawBoard(GuiGraphics g, int hovered) {
        for (int col=0; col<4; col++) {
            if (col!=1) art(g,"em_breve",BOARD_LEFT+col*COLUMN_STEP+2,cardTop(0)+1,92,78);
        }
        for (int i=0; i<CAPTIONS.length; i++) {
            int top=cardTop(i), status=states[i]&3;
            if (i==hovered) g.fill(MISSION_X-2,top-2,MISSION_X+CARD_WIDTH+2,top+CARD_HEIGHT+2,0x70ffe9b5);
            if (status>0) cover(g,i,MISSION_X+8,top+7,80,50);
            else g.fill(MISSION_X+8,top+7,MISSION_X+88,top+57,0xff191312);
            art(g,"polaroid"+i,MISSION_X,top,CARD_WIDTH,CARD_HEIGHT);
            art(g,status==3?"mission_completa":status==0?"mission_bloqueada":"mission_desbloqueada",
                    MISSION_X+78,top,16,16);

            // Follow the paper's lower edge, keeping longer captions inside the white strip.
            String caption=CAPTIONS[i];
            float fit=Math.min(1f,76f/font.width(caption));
            g.pose().pushPose();
            g.pose().translate(MISSION_X+48,top+(i==1?62:64),0);
            g.pose().mulPose(Axis.ZP.rotationDegrees(i==0?-2f:i==1?-4f:0f));
            g.pose().scale(fit,fit,1);
            text(g,caption,0,-4,0x302523);
            g.pose().popPose();
        }
    }

    private String cardHint(int i) {
        return switch (states[i]&3) {
            case 0 -> i==0?"Missões do Samuel "+Math.min(4,quests)+"/4":"Conclua "+NAMES[i-1];
            case 1 -> "Disponível";
            default -> objective(i,states[i]);
        };
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt) {
        g.fill(0,0,width,height,0xff281819);
        g.pose().pushPose(); g.pose().translate(ox,oy,0); g.pose().scale(scale,scale,1);
        int x=x(mx),y=y(my);
        art(g,"fundo",0,0,512,288);
        int hovered=mission<0 ? cardAt(x,y) : -1;
        if(mission<0) {
            drawBoard(g,hovered);
        } else {
            int status=states[mission]&3;
            g.fill(0,0,512,288,0x99000000);
            art(g,"mission_pasta",10,8,222,269);
            art(g,"mission_pasta_polaroid",40,10,126,141);
            cover(g,mission,55,47,96,55);
            text(g,mission==2 ? "Casa Batista" : NAMES[mission],103,116,0x301918);
            art(g,"mission_back"+(over(x,y,14,43,17,12)?"_select":""),14,43,17,12);
            boolean pinned=pin==mission;
            boolean pinHover=over(x,y,PIN_X-3,PIN_Y-2,15,15);
            if (parent == null) art(g,(pinned?"mission_fixed":"mission_fix")+(pinHover?"_select":""),PIN_X,PIN_Y,9,10);
            String report=objective(mission,states[mission])+"\n"+CampaignText.TEXT[mission][status==3?1:0];
            var lines=font.split(Component.literal(report),151);
            maxScroll=Math.max(0,lines.size()-8); scroll=Mth.clamp(scroll,0,maxScroll);
            for(int j=0;j<8 && j+scroll<lines.size();j++)
                g.drawString(font,lines.get(j+scroll),52,155+j*10,0x381a16,false);
            art(g,"mission_scroll",40,155+scroll*70/Math.max(1,maxScroll),7,7);
            if(status==1 && parent!=null) text(g,"Fale com o Veríssimo",120,248,0x381a16);
            else if(status==1) art(g,"mission_aceitar"+(over(x,y,57,242,118,20)?"_select":""),57,242,118,20);
            else art(g,status==2?"mission_em_progresso":"mission_comcluida",50,241,130,22);
            int total=count();
            if(total>0) {
                photo(g,FIRST[mission]+page,355,133,247,224);
                text(g,(page+1)+" / "+total,355,260,0xffffff);
                if(page>0) art(g,"passar_documento"+(over(x,y,313,255,20,20)?"_select":""),313,255,20,20);
                if(page+1<total) {
                    String arrow = "passar_documento" + (over(x,y,379,255,20,20)?"_select":"");
                    g.blit(EspiralArsenal.id("textures/gui/campanha/"+arrow+".png"),
                            379,255,20,20,20,0,-20,20,20,20);
                }
            } else text(g,"Encontre documentos na mansão.",355,137,0xffffff);
        }
        art(g,"moldura",0,0,512,288);
        g.pose().popPose();
        if (zoom) {
            g.fill(0,0,width,height,0xe0100a0a);
            photo(g,FIRST[mission]+page,(int)(width/2.+panX),(int)(height/2.+panY),
                    (int)((width-6)*magnification),(int)((height-6)*magnification));
        } else if (parent==null && mission>=0 && over(x,y,PIN_X-3,PIN_Y-2,15,15)) {
            g.renderTooltip(font,Component.literal(pin==mission?"Desafixar missão":"Fixar missão"),mx,my);
        } else if (mission>=0 && count()>0 && over(x,y,231,20,247,224)) {
            g.renderTooltip(font,Component.literal("Clique para ampliar • Roda para zoom"),mx,my);
        }
        if (hovered>=0) g.renderTooltip(font,Component.literal(cardHint(hovered)),mx,my);
    }
    private void send(boolean accept) {
        var b=PacketByteBufs.create();
        b.writeVarInt(npc); b.writeByte(mission); b.writeBoolean(accept);
        ClientPlayNetworking.send(Campaign.OPEN,b);
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        int x=x(mx),y=y(my);
        if (button != 0) return false;
        if(zoom){moved=false;return true;}
        if(mission<0) {
            int i=cardAt(x,y);
            if(i>=0 && (states[i]&3)>0) {
                mission=i;page=scroll=0;return true;
            }
        } else if(over(x,y,14,43,17,12)) mission=-1;
        else if(parent==null && over(x,y,PIN_X-3,PIN_Y-2,15,15)){send(false);pin=pin==mission?-1:mission;}
        else if(parent==null && (states[mission]&3)==1 && over(x,y,57,242,118,20)){send(true);onClose();}
        else if(page>0 && over(x,y,313,255,20,20)) page--;
        else if(page+1<count() && over(x,y,379,255,20,20)) page++;
        else if(count()>0 && over(x,y,231,20,247,224)) {
            zoom=true; magnification=1; panX=panY=0;
            // Ignore the release of the click that opened the viewer.
            moved=true;
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double amount) {
        if (zoom) {
            double old=magnification;
            magnification=Mth.clamp(old*Math.pow(1.25,amount),1,6);
            panX+=(x-width/2.-panX)*(1-magnification/old);
            panY+=(y-height/2.-panY)*(1-magnification/old);
            clampPan();
        } else if (mission>=0) scroll=Mth.clamp(scroll-(int)Math.signum(amount),0,maxScroll);
        return true;
    }
    private void clampPan() {
        int[] size=SIZES[FIRST[mission]+page];
        double factor=magnification*Math.min((width-6.)/size[0],(height-6.)/size[1]);
        double maxX=Math.max(0,(size[0]*factor-width+6)/2);
        double maxY=Math.max(0,(size[1]*factor-height+6)/2);
        panX=Mth.clamp(panX,-maxX,maxX);
        panY=Mth.clamp(panY,-maxY,maxY);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy) {
        if (!zoom || button!=0) return super.mouseDragged(x,y,button,dx,dy);
        moved=true;
        panX+=dx; panY+=dy;
        clampPan();
        return true;
    }
    @Override public boolean mouseReleased(double x,double y,int button) {
        if (!zoom || button!=0) return super.mouseReleased(x,y,button);
        if (!moved) zoom=false;
        return true;
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE && mission >= 0) {
            if (zoom) zoom = false;
            else mission = -1;
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
    @Override public boolean isPauseScreen(){return false;}
}
