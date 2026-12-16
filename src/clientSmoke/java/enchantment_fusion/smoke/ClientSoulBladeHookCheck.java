package enchantment_fusion.smoke;

import java.io.InputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Static bytecode check only. This Java process does not start Minecraft or a world. */
public final class ClientSoulBladeHookCheck {
    private ClientSoulBladeHookCheck() {}
    public static void main(String[] args) throws Exception {
        try (InputStream input = ClientSoulBladeHookCheck.class.getClassLoader().getResourceAsStream("net/minecraft/client/Minecraft.class")) {
            if (input == null) throw new AssertionError("Target client class not found on check classpath");
            ClassNode node = new ClassNode(); new ClassReader(input).accept(node, ClassReader.SKIP_FRAMES);
            int count = 0, spear = 0;
            for (var method : node.methods) if (method.name.equals("startAttack") && method.desc.equals("()Z")) {
                for (var instruction : method.instructions) if (instruction instanceof MethodInsnNode call) {
                    if (call.owner.equals("net/minecraft/client/player/LocalPlayer") && call.name.equals("resetAttackStrengthTicker")
                        && call.desc.equals("()V")) count++;
                    if (call.owner.equals("net/minecraft/client/multiplayer/MultiPlayerGameMode") && call.name.equals("piercingAttack")
                        && call.desc.equals("(Lnet/minecraft/world/item/component/PiercingWeapon;)V")) spear++;
                }
            }
            if (count != 1) throw new AssertionError("Expected one client miss-branch reset call, found " + count);
            if (spear != 1) throw new AssertionError("Expected one client spear-attack call, found " + spear);
            System.out.println("Client miss-branch and spear hooks: one matching invocation each");
        }
        try (InputStream input = ClientSoulBladeHookCheck.class.getClassLoader()
            .getResourceAsStream("net/minecraft/client/multiplayer/MultiPlayerGameMode.class")) {
            if (input == null) throw new AssertionError("Client game-mode class not found on check classpath");
            ClassNode node = new ClassNode(); new ClassReader(input).accept(node, ClassReader.SKIP_FRAMES);
            int syncMethod = 0, spearSync = 0;
            for (var method : node.methods) {
                if (method.name.equals("ensureHasSentCarriedItem") && method.desc.equals("()V")) syncMethod++;
                if (!method.name.equals("piercingAttack") || !method.desc.equals("(Lnet/minecraft/world/item/component/PiercingWeapon;)V")) continue;
                for (var instruction : method.instructions) if (instruction instanceof MethodInsnNode call
                    && call.owner.equals("net/minecraft/client/multiplayer/MultiPlayerGameMode")
                    && call.name.equals("ensureHasSentCarriedItem") && call.desc.equals("()V")) spearSync++;
            }
            if (syncMethod != 1 || spearSync != 1) throw new AssertionError("Expected one slot-sync method and spear call: " + syncMethod + "/" + spearSync);
            System.out.println("Client slot-sync invoker and native spear call: one matching method/call each");
        }
        String stab = "(Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/entity/Entity;FZZZ)Z";
        try (InputStream input = ClientSoulBladeHookCheck.class.getClassLoader()
            .getResourceAsStream("net/minecraft/world/item/component/PiercingWeapon.class")) {
            if (input == null) throw new AssertionError("Native spear component class not found on check classpath");
            ClassNode node = new ClassNode(); new ClassReader(input).accept(node, ClassReader.SKIP_FRAMES);
            int calls = 0, chargeResets = 0;
            for (var method : node.methods) if (method.name.equals("attack")) {
                for (var instruction : method.instructions) if (instruction instanceof MethodInsnNode call
                    && call.owner.equals("net/minecraft/world/entity/LivingEntity")) {
                    if (call.name.equals("stabAttack") && call.desc.equals(stab)) calls++;
                    if (call.name.equals("onAttack") && call.desc.equals("()V")) chargeResets++;
                }
            }
            if (calls != 1 || chargeResets != 1) throw new AssertionError("Expected one spear stab and native onAttack call: " + calls + "/" + chargeResets);
        }
        try (InputStream input = ClientSoulBladeHookCheck.class.getClassLoader()
            .getResourceAsStream("net/minecraft/world/entity/player/Player.class")) {
            if (input == null) throw new AssertionError("Player class not found on check classpath");
            ClassNode node = new ClassNode(); new ClassReader(input).accept(node, ClassReader.SKIP_FRAMES);
            long methods = node.methods.stream().filter(method -> method.name.equals("stabAttack") && method.desc.equals(stab)).count();
            long resets = node.methods.stream().filter(method -> method.name.equals("resetAttackStrengthTicker") && method.desc.equals("()V")).count();
            long attackOnlyResets = node.methods.stream().filter(method -> method.name.equals("resetOnlyAttackStrengthTicker") && method.desc.equals("()V")).count();
            long onAttackCalls = node.methods.stream().filter(method -> method.name.equals("onAttack") && method.desc.equals("()V"))
                .flatMap(method -> java.util.stream.StreamSupport.stream(method.instructions.spliterator(), false))
                .filter(instruction -> instruction instanceof MethodInsnNode call && call.name.equals("resetOnlyAttackStrengthTicker")
                    && call.owner.equals("net/minecraft/world/entity/player/Player") && call.desc.equals("()V")).count();
            if (methods != 1 || resets != 1 || attackOnlyResets != 1 || onAttackCalls != 1)
                throw new AssertionError("Expected player stab and charge-reset targets: " + methods + "/" + resets + "/" + attackOnlyResets + "/" + onAttackCalls);
            System.out.println("Spear attack, player stab and both charge-reset targets found");
        }
    }
}
