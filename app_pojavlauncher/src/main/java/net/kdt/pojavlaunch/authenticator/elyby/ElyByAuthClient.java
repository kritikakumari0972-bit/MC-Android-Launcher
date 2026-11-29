package net.kdt.pojavlaunch.authenticator.elyby;

import org.json.JSONObject;

import javax.net.ssl.HttpsURLConnection;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Ely.by's documented Minecraft/Yggdrasil authentication endpoint.
 * The password is sent only over HTTPS and is never written to disk or logs.
 */
public final class ElyByAuthClient {
    private static final String AUTHENTICATE_URL = "https://authserver.ely.by/auth/authenticate";

    private ElyByAuthClient() {}

    public static LoginResult authenticate(String username, String password,
                                           String twoFactorCode, String clientToken) throws IOException {
        if (username == null || username.trim().isEmpty()) throw new IOException("Enter your Ely.by email or username.");
        if (password == null || password.isEmpty()) throw new IOException("Enter your Ely.by password.");
        if (clientToken == null || clientToken.isEmpty()) clientToken = UUID.randomUUID().toString();

        JSONObject request = new JSONObject();
        try {
            request.put("username", username.trim());
            request.put("password", twoFactorCode == null || twoFactorCode.trim().isEmpty()
                    ? password : password + ":" + twoFactorCode.trim());
            request.put("clientToken", clientToken);
            request.put("requestUser", true);
        } catch (org.json.JSONException error) {
            throw new IOException("Could not prepare the Ely.by sign-in request.", error);
        }

        JSONObject response = post(AUTHENTICATE_URL, request);
        JSONObject profile = response.optJSONObject("selectedProfile");
        if (profile == null) throw new IOException("Ely.by did not return a selected Minecraft profile.");

        String accessToken = response.optString("accessToken", "");
        String selectedName = profile.optString("name", "");
        String selectedId = profile.optString("id", "");
        if (accessToken.isEmpty() || selectedName.isEmpty() || selectedId.isEmpty()) {
            throw new IOException("Ely.by returned an incomplete account response.");
        }

        String returnedClientToken = response.optString("clientToken", clientToken);
        return new LoginResult(selectedName, selectedId, accessToken, returnedClientToken);
    }


    /**
     * Refreshes a saved Ely.by session without asking for or storing the password.
     * Ely.by's /auth/refresh endpoint accepts the current accessToken and clientToken.
     */
    public static LoginResult refresh(String accessToken, String clientToken) throws IOException {
        if (accessToken == null || accessToken.isEmpty() || "0".equals(accessToken)) {
            throw new IOException("The saved Ely.by session token is missing. Sign in again.");
        }
        if (clientToken == null || clientToken.isEmpty() || "0".equals(clientToken)) {
            throw new IOException("The saved Ely.by client token is missing. Sign in again.");
        }

        JSONObject request = new JSONObject();
        try {
            request.put("accessToken", accessToken);
            request.put("clientToken", clientToken);
            request.put("requestUser", true);
        } catch (org.json.JSONException error) {
            throw new IOException("Could not prepare the Ely.by session refresh.", error);
        }

        JSONObject response = post("https://authserver.ely.by/auth/refresh", request);
        JSONObject profile = response.optJSONObject("selectedProfile");
        if (profile == null) throw new IOException("Ely.by did not return a profile during session refresh.");

        String renewedToken = response.optString("accessToken", "");
        String selectedName = profile.optString("name", "");
        String selectedId = profile.optString("id", "");
        if (renewedToken.isEmpty() || selectedName.isEmpty() || selectedId.isEmpty()) {
            throw new IOException("Ely.by returned an incomplete refreshed session.");
        }

        return new LoginResult(selectedName, selectedId, renewedToken,
                response.optString("clientToken", clientToken));
    }

    private static JSONObject post(String endpoint, JSONObject body) throws IOException {
        HttpsURLConnection connection = null;
        try {
            connection = (HttpsURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setDoOutput(true);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(payload.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(payload);
            }

            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String text = readLimited(stream, 65536);
            JSONObject response;
            try {
                response = text.isEmpty() ? new JSONObject() : new JSONObject(text);
            } catch (org.json.JSONException error) {
                throw new IOException("Ely.by returned an unreadable response (HTTP " + status + ").");
            }

            if (status != 200) {
                String message = response.optString("errorMessage",
                        response.optString("error", "HTTP " + status));
                if (message.toLowerCase(java.util.Locale.ROOT).contains("two factor")) {
                    throw new IOException("This Ely.by account uses two-factor authentication. Enter its current 2FA code and try again.");
                }
                throw new IOException(message);
            }
            return response;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String readLimited(InputStream input, int limit) throws IOException {
        if (input == null) return "";
        try (InputStream stream = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int total = 0;
            int read;
            while ((read = stream.read(buffer)) != -1) {
                total += read;
                if (total > limit) throw new IOException("Ely.by response exceeded the size limit.");
                output.write(buffer, 0, read);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    public static final class LoginResult {
        public final String username;
        public final String profileId;
        public final String accessToken;
        public final String clientToken;

        LoginResult(String username, String profileId, String accessToken, String clientToken) {
            this.username = username;
            this.profileId = profileId;
            this.accessToken = accessToken;
            this.clientToken = clientToken;
        }
    }
}
