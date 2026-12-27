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
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart body;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void handhold$pose(HumanoidRenderState state, CallbackInfo ci) {
        float maxStretch = 1.7F;     // arm cap
        float leanStart = 1.45F;     // distance where leaning begins
        float stumbleStart = 1.9F;   // distance where stumbling begins
        List<HandHoldClient.Grip> grips = ((FabricRenderState) state).getData(HandHoldClient.GRIPS);
        if (grips == null || grips.isEmpty()) return;

        boolean stumbling = false;
        // lean the upper body toward whoever is pulling
        for (HandHoldClient.Grip grip : grips) {
            if (!grip.led() || grip.distance() <= leanStart) continue;
            float yaw = grip.relativeYaw() * Mth.DEG_TO_RAD;
            float lean = Math.clamp((grip.distance() - leanStart) * 0.6F, 0F, 0.5F);
            stumbling = grip.distance() > stumbleStart;
            float pitch = lean * (float) Math.cos(yaw);
            float roll = -lean * (float) Math.sin(yaw);
            if (stumbling) pitch += (float) Math.sin(state.ageInTicks * 0.6F) * 0.15F;

            body.xRot += pitch;
            body.zRot += roll;
            head.zRot += roll * 0.5F;
            shift(head, 12, pitch, roll);
            shift(body, 12, pitch, roll);
            shift(rightArm, 10, pitch, roll);
            shift(leftArm, 10, pitch, roll);
        }

        boolean rightUsed = false;
        boolean leftUsed = false;
        for (HandHoldClient.Grip grip : grips) {
            float rel = grip.relativeYaw();
            boolean wantsRight = rel > -30 || rel < -150;
            boolean right = !rightUsed && (wantsRight || leftUsed);
            ModelPart arm = right ? rightArm : leftArm;
            if (right) rightUsed = true; else leftUsed = true;

            // from this shoulder to the point halfway between the players
            float yaw = rel * Mth.DEG_TO_RAD;
            float side = (float) Math.sin(yaw) * grip.distance() / 2
                    - (-arm.x * 0.0586F + (right ? 0.05F : -0.05F));
            float up = grip.height() / 2 + 0.85F - (24 - arm.y) * 0.0586F;
            float forward = (float) Math.cos(yaw) * grip.distance() / 2 + arm.z * 0.0586F;
            float length = Math.max(0.1F, (float) Math.sqrt(side * side + up * up + forward * forward));

            arm.xRot = (float) -Math.asin(forward / length);
            arm.yRot = 0;
            arm.zRot = (float) Math.atan2(side, -up);
            arm.yScale = Math.clamp(length / 0.59F, 0.8F, maxStretch);

            if (stumbling && grip.led()) {
                ModelPart free = right ? leftArm : rightArm;
                free.xRot = -0.5F + (float) Math.sin(state.ageInTicks * 0.9F) * 1.1F;
                free.zRot = (right ? -1 : 1) * (0.5F + (float) Math.cos(state.ageInTicks * 0.7F) * 0.3F);
                rightLeg.xRot += (float) Math.sin(state.ageInTicks * 0.9F) * 0.4F;
                leftLeg.xRot += (float) Math.sin(state.ageInTicks * 0.55F) * 0.3F;
            }
        }
    }

    // keeps the hips in place while the upper body tilts
    private static void shift(ModelPart part, float aboveHips, float pitch, float roll) {
        part.z -= aboveHips * (float) Math.sin(pitch);
        part.x += aboveHips * (float) Math.sin(roll);
        part.y += aboveHips * (1 - (float) Math.cos(Math.max(Math.abs(pitch), Math.abs(roll))));
    }
}
