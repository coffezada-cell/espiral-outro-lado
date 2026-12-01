package dev.espiral.arsenal.item;

import dev.espiral.arsenal.system.SkillDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class SkillPaperItem extends Item {
    private final SkillDefinition skill;
    public SkillPaperItem(SkillDefinition skill, Properties properties) { super(properties); this.skill = skill; }
    public SkillDefinition skill() { return skill; }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(skill.translationKey());
    }

}
