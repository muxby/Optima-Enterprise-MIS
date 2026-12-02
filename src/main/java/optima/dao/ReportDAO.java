package optima.dao;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import optima.model.Department;
import optima.model.OperationalReport;
import optima.model.ReportCriteria;
import optima.model.ReportData;
import optima.model.ReportDefinition;
import optima.model.enums.ReportType;

/** Read-only aggregation queries behind the operational reports (UC-14). */
public class ReportDAO extends JdbcRepository<OperationalReport, String> {
    public ReportDAO() {
        super("operational_report", "report_id");
    }

    /** SQL text built together with its parameters, so optional filters stay in the right order. */
    private static final class Sql {
        private final StringBuilder text = new StringBuilder();
        private final List<Object> params = new ArrayList<>();

        Sql add(String fragment, Object... values) {
            text.append(fragment);
            params.addAll(Arrays.asList(values));
            return this;
        }

        /** Optional department filter on the given column. */
        Sql dept(String column, ReportCriteria c) {
            if (!c.getDepartments().isEmpty()) {
                String placeholders = String.join(", ", java.util.Collections.nCopies(c.getDepartments().size(), "?"));
                text.append(" and ").append(column).append(" in (").append(placeholders).append(")");
                for (Department d : c.getDepartments()) {
                    params.add(d.getDepartmentId());
                }
            }
            return this;
        }
    }

    @Override
    protected String baseSelect() {
        return "select t.*, f.report_name, f.report_type from operational_report t "
                + "join report_definition f on f.definition_id = t.definition_id";
    }

    @Override
    protected OperationalReport mapRow(ResultSet rs) throws SQLException {
        ReportDefinition def = new ReportDefinition(rs.getString("definition_id"), rs.getString("report_name"),
                ReportType.valueOf(rs.getString("report_type")));
        OperationalReport r = new OperationalReport(def, null, new ReportData());
        r.setReportId(rs.getString("report_id"));
        r.setPeriodStart(date(rs, "period_start"));
        r.setPeriodEnd(date(rs, "period_end"));
        r.setGeneratedAt(dateTime(rs, "generated_at"));
        r.setOutputFormat(rs.getString("output_format"));
        r.setFileLocation(rs.getString("file_location"));
        r.setGeneratedBy(userRef(rs.getString("generated_by")));
        return r;
    }

    private ReportDefinition mapDefinition(ResultSet rs) throws SQLException {
        ReportDefinition d = new ReportDefinition(rs.getString("definition_id"), rs.getString("report_name"),
                ReportType.valueOf(rs.getString("report_type")));
        d.setDescription(rs.getString("description"));
        d.setDataSources(rs.getString("data_sources"));
        d.setActive(rs.getBoolean("is_active"));
        return d;
    }

    public List<ReportDefinition> findActiveDefinitions() {
        return query("select * from report_definition where is_active order by definition_id", this::mapDefinition);
    }

    public ReportDefinition findDefinition(ReportType type) {
        return queryOne("select * from report_definition where report_type = ? and is_active", this::mapDefinition, type);
    }

    /** Records that a report was printed or exported. */
    @Override
    public void save(OperationalReport r) {
        execute("insert into operational_report (report_id, definition_id, period_start, period_end, generated_at, "
                + "output_format, file_location, generated_by) values (?, ?, ?, ?, ?, ?, ?, ?) "
                + "on conflict (report_id) do update set output_format = excluded.output_format, "
                + "file_location = excluded.file_location", r.getReportId(), r.getDefinition().getDefinitionId(),
                r.getPeriodStart(), r.getPeriodEnd(), r.getGeneratedAt(), r.getOutputFormat(), r.getFileLocation(),
                username(r.getGeneratedBy()));
    }

    // ------------------------------------------------------------------ aggregation

