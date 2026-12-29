package dev.espiral.arsenal.client.firearm;

/*
 * Leitor e renderizador dos modelos animados do Blockbench.
 * A hierarquia de pivôs, texturas e transformações precisa acompanhar a estrutura dos JSONs fornecidos.
 */

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.espiral.arsenal.client.RitualWeaponOverlay;
import net.minecraft.client.renderer.entity.ItemRenderer;
import com.mojang.math.Axis;
import dev.espiral.arsenal.EspiralArsenal;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.joml.Vector3f;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Reads both supplied BB formats, including per-face UV rotation, nested pivots and scale keys. */
public final class BlockbenchRig {
    public record Node(String id, String name, Vector3f origin, Vector3f rotation, Vector3f scale,
                       List<Node> children, List<Cube> cubes, int arm) {}
    public record Quad(float[][] points, float[][] uvs, int texture, Vector3f normal) {}
    public record Cube(Vector3f origin, Vector3f rotation, List<Quad> quads) {}
    public record Texture(ResourceLocation location, float width, float height, boolean skin) {}
    private static final String[] FACES = {"north","south","west","east","down","up"};
    private static final int[][] INDICES = {{0,3,2,1},{4,5,6,7},{0,4,7,3},{1,2,6,5},{0,1,5,4},{3,7,6,2}};
    // Blockbench UV origin is the top-left corner as viewed from outside each face.
    private static final int[][] FIRST_PERSON_FACES = {{2,1,0,3},{7,4,5,6},{3,0,4,7},{6,5,1,2},{4,0,1,5},{3,7,6,2}};
    private final List<Node> roots;
    private final Map<String, AnimationClip> clips;
    private final List<Texture> textures;
    private final Map<String,Node> named = new HashMap<>();

    private BlockbenchRig(List<Node> roots, Map<String,Node> nodes, Map<String,AnimationClip> clips,
                          List<Texture> textures) {
        this.roots=List.copyOf(roots);this.clips=Map.copyOf(clips);
        this.textures=List.copyOf(textures);
        nodes.values().forEach(node -> named.put(node.name(), node));
    }
    public Map<String, AnimationClip> clips() { return clips; }
    public Node named(String name) { return named.get(name); }

