package full.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Persist GCM server address so laptops on the LAN can reopen the client without retyping IP.
 */
public final class ServerPrefs {

    private static final String FILENAME = ".gcm-connection.properties";
    private static final String KEY_HOST = "server.host";
    private static final String KEY_PORT = "server.port";

    private ServerPrefs() {}

    public static Path prefsFile() {
        return Path.of(System.getProperty("user.home"), FILENAME);
    }

    /** @return host, port (55556 default) — never null host */
    public static String[] loadDefaults() {
        Properties p = new Properties();
        Path f = prefsFile();
        try (InputStream in = Files.newInputStream(f)) {
            p.load(in);
        } catch (IOException ignored) {
            return new String[]{"localhost", "55556"};
        }
        String h = p.getProperty(KEY_HOST, "localhost").trim();
        if (h.isEmpty()) h = "localhost";
        String portStr = p.getProperty(KEY_PORT, "55556").trim();
        return new String[]{h, portStr};
    }

    public static void save(String host, String portRaw) throws IOException {
        Properties p = new Properties();
        p.setProperty(KEY_HOST, host != null ? host.trim() : "localhost");
        p.setProperty(KEY_PORT, portRaw != null && !portRaw.isBlank() ? portRaw.trim() : "55556");
        Path f = prefsFile();
        Path parent = f.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (OutputStream out = Files.newOutputStream(f)) {
            p.store(out, "GCM server connection");
        }
    }
}
