package net.kdt.pojavlaunch.authenticator.elyby;

import net.kdt.pojavlaunch.Tools;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Downloads the official authlib-injector release and verifies GitHub's SHA-256 digest. */
public final class AuthlibInjectorManager {
    private static final String RELEASE_API =
            "https://api.github.com/repos/yushijinhun/authlib-injector/releases/latest";
    private static final long MAX_JAR_BYTES = 10L * 1024L * 1024L;

    private AuthlibInjectorManager() {}

    public static File getInstalledFile() {
        return new File(Tools.DIR_DATA, "authlib-injector.jar");
    }

    public static boolean isInstalledAndVerified() {
        File jar = getInstalledFile();
        File digestFile = new File(Tools.DIR_DATA, "authlib-injector.sha256");
        if (!jar.isFile() || !digestFile.isFile()) return false;
        try {
            String expected = readText(new FileInputStream(digestFile), 128).trim();
            return expected.matches("[0-9a-f]{64}") && expected.equals(sha256(jar));
        } catch (IOException error) {
            return false;
        }
    }

    public static synchronized File ensureInstalled() throws IOException {
        File destination = getInstalledFile();
        File parent = destination.getParentFile();
        if (parent == null || (!parent.exists() && !parent.mkdirs())) {
            throw new IOException("Cannot create private launcher storage for Ely.by support.");
        }

        JSONObject release = getJson(RELEASE_API);
        JSONArray assets = release.optJSONArray("assets");
        if (assets == null) throw new IOException("The official authlib-injector release has no assets.");

        String downloadUrl = null;
        String expectedDigest = null;
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset == null) continue;
            String name = asset.optString("name", "");
            if (name.startsWith("authlib-injector-") && name.endsWith(".jar")) {
                downloadUrl = asset.optString("browser_download_url", "");
                String digest = asset.optString("digest", "");
                if (digest.startsWith("sha256:")) expectedDigest = digest.substring(7).toLowerCase(java.util.Locale.ROOT);
                break;
            }
        }

        if (downloadUrl == null || !downloadUrl.startsWith(
                "https://github.com/yushijinhun/authlib-injector/releases/download/")) {
            throw new IOException("Could not locate an official authlib-injector release download.");
        }
        if (expectedDigest == null || !expectedDigest.matches("[0-9a-f]{64}")) {
            throw new IOException("The official release did not publish a usable SHA-256 digest.");
        }

        if (destination.isFile() && expectedDigest.equals(sha256(destination))) {
            writeDigest(expectedDigest);
            return destination;
        }

        File temporary = new File(parent, "authlib-injector.jar.part");
        if (temporary.exists() && !temporary.delete()) {
            throw new IOException("Cannot clear the old partial authlib-injector download.");
        }
        try {
            download(downloadUrl, temporary);
            String actualDigest = sha256(temporary);
            if (!expectedDigest.equals(actualDigest)) {
                throw new IOException("authlib-injector checksum did not match the official release metadata.");
            }
            if (destination.exists() && !destination.delete()) {
                throw new IOException("Cannot replace the old authlib-injector file.");
            }
            if (!temporary.renameTo(destination)) {
                throw new IOException("Cannot install the verified authlib-injector file.");
            }
            writeDigest(expectedDigest);
            return destination;
        } catch (IOException error) {
            temporary.delete();
            throw error;
        }
    }

    private static JSONObject getJson(String address) throws IOException {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(18000);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "NovaCraft-Android");
            String text = readText(connection.getInputStream(), 1024 * 1024);
            try {
                return new JSONObject(text);
            } catch (org.json.JSONException error) {
                throw new IOException("The official release metadata was not valid JSON.", error);
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static void download(String address, File destination) throws IOException {
        HttpURLConnection connection = null;
        long total = 0;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(30000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "NovaCraft-Android");
            try (InputStream input = new BufferedInputStream(connection.getInputStream());
                 FileOutputStream file = new FileOutputStream(destination);
                 BufferedOutputStream output = new BufferedOutputStream(file)) {
                byte[] buffer = new byte[16384];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    total += read;
                    if (total > MAX_JAR_BYTES) throw new IOException("authlib-injector download exceeded the size limit.");
                    output.write(buffer, 0, read);
                }
                output.flush();
                file.getFD().sync();
            }
            if (total == 0) throw new IOException("The authlib-injector download was empty.");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String readText(InputStream input, int limit) throws IOException {
        if (input == null) throw new IOException("No data was returned by the release service.");
        try (InputStream stream = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = stream.read(buffer)) != -1) {
                total += read;
                if (total > limit) throw new IOException("Release metadata exceeded the size limit.");
                output.write(buffer, 0, read);
            }
            return new String(output.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    private static String sha256(File file) throws IOException {
        final MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException error) {
            throw new IOException("SHA-256 is unavailable.", error);
        }
        byte[] buffer = new byte[16384];
        try (InputStream input = new BufferedInputStream(new FileInputStream(file))) {
            int read;
            while ((read = input.read(buffer)) != -1) digest.update(buffer, 0, read);
        }
        StringBuilder output = new StringBuilder(64);
        for (byte value : digest.digest()) output.append(String.format(java.util.Locale.ROOT, "%02x", value & 255));
        return output.toString();
    }

    private static void writeDigest(String digest) throws IOException {
        File file = new File(Tools.DIR_DATA, "authlib-injector.sha256");
        try (FileOutputStream output = new FileOutputStream(file, false)) {
            output.write(digest.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            output.write('\n');
            output.getFD().sync();
        }
    }
}