    /** Key figures and breakdown of one report definition for the period and departments of the criteria. */
    public ReportData aggregate(String definitionKey, ReportCriteria c) {
        ReportData data = new ReportData();
        LocalDate from = c.getPeriodStart();
        LocalDate to = c.getPeriodEnd();
        LocalDateTime fromTs = from.atStartOfDay();
        LocalDateTime toTs = to.plusDays(1).atStartOfDay();
        switch (definitionKey) {
            case "WORKFORCE_ATTENDANCE":
                figures(data, new Sql().add("select count(*) filter (where e.employment_status <> 'EXITED' "
                        + "and e.joining_date <= ?) as \"Active employees\", count(*) filter (where e.joining_date "
                        + "between ? and ?) as \"New joiners\" from employee e where true", to, from, to)
                        .dept("e.department_id", c));
                figures(data, new Sql().add("select count(*) filter (where a.attendance_status = 'Present') as \"Present days\", "
                        + "count(*) filter (where a.attendance_status = 'Late') as \"Late days\", "
                        + "count(*) filter (where a.attendance_status = 'Absent') as \"Absent days\", "
                        + "coalesce(round(avg(a.hours_worked) filter (where a.attendance_status <> 'Absent'), 2), 0) "
                        + "as \"Average hours worked per day\" from attendance a join employee e "
                        + "on e.employee_id = a.employee_id where a.attendance_date between ? and ?", from, to)
                        .dept("e.department_id", c));
                breakdown(data, "Headcount by department", new Sql().add("select d.department_name, count(*) "
                        + "from employee e join department d on d.department_id = e.department_id "
                        + "where e.employment_status <> 'EXITED' and e.joining_date <= ?", to)
                        .dept("e.department_id", c).add(" group by 1 order by 1"));
                break;
            case "REQUEST_RESOLUTION":
                figures(data, new Sql().add("select count(*) as \"Requests submitted\", "
                        + "count(*) filter (where r.status = 'RESOLVED') as \"Requests resolved\", "
                        + "count(*) filter (where r.status = 'REJECTED') as \"Requests rejected\", "
                        + "count(*) filter (where r.status in ('PENDING', 'IN_REVIEW')) as \"Requests still open\", "
                        + "coalesce(round(avg(r.resolution_minutes) filter (where r.status = 'RESOLVED') / 60.0, 1), 0) "
                        + "as \"Average resolution hours\", coalesce(round(avg(r.rating), 2), 0) as \"Average rating\" "
                        + "from request r where r.submitted_at >= ? and r.submitted_at < ?", fromTs, toTs)
                        .dept("r.department_id", c));
                breakdown(data, "Requests by department", new Sql().add("select d.department_name, count(*) "
                        + "from request r join department d on d.department_id = r.department_id "
                        + "where r.submitted_at >= ? and r.submitted_at < ?", fromTs, toTs)
                        .dept("r.department_id", c).add(" group by 1 order by 1"));
                break;
            case "ASSET_INVENTORY":
                figures(data, new Sql().add("select (select count(*) from asset) as \"Total assets\", "
                        + "(select count(*) from asset where asset_status = 'AVAILABLE') as \"Assets available\", "
                        + "(select count(*) from asset where asset_status = 'ALLOCATED') as \"Assets allocated\", "
                        + "(select count(*) from asset where asset_status = 'UNDER_REPAIR') as \"Assets under repair\", "
                        + "(select count(*) from asset_allocation al join employee e on e.employee_id = al.employee_id "
                        + "where al.allocation_date between ? and ?", from, to).dept("e.department_id", c)
                        .add(") as \"Allocations in period\", (select count(*) from stock_item s where s.is_active "
                        + "and s.quantity_on_hand <= s.reorder_level) as \"Low-stock items\", "
                        + "(select count(*) from stock_movement m where m.entry_date between ? and ?) "
                        + "as \"Stock movements in period\"", from, to));
                breakdown(data, "Assets held by department", new Sql().add("select d.department_name, count(*) "
                        + "from asset_allocation al join employee e on e.employee_id = al.employee_id "
                        + "join department d on d.department_id = e.department_id where al.return_date is null")
                        .dept("e.department_id", c).add(" group by 1 order by 1"));
                break;
            case "ROOM_UTILISATION":
                figures(data, new Sql().add("select count(*) as \"Room bookings\", "
                        + "coalesce(round(sum((strftime('%s', b.end_time) - strftime('%s', b.start_time)) / 3600.0), 1), 0) "
                        + "as \"Booked hours\", count(distinct b.room_id) as \"Rooms used\", "
                        + "coalesce(round(avg(b.attendee_count), 1), 0) as \"Average attendees\" "
                        + "from room_booking b join employee e on e.employee_id = b.organiser_id "
                        + "where b.booking_status = 'CONFIRMED' and b.booking_date between ? and ?", from, to)
                        .dept("e.department_id", c));
                breakdown(data, "Bookings by room", new Sql().add("select r.room_name, count(*) from room_booking b "
                        + "join room r on r.room_id = b.room_id join employee e on e.employee_id = b.organiser_id "
                        + "where b.booking_status = 'CONFIRMED' and b.booking_date between ? and ?", from, to)
                        .dept("e.department_id", c).add(" group by 1 order by 1"));
                break;
            case "PETTY_CASH_REIMBURSEMENTS":
                figures(data, new Sql().add("select (select " + NET_AMOUNT + " " + NET_FROM + " where "
                        + kindIs("DISBURSEMENT") + " and t.entry_date between ? and ?", from, to)
                        .dept("t.department_id", c)
                        .add(") as \"Petty cash disbursed\", (select " + NET_AMOUNT + " " + NET_FROM + " where "
                        + kindIs("REPLENISHMENT") + " and t.entry_date between ? and ?) "
                        + "as \"Petty cash replenished\", (select current_balance from petty_cash_fund order by fund_id "
                        + "limit 1) as \"Current fund balance\", (select count(*) from reimbursement_claim c "
                        + "where c.submitted_at >= ? and c.submitted_at < ?", from, to, fromTs, toTs)
                        .dept("c.department_id", c)
                        .add(") as \"Claims submitted\", (select count(*) from reimbursement_claim c "
                        + "where c.status = 'RESOLVED' and c.submitted_at >= ? and c.submitted_at < ?", fromTs, toTs)
                        .dept("c.department_id", c)
                        .add(") as \"Claims paid\", (select coalesce(sum(c.approved_amount), 0) from reimbursement_claim c "
                        + "where c.status = 'RESOLVED' and c.submitted_at >= ? and c.submitted_at < ?", fromTs, toTs)
                        .dept("c.department_id", c).add(") as \"Amount reimbursed\""));
                breakdown(data, "Disbursements by department", new Sql().add("select coalesce(d.department_name, "
                        + "'Unassigned'), " + NET_AMOUNT + " " + NET_FROM + " left join department d "
                        + "on d.department_id = t.department_id where " + kindIs("DISBURSEMENT")
                        + " and t.entry_date between ? and ?", from, to).dept("t.department_id", c)
                        .add(" group by 1 order by 1"));
                break;
            default:
                throw new IllegalArgumentException("Unknown report definition: " + definitionKey);
        }
        data.getCharts().add("Key figures");
        data.getCharts().add(data.getBreakdownTitle());
        return data;
    }

