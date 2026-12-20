package xyz.revampes.Revamp.mixin.accessor;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Minecraft.class)
public interface MinecraftAccessor {
    @Accessor("missTime")
    int revampes$getMissTime();

    @Accessor("missTime")
    void revampes$setMissTime(int attackCooldown);

    @Invoker("startAttack")
    boolean revampes$leftClick();

    @Accessor("rightClickDelay")
    int revampes$getRightClickDelay();

    @Accessor("rightClickDelay")
    void revampes$setRightClickDelay(int itemUseCooldown);
}
