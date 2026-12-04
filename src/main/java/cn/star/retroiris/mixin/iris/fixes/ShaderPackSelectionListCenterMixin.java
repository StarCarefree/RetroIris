package cn.star.retroiris.mixin.iris.fixes;

import net.irisshaders.iris.gui.element.ShaderPackSelectionList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShaderPackSelectionList.class)
public abstract class ShaderPackSelectionListCenterMixin extends AbstractSelectionList<ShaderPackSelectionList.BaseEntry> {
    protected ShaderPackSelectionListCenterMixin(Minecraft minecraft, int width, int height, int y0, int y1, int itemHeight) {
        super(minecraft, width, height, y0, y1, itemHeight);
    }

    @Inject(method = "refresh", at = @At("TAIL"), remap = false)
    private void retroiris$centerSelectedPackOnRefresh(CallbackInfo ci) {
        ShaderPackSelectionList.BaseEntry selected = this.getSelected();
        if (selected != null && this.children().contains(selected)) {
            this.centerScrollOn(selected);
        }
    }
}
