package net.kdt.pojavlaunch.authenticator.local;

import net.kdt.pojavlaunch.value.MinecraftAccount;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Pattern;

/** Creates standards-compatible offline identities without pretending they are online accounts. */
public final class OfflineAccountFactory {
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_]{3,16}$");

    private OfflineAccountFactory() {}

    public static boolean isValidUsername(String username) {
        return username != null && USERNAME.matcher(username).matches();
    }

    public static MinecraftAccount create(String username) {
        if (!isValidUsername(username)) throw new IllegalArgumentException("Use 3–16 letters, numbers, or underscores.");
        MinecraftAccount account = new MinecraftAccount();
        account.username = username;
        account.accessToken = "0";
        account.clientToken = UUID.randomUUID().toString();
        UUID offlineUuid = UUID.nameUUIDFromBytes(
                ("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8));
        account.profileId = offlineUuid.toString();
        account.isMicrosoft = false;
        account.isElyBy = false;
        account.msaRefreshToken = "0";
        return account;
    }
}
