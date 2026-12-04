package cn.star.retroiris.core;

import cn.star.retroiris.config.RetroIrisConfig;
import it.unimi.dsi.fastutil.objects.Object2IntFunction;
import net.irisshaders.iris.shaderpack.materialmap.NamespacedId;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.irisshaders.iris.uniforms.CapturedRenderingState;

public final class EntityIdBackports {
    public static final int NOT_OVERRIDDEN = Integer.MIN_VALUE;

    public static final NamespacedId CURRENT_PLAYER = new NamespacedId("minecraft", "current_player");
    public static final NamespacedId END_CRYSTAL_BEAM = new NamespacedId("minecraft", "end_crystal_beam");
    public static final NamespacedId NAME_TAG = new NamespacedId("minecraft", "name_tag");
    public static final NamespacedId DRAGON_DEATH_RAYS = new NamespacedId("minecraft", "dragon_death_rays");

    private EntityIdBackports() {
    }

    public static int resolveMappedId(NamespacedId id) {
        if (!RetroIrisConfig.Features.ENTITY_ID_BACKPORTS.get()) {
            return NOT_OVERRIDDEN;
        }
        Object2IntFunction<NamespacedId> entityIds = WorldRenderingSettings.INSTANCE.getEntityIds();
        if (entityIds == null || !entityIds.containsKey(id)) {
            return NOT_OVERRIDDEN;
        }
        return entityIds.applyAsInt(id);
    }

    public static int pushEntityId(NamespacedId id) {
        int mapped = resolveMappedId(id);
        if (mapped == NOT_OVERRIDDEN) {
            return NOT_OVERRIDDEN;
        }
        int previous = CapturedRenderingState.INSTANCE.getCurrentRenderedEntity();
        CapturedRenderingState.INSTANCE.setCurrentEntity(mapped);
        return previous;
    }

    public static void popEntityId(int previousId) {
        if (previousId != NOT_OVERRIDDEN) {
            CapturedRenderingState.INSTANCE.setCurrentEntity(previousId);
        }
    }
}
