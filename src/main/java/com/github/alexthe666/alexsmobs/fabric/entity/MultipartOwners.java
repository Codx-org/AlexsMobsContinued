package com.github.alexthe666.alexsmobs.fabric.entity;

import com.github.alexthe666.alexsmobs.entity.IMultipartOwner;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.phys.AABB;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Finds the {@link IMultipartOwner}s near a box for {@code FabricLevelMultipartMixin}.
 *
 * <p>The mixin runs after every {@code Level#getEntities}, so searching the level there makes each
 * of those queries read every entity within 16 more blocks. Projectiles query on every tick, so
 * with thousands of them in one place the cost grows with the square of their number. On the
 * server the owners are collected once per tick instead, and each query filters that short list.
 *
 * <p>An owner added part-way through a tick is therefore first seen on the next tick.
 */
public final class MultipartOwners {

    private record Owners(ServerLevel level, int tick, List<Entity> entities) {
    }

    /** Weak so that this field never keeps a closed level in memory. Server thread only. */
    private static WeakReference<Owners> last = new WeakReference<>(null);

    private MultipartOwners() {
    }

    /** Passes every owner touching {@code box} to {@code action}. May also pass entities that are not owners. */
    public static void forEachNear(Level level, LevelEntityGetter<Entity> all, AABB box, Consumer<Entity> action) {
        if (!(level instanceof ServerLevel serverLevel) || !serverLevel.getServer().isSameThread()) {
            all.get(box, action);
            return;
        }
        int tick = serverLevel.getServer().getTickCount();
        Owners owners = last.get();
        if (owners == null || owners.level != serverLevel || owners.tick != tick) {
            List<Entity> found = new ArrayList<>();
            for (Entity entity : serverLevel.getAllEntities()) {
                if (entity instanceof IMultipartOwner) {
                    found.add(entity);
                }
            }
            owners = new Owners(serverLevel, tick, found);
            last = new WeakReference<>(owners);
        }
        for (Entity entity : owners.entities) {
            if (!entity.isRemoved() && entity.getBoundingBox().intersects(box)) {
                action.accept(entity);
            }
        }
    }
}
