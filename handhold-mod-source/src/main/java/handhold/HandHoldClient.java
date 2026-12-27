package handhold;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;

public class HandHoldClient implements ClientModInitializer {
    /** One hand: where the partner is, and whether we are the one being led. */
    public record Grip(float relativeYaw, float distance, float height, boolean led) {}

    public static final RenderStateDataKey<List<Grip>> GRIPS = RenderStateDataKey.create(() -> "handhold:grips");
    public static List<Integer> pairs = new ArrayList<>();

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(SyncPayload.TYPE,
                (payload, context) -> pairs = payload.pairs());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> pairs = new ArrayList<>());
    }
}
