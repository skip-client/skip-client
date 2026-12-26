package com.skipclient.client.mc;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayDeque;
import java.util.Deque;

/** Stos macierzy jak w nowej grze. Liczony u nas, do OpenGL trafia dopiero gotowy wynik. */
public final class PoseStack {
    public static final class Pose {
        private final Matrix4f pose;
        private final Matrix3f normal;

        Pose(Matrix4f pose, Matrix3f normal) {
            this.pose = pose;
            this.normal = normal;
        }

        public Matrix4f pose() { return pose; }
        public Matrix3f normal() { return normal; }
        Pose copy() { return new Pose(new Matrix4f(pose), new Matrix3f(normal)); }
    }

    private final Deque<Pose> stack = new ArrayDeque<>();

    public PoseStack() { stack.push(new Pose(new Matrix4f(), new Matrix3f())); }

    public Pose last() { return stack.peek(); }
    public void pushPose() { stack.push(last().copy()); }
    public void popPose() { stack.pop(); }
    public void translate(double x, double y, double z) { last().pose.translate((float) x, (float) y, (float) z); }

    public void mulPose(Quaternionf q) {
        last().pose.rotate(q);
        last().normal.rotate(q);
    }

    public void scale(float x, float y, float z) {
        last().pose.scale(x, y, z);
        last().normal.scale(1 / x, 1 / y, 1 / z);
    }
}