    /**
     * Petty cash rows joined to the transaction a REVERSAL cancels (o), so that a reversal counts
     * against the kind of transaction it reverses.
     */
    private static final String NET_FROM = "from petty_cash_transaction t left join petty_cash_transaction o "
            + "on t.transaction_type = 'REVERSAL' and o.voucher_number = t.bill_reference";
    /** Amount net of reversals: a reversal subtracts what the original added. */
    private static final String NET_AMOUNT = "coalesce(sum(case when t.transaction_type = 'REVERSAL' then -t.amount "
            + "else t.amount end), 0)";

    /** Transactions of the given kind, including the reversals of such transactions. */
    private static String kindIs(String type) {
        return "(t.transaction_type = '" + type + "' or o.transaction_type = '" + type + "')";
    }

    /** Every column of the single result row becomes a key figure named after its label. */
    private void figures(ReportData data, Sql sql) {
        query(sql.text.toString(), rs -> {
            ResultSetMetaData md = rs.getMetaData();
            for (int i = 1; i <= md.getColumnCount(); i++) {
                data.figure(md.getColumnLabel(i), rs.getBigDecimal(i));
            }
            return data;
        }, sql.params.toArray());
    }

    private void breakdown(ReportData data, String title, Sql sql) {
        data.setBreakdownTitle(title);
        query(sql.text.toString(), rs -> data.getDepartmentBreakdown().put(rs.getString(1), rs.getDouble(2)),
                sql.params.toArray());
    }

