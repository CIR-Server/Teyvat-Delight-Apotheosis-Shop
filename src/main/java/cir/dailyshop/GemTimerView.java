package cir.dailyshop;

/** The extra container data slot transmits whole seconds, a lock sentinel, or zero. */
public interface GemTimerView {
    String OFFER = "cir_apotheosis_gem";
    int SEEN = 215;
    int LOCKED = 601;
    int cir$gemSeconds();
}
