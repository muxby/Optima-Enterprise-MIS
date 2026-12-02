-- =====================================================================
-- Optima - Enterprise Administration & Management Information System
-- SQLite schema + seed data.
-- Safe to re-run: drops and recreates every Optima table.
-- It is safe to re-run: it drops and recreates every Optima table.
-- =====================================================================

pragma foreign_keys = off;

drop table if exists announcement_read;
drop table if exists announcement_department;
drop table if exists announcement;
drop table if exists operational_report;
drop table if exists report_definition;
drop table if exists stock_movement;
drop table if exists stock_item;
drop table if exists claim_verification;
drop table if exists claim_status_history;
drop table if exists reimbursement_claim;
drop table if exists petty_cash_transaction;
drop table if exists petty_cash_fund;
drop table if exists request_status_history;
drop table if exists request_attachment;
drop table if exists request;
drop table if exists room_booking;
drop table if exists room;
drop table if exists asset_history;
drop table if exists asset_allocation;
drop table if exists asset;
drop table if exists attendance_exception;
drop table if exists attendance;
drop table if exists employment_history;
drop table if exists notification;
drop table if exists audit_log;
drop table if exists backup_catalog;
drop table if exists config_history;
drop table if exists system_config;
drop table if exists user_account;
drop table if exists role_permission;
drop table if exists permission;
drop table if exists role;
drop table if exists employee;
drop table if exists designation;
drop table if exists department;
drop table if exists branch;
drop table if exists id_sequence;

-- ---------------------------------------------------------------------
-- Organisation
-- ---------------------------------------------------------------------
create table branch (
    branch_id   text primary key,
    branch_name text not null,
    city        text,
    status      text not null default 'Active'
);

create table department (
    department_id   text primary key,
    department_name text not null unique,
    department_code text not null unique,
    status          text not null default 'Active',
    created_at      timestamp not null default (datetime('now')),
    branch_id       text references branch
);

create table designation (
    designation_id text primary key,
    title          text not null,
    grade          text,
    status         text not null default 'Active',
    department_id  text references department
);

-- ---------------------------------------------------------------------
-- Employee lifecycle
-- ---------------------------------------------------------------------
create table employee (
    employee_id       text primary key,
    full_name         text not null,
    cnic              text not null unique,
    date_of_birth     date,
    contact_number    text,
    address           text,
    emergency_contact text,
    joining_date      date not null,
    employment_type   text,
    employment_status text not null default 'PROBATION',
    biometric_id      text unique,
    exit_clearance    text,
    department_id     text not null references department,
    designation_id    text references designation,
    manager_id        text references employee deferrable initially deferred,
    branch_id         text references branch
);

create table employment_history (
    history_id         integer primary key autoincrement,
    employee_id        text not null references employee on delete cascade,
    effective_date     date not null,
    change_type        text not null,
    remarks            text,
    recorded_at        timestamp not null,
    old_department_id  text references department,
    new_department_id  text references department,
    old_designation_id text references designation,
    new_designation_id text references designation
);

create table attendance (
    attendance_id          integer primary key autoincrement,
    employee_id            text not null references employee on delete cascade,
    attendance_date        date not null,
    check_in               time,
    check_out              time,
    attendance_status      text not null,
    hours_worked           numeric(5,2) default 0,
    late_minutes           int default 0,
    source_punch_reference text,
    unique (employee_id, attendance_date)
);

create table attendance_exception (
    exception_id      integer primary key autoincrement,
    attendance_id     bigint not null references attendance on delete cascade,
    employee_id       text not null references employee on delete cascade,
    exception_type    text not null,
    detected_at       timestamp not null,
    resolution_status text not null default 'Open',
    resolution_reason text,
    resolved_by       text
);

-- ---------------------------------------------------------------------
-- Users & access
-- ---------------------------------------------------------------------
create table role (
    role_id     text primary key,
    role_name   text not null unique,
    description text,
    is_active   boolean not null default true,
    created_at  timestamp not null default (datetime('now'))
);

create table permission (
    permission_id text primary key,
    module_name   text not null,
    action_name   text not null,
    scope         text not null default 'ALL',
    description   text
);

