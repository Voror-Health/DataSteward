# vhp-datasteward

Merged **Data Sharing Manager (DSM)** + **User Manager (UM)** service for VHP.

- **Runtime:** Java 21
- **App server:** Tomcat 11 (Jakarta EE 10, `jakarta.*`)
- **Auth:** Casdoor (via `casdoor-tomcat-valve` + `org.voror.common.auth`)
- **Database:** MySQL 8.4 — single merged `datasteward` database (UM `project` table renamed `um_project`), schema under [`database/mysql/datasteward/`](../../database/mysql/datasteward/) (PostgreSQL is reserved for the EHR — see `new_plan.md` §5)
- **Package root:** `org.voror.datasteward`

> Full design and phase plan: [`../../datasteward_plan.md`](../../datasteward_plan.md).
> Legacy source (read-only reference): `Original/DataSharingManager-master`, `Original/UserManager-master`.

## Module layout

```
vhp-datasteward/
├── pom.xml            ← Maven aggregator (packaging pom)
├── api/               ← REST WAR (Jakarta EE 10 + Jersey 3.1.x)
│   └── src/main/
│       ├── java/org/voror/datasteward/endpoints/SystemEndpoint.java
│       ├── resources/logback.xml
│       └── webapp/
│           ├── WEB-INF/web.xml        ← Jersey servlets: API at /api/*, /machine-api/*; SystemEndpoint only at /public/*
│           └── META-INF/context.xml   ← CasdoorAuthenticatorValve
└── frontend/          ← standalone Vue 3 + PrimeVue 4 SPA (built with Vite/npm)
```

The `frontend/` app is **not** part of the Maven reactor; it is built with npm and
deployed as static assets (its own artifact), per the user's "standalone Vue app" decision.

## Build — one combined artifact (frontend + backend)

A single `mvn package` builds the Vue SPA **and** the API and bundles them into one
WAR, so frontend and backend deploy together on the same Tomcat (see the war-plugin
`webResources` + `frontend-maven-plugin` in `api/pom.xml`):

```bash
# from src/vhp-datasteward
mvn clean package
# → api/target/vhp-datasteward.war   (SPA at the WAR root + /api/* REST endpoints)
```

`frontend-maven-plugin` installs a pinned Node (v20.17.0) under `api/target/`, runs
`npm install` + `npm run build`, and the built `frontend/dist` is copied into the WAR
root. To skip the frontend build (e.g. build the WAR against an already-built
`frontend/dist`, or on a box without network):

```bash
mvn clean package -Dskip.frontend=true
```

Requires `voror-parent`, `voror-common`, and `casdoor-tomcat-valve` in the local `.m2`.
The parent is resolved via `<relativePath>../../Original/pom.xml</relativePath>` with a
`.m2` fallback, matching the sibling modules.

### Deep links and `<base href>` (2026-11-17)

Vite builds with `base: './'`, so `index.html` loads `./assets/...`. Opening or refreshing a nested
route such as `/vhp-datasteward/dsa/<uuid>` or `/vhp-datasteward/organisations/<uuid>` used to resolve
those against the route's directory (`/vhp-datasteward/dsa/assets/...`), which 404s, so the page stayed
blank. The fix is the same as in `vhp-dds-ui`:

- `api/.../web/SpaForwardFilter` serves `index.html` for SPA routes with `<base href="<context path>/">`
  inserted right after `<head>`, so all assets load from `/vhp-datasteward/assets/`. Backend paths
  (`/api/*`, `/machine-api/*`, `/public/*`) and real files (last segment has a `.`) pass through as before.
- `frontend/vite.config.js` (`contextPathBase` plugin) adds a client-side fallback that appends a `<base>`
  only if there isn't one (dev server, `index.html` opened directly). It works out the context path with the
  same rule as `getAppBasePath()` and `KNOWN_ROUTES` in `src/services/routes.ts`. It replaces the old
  `__vite_base_path__` script, which nothing read and which did not affect the entry script or CSS.
- `SpaForwardFilterTest` deploys a Vite-style `index.html` under `/vhp-datasteward` in embedded Tomcat 11
  (`tomcat-embed-core`, test scope) and checks that nested routes get one `<base>` and that every
  script/stylesheet they reference resolves to `/vhp-datasteward/assets/...` and is served with a non-HTML type.

### Frontend dev server (optional, for hot-reload)

```bash
# from src/vhp-datasteward/frontend
npm install
npm run dev      # :3100, proxies /api → http://localhost:8080
```

## Theme (Voror look, 2026-12-07)

The front end uses the shared Voror theme (canonical copy `D:\VHP\voror\themes\ui`; its README has the design and the
classes): navy and white in light mode, navy-black in dark mode, Lato, and a Light / Dark / System choice in the
profile menu (stored as `vr-theme` in localStorage, shared with the other VHP apps on the same host). `src/theme/`
is a copy: change `D:\VHP\voror\themes\ui` and run `D:\VHP\voror\themes\sync.sh`. Replaces the original DSM theme (light blue, dark indigo/maroon) and `services/themeHelper.ts`; the earlier `dsm-user-theme` choice carries over. The Casdoor sign-in theme in `frontend/casdoor theme/` is unchanged.
`theme-preview.html` (dev server only) shows the real menu and top bar with sample data and no login, for checking
both themes. Not checked against the real back end, Casdoor or Tomcat.

## Deploy & smoke-test (MVP)

