package configurator;

/** The server being sold. Its base price covers the empty chassis. */
public record Product(String id, String name, long basePriceCents) {
}