create table role_permission (
    role_id       text not null references role on delete cascade,
    permission_id text not null references permission on delete cascade,
    primary key (role_id, permission_id)
);

create table user_account (
    username             text primary key,
    password_hash        text not null,
    salt                 text not null,
    account_status       text not null default 'PENDING',
    created_at           timestamp not null,
    last_login_at        timestamp,
    failed_login_count   int not null default 0,
    must_change_password boolean not null default true,
    role_id              text not null references role,
    department_id        text references department,
    employee_id          text unique references employee
);

create table audit_log (
    audit_id      integer primary key autoincrement,
    actor         text,
    action        text not null,
    entity_type   text,
    entity_id     text,
    "timestamp"   timestamp not null,
    details       text,
    source_module text
);

create table notification (
    notification_id integer primary key autoincrement,
    recipient       text not null references user_account on delete cascade,
    message         text not null,
    reference       text,
    created_at      timestamp not null,
    is_read         boolean not null default false
);

-- ---------------------------------------------------------------------
-- Configuration & backup
-- ---------------------------------------------------------------------
create table system_config (
    config_id    text primary key,
    config_key   text not null unique,
    config_value text,
    category     text not null,
    data_type    text not null default 'TEXT',
    updated_at   timestamp not null default (datetime('now')),
    is_active    boolean not null default true
);

create table config_history (
    history_id     integer primary key autoincrement,
    config_id      text not null references system_config on delete cascade,
    previous_value text,
    new_value      text,
    changed_at     timestamp not null,
    change_reason  text,
    changed_by     text
);

create table backup_catalog (
    backup_id           text primary key,
    file_name           text not null,
    location            text,
    created_at          timestamp not null,
    file_size           bigint,
    checksum            text,
    verification_status text not null,
    description         text,
    created_by          text
);

-- ---------------------------------------------------------------------
-- IT assets & facilities
-- ---------------------------------------------------------------------
create table asset (
    asset_tag       text primary key,
    category        text not null,
    make            text,
    model           text,
    serial_number   text unique,
    purchase_date   date,
    purchase_cost   numeric(14,2),
    warranty_expiry date,
    condition       text,
    asset_status    text not null default 'AVAILABLE',
    location        text
);

create table asset_allocation (
    allocation_id        text primary key,
    asset_tag            text not null references asset,
    employee_id          text not null references employee,
    allocation_date      date not null,
    allocation_type      text not null,
    expected_return_date date,
    return_date          date,
    condition_at_issue   text,
    condition_at_return  text,
    remarks              text
);

create table asset_history (
    history_id integer primary key autoincrement,
    asset_tag  text not null references asset on delete cascade,
    event_type text not null,
    event_date timestamp not null,
    old_status text,
    new_status text,
    remarks    text
);

create table room (
    room_id    text primary key,
    room_name  text not null,
    capacity   int not null,
    facilities text,
    location   text,
    status     text not null default 'Active'
);

create table room_booking (
    booking_id     text primary key,
    room_id        text not null references room,
    organiser_id   text not null references employee,
    booking_date   date not null,
    start_time     time not null,
    end_time       time not null,
    title          text not null,
    attendee_count int not null,
    notes          text,
    booking_status text not null default 'CONFIRMED',
    created_at     timestamp not null
);
create index room_booking_slot_idx on room_booking (room_id, booking_date);

-- ---------------------------------------------------------------------
-- Petty cash (created before claims because a claim links to its voucher)
-- ---------------------------------------------------------------------
create table petty_cash_fund (
    fund_id                  text primary key,
    current_balance          numeric(14,2) not null,
    float_limit              numeric(14,2) not null,
    single_transaction_limit numeric(14,2) not null,
    low_balance_threshold    numeric(14,2) not null
);

create table petty_cash_transaction (
    voucher_number    text primary key,
    fund_id           text not null references petty_cash_fund,
    transaction_type  text not null,
    amount            numeric(14,2) not null check (amount > 0),
    category          text,
    bill_reference    text,
    entry_date        date not null,
    balance_after     numeric(14,2) not null,
    remarks           text,
    recorded_at       timestamp not null,
    recorded_by       text,
    department_id     text references department,
    payee_employee_id text references employee,
    payee_name        text
);

