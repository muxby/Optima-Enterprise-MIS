package optima.controller;

import java.io.File;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import optima.dao.DepartmentDAO;
import optima.dao.RequestDAO;
import optima.model.Department;
import optima.model.Employee;
import optima.model.Request;
import optima.model.RequestAttachment;
import optima.model.RequestStatusHistory;
import optima.model.StatusHistoryEntry;
import optima.model.UserAccount;
import optima.model.enums.Priority;
import optima.model.enums.RequestStatus;
import optima.service.ConfigurationManager;
import optima.service.FileStore;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.SequenceGenerator;
import optima.service.ValidationResult;

/** GRASP Controller for UC-07 Initiate Request (the requester's side of the request process). */
public class RequestController extends UseCaseController {
    private static final List<String> ATTACHMENT_TYPES = List.of("pdf", "png", "jpg", "jpeg", "docx", "xlsx", "txt");

    private final RequestDAO requestDAO = new RequestDAO();
    private final DepartmentDAO deptDAO = new DepartmentDAO();
    private final ConfigurationManager cfg = ConfigurationManager.getInstance();
    private final SequenceGenerator seq = new SequenceGenerator();
    private Request current;

    // the request being entered (kept between enterRequest and submitRequest)
    private final Map<String, Object> entry = new HashMap<>();
    private ValidationResult validation = new ValidationResult();

    public RequestController(UserAccount currentUser) {
        super(currentUser);
    }

    public FormData openSelfServicePortalAndChooseNewRequest() {
        requirePermission(Modules.REQUEST, Modules.CREATE);
        entry.clear();
        FormData form = new FormData();
        form.put("types", List.of("Complaint", "Service Request"));
        form.put("categories", requestDAO.findCategories());
        form.put("priorities", List.of(Priority.LOW, Priority.MEDIUM, Priority.HIGH));
        return form;
    }

    public void setConfidential(boolean confidential) {
        entry.put("confidential", confidential);
    }

    public ValidationResult enterRequest(String type, String category, String subject, String description,
                                         String location, Priority priority, File attachment) {
        requirePermission(Modules.REQUEST, Modules.CREATE);
        Object confidential = entry.get("confidential");
        entry.clear();
        entry.put("confidential", Boolean.TRUE.equals(confidential));
        entry.put("type", type);
        entry.put("category", category);
        entry.put("subject", subject == null ? null : subject.trim());
        entry.put("description", description == null ? null : description.trim());
        entry.put("location", location);
        entry.put("priority", priority);
        entry.put("attachment", attachment);

        validation = new ValidationResult();
        String departmentTag = blank(category) ? null : cfg.getValue("ROUTING." + category);
        Department department = departmentTag == null ? null : deptDAO.findByName(departmentTag);
        validateMandatoryFields();
        if (!blank(category) && department == null) {
            validation.addError("category", "This category is not routed to a department. Ask the administrator to configure it.");
        }
        if (attachment != null) {
            validateAttachment(attachment);
        }
        if (validation.isValid()) {
            entry.put("department", department);
            entry.put("valid", true);
        } else {
            flagInvalidFields(validation);
        }
        return validation;
    }

    /** The department the validated request will be routed to (shown in the summary). */
    public Department getRoutedDepartment() {
        return (Department) entry.get("department");
    }

    private boolean validateMandatoryFields() {
        int before = validation.getErrors().size();
        if (blank((String) entry.get("type"))) {
            validation.addError("type", "Select Complaint or Service Request.");
        }
        if (blank((String) entry.get("category"))) {
            validation.addError("category", "Select a category.");
        }
        String subject = (String) entry.get("subject");
        if (blank(subject)) {
            validation.addError("subject", "A subject is required.");
        } else if (subject.length() > 150) {
            validation.addError("subject", "The subject may not be longer than 150 characters.");
        }
        if (blank((String) entry.get("description"))) {
            validation.addError("description", "Describe the complaint or request.");
        }
        if (entry.get("priority") == null) {
            validation.addError("priority", "Select a priority.");
        }
        return validation.getErrors().size() == before;
    }