    public static BlockbenchRig load(String folder, String file) {
        String path="/assets/espiral_arsenal/firearm_animations/"+folder+"/"+file+".json";
        try(var stream=BlockbenchRig.class.getResourceAsStream(path)) {
            if(stream==null)throw new IllegalStateException("Missing animation rig "+path);
            JsonObject data=JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();
            Map<String,JsonObject> groups=index(data.getAsJsonArray("groups")),elements=index(data.getAsJsonArray("elements"));
            List<Texture> textures=new ArrayList<>();
            JsonObject resolution=data.getAsJsonObject("resolution");
            for(JsonElement entry:data.getAsJsonArray("textures")) {
                JsonObject texture=entry.getAsJsonObject();
                boolean skin=texture.get("location").isJsonNull();
                textures.add(new Texture(skin?null:EspiralArsenal.id(texture.get("location").getAsString()),
                        value(texture,"uv_width",value(resolution,"width",64)),
                        value(texture,"uv_height",value(resolution,"height",64)),skin));
            }
            Map<String,Node> nodes=new LinkedHashMap<>();List<Node> roots=new ArrayList<>();
            for(JsonElement entry:data.getAsJsonArray("outliner"))
                if(entry.isJsonObject())roots.add(node(entry.getAsJsonObject(),groups,elements,textures,nodes,0,folder.equals("first") || folder.equals("ritual") && file.endsWith("_effect")));
            Map<String,AnimationClip> clips=new LinkedHashMap<>();
            for(JsonElement entry:data.getAsJsonArray("animations")) {
                AnimationClip clip=AnimationClip.parse(entry.getAsJsonObject());clips.put(clip.name(),clip);
            }
            if(clips.isEmpty())throw new IllegalStateException("No clips in "+path);
            return new BlockbenchRig(roots,nodes,clips,textures);
        }catch(Exception error){throw new IllegalStateException("Could not read firearm rig "+path,error);}
    }
    private static Map<String,JsonObject> index(JsonArray array) {
        Map<String,JsonObject> result=new HashMap<>();if(array!=null)for(JsonElement item:array){JsonObject o=item.getAsJsonObject();result.put(o.get("uuid").getAsString(),o);}return result;
    }
    private static float value(JsonObject object,String key,float fallback){return object==null?fallback:AnimationClip.number(object.get(key),fallback);}
    private static Node node(JsonObject outline,Map<String,JsonObject> groups,Map<String,JsonObject> elements,
                             List<Texture> textures,Map<String,Node> nodes,int inheritedArm,boolean firstPerson) {
        String id=outline.get("uuid").getAsString();JsonObject group=groups.getOrDefault(id,outline);
        String name=group.has("name")?group.get("name").getAsString():id;
        int arm=(name.equals("braco_direito") || name.equals("braco_direita"))?1:name.equals("braco_esquerdo")?-1:inheritedArm;
        List<Node> children=new ArrayList<>();List<Cube> cubes=new ArrayList<>();
        for(JsonElement child:outline.getAsJsonArray("children")){
            if(child.isJsonObject())children.add(node(child.getAsJsonObject(),groups,elements,textures,nodes,arm,firstPerson));
            else {
                JsonObject element=elements.get(child.getAsString());
                if(element!=null&&(!element.has("export")||element.get("export").getAsBoolean())){cubes.add(cube(element,textures,firstPerson));}
            }
        }
        Node result=new Node(id,name,AnimationClip.vector(group.getAsJsonArray("origin"),0),
                AnimationClip.vector(group.getAsJsonArray("rotation"),0),AnimationClip.vector(group.getAsJsonArray("scale"),1),
                List.copyOf(children),List.copyOf(cubes),arm);nodes.put(id,result);return result;
    }
    private static boolean textured(JsonObject faces, String key) {
        var face = faces.getAsJsonObject(key);
        return face != null && face.has("texture") && !face.get("texture").isJsonNull();
    }
    private static Cube cube(JsonObject data,List<Texture> textures,boolean firstPerson) {
        Vector3f from=AnimationClip.vector(data.getAsJsonArray("from"),0),to=AnimationClip.vector(data.getAsJsonArray("to"),0);
        float[][] points={{from.x,from.y,from.z},{to.x,from.y,from.z},{to.x,to.y,from.z},{from.x,to.y,from.z},
                {from.x,from.y,to.z},{to.x,from.y,to.z},{to.x,to.y,to.z},{from.x,to.y,to.z}};
        List<Quad> quads=new ArrayList<>();JsonObject faces=data.getAsJsonObject("faces");
        if(faces!=null)for(int f=0;f<FACES.length;f++) {
            // These planes are rendered without culling. The reverse UV often points to a blank atlas tile.
            if (firstPerson && textures.size() == 1 && !textures.get(0).skin
                    && textures.get(0).location.getPath().startsWith("textures/ritual_effects/")
                    && ((f == 4 && from.y == to.y && textured(faces, "up"))
                    || (f == 1 && from.z == to.z && textured(faces, "north"))
                    || (f == 2 && from.x == to.x && textured(faces, "east")))) continue;
            JsonObject face=faces.getAsJsonObject(FACES[f]);
            if(face==null||!face.has("texture")||face.get("texture").isJsonNull())continue;
            int texture=face.get("texture").getAsInt();if(texture<0||texture>=textures.size())continue;
            JsonArray rect=face.getAsJsonArray("uv");if(rect==null||rect.size()<4)continue;
            float u1=AnimationClip.number(rect.get(0),0),v1=AnimationClip.number(rect.get(1),0),u2=AnimationClip.number(rect.get(2),0),v2=AnimationClip.number(rect.get(3),0);
            int turns = Math.floorMod((int)value(face,"rotation",0)/90,4);
            float[][] uv;
            int[] indices;
            if (firstPerson) {
                float[][] corners = {{u1,v1},{u1,v2},{u2,v2},{u2,v1}};
                uv = new float[4][];
                for (int vertex = 0; vertex < 4; vertex++) uv[vertex] = corners[(vertex + turns) % 4];
                indices = FIRST_PERSON_FACES[f];
            } else {
                uv = (f==0||f==3||f==5) ? new float[][]{{u1,v2},{u1,v1},{u2,v1},{u2,v2}}
                        : new float[][]{{u1,v2},{u2,v2},{u2,v1},{u1,v1}};
                for(int n=0;n<turns;n++) uv=new float[][]{uv[3],uv[0],uv[1],uv[2]};
                indices = INDICES[f];
            }
            float[][] quad=new float[4][];
            for(int n=0;n<4;n++) quad[n]=points[indices[n]];
            Vector3f normal=new Vector3f(quad[1]).sub(new Vector3f(quad[0])).cross(new Vector3f(quad[2]).sub(new Vector3f(quad[0])));
            if(normal.lengthSquared()<.000001F)continue;normal.normalize();
            quads.add(new Quad(quad,uv,texture,normal));
        }
        return new Cube(AnimationClip.vector(data.getAsJsonArray("origin"),0),AnimationClip.vector(data.getAsJsonArray("rotation"),0),List.copyOf(quads));
    }
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       AnimationClip clip, float time, boolean skipLeftArm, boolean mirrored, boolean thirdPerson) {
        var pass = new RenderPass(buffers, player, null, player.getMainHandItem().hasFoil());
        renderPass(pose, pass, light, clip, time, skipLeftArm, mirrored, thirdPerson);
        RitualWeaponOverlay.render(player.getMainHandItem(), pose, buffers, vertices ->
                renderPass(pose, new RenderPass(buffers, player, vertices, false), light,
                        clip, time, skipLeftArm, mirrored, thirdPerson));
    }

    public void renderEffect(PoseStack pose, MultiBufferSource buffers, int light, AnimationClip clip, float time) {
        var pass = new RenderPass(buffers, null, null, false);
        for (Node node : roots) renderNode(node, new Vector3f(), pose, pass, light, clip, time, false, false);
    }

    private record RenderPass(MultiBufferSource buffers, AbstractClientPlayer player, VertexConsumer overlay, boolean foil) {
        VertexConsumer vertices(Texture texture) {
            if (overlay != null) return overlay;
            var type = player == null ? RenderType.entityTranslucent(texture.location) : RenderType.entityCutoutNoCull(texture.skin ? player.getSkinTextureLocation() : texture.location);
            return foil && !texture.skin ? ItemRenderer.getFoilBufferDirect(buffers, type, false, true) : buffers.getBuffer(type);
        }
    }

    private void renderPass(PoseStack pose, RenderPass pass, int light, AnimationClip clip,
                            float time, boolean skipLeftArm, boolean mirrored, boolean thirdPerson) {
        if (thirdPerson) {
            Node body = named("body");
            pose.pushPose();
            transform(body, new Vector3f(), clip, time, pose);
            if (named("weapon_right") == null && named("tudo") != null) {
                Node arm = named("right_arm");
                transform(arm, body.origin, clip, time, pose);
                renderNode(named("tudo"), arm.origin, pose, pass, light, clip, time, false, mirrored);
            } else renderNode(named("weapon_right"), body.origin, pose, pass, light, clip, time, false, mirrored);
            pose.popPose();
        } else {
            for (Node node : roots) renderNode(node, new Vector3f(), pose, pass, light, clip, time, skipLeftArm, mirrored);
        }
    }

    private void renderNode(Node node, Vector3f parent, PoseStack pose, RenderPass pass, int light,
                            AnimationClip clip, float time, boolean skipLeftArm, boolean mirrored) {
        if (skipLeftArm && node.arm == -1) return;
        pose.pushPose();
        transform(node, parent, clip, time, pose);
        int arm = mirrored ? -node.arm : node.arm;
        boolean sleeve = arm != 0 && pass.player.isModelPartShown(arm > 0 ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE);
        for (Cube cube : node.cubes) {
            pose.pushPose();
            pose.translate((cube.origin.x - node.origin.x) / 16, (cube.origin.y - node.origin.y) / 16,
                    (cube.origin.z - node.origin.z) / 16);
            rotate(pose, cube.rotation.x, cube.rotation.y, cube.rotation.z);
            Texture lastTexture = null;
            VertexConsumer vertices = null;
            for (Quad quad : cube.quads) {
                Texture texture = textures.get(quad.texture);
                if (texture.skin && (pass.overlay != null || pass.player.isInvisible())) continue;
                if (texture != lastTexture) {
                    vertices = pass.vertices(texture);
                    lastTexture = texture;
                }
                emit(quad, cube, texture, node.arm, pose, vertices, light, pass.player, mirrored, false);
                if (texture.skin && sleeve)
                    emit(quad, cube, texture, node.arm, pose, vertices, light, pass.player, mirrored, true);
            }
            pose.popPose();
        }
        for (Node child : node.children) renderNode(child, node.origin, pose, pass, light, clip, time, skipLeftArm, mirrored);
        pose.popPose();
    }

    private static void transform(Node node, Vector3f parent, AnimationClip clip, float time, PoseStack pose) {
        Vector3f p=clip==null?new Vector3f():clip.sample(node.id,"position",time);
        Vector3f r=clip==null?new Vector3f():clip.sample(node.id,"rotation",time);
        Vector3f scale=clip==null?new Vector3f(1):clip.sample(node.id,"scale",time);
        pose.translate((node.origin.x-parent.x+p.x)/16,(node.origin.y-parent.y+p.y)/16,(node.origin.z-parent.z+p.z)/16);
        rotate(pose,node.rotation.x+r.x,node.rotation.y+r.y,node.rotation.z+r.z);
        // Scale channels replace the authored default scale, as Blockbench does.
        if(clip==null||!clip.hasChannel(node.id,"scale"))scale=new Vector3f(node.scale);
        pose.scale(scale.x,scale.y,scale.z);
    }
    private static void emit(Quad quad,Cube cube,Texture texture,int arm,PoseStack pose,VertexConsumer consumer,
                             int light,AbstractClientPlayer player,boolean mirrored,boolean sleeve){
        boolean slim=texture.skin&&player.getModelName().equals("slim");
        for(int n=0;n<4;n++){
            float[] point=quad.points[n];float x=(point[0]-cube.origin.x)/16,y=(point[1]-cube.origin.y)/16,z=(point[2]-cube.origin.z)/16;
            if(slim)x*=.75F;if(sleeve){x*=1.025F;y*=1.025F;z*=1.025F;}
            float u=quad.uvs[n][0],v=quad.uvs[n][1];
            if(texture.skin&&arm!=0){
                float baseU=arm>0?40:32,baseV=arm>0?16:48;
                if(slim){float local=u-baseU;boolean cap=v-baseV<4;
                    if(local>4&&local<=8)local=4+(local-4)*.75F;
                    else if(cap&&local>8&&local<=12)local=7+(local-8)*.75F;
                    else if(local>8&&local<=12)local-=1;
                    else if(local>12)local=11+(local-12)*.75F;
                    u=baseU+local;
                }
                int actualArm=mirrored?-arm:arm;
                if(mirrored){u+=arm>0?-8:8;v+=arm>0?32:-32;}
                if(sleeve){u+=actualArm<0?16:0;v+=actualArm>0?16:0;}
            }
            consumer.vertex(pose.last().pose(),x,y,z).color(255,255,255,255).uv(u/texture.width,v/texture.height)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                    .normal(pose.last().normal(),quad.normal.x,quad.normal.y,quad.normal.z).endVertex();
        }
    }
    private static void rotate(PoseStack pose,float x,float y,float z){
        if(z!=0)pose.mulPose(Axis.ZP.rotationDegrees(z));if(y!=0)pose.mulPose(Axis.YP.rotationDegrees(y));if(x!=0)pose.mulPose(Axis.XP.rotationDegrees(x));
    }
}
