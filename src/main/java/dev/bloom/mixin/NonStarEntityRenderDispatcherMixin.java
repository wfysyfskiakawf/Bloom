package dev.bloom.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.bloom.nonstar.NonStarTracker;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
public class NonStarEntityRenderDispatcherMixin {

    @ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
    private <E extends Entity> boolean nonstarhider$shouldRender(boolean original, E entity) {
        return original && !NonStarTracker.shouldHide(entity);
    }
}
