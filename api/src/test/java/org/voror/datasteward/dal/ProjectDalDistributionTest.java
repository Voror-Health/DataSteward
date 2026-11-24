package org.voror.datasteward.dal;

import org.junit.jupiter.api.Test;
import org.voror.datasteward.json.JsonProject;

import java.time.LocalDate;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The distribution-project rule must match the legacy DSM one the Queue Reader's protocol step relied on
 * ({@code RdbmsCoreProjectDal.getValidDistributionProjectsForPublisher}).
 */
class ProjectDalDistributionTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 17);

    private static JsonProject valid() {
        JsonProject p = new JsonProject();
        p.setProjectTypeId((short) 4);
        p.setProjectStatusId((short) 0);
        p.setStartDate("2026-01-01");
        p.setConfigName("subscriber_x");
        p.setAuthorisedBy("user");
        p.setAuthorisedDate("2026-01-01T09:00");
        return p;
    }

    private static boolean check(Consumer<JsonProject> change) {
        JsonProject p = valid();
        change.accept(p);
        return ProjectDal.isValidDistributionProject(p, TODAY);
    }

    @Test
    void activeAuthorisedDistributionProjectIsValid() {
        assertTrue(check(p -> { }));
        assertTrue(check(p -> p.setStartDate("2026-11-17")), "starting today");
        assertTrue(check(p -> p.setEndDate("2026-11-18")), "ending tomorrow");
    }

    @Test
    void otherTypesAndStatusesAreNot() {
        assertFalse(check(p -> p.setProjectTypeId((short) 0)));
        assertFalse(check(p -> p.setProjectTypeId(null)));
        assertFalse(check(p -> p.setProjectStatusId((short) 1)));
        assertFalse(check(p -> p.setProjectStatusId(null)));
    }

    @Test
    void datesFollowTheLegacyRule() {
        assertFalse(check(p -> p.setStartDate(null)), "no start date");
        assertFalse(check(p -> p.setStartDate("2026-11-18")), "starts tomorrow");
        assertFalse(check(p -> p.setEndDate("2026-11-17")), "legacy: end date must be after today");
        assertFalse(check(p -> p.setEndDate("2026-01-01")), "ended");
    }

    @Test
    void mustBeAuthorised() {
        assertFalse(check(p -> p.setAuthorisedBy(null)));
        assertFalse(check(p -> p.setAuthorisedDate(null)));
    }
}
