package gray.mixin;

import com.gtnewhorizons.angelica.rendering.celeritas.AngelicaChunkBuildContext;
import com.gtnewhorizons.angelica.rendering.celeritas.AngelicaChunkBuilderMeshingTask;
import com.gtnewhorizons.angelica.rendering.celeritas.DeferredSectionMesh;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import org.embeddedt.embeddium.impl.render.chunk.occlusion.SectionVisibilityBuilder;
import org.embeddedt.embeddium.impl.render.chunk.occlusion.VisibilityEncoding;
import org.spongepowered.asm.mixin.injection.At;
import gray.RenderMask;
import net.minecraft.world.IBlockAccess;
import org.embeddedt.embeddium.impl.render.chunk.compile.ChunkBuildContext;
import org.embeddedt.embeddium.impl.render.chunk.compile.ChunkBuildOutput;
import org.embeddedt.embeddium.impl.render.chunk.compile.executor.ChunkJobResult;
import org.embeddedt.embeddium.impl.util.task.CancellationToken;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = AngelicaChunkBuilderMeshingTask.class, remap = false)
public abstract class MeshingTaskMixin {
    @Shadow protected abstract IBlockAccess getBlockAccess();
    @Unique private volatile RenderMask.State grayxray$builtWith;

    @WrapMethod(method = "execute(Lorg/embeddedt/embeddium/impl/render/chunk/compile/ChunkBuildContext;Lorg/embeddedt/embeddium/impl/util/task/CancellationToken;)Lorg/embeddedt/embeddium/impl/render/chunk/compile/ChunkBuildOutput;", remap = false, require = 1)
    private ChunkBuildOutput grayxray$execute(ChunkBuildContext context, CancellationToken token, Operation<ChunkBuildOutput> original) {
        RenderMask.State state = RenderMask.snapshot();
        grayxray$builtWith = state;
        RenderMask.Frame previous = RenderMask.enter(getBlockAccess(), state);
        try { return original.call(context, token); }
        finally { RenderMask.restore(previous); }
    }

    @WrapOperation(method = {"execute(Lorg/embeddedt/embeddium/impl/render/chunk/compile/ChunkBuildContext;Lorg/embeddedt/embeddium/impl/util/task/CancellationToken;)Lorg/embeddedt/embeddium/impl/render/chunk/compile/ChunkBuildOutput;", "prescanDeferred"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/IBlockAccess;func_147439_a(III)Lnet/minecraft/block/Block;"), remap = false, require = 2)
    private Block grayxray$selectMeshBlock(IBlockAccess access, int x, int y, int z, Operation<Block> original) {
        return RenderMask.meshBlock(access, x, y, z, original.call(access, x, y, z));
    }

    @WrapOperation(method = "execute(Lorg/embeddedt/embeddium/impl/render/chunk/compile/ChunkBuildContext;Lorg/embeddedt/embeddium/impl/util/task/CancellationToken;)Lorg/embeddedt/embeddium/impl/render/chunk/compile/ChunkBuildOutput;",
        at = @At(value = "INVOKE", target = "Lorg/embeddedt/embeddium/impl/render/chunk/occlusion/SectionVisibilityBuilder;computeVisibilityEncoding()J"), remap = false, require = 1)
    private long grayxray$caveVisibility(SectionVisibilityBuilder builder, Operation<Long> original) {
        return RenderMask.cave() ? VisibilityEncoding.EVERYTHING : original.call(builder);
    }

    @WrapOperation(method = "drawBlock(Lnet/minecraft/block/Block;IIIILnet/minecraft/client/renderer/Tessellator;Lnet/minecraft/client/renderer/RenderBlocks;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderBlocks;func_147805_b(Lnet/minecraft/block/Block;III)Z"),
        remap = false, require = 1)
    private boolean grayxray$exposeFaces(RenderBlocks renderer, Block block, int x, int y, int z, Operation<Boolean> original) {
        if (!RenderMask.showAllFaces(renderer.field_147845_a)) return original.call(renderer, block, x, y, z);
        boolean previous = ((RenderBlocksAccess) renderer).grayxray$allFaces();
        renderer.func_147753_b(true);
        try { return original.call(renderer, block, x, y, z); }
        finally { renderer.func_147753_b(previous); }
    }

    @WrapMethod(method = "captureDeferred", remap = false, require = 1)
    private ChunkJobResult<ChunkBuildOutput> grayxray$capture(DeferredSectionMesh mesh, Operation<ChunkJobResult<ChunkBuildOutput>> original) {
        RenderMask.Frame previous = grayxray$enterDeferred(mesh);
        try { return original.call(mesh); }
        finally { RenderMask.restore(previous); }
    }

    @WrapMethod(method = "finishDeferred", remap = false, require = 1)
    private ChunkBuildOutput grayxray$finish(DeferredSectionMesh mesh, AngelicaChunkBuildContext context, Operation<ChunkBuildOutput> original) {
        RenderMask.Frame previous = grayxray$enterDeferred(mesh);
        try { return original.call(mesh, context); }
        finally { RenderMask.restore(previous); }
    }

    @Unique private RenderMask.Frame grayxray$enterDeferred(DeferredSectionMesh mesh) {
        RenderMask.State state = grayxray$builtWith;
        return RenderMask.enter(mesh.slice, state == null ? RenderMask.snapshot() : state);
    }
}
