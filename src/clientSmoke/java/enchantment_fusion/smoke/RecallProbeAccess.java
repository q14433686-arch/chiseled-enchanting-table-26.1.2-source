package enchantment_fusion.smoke;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/** Test-only visibility into private routing state; never mints provenance or modifies a route. */
final class RecallProbeAccess {
    private RecallProbeAccess() {}
    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName("enchantment_fusion.mechanics." + name);
    }
    static Map<?, ?> routes(String name) throws Exception {
        Field field = type(name).getDeclaredField("ROUTES"); field.setAccessible(true);
        return (Map<?, ?>) field.get(null);
    }
    static void tick(String name, MinecraftServer server) throws Exception {
        Method method = type(name).getDeclaredMethod("tickServer", MinecraftServer.class); method.setAccessible(true);
        method.invoke(null, server);
    }
    static void clear(String name, UUID owner) throws Exception {
        Method method = type(name).getDeclaredMethod("clearPlayer", UUID.class); method.setAccessible(true);
        method.invoke(null, owner);
    }
}
