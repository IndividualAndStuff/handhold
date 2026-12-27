package handhold;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

public class HandHold implements ModInitializer {
    private static final double SLACK = 1.4;   // free walking distance
    private static final double BREAK = 12.0;  // grip breaks past this
    private static final int HANDS = 2;

    // key = player being led, value = player leading them
    private final Map<UUID, UUID> held = new HashMap<>();
    // when each player last hopped
    private static final Map<UUID, Long> HOPS = new HashMap<>();

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(SyncPayload.TYPE, SyncPayload.CODEC);
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!(player instanceof ServerPlayer leader) || !(entity instanceof ServerPlayer target)
                    || hand != InteractionHand.MAIN_HAND || leader.isSpectator()
                    || !leader.getMainHandItem().isEmpty()) {
                return InteractionResult.PASS;
            }
            UUID me = leader.getUUID();
            UUID them = target.getUUID();
            if (me.equals(held.get(them))) {
                held.remove(them);
                tell(leader, target, "let go of");
            } else if (held.containsKey(them) || them.equals(held.get(me))
                    || held.values().stream().filter(me::equals).count() >= HANDS) {
                leader.sendSystemMessage(Component.literal("You can't take their hand right now."));
            } else {
                held.put(them, me);
                tell(leader, target, "took the hand of");
            }
            return InteractionResult.SUCCESS;
        });
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
    }

    private static void tell(ServerPlayer a, ServerPlayer b, String action) {
        Component msg = Component.literal(a.getName().getString() + " " + action + " " + b.getName().getString());
        a.sendSystemMessage(msg);
        b.sendSystemMessage(msg);
    }

    private void tick(MinecraftServer server) {
        held.entrySet().removeIf(entry -> {
            ServerPlayer follower = server.getPlayerList().getPlayer(entry.getKey());
            ServerPlayer leader = server.getPlayerList().getPlayer(entry.getValue());
            if (follower == null || leader == null) return true;
            double distance = follower.distanceTo(leader);
            if (!follower.isAlive() || !leader.isAlive() || follower.isSpectator()
                    || follower.level() != leader.level() || distance > BREAK
                    || follower.isShiftKeyDown()) {
                tell(leader, follower, "is no longer holding");
                return true;
            }
            if (distance > SLACK) {
                pull(follower, leader, distance);
                var keys = follower.getLastClientInput();
                boolean walking = keys.forward() || keys.backward() || keys.left() || keys.right();
                // dragging dead weight slows the leader down
                if (!walking && distance > SLACK + 0.3) {
                    leader.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, 1, false, false, false));
                }
            }
            return false;
        });
        if (server.getTickCount() % 4 == 0) sync(server);
    }

    // tell everyone who is holding whom, so their game can pose the arms
    private void sync(MinecraftServer server) {
        List<Integer> pairs = new ArrayList<>();
        held.forEach((followerId, leaderId) -> {
            ServerPlayer follower = server.getPlayerList().getPlayer(followerId);
            ServerPlayer leader = server.getPlayerList().getPlayer(leaderId);
            if (follower != null && leader != null) {
                pairs.add(leader.getId());
                pairs.add(follower.getId());
            }
        });
        SyncPayload payload = new SyncPayload(pairs);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(p, SyncPayload.TYPE)) ServerPlayNetworking.send(p, payload);
        }
    }

    private static void pull(ServerPlayer follower, ServerPlayer leader, double distance) {
        boolean water = follower.isInWater();
        // never tug someone mid-air, or they get launched
        if (!follower.onGround() && !water) return;
        long now = follower.level().getGameTime();
        if (now - HOPS.getOrDefault(follower.getUUID(), -100L) < 15) return;

        Vec3 gap = leader.position().subtract(follower.position());
        double flat = gap.horizontalDistance();
        if (flat < 0.1) return;
        double speed = Math.min((distance - SLACK) * 0.2 + 0.1, 0.45);
        double y = -0.08;
        if (water) {
            y = gap.y > 0.5 ? 0.2 : -0.02;
        } else if (gap.y > 0.5 || follower.horizontalCollision) {
            y = 0.42;
            speed = Math.max(speed, 0.25);
            HOPS.put(follower.getUUID(), now);
        }
        follower.setDeltaMovement(gap.x / flat * speed, y, gap.z / flat * speed);
        follower.connection.send(new ClientboundSetEntityMotionPacket(follower));
    }
}
