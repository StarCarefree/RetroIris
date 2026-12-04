package cn.star.retroiris.mixin.iris.fixes;

import net.irisshaders.iris.api.v0.item.IrisItemLightProvider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockItem.class)
public class BlockItemHeldLightMixin implements IrisItemLightProvider {
    @Override
    public int getLightEmission(Player player, ItemStack stack) {
        BlockItem self = (BlockItem) (Object) this;
        BlockState state = self.getBlock().defaultBlockState();
        CompoundTag blockStateTag = stack.getTagElement("BlockStateTag");
        if (blockStateTag != null) {
            StateDefinition<Block, BlockState> stateDefinition = self.getBlock().getStateDefinition();
            for (String key : blockStateTag.getAllKeys()) {
                Property<?> property = stateDefinition.getProperty(key);
                if (property != null) {
                    Tag tagValue = blockStateTag.get(key);
                    if (tagValue != null) {
                        state = retroiris$applyProperty(state, property, tagValue.getAsString());
                    }
                }
            }
        }
        return state.getLightEmission();
    }

    @Unique
    private static <T extends Comparable<T>> BlockState retroiris$applyProperty(BlockState state, Property<T> property, String valueStr) {
        return property.getValue(valueStr).map(val -> state.setValue(property, val)).orElse(state);
    }
}
