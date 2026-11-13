package optima.controller;

import java.io.File;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import optima.adapter.IPrintService;
import optima.adapter.JavaPrintServiceAdapter;
import optima.adapter.PrintDocument;
import optima.dao.AssetDAO;
import optima.dao.EmployeeDAO;
import optima.model.Asset;
import optima.model.AssetAllocation;
import optima.model.Employee;
import optima.model.UserAccount;
import optima.service.FileStore;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** GRASP Controller for UC-05 Allocate IT Asset. */
public class AssetAllocationController extends UseCaseController {
    private final AssetDAO assetDAO = new AssetDAO();
    private final EmployeeDAO employeeDAO = new EmployeeDAO();
    private final IPrintService printer = new JavaPrintServiceAdapter();
    private Asset asset;
    private Employee recipient;
    private Map<String, Object> details;
    private AssetAllocation lastAllocation;

    public AssetAllocationController(UserAccount currentUser) {
        super(currentUser);
    }

    public FormData openAssetManagementAndChooseAllocate() {
        requirePermission(Modules.ASSET, Modules.VIEW);
        asset = null;
        recipient = null;
        details = null;
        FormData options = new FormData();
        options.put("overdue", assetDAO.findOverdueTemporaryAllocations());
        options.put("assets", assetDAO.findAll());
        options.put("types", List.of("Permanent", "Temporary"));
        options.put("conditions", List.of("New", "Good", "Fair", "Poor"));
        return options;
    }

    public Asset searchAsset(String assetTag, String serialNumber, String category) {
        requirePermission(Modules.ASSET, Modules.VIEW);
        details = null;
        asset = assetDAO.search(assetTag, serialNumber, category);
        if (asset == null) {
            reportNotFound();
        } else if (!asset.isAvailable()) {
            report("Asset " + asset.getAssetTag() + " is " + asset.getAssetStatus() + " and cannot be allocated.");
        }
        return asset;
    }

    public Employee selectRecipientEmployee(String employeeIdOrName) {
        requirePermission(Modules.ASSET, Modules.VIEW);
        details = null;
        recipient = employeeDAO.findByIdOrName(employeeIdOrName);
        if (recipient == null) {
            reportNotFound();
        }
        return recipient;
    }

    public ValidationResult enterAllocationDetails(LocalDate date, String type, LocalDate expectedReturnDate,
                                                   String conditionAtIssue, String remarks) {
        requirePermission(Modules.ASSET, Modules.CREATE);
        details = null;
        ValidationResult result = new ValidationResult();
        if (asset == null) {
            result.addError("asset", "Search and select an asset first.");
        } else if (!asset.isAvailable()) {
            result.addError("asset", "The asset is not available (" + asset.getAssetStatus() + ").");
        }
        if (recipient == null) {
            result.addError("employee", "Select the recipient employee first.");
        } else if (!recipient.isActive()) {
            result.addError("employee", "The employee is no longer active.");
        }
        if (blank(type)) {
            result.addError("type", "Select an allocation type.");
        }
        if (blank(conditionAtIssue)) {
            result.addError("condition", "Record the condition at issue.");
        }
        if (date == null) {
            result.addError("date", "Allocation date is required.");
        } else if (date.isAfter(LocalDate.now())) {
            result.addError("date", "Allocation date cannot be in the future.");
        } else if (!blank(type) && !validateReturnDate(date, type, expectedReturnDate)) {
            result.addError("expectedReturnDate", "Temporary".equalsIgnoreCase(type)
                    ? "A temporary allocation needs an expected return date after the allocation date."
                    : "A permanent allocation has no expected return date.");
        }
        if (result.isValid()) {
            details = new HashMap<>();
            details.put("date", date);
            details.put("type", type);
            details.put("expectedReturnDate", expectedReturnDate);
            details.put("conditionAtIssue", conditionAtIssue);
            details.put("remarks", remarks);
        } else {
            flagInvalidFields(result);
        }
        return result;
    }

