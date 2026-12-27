package handhold.mixin;

import handhold.HandHoldClient;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void handhold$extract(Avatar avatar, AvatarRenderState state, float partial, CallbackInfo ci) {
        List<HandHoldClient.Grip> grips = new ArrayList<>();
        List<Integer> pairs = HandHoldClient.pairs;
        var level = Minecraft.getInstance().level;
        for (int i = 0; level != null && i + 1 < pairs.size(); i += 2) {
            boolean led = pairs.get(i + 1) == avatar.getId();
            if (!led && pairs.get(i) != avatar.getId()) continue;
            Entity other = level.getEntity(pairs.get(led ? i : i + 1));
            if (other == null) continue;
            Vec3 gap = other.getPosition(partial).subtract(avatar.getPosition(partial));
            float yaw = (float) Math.toDegrees(Math.atan2(-gap.x, gap.z));
            grips.add(new HandHoldClient.Grip(Mth.wrapDegrees(yaw - state.bodyRot),
                    (float) gap.horizontalDistance(), (float) gap.y, led));
        }
        ((FabricRenderState) state).setData(HandHoldClient.GRIPS, grips);
    }
}
