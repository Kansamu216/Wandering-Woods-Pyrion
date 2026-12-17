package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.engine_room.flywheel.api.vertex.VertexList;
import java.util.ArrayList;

/** Captures a rigid part once during mesh baking. All storage is owned by the mesh. */
final class RigVertices implements VertexConsumer, VertexList {
    private static final class Vertex {
        float x, y, z, u, v, normalX, normalY, normalZ;
        float r = 1, g = 1, b = 1, a = 1;
        int overlay, light;
    }

    private final ArrayList<Vertex> vertices = new ArrayList<>();
    private Vertex current;

    @Override public RigVertices addVertex(float x, float y, float z) {
        current = new Vertex();
        current.x = x;
        current.y = y;
        current.z = z;
        vertices.add(current);
        return this;
    }

    @Override public RigVertices setColor(int r, int g, int b, int a) {
        current.r = r / 255f;
        current.g = g / 255f;
        current.b = b / 255f;
        current.a = a / 255f;
        return this;
    }

    @Override public RigVertices setUv(float u, float v) {
        current.u = u;
        current.v = v;
        return this;
    }

    @Override public RigVertices setUv1(int u, int v) {
        current.overlay = (u & 65535) | (v << 16);
        return this;
    }

    @Override public RigVertices setUv2(int u, int v) {
        current.light = (u & 65535) | (v << 16);
        return this;
    }

    @Override public RigVertices setNormal(float x, float y, float z) {
        current.normalX = x;
        current.normalY = y;
        current.normalZ = z;
        return this;
    }

    @Override public int vertexCount() { return vertices.size(); }
    @Override public float x(int i) { return vertices.get(i).x; }
    @Override public float y(int i) { return vertices.get(i).y; }
    @Override public float z(int i) { return vertices.get(i).z; }
    @Override public float r(int i) { return vertices.get(i).r; }
    @Override public float g(int i) { return vertices.get(i).g; }
    @Override public float b(int i) { return vertices.get(i).b; }
    @Override public float a(int i) { return vertices.get(i).a; }
    @Override public float u(int i) { return vertices.get(i).u; }
    @Override public float v(int i) { return vertices.get(i).v; }
    @Override public int overlay(int i) { return vertices.get(i).overlay; }
    @Override public int light(int i) { return vertices.get(i).light; }
    @Override public float normalX(int i) { return vertices.get(i).normalX; }
    @Override public float normalY(int i) { return vertices.get(i).normalY; }
    @Override public float normalZ(int i) { return vertices.get(i).normalZ; }
}
