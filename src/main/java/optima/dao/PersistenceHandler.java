package optima.dao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import optima.model.Announcement;
import optima.model.AnnouncementRead;
import optima.model.Asset;
import optima.model.AssetAllocation;
import optima.model.AssetHistory;
import optima.model.AuditLog;
import optima.model.BackupCatalog;
import optima.model.ClaimStatusHistory;
import optima.model.ClaimVerification;
import optima.model.ConfigHistory;
import optima.model.Department;
import optima.model.Employee;
import optima.model.EmploymentHistory;
import optima.model.Notification;
import optima.model.OperationalReport;
import optima.model.PettyCashFund;
import optima.model.PettyCashTransaction;
import optima.model.ReimbursementClaim;
import optima.model.ReportCriteria;
import optima.model.ReportData;
import optima.model.ReportDefinition;
import optima.model.Request;
import optima.model.RequestStatusHistory;
import optima.model.Role;
import optima.model.Room;
import optima.model.RoomBooking;
import optima.model.StatusHistoryEntry;
import optima.model.StockItem;
import optima.model.StockMovement;
import optima.model.SystemConfig;
import optima.model.UserAccount;
import optima.model.enums.AudienceType;
import optima.model.enums.ReportType;
import optima.service.FormData;

/**
 * GRASP Pure Fabrication: Deliverable 5 persistence facade. All controllers load and save domain
 * objects exclusively through PersistenceHandler, which delegates to the SQLite DAOs and DBHandler.
 */
public class PersistenceHandler {
    private final DBHandler db = DBHandler.getInstance();
    private final UserAccountDAO userDAO = new UserAccountDAO();
    private final DepartmentDAO departmentDAO = new DepartmentDAO();
    private final RoleDAO roleDAO = new RoleDAO();
    private final SystemConfigDAO configDAO = new SystemConfigDAO();
    private final BackupCatalogDAO backupCatalogDAO = new BackupCatalogDAO();
    private final EmployeeDAO employeeDAO = new EmployeeDAO();
    private final AssetDAO assetDAO = new AssetDAO();
    private final RoomBookingDAO roomBookingDAO = new RoomBookingDAO();
    private final RequestDAO requestDAO = new RequestDAO();
    private final ClaimDAO claimDAO = new ClaimDAO();
    private final PettyCashDAO pettyCashDAO = new PettyCashDAO();
    private final StockDAO stockDAO = new StockDAO();
    private final AnnouncementDAO announcementDAO = new AnnouncementDAO();
    private final ReportDAO reportDAO = new ReportDAO();
    private final AuditLogDAO auditLogDAO = new AuditLogDAO();
    private final NotificationDAO notificationDAO = new NotificationDAO();

    public DBHandler getDb() {
        return db;
    }

    public ReportDAO getReportDAO() {
        return reportDAO;
    }

    // ---- UC01: Manage User Access -----------------------------------------------------------

    public List<UserAccount> findAllUserAccounts() {
        return userDAO.findAllWithDetails();
    }

    public UserAccount findUserAccountByUsername(String username) {
        return userDAO.findById(username);
    }

    public List<Department> findActiveDepartments() {
        return departmentDAO.findAllActive();
    }

    public Department findDepartmentByName(String name) {
        return departmentDAO.findByName(name);
    }

    public List<Role> findActiveRoles() {
        return roleDAO.findAllActive();
    }

    public boolean existsUsername(String username) {
        return userDAO.existsByUsername(username);
    }

    public Employee findEmployeeById(String employeeId) {
        return employeeDAO.findById(employeeId);
    }

    public UserAccount findUserAccountByEmployeeId(String employeeId) {
        return userDAO.findByEmployeeId(employeeId);
    }

    public Role findRoleByName(String role) {
        return roleDAO.findByName(role);
    }

    public void saveUserAccount(UserAccount acc) {
        userDAO.save(acc);
    }

    public void updateUserAccount(UserAccount acc) {
        userDAO.update(acc);
    }

    public List<AuditLog> findAuditLogsByFilter(String user, String action, LocalDate from, LocalDate to) {
        return auditLogDAO.findByFilter(user, action, from, to);
    }

    // ---- UC02: Configure System Settings ----------------------------------------------------

    public Map<String, List<SystemConfig>> findConfigGrouped() {
        return configDAO.findAllGrouped();
    }

    public SystemConfig findConfigByKey(String configKey) {
        return configDAO.findByKey(configKey);
    }

    public boolean isConfigReferenced(String configKey) {
        return configDAO.isReferencedByOpenRecords(configKey);
    }

    public void saveSystemConfig(SystemConfig setting) {
        configDAO.save(setting);
    }

    public void updateSystemConfig(SystemConfig setting) {
        configDAO.update(setting);
    }

    public void saveConfigHistory(ConfigHistory h) {
        configDAO.saveHistory(h);
    }

    public List<ConfigHistory> findRecentConfigHistory(int limit) {
        return configDAO.findRecentHistory(limit);
    }

    // ---- UC03: Maintain Data Backup ---------------------------------------------------------