    private boolean validateAttachment(File attachment) {
        int before = validation.getErrors().size();
        int maxMb = Math.max(1, cfg.getInt("MAX_ATTACHMENT_MB"));
        String name = attachment.getName().toLowerCase();
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1) : "";
        if (!attachment.isFile()) {
            validation.addError("attachment", "The attachment could not be read.");
        } else if (attachment.length() > maxMb * 1024L * 1024L) {
            validation.addError("attachment", "The attachment is larger than " + maxMb + " MB.");
        } else if (!ATTACHMENT_TYPES.contains(ext)) {
            validation.addError("attachment", "Allowed file types: " + String.join(", ", ATTACHMENT_TYPES) + ".");
        }
        return validation.getErrors().size() == before;
    }

    public OperationResult submitRequest() {
        requirePermission(Modules.REQUEST, Modules.CREATE);
        Employee me = requireEmployee();
        if (!Boolean.TRUE.equals(entry.get("valid"))) {
            return OperationResult.fail("Enter and validate the request first.");
        }
        Department departmentTag = (Department) entry.get("department");
        Priority priority = (Priority) entry.get("priority");
        File file = (File) entry.get("attachment");

        String ticketNumber = seq.nextId("REQ");
        Request req = me.raiseRequest(ticketNumber, (String) entry.get("type"), (String) entry.get("category"),
                (String) entry.get("description"), departmentTag);
        req.setSubject((String) entry.get("subject"));
        req.setLocation((String) entry.get("location"));
        req.setPriority(priority);
        req.setConfidential(Boolean.TRUE.equals(entry.get("confidential")));
        int targetHours = cfg.getInt("TARGET." + priority);
        if (targetHours > 0) {
            req.setTargetResponseTime(Duration.ofHours(targetHours));
        }
        if (file != null) {
            RequestAttachment att = req.addAttachment(file);
            att.setStorageReference(FileStore.store(file, att.getAttachmentId()));
        }
        RequestStatusHistory hist = (RequestStatusHistory) req.changeStatus(RequestStatus.PENDING, currentUser, "Submitted");
        requestDAO.saveWithHistory(req, hist);

        String message = "New " + priority + " " + req.getRequestType().toLowerCase() + " " + ticketNumber + ": " + req.getSubject();
        notifier.notifyRole("Admin Manager", message, ticketNumber);
        if ("IT Support".equalsIgnoreCase(departmentTag.getDepartmentName())) {
            notifier.notifyRole("IT Manager", message, ticketNumber);
        }
        entry.clear();
        current = req;
        Map<String, Object> data = new HashMap<>();
        data.put("status", req.getStatus());
        data.put("department", departmentTag.getDepartmentName());
        data.put("targetResponseHours", targetHours);
        return OperationResult.ok(ticketNumber, data);
    }

    public List<Request> openMyRequests() {
        requirePermission(Modules.REQUEST, Modules.VIEW);
        return requestDAO.findByEmployee(requireEmployee().getEmployeeId());
    }

    public List<StatusHistoryEntry> selectRequest(String ticketNumber) {
        requirePermission(Modules.REQUEST, Modules.VIEW);
        current = requestDAO.findOwnByTicket(ticketNumber, requireEmployee().getEmployeeId());
        if (current == null) {
            reportNotFound();
            return List.of();
        }
        return current.getStatusTimeline();
    }

    /** The request selected with selectRequest() (details and manager remarks). */
    public Request getCurrent() {
        return current;
    }

    public OperationResult viewResolvedOutcomeAndOptionallyRate(Integer rating1to5) {
        if (current == null) {
            return OperationResult.fail("Select a request first.");
        }
        if (rating1to5 == null) {
            return OperationResult.ok(current.getNumber(), null).withMessage("No rating recorded.");
        }
        if (current.getStatus() != RequestStatus.RESOLVED) {
            return OperationResult.fail("Only a resolved request can be rated.");
        }
        if (current.getRating() != null) {
            return OperationResult.fail("This request has already been rated.");
        }
        try {
            current.rate(rating1to5);
        } catch (RuntimeException e) {
            return OperationResult.fail(e.getMessage());
        }
        requestDAO.update(current);
        return OperationResult.ok(current.getNumber(), Map.of("rating", rating1to5));
    }
}
