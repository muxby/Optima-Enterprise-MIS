package optima.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import optima.dao.AnnouncementDAO;
import optima.dao.DepartmentDAO;
import optima.model.Announcement;
import optima.model.AnnouncementRead;
import optima.model.Department;
import optima.model.Employee;
import optima.model.UserAccount;
import optima.model.enums.AudienceType;
import optima.model.enums.Priority;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** GRASP Controller + Creator for UC-13 Publish Announcement. */
public class AnnouncementController extends UseCaseController {
    private final AnnouncementDAO announcementDAO = new AnnouncementDAO();
    private Announcement current;
    private int recipientCount;
    private boolean validated;

    public AnnouncementController(UserAccount currentUser) {
        super(currentUser);
    }

    public List<Announcement> listAnnouncements() {
        requirePermission(Modules.ANNOUNCEMENT, Modules.VIEW);
        return announcementDAO.findAll();
    }

    public FormData openAnnouncementsAndChooseNewAnnouncement() {
        requirePermission(Modules.ANNOUNCEMENT, Modules.CREATE);
        current = new Announcement(currentUser);
        validated = false;
        recipientCount = 0;
        if (currentUser.hasRole("Executive Management")) {
            current.applyExecutiveDefaults(); // ext. 1b
        }
        FormData form = new FormData();
        form.put("categories", List.of("General", "HR", "IT", "Finance", "Facilities", "Event", "Policy"));
        List<AudienceType> audiences = new ArrayList<>();
        for (AudienceType a : AudienceType.values()) {
            if (currentUser.hasPermission(Modules.ANNOUNCEMENT, a)) {
                audiences.add(a);
            }
        }
        form.put("audiences", audiences);
        form.put("departments", new DepartmentDAO().findAllActive());
        form.put("priorities", List.of(Priority.NORMAL, Priority.IMPORTANT));
        return form;
    }

    /** The announcement being drafted (carries the executive defaults for the form). */
    public Announcement getCurrent() {
        return current;
    }

    public void enterAnnouncement(String title, String message, String category) {
        requireDraft();
        current.setContent(title, message, category);
        validated = false;
    }

    public void selectAudience(AudienceType audience) {
        selectAudience(audience, List.of());
    }

    /** departments is used only for the SELECTED_DEPARTMENTS audience. */
    public void selectAudience(AudienceType audience, List<Department> departments) {
        requireDraft();
        validated = false;
        if (audience != null && !currentUser.hasPermission(Modules.ANNOUNCEMENT, audience)) {
            throw new SecurityException("Your role may not address this audience."); // ext. 4a
        }
        current.setAudience(audience);
        current.setTargetDepartments(audience == AudienceType.SELECTED_DEPARTMENTS ? new ArrayList<>(departments)
                : new ArrayList<>());
        Employee me = currentUser.getEmployee();
        current.setTargetBranch(audience == AudienceType.BRANCH && me != null ? me.getBranch() : null);
    }

    public ValidationResult setPriorityAndSchedule(Priority priority, LocalDateTime publishDateTime, LocalDate expiryDate) {
        requireDraft();
        current.setSchedule(priority, publishDateTime, expiryDate);
        ValidationResult result = current.validate();
        recipientCount = 0;
        if (result.isValid()) {
            if (current.getAudienceType() == AudienceType.BRANCH && current.getTargetBranch() == null) {
                result.addError("audience", "Your employee record has no branch, so a branch audience cannot be used.");
            } else {
                recipientCount = announcementDAO.countRecipients(current.getAudienceType(), current);
                if (recipientCount == 0) {
                    result.addError("audience", "The selected audience has no active employees.");
                }
            }
        }
        validated = result.isValid();
        if (!validated) {
            flagInvalidFields(result);
        }
        return result;
    }

    /** Number of employees who will receive the announcement (shown in the preview). */
    public int getRecipientCount() {
        return recipientCount;
    }

    public OperationResult confirmPublication() {
        requirePermission(Modules.ANNOUNCEMENT, Modules.CREATE);
        if (current == null || !validated) {
            return OperationResult.fail("Complete and validate the announcement first.");
        }
        Announcement ann = current;
        List<AnnouncementRead> reads;
        tx.begin();
        try {
            ann.publish();
            announcementDAO.save(ann);
            List<Employee> recipients = announcementDAO.findRecipients(ann.getAudienceType(), ann);
            reads = ann.initReadTracking(recipients);
            announcementDAO.saveReadTracking(reads);
            tx.commit();
        } catch (RuntimeException e) {
            tx.rollback();
            throw e;
        }
        audit.record(currentUser, "PUBLISH", "Announcement", ann.getAnnouncementId(), ann.getTitle());
        current = null;
        validated = false;
        Map<String, Object> data = new HashMap<>();
        data.put("status", ann.getPublicationStatus());
        data.put("recipients", reads.size());
        data.put("pinned", ann.isPinned());
        return OperationResult.ok(ann.getAnnouncementId(), data);
    }

    private void requireDraft() {
        requirePermission(Modules.ANNOUNCEMENT, Modules.CREATE);
        if (current == null) {
            throw new IllegalStateException("Choose New Announcement first.");
        }
    }
}