    public List<BackupCatalog> findBackupCatalog() {
        return backupCatalogDAO.findAllOrderByDate();
    }

    public BackupCatalog findBackupById(String backupId) {
        return backupCatalogDAO.findById(backupId);
    }

    public BackupCatalog findLastSuccessfulBackup() {
        return backupCatalogDAO.findLastSuccessful();
    }

    public void saveBackupCatalog(BackupCatalog entry) {
        backupCatalogDAO.save(entry);
    }

    // ---- UC04: Manage Employee Records ------------------------------------------------------

    public List<Employee> findAllEmployees() {
        return employeeDAO.findAll();
    }

    public FormData loadOnboardingOptions() {
        return employeeDAO.loadOnboardingOptions();
    }

    public boolean existsCnic(String cnic) {
        return employeeDAO.existsByCnic(cnic);
    }

    public boolean existsBiometricId(String biometricId) {
        return employeeDAO.existsByBiometricId(biometricId);
    }

    public void saveEmployee(Employee emp, EmploymentHistory hist) {
        employeeDAO.saveWithHistory(emp, hist);
    }

    // ---- UC05: Allocate IT Asset ------------------------------------------------------------

    public List<Asset> findAllAssets() {
        return assetDAO.findAll();
    }

    public List<AssetAllocation> findOverdueAllocations() {
        return assetDAO.findOverdueTemporaryAllocations();
    }

    public List<AssetAllocation> findOpenAssetAllocations() {
        return assetDAO.findOpenAllocations();
    }

    public void closeAssetAllocation(AssetAllocation allocation) {
        assetDAO.closeAllocation(allocation);
    }

    public Asset searchAsset(String assetTag, String serialNumber, String category) {
        return assetDAO.search(assetTag, serialNumber, category);
    }

    public Employee findEmployeeByIdOrName(String employeeIdOrName) {
        return employeeDAO.findByIdOrName(employeeIdOrName);
    }

    public Asset lockAsset(String assetTag) {
        return assetDAO.lockForUpdate(assetTag);
    }

    public void saveAssetAllocation(AssetAllocation alloc) {
        assetDAO.saveAllocation(alloc);
    }

    public void updateAsset(Asset asset) {
        assetDAO.update(asset);
    }

    public void saveAssetHistory(AssetHistory ah) {
        assetDAO.saveHistory(ah);
    }

    // ---- UC06: Book Meeting Room ------------------------------------------------------------

    public List<Room> findRoomsWithBookings(LocalDate date) {
        return roomBookingDAO.findRoomsWithBookings(date);
    }

    public List<Room> findRooms(LocalDate date, int minimumCapacity, List<String> facilities) {
        return roomBookingDAO.findRooms(date, minimumCapacity, facilities);
    }

    public List<Room> findFreeRooms(LocalDate date, LocalTime startTime, LocalTime endTime) {
        return roomBookingDAO.findFreeAlternatives(date, startTime, endTime);
    }

    public boolean existsBookingOverlap(String roomId, LocalDate date, LocalTime startTime, LocalTime endTime) {
        return roomBookingDAO.existsOverlap(roomId, date, startTime, endTime);
    }

    public List<RoomBooking> findUpcomingRoomBookings(String employeeId) {
        return roomBookingDAO.findUpcomingByOrganiser(employeeId);
    }

    public RoomBooking findRoomBookingById(String bookingId) {
        return roomBookingDAO.findById(bookingId);
    }

    public void saveRoomBooking(RoomBooking booking) {
        roomBookingDAO.save(booking);
    }

    public void updateRoomBooking(RoomBooking booking) {
        roomBookingDAO.update(booking);
    }

    // ---- UC07 & UC08: Requests --------------------------------------------------------------

    public List<String> findRequestCategories() {
        return requestDAO.findCategories();
    }

    public void saveRequest(Request req, RequestStatusHistory hist) {
        requestDAO.saveWithHistory(req, hist);
    }

    public List<Request> findRequestsByEmployee(String employeeId) {
        return requestDAO.findByEmployee(employeeId);
    }

    public Request findOwnRequest(String ticketNumber, String employeeId) {
        return requestDAO.findOwnByTicket(ticketNumber, employeeId);
    }

    public void updateRequest(Request req) {
        requestDAO.update(req);
    }

    public List<Request> findOpenRequestQueue(UserAccount manager) {
        return requestDAO.findOpenQueue(manager);
    }

    public Request findRequestByTicket(String ticketNumber) {
        return requestDAO.findByTicket(ticketNumber);
    }

    public boolean updateRequestWithVersion(Request req) {
        return requestDAO.updateWithVersion(req);
    }

    public void saveRequestHistory(StatusHistoryEntry h) {
        requestDAO.saveHistory(h);
    }

    // ---- UC09 & UC10: Reimbursement Claims --------------------------------------------------

    public boolean existsDuplicateClaim(String employeeId, LocalDate date, BigDecimal amount, String receiptNo) {
        return claimDAO.existsDuplicate(employeeId, date, amount, receiptNo);
    }