-- ---------------------------------------------------------------------
-- Requests & reimbursement claims
-- ---------------------------------------------------------------------
create table request (
    ticket_number         text primary key,
    status                text not null,
    submitted_at          timestamp,
    closed_at             timestamp,
    version               int not null default 0,
    request_type          text not null,
    category              text not null,
    subject               text not null,
    description           text,
    location              text,
    priority              text not null,
    is_confidential       boolean not null default false,
    is_draft              boolean not null default false,
    target_response_hours int,
    resolution_minutes    bigint,
    resolution_remarks    text,
    rating                int check (rating between 1 and 5),
    requester_id          text not null references employee,
    department_id         text not null references department,
    assigned_manager      text,
    referenced_item       text
);

create table reimbursement_claim (
    claim_number     text primary key,
    status           text not null,
    submitted_at     timestamp,
    closed_at        timestamp,
    version          int not null default 0,
    expense_category text not null,
    expense_date     date not null,
    amount           numeric(14,2) not null check (amount > 0),
    description      text,
    approved_amount  numeric(14,2),
    remarks          text,
    claimant_id      text not null references employee,
    department_id    text references department,
    approver         text,
    voucher_number   text references petty_cash_transaction,
    referenced_item  text
);

-- Attachments belong to a ticket (request) or to a claim (receipt).
create table request_attachment (
    attachment_id     text primary key,
    owner_number      text not null,
    file_name         text not null,
    file_type         text,
    file_size         bigint,
    storage_reference text,
    uploaded_at       timestamp not null
);
create index request_attachment_owner_idx on request_attachment (owner_number);

create table request_status_history (
    history_id    integer primary key autoincrement,
    ticket_number text not null references request on delete cascade,
    old_status    text,
    new_status    text not null,
    changed_at    timestamp not null,
    remarks       text,
    changed_by    text
);

create table claim_status_history (
    history_id   integer primary key autoincrement,
    claim_number text not null references reimbursement_claim on delete cascade,
    old_status   text,
    new_status   text not null,
    changed_at   timestamp not null,
    remarks      text,
    changed_by   text
);

create table claim_verification (
    verification_id    text primary key,
    claim_number       text not null references reimbursement_claim on delete cascade,
    verification_stage text not null,
    decision           text not null,
    remarks            text,
    verified_at        timestamp not null,
    verifier           text
);

-- ---------------------------------------------------------------------
-- Inventory
-- ---------------------------------------------------------------------
create table stock_item (
    item_code        text primary key,
    item_name        text not null,
    category         text,
    unit_of_measure  text,
    quantity_on_hand int not null default 0 check (quantity_on_hand >= 0),
    reorder_level    int not null default 0,
    is_active        boolean not null default true,
    department_id    text references department
);

create table stock_movement (
    movement_id       text primary key,
    item_code         text not null references stock_item,
    movement_type     text not null,
    quantity          int not null,
    supplier_invoice  text,
    adjustment_reason text,
    entry_date        date not null,
    balance_after     numeric(14,2) not null,
    remarks           text,
    recorded_at       timestamp not null,
    recorded_by       text
);

-- ---------------------------------------------------------------------
-- Communication & reporting
-- ---------------------------------------------------------------------
create table announcement (
    announcement_id    text primary key,
    title              text not null,
    message            text not null,
    category           text,
    audience_type      text not null,
    priority           text not null,
    publish_at         timestamp not null,
    expires_at         date,
    publication_status text not null,
    is_pinned          boolean not null default false,
    author             text,
    branch_id          text references branch
);

create table announcement_department (
    announcement_id text not null references announcement on delete cascade,
    department_id   text not null references department,
    primary key (announcement_id, department_id)
);

create table announcement_read (
    read_receipt_id integer primary key autoincrement,
    announcement_id text not null references announcement on delete cascade,
    employee_id     text not null references employee on delete cascade,
    read_at         timestamp,
    unique (announcement_id, employee_id)
);

create table report_definition (
    definition_id text primary key,
    report_name   text not null,
    report_type   text not null unique,
    description   text,
    data_sources  text,
    is_active     boolean not null default true
);

