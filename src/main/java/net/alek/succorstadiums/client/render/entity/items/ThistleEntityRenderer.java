package net.alek.succorstadiums.client.render.entity.items;

import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.Identifier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import org.jspecify.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import net.alek.succorstadiums.entity.projectile.ThistleEntity;
import net.alek.succorstadiums.SuccorStadiums;
import net.alek.succorstadiums.item.ModItems;

// ThistleEntityRenderer class: draws the Blockbench model from the thistle projectile json file
public class ThistleEntityRenderer extends EntityRenderer<ThistleEntity, ThistleEntityRenderer.ThistleRenderState> {

    private static final Identifier MODEL =
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "thistle_projectile");

    // Moves the middle of the model onto the middle of the entity
    private static final float MODEL_OFFSET_Y = 5.0F / 16.0F;
    private static final float MODEL_OFFSET_Z = -0.5F / 16.0F;

    private final ItemModelResolver itemModelResolver;

    // A stand-in item that is drawn with the projectile's model instead of its own
    @Nullable
    private ItemStack modelStack;

    public ThistleEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
    }

    // Made on first use, because item stacks can't be created yet while the game is still loading its renderers
    private ItemStack getModelStack() {
        if (this.modelStack == null) {
            this.modelStack = new ItemStack(ModItems.MAGIC_THISTLE);
            this.modelStack.set(DataComponents.ITEM_MODEL, MODEL);
        }
        return this.modelStack;
    }

    @Override
    public @NonNull ThistleRenderState createRenderState() {
        return new ThistleRenderState();
    }

    @Override
    public void extractRenderState(@NonNull ThistleEntity entity, @NonNull ThistleRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        this.itemModelResolver.updateForNonLiving(state.item, this.getModelStack(), ItemDisplayContext.NONE, entity);
        state.yRot = entity.getYRot(partialTicks);
        state.xRot = entity.getXRot(partialTicks);
    }

    @Override
    public void submit(@NonNull ThistleRenderState state, PoseStack poseStack, @NonNull SubmitNodeCollector collector, @NonNull CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.0F, state.boundingBoxHeight / 2.0F, 0.0F);

        // Point the flower (the north side of the model) in the direction of flight
        poseStack.mulPose(Axis.YP.rotationDegrees(state.yRot + 180.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(state.xRot));
        poseStack.translate(0.0F, MODEL_OFFSET_Y, MODEL_OFFSET_Z);

        state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    public static class ThistleRenderState extends ThrownItemRenderState {
        public float yRot;
        public float xRot;
    }
}