    public void saveClaim(ReimbursementClaim claim, ClaimStatusHistory hist) {
        claimDAO.saveWithHistory(claim, hist);
    }

    public List<ReimbursementClaim> findClaimsByEmployee(String employeeId) {
        return claimDAO.findByEmployee(employeeId);
    }

    public ReimbursementClaim findOwnClaim(String claimNumber, String employeeId) {
        return claimDAO.findOwnByClaimNumber(claimNumber, employeeId);
    }

    public List<ReimbursementClaim> findPendingClaims() {
        return claimDAO.findPendingForVerification();
    }

    public List<ReimbursementClaim> findFinanceClaimQueue() {
        return claimDAO.findFinanceQueue();
    }

    public ReimbursementClaim findClaimByNumber(String claimNumber) {
        return claimDAO.findByClaimNumber(claimNumber);
    }

    public List<ReimbursementClaim> findMonthlyClaims(String employeeId, YearMonth month) {
        return claimDAO.findMonthlyClaims(employeeId, month);
    }

    public void saveClaimVerification(ClaimVerification ver) {
        claimDAO.saveVerification(ver);
    }

    public void updateClaim(ReimbursementClaim claim) {
        claimDAO.update(claim);
    }

    // ---- UC11: Petty Cash -------------------------------------------------------------------

    public PettyCashFund loadPettyCashFund() {
        return pettyCashDAO.loadFund();
    }

    public List<PettyCashTransaction> findRecentTransactions(int limit) {
        return pettyCashDAO.findRecent(limit);
    }

    public PettyCashFund lockPettyCashFund() {
        return pettyCashDAO.lockFund();
    }

    public PettyCashTransaction findPettyCashTransaction(String voucherNumber) {
        return pettyCashDAO.findById(voucherNumber);
    }

    public boolean existsPettyCashReversal(String voucherNumber) {
        return pettyCashDAO.existsReversalOf(voucherNumber);
    }

    public void savePettyCashTransaction(PettyCashTransaction txn) {
        pettyCashDAO.saveTransaction(txn);
    }

    public void updatePettyCashFund(PettyCashFund fund) {
        pettyCashDAO.updateFund(fund);
    }

    // ---- UC12: Stock Inventory --------------------------------------------------------------

    public List<StockItem> findStockCatalogue(String departmentId) {
        return stockDAO.findCatalogue(departmentId);
    }

    public StockItem findStockItem(String itemCodeOrName) {
        return stockDAO.findByCodeOrName(itemCodeOrName);
    }

    public List<StockMovement> findStockMovements(StockItem item, int limit) {
        return stockDAO.findMovements(item, limit);
    }

    public StockItem lockStockItem(String itemCode) {
        return stockDAO.lockItem(itemCode);
    }

    public void saveStockMovement(StockMovement mov) {
        stockDAO.saveMovement(mov);
    }

    public void updateStockItem(StockItem item) {
        stockDAO.update(item);
    }

    // ---- UC13: Announcements ----------------------------------------------------------------

    public List<Announcement> findAllAnnouncements() {
        return announcementDAO.findAll();
    }

    public int countRecipients(AudienceType audience, Announcement ann) {
        return announcementDAO.countRecipients(audience, ann);
    }

    public List<Employee> findRecipients(AudienceType audience, Announcement ann) {
        return announcementDAO.findRecipients(audience, ann);
    }

    public void saveAnnouncement(Announcement ann) {
        announcementDAO.save(ann);
    }

    public void saveReadTracking(List<AnnouncementRead> reads) {
        announcementDAO.saveReadTracking(reads);
    }

    public List<Announcement> findVisibleAnnouncements(Employee employee) {
        return announcementDAO.findVisibleFor(employee);
    }

    public void markAnnouncementRead(AnnouncementRead read) {
        announcementDAO.markRead(read);
    }

    // ---- UC14: Operational Reports ----------------------------------------------------------

    public List<ReportDefinition> findActiveReportDefinitions() {
        return reportDAO.findActiveDefinitions();
    }

    public ReportDefinition findReportDefinition(ReportType type) {
        return reportDAO.findDefinition(type);
    }

    public ReportData aggregateReportData(String definitionKey, ReportCriteria criteria) {
        return reportDAO.aggregate(definitionKey, criteria);
    }

    public List<Object> findUnderlyingRecords(String figure, ReportCriteria criteria) {
        return reportDAO.findUnderlying(figure, criteria);
    }

    public void saveOperationalReport(OperationalReport report) {
        reportDAO.save(report);
    }

    // ---- Shared Audit & Notifications -------------------------------------------------------

    public void saveAuditLog(AuditLog log) {
        auditLogDAO.save(log);
    }

    public void saveNotification(Notification notification) {
        notificationDAO.save(notification);
    }

    public List<Notification> findUnreadNotifications(UserAccount recipient) {
        return notificationDAO.findUnread(recipient);
    }

    public void markAllNotificationsRead(UserAccount recipient) {
        notificationDAO.markAllRead(recipient);
    }
}
