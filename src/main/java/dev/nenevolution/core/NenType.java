package dev.nenevolution.core;

/** The six Nen categories. */
public enum NenType {
    ENHANCEMENT, TRANSMUTATION, EMISSION, CONJURATION, MANIPULATION, SPECIALIZATION;

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
