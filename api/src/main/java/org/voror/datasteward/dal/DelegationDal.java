package org.voror.datasteward.dal;

import org.voror.common.db.SqlExecutor;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Raw-SQL DAL for User Manager delegations: {@code delegation} (a named tree rooted at an organisation) and
 * {@code delegation_relationship} (parent organisation → child organisation, with "may create users" and "may create
 * super users" flags). Port of legacy {@code DelegationDAL}, {@code DelegationRelationshipDAL},
 * {@code RdbmsCoreDelegationRelationshipDal.getDelegatedOrganisations} and {@code DelegationRelationshipLogic}.
 *
 * <p>Rules added here (legacy relied on its UI): an organisation appears at most once in a delegation, a child's parent
 * must already be in the tree (the root or another child), and removing an organisation removes its whole branch, so
 * no relationship is ever left unreachable from the root. A flag change updates the row in place (legacy soft-deleted
 * it and inserted a copy under a new uuid). Deletes stay soft, as legacy. Only organisations are used (parent_type /
 * child_type 0), as the legacy UI only ever wrote those.</p>
 */
public class DelegationDal {

    /** {@code parent_type} / {@code child_type} for an organisation (the only type the legacy UI wrote). */
    public static final int ORGANISATION_TYPE = 0;

    static final String LIVE = ApplicationDal.LIVE;

    public record Delegation(String uuid, String name, String rootOrganisation, String rootOrganisationName,
                             String rootOdsCode, int organisationCount) {
    }

    public record Relationship(String uuid, String delegation, String parentUuid, String childUuid, String childName,
                               String childOdsCode, boolean includeAllChildren, boolean createUsers,
                               boolean createSuperUsers) {
    }

    /** A node of the delegation tree (legacy {@code JsonOrganisationDelegation}); the root has no relationship. */
    public record Node(String organisationId, String name, String odsCode, String relationshipUuid, boolean createUsers,
                       boolean createSuperUsers, List<Node> children) {
    }

    /** An organisation whose users the given one may administer (legacy {@code JsonDelegatedOrganisation}). */
    public record DelegatedOrganisation(String uuid, String name, String odsCode, boolean createUsers,
                                        boolean createSuperUsers, boolean own) {
    }

    private static <T> T read(Tx.Work<T> work) throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            return work.run(new SqlExecutor(c));
        }
    }

    // ------------------------------------------------------------------ delegations

    private static final String DELEGATION_SELECT = "SELECT d.uuid, d.name, d.root_organisation, o.name, o.ods_code,"
            + " (SELECT COUNT(*) FROM delegation_relationship r WHERE r.delegation = d.uuid"
            + " AND (r.is_deleted IS NULL OR r.is_deleted = 0))"
            + " FROM delegation d LEFT JOIN organisation o ON o.uuid = d.root_organisation"
            + " WHERE (d.is_deleted IS NULL OR d.is_deleted = 0)";

    private static Delegation delegation(java.sql.ResultSet rs) throws SQLException {
        return new Delegation(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                rs.getInt(6) + (rs.getString(3) == null ? 0 : 1));
    }

    /**
     * Live delegations; with an organisation, only those it is the root of or appears in (legacy
     * {@code getSelectedDelegations}, whose {@code or … and is_deleted = 0} also returned deleted ones).
     */
    public List<Delegation> getDelegations(String organisationId) throws SQLException {
        if (organisationId == null) {
            return read(sql -> sql.query(DELEGATION_SELECT + " ORDER BY d.name", DelegationDal::delegation));
        }
        return read(sql -> sql.query(DELEGATION_SELECT + " AND (d.root_organisation = ? OR EXISTS (SELECT 1 FROM"
                        + " delegation_relationship r WHERE r.delegation = d.uuid AND (r.is_deleted IS NULL OR r.is_deleted = 0)"
                        + " AND (r.parent_uuid = ? OR r.child_uuid = ?))) ORDER BY d.name",
                DelegationDal::delegation, organisationId, organisationId, organisationId));
    }

    public Optional<Delegation> getDelegation(String uuid) throws SQLException {
        return read(sql -> sql.queryOne(DELEGATION_SELECT + " AND d.uuid = ?", DelegationDal::delegation, uuid));
    }

    public boolean organisationExists(String uuid) throws SQLException {
        return read(sql -> sql.queryOne("SELECT uuid FROM organisation WHERE uuid = ?", rs -> rs.getString(1), uuid).isPresent());
    }

    /** The organisation's name, or the uuid if there is no such organisation. */
    public String organisationName(String uuid) throws SQLException {
        return read(sql -> sql.queryOne("SELECT name FROM organisation WHERE uuid = ?", rs -> rs.getString(1), uuid)).orElse(uuid);
    }

    public String createDelegation(String name, String rootOrganisation) throws SQLException {
        String uuid = UUID.randomUUID().toString();
        Tx.run(sql -> sql.update("INSERT INTO delegation (uuid, name, root_organisation, is_deleted) VALUES (?, ?, ?, 0)",
                uuid, name, rootOrganisation));
        return uuid;
    }

    public boolean updateDelegation(String uuid, String name, String rootOrganisation) throws SQLException {
        return Tx.run(sql -> sql.update("UPDATE delegation SET name = ?, root_organisation = ? WHERE uuid = ? AND " + LIVE,
                name, rootOrganisation, uuid)) > 0;
    }

    /** Soft-deletes the delegation and its relationships (legacy {@code deleteDelegation}). False if it was not there. */
    public boolean deleteDelegation(String uuid) throws SQLException {
        return Tx.run(sql -> {
            if (sql.update("UPDATE delegation SET is_deleted = 1 WHERE uuid = ? AND " + LIVE, uuid) == 0) {
                return false;
            }
            sql.update("UPDATE delegation_relationship SET is_deleted = 1 WHERE delegation = ? AND " + LIVE, uuid);
            return true;
        });
    }

    // ------------------------------------------------------------------ relationships

    private static final String REL_SELECT = "SELECT r.uuid, r.delegation, r.parent_uuid, r.child_uuid, o.name, o.ods_code,"
            + " r.include_all_children, r.create_users, r.create_super_users FROM delegation_relationship r"
            + " LEFT JOIN organisation o ON o.uuid = r.child_uuid WHERE (r.is_deleted IS NULL OR r.is_deleted = 0)";

    private static Relationship relationship(java.sql.ResultSet rs) throws SQLException {
        return new Relationship(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                rs.getString(6), rs.getInt(7) == 1, rs.getInt(8) == 1, rs.getInt(9) == 1);
    }

    public List<Relationship> getRelationships(String delegationUuid) throws SQLException {
        return read(sql -> getRelationships(sql, delegationUuid));
    }

    private static List<Relationship> getRelationships(SqlExecutor sql, String delegationUuid) throws SQLException {
        return sql.query(REL_SELECT + " AND r.delegation = ? ORDER BY o.name", DelegationDal::relationship, delegationUuid);
    }

    public Optional<Relationship> getRelationship(String uuid) throws SQLException {
        return read(sql -> sql.queryOne(REL_SELECT + " AND r.uuid = ?", DelegationDal::relationship, uuid));
    }

    /**
     * Adds {@code child} under {@code parent} in the delegation. Throws IllegalArgumentException (nothing written) if
     * the delegation is unknown, the parent is not in its tree, or the child is the root or already in it.
     */
    public String addRelationship(String delegationUuid, String parentUuid, String childUuid, boolean createUsers,
                                  boolean createSuperUsers) throws SQLException {
        return Tx.run(sql -> {
            Optional<String> root = sql.queryOne("SELECT root_organisation FROM delegation WHERE uuid = ? AND " + LIVE,
                    rs -> rs.getString(1), delegationUuid);
            if (root.isEmpty()) {
                throw new IllegalArgumentException("No delegation " + delegationUuid);
            }
            List<Relationship> rels = getRelationships(sql, delegationUuid);
            boolean parentInTree = parentUuid.equals(root.get()) || rels.stream().anyMatch(r -> r.childUuid().equals(parentUuid));
            if (!parentInTree) {
                throw new IllegalArgumentException("The parent organisation is not in this delegation");
            }
            if (childUuid.equals(root.get()) || rels.stream().anyMatch(r -> r.childUuid().equals(childUuid))) {
                throw new IllegalArgumentException("That organisation is already in this delegation");
            }
            String uuid = UUID.randomUUID().toString();
            sql.update("INSERT INTO delegation_relationship (uuid, delegation, parent_uuid, parent_type, child_uuid, child_type,"
                            + " include_all_children, create_super_users, create_users, is_deleted) VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?, 0)",
                    uuid, delegationUuid, parentUuid, ORGANISATION_TYPE, childUuid, ORGANISATION_TYPE,
                    createSuperUsers ? 1 : 0, createUsers ? 1 : 0);
            return uuid;
        });
    }

    public boolean updateRelationshipFlags(String uuid, boolean createUsers, boolean createSuperUsers) throws SQLException {
        return Tx.run(sql -> sql.update("UPDATE delegation_relationship SET create_users = ?, create_super_users = ?"
                + " WHERE uuid = ? AND " + LIVE, createUsers ? 1 : 0, createSuperUsers ? 1 : 0, uuid)) > 0;
    }

    /** Soft-deletes the relationship and every relationship below its child. Returns the ones removed (empty if none). */
    public List<Relationship> deleteBranch(String uuid) throws SQLException {
        return Tx.run(sql -> {
            Optional<Relationship> top = sql.queryOne(REL_SELECT + " AND r.uuid = ?", DelegationDal::relationship, uuid);
            if (top.isEmpty()) {
                return List.of();
            }
            List<Relationship> all = getRelationships(sql, top.get().delegation());
            List<Relationship> removed = new ArrayList<>();
            List<Relationship> queue = new ArrayList<>(List.of(top.get()));
            while (!queue.isEmpty()) {
                Relationship r = queue.remove(0);
                removed.add(r);
                all.stream().filter(c -> c.parentUuid().equals(r.childUuid())).forEach(queue::add);
            }
            for (Relationship r : removed) {
                sql.update("UPDATE delegation_relationship SET is_deleted = 1 WHERE uuid = ?", r.uuid());
            }
            return removed;
        });
    }

    // ------------------------------------------------------------------ tree and lookups

    /** The delegation's tree from its root (legacy {@code getd3}); empty if the delegation is unknown. */
    public Optional<Node> getTree(String delegationUuid) throws SQLException {
        Optional<Delegation> d = getDelegation(delegationUuid);
        if (d.isEmpty() || d.get().rootOrganisation() == null) {
            return Optional.empty();
        }
        List<Relationship> rels = getRelationships(delegationUuid);
        Map<String, List<Relationship>> byParent = new HashMap<>();
        rels.forEach(r -> byParent.computeIfAbsent(r.parentUuid(), k -> new ArrayList<>()).add(r));
        Delegation del = d.get();
        return Optional.of(new Node(del.rootOrganisation(), nameOr(del.rootOrganisationName(), del.rootOrganisation()),
                del.rootOdsCode(), null, true, true, children(del.rootOrganisation(), byParent, 0)));
    }

    private static List<Node> children(String parent, Map<String, List<Relationship>> byParent, int depth) {
        List<Node> out = new ArrayList<>();
        if (depth > 100) {
            return out; // guards against a cycle in legacy data
        }
        for (Relationship r : byParent.getOrDefault(parent, List.of())) {
            out.add(new Node(r.childUuid(), nameOr(r.childName(), r.childUuid()), r.childOdsCode(), r.uuid(), r.createUsers(),
                    r.createSuperUsers(), children(r.childUuid(), byParent, depth + 1)));
        }
        return out;
    }

    /**
     * The organisation itself, then the organisations delegated to it: the children of its live relationships in live
     * delegations (legacy {@code getDelegatedOrganisations}: direct children only). An organisation delegated in
     * several delegations appears once, with each flag set if any relationship sets it.
     */
    public List<DelegatedOrganisation> getDelegatedOrganisations(String organisationId) throws SQLException {
        return read(sql -> {
            List<DelegatedOrganisation> out = new ArrayList<>();
            Optional<String[]> own = sql.queryOne("SELECT name, ods_code FROM organisation WHERE uuid = ?",
                    rs -> new String[]{rs.getString(1), rs.getString(2)}, organisationId);
            out.add(new DelegatedOrganisation(organisationId, own.map(o -> o[0]).orElse(organisationId),
                    own.map(o -> o[1]).orElse(null), true, true, true));
            Map<String, DelegatedOrganisation> children = new LinkedHashMap<>();
            for (Relationship r : sql.query(REL_SELECT + " AND r.parent_uuid = ? AND EXISTS (SELECT 1 FROM delegation d"
                    + " WHERE d.uuid = r.delegation AND (d.is_deleted IS NULL OR d.is_deleted = 0)) ORDER BY o.name",
                    DelegationDal::relationship, organisationId)) {
                if (r.childUuid().equals(organisationId)) {
                    continue;
                }
                DelegatedOrganisation prev = children.get(r.childUuid());
                children.put(r.childUuid(), new DelegatedOrganisation(r.childUuid(), nameOr(r.childName(), r.childUuid()),
                        r.childOdsCode(), r.createUsers() || (prev != null && prev.createUsers()),
                        r.createSuperUsers() || (prev != null && prev.createSuperUsers()), false));
            }
            out.addAll(children.values());
            return out;
        });
    }

    /**
     * Every organisation in a live delegation (roots, parents and children), by name: the super user's list (legacy
     * {@code getGodModeOrganisations}, which also hard-coded one extra organisation; that is not kept).
     */
    public List<DelegatedOrganisation> getAllDelegatedOrganisations() throws SQLException {
        return read(sql -> sql.query("SELECT o.uuid, o.name, o.ods_code FROM organisation o WHERE o.uuid IN ("
                        + " SELECT d.root_organisation FROM delegation d WHERE (d.is_deleted IS NULL OR d.is_deleted = 0)"
                        + " UNION SELECT r.child_uuid FROM delegation_relationship r JOIN delegation d ON d.uuid = r.delegation"
                        + "  WHERE (r.is_deleted IS NULL OR r.is_deleted = 0) AND (d.is_deleted IS NULL OR d.is_deleted = 0)"
                        + " UNION SELECT r.parent_uuid FROM delegation_relationship r JOIN delegation d ON d.uuid = r.delegation"
                        + "  WHERE (r.is_deleted IS NULL OR r.is_deleted = 0) AND (d.is_deleted IS NULL OR d.is_deleted = 0))"
                        + " ORDER BY o.name",
                rs -> new DelegatedOrganisation(rs.getString(1), rs.getString(2), rs.getString(3), true, true, false)));
    }

    /** Casdoor user ids with a live project assignment at the organisation (the Users page organisation filter). */
    public List<String> userIdsAtOrganisation(String organisationId) throws SQLException {
        return read(sql -> sql.query("SELECT DISTINCT user_id FROM user_project WHERE organisation_id = ?"
                + " AND (is_deleted IS NULL OR is_deleted = 0)", rs -> rs.getString(1), organisationId));
    }

    private static String nameOr(String name, String uuid) {
        return name == null ? uuid : name;
    }
}
