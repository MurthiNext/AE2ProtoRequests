package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.effect.echo.EchoEffect;
import com.murthinext.ae2pr.effect.ionization.IonizationEffect;
import com.murthinext.ae2pr.effect.screen_corruption.ScreenCorruptionEffect;
import net.minecraft.world.effect.MobEffect;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ae2pr.MODID);

    public static final RegistryObject<ScreenCorruptionEffect> SCREEN_CORRUPTION =
            EFFECTS.register("screen_corruption", ScreenCorruptionEffect::new);

    public static final RegistryObject<EchoEffect> ECHO = EFFECTS.register("echo", EchoEffect::new);

    public static final RegistryObject<IonizationEffect> IONIZATION =
            EFFECTS.register("ionization", IonizationEffect::new);

    private ModEffects() {}
}