    private boolean validateReturnDate(LocalDate date, String type, LocalDate expectedReturnDate) {
        if ("Temporary".equalsIgnoreCase(type)) {
            return expectedReturnDate != null && expectedReturnDate.isAfter(date);
        }
        return expectedReturnDate == null;
    }

    public OperationResult confirmAllocation() {
        requirePermission(Modules.ASSET, Modules.CREATE);
        if (asset == null || recipient == null || details == null) {
            return OperationResult.fail("Complete and validate the allocation details first.");
        }
        AssetAllocation alloc;
        tx.begin();
        try {
            asset = assetDAO.lockForUpdate(asset.getAssetTag());
            if (asset == null || !asset.isAvailable()) {
                tx.rollback(); // ext. 7b: allocated by another user in the meantime
                details = null;
                return OperationResult.fail("The asset was allocated or changed by another user. Search again.");
            }
            alloc = asset.allocateTo(recipient, details);
            assetDAO.saveAllocation(alloc);
            assetDAO.update(asset);
            assetDAO.saveHistory(asset.getLatestHistory());
            tx.commit();
        } catch (RuntimeException e) {
            tx.rollback();
            throw e;
        }
        audit.record(currentUser, "ALLOCATE", "Asset", asset.getAssetTag(),
                "Allocated to " + recipient.getEmployeeId() + " (" + alloc.getAllocationId() + ")");
        lastAllocation = alloc;
        recipient.getHeldAssets().add(alloc);
        details = null;
        Map<String, Object> data = new HashMap<>();
        data.put("allocation", alloc);
        data.put("assetStatus", asset.getAssetStatus());
        data.put("custodian", recipient.getFullName());
        return OperationResult.ok(alloc.getAllocationId(), data);
    }

    // ---- returns ---------------------------------------------------------------------------------

    public List<AssetAllocation> listOpenAllocations() {
        requirePermission(Modules.ASSET, Modules.VIEW);
        return assetDAO.findOpenAllocations();
    }

    /** Records the return of an allocated asset; the asset becomes Available again. */
    public OperationResult returnAsset(String allocationId, String conditionAtReturn) {
        requirePermission(Modules.ASSET, Modules.UPDATE);
        if (blank(conditionAtReturn)) {
            return OperationResult.fail("Record the condition of the returned asset.");
        }
        AssetAllocation alloc = assetDAO.findOpenAllocations().stream()
                .filter(a -> a.getAllocationId().equals(allocationId)).findFirst().orElse(null);
        if (alloc == null) {
            reportNotFound();
            return OperationResult.fail("This allocation is not open any more.");
        }
        Asset locked;
        tx.begin();
        try {
            locked = assetDAO.lockForUpdate(alloc.getAsset().getAssetTag());
            alloc.setAsset(locked);
            assetDAO.saveHistory(locked.returnFrom(alloc, LocalDate.now(), conditionAtReturn));
            assetDAO.closeAllocation(alloc);
            assetDAO.update(locked);
            tx.commit();
        } catch (RuntimeException e) {
            tx.rollback();
            throw e;
        }
        audit.record(currentUser, "RETURN", "Asset", locked.getAssetTag(),
                "Returned by " + alloc.getEmployee().getEmployeeId() + " (" + allocationId + ")");
        return OperationResult.ok(locked.getAssetTag(), Map.of("assetStatus", locked.getAssetStatus()));
    }

    /** Hand-over receipt for signature: printed when the IT Manager chooses Print, otherwise saved as PDF. */
    public OperationResult produceHandoverReceipt(boolean print) {
        if (lastAllocation == null) {
            return OperationResult.fail("There is no confirmed allocation to print.");
        }
        PrintDocument receipt = lastAllocation.toPrintDocument();
        if (print && printer.print(receipt)) {
            return OperationResult.ok(lastAllocation.getAllocationId(), Map.of("printed", true));
        }
        File file = printer.saveAsPdf(receipt, new File(FileStore.directory("receipts"),
                lastAllocation.getAllocationId() + ".pdf").getPath());
        return OperationResult.ok(lastAllocation.getAllocationId(), Map.of("printed", false, "file", file.getAbsolutePath()));
    }
}
