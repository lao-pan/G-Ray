package gray;

import java.io.IOException;
import java.io.InputStream;
import org.spongepowered.asm.lib.ClassReader;
import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.lib.tree.AbstractInsnNode;
import org.spongepowered.asm.lib.tree.ClassNode;
import org.spongepowered.asm.lib.tree.MethodInsnNode;
import org.spongepowered.asm.lib.tree.MethodNode;

final class HookCompatibility {
    private static final String ANGELICA = "com/gtnewhorizons/angelica/";
    private static final String TERRAIN = ANGELICA + "rendering/celeritas/";
    private static final String EMBEDDIUM = "org/embeddedt/embeddium/impl/";
    private static final String COMPILE = EMBEDDIUM + "render/chunk/compile/";
    private static final String BLOCK_READ = "(III)Lnet/minecraft/block/Block;";

    private HookCompatibility() {}

    static void checkTerrain(ClassLoader loader) throws IOException {
        String output = "L" + COMPILE + "ChunkBuildOutput;";
        String deferred = "L" + TERRAIN + "DeferredSectionMesh;";
        String slice = TERRAIN + "world/WorldSlice";
        String fogMode = "L" + EMBEDDIUM + "render/chunk/shader/ChunkFogMode;";
        ClassNode task = read(loader, TERRAIN + "AngelicaChunkBuilderMeshingTask");
        MethodNode execute = method(task, "execute", "(L" + COMPILE + "ChunkBuildContext;L"
            + EMBEDDIUM + "util/task/CancellationToken;)" + output);
        method(task, "getBlockAccess", "()Lnet/minecraft/world/IBlockAccess;");
        method(task, "captureDeferred", "(" + deferred + ")L" + COMPILE + "executor/ChunkJobResult;");
        method(task, "finishDeferred", "(" + deferred + "L" + TERRAIN + "AngelicaChunkBuildContext;)" + output);
        call(task, execute, "net/minecraft/world/IBlockAccess", "func_147439_a", BLOCK_READ);
        call(task, method(task, "prescanDeferred", "(Lnet/minecraft/world/IBlockAccess;III[J)Z"),
            "net/minecraft/world/IBlockAccess", "func_147439_a", BLOCK_READ);
        call(task, execute, EMBEDDIUM + "render/chunk/occlusion/SectionVisibilityBuilder", "computeVisibilityEncoding", "()J");
        call(task, method(task, "drawBlock", "(Lnet/minecraft/block/Block;IIIILnet/minecraft/client/renderer/Tessellator;Lnet/minecraft/client/renderer/RenderBlocks;)V"),
            "net/minecraft/client/renderer/RenderBlocks", "func_147805_b", "(Lnet/minecraft/block/Block;III)Z");
        field(read(loader, TERRAIN + "DeferredSectionMesh"), "slice", "L" + slice + ";", false);
        field(read(loader, EMBEDDIUM + "render/chunk/occlusion/VisibilityEncoding"), "EVERYTHING", "J", true);

        ClassNode world = read(loader, slice);
        method(world, "func_147439_a", BLOCK_READ);
        method(world, "func_72802_i", "(IIII)I");
        method(world, "getLightLevel", "(Lnet/minecraft/world/EnumSkyBlock;III)I");
        method(world, "getRawSkyLight", "(III)I");

        ClassNode main = read(loader, TERRAIN + "AngelicaMainThreadMeshingTask");
        call(main, method(main, "initBlockAccess", "()V"), "net/minecraft/world/ChunkCache", "<init>", "(Lnet/minecraft/world/World;IIIIIII)V");

        ClassNode fog = read(loader, ANGELICA + "client/rendering/AngelicaFogService");
        method(fog, "getFogMode", "()" + fogMode);
        method(fog, "getFogCutoff", "()F");
        field(read(loader, fogMode.substring(1, fogMode.length() - 1)), "NONE", fogMode, true);
        method(read(loader, "net/coderbot/iris/uniforms/CommonUniforms"), "getNightVision", "()F");
        method(read(loader, "net/irisshaders/iris/api/v0/IrisApi"), "isShaderPackInUse", "()Z");
    }

    static void checkOres(ClassLoader loader) throws IOException {
        ClassNode ore = read(loader, "gregtech/common/blocks/GTBlockOre");
        method(ore, "isNatural", "(I)Z");
        method(ore, "getMaterial", "(I)Lgregtech/api/enums/Materials;");
        field(ore, "NATURAL_ORE_META_OFFSET", "I", true);
        read(loader, "gregtech/common/blocks/BlockOresAbstractLegacy");
        field(read(loader, "gregtech/common/blocks/TileEntityOres"), "mMetaData", "S", false);
        method(read(loader, "gregtech/api/enums/Materials"), "getInternalName", "()Ljava/lang/String;");
    }

    private static ClassNode read(ClassLoader loader, String name) throws IOException {
        // Read the launcher's selected multi-release class without loading it before Mixin.
        try (InputStream bytes = loader.getResourceAsStream(name + ".class")) {
            if (bytes == null) throw new IOException(name + " class missing");
            ClassNode type = new ClassNode();
            new ClassReader(bytes).accept(type, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return type;
        }
    }

    private static MethodNode method(ClassNode type, String name, String descriptor) throws IOException {
        for (MethodNode method : type.methods) {
            if (method.name.equals(name) && method.desc.equals(descriptor)) return method;
        }
        throw new IOException(type.name + "." + name + descriptor + " missing");
    }

    private static void field(ClassNode type, String name, String descriptor, boolean isStatic) throws IOException {
        boolean present = type.fields.stream().anyMatch(field -> field.name.equals(name) && field.desc.equals(descriptor)
            && ((field.access & Opcodes.ACC_STATIC) != 0) == isStatic);
        if (!present) throw new IOException(type.name + "." + name + " field missing or changed");
    }

    private static void call(ClassNode type, MethodNode method, String owner, String name, String descriptor) throws IOException {
        int count = 0;
        for (AbstractInsnNode instruction : method.instructions) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.owner.equals(owner) && call.name.equals(name) && call.desc.equals(descriptor)) count++;
        }
        if (count != 1) throw new IOException(type.name + "." + method.name + " expected one call to " + owner + "." + name + ", found " + count);
    }
}
