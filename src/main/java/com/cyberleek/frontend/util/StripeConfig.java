package com.cyberleek.frontend.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.prefs.Preferences;

public final class StripeConfig {
    private static final String PREF_KEY = "stripe_publishable_key";
    private static final String SYS_PROP = "tickethub.stripe.publishableKey";
    private static final String ENV_VAR = "STRIPE_PUBLISHABLE_KEY";
    private static final Path LOCAL_PROPERTIES = Path.of("stripe.properties");

    private StripeConfig() {}

    public static String getPublishableKey() {
        String prop = System.getProperty(SYS_PROP);
        if (isValidPublishableKey(prop)) {
            return prop.trim();
        }
        String env = System.getenv(ENV_VAR);
        if (isValidPublishableKey(env)) {
            return env.trim();
        }
        if (Files.isRegularFile(LOCAL_PROPERTIES)) {
            Properties props = new Properties();
            try (InputStream in = Files.newInputStream(LOCAL_PROPERTIES)) {
                props.load(in);
                String fromFile = props.getProperty("stripe.publishableKey");
                if (isValidPublishableKey(fromFile)) {
                    return fromFile.trim();
                }
            } catch (IOException ignored) {
            }
        }
        String saved = Preferences.userNodeForPackage(StripeConfig.class).get(PREF_KEY, null);
        if (isValidPublishableKey(saved)) {
            return saved.trim();
        }
        return null;
    }

    public static void savePublishableKey(String publishableKey) {
        if (!isValidPublishableKey(publishableKey)) {
            throw new IllegalArgumentException("La clave pública debe comenzar con pk_test_");
        }
        String trimmed = publishableKey.trim();
        Preferences.userNodeForPackage(StripeConfig.class).put(PREF_KEY, trimmed);
    }

    public static boolean isValidPublishableKey(String key) {
        if (key == null) return false;
        String t = key.trim();
        return t.startsWith("pk_test_") && t.length() > 16;
    }
}
