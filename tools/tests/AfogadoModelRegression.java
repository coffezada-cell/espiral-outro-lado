package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.AfogadoEntity;
import dev.espiral.arsenal.system.AfogadoNexBudget;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.List;

public final class AfogadoModelRegression {
    public static void main(String[] args) {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        for (boolean crawling : List.of(false, true)) {
            var attributes = AfogadoEntity.createAttributes(crawling).build();
            require(attributes.getBaseValue(Attributes.MAX_HEALTH) == (crawling ? 50 : 40), "health");
            require(attributes.getBaseValue(Attributes.ARMOR) == (crawling ? 14 : 8), "armor");
            require(attributes.getBaseValue(Attributes.MOVEMENT_SPEED) == 0.15D, "walk speed");
            ModelPart root = AfogadoModel.createBodyLayer(crawling).bakeRoot();
            AfogadoModel model = new AfogadoModel(root, crawling);
            int[] cubes = {0};
            root.visit(new com.mojang.blaze3d.vertex.PoseStack(), (pose, path, index, cube) -> cubes[0]++);
            require(cubes[0] == 16, "all sixteen cubes must bake");
            List<String> animations = crawling ? List.of("parado]", "andando", "ataque", "ataque2")
                    : List.of("parado]", "andando", "correndo", "atacando", "atacando2", "atacando3");
            for (String animation : animations) {
                require(AfogadoModel.source(crawling).animations().containsKey(animation), "missing " + animation);
                for (int sample = 0; sample <= 40; sample++) {
                    model.reset();
                    model.animate(animation, sample / 20.0F, 1, false);
                    root.getAllParts().forEach(part -> require(Float.isFinite(part.x) && Float.isFinite(part.y)
                            && Float.isFinite(part.z) && Float.isFinite(part.xRot) && Float.isFinite(part.yRot)
                            && Float.isFinite(part.zRot), "animation produced invalid transforms"));
                }
            }
            require(crawling || AfogadoModel.source(false).animations().containsKey("correndo"), "standing run");
            if (crawling) require(!AfogadoModel.source(true).animations().containsKey("correndo"), "crawler must not run");
        }
        int count = 0, awarded = 0;
        for (int kill = 0; kill < 100; kill++) {
            if (AfogadoNexBudget.canAward(count)) { count = AfogadoNexBudget.nextCount(count); awarded++; }
        }
        require(awarded == 10 && count == 10, "only the first ten finalizations grant NEX");
        require(AfogadoNexBudget.canAward(0), "each new player has a separate budget");
        require(AfogadoNexBudget.nextCount(Integer.MAX_VALUE) == 10, "overflow safety");
        new DeadAfogadoModel(AfogadoModel.createBodyLayer(true).bakeRoot());
        System.out.println("PASS: both 16-cube models, ten animations sampled, health/armor/speed, remains model and ten-kill NEX limit");
    }
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
