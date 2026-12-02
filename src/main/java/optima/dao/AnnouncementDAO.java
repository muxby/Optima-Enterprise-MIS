package optima.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import optima.model.Announcement;
import optima.model.AnnouncementRead;
import optima.model.Branch;
import optima.model.Department;
import optima.model.Employee;
import optima.model.enums.AudienceType;
import optima.model.enums.Priority;

public class AnnouncementDAO extends JdbcRepository<Announcement, String> {
    public AnnouncementDAO() {
        super("announcement", "announcement_id");
    }

    @Override
    protected Announcement mapRow(ResultSet rs) throws SQLException {
        Announcement a = new Announcement(userRef(rs.getString("author")));
        a.setAnnouncementId(rs.getString("announcement_id"));
        a.setContent(rs.getString("title"), rs.getString("message"), rs.getString("category"));
        a.setAudience(AudienceType.valueOf(rs.getString("audience_type")));
        a.setSchedule(Priority.valueOf(rs.getString("priority")), dateTime(rs, "publish_at"), date(rs, "expires_at"));
        a.setPublicationStatus(rs.getString("publication_status"));
        a.setPinned(rs.getBoolean("is_pinned"));
        return a;
    }

    @Override
    public List<Announcement> findAll() {
        return query(baseSelect() + " order by t.publish_at desc limit 100", this::mapRow);
    }

    // ---- recipients -------------------------------------------------------------------------

    /** Design signature: organisation-wide count. Use the overload for the other audiences. */
    public int countRecipients(AudienceType audience) {
        return findRecipients(audience).size();
    }

    public List<Employee> findRecipients(AudienceType audience) {
        return findRecipients(audience, null);
    }

    public int countRecipients(AudienceType audience, Announcement ann) {
        return findRecipients(audience, ann).size();
    }

    /** Active employees the announcement is addressed to. */
    public List<Employee> findRecipients(AudienceType audience, Announcement ann) {
        String select = "select e.employee_id, e.full_name from employee e where e.employment_status <> 'EXITED'";
        RowMapper<Employee> mapper = rs -> new Employee(rs.getString(1), rs.getString(2));
        if (ann == null || audience == null || audience == AudienceType.ORGANISATION) {
            return query(select + " order by e.full_name", mapper);
        }
        switch (audience) {
            case OWN_DEPARTMENT:
                Department own = ann.getAuthor() == null ? null : ann.getAuthor().getDepartment();
                return query(select + " and e.department_id = ? order by e.full_name", mapper,
                        own == null ? null : own.getDepartmentId());
            case SELECTED_DEPARTMENTS:
                List<Department> depts = ann.getTargetDepartments();
                if (depts == null || depts.isEmpty()) {
                    return List.of();
                }
                String placeholders = String.join(", ", java.util.Collections.nCopies(depts.size(), "?"));
                Object[] ids = depts.stream().map(Department::getDepartmentId).toArray();
                return query(select + " and e.department_id in (" + placeholders + ") order by e.full_name", mapper, ids);
            case BRANCH:
                Branch branch = ann.getTargetBranch();
                return query(select + " and e.branch_id = ? order by e.full_name", mapper,
                        branch == null ? null : branch.getBranchId());
            default:
                return query(select + " order by e.full_name", mapper);
        }
    }

    // ---- writing ----------------------------------------------------------------------------

    @Override
    public void save(Announcement a) {
        execute("insert into announcement (announcement_id, title, message, category, audience_type, priority, publish_at, "
                + "expires_at, publication_status, is_pinned, author, branch_id) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                a.getAnnouncementId(), a.getTitle(), a.getMessage(), a.getCategory(), a.getAudienceType(), a.getPriority(),
                a.getPublishAt(), a.getExpiresAt(), a.getPublicationStatus(), a.isPinned(), username(a.getAuthor()),
                a.getTargetBranch() == null ? null : a.getTargetBranch().getBranchId());
        if (a.getAudienceType() == AudienceType.SELECTED_DEPARTMENTS) {
            for (Department d : a.getTargetDepartments()) {
                execute("insert into announcement_department (announcement_id, department_id) values (?, ?)",
                        a.getAnnouncementId(), d.getDepartmentId());
            }
        }
    }

    /** One unread receipt per targeted employee, written as a single JDBC batch. */
    public void saveReadTracking(List<AnnouncementRead> reads) {
        if (reads == null || reads.isEmpty()) {
            return;
        }
        String sql = "insert into announcement_read (announcement_id, employee_id, read_at) values (?, ?, ?) "
                + "on conflict (announcement_id, employee_id) do nothing";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            for (AnnouncementRead r : reads) {
                ps.setString(1, r.getAnnouncementId());
                ps.setString(2, r.getRecipient().getEmployeeId());
                ps.setString(3, r.getReadAt() == null ? null : r.getReadAt().toString());
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            throw new DataAccessException("Could not save the read receipts", e);
        }
    }

    // ---- reading by employees ---------------------------------------------------------------

    /** Announcements currently visible to the employee (published, not expired); pinned first. */
    public List<Announcement> findVisibleFor(Employee employee) {
        return query("select t.*, r.read_receipt_id, r.read_at from announcement t "
                + "join announcement_read r on r.announcement_id = t.announcement_id "
                + "where r.employee_id = ? and t.publish_at <= ? and (t.expires_at is null or t.expires_at >= ?) "
                + "order by t.is_pinned desc, t.publish_at desc limit 50", rs -> {
                    Announcement a = mapRow(rs);
                    AnnouncementRead read = new AnnouncementRead(employee);
                    read.setReadReceiptId(rs.getLong("read_receipt_id"));
                    read.setAnnouncementId(a.getAnnouncementId());
                    read.setReadAt(dateTime(rs, "read_at"));
                    a.getReads().add(read);
                    return a;
                }, employee.getEmployeeId(), LocalDateTime.now(), LocalDate.now());
    }

    public void markRead(AnnouncementRead read) {
        execute("update announcement_read set read_at = ? where read_receipt_id = ? and read_at is null",
                read.getReadAt(), read.getReadReceiptId());
    }
}
