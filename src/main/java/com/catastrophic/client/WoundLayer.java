package com.catastrophic.client;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.LimbState;
import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.Field;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

/** Shows wounds, dressings and lost limbs on players in the world, so that others can see who needs help. */
final class WoundLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final BodyPart[][] GROUPS = {
            {BodyPart.HEAD}, {BodyPart.THORAX, BodyPart.ABDOMEN},
            {BodyPart.LEFT_UPPER_ARM, BodyPart.LEFT_FOREARM}, {BodyPart.RIGHT_UPPER_ARM, BodyPart.RIGHT_FOREARM},
            {BodyPart.LEFT_THIGH, BodyPart.LEFT_SHIN, BodyPart.LEFT_FOOT}, {BodyPart.RIGHT_THIGH, BodyPart.RIGHT_SHIN, BodyPart.RIGHT_FOOT}};

    /** Where a limb is cut in two, in pixels of the skin from its upper end. The same places as in the health panel. */
    private static final int ELBOW = 6, KNEE = 5, ANKLE = 9, WAIST = 7;
    /** The part of the vanilla model that a body part belongs to, by its place in GROUPS. */
    private static final int[] GROUP = new int[BodyPart.ALL.length];

    static {
        for (int i = 0; i < GROUPS.length; i++) for (BodyPart part : GROUPS[i]) GROUP[part.ordinal()] = i;
    }

    /** What lies on the skin of each body part, just outside the second layer of the skin, which would hide it otherwise. */
    private final ModelPart[] covers = new ModelPart[BodyPart.ALL.length];
    /** The dressing of a head goes around the forehead, and leaves the eyes free. */
    private final ModelPart headband = sleeve(0, 0, -4, -8, 8, 8, 0, 4, 0.56F, true, false);
    /** A dressing around the end of what is left, by the part that is gone. */
    private final ModelPart[] caps = new ModelPart[BodyPart.ALL.length];
    /** The skin and the layer above it, for arms and legs in the order of GROUPS. */
    private final ModelPart[][] stumps = new ModelPart[4][];
    private final ModelPart[] feetless = new ModelPart[4];

    private WoundLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, boolean slim) {
        super(parent);
        int w = slim ? 3 : 4;
        cover(BodyPart.HEAD, 0, 0, -4, -8, 8, 8, 0, 8, 8);
        cover(BodyPart.THORAX, 16, 16, -4, 0, 8, 4, 0, WAIST, 12);
        cover(BodyPart.ABDOMEN, 16, 16, -4, 0, 8, 4, WAIST, 12, 12);
        cover(BodyPart.LEFT_UPPER_ARM, 32, 48, -1, -2, w, 4, 0, ELBOW, 12);
        cover(BodyPart.LEFT_FOREARM, 32, 48, -1, -2, w, 4, ELBOW, 12, 12);
        cover(BodyPart.RIGHT_UPPER_ARM, 40, 16, 1 - w, -2, w, 4, 0, ELBOW, 12);
        cover(BodyPart.RIGHT_FOREARM, 40, 16, 1 - w, -2, w, 4, ELBOW, 12, 12);
        for (int side = 0; side < 2; side++) {
            BodyPart[] leg = GROUPS[4 + side];
            int u = side == 0 ? 16 : 0, v = side == 0 ? 48 : 16;
            cover(leg[0], u, v, -2, 0, 4, 4, 0, KNEE, 12);
            cover(leg[1], u, v, -2, 0, 4, 4, KNEE, ANKLE, 12);
            cover(leg[2], u, v, -2, 0, 4, 4, ANKLE, 12, 12);
        }
        stumps[0] = new ModelPart[] {box(32, 48, -1, -2, w, ELBOW, 0), box(48, 48, -1, -2, w, ELBOW, 0.25F)};
        stumps[1] = new ModelPart[] {box(40, 16, 1 - w, -2, w, ELBOW, 0), box(40, 32, 1 - w, -2, w, ELBOW, 0.25F)};
        for (int length : new int[] {KNEE, ANKLE}) {
            ModelPart[] left = {box(16, 48, -2, 0, 4, length, 0), box(0, 48, -2, 0, 4, length, 0.25F)};
            ModelPart[] right = {box(0, 16, -2, 0, 4, length, 0), box(0, 32, -2, 0, 4, length, 0.25F)};
            if (length == KNEE) {
                stumps[2] = left;
                stumps[3] = right;
            } else {
                feetless[0] = left[0];
                feetless[1] = left[1];
                feetless[2] = right[0];
                feetless[3] = right[1];
            }
        }
    }

    /**
     * A sleeve around the pixels from..to of a box of the vanilla model that is {@code whole} long, closed only where the
     * box itself ends, so that a wound does not draw a line through the joint.
     */
    private void cover(BodyPart part, int u, int v, float x, float y, int w, int d, int from, int to, int whole) {
        boolean top = from == 0, bottom = to == whole;
        float out = part == BodyPart.HEAD ? 0.56F : 0.3F;
        covers[part.ordinal()] = sleeve(u, v, x, y, w, d, from, to, out, top, bottom);
        // The next part down is gone: its dressing goes around the last pixels of this one.
        for (BodyPart next : BodyPart.ALL) {
            if (next.upstream == part) caps[next.ordinal()] = sleeve(u, v, x, y, w, d, to - 3, to, out + 0.05F, false, true);
        }
    }

    private static ModelPart sleeve(int u, int v, float x, float y, int w, int d, int from, int to, float out, boolean top, boolean bottom) {
        EnumSet<Direction> faces = EnumSet.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);
        if (top) faces.add(Direction.DOWN); // A model stands on its head.
        if (bottom) faces.add(Direction.UP);
        float up = top ? out : 0, down = bottom ? out : 0;
        // It grows only outwards. A box grows evenly, so half of the growth is a shift.
        ModelPart.Cube cube = new ModelPart.Cube(u, v + from, x, y + from + (down - up) / 2, -d / 2F, w, to - from, d, out, (up + down) / 2, out, false, 64, 64, faces);
        return new ModelPart(List.of(cube), Map.of());
    }

    /** The upper end of a limb of the vanilla model, on the same place of the skin. */
    private static ModelPart box(int u, int v, float x, float y, int w, int length, float grown) {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("stump", CubeListBuilder.create().texOffs(u, v).addBox(x, y, -2, w, length, 4, new CubeDeformation(grown)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot().getChild("stump");
    }

    /** Adds the wounds to a renderer of players, and takes the armor off limbs that are gone. */
    static void addTo(PlayerRenderer renderer, boolean slim, EntityModelSet models) {
        renderer.addLayer(new WoundLayer(renderer, slim));
        List<RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>> layers = layers(renderer);
        for (int i = 0; layers != null && i < layers.size(); i++) {
            // Only the vanilla one: whatever another mod has put there knows better what it draws.
            if (layers.get(i).getClass() == HumanoidArmorLayer.class) layers.set(i, new Armor(renderer, slim, models));
        }
    }

    /** The only list a renderer has. @return null if it is not there */
    @Nullable
    @SuppressWarnings("unchecked")
    private static List<RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>> layers(PlayerRenderer renderer) {
        try {
            for (Field field : LivingEntityRenderer.class.getDeclaredFields()) {
                if (field.getType() != List.class) continue;
                field.setAccessible(true);
                return (List<RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>>) field.get(renderer);
            }
        } catch (ReflectiveOperationException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Armor stays on lost limbs", e);
        }
        return null;
    }

    /** Vanilla armor, but not on arms and legs that are not there any more. */
    private static final class Armor extends HumanoidArmorLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>, HumanoidModel<AbstractClientPlayer>> {
        @Nullable
        private HealthState state;

        Armor(PlayerRenderer renderer, boolean slim, EntityModelSet models) {
            super(renderer, new HumanoidArmorModel<>(models.bakeLayer(slim ? ModelLayers.PLAYER_SLIM_INNER_ARMOR : ModelLayers.PLAYER_INNER_ARMOR)),
                    new HumanoidArmorModel<>(models.bakeLayer(slim ? ModelLayers.PLAYER_SLIM_OUTER_ARMOR : ModelLayers.PLAYER_OUTER_ARMOR)), Minecraft.getInstance().getModelManager());
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                           float partialTick, float age, float headYaw, float headPitch) {
            state = HealthCapability.get(player);
            super.render(pose, buffers, light, player, limbSwing, limbSwingAmount, partialTick, age, headYaw, headPitch);
        }

        @Override
        protected void setPartVisibility(HumanoidModel<AbstractClientPlayer> model, EquipmentSlot slot) {
            super.setPartVisibility(model, slot);
            if (state == null) return;
            model.leftArm.visible &= !lost(state, BodyPart.LEFT_UPPER_ARM, BodyPart.LEFT_FOREARM);
            model.rightArm.visible &= !lost(state, BodyPart.RIGHT_UPPER_ARM, BodyPart.RIGHT_FOREARM);
            // Leggings end above the ankle.
            model.leftLeg.visible &= !lost(state, BodyPart.LEFT_THIGH, BodyPart.LEFT_SHIN) && (slot != EquipmentSlot.FEET || !gone(state, BodyPart.LEFT_FOOT));
            model.rightLeg.visible &= !lost(state, BodyPart.RIGHT_THIGH, BodyPart.RIGHT_SHIN) && (slot != EquipmentSlot.FEET || !gone(state, BodyPart.RIGHT_FOOT));
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float age, float headYaw, float headPitch) {
        if (player.isInvisible()) return;
        HealthState state = HealthCapability.get(player);
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        ModelPart[] parts = {model.head, model.body, model.leftArm, model.rightArm, model.leftLeg, model.rightLeg};
        for (int i = 2; i < parts.length; i++) {
            ModelPart[] left = left(state, i - 2);
            if (left == null) continue;
            var skin = buffers.getBuffer(RenderType.entityTranslucent(getTextureLocation(player)));
            for (ModelPart part : left) {
                part.copyFrom(parts[i]);
                part.render(pose, skin, light, LivingEntityRenderer.getOverlayCoords(player, 0));
            }
            parts[i] = left[0];
        }
        for (BodyPart part : BodyPart.ALL) {
            LimbState limb = state.limb(part);
            ModelPart on = parts[GROUP[part.ordinal()]];
            if (gone(state, part)) {
                if (limb.dressing > 0 && caps[part.ordinal()] != null && !gone(state, part.upstream)) draw(pose, buffers, light, caps[part.ordinal()], on, BodyRenderer.BANDAGE, 1);
                continue;
            }
            for (BodyRenderer.Overlay overlay : BodyRenderer.OVERLAYS) {
                double value = overlay.amount().applyAsDouble(limb);
                int level = overlay.level(value);
                if (level > 0) draw(pose, buffers, light, covers[part.ordinal()], on, overlay.texture(level), overlay.alpha(value));
            }
            if (limb.dressing > 0) draw(pose, buffers, light, part == BodyPart.HEAD ? headband : covers[part.ordinal()], on, BodyRenderer.BANDAGE, 1);
        }
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, int light, ModelPart cover, ModelPart on, ResourceLocation texture, float alpha) {
        cover.copyFrom(on);
        cover.render(pose, buffers.getBuffer(RenderType.entityTranslucent(texture)), light, OverlayTexture.NO_OVERLAY, 1, 1, 1, alpha);
    }

    /** The skin and sleeve of what is left of a limb that has lost its end, or null if it is whole or gone altogether. */
    @Nullable
    private ModelPart[] left(HealthState state, int limb) {
        BodyPart[] group = GROUPS[limb + 2];
        if (gone(state, group[0])) return null;
        if (gone(state, group[1])) return stumps[limb];
        if (limb < 2 || !gone(state, group[2])) return null;
        return new ModelPart[] {feetless[limb * 2 - 4], feetless[limb * 2 - 3]};
    }

    /** Limbs that have lost something are taken off the model, and what is left of them is drawn above. */
    static void hideMissing(PlayerModel<AbstractClientPlayer> model, HealthState state) {
        hide(state, GROUPS[2], model.leftArm, model.leftSleeve);
        hide(state, GROUPS[3], model.rightArm, model.rightSleeve);
        hide(state, GROUPS[4], model.leftLeg, model.leftPants);
        hide(state, GROUPS[5], model.rightLeg, model.rightPants);
    }

    private static void hide(HealthState state, BodyPart[] group, ModelPart limb, ModelPart sleeve) {
        if (lost(state, group)) limb.visible = sleeve.visible = false; // Vanilla shows them again before every player.
    }

    private static boolean lost(HealthState state, BodyPart... parts) {
        for (BodyPart part : parts) if (gone(state, part)) return true;
        return false;
    }

    static boolean gone(HealthState state, BodyPart part) {
        return state.limb(part).severed && !state.limb(part).prosthesis;
    }
}
