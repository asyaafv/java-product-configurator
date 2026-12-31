package configurator;

/** The request itself makes no sense, such as an unknown part. This is not the same as breaking a rule. */
public class InvalidConfigurationException extends RuntimeException {

    public InvalidConfigurationException(String message) {
        super(message);
    }
}
