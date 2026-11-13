package optima.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import optima.model.StockItem;
import optima.model.StockMovement;
import optima.model.enums.MovementType;

public class StockDAO extends JdbcRepository<StockItem, String> {
    public StockDAO() {
        super("stock_item", "item_code");
    }

    @Override
    protected String baseSelect() {
        return "select t.*, d.department_name, d.department_code from stock_item t "
                + "left join department d on d.department_id = t.department_id";
    }

    @Override
    protected StockItem mapRow(ResultSet rs) throws SQLException {
        StockItem s = new StockItem(rs.getString("item_code"), rs.getString("item_name"));
        s.setCategory(rs.getString("category"));
        s.setUnitOfMeasure(rs.getString("unit_of_measure"));
        s.setQuantityOnHand(rs.getInt("quantity_on_hand"));
        s.setReorderLevel(rs.getInt("reorder_level"));
        s.setActive(rs.getBoolean("is_active"));
        s.setDepartment(DepartmentDAO.ref(rs, "department_id"));
        return s;
    }

    /** Active items of one department's store, or of every store when departmentId is null. */
    public List<StockItem> findCatalogue(String departmentId) {
        if (departmentId == null) {
            return query(baseSelect() + " where t.is_active order by t.item_name", this::mapRow);
        }
        return query(baseSelect() + " where t.is_active and t.department_id = ? order by t.item_name", this::mapRow,
                departmentId);
    }

    public StockItem findByCodeOrName(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        String q = query.trim();
        return queryOne(baseSelect() + " where lower(t.item_code) = lower(?) or lower(t.item_name) like lower(?) "
                + "order by (lower(t.item_code) = lower(?)) desc, t.item_name limit 1", this::mapRow, q, "%" + q + "%", q);
    }

    /** SELECT ... FOR UPDATE prevents lost updates of the on-hand quantity. */
    public StockItem lockItem(String itemCode) {
        return queryOne("select t.*, null::text as department_name, null::text as department_code from stock_item t "
                + "where t.item_code = ? for update", this::mapRow, itemCode);
    }

    public void saveMovement(StockMovement m) {
        execute("insert into stock_movement (movement_id, item_code, movement_type, quantity, supplier_invoice, "
                + "adjustment_reason, entry_date, balance_after, remarks, recorded_at, recorded_by) "
                + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", m.getEntryId(), m.getItem().getItemCode(), m.getMovementType(),
                m.getQuantity(), m.getSupplierInvoice(), m.getAdjustmentReason(), m.getEntryDate(), m.getBalanceAfter(),
                m.getRemarks(), m.getRecordedAt(), username(m.getRecordedBy()));
    }

    /** The most recent ledger entries of an item. */
    public List<StockMovement> findMovements(StockItem item, int limit) {
        return query("select * from stock_movement where item_code = ? order by recorded_at desc limit ?", rs -> {
            MovementType type = MovementType.valueOf(rs.getString("movement_type"));
            StockMovement m = new StockMovement(type, rs.getInt("quantity"), null, userRef(rs.getString("recorded_by")));
            m.setEntryId(rs.getString("movement_id"));
            m.setSupplierInvoice(rs.getString("supplier_invoice"));
            m.setAdjustmentReason(rs.getString("adjustment_reason"));
            m.setEntryDate(date(rs, "entry_date"));
            m.setBalanceAfter(rs.getBigDecimal("balance_after"));
            m.setRemarks(rs.getString("remarks"));
            m.setRecordedAt(dateTime(rs, "recorded_at"));
            m.setItem(item);
            return m;
        }, item.getItemCode(), limit);
    }

    @Override
    public void update(StockItem s) {
        execute("update stock_item set quantity_on_hand = ?, reorder_level = ?, is_active = ? where item_code = ?",
                s.getQuantityOnHand(), s.getReorderLevel(), s.isActive(), s.getItemCode());
    }
}