create table operational_report (
    report_id     text primary key,
    definition_id text not null references report_definition,
    period_start  date not null,
    period_end    date not null,
    generated_at  timestamp not null,
    output_format text,
    file_location text,
    generated_by  text
);

-- Backing table of SequenceGenerator (EMP-2026-0001, REQ-2026-0001, ...).
create table id_sequence (
    prefix     text not null,
    year       int  not null,
    last_value int  not null,
    primary key (prefix, year)
);

-- Security: SQLite runs locally; no server-side Row Level Security block is needed.

-- =====================================================================
-- Seed data
-- =====================================================================
insert into branch values
    ('BR-ISB', 'Head Office', 'Islamabad', 'Active'),
    ('BR-LHR', 'Lahore Branch', 'Lahore', 'Active');

insert into department (department_id, department_name, department_code, status, branch_id) values
    ('DEP-ADM', 'Administration',   'ADM', 'Active', 'BR-ISB'),
    ('DEP-HR',  'Human Resources',  'HR',  'Active', 'BR-ISB'),
    ('DEP-IT',  'IT Support',       'IT',  'Active', 'BR-ISB'),
    ('DEP-FIN', 'Finance',          'FIN', 'Active', 'BR-ISB'),
    ('DEP-EXE', 'Executive Office', 'EXE', 'Active', 'BR-ISB'),
    ('DEP-OPS', 'Operations',       'OPS', 'Active', 'BR-LHR');

insert into designation values
    ('DSG-SYSADM', 'System Administrator', 'G7', 'Active', 'DEP-IT'),
    ('DSG-ITMGR',  'IT Manager',           'G8', 'Active', 'DEP-IT'),
    ('DSG-ITENG',  'Support Engineer',     'G5', 'Active', 'DEP-IT'),
    ('DSG-HRMGR',  'HR Manager',           'G8', 'Active', 'DEP-HR'),
    ('DSG-HROFF',  'HR Officer',           'G5', 'Active', 'DEP-HR'),
    ('DSG-ADMMGR', 'Admin Manager',        'G8', 'Active', 'DEP-ADM'),
    ('DSG-ADMOFF', 'Admin Officer',        'G5', 'Active', 'DEP-ADM'),
    ('DSG-FINMGR', 'Finance Manager',      'G8', 'Active', 'DEP-FIN'),
    ('DSG-ACCT',   'Accountant',           'G5', 'Active', 'DEP-FIN'),
    ('DSG-CEO',    'Chief Executive',      'G10','Active', 'DEP-EXE'),
    ('DSG-OPSOFF', 'Operations Officer',   'G5', 'Active', 'DEP-OPS'),
    ('DSG-OPSLD',  'Operations Lead',      'G6', 'Active', 'DEP-OPS');

