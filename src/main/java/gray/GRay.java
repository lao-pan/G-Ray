package gray;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gray.mixin.EntityRendererAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.StatCollector;
import net.irisshaders.iris.api.v0.IrisApi;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;
import java.io.IOException;
import java.util.List;

@Mod(modid = "grayxray", name = "G-Ray", version = "0.1.4", acceptedMinecraftVersions = "[1.7.10]",
    acceptableRemoteVersions = "*", dependencies = "required-after:angelica;required-after:gregtech")
public final class GRay {
    static final Logger LOG = LogManager.getLogger("G-Ray");
    private Settings settings;

    @Mod.EventHandler public void prepare(FMLPreInitializationEvent event) {
        if (!event.getSide().isClient()) return;
        try {
            HookCompatibility.checkOres(GRay.class.getClassLoader());
        } catch (IOException | RuntimeException | LinkageError e) {
            throw new IllegalStateException("G-Ray requires compatible GregTech ore hooks: " + e.getMessage(), e);
        }
        settings = new Settings(event.getModConfigurationDirectory().toPath().resolve("grayxray.cfg"));
    }

    @Mod.EventHandler public void start(FMLPostInitializationEvent event) {
        if (event.getSide().isClient()) FMLCommonHandler.instance().bus().register(new Client(settings));
    }

    static String text(String key) { return StatCollector.func_74838_a("grayxray." + key); }
    static String profileName(Profile profile) { return profile.builtIn() ? text("profile." + profile.id) : profile.name; }

    public static final class Client {
        private final KeyBinding xray = key("xray", 45);
        private final KeyBinding caves = key("cave", 46);
        private final KeyBinding fullBright = key("bright", 38);
        private final KeyBinding menu = key("menu", Keyboard.KEY_INSERT);
        private final Settings settings;
        private BlockCatalog catalog;
        private String active;
        private boolean bright;

        Client(Settings settings) { this.settings = settings; }

        private static KeyBinding key(String name, int code) {
            KeyBinding binding = new KeyBinding("grayxray.key." + name, code, "grayxray.keys");
            ClientRegistry.registerKeyBinding(binding);
            return binding;
        }

        ShortcutPolicy.Status shortcutStatus(int code) { return ShortcutPolicy.status(code, this::isBuiltInKey); }

        private boolean isBuiltInKey(int code) {
            return code == xray.func_151463_i() || code == caves.func_151463_i()
                || code == menu.func_151463_i() || code == fullBright.func_151463_i();
        }

        private BlockCatalog catalog() {
            if (catalog == null) catalog = new BlockCatalog();
            return catalog;
        }

        @SubscribeEvent public void keys(InputEvent.KeyInputEvent event) {
            int custom = Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent() ? Keyboard.getEventKey() : 0;
            input(custom);
        }
        @SubscribeEvent public void mouse(InputEvent.MouseInputEvent event) { input(0); }

        private void input(int customKey) {
            Minecraft mc = Minecraft.func_71410_x();
            boolean x = pressed(xray), c = pressed(caves), l = pressed(fullBright), openMenu = pressed(menu);
            if (mc.field_71441_e == null || mc.field_71439_g == null || mc.field_71462_r != null) return;
            if (x || c) toggle(x ? Profile.XRAY : Profile.CAVE);
            else if (shortcutStatus(customKey) == ShortcutPolicy.Status.AVAILABLE) {
                for (Profile profile : settings.profiles()) {
                    if (!profile.builtIn() && profile.key == customKey) { toggle(profile.id); break; }
                }
            }
            if (l) {
                bright = !bright;
                publishRenderState(mc);
                notify(text("key.bright") + ": " + text(bright ? "on" : "off"));
            }
            if (openMenu) mc.func_147108_a(new CatalogScreen(this, catalog(), settings.profiles(), active));
        }

        private void toggle(String id) {
            active = id.equals(active) ? null : id;
            refresh();
            announce();
        }

        private void announce() {
            Profile profile = settings.get(active);
            notify(text("title") + ": " + (profile == null ? text("off") : profileName(profile)));
        }

        private static boolean pressed(KeyBinding key) {
            boolean state = key.func_151468_f();
            while (key.func_151468_f()) { /* Coalesce repeat events. */ }
            return state;
        }

        @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.func_71410_x();
            if (mc.field_71441_e == null && (active != null || bright)) {
                active = null;
                bright = false;
                publishRenderState(mc);
            } else if ((active != null || bright) && RenderMask.snapshot().shaders != IrisApi.getInstance().isShaderPackInUse()) {
                if (active != null) refresh();
                else publishRenderState(mc);
            }
            if (catalog != null) catalog.consume();
        }

        void saveProfiles(List<Profile> profiles, String enable) {
            Profile before = settings.get(active);
            settings.replace(profiles);
            if (!settings.save()) notify(text("saveFailed"));
            if (enable != null) active = enable;
            Profile after = settings.get(active);
            if (after == null) active = null;
            if (before != after && (before == null || after == null || before.rules != after.rules || before.cave != after.cave)) refresh();
            if (enable != null) announce();
        }

        void activate(String id) {
            active = id;
            refresh();
            announce();
        }

        private void refresh() {
            Minecraft mc = Minecraft.func_71410_x();
            publishRenderState(mc);
            if (mc.field_71441_e != null && mc.field_71438_f != null) mc.field_71438_f.func_72712_a();
        }

        private void publishRenderState(Minecraft mc) {
            Profile profile = settings.get(active);
            RenderMask.BlockVisibility visibility = profile == null ? null : catalog()::isVisible;
            boolean shaders = mc.field_71441_e != null && IrisApi.getInstance().isShaderPackInUse();
            boolean lightmapChanged = RenderMask.publish(visibility, profile == null ? null : profile.rules, profile != null && profile.cave, bright, shaders);
            if (lightmapChanged && mc.field_71460_t != null) {
                ((EntityRendererAccess) mc.field_71460_t).grayxray$setLightmapDirty(true);
            }
        }

        private static void notify(String message) {
            Minecraft mc = Minecraft.func_71410_x();
            if (mc.field_71439_g != null) mc.field_71439_g.func_145747_a(new ChatComponentText(message));
        }
    }
}
