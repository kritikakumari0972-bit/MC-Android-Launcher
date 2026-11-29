package net.kdt.pojavlaunch.authenticator.local;

import org.junit.Test;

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
}
