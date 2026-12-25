package com.openclient.gl;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.fabricmc.fabric.api.client.rendering.v1.FeatureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.SubmitRenderPhases;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRenderer;
import net.minecraft.client.renderer.feature.FeatureRendererType;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import net.minecraft.client.renderer.oit.OitStage;

import java.util.ArrayList;
import java.util.List;

/**
 * Our 3D things as a part of Minecraft's own drawing. Minecraft first collects everything, then gets it ready, then draws
 * it all in one go. Ours is noted down in the middle step (Gl.note) and played back in the last one: solid parts together
 * with the bodies, glowing see-through parts after water and glass.
 */
public final class GlFeature implements FeatureRenderer<GlFeature.Job> {
    public static final FeatureRendererType<Job> TYPE = FeatureRendererType.create("OpenClient 3D");

    /** What to draw, shared by its solid and its glowing half. */
    static final class Work { Runnable run; Gl.Rec rec; }

    public record Job(Work work, int part) implements SubmitNode {
        @Override public FeatureRendererType<Job> featureType() { return TYPE; }
    }

    public static void register() { FeatureRendererRegistry.register(TYPE, GlFeature::new); }

    /** Draws 3D code at this place, at the right moment. The code runs between Gl.begin and Gl.end. */
    public static void submit(PoseStack ps, SubmitNodeCollector c, int light, Runnable r) {
        final PoseStack.Pose pose = ps.last().copy();
        raw(c, () -> { Gl.begin(pose, light); try { r.run(); } finally { Gl.end(); } });
    }

    /** The same, but the code calls Gl.begin and Gl.end by itself. */
    public static void raw(SubmitNodeCollector c, Runnable r) {
        Work w = new Work();
        w.run = r;
        c.submitCustom(SubmitRenderPhases.SOLID, new Job(w, 1));
        c.submitCustom(SubmitRenderPhases.AFTER_TERRAIN, new Job(w, 2));
    }

    /** Finished notes, drawn in one go in the order they were made (pictures inside menus). */
    public static void whole(SubmitNodeCollector c, Gl.Rec rec) {
        Work w = new Work();
        w.rec = rec;
        c.submitCustom(SubmitRenderPhases.SOLID, new Job(w, 0));
    }

    @Override
    public void prepareGroup(FeatureFrameContext context, List<Job> jobs, boolean ordered) {
        for (Job j : jobs) if (j.work.rec == null) j.work.rec = Gl.note(j.work.run);
    }

    @Override
    public void executeGroup(FeatureFrameContext context, OitStage stage, RenderPass pass, int index, List<Job> jobs, boolean ordered) {
        for (Job j : jobs) {
            if (j.work.rec == null || j.work.rec.isEmpty()) continue;
            if (stage != null) { if (!late.contains(j.work.rec)) late.add(j.work.rec); continue; }      // Improved Transparency mixes its own way: ours come right after it
            j.work.rec.play(pass, j.part);
        }
    }

    private static final List<Gl.Rec> late = new ArrayList<Gl.Rec>();

    /** After Minecraft's Improved Transparency is done (called by LevelRendererMixin). */
    public static void afterOit() {
        if (late.isEmpty()) return;
        com.mojang.blaze3d.pipeline.RenderTarget to = net.minecraft.client.Minecraft.getInstance().gameRenderer.mainRenderTarget();
        try (RenderPass pass = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "openclient glows",
                net.minecraft.client.renderer.RenderPassLayouts.COLOR_DEPTH, to.getColorTextureView(), java.util.Optional.empty(), to.getDepthTextureView(), java.util.OptionalDouble.empty())) {
            for (Gl.Rec r : late) r.play(pass, 2);
        } finally { late.clear(); }
    }
}