    // ------------------------------------------------------------------ drill-down

    /** Read-only records behind a key figure, at most 500 rows (each row is a Map of column -> value). */
    public List<Object> findUnderlying(String figure, ReportCriteria c) {
        String f = figure == null ? "" : figure.toLowerCase();
        LocalDate from = c.getPeriodStart();
        LocalDate to = c.getPeriodEnd();
        LocalDateTime fromTs = from.atStartOfDay();
        LocalDateTime toTs = to.plusDays(1).atStartOfDay();
        Sql sql = new Sql();
        if (f.contains("joiner") || f.contains("employee")) {
            sql.add("select e.employee_id as \"Employee ID\", e.full_name as \"Name\", d.department_name as \"Department\", "
                    + "e.joining_date as \"Joined\", e.employment_status as \"Status\" from employee e "
                    + "join department d on d.department_id = e.department_id where e.employment_status <> 'EXITED'");
            if (f.contains("joiner")) {
                sql.add(" and e.joining_date between ? and ?", from, to);
            } else {
                sql.add(" and e.joining_date <= ?", to);
            }
            sql.dept("e.department_id", c).add(" order by e.full_name");
        } else if (f.contains("days") || f.contains("hours worked")) {
            sql.add("select a.attendance_date as \"Date\", e.full_name as \"Employee\", a.attendance_status as \"Status\", "
                    + "a.check_in as \"In\", a.check_out as \"Out\", a.hours_worked as \"Hours\", a.late_minutes as \"Late (min)\" "
                    + "from attendance a join employee e on e.employee_id = a.employee_id "
                    + "where a.attendance_date between ? and ?", from, to);
            for (String status : new String[] {"Present", "Late", "Absent"}) {
                if (f.startsWith(status.toLowerCase())) {
                    sql.add(" and a.attendance_status = ?", status);
                }
            }
            sql.dept("e.department_id", c).add(" order by a.attendance_date desc, e.full_name");
        } else if (f.contains("request") || f.contains("resolution") || f.contains("rating")) {
            sql.add("select r.ticket_number as \"Ticket\", r.subject as \"Subject\", r.category as \"Category\", "
                    + "r.priority as \"Priority\", r.status as \"Status\", r.submitted_at as \"Submitted\", "
                    + "r.closed_at as \"Closed\", r.rating as \"Rating\" from request r "
                    + "where r.submitted_at >= ? and r.submitted_at < ?", fromTs, toTs);
            if (f.contains("resolved") || f.contains("resolution")) {
                sql.add(" and r.status = 'RESOLVED'");
            } else if (f.contains("rejected")) {
                sql.add(" and r.status = 'REJECTED'");
            } else if (f.contains("open")) {
                sql.add(" and r.status in ('PENDING', 'IN_REVIEW')");
            } else if (f.contains("rating")) {
                sql.add(" and r.rating is not null");
            }
            sql.dept("r.department_id", c).add(" order by r.submitted_at desc");
        } else if (f.contains("allocation")) {
            sql.add("select al.allocation_id as \"Allocation\", al.asset_tag as \"Asset\", e.full_name as \"Employee\", "
                    + "al.allocation_date as \"Date\", al.allocation_type as \"Type\", al.return_date as \"Returned\" "
                    + "from asset_allocation al join employee e on e.employee_id = al.employee_id "
                    + "where al.allocation_date between ? and ?", from, to).dept("e.department_id", c)
                    .add(" order by al.allocation_date desc");
        } else if (f.contains("asset")) {
            sql.add("select a.asset_tag as \"Asset\", a.category as \"Category\", a.make || ' ' || a.model as \"Make / Model\", "
                    + "a.serial_number as \"Serial\", a.asset_status as \"Status\", a.location as \"Location\" from asset a where true");
            if (f.contains("available")) {
                sql.add(" and a.asset_status = 'AVAILABLE'");
            } else if (f.contains("allocated")) {
                sql.add(" and a.asset_status = 'ALLOCATED'");
            } else if (f.contains("repair")) {
                sql.add(" and a.asset_status = 'UNDER_REPAIR'");
            }
            sql.add(" order by a.asset_tag");
        } else if (f.contains("low-stock")) {
            sql.add("select s.item_code as \"Item\", s.item_name as \"Name\", s.quantity_on_hand as \"On hand\", "
                    + "s.reorder_level as \"Reorder level\", s.unit_of_measure as \"Unit\" from stock_item s "
                    + "where s.is_active and s.quantity_on_hand <= s.reorder_level order by s.item_name");
        } else if (f.contains("stock")) {
            sql.add("select m.entry_date as \"Date\", m.item_code as \"Item\", m.movement_type as \"Type\", "
                    + "m.quantity as \"Quantity\", m.balance_after as \"Balance after\", m.recorded_by as \"Recorded by\" "
                    + "from stock_movement m where m.entry_date between ? and ? order by m.recorded_at desc", from, to);
        } else if (f.contains("room") || f.contains("book") || f.contains("attendee")) {
            sql.add("select b.booking_id as \"Booking\", r.room_name as \"Room\", b.booking_date as \"Date\", "
                    + "b.start_time as \"From\", b.end_time as \"To\", b.title as \"Title\", e.full_name as \"Organiser\", "
                    + "b.attendee_count as \"Attendees\" from room_booking b join room r on r.room_id = b.room_id "
                    + "join employee e on e.employee_id = b.organiser_id where b.booking_status = 'CONFIRMED' "
                    + "and b.booking_date between ? and ?", from, to).dept("e.department_id", c)
                    .add(" order by b.booking_date desc, b.start_time");
        } else if (f.contains("claim") || f.contains("reimbursed")) {
            sql.add("select c.claim_number as \"Claim\", e.full_name as \"Employee\", c.expense_category as \"Category\", "
                    + "c.amount as \"Claimed\", c.approved_amount as \"Approved\", c.status as \"Status\", "
                    + "c.voucher_number as \"Voucher\" from reimbursement_claim c join employee e "
                    + "on e.employee_id = c.claimant_id where c.submitted_at >= ? and c.submitted_at < ?", fromTs, toTs);
            if (f.contains("paid") || f.contains("reimbursed")) {
                sql.add(" and c.status = 'RESOLVED'");
            }
            sql.dept("c.department_id", c).add(" order by c.submitted_at desc");
        } else {
            sql.add("select t.voucher_number as \"Voucher\", t.entry_date as \"Date\", t.transaction_type as \"Type\", "
                    + "t.amount as \"Amount\", t.category as \"Category\", t.payee_name as \"Payee\", "
                    + "t.balance_after as \"Balance after\" " + NET_FROM
                    + " where t.entry_date between ? and ?", from, to);
            if (f.contains("disbursed")) {
                sql.add(" and " + kindIs("DISBURSEMENT")).dept("t.department_id", c);
            } else if (f.contains("replenished")) {
                sql.add(" and " + kindIs("REPLENISHMENT"));
            }
            sql.add(" order by t.recorded_at desc");
        }
        sql.add(" limit 500");
        return new ArrayList<>(rows(sql.text.toString(), sql.params.toArray()));
    }
}
