package dev.aqua.client.cosmetic.model;

import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;

/**
 * A ground blade. The blade runs along t = 0 (guard) to 1 (tip) between a spine curve and a cutting-edge
 * curve; its cross section is a row of facets from spine to edge, each with its own height, colour and
 * material, so bevels, ridges and fullers are real geometry that catches the light.
 */
public final class Blade {
    /** A curve in the blade's plane: writes x, y for t in 0..1. */
    @FunctionalInterface
    public interface Curve {
        void at(float t, float[] xy);
    }

    /** Half thickness of the blade at t. */
    @FunctionalInterface
    public interface Along {
        float at(float t);
    }

    /** One line of the cross section: w across the blade (0 = spine, 1 = edge), h of the half thickness. */
    private record Line(Along w, Along h) {}

    private record Facet(Mesh.Paint paint, Material mat, int steps) {}

    private final Curve spine;
    private final Curve edge;
    private final Along thick;
    private final java.util.List<Line> lines = new java.util.ArrayList<>();
    private final java.util.List<Facet> facets = new java.util.ArrayList<>();
    private int steps = 40;
    private float from;
    private float to = 1f;

    public Blade(Curve spine, Curve edge, Along thick) {
        this.spine = spine;
        this.edge = edge;
        this.thick = thick;
    }

    /** Number of steps along the blade. */
    public Blade steps(int n) {
        this.steps = n;
        return this;
    }

    public Blade range(float a, float b) {
        this.from = a;
        this.to = b;
        return this;
    }

    /** First line of the cross section, at the spine. */
    public Blade start(float w, float h) {
        return start(t -> w, t -> h);
    }

    public Blade start(Along w, Along h) {
        lines.add(new Line(w, h));
        return this;
    }

    /** Next line, and the facet that leads to it. */
    public Blade to(float w, float h, Material mat, int color) {
        return to(t -> w, t -> h, mat, 1, (u, v) -> color);
    }

    public Blade to(float w, float h, Material mat, Mesh.Paint paint) {
        return to(t -> w, t -> h, mat, 1, paint);
    }

    /** Paint: u across this facet, v along the blade. */
    public Blade to(Along w, Along h, Material mat, int acrossSteps, Mesh.Paint paint) {
        lines.add(new Line(w, h));
        facets.add(new Facet(paint, mat, acrossSteps));
        return this;
    }

    public void draw(Mesh m) {
        Material keep = m.mat();
        for (int f = 0; f < facets.size(); f++) {
            Line a = lines.get(f), b = lines.get(f + 1);
            Facet fc = facets.get(f);
            m.mat(fc.mat);
            for (int side = -1; side <= 1; side += 2) {
                int s = side;
                Mesh.Paint paint = (u, v) -> fc.paint.at(u, from + (to - from) * v);
                m.surface(fc.steps, steps, paint, (u, v, o) -> {
                    float t = Math.max(0f, Math.min(1f, from + (to - from) * v));
                    point(t, a.w.at(t) + (b.w.at(t) - a.w.at(t)) * u, (a.h.at(t) + (b.h.at(t) - a.h.at(t)) * u) * s, o);
                });
            }
        }
        // The spine face between both sides (the edge comes to zero thickness by itself).
        Line first = lines.getFirst();
        m.mat(facets.getFirst().mat);
        m.surface(1, steps, (u, v) -> dev.aqua.client.render.Colors.darken(facets.getFirst().paint.at(0, from + (to - from) * v), 0.12f), (u, v, o) -> {
            float t = Math.max(0f, Math.min(1f, from + (to - from) * v));
            point(t, first.w.at(t), first.h.at(t) * (2 * u - 1), o);
        });
        if (ends) {
            for (float t : new float[]{from, to}) {
                for (int f = 0; f < facets.size(); f++) {
                    Line a = lines.get(f), b = lines.get(f + 1);
                    org.joml.Vector3f p = new org.joml.Vector3f(), q = new org.joml.Vector3f();
                    point(t, a.w.at(t), a.h.at(t), p);
                    point(t, b.w.at(t), b.h.at(t), q);
                    m.mat(facets.get(f).mat).quad(p.x, p.y, -p.z, p.x, p.y, p.z, q.x, q.y, q.z, q.x, q.y, -q.z, facets.get(f).paint.at(0.5f, t), 1f);
                }
            }
        }
        m.mat(keep);
    }

    private boolean ends;

    /** Closes the cross section at both ends (for axe heads and the like). */
    public Blade ends() {
        ends = true;
        return this;
    }

    /** The point across the blade at w, height h (of the half thickness). */
    public void point(float t, float w, float h, org.joml.Vector3f o) {
        float[] a = new float[2], b = new float[2];
        spine.at(t, a);
        edge.at(t, b);
        o.set(a[0] + (b[0] - a[0]) * w, a[1] + (b[1] - a[1]) * w, thick.at(t) * h);
    }
}
