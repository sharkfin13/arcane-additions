package com.arcane.additions.forms.client;

import com.arcane.additions.ArcaneAdditions;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Builds the layer definitions of the transformation models from the part trees in assets/arcane_additions/forms/
 * (written by tools/gen_forms.py: hundreds of cubes that nobody should type by hand).
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class FormLayers {
    public static final ModelLayerLocation GOLEM = new ModelLayerLocation(new ResourceLocation(ArcaneAdditions.MODID, "form_golem"), "main");
    public static final ModelLayerLocation WITCH = new ModelLayerLocation(new ResourceLocation(ArcaneAdditions.MODID, "form_witch"), "main");

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(GOLEM, () -> load("form_golem"));
        e.registerLayerDefinition(WITCH, () -> load("form_witch"));
    }

    static LayerDefinition load(String name) {
        String path = "/assets/" + ArcaneAdditions.MODID + "/forms/" + name + ".json";
        try (InputStream in = FormLayers.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("missing model file " + path);
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            int tex = root.get("tex").getAsInt();
            MeshDefinition mesh = new MeshDefinition();
            Map<String, PartDefinition> defs = new HashMap<>();
            defs.put("", mesh.getRoot());
            for (JsonElement pe : root.getAsJsonArray("parts")) {
                JsonObject p = pe.getAsJsonObject();
                CubeListBuilder cubes = CubeListBuilder.create();
                for (JsonElement ce : p.getAsJsonArray("cubes")) {
                    JsonObject c = ce.getAsJsonObject();
                    JsonArray o = c.getAsJsonArray("o");
                    JsonArray s = c.getAsJsonArray("s");
                    JsonArray uv = c.getAsJsonArray("uv");
                    cubes.texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt()).addBox(
                            o.get(0).getAsFloat(), o.get(1).getAsFloat(), o.get(2).getAsFloat(),
                            s.get(0).getAsFloat(), s.get(1).getAsFloat(), s.get(2).getAsFloat(),
                            new CubeDeformation(c.get("g").getAsFloat()));
                }
                JsonArray pos = p.getAsJsonArray("pos");
                JsonArray rot = p.getAsJsonArray("rot");
                PartDefinition parent = defs.get(p.get("parent").getAsString());
                PartDefinition def = parent.addOrReplaceChild(p.get("name").getAsString(), cubes,
                        PartPose.offsetAndRotation(pos.get(0).getAsFloat(), pos.get(1).getAsFloat(), pos.get(2).getAsFloat(),
                                rot.get(0).getAsFloat(), rot.get(1).getAsFloat(), rot.get(2).getAsFloat()));
                defs.put(p.get("name").getAsString(), def);
            }
            return LayerDefinition.create(mesh, tex, tex);
        } catch (Exception ex) {
            throw new RuntimeException("could not load " + path, ex);
        }
    }
}