insert into employee (employee_id, full_name, cnic, date_of_birth, contact_number, address, emergency_contact,
                      joining_date, employment_type, employment_status, biometric_id, department_id, designation_id,
                      manager_id, branch_id) values
    ('EMP-2020-0001', 'Ayesha Siddiqui', '61101-1000001-2', '1978-03-14', '0300-1000001', 'F-7, Islamabad',  '0300-2000001', '2020-01-06', 'Permanent', 'CONFIRMED', 'BIO-0001', 'DEP-EXE', 'DSG-CEO',    null,            'BR-ISB'),
    ('EMP-2020-0002', 'Bilal Ahmed',     '61101-1000002-1', '1985-07-22', '0300-1000002', 'G-9, Islamabad',  '0300-2000002', '2020-02-03', 'Permanent', 'CONFIRMED', 'BIO-0002', 'DEP-IT',  'DSG-SYSADM', 'EMP-2020-0001', 'BR-ISB'),
    ('EMP-2020-0003', 'Sana Tariq',      '61101-1000003-4', '1984-11-02', '0300-1000003', 'E-11, Islamabad', '0300-2000003', '2020-03-02', 'Permanent', 'CONFIRMED', 'BIO-0003', 'DEP-HR',  'DSG-HRMGR',  'EMP-2020-0001', 'BR-ISB'),
    ('EMP-2021-0004', 'Usman Raza',      '61101-1000004-3', '1986-05-19', '0300-1000004', 'I-8, Islamabad',  '0300-2000004', '2021-01-04', 'Permanent', 'CONFIRMED', 'BIO-0004', 'DEP-IT',  'DSG-ITMGR',  'EMP-2020-0001', 'BR-ISB'),
    ('EMP-2021-0005', 'Hira Malik',      '61101-1000005-6', '1987-09-30', '0300-1000005', 'F-10, Islamabad', '0300-2000005', '2021-02-01', 'Permanent', 'CONFIRMED', 'BIO-0005', 'DEP-ADM', 'DSG-ADMMGR', 'EMP-2020-0001', 'BR-ISB'),
    ('EMP-2021-0006', 'Kamran Sheikh',   '61101-1000006-5', '1983-12-11', '0300-1000006', 'G-11, Islamabad', '0300-2000006', '2021-03-01', 'Permanent', 'CONFIRMED', 'BIO-0006', 'DEP-FIN', 'DSG-FINMGR', 'EMP-2020-0001', 'BR-ISB'),
    ('EMP-2023-0007', 'Zainab Hussain',  '35202-1000007-8', '1996-04-08', '0300-1000007', 'DHA, Lahore',     '0300-2000007', '2023-06-12', 'Permanent', 'CONFIRMED', 'BIO-0007', 'DEP-OPS', 'DSG-OPSOFF', 'EMP-2023-0008', 'BR-LHR'),
    ('EMP-2023-0008', 'Omar Farooq',     '35202-1000008-7', '1990-01-25', '0300-1000008', 'Gulberg, Lahore', '0300-2000008', '2023-01-09', 'Permanent', 'CONFIRMED', 'BIO-0008', 'DEP-OPS', 'DSG-OPSLD',  'EMP-2020-0001', 'BR-LHR'),
    ('EMP-2024-0009', 'Sara Khan',       '61101-1000009-9', '1995-08-17', '0300-1000009', 'F-11, Islamabad', '0300-2000009', '2024-04-15', 'Permanent', 'CONFIRMED', 'BIO-0009', 'DEP-ADM', 'DSG-ADMOFF', 'EMP-2021-0005', 'BR-ISB'),
    ('EMP-2024-0010', 'Hamza Tariq',     '61101-1000010-1', '1997-02-10', '0300-1000010', 'G-10, Islamabad', '0300-2000010', '2024-07-01', 'Permanent', 'CONFIRMED', 'BIO-0010', 'DEP-IT',  'DSG-ITENG',  'EMP-2021-0004', 'BR-ISB');

insert into employment_history (employee_id, effective_date, change_type, remarks, recorded_at, new_department_id, new_designation_id)
select employee_id, joining_date, 'Onboarded', 'Seed record', joining_date || 'T00:00:00', department_id, designation_id from employee;

-- Attendance for the last 90 days of working days (feeds the Workforce & Attendance report;
-- 90 days so that the "change vs previous period" of a 30-day report has a full previous period).
with recursive dates(d, idx) as (
    select date('now', '-90 days'), 1
    union all
    select date(d, '+1 day'), idx + 1 from dates where idx < 90
)
insert into attendance (employee_id, attendance_date, check_in, check_out, attendance_status, hours_worked, late_minutes, source_punch_reference)
select e.employee_id,
       dt.d,
       case when ((length(e.employee_id) * 31 + dt.idx * 17) % 13) = 0 then null
            when ((length(e.employee_id) * 31 + dt.idx * 17) % 5) = 0 then '09:35:00'
            else '08:58:00' end,
       case when ((length(e.employee_id) * 31 + dt.idx * 17) % 13) = 0 then null
            else '18:05:00' end,
       case when ((length(e.employee_id) * 31 + dt.idx * 17) % 13) = 0 then 'Absent'
            when ((length(e.employee_id) * 31 + dt.idx * 17) % 5) = 0 then 'Late'
            else 'Present' end,
       case when ((length(e.employee_id) * 31 + dt.idx * 17) % 13) = 0 then 0
            when ((length(e.employee_id) * 31 + dt.idx * 17) % 5) = 0 then 8.50
            else 9.12 end,
       case when ((length(e.employee_id) * 31 + dt.idx * 17) % 5) = 0
                 and ((length(e.employee_id) * 31 + dt.idx * 17) % 13) <> 0 then 20
            else 0 end,
       'SEED'
