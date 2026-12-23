package dev.aqua.client.cosmetic;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.lwjgl.opengl.GL33C.*;

/**
 * Developer tool: renders Aqua's 3D models with the real model shader into a contact sheet, without
 * starting the game. Run it with tools/modelview/run.sh.
 */
public final class ModelViewer {
    /** One picture on the sheet: pieces with their transforms, seen from yaw and pitch. */
    public record Shot(String label, List<Part> parts, float yaw, float pitch, float roll, float zoom, boolean yDown, float[] frame) {}

    public record Part(BakedMesh mesh, Matrix4f at, int tint) {}

    private static int solid, clear, glow, depthOnly;
    static float glint = 0f, time = 1.3f;
    static boolean ao = true;

    public static void main(String[] args) throws Exception {
        Path shaders = Path.of(System.getProperty("shaders"));
        int cell = Integer.getInteger("cell", 420), cellH = Integer.getInteger("cellh", cell), cols = Integer.getInteger("cols", 4);
        glint = Float.parseFloat(System.getProperty("glint", "0"));
        time = Float.parseFloat(System.getProperty("time", "1.3"));
        long t0 = System.nanoTime();
        List<Shot> shots = Scenes.get(args[1]);
        System.out.printf("built %d shots in %d ms%n", shots.size(), (System.nanoTime() - t0) / 1_000_000);
        GLFW.glfwInit();
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, 0);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
        long w = GLFW.glfwCreateWindow(64, 64, "v", 0, 0);
        GLFW.glfwMakeContextCurrent(w);
        GL.createCapabilities();
        solid = program(shaders, "");
        clear = program(shaders, "#define MODEL_TRANSLUCENT\n");
        glow = program(shaders, "#define MODEL_GLOW\n");
        int rows = (shots.size() + cols - 1) / cols;
        BufferedImage sheet = new BufferedImage(cols * cell, rows * cellH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int ss = 2, fw = cell * ss, fh = cellH * ss;
        int fbo = glGenFramebuffers();
        glBindFramebuffer(GL_FRAMEBUFFER, fbo);
        int col = glGenRenderbuffers(), dep = glGenRenderbuffers();
        glBindRenderbuffer(GL_RENDERBUFFER, col);
        glRenderbufferStorage(GL_RENDERBUFFER, GL_RGBA8, fw, fh);
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, col);
        glBindRenderbuffer(GL_RENDERBUFFER, dep);
        glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT24, fw, fh);
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, dep);
        glViewport(0, 0, fw, fh);
        for (int i = 0; i < shots.size(); i++) {
            Shot s = shots.get(i);
            render(s, cell / (float) cellH);
            ByteBuffer px = BufferUtils.createByteBuffer(fw * fh * 4);
            glReadPixels(0, 0, fw, fh, GL_RGBA, GL_UNSIGNED_BYTE, px);
            BufferedImage im = new BufferedImage(cell, cellH, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < cellH; y++) {
                for (int x = 0; x < cell; x++) {
                    int r = 0, gr = 0, b = 0;
                    for (int k = 0; k < ss * ss; k++) {
                        int o = ((fh - 1 - (y * ss + k / ss)) * fw + x * ss + k % ss) * 4;
                        r += px.get(o) & 255;
                        gr += px.get(o + 1) & 255;
                        b += px.get(o + 2) & 255;
                    }
                    im.setRGB(x, y, (r / (ss * ss)) << 16 | (gr / (ss * ss)) << 8 | b / (ss * ss));
                }
            }
            int cx = (i % cols) * cell, cy = (i / cols) * cellH;
            g.drawImage(im, cx, cy, null);
            int quads = s.parts.stream().mapToInt(p -> p.mesh.quads()).sum();
            g.setColor(new Color(20, 22, 28));
            g.drawString(s.label + "  " + quads, cx + 8, cy + 16);
        }
        ImageIO.write(sheet, "png", new File(args[0]));
        System.out.printf("%s %dx%d%n", args[0], sheet.getWidth(), sheet.getHeight());
        GLFW.glfwTerminate();
    }

    private static int program(Path dir, String def) throws Exception {
        int p = glCreateProgram();
        for (int t : new int[]{GL_VERTEX_SHADER, GL_FRAGMENT_SHADER}) {
            String src = Files.readString(dir.resolve(t == GL_VERTEX_SHADER ? "model.vsh" : "model.fsh")).replaceFirst("#version 330\n", "#version 330\n" + def);
            int s = glCreateShader(t);
            glShaderSource(s, src);
            glCompileShader(s);
            String log = glGetShaderInfoLog(s);
            if (glGetShaderi(s, GL_COMPILE_STATUS) == 0) {
                throw new IllegalStateException(log);
            }
            glAttachShader(p, s);
        }
        String[] at = {"Position", "Color", "UV0", "UV1", "UV2", "Normal"};
        for (int i = 0; i < at.length; i++) {
            glBindAttribLocation(p, i, at[i]);
        }
        glLinkProgram(p);
        if (glGetProgrami(p, GL_LINK_STATUS) == 0) {
            throw new IllegalStateException(glGetProgramInfoLog(p));
        }
        String[] blocks = {"DynamicTransforms", "Projection", "Lighting"};
        for (int i = 0; i < blocks.length; i++) {
            int b = glGetUniformBlockIndex(p, blocks[i]);
            if (b >= 0) {
                glUniformBlockBinding(p, b, i);
            }
        }
        return p;
    }

    private static void ubo(int binding, FloatBuffer data) {
        int b = glGenBuffers();
        glBindBuffer(GL_UNIFORM_BUFFER, b);
        glBufferData(GL_UNIFORM_BUFFER, data, GL_STREAM_DRAW);
        glBindBufferBase(GL_UNIFORM_BUFFER, binding, b);
    }

    private static void render(Shot s, float aspect) {
        glDisable(GL_BLEND);
        glDepthMask(true);
        glColorMask(true, true, true, true);
        glClearColor(0.62f, 0.65f, 0.69f, 1f);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        glEnable(GL_DEPTH_TEST);
        glDepthFunc(GL_LEQUAL);
        // Bounds of the whole shot.
        Matrix4f model = new Matrix4f();
        if (s.yDown) {
            model.scale(-1, -1, 1);
        }
        Matrix4f view = new Matrix4f().rotateZ((float) Math.toRadians(s.roll)).rotateX((float) Math.toRadians(s.pitch)).rotateY((float) Math.toRadians(s.yaw));
        Vector3f lo = new Vector3f(1e9f), hi = new Vector3f(-1e9f), v = new Vector3f();
        if (s.frame != null) {
            for (int c = 0; c < 8; c++) {
                v.set(s.frame[(c & 1) == 0 ? 0 : 3], s.frame[(c & 2) == 0 ? 1 : 4], s.frame[(c & 4) == 0 ? 2 : 5]);
                model.transformPosition(v);
                view.transformPosition(v);
                lo.min(v);
                hi.max(v);
            }
        } else {
            for (Part p : s.parts) {
                float[] d = p.mesh.data();
                for (int i = 0; i < p.mesh.quads() * 4; i += 3) {
                    v.set(d[i * 6], d[i * 6 + 1], d[i * 6 + 2]);
                    p.at.transformPosition(v);
                    model.transformPosition(v);
                    view.transformPosition(v);
                    lo.min(v);
                    hi.max(v);
                }
            }
        }
        float ext = Math.max((hi.y - lo.y), (hi.x - lo.x) / aspect) * 0.55f / s.zoom;
        float fov = (float) Math.toRadians(26), dist = ext / (float) Math.tan(fov / 2) + (hi.z - lo.z) / 2;
        Matrix4f cam = new Matrix4f().translate(-(lo.x + hi.x) / 2, -(lo.y + hi.y) / 2, -(lo.z + hi.z) / 2 - dist).mul(view);
        Matrix4f proj = new Matrix4f().perspective(fov, aspect, dist * 0.05f, dist * 4);
        if (s.zoom == 0) {
            // First person: the parts are placed in blocks in front of the game's own hand camera.
            cam = new Matrix4f();
            proj = new Matrix4f().perspective((float) Math.toRadians(70), aspect, 0.05f, 20f);
        }
        ubo(1, proj.get(BufferUtils.createFloatBuffer(16)));
        Vector3f l0 = new Vector3f(0.2f, 1f, 0.7f).normalize(), l1 = new Vector3f(-0.2f, 1f, -0.7f).normalize();
        FloatBuffer l = BufferUtils.createFloatBuffer(8);
        l.put(l0.x).put(l0.y).put(l0.z).put(0).put(l1.x).put(l1.y).put(l1.z).put(0).flip();
        // Lights fixed to the camera's yaw, so every angle is lit alike.
        Matrix4f lights = new Matrix4f().rotateZ((float) Math.toRadians(s.roll)).rotateX((float) Math.toRadians(s.pitch));
        ubo(2, l);
        List<int[]> vaos = new ArrayList<>();
        for (Part p : s.parts) {
            MeshPacker.Packed k = MeshPacker.pack(p.mesh, ao ? AO.computeIfAbsent(p.mesh, Occlusion::bake) : null);
            vaos.add(new int[]{vao(k), k.solid(), k.clear(), k.glow()});
        }
        for (int pass = 0; pass < 4; pass++) {
            int prog = pass == 0 ? solid : pass == 1 ? solid : pass == 2 ? clear : glow;
            glUseProgram(prog);
            glColorMask(pass != 1, pass != 1, pass != 1, pass != 1);
            glDepthMask(pass < 2);
            if (pass >= 2) {
                glEnable(GL_BLEND);
                if (pass == 2) {
                    glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
                } else {
                    glBlendFunc(GL_SRC_ALPHA, GL_ONE);
                }
            }
            for (int i = 0; i < s.parts.size(); i++) {
                int[] a = vaos.get(i);
                int first = pass == 0 ? 0 : pass == 3 ? a[1] + a[2] : a[1], n = pass == 0 ? a[1] : pass == 3 ? a[3] : a[2];
                if (n == 0) {
                    continue;
                }
                Part p = s.parts.get(i);
                FloatBuffer b = BufferUtils.createFloatBuffer(16 + 4 + 4 + 16);
                new Matrix4f(cam).mul(model).mul(p.at).get(0, b);
                b.position(16);
                b.put(((p.tint >> 16) & 255) / 255f).put(((p.tint >> 8) & 255) / 255f).put((p.tint & 255) / 255f).put((p.tint >>> 24) / 255f);
                b.put(1f).put(glint).put(time).put(0);
                b.position(0);
                lights.get(24, b);
                ubo(0, b);
                glBindVertexArray(a[0]);
                glDrawElementsBaseVertex(GL_TRIANGLES, n * 6, GL_UNSIGNED_INT, 0, first * 4);
            }
        }
        glFinish();
        for (int[] a : vaos) {
            glDeleteVertexArrays(a[0]);
        }
    }

    private static final java.util.Map<BakedMesh, float[]> AO = new java.util.IdentityHashMap<>();

    private static int vao(MeshPacker.Packed k) {
        int a = glGenVertexArrays();
        glBindVertexArray(a);
        glBindBuffer(GL_ARRAY_BUFFER, glGenBuffers());
        glBufferData(GL_ARRAY_BUFFER, k.data(), GL_STATIC_DRAW);
        int s = MeshPacker.STRIDE;
        glVertexAttribPointer(0, 3, GL_FLOAT, false, s, 0);
        glVertexAttribPointer(1, 4, GL_UNSIGNED_BYTE, true, s, 12);
        glVertexAttribPointer(2, 2, GL_FLOAT, false, s, 16);
        glVertexAttribIPointer(3, 2, GL_SHORT, s, 24);
        glVertexAttribIPointer(4, 2, GL_SHORT, s, 28);
        glVertexAttribPointer(5, 3, GL_BYTE, true, s, 32);
        for (int i = 0; i < 6; i++) {
            glEnableVertexAttribArray(i);
        }
        int n = k.quads();
        java.nio.IntBuffer ib = BufferUtils.createIntBuffer(n * 6);
        for (int q = 0; q < n; q++) {
            int v = q * 4;
            ib.put(v).put(v + 1).put(v + 2).put(v + 2).put(v + 3).put(v);
        }
        ib.flip();
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, glGenBuffers());
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, ib, GL_STATIC_DRAW);
        return a;
    }
}
