package dev.strikefx;

import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Air-defence missile: homes onto its target. */
public final class Interceptor extends Shot {
    private static final double SPEED = 3.2;
    private final Shot target;
    private final double chance;
    private boolean hitRolled;

    public Interceptor(ServerWorld w, Vec3d from, Shot target, double chance) {
        super(w);
        this.target = target;
        this.chance = chance;
        this.pos = from;
        this.hostile = false;
        this.dir = new Vec3d(0, 1, 0);
        this.vel = dir.multiply(SPEED);
        target.targetedBy++;
        Fx.sound(w, "entity.firework_rocket.launch", from, 5f, 0.8f);
        Fx.particles(w, ParticleTypes.CLOUD, from.x, from.y, from.z, 20, .4, .2, .4, .05);
    }

    @Override
    public void tick() {
        if (dead) return;
        age++;
        if (target.dead) {
            blow(false);
            return;
        }
        // lead the target a little and steer smoothly
        double dist = pos.distanceTo(target.pos);
        Vec3d aim = target.pos.add(target.vel.multiply(Math.min(8.0, dist / SPEED)));
        Vec3d want = aim.subtract(pos).normalize();
        Vec3d steer = dir.multiply(0.72).add(want.multiply(0.28)).normalize();
        dir = steer;
        vel = dir.multiply(SPEED);
        pos = pos.add(vel);

        show(Models.INTERCEPTOR, dir);
        Fx.trail(world, pos, dir, Fx.Trail.INTERCEPTOR);

        if (pos.distanceTo(target.pos) < 4.0 && !hitRolled) {
            hitRolled = true;
            if (Math.random() < chance) {
                target.targetedBy--;
                Vec3d at = target.pos;
                target.shotDown();
                kill();
                airBurst(world, at, true);
                Fx.notify(world, at, "ПВО сбила цель");
                return;
            }
        }
        if (age > 110) blow(false);
    }

    private void blow(boolean hit) {
        target.targetedBy = Math.max(0, target.targetedBy - 1);
        Vec3d at = pos;
        kill();
        airBurst(world, at, hit);
    }

    /** harmless looking blast in the air (vanilla explosion without block damage) */
    static void airBurst(ServerWorld w, Vec3d p, boolean big) {
        w.createExplosion(null, p.x, p.y, p.z, big ? 3.0f : 1.5f, World.ExplosionSourceType.NONE);
        Fx.particles(w, ParticleTypes.FLASH, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        Fx.particles(w, ParticleTypes.FIREWORK, p.x, p.y, p.z, big ? 60 : 25, 1.5, 1.5, 1.5, 0.25);
        Fx.particles(w, ParticleTypes.CLOUD, p.x, p.y, p.z, big ? 40 : 15, 1.2, 1.2, 1.2, 0.08);
        Fx.particles(w, ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, big ? 25 : 8, 1.0, 1.0, 1.0, 0.02);
    }
}
