package com.cyberleek.frontend.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.prefs.Preferences;

public final class StripeConfig {
    private static final String PREF_KEY = "stripe_secret_key";
    private static final String SYS_PROP = "tickethub.stripe.secretKey";
    private static final String ENV_VAR = "STRIPE_SECRET_KEY";
    private static final Path LOCAL_PROPERTIES = Path.of("stripe.properties");

    private StripeConfig() {}

    public static String getSecretKey() {
        String prop = System.getProperty(SYS_PROP);
        if (isValidSecretKey(prop)) {
            return prop.trim();
        }
        String env = System.getenv(ENV_VAR);
        if (isValidSecretKey(env)) {
            return env.trim();
        }
        if (Files.isRegularFile(LOCAL_PROPERTIES)) {
            Properties props = new Properties();
            try (InputStream in = Files.newInputStream(LOCAL_PROPERTIES)) {
                props.load(in);
                String fromFile = props.getProperty("stripe.secretKey");
                if (isValidSecretKey(fromFile)) {
                    return fromFile.trim();
                }
            } catch (IOException ignored) {
            }
        }
        String saved = Preferences.userNodeForPackage(StripeConfig.class).get(PREF_KEY, null);
        if (isValidSecretKey(saved)) {
            return saved.trim();
        }
        return null;
    }

    public static void saveSecretKey(String secretKey) {
        if (!isValidSecretKey(secretKey)) {
            throw new IllegalArgumentException("La clave secreta debe comenzar con sk_test_");
        }
        String trimmed = secretKey.trim();
        Preferences.userNodeForPackage(StripeConfig.class).put(PREF_KEY, trimmed);
    }

    public static boolean isValidSecretKey(String key) {
        if (key == null) return false;
        String t = key.trim();
        return t.startsWith("sk_test_") && t.length() > 16;
    }
}
