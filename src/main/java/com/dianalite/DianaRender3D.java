package com.dianalite;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class DianaRender3D {
    private static final RenderPipeline LINES_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("dianalite", "pipeline/lines_through_walls"))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false, 0.0f, 0.0f))
            .build()
    );

    private static final RenderPipeline QUADS_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("dianalite", "pipeline/quads_through_walls"))
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false, 0.0f, 0.0f))
            .withCull(false)
            .build()
    );

    private static final RenderPipeline LINES_DEPTH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("dianalite", "pipeline/lines_depth_tested"))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false, 0.0f, 0.0f))
            .build()
    );
    private static final RenderType LINES_DEPTH_LAYER = RenderType.create("dianalite/lines_depth_tested", RenderSetup.builder(LINES_DEPTH_PIPELINE).createRenderSetup());

    private static final RenderPipeline XRAY_LINES_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("dianalite", "pipeline/xray_lines"))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false, 0.0f, 0.0f))
            .build()
    );
    private static final RenderType XRAY_LINES_LAYER = RenderType.create("dianalite/xray_lines", RenderSetup.builder(XRAY_LINES_PIPELINE).createRenderSetup());

    public static void drawLineFromCrosshair(LevelRenderContext context, Vec3 target, int rgb, float lineWidth) {
        var camObj = Minecraft.getInstance().gameRenderer.mainCamera();
        Vec3 camPos = camObj.position();
        Vec3 forward = Vec3.directionFromRotation(camObj.xRot(), camObj.yRot());
        Vec3 from = camPos.add(forward.scale(2.5));
        PoseStack pose = context.poseStack();
        pose.pushPose();
        int col = ARGB.opaque(rgb);
        Vec3 d = target.subtract(from);
        double len = d.length();
        float nx = len == 0.0 ? 0f : (float) (d.x / len), ny = len == 0.0 ? 1f : (float) (d.y / len), nz = len == 0.0 ? 0f : (float) (d.z / len);
        context.submitNodeCollector().submitCustomGeometry(pose, XRAY_LINES_LAYER, (p, c) -> line(p, c, (float) (from.x - camPos.x), (float) (from.y - camPos.y), (float) (from.z - camPos.z), (float) (target.x - camPos.x), (float) (target.y - camPos.y), (float) (target.z - camPos.z), nx, ny, nz, col, lineWidth));
        pose.popPose();
    }

    public static void drawHitbox(LevelRenderContext context, AABB box, int rgb, float lineWidth) {
        Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
        float w = (float) box.getXsize(), h = (float) box.getYsize(), d = (float) box.getZsize();
        PoseStack pose = context.poseStack();
        pose.pushPose();
        pose.translate(box.minX - cam.x, box.minY - cam.y, box.minZ - cam.z);
        int col = ARGB.opaque(rgb);
        context.submitNodeCollector().submitCustomGeometry(pose, XRAY_LINES_LAYER, (p, c) -> outlineBox(p, c, w, h, d, col, lineWidth));
        pose.popPose();
    }

    private static final RenderType LINES_LAYER = RenderType.create("dianalite/lines_through_walls", RenderSetup.builder(LINES_PIPELINE).createRenderSetup());
    private static final RenderType QUADS_LAYER = RenderType.create("dianalite/quads_through_walls", RenderSetup.builder(QUADS_PIPELINE).sortOnUpload().createRenderSetup());

    public static void drawBox(LevelRenderContext context, AABB box, int rgb, float fillAlpha, float lineWidth) {
        Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
        float w = (float) box.getXsize(), h = (float) box.getYsize(), d = (float) box.getZsize();
        PoseStack pose = context.poseStack();
        pose.pushPose();
        pose.translate(box.minX - cam.x, box.minY - cam.y, box.minZ - cam.z);
        if (fillAlpha != 0.0f) {
            int col = ARGB.color(fillAlpha, rgb);
            context.submitNodeCollector().submitCustomGeometry(pose, QUADS_LAYER, (p, c) -> fillBox(p, c, w, h, d, col));
        }
        if (lineWidth != 0.0f) {
            int col = ARGB.opaque(rgb);
            context.submitNodeCollector().submitCustomGeometry(pose, LINES_LAYER, (p, c) -> outlineBox(p, c, w, h, d, col, lineWidth));
        }
        pose.popPose();
    }

    public static void drawLine(LevelRenderContext context, Vec3 from, Vec3 to, int rgb, float lineWidth) {
        Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
        PoseStack pose = context.poseStack();
        pose.pushPose();
        int col = ARGB.opaque(rgb);
        Vec3 d = to.subtract(from);
        double len = d.length();
        float nx = len == 0.0 ? 0f : (float) (d.x / len), ny = len == 0.0 ? 1f : (float) (d.y / len), nz = len == 0.0 ? 0f : (float) (d.z / len);
        context.submitNodeCollector().submitCustomGeometry(pose, LINES_LAYER, (p, c) -> line(p, c, (float) (from.x - cam.x), (float) (from.y - cam.y), (float) (from.z - cam.z), (float) (to.x - cam.x), (float) (to.y - cam.y), (float) (to.z - cam.z), nx, ny, nz, col, lineWidth));
        pose.popPose();
    }

    public static void drawLineFromCrosshair(LevelRenderContext context, Vec3 target, int rgb, float lineWidth) {
        var camObj = Minecraft.getInstance().gameRenderer.mainCamera();
        drawLine(context, camObj.position().add(Vec3.directionFromRotation(camObj.xRot(), camObj.yRot()).scale(2.5)), target, rgb, lineWidth);
    }

    private static void fillBox(PoseStack.Pose p, VertexConsumer c, float w, float h, float d, int col) {
        for (int s = 0; s != 2; s++) {
            float x = s * w, y = s * h, z = s * d;
            c.addVertex(p, x, 0f, 0f).setColor(col); c.addVertex(p, x, h, 0f).setColor(col); c.addVertex(p, x, h, d).setColor(col); c.addVertex(p, x, 0f, d).setColor(col);
            c.addVertex(p, 0f, y, 0f).setColor(col); c.addVertex(p, 0f, y, d).setColor(col); c.addVertex(p, w, y, d).setColor(col); c.addVertex(p, w, y, 0f).setColor(col);
            c.addVertex(p, 0f, 0f, z).setColor(col); c.addVertex(p, w, 0f, z).setColor(col); c.addVertex(p, w, h, z).setColor(col); c.addVertex(p, 0f, h, z).setColor(col);
        }
    }

    private static void outlineBox(PoseStack.Pose p, VertexConsumer c, float w, float h, float d, int col, float lw) {
        for (int a = 0; a != 2; a++) for (int b = 0; b != 2; b++) {
            line(p, c, 0f, a * h, b * d, w, a * h, b * d, 1f, 0f, 0f, col, lw);
            line(p, c, a * w, 0f, b * d, a * w, h, b * d, 0f, 1f, 0f, col, lw);
            line(p, c, a * w, b * h, 0f, a * w, b * h, d, 0f, 0f, 1f, col, lw);
        }
    }

    private static void line(PoseStack.Pose p, VertexConsumer c, float x1, float y1, float z1, float x2, float y2, float z2, float nx, float ny, float nz, int col, float lw) {
        c.addVertex(p, x1, y1, z1).setNormal(p, nx, ny, nz).setColor(col).setLineWidth(lw);
        c.addVertex(p, x2, y2, z2).setNormal(p, nx, ny, nz).setColor(col).setLineWidth(lw);
    }
}
