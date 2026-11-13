package optima.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import optima.model.Employee;
import optima.model.Request;
import optima.model.RequestStatusHistory;
import optima.model.StatusHistoryEntry;
import optima.model.UserAccount;
import optima.model.enums.Priority;
import optima.model.enums.RequestStatus;

public class RequestDAO extends WorkflowRepository<Request> {
    public RequestDAO() {
        super("request", "ticket_number", "request_status_history");
    }

    @Override
    protected String baseSelect() {
        return "select t.*, e.full_name as requester_name, u.username as requester_username, d.department_name, "
                + "d.department_code from request t join employee e on e.employee_id = t.requester_id "
                + "join department d on d.department_id = t.department_id "
                + "left join user_account u on u.employee_id = t.requester_id";
    }

    @Override
    protected Request mapRow(ResultSet rs) throws SQLException {
        Request r = new Request(rs.getString("ticket_number"), rs.getString("description"),
                DepartmentDAO.ref(rs, "department_id"));
        r.setStatus(RequestStatus.valueOf(rs.getString("status")));
        r.setSubmittedAt(dateTime(rs, "submitted_at"));
        r.setClosedAt(dateTime(rs, "closed_at"));
        r.setVersion(rs.getInt("version"));
        r.setRequestType(rs.getString("request_type"));
        r.setCategory(rs.getString("category"));
        r.setSubject(rs.getString("subject"));
        r.setLocation(rs.getString("location"));
        r.setPriority(Priority.valueOf(rs.getString("priority")));
        r.setConfidential(rs.getBoolean("is_confidential"));
        r.setDraft(rs.getBoolean("is_draft"));
        int hours = rs.getInt("target_response_hours");
        r.setTargetResponseTime(rs.wasNull() ? null : Duration.ofHours(hours));
        long minutes = rs.getLong("resolution_minutes");
        r.setResolutionDuration(rs.wasNull() ? null : Duration.ofMinutes(minutes));
        r.setResolutionRemarks(rs.getString("resolution_remarks"));
        int rating = rs.getInt("rating");
        r.setRating(rs.wasNull() ? null : rating);
        Employee requester = new Employee(rs.getString("requester_id"), rs.getString("requester_name"));
        requester.setAccount(userRef(rs.getString("requester_username")));
        r.setRequester(requester);
        r.setAssignedManager(userRef(rs.getString("assigned_manager")));
        return r;
    }

    @Override
    protected StatusHistoryEntry newHistory(RequestStatus oldStatus, RequestStatus newStatus, UserAccount by) {
        return new RequestStatusHistory(oldStatus, newStatus, by);
    }

    /** Request categories are the configured routing rules (settings named ROUTING.<category>). */
    public List<String> findCategories() {
        return query("select substring(config_key from 9) from system_config where config_key like 'ROUTING.%' "
                + "and is_active order by 1", rs -> rs.getString(1));
    }

    /** Ticket, attachments and first status-history entry are stored in one transaction. */
    public void saveWithHistory(Request r, RequestStatusHistory h) {
        inTransaction(() -> {
            execute("insert into request (ticket_number, status, submitted_at, closed_at, version, request_type, category, "
                    + "subject, description, location, priority, is_confidential, is_draft, target_response_hours, "
                    + "requester_id, department_id, referenced_item) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    r.getNumber(), r.getStatus(), r.getSubmittedAt(), r.getClosedAt(), r.getVersion(), r.getRequestType(),
                    r.getCategory(), r.getSubject(), r.getDescription(), r.getLocation(), r.getPriority(),
                    r.isConfidential(), r.isDraft(),
                    r.getTargetResponseTime() == null ? null : (int) r.getTargetResponseTime().toHours(),
                    r.getRequester().getEmployeeId(), r.getDepartment().getDepartmentId(),
                    r.getReferencedItem() == null ? null : r.getReferencedItem().getNumber());
            saveAttachments(r);
            h.setItemNumber(r.getNumber());
            saveHistory(h);
        });
    }

    public List<Request> findByEmployee(String employeeId) {
        return query(baseSelect() + " where t.requester_id = ? order by t.submitted_at desc", this::mapRow, employeeId);
    }

    /** Only the requester's own ticket is returned (with timeline and attachments). */
    public Request findOwnByTicket(String ticketNumber, String employeeId) {
        return withChildren(queryOne(baseSelect() + " where t.ticket_number = ? and t.requester_id = ?", this::mapRow,
                ticketNumber, employeeId));
    }

    /**
     * Open tickets the manager may handle, by priority then age. A manager whose REQUEST_QUEUE
     * permission is scoped to one department (IT Manager -> IT Support) only sees that department.
     */
    public List<Request> findOpenQueue(UserAccount manager) {
        String scope = manager.getRole().getPermissions().stream()
                .filter(p -> "REQUEST_QUEUE".equalsIgnoreCase(p.getModuleName())).map(p -> p.getScope())
                .findFirst().orElse("ALL");
        StringBuilder sql = new StringBuilder(baseSelect()
                + " where t.status in ('PENDING', 'IN_REVIEW') and t.is_draft = false");
        List<Object> params = new ArrayList<>();
        if (!"ALL".equalsIgnoreCase(scope)) {
            sql.append(" and lower(d.department_name) = lower(?)");
            params.add(scope);
        }
        sql.append(" order by case t.priority when 'HIGH' then 0 when 'MEDIUM' then 1 else 2 end, t.submitted_at");
        return query(sql.toString(), this::mapRow, params.toArray());
    }

    public Request findByTicket(String ticketNumber) {
        return withChildren(findById(ticketNumber));
    }

    private Request withChildren(Request r) {
        if (r != null) {
            loadHistory(r);
            loadAttachments(r);
        }
        return r;
    }

    /** Optimistic locking: fails (returns false) when another manager changed the ticket meanwhile. */
    public boolean updateWithVersion(Request r) {
        int updated = execute("update request set status = ?, closed_at = ?, resolution_minutes = ?, "
                + "resolution_remarks = ?, assigned_manager = ?, version = version + 1 "
                + "where ticket_number = ? and version = ?", r.getStatus(), r.getClosedAt(),
                r.getResolutionDuration() == null ? null : r.getResolutionDuration().toMinutes(),
                r.getResolutionRemarks(), username(r.getAssignedManager()), r.getNumber(), r.getVersion());
        if (updated == 1) {
            r.setVersion(r.getVersion() + 1);
        }
        return updated == 1;
    }

    /** Stores the requester's rating. */
    @Override
    public void update(Request r) {
        execute("update request set rating = ? where ticket_number = ?", r.getRating(), r.getNumber());
    }
}
