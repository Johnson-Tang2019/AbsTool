// Adapted from Ominous Vault Track, Copyright (c) 2026 Damomo1 (MIT).
package com.abyssredemption.abstool.client.vault.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

public class VaultRenderer {
    private static final float LINE_VIEW_SHRINK = 255.0F / 256.0F;
    private static CameraRenderState renderedCamera;
    private static Matrix4fc worldProjection;

    public static void captureWorldProjection(CameraRenderState camera, Matrix4fc projection) {
        renderedCamera = camera;
        worldProjection = projection;
    }

    public static void submit(VaultFrame frame, CameraRenderState cameraState, SubmitNodeCollector collector) {
        if (frame == null || frame.targets().isEmpty()) return;
        Vec3 camera = cameraState.pos;
        collector.order(100).submitCustomGeometry(new PoseStack(), VaultRenderTypes.SEE_THROUGH_LINES, (pose, buffer) -> {
            for (VaultFrame.Target target : frame.targets()) {
                drawBox(buffer, pose, target.x() - camera.x,
                        target.y() - camera.y, target.z() - camera.z, target.color());
            }
        });
        Vector3f origin = frame.tracers() ? getCrosshairOrigin(cameraState) : null;
        if (origin != null) {
            collector.order(101).submitCustomGeometry(new PoseStack(), RenderTypes.lines(), (pose, buffer) -> {
                for (VaultFrame.Target target : frame.targets()) {
                    drawLine(buffer, pose, origin.x, origin.y, origin.z,
                            target.x() + 0.5 - camera.x, target.y() + 0.5 - camera.y,
                            target.z() + 0.5 - camera.z, frame.tracerColor());
                }
            });
        }
    }

    private static void drawBox(VertexConsumer buffer, PoseStack.Pose pose, double x, double y, double z, int color) {
        for (int a = 0; a <= 1; a++) {
            for (int b = 0; b <= 1; b++) {
                drawLine(buffer, pose, x, y + a, z + b, x + 1, y + a, z + b, color);
                drawLine(buffer, pose, x + a, y, z + b, x + a, y + 1, z + b, color);
                drawLine(buffer, pose, x + a, y + b, z, x + a, y + b, z + 1, color);
            }
        }
    }

    /** Return a camera-relative point on the crosshair ray, in front of the near plane. */
    public static Vector3f getCrosshairOrigin(CameraRenderState cameraState) {
        if (cameraState == null || cameraState != renderedCamera) return null;
        // Match the line shader's view-space scale and the projection uploaded this frame.
        // Mid-depth stays near the camera with reverse-Z and avoids near-plane clipping.
        Matrix4f clipToWorld = new Matrix4f(worldProjection).scale(LINE_VIEW_SHRINK)
                .mul(cameraState.viewRotationMatrix).invert();
        Vector3f origin = new Vector3f(0.0F, 0.0F, 0.5F).mulProject(clipToWorld);
        return origin.isFinite() ? origin : null;
    }

    private static void drawLine(VertexConsumer consumer, PoseStack.Pose pose, double x1, double y1, double z1, double x2, double y2, double z2, int argb) {
        float nx = (float) (x2 - x1);
        float ny = (float) (y2 - y1);
        float nz = (float) (z2 - z1);
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length > 0.0F) {
            nx /= length;
            ny /= length;
            nz /= length;
        }
        Vector3f normal = new Vector3f(nx, ny, nz);
        consumer.addVertex(pose, (float) x1, (float) y1, (float) z1).setColor(argb).setLineWidth(2.0F).setNormal(pose, normal);
        consumer.addVertex(pose, (float) x2, (float) y2, (float) z2).setColor(argb).setLineWidth(2.0F).setNormal(pose, normal);
    }

}