1. **MySQL:** load `database/mysql/datasteward/*.sql` (creates the `datasteward` DB).
2. **Config (from the config DB):** DataSteward reads *all* its config from the config
   database keyed by `app_id=datasteward` — like the other apps. On the server, `setenv`
   provides only the config DB connection (`CONFIG_JDBC_URL`, `CONFIG_JDBC_USERNAME`,
   `CONFIG_JDBC_PASSWORD`). Then seed the rows: run [`deploy/config-seed.sql`](deploy/config-seed.sql)
   against the **config** DB — it inserts `('datasteward','database', …)` (the data-DB
   connection) and `('datasteward','auth', …)` (the Casdoor config). Both
   `CasdoorAuthenticatorValve` (server-side) and the SPA read the same `auth` row: the
   SPA fetches the client-safe subset (`endpoint`/`organization`/`application`/`clientId`,
   no secret) from the public `GET /public/system/auth-config`, so there is no static
   `casdoor.json` to keep in sync — one config-DB row is the single source of truth.
   **Must be `/public/...`, not `/api/...`:** `CasdoorAuthenticatorValve` treats every
   `/api/*`/`/machine-api/*` path as protected via a hardcoded prefix check — it does not
   consult web.xml `security-constraint`s — so `SystemEndpoint` is also served at `/public/*`
   for the handful of calls the SPA must make before it holds a token. That is a **separate
   Jersey servlet registering `SystemEndpoint` only** (see "Public surface" below); the data
   resources are not reachable there.

   The Casdoor **Application** for this `client-id` must also have this deployment's
   callback URL (`https://<host>/vhp-datasteward/callback`) in its allowed Redirect URLs
   list, or login fails with "doesn't exist in the allowed Redirect URI list".

   If the Casdoor Application is a **confidential client** (has a real, non-empty
   `client-secret` — check the `auth` row), the code/refresh-token exchange cannot happen
   in the browser: `client-secret` must never reach a public SPA, but Casdoor's token
   endpoint will 401 without it. So the SPA calls this backend's `POST
   /public/system/auth-token` instead of Casdoor's `/api/login/oauth/access_token`
   directly — the backend holds the secret (same `auth` config row) and does the actual
   Casdoor call server-side, returning only the resulting tokens to the browser.
3. **Deploy:** drop `vhp-datasteward.war` into Tomcat 11 `webapps/` (with `setenv` on
   the server providing `CONFIG_JDBC_URL` etc.).
4. **Test:**
   - SPA: `GET /vhp-datasteward/` (served publicly; deep links work via `SpaForwardFilter`).
   - Backend liveness: `GET /vhp-datasteward/public/system/health` (reports DB readiness).
   - Auth config: `GET /vhp-datasteward/public/system/auth-config` (reports `SERVICE_UNAVAILABLE`
     until the `auth` config-DB row is seeded; the SPA login redirect depends on it).
   - Data APIs under `/vhp-datasteward/api/*` require a Casdoor bearer token — the valve
     challenges every `/api/*`/`/machine-api/*` request regardless of what web.xml declares;
     only `/public/system/*` (and static assets / SPA routes) are unauthenticated.

### Public surface (2026-11-18)

Until 2026-11-18 web.xml mapped the main Jersey servlet at `/public/*` as well as `/api/*`, and the valve lets
`/public/` through without a token, so **every resource was reachable anonymously**, e.g.
`GET /vhp-datasteward/public/organisation?searchData=` listed organisations, and the region/DSA/DPA writes (no
`@RequiresAdmin`) could be called. `/public/*` is now its own Jersey servlet ("VHP DataSteward Public") that
registers `SystemEndpoint` only, with WADL off; everything else answers 404 there. The SPA only ever used
`/public/system/auth-config` and `/public/system/auth-token`, so it is unaffected.

- **Check deployed servers:** after deploying, `GET /vhp-datasteward/public/organisation?searchData=` must be 404
  and `/public/system/health` 200. Any client that called a data resource under `/public/` (none known) must move
  to `/api/` with a token. Consider checking Tomcat access logs for past `/public/` requests other than
  `/public/system/`, since data may have been read that way.
- **Tests:** `web/PublicPathTest` deploys the real web.xml on embedded Tomcat 11 (`EmbeddedServer`, with a test
  stand-in for the valve in `src/test/java/org/voror/auth/casdoor`): the system calls answer, data resources,
  writes, WADL and path tricks (`..`, `%2E%2E`, `;`, `//`) under `/public/` do not, and `/api/` still needs a
  token and works with one. Before the fix it failed with organisation data returned to an anonymous caller.
- **Not verified:** a real Tomcat 11 with the real Casdoor valve.
- **Logout** (2026-12-02): `/api/logout?id_token_hint=<access token>&post_logout_redirect_uri=<callback>`, which ends the
  Casdoor session and returns to the login page. The earlier `redirect_uri` / `client_id` form left the user on Casdoor's
  JSON answer. A failed token refresh goes to the login page instead of logging out.

## P0 status (scaffold)

Delivered:
- ✅ Maven aggregator + `api` WAR module (Java 21, Jakarta/Jersey 3, MySQL driver, Casdoor valve).
- ✅ `web.xml` / `context.xml` wiring; empty Jersey app boots with a public `SystemEndpoint` (`/public/system/health`, `/public/system/version`).
- ✅ Standalone Vue 3 + PrimeVue 4 frontend with the platform's Casdoor OIDC flow; builds via Vite.
- ✅ Verified: `mvn package` produces the WAR; `npm run build` produces the SPA bundle.

Later phases:
- ✅ **P1** — MySQL 8.4 schema (`database/mysql/datasteward/`, two databases), reference data,
  app users, and the `datasteward` datasource + `ConfigManager`/`StartupConfig` wiring.
- 🚧 **P2/P3** — DSM then UM endpoints/logic/DAL ported to `org.voror.datasteward` (raw SQL).
  *Region read slice done (MapType, JsonRegion, MasterMappingDal, RegionDal, RegionEndpoint).*
- **P5/P6** — DSM then UM Vue screens.

## Machine API (Queue Reader, Record Viewer and other services)

| Endpoint | Used by | Answer |
|---|---|---|
| `GET /machine-api/organisation/hasDPA?organisationId=<ods\|uuid>` | DPA checks (messaging API, SFTP Reader, Queue Reader) | `true` / `false` (text) |
| `GET /machine-api/organisation/distributionProjects?odsCode=<ods>` | Queue Reader protocol step (`RunDataDistributionProtocols` subscriber lookup) | JSON array of projects (with `configName`); 404 if no organisation has the ODS code |
| `GET /machine-api/project?uuid=<uuid>` | vhp-recordviewer (which subscriber database a project's patients are in) | the project JSON (with `configName`); 404 if unknown. Existing endpoint, any signed-in caller |
| `GET /machine-api/userAccess/profile?name=<casdoor name>&application=<UM app>` | vhp-recordviewer role selector and per-project access check (replaces common/api `/userManager/getUserProfile`, `getProjects`) | `{name, userId, displayName, firstName, lastName, email, application, projects: [JsonUserProject with accessProfiles for that application]}`; 404 if Casdoor has no such user. **`vhp_service` only** (`@RequiresAdmin`), since it answers for any user |
| `POST /machine-api/userAccess/defaultProject?name=&userProjectId=` | vhp-recordviewer (`/userManager/setDefaultProject`) | 200; 404 if it isn't one of that user's assignments. **`vhp_service` only** |
| `GET /machine-api/userAccess/recordAccess?name=<casdoor name>&application=<UM app>` | vhp-getrecord-api (replaces `UserCache.getExternalUserApplicationAccess`, `getUserProjectForUserId`, `ProjectCache.getProjectDetails` and `getAllPublishersForValidProject(projectId, true)`) | `{name, userId, application, applicationAccess, projects: [{projectId, projectName, configName, active, publishers: [ODS codes, empty unless active]}]}`, each project once; 404 if Casdoor has no such user. **`vhp_service` only** |

`userAccess` (`endpoints/UserAccessEndpoint`, added 2026-11-25) uses the same rule as `/me/profile`
(`MeEndpoint.projectsWithAccess`: the project policy's access profiles that the user's own policy also has, for the named
UM application). Tested in `UserManagerEndpointsTest.userAccessGivesTheNamedUsersProfilesForTheNamedApplication`.

`recordAccess` (added 2026-12-07) keeps the legacy rules of what it replaces: `applicationAccess` is true when the
user's **own** application policy has any access profile of the application (the project policy doesn't matter), and
`active` is the legacy `RdbmsCoreProjectDal.isProjectActive` (`ProjectDal.isActiveProject`: status 0, started on or
before today, ending after today or open-ended, authorised; any project type). Publishers are the project's
PROJECT→PUBLISHER `master_mapping` children. Tested in
`UserManagerEndpointsTest.recordAccessGivesApplicationAccessAndEachProjectsDatabaseAndPublishers`.

`distributionProjects` follows the legacy DSM rule (`RdbmsCoreProjectDal.getValidDistributionProjectsForPublisher`):
the first organisation with exactly that ODS code, its PUBLISHER→PROJECT `master_mapping` rows, then only projects
of type 4 (Distribution), status 0 (Active), started on or before today, ending after today (or open-ended), with
`authorised_by` and `authorised_date` set (`ProjectDal.isValidDistributionProject`, tested in
`ProjectDalDistributionTest`).

**Schema change (2026-11-17):** run [`deploy/migrations/2026-11-17_project_distribution.sql`](deploy/migrations/2026-11-17_project_distribution.sql)
against the `datasteward` DB **before** deploying this build. It adds `project.config_name`, `authorised_by` and
`authorised_date` (every project read now selects them, so project endpoints fail without it) and the legacy
`project_type` rows 2-7 (4 = Distribution). Then run
[`deploy/migrations/2026-11-17_project_authorised_by_username.sql`](deploy/migrations/2026-11-17_project_authorised_by_username.sql),
which widens `authorised_by` to VARCHAR(100) for Casdoor user names (see "Project editing" below). The base schema
in `database/mysql/datasteward/` is outside this workspace and has not been changed. The fields are set in the
Projects screen (next section).

## Project editing (2026-11-17)

Port of the legacy DSM `ProjectEditor` / `ProjectEndpoint` writes.

| Endpoint | Does | Legacy |
|---|---|---|
| `POST /api/project` | No `uuid`: creates the project (and any `publishers`/`subscribers`/`dsas`/`cohorts`/`dataSets` maps it carries), 201 + uuid. With `uuid`: replaces its core columns, 200 + uuid; 404 if unknown | `ProjectLogic.postProject` |
| `POST /api/project/updateMappings` | Replaces each relationship map sent (a map left out is unchanged, an empty map clears it), 200 + uuid; 404 if unknown | `MasterMappingDAL.updateProjectMappings` |

- **Map types** as legacy: the project (PROJECT=14) is the parent of publishers (PUBLISHER=8), subscribers
  (SUBSCRIBER=9), cohorts (COHORT=6) and data sets (DATASET=7), and the child of its DSAs (DATASHARINGAGREEMENT=3).
  The Queue Reader's `distributionProjects` reads the PUBLISHER→PROJECT rows written here.
- **Who may edit:** legacy put `@RequiresAdmin` on every project write. Both endpoints carry voror-common's
  `@RequiresAdmin({"vhp_ui_admin", "datasteward_admin"})` (403 otherwise); reads stay open to any user the valve
  lets in. The SPA shows the pencil / "Add project" / add-remove buttons only when the token's `roles` claim has
  one of those roles (or has no `roles` claim at all, leaving the decision to the API). Organisation writes got
  the same rule on 2026-11-18 (next section), and DPA/DSA writes later that day ("DPA and DSA editing"); region writes
  still have no role check beyond the valve.
- **`authorised_by`:** legacy stored the Keycloak user UUID of whoever ticked "authorised?". Casdoor principals are
  user names (AGENTS.md §6), and a name-based UUID would not be readable, so DataSteward stores the **Casdoor user
  name** and widens the column to VARCHAR(100) (Casdoor's own limit). The client's `authorisedBy`/`authorisedDate`
  only mean "authorised": the server records the signed-in user and the current time when a project becomes
  authorised, keeps the stored ones while it stays authorised, and clears both when it is unticked
  (`ProjectDal.applyAuthorisation`). The UI shows the name as it is; a legacy UUID is shown as "… (legacy user id)".
- **Config name** is shown and edited only for project types 2 (API) and 4 (Distribution); whitespace becomes `_`
  in the UI and again on the server.
- **Not ported:** project lead / technical lead pickers and application policy (`setProjectApplicationPolicy`) need
  User Manager user lists keyed by Keycloak UUIDs, so existing values are kept but can't be changed; the UI audit
  trail; documents, extract technical details and schedules; delete. `updateMappings` does not also rewrite the
  core fields (legacy's did, because its UI always sent the whole project); use `POST /project` for those.
- **Tests:** `ProjectDalWriteTest` (H2 in MySQL mode: insert/update columns, map types, add/remove/keep, rollback,
  the Queue Reader lookup finding a project created here) and `ProjectEndpointWriteTest` (validation, 404s,
  server-side authoriser, the admin filter).

### Known gaps

- Only checked with H2 and unit tests: not against the real MySQL `datasteward` DB, Casdoor (whether its access
  tokens carry a `roles` claim the SPA can read) or Tomcat 11.
- ~~Region writes are not admin-only yet~~: fixed later the same day (see "DSM write gaps" below).

## Organisation editing and delete (2026-11-18)

The legacy DSM let admins edit an organisation (pencil on its details page) and delete organisations (tick rows on
the Organisations or Services list, then the bin). The port had neither button, and its update path couldn't work
(the editor sent core fields to `updateMappings`, which only writes relationships). Both are back:

| Endpoint | Does | Legacy |
|---|---|---|
| `POST /api/organisation` | No `uuid`: creates, 201 + uuid. With `uuid`: replaces every core column from the body, 200 + uuid; 404 if unknown. A null date of registration keeps the stored one. Addresses and relationships are not changed | `OrganisationLogic.postOrganisation` / `OrganisationEntity.updateFromJson` |
| `DELETE /api/organisation?uuids=…` | Deletes the organisations (or services), their addresses and every `master_mapping` row naming them (as child or parent), in one transaction; 400 without uuids | `OrganisationDAL.deleteOrganisation` |
| `POST /api/organisation/updateMappings` | Unchanged, but now admin-only | `OrganisationLogic.updateMappings` |

- **Who may write:** all three carry `@RequiresAdmin({"vhp_ui_admin", "datasteward_admin"})` (`endpoints/AdminRoles`),
  as legacy put `@RequiresAdmin` on all three. A plain `vhp_ui_user` (or the `vhp_service` service user) now gets 403
  where it could write before, including adding/removing an organisation's regions, DPAs, DSAs, parents, children and
  services. The SPA (`services/admin.ts`, shared with projects) hides the pencil, the add (+) and bin buttons, the row
  tick boxes and the relationship add/remove buttons from non-admins, and shows a "Only DataSteward admins…" toast on 403.
- **Legacy differences:** legacy only showed the main-list bin to "Super User"s and the pencil to "Admin"s; Casdoor has
  one admin level, so both go to admins. Legacy's delete left the organisation's `master_mapping` rows behind (its
  clean-up only ran when given a new organisation); DataSteward removes them, so no region, DPA, DSA, project
  (publisher/subscriber) or parent/child link points at a deleted organisation. That includes the PUBLISHER→PROJECT
  rows the Queue Reader's `distributionProjects` reads. There is no UI audit trail (legacy wrote one).
- **Editor:** the form shows name, ODS, ICO, alternative name, type, IG toolkit status, date of registration and
  registration person. On save it sends the organisation as loaded with those fields overlaid, so active, bulk and
  system-supplier fields are kept. Addresses are still read-only.
- **Tests:** `OrganisationEndpointWriteTest` (H2: create, update incl. 404 and the kept date, delete incl. addresses
  and mappings in both directions, 400s, annotations on every write and none on reads, the filter refusing
  `vhp_ui_user`, `vhp_service` and anonymous callers). `H2DataSteward` now creates `organisation` and `address` too.
- **Not verified:** real MySQL (foreign keys from other tables to `organisation`, if any, would make the delete
  fail and roll back), Casdoor tokens' `roles` claim, Tomcat 11, and the screens in a browser.

## Reactor registration (action needed)

The root aggregator that lists the migrated modules is `Original/pom.xml`, which is
**read-only reference** and must not be edited here. To include DataSteward in the
top-level reactor build, add the following module entry to the active root POM
(wherever the team maintains the writable copy of `voror-parent`):

```xml
<module>src/vhp-datasteward</module>
```

Until then, build DataSteward directly with `mvn -f src/vhp-datasteward/pom.xml package`.

## DPA and DSA editing (2026-11-18)

The DPA and DSA details pages were ported without the legacy details form and pencil (the DSA page was read-only),
and the API could only create agreements. Both pages now show the form (name, description, status, data processor
or consent model, start and end date), a status tag, and an admin-only pencil, like the organisation page.

| Endpoint | Does | Legacy |
|---|---|---|
| `POST /api/dpa` | No `uuid`: creates, 201 + uuid. With `uuid`: replaces the core columns from the body, 200 + uuid; 404 if unknown. A null start or end date keeps the stored one | `DataProcessingAgreementLogic.postDPA` / `DataProcessingAgreementEntity.updateFromJson` |
| `POST /api/dpa/updateMappings` | Unchanged, but now admin-only | `DpaEndpoint.updateMappings` |
| `POST /api/dsa` | As `POST /api/dpa`, for DSAs | `DsaEndpoint.postDSA` / `DataSharingAgreementEntity.updateFromJson` |
| `POST /api/dsa/updateMappings` | **New.** Sets regions (DSA as child of REGION), publishers, subscribers, projects, cohorts and data sets; each map sent replaces that relationship, maps left out are unchanged. 404 if the DSA is unknown. Core fields are not changed | `DsaEndpoint.updateMappings` |

- **Who may write:** all four carry `@RequiresAdmin({"vhp_ui_admin", "datasteward_admin"})`, as legacy. A plain
  `vhp_ui_user` now gets 403 where it could create DPAs/DSAs or change DPA relationships before. The SPA hides the
  pencil and the add/remove buttons from non-admins. (The "Add" button on the DPA and DSA lists was in fact still
  shown to everyone until the "DSM write gaps" pass below gated it.)
- **DSA tabs:** regions, publishers, subscribers, cohorts and data sets can be added/removed. Projects stay read-only
  here (link them from the project page, which writes the same rows). Purposes, benefits and documents became
  editable in the "DSM write gaps" pass below.
- **Editor:** on save the page sends the agreement as loaded with the form overlaid, so fields the form doesn't show
  (derivation, publisher information, return-to-sender policy…) are kept. As legacy, a date can't be cleared once set.
- **Tests:** `AgreementEndpointWriteTest` (H2: DPA and DSA update incl. kept dates and 404s, DSA relationship
  replace/keep, admin annotations on every write and none on reads).
- **Not verified:** real MySQL, Casdoor tokens' `roles` claim, Tomcat 11, and the screens in a browser.

## DSM write gaps: deletes, cohorts, data sets, purposes, documents, audit (2026-11-18)

Fixes the "high" items of `docs/datasteward-dsm-gap-analysis.md` (workspace `docs/`). Everything below is admin-only
(`@RequiresAdmin({"vhp_ui_admin", "datasteward_admin"})`, as legacy) and audited.

| Endpoint | Does | Legacy |
|---|---|---|
| `DELETE /api/{dpa,dsa,project,cohort,dataSet,region}?uuids=…` | **New.** Deletes each item, every `master_mapping` row to or from it, and the purposes, benefits and documents attached only to it. 200 + number deleted; 404 if none existed; 400 without uuids | `delete*` (legacy left the mapping rows behind; DataSteward removes them, as its organisation delete already did) |
| `POST /api/cohort`, `POST /api/dataSet` | **New.** Create (no uuid, 201) or replace name / description / technical definition (and a cohort's consent model) (200; 404 if unknown) | `postCohort` / `postDataSet` |
| `POST /api/cohort/updateMappings`, `POST /api/dataSet/updateMappings` | **New.** DPAs, DSAs, projects, regions (the cohort / data set is the child of each) | `updateMappings` |
| `POST /api/region` | Now also updates (uuid set), and is admin-only | `postRegion` |
| `POST /api/region/updateMappings` | Now admin-only | |
| `POST /api/{dpa,dsa}/updateMappings` | Now also `purposes`, `benefits` (list of `{uuid?, title, detail}`) and `documentations` (list of `{uuid}` to keep; entries without a uuid are new uploads) | `updatePurposesAndAddToAudit`, `updateDocumentsAndAddToAudit` |
| `POST /api/project/updateMappings` | Now also `documentations`; runs through the same audited writer | |
| `POST /api/{dpa,dsa,project}/addDocument?uuid=` | **New.** Body `{filename, title?, fileData}` (fileData is the `data:` URL the legacy UI stored). Returns the document uuid | `addDocument` |
| `GET /api/audit?page=&pageSize=&itemType=&user=&itemUuid=`, `GET /api/audit/detail?id=` | **New.** The audit trail, newest first, admin-only | UI-AuditTrail `uiaudit/getUIAudit*` |

- **Purposes/benefits:** an entry whose uuid is one of this agreement's is updated in place; any other entry becomes a new
  purpose row (so another agreement's purpose can't be taken over by sending its uuid); this agreement's purposes not sent
  are deleted. Title required, at most 50 characters; detail at most 10,000 (a null detail is stored as `''`: the column
  is NOT NULL). Limits are from the legacy DDL.
- **Documents:** at most 12 MB per file (the `fileData` column is MEDIUMTEXT and holds the base64 `data:` URL). A removed
  document's row is deleted once nothing links it.
- **Audit trail:** written to the DSM database's `audit` table, which is where the legacy DSM wrote it through
  UI-AuditTrail (`UIAuditJDBCDAL`, app_id `data-sharing-manager` → the DSM connection), with the same `audit_type`
  (0 add, 1 edit, 2 delete) and `item_type` ids (12 project … 19 data set). `audit_json` holds a title, the item's uuid and
  name, and either its fields (add/delete), the changed fields with before/after (edit), or the links / purposes /
  documents added and removed (by name and uuid). Document contents are never copied in. `user_id` is the Casdoor user
  name. An edit that changes nothing writes no row. If the audit insert fails (e.g. the table is missing) the error is
  logged and the change stays saved: the write has already committed.
- **Migration (run once against the DataSteward DB):** `deploy/migrations/2026-11-18_audit.sql` creates `audit`,
  `audit_action` and `item_type` if missing (legacy UI-AuditTrail schema), widens `audit.user_id` to 255 for Casdoor
  user names, makes `audit_json` MEDIUMTEXT and adds two indexes. Safe to re-run.
- **SPA:** delete buttons (tick rows, confirm) on the DPA, DSA, project, cohort, data set and region lists; "Add" on the
  cohort and data set lists; a details form + pencil on the cohort, data set and region pages; add/remove on every cohort
  and data set tab; add / edit (click the title) / remove on the purposes and benefits tabs; upload / remove on the
  document tabs; an Audit page (sidebar, admins only). The list tables now default to read-only (`canEdit` false) and
  each page passes `isDataStewardAdmin()`.
- **Tests:** `DsmWritesTest` (H2: delete with links / purposes / shared documents, 400/404s, purpose add/edit/remove and
  the take-over guard, benefit/purpose separation and limits, document upload/remove and no file data in the audit,
  cohort create/edit/link/delete, data set create/delete, region update, audit rows for add/edit/links, no row for a
  no-op edit, audit filters and paging, a missing audit table not failing the write, `@RequiresAdmin` on every write and
  on the audit reads). 89 tests in all.
- **Not verified:** real MySQL (including the migration and the live `audit` table's existing rows and constraints),
  Casdoor, Tomcat 11, the request size Tomcat/the valve accept for a 12 MB upload, and the screens in a browser.

## User Manager, first pass: users, role selector, project items (2026-11-18)

Covers gap-analysis items #15–#18 (`docs/datasteward-dsm-gap-analysis.md`) plus the Users page. Decisions (from the
user): **DataSteward manages the Casdoor accounts**; **every UM table is keyed by the Casdoor user's own `id` field**
(e.g. `demouser`); **the role selector is ported**. Applications / policies / access-profile
configuration and delegations are the second pass (2026-11-25, next section).

**Identity.** `user_project`, `user_region`, `user_application_policy` and the project leads (`project.lead_user` /
`technical_lead_user`) store the Casdoor user's `id`. The valve gives only the user *name*, so `um/UserDirectory` looks
the signed-in user up by name to get their id. DataSteward never writes the id: Casdoor assigns it when a user is
created (a create that comes back without one is reported as 502). Legacy rows keyed by Keycloak UUIDs must be re-keyed to
the users' Casdoor ids when copied in. Casdoor users are read through its API (`um/CasdoorUsers`, HTTP Basic with the
Casdoor application's client id/secret) and cached for `cache-seconds`. The migration widens `project.lead_user` /
`technical_lead_user` and `audit.item_before` / `item_after` to 255, since a Casdoor id need not be a 36-character UUID.

| Endpoint | Who | Does |
|---|---|---|
| `GET /api/me/profile` | signed in | Casdoor-admin flag, Casdoor user id, region, and the user's project assignments, each with the DataSteward access profiles it grants (legacy `getUserProfile` + `processProjectPolicyAttributes`: the project policy's profiles that the user's own policy also has, for the `application-name` application) |
| `POST /api/me/defaultProject?userProjectId=` | signed in | Star one of your own assignments as default (404 for anyone else's) |
| `GET /api/user/users?search=`, `GET /api/user/user?name=` | admin | Casdoor users; one user with assignments |
| `POST /api/user/create` | admin | New Casdoor user (name, password ≥ 8, names, e-mail, phone) ; Casdoor assigns its id; 409 if the name is taken |
| `POST /api/user/update` | admin | Edit names / e-mail / phone / enabled (Casdoor "forbidden"); a password sets a new one. Only those Casdoor columns are written |
| `POST /api/user/assignments` | admin | `{name, projects:[{id?, organisationId, projectId, default}], regionId, applicationPolicyId}`; the project list replaces the old one (removed rows are marked `is_deleted`, as legacy); null leaves a field alone, "" clears it |
| `GET /api/user/applicationPolicies`, `GET /api/user/labels?ids=` | signed in | Policy list; display names for Casdoor user ids (project leads) |
| `GET /api/project/usersAssigned?uuid=` | signed in | "Authority to share": users assigned to the project, with their organisation |
| `GET`/`POST /api/project/applicationPolicy` | read: signed in; write: admin | The project's application policy (legacy `projectApplicationPolicy` / `setProjectApplicationPolicy`) |

Account and assignment changes are audited (item type 1, User; passwords never). Project policy changes are audited on the
project. Casdoor failures answer 502 with Casdoor's message.

**Role selector (SPA).** `main.ts` loads `/me/profile` before mounting. The nav bar shows the assignment the user acts as
(remembered per user in the browser; the star sets the default). The level is the legacy one: Super User (or a profile
flagged `super_user`) > Admin > Config > Viewer. Every page needs Viewer (otherwise `/unauthorised`), and the edit
controls need Admin or Super User **and** a Casdoor admin role, because the API's `@RequiresAdmin` still checks the
Casdoor roles. **Fallback:** a user with no assignment granting any DataSteward profile keeps the Casdoor-role behaviour
(everyone may view, Casdoor admins may edit). Nobody is locked out before UM data exists.

**Other SPA changes:**
- **My sharing:** a new page, and in the sidebar. It shows the DPAs, DSAs and projects of the selected assignment's organisation.
- **Users page:** admins only. It edits the account, the application policy, the region, and organisation + project rows with a default.
- **Project page:** lead / technical lead pickers (`lead_user` stores the Casdoor user id), an application
  policy picker, and an "Authority to share" tab.

**Deploy:**
1. Run `deploy/migrations/2026-11-18_user_manager.sql`. It creates the UM tables if missing, using the merged-schema definitions.
2. If no legacy UM data is copied in, review and run the *optional* `deploy/migrations/2026-11-18_user_manager_seed.sql`. It adds
   the `eds-dsa-manager` application with Viewer/Config/Admin/Super User profiles and attaches them to the reference User / Super
   User / God Mode policies. Those attribute choices are defaults chosen here, not legacy data.
3. Optionally add the `user-manager` config row (`deploy/config-seed.sql`).

**Not ported / known gaps:**
- Hard delete of users: disable instead, which can be undone.
- Machine users.
- The "update password" e-mail: Casdoor has no admin-triggered reset mail, so set a new password instead.
- Region scoping of the lists for non-super users (legacy `userId` parameter).
- Recording the selected project in the audit row's `organisation_id` / `project_id`.
- ~~Editing applications, policies and access profiles~~: done 2026-11-25 (next section), with delegations.

**Tests:**
- `CasdoorUsersTest`: against `CasdoorStub`, an in-memory Casdoor on `com.sun.net.httpserver`.
- `UserManagerEndpointsTest` (H2 + stub):
  - create / update / disable / password, with no password in the audit;
  - assignment replace with soft delete and default;
  - the access-profile intersection and the application filter;
  - the profile when the user has no UM id, and when Casdoor is down;
  - default-project ownership;
  - project policy and Authority to share;
  - which methods are admin-only.
- 101 tests in all.

**Not verified:**
- a real Casdoor. In particular, that this Casdoor version accepts the application's client id/secret for
  `add-user` / `update-user` / `set-password`, honours `columns=` on update, and keeps custom `properties`.
- real MySQL, Tomcat 11, and the screens in a browser.

## User Manager, second pass: applications, policies, delegations (2026-11-25)

Port of the legacy User Manager "Configuration" page (application editor, application policy editor) and its
Delegation page. Until now these tables could only be changed with SQL (e.g. `vhp-recordviewer/deploy/datasteward_record_viewer_seed.sql`).

| Endpoint | Who | Does | Legacy |
|---|---|---|---|
| `GET /api/application`, `GET /api/application/detail?id=`, `GET /api/application/profiles[?applicationId=]` | signed in | Applications (with profile count); one with its access profiles; profiles of one or all applications | `application/getApplications`, `applicationProfile/getApplicationProfiles` |
| `POST /api/application` | admin | No id: create (201 + id). With id: name, description, tree (200; 404) | `saveApplication` |
| `DELETE /api/application?ids=` | admin | Soft-deletes the applications, their profiles, and those profiles' places in every policy | `deleteApplication` |
| `POST /api/application/profile`, `DELETE /api/application/profile?id=`, `GET /api/application/profile/policies?id=` | write: admin | Add / edit (name, description, super user) / delete an access profile; the policies that grant it | `saveApplicationProfiles`, `deleteApplicationProfile` |
| `GET /api/applicationPolicy`, `GET /api/applicationPolicy/detail?id=`, `GET /api/applicationPolicy/jobCategories` | signed in | Policies with job category and how many profiles / users / projects have them; one with its profiles; job categories | `getApplicationPolicies`, `roleTypeAccessProfile/getRoleTypeAccessProfiles` |
| `POST /api/applicationPolicy` | admin | Create / edit name, description, job category (required) | `saveApplicationPolicy` |
| `POST /api/applicationPolicy/profiles` | admin | `{policyId, profileIds}`: the whole list of profiles the policy grants (removed rows soft-deleted) | `saveRoleTypeAccessProfiles` |
| `DELETE /api/applicationPolicy?id=` | admin | Soft delete; **409 while a user or project has the policy** | `deleteApplicationPolicy` |
| `GET /api/delegation[?organisationId=]`, `GET /api/delegation/tree?uuid=` | signed in | Delegations (all, or those the organisation is in); one delegation's organisation tree | `delegation/get`, `delegationRelationship/getd3` |
| `POST /api/delegation`, `DELETE /api/delegation?uuids=` | admin | Create (name + root organisation) / rename; delete with all its relationships | `saveDelegation`, `deleteDelegation` |
| `POST /api/delegation/relationship`, `DELETE /api/delegation/relationship?uuid=` | admin | No uuid: add a child organisation under one already in the tree. With uuid: set the "create users" / "create super users" flags. Delete removes the organisation **and its branch** | `saveRelationship` |
| `GET /api/delegation/delegatedOrganisations?organisationId=`, `GET /api/delegation/allOrganisations` | signed in | The organisation and those delegated to it (direct children in any delegation); every organisation in a delegation | `getDelegatedOrganisations`, `getGodModeOrganisations` |
| `GET /api/user/users?organisationId=` | admin | Existing list, now optionally limited to users with an assignment at that organisation | `user/getUsers?organisationId=` |

Every write is `@RequiresAdmin({"vhp_ui_admin", "datasteward_admin"})` (legacy `@RequiresAdmin`) and audited with the
legacy UI-AuditTrail item types (2 delegation, 3 delegation relationship, 5 application, 6 application profile,
10 application policy). A policy's profile change is one "edited" row on the policy listing what was added and removed
(legacy wrote one type-7 row per attribute).

**SPA.** The sidebar's Applications and Delegations items (shown to Casdoor admins, like Users) now open pages:
- **Applications**: an Applications tab (applications; the selected one's access profiles) and an Application policies tab
  (policies; tick the profiles the selected one grants, grouped by application). Delete is disabled for a policy still in use.
  Renaming an application or profile shows a warning, because apps find them by name.
- **Delegations**: pick a delegation, see its organisation tree, select an organisation to set its flags, add an
  organisation below it, remove it (with its branch), or "View users at this organisation" (Users page, filtered).
  As legacy, super users (and everyone while User Manager is not set up) see every delegation; others only those their
  selected organisation is in.
- **Users**: an organisation filter. Super users (or before UM is set up) may pick any organisation in a delegation or
  list everyone; others get their selected organisation and the organisations delegated to it, as legacy. A new
  assignment row starts with the filtered organisation.
- **Audit**: the new item types are in the filter.

**Rules and differences from legacy:**
- Names are what apps look up (`eds-dsa-manager` / the `user-manager` row's `application-name` for the role selector,
  `record-viewer` for the Record Viewer, and profile names such as Viewer / Admin / Super User / record-viewer), so an
  application name is unique among live applications, a profile name within its application, and a policy name among
  policies, ignoring case (409). Legacy allowed duplicates. The database has no unique constraint, so SQL seeds can
  still add a duplicate.
- Edits update the row in place. Legacy also wrote a deleted copy under a new id as history; the audit's before/after
  replaces that.
- Deleting an application deletes its profiles, and deleting a profile takes it out of every policy, so nobody keeps
  that access through a leftover row. Legacy left them (hidden only by the joins).
- A policy in use can't be deleted. Legacy allowed it, and `UserManagerDal.getPolicyAttributes` doesn't check the
  policy's own deleted flag, so a deleted-but-assigned policy would still have granted access.
- Delegations are a tree: an organisation is in a delegation at most once, a child's parent must already be in it, the
  root can't change once there are children, and removing an organisation removes its branch. Legacy's UI mostly kept
  to this but its API didn't check. A flag change keeps the relationship's uuid (legacy deleted it and inserted a copy).
- Legacy `getSelectedDelegations` had `... or rel.parentUuid = :org and d.isDeleted = 0`, so deleted delegations were
  listed; fixed. Legacy `getGodModeOrganisations` added one hard-coded organisation uuid; dropped.
- Delegated organisations are direct children only, as legacy (`include_all_children` is stored as 0, as the legacy UI did).

**Not enforced (as legacy):** delegations only choose what the Users page shows. The user API still lets any Casdoor
admin edit any user, and the "create users" / "create super users" flags are stored and shown but not checked. Doing
that would need the API to know which assignment the admin is acting as (as the Record Viewer's `projectID` header).
Likewise, editing applications and policies needs a Casdoor admin role and, in the SPA, Admin or Super User on the
selected project (legacy showed the add/delete buttons to Super Users only). The planned server-side enforcement,
with its open questions, is in [`docs/datasteward-delegation-enforcement.md`](../docs/datasteward-delegation-enforcement.md).

**Deploy:**
1. Run `deploy/migrations/2026-11-25_um_applications_delegations.sql` against the DataSteward DB. It creates
   `delegation` / `delegation_relationship` if missing (2026-11-18_user_manager.sql didn't), adds an index on
   `parent_uuid`, and the User Manager `item_type` rows 0-11. Safe to re-run. Without the tables, the Delegations page
   and the Users page organisation list fail; nothing else does.
2. Legacy delegations can be copied in as they are (keyed by organisation uuids, not user ids).

**Tests:** `UmConfigurationEndpointsTest` (H2 + Casdoor stub): application/profile/policy create, edit, unique names,
404s and 400s; profile and application delete cascading out of policies; policy profile replace (soft delete, no audit
for a no-op, nothing changed on an unknown profile) and the user/project grant rule on top of it; the 409 for a policy
in use; delegation tree rules (parent in tree, no duplicates, root not a child, root fixed under children), flag edit,
delegated organisations (direct children, flags merged across delegations), branch removal, delegation delete; the
Users organisation filter; `@RequiresAdmin` on every write and on no read. 114 tests in all.

**Not verified:** real MySQL (the migration, legacy rows with NULL `is_deleted`, foreign keys), Casdoor, Tomcat 11, and
the three pages in a browser (the SPA builds, but no page was opened).

## 2026-12-07: `userAccess/recordAccess` for vhp-getrecord-api

`GET /machine-api/userAccess/recordAccess?name=&application=` (`UserAccessEndpoint.recordAccess`, `vhp_service` only)
answers in one call the User Manager and DSM questions the GetRecord API used to ask of common core's `UserCache` /
`ProjectCache`: whether the user's own application policy grants a profile of the application, and each assigned
project's `configName`, `active` flag and publisher ODS codes (see "Machine API" above). `ProjectDal.isActiveProject`
is the legacy `isProjectActive` rule; `isValidDistributionProject` now calls it after its project-type check (same
result as before). No schema change. 115 tests in all.

**Not verified:** real MySQL, Casdoor, or a call from the deployed GetRecord API.
