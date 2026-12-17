package dev.strikefx;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/** Tank shell: fast, flies in a slight arc (gravity), explodes on blocks / entities. */
public final class CannonShell extends Shot {
    private final Entity owner;
    private final double gravity;
    private final double radius;
    private final float power;
    private int lifetime = 130;

    public CannonShell(ServerWorld w, Vec3d start, Vec3d dir, double speed, double gravity, Entity owner,
                       double radius, float power) {
        super(w);
        this.pos = start;
        this.dir = dir.normalize();
        this.vel = this.dir.multiply(speed);
        this.gravity = gravity;
        this.owner = owner;
        this.radius = radius;
        this.power = power;
        this.hostile = false;
    }

    @Override
    public void tick() {
        if (dead) return;
        age++;
        vel = vel.subtract(0, gravity, 0);
        double sp = vel.length();
        Vec3d d = sp > 1e-6 ? vel.multiply(1.0 / sp) : dir;
        dir = d;
        int steps = (int) Math.ceil(sp);
        for (int i = 1; i <= steps; i++) {
            Vec3d p = pos.add(d.multiply(sp * i / steps));
            if (solid(p) || entityAt(p)) {
                pos = p;
                Vec3d at = pos;
                kill();
                Destruction.strike(world, at, radius, power);
                return;
            }
        }
        pos = pos.add(vel);
        show(Models.INTERCEPTOR, dir);
        Fx.trail(world, pos, dir, Fx.Trail.SHELL);
        if (--lifetime <= 0) kill();
    }

    private boolean solid(Vec3d p) {
        BlockPos bp = BlockPos.ofFloored(p);
        if (!world.isChunkLoaded(bp)) return false;
        return !world.getBlockState(bp).getCollisionShape(world, bp).isEmpty();
    }

    private boolean entityAt(Vec3d p) {
        Box b = new Box(p.x - 0.9, p.y - 0.9, p.z - 0.9, p.x + 0.9, p.y + 0.9, p.z + 0.9);
        List<Entity> list = world.getOtherEntities(owner, b,
                e -> e instanceof LivingEntity && !(e instanceof ArmorStandEntity) && e.isAlive() && e.getVehicle() != owner);
        return !list.isEmpty();
    }
}
