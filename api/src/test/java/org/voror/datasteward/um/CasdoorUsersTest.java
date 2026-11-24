package org.voror.datasteward.um;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** {@link CasdoorUsers} against an in-memory Casdoor ({@link CasdoorStub}). */
class CasdoorUsersTest {

    private CasdoorStub casdoor;
    private CasdoorUsers client;

    @BeforeEach
    void setUp() throws Exception {
        casdoor = new CasdoorStub();
        client = new CasdoorUsers(casdoor.settings());
    }

    @AfterEach
    void tearDown() {
        casdoor.close();
    }

    @Test
    void listsUsersInBothResponseShapes() throws Exception {
        casdoor.addUser("alice", "Alice A", "11111111-1111-1111-1111-111111111111");
        casdoor.addUser("bob", "Bob B", null);
        assertEquals(2, client.list().size());
        casdoor.bareList = true;
        assertEquals(List.of("alice", "bob"), client.list().stream().map(u -> u.path("name").asText()).toList());
        assertTrue(casdoor.requests.get(0).contains("owner=vhp"));
    }

    @Test
    void getAddUpdateAndSetPassword() throws Exception {
        assertTrue(client.get("nobody").isEmpty());

        ObjectNode u = new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode();
        u.put("name", "carol");
        u.put("password", "Secret-123");
        client.add(u);
        assertEquals("vhp", casdoor.users.get("carol").path("owner").asText(), "owner is the configured organisation");
        assertEquals("Secret-123", casdoor.passwords.get("carol"));

        ObjectNode stored = client.get("carol").orElseThrow();
        stored.put("displayName", "Carol C");
        stored.put("avatar", "changed-but-not-an-edited-column");
        client.update("carol", stored);
        assertEquals("Carol C", casdoor.users.get("carol").path("displayName").asText());
        assertFalse(casdoor.users.get("carol").has("avatar") && casdoor.users.get("carol").path("avatar").asText().startsWith("changed"),
                "only the edited columns are sent to be updated");
        assertTrue(casdoor.requests.stream().anyMatch(r -> r.contains("/api/update-user") && r.contains("columns=")));

        client.setPassword("carol", "Another-456");
        assertEquals("Another-456", casdoor.passwords.get("carol"));
    }

    @Test
    void errorsBecomeExceptionsWithoutTheSecret() {
        casdoor.failNext = "user already exists";
        CasdoorUsers.CasdoorException e = assertThrows(CasdoorUsers.CasdoorException.class, () -> client.list());
        assertTrue(e.getMessage().contains("user already exists"));
        assertFalse(e.getMessage().contains(CasdoorStub.CLIENT_SECRET));

        CasdoorUsers wrongSecret = new CasdoorUsers(new UmSettings(casdoor.endpoint(), CasdoorStub.ORG, CasdoorStub.CLIENT_ID,
                "wrong", "eds-dsa-manager", 300));
        assertThrows(CasdoorUsers.CasdoorException.class, wrongSecret::list);

        CasdoorUsers unconfigured = new CasdoorUsers(new UmSettings("", "", "", "", "a", 1));
        assertThrows(CasdoorUsers.CasdoorException.class, unconfigured::list);
        assertFalse(casdoor.settings().toString().contains(CasdoorStub.CLIENT_SECRET), "settings never print the secret");
    }
}
