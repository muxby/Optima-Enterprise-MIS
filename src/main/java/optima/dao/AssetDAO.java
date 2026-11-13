package optima.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import optima.model.Asset;
import optima.model.AssetAllocation;
import optima.model.AssetHistory;
import optima.model.Employee;
import optima.model.enums.AssetStatus;

public class AssetDAO extends JdbcRepository<Asset, String> {
    public AssetDAO() {
        super("asset", "asset_tag");
    }

    @Override
    protected Asset mapRow(ResultSet rs) throws SQLException {
        return mapAsset(rs);
    }

    static Asset mapAsset(ResultSet rs) throws SQLException {
        Asset a = new Asset(rs.getString("asset_tag"));
        a.setCategory(rs.getString("category"));
        a.setMake(rs.getString("make"));
        a.setModel(rs.getString("model"));
        a.setSerialNumber(rs.getString("serial_number"));
        a.setPurchaseDate(date(rs, "purchase_date"));
        a.setPurchaseCost(rs.getBigDecimal("purchase_cost"));
        a.setWarrantyExpiry(date(rs, "warranty_expiry"));
        a.setCondition(rs.getString("condition"));
        a.setAssetStatus(AssetStatus.valueOf(rs.getString("asset_status")));
        a.setLocation(rs.getString("location"));
        return a;
    }

    static AssetAllocation mapAllocation(ResultSet rs, Asset asset, Employee emp) throws SQLException {
        Map<String, Object> details = new HashMap<>();
        details.put("date", date(rs, "allocation_date"));
        details.put("type", rs.getString("allocation_type"));
        details.put("expectedReturnDate", date(rs, "expected_return_date"));
        details.put("conditionAtIssue", rs.getString("condition_at_issue"));
        details.put("remarks", rs.getString("remarks"));
        AssetAllocation al = new AssetAllocation(asset, emp, details);
        al.setAllocationId(rs.getString("allocation_id"));
        al.setReturnDate(date(rs, "return_date"));
        al.setConditionAtReturn(rs.getString("condition_at_return"));
        return al;
    }

    private static final String ALLOCATION_SELECT = "select al.*, a.category, a.make, a.model, a.serial_number, "
            + "a.asset_status, a.condition, a.location, a.purchase_date, a.purchase_cost, a.warranty_expiry, "
            + "e.full_name from asset_allocation al join asset a on a.asset_tag = al.asset_tag "
            + "join employee e on e.employee_id = al.employee_id";

    /** Temporary allocations whose expected return date has passed and that are not yet returned. */
    public List<AssetAllocation> findOverdueTemporaryAllocations() {
        return query(ALLOCATION_SELECT + " where al.allocation_type = 'Temporary' and al.return_date is null "
                + "and al.expected_return_date < ? order by al.expected_return_date",
                rs -> mapAllocation(rs, mapAsset(rs), new Employee(rs.getString("employee_id"), rs.getString("full_name"))),
                LocalDate.now());
    }

    /** Allocations that have not been returned yet, oldest first. */
    public List<AssetAllocation> findOpenAllocations() {
        return query(ALLOCATION_SELECT + " where al.return_date is null order by al.allocation_date, al.allocation_id",
                rs -> mapAllocation(rs, mapAsset(rs), new Employee(rs.getString("employee_id"), rs.getString("full_name"))));
    }

    public void closeAllocation(AssetAllocation a) {
        execute("update asset_allocation set return_date = ?, condition_at_return = ? where allocation_id = ?",
                a.getReturnDate(), a.getConditionAtReturn(), a.getAllocationId());
    }

    /** First asset matching every criterion that was given; null when nothing matches or nothing was given. */
    public Asset search(String assetTag, String serialNumber, String category) {
        StringBuilder sql = new StringBuilder(baseSelect() + " where true");
        List<Object> params = new ArrayList<>();
        if (assetTag != null && !assetTag.isBlank()) {
            sql.append(" and lower(t.asset_tag) = lower(?)");
            params.add(assetTag.trim());
        }
        if (serialNumber != null && !serialNumber.isBlank()) {
            sql.append(" and lower(t.serial_number) = lower(?)");
            params.add(serialNumber.trim());
        }
        if (category != null && !category.isBlank()) {
            sql.append(" and lower(t.category) = lower(?)");
            params.add(category.trim());
        }
        if (params.isEmpty()) {
            return null;
        }
        sql.append(" order by (t.asset_status = 'AVAILABLE') desc, t.asset_tag limit 1");
        Asset asset = queryOne(sql.toString(), this::mapRow, params.toArray());
        if (asset != null) {
            loadDetails(asset);
        }
        return asset;
    }

    /** Allocation history and event history of the asset. */
    private void loadDetails(Asset asset) {
        asset.getAllocations().addAll(query(ALLOCATION_SELECT + " where al.asset_tag = ? order by al.allocation_date",
                rs -> mapAllocation(rs, asset, new Employee(rs.getString("employee_id"), rs.getString("full_name"))),
                asset.getAssetTag()));
        asset.getHistory().addAll(query("select * from asset_history where asset_tag = ? order by event_date", rs -> {
            AssetHistory h = new AssetHistory(rs.getString("event_type"),
                    enumOf(AssetStatus.class, rs.getString("old_status")),
                    enumOf(AssetStatus.class, rs.getString("new_status")));
            h.setHistoryId(rs.getLong("history_id"));
            h.setEventDate(dateTime(rs, "event_date"));
            h.setRemarks(rs.getString("remarks"));
            h.setAsset(asset);
            return h;
        }, asset.getAssetTag()));
    }

    /** SELECT ... FOR UPDATE: blocks a second allocation of the same asset until this transaction ends. */
    public Asset lockForUpdate(String assetTag) {
        return queryOne(baseSelect() + " where t.asset_tag = ? for update", this::mapRow, assetTag);
    }

    public void saveAllocation(AssetAllocation a) {
        execute("insert into asset_allocation (allocation_id, asset_tag, employee_id, allocation_date, allocation_type, "
                + "expected_return_date, return_date, condition_at_issue, condition_at_return, remarks) "
                + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", a.getAllocationId(), a.getAsset().getAssetTag(),
                a.getEmployee().getEmployeeId(), a.getAllocationDate(), a.getAllocationType(), a.getExpectedReturnDate(),
                a.getReturnDate(), a.getConditionAtIssue(), a.getConditionAtReturn(), a.getRemarks());
    }

    public void saveHistory(AssetHistory h) {
        h.setHistoryId(insertReturningId("insert into asset_history (asset_tag, event_type, event_date, old_status, "
                + "new_status, remarks) values (?, ?, ?, ?, ?, ?) returning history_id", h.getAsset().getAssetTag(),
                h.getEventType(), h.getEventDate(), h.getOldStatus(), h.getNewStatus(), h.getRemarks()));
    }

    @Override
    public void update(Asset a) {
        execute("update asset set asset_status = ?, condition = ?, location = ? where asset_tag = ?",
                a.getAssetStatus(), a.getCondition(), a.getLocation(), a.getAssetTag());
    }
}
