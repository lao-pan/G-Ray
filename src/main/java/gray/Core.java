package gray;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;
import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

@IFMLLoadingPlugin.Name("G-Ray")
@IFMLLoadingPlugin.MCVersion("1.7.10")
public final class Core implements IFMLLoadingPlugin, IEarlyMixinLoader {
    @Override public String[] getASMTransformerClass() { return new String[0]; }
    @Override public String getModContainerClass() { return null; }
    @Override public String getSetupClass() { return null; }
    @Override public void injectData(Map<String, Object> data) { }
    @Override public String getAccessTransformerClass() { return null; }
    @Override public String getMixinConfig() { return "mixins.grayxray.json"; }
    @Override public List<String> getMixins(Set<String> coreMods) {
        if (!FMLLaunchHandler.side().isClient()) return Collections.emptyList();
        try {
            HookCompatibility.checkTerrain(Core.class.getClassLoader());
        } catch (IOException | RuntimeException | LinkageError e) {
            throw new IllegalStateException("G-Ray requires compatible Angelica terrain and shader hooks: " + e.getMessage(), e);
        }
        return Arrays.asList("MeshingTaskMixin", "WorldSliceMixin", "MainThreadTaskMixin", "TerrainFogMixin",
            "RenderBlocksAccess", "EntityRendererAccess", "DynamicTextureMixin", "ShaderNightVisionMixin");
    }
}
