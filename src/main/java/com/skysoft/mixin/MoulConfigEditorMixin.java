package com.skysoft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.notenoughupdates.moulconfig.gui.MoulConfigEditor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = MoulConfigEditor.class, remap = false)
public abstract class MoulConfigEditorMixin {
    @Shadow
    @Final
    private static int CATEGORY_INDENT_WIDTH;

    @ModifyExpressionValue(
        method = "render",
        at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(II)I", ordinal = 1)
    )
    private int skysoftCenterNestedCategory(int nestingLevel) {
        return 0;
    }

    @ModifyReturnValue(method = "getCategoryMaxTextLength", at = @At("RETURN"))
    private static int skysoftFitCenteredCategory(int original, int indent, int leftPanelWidth, float leftPanelScalar) {
        return original - (int) (Math.max(0, indent - 1) * CATEGORY_INDENT_WIDTH * leftPanelScalar);
    }
}
