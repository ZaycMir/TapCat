package dev.strikefx;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/** Missile fired from a vehicle: accelerates along the aim direction, explodes on blocks or entities. */
public final class AirMissile extends Shot {
    private final Entity owner;
    private final double speed0;
    private int lifetime = 95;

    public AirMissile(ServerWorld w, Vec3d start, Vec3d dir, double speed0, Entity owner) {
        super(w);
        this.pos = start;
        this.dir = dir.normalize();
        this.speed0 = speed0;
        this.owner = owner;
        this.hostile = true;
        this.interceptChance = 0.45;
        Fx.sound(w, "entity.firework_rocket.launch", start, 6f, 0.7f);
        Fx.sound(w, "entity.generic.explode", start, 3f, 1.5f);
    }

    @Override
    public void tick() {
        if (dead) return;
        age++;
        double sp = Math.min(4.6, speed0 + age * 0.3);
        vel = dir.multiply(sp);
        int steps = (int) Math.ceil(sp);
        for (int i = 1; i <= steps; i++) {
            Vec3d p = pos.add(dir.multiply(sp * i / steps));
            if (age > 1 && (solid(p) || entityAt(p))) {
                pos = p;
                boom();
                return;
            }
        }
        pos = pos.add(vel);
        show(Models.INTERCEPTOR, dir);
        Fx.trail(world, pos, dir, Fx.Trail.ROCKET);
        if (age % 8 == 0) Fx.sound(world, "entity.firework_rocket.launch", pos, 3f, 0.8f);
        if (--lifetime <= 0) {
            Vec3d at = pos;
            kill();
            Interceptor.airBurst(world, at, false);
        }
    }

    private boolean solid(Vec3d p) {
        BlockPos bp = BlockPos.ofFloored(p);
        if (!world.isChunkLoaded(bp)) return false;
        return !world.getBlockState(bp).getCollisionShape(world, bp).isEmpty();
    }

    private boolean entityAt(Vec3d p) {
        Box b = new Box(p.x - 1.2, p.y - 1.2, p.z - 1.2, p.x + 1.2, p.y + 1.2, p.z + 1.2);
        List<Entity> list = world.getOtherEntities(owner, b,
                e -> e instanceof LivingEntity && !(e instanceof ArmorStandEntity) && e.isAlive() && !(e.getVehicle() == owner));
        return !list.isEmpty();
    }

    private void boom() {
        Vec3d at = pos;
        kill();
        Destruction.strike(world, at, 5.0, 4.0f);
    }
}
