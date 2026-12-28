package cir.dailyshop.client;

import cir.dailyshop.CardEditing;
import net.minecraft.resources.ResourceLocation;

/** Holds only the current preview. Opening the screen is the only source of new choices. */
final class CardSelection {
    private final CardEditing.Open request;
    private boolean replacing;
    private int sourceIndex, option;
    private int adjustment = -1;

    CardSelection(CardEditing.Open request) {
        this.request = request;
    }

    int sourceIndex() { return sourceIndex; }
    int sourceCount() { return request.rolls().size(); }
    private CardEditing.Roll roll() { return request.rolls().get(sourceIndex); }
    ResourceLocation source() { return roll().source(); }
    int option() { return option; }
    int alternatives() { return roll().alternatives().size(); }
    boolean replacing() { return replacing; }

    void selectSource(int delta) {
        sourceIndex = Math.floorMod(sourceIndex + delta, sourceCount());
        if (alternatives() == 0) replacing = false;
        reset();
    }

    void setReplacing(boolean value) {
        if (replacing == value || (value && alternatives() == 0)) return;
        replacing = value;
        reset();
    }

    private void reset() {
        adjustment = -1;
        option = 0;
    }

    void adjust(int value) {
        if (!replacing && value >= -1 && value <= 100) adjustment = value;
    }

    void cycle() {
        if (replacing) option = (option + 1) % (alternatives() + 1);
    }

    private CardEditing.Choice candidate() { return roll().alternatives().get(option - 1); }
    ResourceLocation target() { return option == 0 ? source() : candidate().target(); }
    int percent() { return option == 0 ? adjustment : candidate().percent(); }

    CardEditing.Commit edit() {
        return new CardEditing.Commit(request.id(), source(), target(), replacing ? -1 : adjustment);
    }
}
