package cir.dailyshop;

import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

/** Apotheosis 8.9.0, including the CIR KubeJS overrides. Used only before gems are bound. */
final class GemCatalog {
    private record Entry(String id, Purity minimum, String requiredMod) {}

    private static final Entry[] GEMS = {
        new Entry("apotheosis:core/ballast", Purity.CRACKED, null),
        new Entry("apotheosis:core/brawlers", Purity.CRACKED, null),
        new Entry("apotheosis:core/breach", Purity.CRACKED, null),
        new Entry("apotheosis:core/combatant", Purity.CRACKED, null),
        new Entry("apotheosis:core/guardian", Purity.CRACKED, null),
        new Entry("apotheosis:core/lightning", Purity.CRACKED, null),
        new Entry("apotheosis:core/lunar", Purity.CRACKED, null),
        new Entry("apotheosis:core/samurai", Purity.CRACKED, null),
        new Entry("apotheosis:core/slipstream", Purity.CRACKED, null),
        new Entry("apotheosis:core/solar", Purity.CRACKED, null),
        new Entry("apotheosis:core/splendor", Purity.CRACKED, null),
        new Entry("apotheosis:core/tyrannical", Purity.CRACKED, null),
        new Entry("apotheosis:core/warlord", Purity.CRACKED, null),
        new Entry("apotheosis:overworld/earth", Purity.FLAWED, null),
        new Entry("apotheosis:overworld/royalty", Purity.FLAWED, null),
        new Entry("apotheosis:overworld/verdant_ruin", Purity.FLAWED, null),
        new Entry("apotheosis:the_end/endersurge", Purity.FLAWLESS, null),
        new Entry("apotheosis:the_end/mageslayer", Purity.NORMAL, null),
        new Entry("apotheosis:the_nether/blood_lord", Purity.FLAWED, null),
        new Entry("apotheosis:the_nether/inferno", Purity.FLAWED, "apothic_enchanting"),
        new Entry("apotheosis:the_nether/molten_breach", Purity.FLAWED, null),
        new Entry("apotheosis:twilight/forest", Purity.FLAWED, "twilightforest"),
        new Entry("apotheosis:twilight/queen", Purity.FLAWED, "twilightforest")
    };

    static void forEach(Purity purity, Consumer<ResourceLocation> output) {
        for (Entry gem : GEMS) {
            if (purity.isAtLeast(gem.minimum) &&
                    (gem.requiredMod == null || ModList.get().isLoaded(gem.requiredMod))) {
                output.accept(ResourceLocation.parse(gem.id));
            }
        }
    }
}