from employee e
cross join dates dt
where strftime('%w', dt.d) not in ('0', '6');

insert into role (role_id, role_name, description) values
    ('ROLE-SYSADM', 'System Administrator', 'Manages accounts, settings and backups'),
    ('ROLE-HR',     'HR Manager',           'Maintains employee records'),
    ('ROLE-IT',     'IT Manager',           'Manages IT assets and IT support requests'),
    ('ROLE-ADMIN',  'Admin Manager',        'Handles requests, claims, petty cash, inventory and announcements'),
    ('ROLE-FIN',    'Finance Manager',      'Approves claims and controls petty cash'),
    ('ROLE-EXEC',   'Executive Management', 'Publishes announcements and reviews operational reports'),
    ('ROLE-EMP',    'Employee',             'Self-service portal user');

create temp table _rp (role_name text, module text, action text, scope text);
insert into _rp values
    ('System Administrator', 'USER_ACCESS',      'View',    'ALL'),
    ('System Administrator', 'USER_ACCESS',      'Create',  'ALL'),
    ('System Administrator', 'USER_ACCESS',      'Update',  'ALL'),
    ('System Administrator', 'USER_ACCESS',      'Approve', 'ALL'),
    ('System Administrator', 'CONFIGURATION',    'View',    'ALL'),
    ('System Administrator', 'CONFIGURATION',    'Create',  'ALL'),
    ('System Administrator', 'CONFIGURATION',    'Update',  'ALL'),
    ('System Administrator', 'BACKUP',           'View',    'ALL'),
    ('System Administrator', 'BACKUP',           'Create',  'ALL'),
    ('HR Manager',           'EMPLOYEE_RECORDS', 'View',    'ALL'),
    ('HR Manager',           'EMPLOYEE_RECORDS', 'Create',  'ALL'),
    ('HR Manager',           'EMPLOYEE_RECORDS', 'Update',  'ALL'),
    ('IT Manager',           'ASSET',            'View',    'ALL'),
    ('IT Manager',           'ASSET',            'Create',  'ALL'),
    ('IT Manager',           'ASSET',            'Update',  'ALL'),
    ('IT Manager',           'REQUEST_QUEUE',    'View',    'IT Support'),
    ('IT Manager',           'REQUEST_QUEUE',    'Update',  'IT Support'),
    ('Admin Manager',        'REQUEST_QUEUE',    'View',    'ALL'),
    ('Admin Manager',        'REQUEST_QUEUE',    'Update',  'ALL'),
    ('Admin Manager',        'CLAIM_PROCESSING', 'View',    'ALL'),
    ('Admin Manager',        'CLAIM_PROCESSING', 'Update',  'ALL'),
    ('Admin Manager',        'PETTY_CASH',       'View',    'ALL'),
    ('Admin Manager',        'PETTY_CASH',       'Create',  'ALL'),
    ('Admin Manager',        'INVENTORY',        'View',    'ALL'),
    ('Admin Manager',        'INVENTORY',        'Create',  'ALL'),
    ('Admin Manager',        'INVENTORY',        'Update',  'ALL'),
    ('Admin Manager',        'ANNOUNCEMENT',     'View',    'ALL'),
    ('Admin Manager',        'ANNOUNCEMENT',     'Create',  'ALL'),
    ('Finance Manager',      'CLAIM_PROCESSING', 'View',    'ALL'),
    ('Finance Manager',      'CLAIM_PROCESSING', 'Update',  'ALL'),
    ('Finance Manager',      'CLAIM_PROCESSING', 'Approve', 'ALL'),
    ('Finance Manager',      'PETTY_CASH',       'View',    'ALL'),
    ('Finance Manager',      'PETTY_CASH',       'Create',  'ALL'),
    ('Finance Manager',      'PETTY_CASH',       'Approve', 'ALL'),
    ('Executive Management', 'ANNOUNCEMENT',     'View',    'ALL'),
    ('Executive Management', 'ANNOUNCEMENT',     'Create',  'ALL'),
    ('Executive Management', 'REPORTS',          'View',    'ALL'),
    ('Executive Management', 'REPORTS',          'Create',  'ALL');
