package net.kdt.pojavlaunch.authenticator.local;

import net.kdt.pojavlaunch.value.MinecraftAccount;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class OfflineAccountFactoryTest {
    @Test
    public void acceptsOnlyMinecraftStyleNames() {
        assertTrue(OfflineAccountFactory.isValidUsername("Nova_Player"));
        assertTrue(OfflineAccountFactory.isValidUsername("Alex123"));
        assertFalse(OfflineAccountFactory.isValidUsername("ab"));
        assertFalse(OfflineAccountFactory.isValidUsername("a player"));
        assertFalse(OfflineAccountFactory.isValidUsername("name.with.dot"));
        assertFalse(OfflineAccountFactory.isValidUsername("this_name_is_way_too_long"));
        assertFalse(OfflineAccountFactory.isValidUsername(null));
    }

    @Test
    public void createsStableOfflineIdentityWithoutOnlineCredentials() {
        MinecraftAccount first = OfflineAccountFactory.create("Alex123");
        MinecraftAccount second = OfflineAccountFactory.create("Alex123");

        assertTrue(first.isLocal());
        assertEquals("0", first.accessToken);
        assertFalse(first.isMicrosoft);
        assertFalse(first.isElyBy);
        assertEquals(first.profileId, second.profileId);
    }

    @Test
    public void onlineProviderFlagsAreNeverMisclassifiedAsOffline() {
        MinecraftAccount account = new MinecraftAccount();
        account.username = "NovaPlayer";
        account.accessToken = "0";

        account.isElyBy = true;
        assertFalse(account.isLocal());

        account.isElyBy = false;
        account.isMicrosoft = true;
        assertFalse(account.isLocal());
    }

    @Test
    public void demoProfilesAreNotLocalOfflineProfiles() {
        MinecraftAccount account = new MinecraftAccount();
        account.username = "Demo.Player";
        account.accessToken = "0";
        assertFalse(account.isLocal());
    }
}
