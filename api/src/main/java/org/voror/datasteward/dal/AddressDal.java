package org.voror.datasteward.dal;

import org.voror.common.db.RowMapper;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.json.JsonAddress;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * Raw-SQL DAL for the {@code address} table. Read-path port of the DSM {@code AddressDAL}.
 * (Geocoding / marker generation and writes are later increments.)
 */
public class AddressDal {

    private static final String COLS =
            "uuid, organisation_uuid, building_name, number_and_street, locality, city, "
            + "county, postcode, lat, lng, geolocation_reprocess";

    static final RowMapper<JsonAddress> MAPPER = rs -> {
        JsonAddress a = new JsonAddress();
        a.setUuid(rs.getString("uuid"));
        a.setOrganisationUuid(rs.getString("organisation_uuid"));
        a.setBuildingName(rs.getString("building_name"));
        a.setNumberAndStreet(rs.getString("number_and_street"));
        a.setLocality(rs.getString("locality"));
        a.setCity(rs.getString("city"));
        a.setCounty(rs.getString("county"));
        a.setPostcode(rs.getString("postcode"));
        BigDecimal lat = rs.getBigDecimal("lat");
        BigDecimal lng = rs.getBigDecimal("lng");
        a.setLat(lat == null ? null : lat.doubleValue());
        a.setLng(lng == null ? null : lng.doubleValue());
        a.setGeolocationReprocess(rs.getBoolean("geolocation_reprocess"));
        return a;
    };

    /** All addresses for an organisation. */
    public List<JsonAddress> getAddressesForOrganisation(String organisationUuid) throws SQLException {
        String sql = "SELECT " + COLS + " FROM address WHERE organisation_uuid = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, MAPPER, organisationUuid);
        }
    }
}
