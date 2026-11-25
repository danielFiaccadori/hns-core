package net.dndats.hackersandslashers.assets.particles.effects.trails;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.assets.particles.EntityAttachedSheetParticle;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@OnlyIn(Dist.CLIENT)
public class SlashTrailParticle extends EntityAttachedSheetParticle {

    private final SpriteSet sprites;
    private final float orientationType;

    public SlashTrailParticle(ClientLevel level, double x, double y, double z,
                              double vx, double vy, double vz,
                              SpriteSet sprites, Entity attachedEntity) {

        super(level, attachedEntity, 0, 0, 0, true);

        double globalDifX = x - attachedEntity.getX();
        double globalDifY = y - attachedEntity.getY();
        double globalDifZ = z - attachedEntity.getZ();

        Vec3 globalOffset = new Vec3(globalDifX, globalDifY, globalDifZ);

        Vec3 localOffset = globalOffset.yRot((float) Math.toRadians(attachedEntity.getYRot()));

        this.relativeX = localOffset.x;
        this.relativeY = localOffset.y;
        this.relativeZ = localOffset.z;

        this.sprites = sprites;
        this.lifetime = 4;
        this.quadSize = (float) vx;

        if (vy == 1.0) {
            this.roll = (float) Math.toRadians(90);
            this.oRoll = this.roll;
        } else {
            this.roll = 0;
        }

        this.orientationType = (float) vy;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.setSpriteFromAge(this.sprites);
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        Vec3 camPos = camera.getPosition();
        float x = (float) (Mth.lerp(partialTicks, this.xo, this.x) - camPos.x());
        float y = (float) (Mth.lerp(partialTicks, this.yo, this.y) - camPos.y());
        float z = (float) (Mth.lerp(partialTicks, this.zo, this.z) - camPos.z());

        Quaternionf rotation = new Quaternionf();

        float playerYaw = 0;
        if (this.entity != null) {
            playerYaw = Mth.lerp(partialTicks, entity.yRotO, entity.getYRot());
        }

        rotation.rotateY((float) Math.toRadians(-playerYaw));

        if (this.orientationType == 0.0f) {
            rotation.rotateX((float) Math.toRadians(90));
        } else {
            rotation.rotateZ((float) Math.toRadians(45));
        }

        Vector3f[] corners = new Vector3f[]{
                new Vector3f(-1.0F, -1.0F, 0.0F),
                new Vector3f(-1.0F, 1.0F, 0.0F),
                new Vector3f(1.0F, 1.0F, 0.0F),
                new Vector3f(1.0F, -1.0F, 0.0F)
        };

        float size = this.getQuadSize(partialTicks);

        for (int i = 0; i < 4; ++i) {
            Vector3f vector3f = corners[i];
            vector3f.rotate(rotation);
            vector3f.mul(size);
            vector3f.add(x, y, z);
        }

        float u0 = this.getU0();
        float u1 = this.getU1();
        float v0 = this.getV0();
        float v1 = this.getV1();
        int light = this.getLightColor(partialTicks);

        buffer.addVertex(corners[0].x(), corners[0].y(), corners[0].z()).setColor(this.rCol, this.gCol, this.bCol, this.alpha).setUv(u1, v1).setOverlay(0).setLight(light).setNormal(0, 1, 0);
        buffer.addVertex(corners[1].x(), corners[1].y(), corners[1].z()).setColor(this.rCol, this.gCol, this.bCol, this.alpha).setUv(u1, v0).setOverlay(0).setLight(light).setNormal(0, 1, 0);
        buffer.addVertex(corners[2].x(), corners[2].y(), corners[2].z()).setColor(this.rCol, this.gCol, this.bCol, this.alpha).setUv(u0, v0).setOverlay(0).setLight(light).setNormal(0, 1, 0);
        buffer.addVertex(corners[3].x(), corners[3].y(), corners[3].z()).setColor(this.rCol, this.gCol, this.bCol, this.alpha).setUv(u0, v1).setOverlay(0).setLight(light).setNormal(0, 1, 0);
    }
}