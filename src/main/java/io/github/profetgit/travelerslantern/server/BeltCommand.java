package io.github.profetgit.travelerslantern.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import io.github.profetgit.travelerslantern.TravelersLantern;
import io.github.profetgit.travelerslantern.BeltAccessory;
import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.Unlit;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * /travelerslantern hangs a lantern on your belt or takes it off (what the key does; it also works from a client without
 * the mod). /travelerslantern light [true|false] (operators) turns the light shown to players without the mod on or off.
 * /travelerslantern free [true|false] (operators) gives everyone a lantern without an item, or stops doing so.
 * /travelerslantern slot exists only where the lantern goes in an accessory slot, /travelerslantern unlocked only while
 * everyone gets a lantern: the mod's client reads both from the command tree.
 * /travelerslantern flame puts your belt lantern out or lights it.
 * /travelerslantern client smooth|blocks is sent by the mod's client: whether it draws the lanterns' light itself.
 */
public final class BeltCommand {
    private BeltCommand() {
    }

    //? if >=26.4 {
    /*// a command's requirement must be a permission check from 26.4 on: this one asks the config instead of the player
    private static final class WhileFree implements net.minecraft.server.permissions.PermissionCheck {
        @Override
        public boolean check(net.minecraft.server.permissions.PermissionSet source) {
            return Config.get().freeLantern;
        }

        @Override
        public com.mojang.serialization.MapCodec<WhileFree> codec() {
            return com.mojang.serialization.MapCodec.unit(this);
        }
    }
    *///?}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        if (BeltAccessory.get() != null) {
            d.register(Commands.literal(TravelersLantern.COMMAND).then(Commands.literal(TravelersLantern.SLOT_COMMAND).executes(ctx -> {
                ctx.getSource().sendSuccess(() -> Component.translatableWithFallback(TravelersLantern.MOD_ID + ".slot_hint",
                    "Wear your lantern in the Curios belt slot"), false);
                return 1;
            })));
        }
        if (Unlit.SUPPORTED) {
            d.register(Commands.literal(TravelersLantern.COMMAND).then(Commands.literal(TravelersLantern.FLAME_COMMAND)
                .executes(ctx -> Belt.toggleFlame(ctx.getSource().getPlayerOrException()))));
        }
        d.register(Commands.literal(TravelersLantern.COMMAND)
            .executes(ctx -> Belt.toggle(ctx.getSource().getPlayerOrException()))
            .then(Commands.literal("light").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal("Traveler's Lantern light is " + (Config.get().light ? "on" : "off")
                        + ": " + Lights.status()), false);
                    return Config.get().light ? 1 : 0;
                })
                .then(Commands.argument("on", BoolArgumentType.bool()).executes(ctx -> {
                    boolean on = BoolArgumentType.getBool(ctx, "on");
                    Config.get().light = on;
                    Config.save();
                    ctx.getSource().sendSuccess(() -> Component.literal("Traveler's Lantern light turned " + (on ? "on" : "off")), true);
                    return 1;
                })))
            .then(Commands.literal("free").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal("Traveler's Lantern free lantern is " + (Config.get().freeLantern ? "on" : "off")), false);
                    return Config.get().freeLantern ? 1 : 0;
                })
                .then(Commands.argument("on", BoolArgumentType.bool()).executes(ctx -> {
                    boolean on = BoolArgumentType.getBool(ctx, "on");
                    if (on && !Config.get().freeLantern) FreeLantern.offerAgain();
                    Config.get().freeLantern = on;
                    Config.save();
                    ctx.getSource().sendSuccess(() -> Component.literal("Traveler's Lantern free lantern turned " + (on ? "on" : "off")), true);
                    return 1;
                })))
            //? if >=26.4 {
            /*.then(Commands.literal(TravelersLantern.FREE_COMMAND).requires(new net.minecraft.server.permissions.PermissionProviderCheck<>(new WhileFree())).executes(ctx -> {
            *///?} else {
            .then(Commands.literal(TravelersLantern.FREE_COMMAND).requires(source -> Config.get().freeLantern).executes(ctx -> {
            //?}
                ctx.getSource().sendSuccess(() -> Component.literal("Everyone has a belt lantern here"), false);
                return 1;
            }))
            .then(Commands.literal("client")
                .then(Commands.literal("smooth").executes(ctx -> {
                    Lights.setSmooth(ctx.getSource().getPlayerOrException(), true);
                    Belt.hello(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("blocks").executes(ctx -> {
                    Lights.setSmooth(ctx.getSource().getPlayerOrException(), false);
                    Belt.hello(ctx.getSource().getPlayerOrException());
                    return 1;
                }))));
    }
}
