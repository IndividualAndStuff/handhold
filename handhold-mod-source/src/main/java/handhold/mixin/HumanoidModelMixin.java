package handhold.mixin;

import handhold.HandHoldClient;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public class HumanoidModelMixin {
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void handhold$pose(HumanoidRenderState state, CallbackInfo ci) {
        List<HandHoldClient.Grip> grips = ((FabricRenderState) state).getData(HandHoldClient.GRIPS);
        if (grips == null || grips.isEmpty()) return;
        boolean rightUsed = false;
        boolean leftUsed = false;
        for (HandHoldClient.Grip grip : grips) {
            boolean right = !rightUsed && (grip.relativeYaw() >= 0 || leftUsed);
            ModelPart arm = right ? rightArm : leftArm;
            if (right) rightUsed = true; else leftUsed = true;

            float yaw = grip.relativeYaw() * Mth.DEG_TO_RAD;
            float raise = Math.clamp(0.5F + (grip.distance() - 0.8F) * 0.8F, 0.5F, 1.5F);
            boolean behind = Math.abs(yaw) > Mth.HALF_PI + 0.3F;
            arm.xRot = behind ? raise : -raise;
            arm.yRot = behind ? yaw - Math.signum(yaw) * Mth.PI : yaw;
            arm.zRot = 0;

            // struggling to keep up: the free arm flails
            if (grip.led() && grip.distance() > 2.2F) {
                ModelPart free = right ? leftArm : rightArm;
                free.xRot = -0.5F + Mth.sin(state.ageInTicks * 0.9F) * 1.1F;
                free.zRot = (right ? -1 : 1) * (0.5F + Mth.cos(state.ageInTicks * 0.7F) * 0.3F);
            }
        }
    }
}
