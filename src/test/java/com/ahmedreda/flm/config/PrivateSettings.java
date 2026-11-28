package com.ahmedreda.flm.config;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Properties;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Optional local account bundle. Both files stay outside Git and are delivered privately.
 * Possession of BOTH files grants account access; encryption does not hide it from the recipient.
 */
public final class PrivateSettings {
    public static final Path FOLDER = Path.of(".flm-private");
    private static final String DATA_FILE = "settings.enc";
    private static final String KEY_FILE = "settings.key";
    private static final byte[] VERSION = {'F', 'L', 'M', '1'};
    private static final int NONCE_BYTES = 12;
    private static final int KEY_BYTES = 32;

    /** Utility class: use its static load method or creation command. */
    private PrivateSettings() {}

    /** Read and decrypt the local bundle; absent folders mean environment-only setup. */
    public static Properties load(Path folder) {
        if (!Files.exists(folder)) {
            return new Properties();
        }
        Path dataFile = folder.resolve(DATA_FILE);
        Path keyFile = folder.resolve(KEY_FILE);
        if (!Files.isRegularFile(dataFile) || !Files.isRegularFile(keyFile)) {
            throw new AssertionError("PRIVATE_SETTINGS_INCOMPLETE_COPY_BOTH_FILES_TO_PROJECT_ROOT");
        }
        byte[] key = null;
        byte[] plain = null;
        try {
            // These are small configuration files, not arbitrary input streams.
            if (Files.size(keyFile) != KEY_BYTES || Files.size(dataFile) > 16_384) {
                throw new GeneralSecurityException();
            }
            key = Files.readAllBytes(keyFile);
            ByteBuffer packet = ByteBuffer.wrap(Files.readAllBytes(dataFile));
            if (packet.remaining() < VERSION.length + NONCE_BYTES + 16) {
                throw new GeneralSecurityException();
            }
            byte[] version = new byte[VERSION.length];
            byte[] nonce = new byte[NONCE_BYTES];
            packet.get(version).get(nonce);
            if (!Arrays.equals(version, VERSION)) {
                throw new GeneralSecurityException();
            }
            byte[] encrypted = new byte[packet.remaining()];
            packet.get(encrypted);
            plain = cipher(Cipher.DECRYPT_MODE, key, nonce).doFinal(encrypted);
            Properties settings = new Properties();
            settings.load(new InputStreamReader(new ByteArrayInputStream(plain), StandardCharsets.UTF_8));
            requireAccount(settings);
            return settings;
        } catch (IOException | GeneralSecurityException | IllegalArgumentException error) {
            // Never attach the original error, input bytes or decrypted values to a report.
            throw new AssertionError("PRIVATE_SETTINGS_UNREADABLE_USE_THE_MATCHING_UNMODIFIED_FILES");
        } finally {
            if (key != null) Arrays.fill(key, (byte) 0);
            if (plain != null) Arrays.fill(plain, (byte) 0);
        }
    }

    /** Create a private bundle from process settings; never accept credentials in command arguments. */
    public static void main(String[] args) {
        if (args.length != 2 || !args[0].equals("create")) {
            throw new AssertionError("USE_CREATE_PRIVATE_SETTINGS_SCRIPT");
        }
        Properties settings = new Properties();
        for (String name : new String[] {"FLM_EMAIL", "FLM_PASSWORD", "FLM_RECIPE_URL", "FLM_RECIPE_NAME"}) {
            String value = System.getenv(name);
            if (value != null) settings.setProperty(name, value);
        }
        requireAccount(settings);
        settings.setProperty("FLM_RUN_AUTH", "true");
        settings.setProperty("FLM_HEADLESS", "false");
        Path folder = Path.of(args[1]);
        Path keyFile = folder.resolve(KEY_FILE);
        Path dataFile = folder.resolve(DATA_FILE);
        if (Files.exists(keyFile) || Files.exists(dataFile)) {
            throw new AssertionError("PRIVATE_SETTINGS_ALREADY_EXIST_NOT_OVERWRITTEN");
        }
        byte[] key = new byte[KEY_BYTES];
        byte[] nonce = new byte[NONCE_BYTES];
        byte[] plain = null;
        boolean keyCreated = false;
        try {
            // A fresh key and nonce are generated for every new bundle.
            SecureRandom random = new SecureRandom();
            random.nextBytes(key);
            random.nextBytes(nonce);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (OutputStreamWriter writer = new OutputStreamWriter(bytes, StandardCharsets.UTF_8)) {
                settings.store(writer, "Private test account; never commit this bundle or its key.");
            }
            plain = bytes.toByteArray();
            byte[] encrypted = cipher(Cipher.ENCRYPT_MODE, key, nonce).doFinal(plain);
            byte[] packet = ByteBuffer.allocate(VERSION.length + NONCE_BYTES + encrypted.length)
                .put(VERSION).put(nonce).put(encrypted).array();
            Files.createDirectories(folder);
            Files.write(keyFile, key, StandardOpenOption.CREATE_NEW);
            keyCreated = true;
            Files.write(dataFile, packet, StandardOpenOption.CREATE_NEW);
            System.out.println("Private bundle created. Deliver both files privately; never upload them to GitHub.");
        } catch (IOException | GeneralSecurityException error) {
            if (keyCreated) {
                try { Files.deleteIfExists(keyFile); } catch (IOException ignored) { /* Creation failed. */ }
            }
            throw new AssertionError("PRIVATE_SETTINGS_CREATION_FAILED");
        } finally {
            Arrays.fill(key, (byte) 0);
            if (plain != null) Arrays.fill(plain, (byte) 0);
        }
    }

    /** Require email, password and recipe URL before using or creating a bundle. */
    private static void requireAccount(Properties settings) {
        for (String name : new String[] {"FLM_EMAIL", "FLM_PASSWORD", "FLM_RECIPE_URL"}) {
            if (settings.getProperty(name, "").isBlank()) {
                throw new AssertionError("PRIVATE_ACCOUNT_EMAIL_PASSWORD_AND_RECIPE_URL_REQUIRED");
            }
        }
    }

    /** Prepare AES-GCM with the supplied key, nonce and file-version header. */
    private static Cipher cipher(int mode, byte[] key, byte[] nonce) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        cipher.updateAAD(VERSION);
        return cipher;
    }
}
