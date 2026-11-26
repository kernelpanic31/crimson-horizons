/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.vertex.VertexFormat
 *  com.mojang.blaze3d.vertex.VertexFormatElement
 *  com.mojang.blaze3d.vertex.VertexFormatElement$Type
 *  net.vulkanmod.interfaces.VertexFormatMixed
 *  net.vulkanmod.vulkan.shader.GraphicsPipeline
 *  org.lwjgl.vulkan.VkVertexInputAttributeDescription
 *  org.lwjgl.vulkan.VkVertexInputAttributeDescription$Buffer
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Unique
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package io.github.compat.vmcdh.mixin;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.util.List;
import net.vulkanmod.interfaces.VertexFormatMixed;
import net.vulkanmod.vulkan.shader.GraphicsPipeline;
import org.lwjgl.vulkan.VkVertexInputAttributeDescription;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value={GraphicsPipeline.class}, remap=false)
public class GraphicsPipelineMixin {
    @Inject(method={"getAttributeDescriptions"}, at={@At(value="HEAD")}, cancellable=true)
    private static void vmcdh$extraFormats(VertexFormat vertexFormat, CallbackInfoReturnable<VkVertexInputAttributeDescription.Buffer> cir) {
        List<VertexFormatElement> elements = vertexFormat.getElements();
        if (elements.stream().allMatch(e -> GraphicsPipelineMixin.vmcdh$extraFormat(e) == -1 || GraphicsPipelineMixin.vmcdh$vulkanModFormat(e) != -1)) {
            return;
        }
        VkVertexInputAttributeDescription.Buffer descriptions = VkVertexInputAttributeDescription.calloc(elements.size());
        for (int i = 0; i < elements.size(); ++i) {
            VertexFormatElement element = elements.get(i);
            int format = GraphicsPipelineMixin.vmcdh$vulkanModFormat(element);
            if (format == -1) {
                format = GraphicsPipelineMixin.vmcdh$extraFormat(element);
            }
            if (format == -1) {
                descriptions.free();
                throw new IllegalStateException("Unsupported vertex element: " + element);
            }
            descriptions.get(i).binding(0).location(i).format(format).offset(((VertexFormatMixed)vertexFormat).getOffset(i));
        }
        cir.setReturnValue(descriptions.rewind());
    }

    @Unique
    private static int vmcdh$extraFormat(VertexFormatElement element) {
        return switch (element.type()) {
            case VertexFormatElement.Type.FLOAT -> {
                if (element.count() == 4) {
                    yield 109;
                }
                yield -1;
            }
            case VertexFormatElement.Type.USHORT -> {
                switch (element.count()) {
                    case 1: {
                        yield 74;
                    }
                    case 3: {
                        yield 95;
                    }
                }
                yield -1;
            }
            case VertexFormatElement.Type.BYTE -> {
                if (element.count() == 1 && !element.normalized()) {
                    yield 13;
                }
                yield -1;
            }
            default -> -1;
        };
    }

    @Unique
    private static int vmcdh$vulkanModFormat(VertexFormatElement element) {
        int count = element.count();
        boolean normalized = element.normalized();
        return switch (element.type()) {
            default -> -1;
            case VertexFormatElement.Type.FLOAT -> {
                switch (count) {
                    case 1: {
                        yield 100;
                    }
                    case 2: {
                        yield 103;
                    }
                    case 3: {
                        yield 106;
                    }
                }
                yield -1;
            }
            case VertexFormatElement.Type.UBYTE -> {
                if (count == 4) {
                    if (normalized) {
                        yield 37;
                    }
                    yield 41;
                }
                yield -1;
            }
            case VertexFormatElement.Type.BYTE -> {
                if (count == 3 || count == 4) {
                    if (normalized) {
                        yield 38;
                    }
                    yield 42;
                }
                yield -1;
            }
            case VertexFormatElement.Type.USHORT -> {
                switch (count) {
                    case 2: {
                        yield 81;
                    }
                    case 4: {
                        yield 95;
                    }
                }
                yield -1;
            }
            case VertexFormatElement.Type.SHORT -> {
                switch (count) {
                    case 1: {
                        yield 75;
                    }
                    case 2: {
                        yield 82;
                    }
                    case 4: {
                        yield 96;
                    }
                }
                yield -1;
            }
            case VertexFormatElement.Type.UINT -> {
                if (count == 1) {
                    yield 98;
                }
                yield -1;
            }
            case VertexFormatElement.Type.INT -> count == 1 ? 99 : -1;
        };
    }
}

