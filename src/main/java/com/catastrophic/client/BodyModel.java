package com.catastrophic.client;

import com.catastrophic.Catastrophic;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** A model made in Blockbench (tools/models), converted by tools/model_art.py into plain faces, grouped by name. */
final class BodyModel {
    static final BodyModel SKELETON = new BodyModel("skeleton");
    static final BodyModel ORGANS = new BodyModel("organs");

    /** Corners from top left against the clock, as seen from outside. */
    record Quad(Vector3f[] corners, Vector3f normal, float u1, float v1, float u2, float v2) {
        float middleY() {
            return (corners[0].y + corners[2].y) / 2;
        }
    }

    record Group(Quad[] quads, Vector3f center) {}

    final ResourceLocation texture;
    private final ResourceLocation file;
    private Map<String, Group> groups;

    private BodyModel(String name) {
        texture = Draw.texture("body/" + name);
        file = new ResourceLocation(Catastrophic.MOD_ID, "body/" + name + ".json");
    }

    /** Read on first use, when resources are certainly there. */
    Group group(Enum<?> name) {
        if (groups == null) groups = read();
        return groups.get(name.name());
    }

    private Map<String, Group> read() {
        Map<String, Group> result = new HashMap<>();
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(file)) {
            for (var entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                JsonArray faces = entry.getValue().getAsJsonArray();
                Quad[] quads = new Quad[faces.size()];
                Vector3f low = new Vector3f(Float.MAX_VALUE);
                Vector3f high = new Vector3f(-Float.MAX_VALUE);
                for (int i = 0; i < quads.length; i++) {
                    JsonArray n = faces.get(i).getAsJsonArray();
                    Vector3f[] c = new Vector3f[4];
                    for (int k = 0; k < 4; k++) {
                        c[k] = new Vector3f(n.get(k * 3).getAsFloat(), n.get(k * 3 + 1).getAsFloat(), n.get(k * 3 + 2).getAsFloat());
                        low.min(c[k]);
                        high.max(c[k]);
                    }
                    // y points down here, which turns the usual cross product around.
                    Vector3f normal = new Vector3f(c[2]).sub(c[0]).cross(new Vector3f(c[1]).sub(c[0])).normalize();
                    quads[i] = new Quad(c, normal, n.get(12).getAsFloat(), n.get(13).getAsFloat(), n.get(14).getAsFloat(), n.get(15).getAsFloat());
                }
                result.put(entry.getKey(), new Group(quads, low.add(high).mul(0.5F)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return result;
    }
}
