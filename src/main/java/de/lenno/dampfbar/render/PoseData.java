package de.lenno.dampfbar.render;

import de.lenno.dampfbar.SmokeState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;

/** Carries a player's smoking pose from the entity to the model and layer for one frame. */
public final class PoseData {
    public static final RenderStateDataKey<SmokeState.Pose> KEY = RenderStateDataKey.create(() -> "dampfbar:pose");

    private PoseData() {
    }
}