-- Every role can use the employee self-service modules.
with
    m(module) as (select 'ROOM_BOOKING' union all select 'REQUEST' union all select 'REIMBURSEMENT'),
    a(action) as (select 'View' union all select 'Create')
insert into _rp
select r.role_name, m.module, a.action, 'OWN'
from role r
cross join m
cross join a;

insert into permission (permission_id, module_name, action_name, scope, description)
select distinct 'PRM-' || module || '-' || upper(action) || '-' || replace(upper(scope), ' ', '_'),
       module, action, scope, action || ' access to ' || module
from _rp;

insert into role_permission (role_id, permission_id)
select r.role_id, 'PRM-' || p.module || '-' || upper(p.action) || '-' || replace(upper(p.scope), ' ', '_')
from _rp p join role r on r.role_name = p.role_name;
drop table _rp;

-- User accounts are created by the application on first start (see README),
-- because passwords are hashed with PBKDF2 in PasswordService.

insert into system_config (config_id, config_key, config_value, category, data_type) values
    ('CFG-001', 'ORG_NAME',                         'Optima Enterprises',                    'Organisation', 'TEXT'),
    ('CFG-002', 'OFFICE_HOURS',                     '09:00-18:00',                           'Organisation', 'TIME_RANGE'),
    ('CFG-003', 'MAX_BOOKING_HOURS',                '4',                                     'Facilities',   'INT'),
    ('CFG-004', 'ROOM_FACILITIES',                  'Projector,Whiteboard,Video Conferencing,Speakerphone', 'Facilities', 'LIST'),
    ('CFG-005', 'ROUTING.Hardware Issue',           'IT Support',                            'Requests',     'TEXT'),
    ('CFG-006', 'ROUTING.Software / Access',        'IT Support',                            'Requests',     'TEXT'),
    ('CFG-007', 'ROUTING.Network',                  'IT Support',                            'Requests',     'TEXT'),
    ('CFG-008', 'ROUTING.Facilities & Maintenance', 'Administration',                        'Requests',     'TEXT'),
    ('CFG-009', 'ROUTING.Office Supplies',          'Administration',                        'Requests',     'TEXT'),
    ('CFG-010', 'ROUTING.HR Query',                 'Human Resources',                       'Requests',     'TEXT'),
    ('CFG-011', 'ROUTING.Finance Query',            'Finance',                               'Requests',     'TEXT'),
    ('CFG-012', 'TARGET.HIGH',                      '4',                                     'Requests',     'INT'),
    ('CFG-013', 'TARGET.MEDIUM',                    '24',                                    'Requests',     'INT'),
    ('CFG-014', 'TARGET.LOW',                       '72',                                    'Requests',     'INT'),
    ('CFG-015', 'MAX_ATTACHMENT_MB',                '5',                                     'Requests',     'INT'),
    ('CFG-016', 'LATE_THRESHOLD',                   '09:15',                                 'Attendance',   'TIME'),
    ('CFG-017', 'CLAIM_CATEGORIES',                 'Travel,Fuel,Meals,Office Supplies,Medical,Other', 'Finance', 'LIST'),
    ('CFG-018', 'CLAIM_LIMIT',                      '25000',                                 'Finance',      'DECIMAL'),
    ('CFG-019', 'CLAIM_WINDOW_DAYS',                '30',                                    'Finance',      'INT'),
    ('CFG-020', 'PETTY_CASH_CATEGORIES',            'Refreshments,Courier,Stationery,Repairs,Transport,Claim Payout,Miscellaneous', 'Finance', 'LIST');

insert into petty_cash_fund values ('FUND-MAIN', 100000.00, 150000.00, 20000.00, 15000.00);

insert into room values
    ('RM-101', 'Boardroom',         16, 'Projector,Video Conferencing,Whiteboard', 'Head Office - 1st Floor', 'Active'),
    ('RM-102', 'Meeting Room A',     8, 'Whiteboard,Speakerphone',                 'Head Office - 1st Floor', 'Active'),
    ('RM-103', 'Meeting Room B',     6, 'Whiteboard',                              'Head Office - 2nd Floor', 'Active'),
    ('RM-201', 'Training Hall',     40, 'Projector,Whiteboard,Speakerphone',       'Head Office - 2nd Floor', 'Active'),
    ('RM-301', 'Lahore Conference', 10, 'Projector,Video Conferencing',            'Lahore Branch',           'Active');

insert into asset values
    ('AST-0001', 'Laptop',  'Dell',    'Latitude 5440',   'SN-DL-5440-001', '2025-01-15', 285000, '2028-01-15', 'New',  'AVAILABLE', 'IT Store'),
    ('AST-0002', 'Laptop',  'Dell',    'Latitude 5440',   'SN-DL-5440-002', '2025-01-15', 285000, '2028-01-15', 'New',  'AVAILABLE', 'IT Store'),
    ('AST-0003', 'Laptop',  'Lenovo',  'ThinkPad T14',    'SN-LN-T14-003',  '2024-06-10', 310000, '2027-06-10', 'Good', 'AVAILABLE', 'IT Store'),
    ('AST-0004', 'Monitor', 'HP',      'E24 G5',          'SN-HP-E24-004',  '2024-06-10',  62000, '2027-06-10', 'Good', 'AVAILABLE', 'IT Store'),
    ('AST-0005', 'Monitor', 'HP',      'E24 G5',          'SN-HP-E24-005',  '2024-06-10',  62000, '2027-06-10', 'Good', 'AVAILABLE', 'IT Store'),
    ('AST-0006', 'Phone',   'Samsung', 'Galaxy A55',      'SN-SM-A55-006',  '2025-03-01',  95000, '2026-03-01', 'New',  'AVAILABLE', 'IT Store'),
    ('AST-0007', 'Printer', 'HP',      'LaserJet M404',   'SN-HP-M404-007', '2023-09-20',  88000, '2025-09-20', 'Fair', 'UNDER_REPAIR', 'Vendor Workshop'),
    ('AST-0008', 'Projector','Epson',  'EB-X51',          'SN-EP-X51-008',  '2022-02-11', 120000, '2024-02-11', 'Poor', 'RETIRED',   'Store');

insert into asset_history (asset_tag, event_type, event_date, old_status, new_status, remarks)
select asset_tag, 'Registered', purchase_date || 'T00:00:00', null, 'AVAILABLE', 'Seed record' from asset;

insert into stock_item values
    ('STK-0001', 'A4 Paper Ream',       'Stationery',  'Ream',   120, 30, true, 'DEP-ADM'),
    ('STK-0002', 'Ballpoint Pen (Blue)', 'Stationery', 'Box',     40, 10, true, 'DEP-ADM'),
    ('STK-0003', 'Printer Toner 59A',   'Consumables', 'Piece',    4,  5, true, 'DEP-ADM'),
    ('STK-0004', 'Whiteboard Marker',   'Stationery',  'Box',     18,  6, true, 'DEP-ADM'),
    ('STK-0005', 'Tea Bags',            'Pantry',      'Box',     25, 10, true, 'DEP-ADM'),
    ('STK-0006', 'Hand Sanitiser 500ml','Janitorial',  'Bottle',   8, 12, true, 'DEP-ADM');

insert into report_definition values
    ('RPT-01', 'Workforce & Attendance',         'WORKFORCE_ATTENDANCE',      'Headcount, joiners and attendance summary',       'employee, attendance',                       true),
    ('RPT-02', 'Request Resolution',             'REQUEST_RESOLUTION',        'Ticket volumes, resolution times and ratings',     'request, request_status_history',            true),
    ('RPT-03', 'Asset & Inventory',              'ASSET_INVENTORY',           'IT asset status and stock levels',                 'asset, asset_allocation, stock_item',        true),
    ('RPT-04', 'Room Utilisation',               'ROOM_UTILISATION',          'Meeting room bookings and booked hours',           'room, room_booking',                         true),
    ('RPT-05', 'Petty Cash & Reimbursements',    'PETTY_CASH_REIMBURSEMENTS', 'Petty cash movements and reimbursement claims',    'petty_cash_transaction, reimbursement_claim', true),
    ('RPT-06', 'Consolidated Summary',           'CONSOLIDATED_SUMMARY',      'Headline figures from every operational report',   'all modules',                                true);

pragma foreign_keys = on;
