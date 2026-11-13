package optima.controller;

import java.util.List;
import java.util.Map;

import optima.dao.RequestDAO;
import optima.model.Request;
import optima.model.StatusHistoryEntry;
import optima.model.UserAccount;
import optima.model.enums.RequestStatus;
import optima.service.OperationResult;

/** GRASP Controller for UC-08 Handle Request (Admin Manager / IT Manager). */
public class RequestHandlingController extends UseCaseController {
    private final RequestDAO requestDAO = new RequestDAO();
    private Request current;

    public RequestHandlingController(UserAccount currentUser) {
        super(currentUser);
    }

    public List<Request> openRequestQueue() {
        requirePermission(Modules.REQUEST_QUEUE, Modules.VIEW);
        List<Request> queue = requestDAO.findOpenQueue(currentUser);
        for (Request req : queue) {
            req.isOverdue(); // each request knows its own target time; the view highlights the overdue ones
        }
        return queue;
    }

    public Request selectRequest(String ticketNumber) {
        requirePermission(Modules.REQUEST_QUEUE, Modules.VIEW);
        current = requestDAO.findByTicket(ticketNumber);
        if (current == null) {
            reportNotFound();
            return null;
        }
        current.getAllowedTransitions();
        return current;
    }

    public OperationResult setStatusInReviewAndEnterPlannedActionRemarks(String remarks) {
        return move(RequestStatus.IN_REVIEW, remarks, "is now in review");
    }

    public OperationResult reopenRequestAndSetResolved(String resolutionRemarks) {
        return move(RequestStatus.RESOLVED, resolutionRemarks, "has been resolved");
    }

    public OperationResult rejectRequest(String reason) {
        return move(RequestStatus.REJECTED, reason, "was rejected");
    }

    /** Common path of the three status changes: validate, change, save with optimistic locking, notify. */
    private OperationResult move(RequestStatus target, String remarks, String outcome) {
        requirePermission(Modules.REQUEST_QUEUE, Modules.UPDATE);
        if (current == null) {
            return OperationResult.fail("Select a request first.");
        }
        if (!validateRemarks(remarks)) {
            return OperationResult.fail(target == RequestStatus.REJECTED ? "A reason is required to reject a request."
                    : "Remarks are required (at least 5 characters).");
        }
        String ticketNumber = current.getNumber();
        if (!current.canTransitionTo(target)) {
            return OperationResult.fail("A " + current.getStatus() + " request cannot be moved to " + target + ".");
        }
        StatusHistoryEntry h = current.changeStatus(target, currentUser, remarks.trim());
        if (target == RequestStatus.RESOLVED) {
            current.recordResolution(remarks.trim());
        } else if (target == RequestStatus.REJECTED) {
            current.setResolutionRemarks(remarks.trim());
        }
        boolean updated;
        tx.begin();
        try {
            updated = requestDAO.updateWithVersion(current);
            if (updated) {
                requestDAO.saveHistory(h);
            }
            tx.commit();
        } catch (RuntimeException e) {
            tx.rollback();
            current = requestDAO.findByTicket(ticketNumber);
            throw e;
        }
        if (!updated) {
            current = requestDAO.findByTicket(ticketNumber); // ext. 5a: show the latest state
            return OperationResult.fail("This request was changed by another manager. The latest details are shown.");
        }
        UserAccount requester = current.getRequester() == null ? null : current.getRequester().getAccount();
        notifier.notifyUser(requester, "Your request " + ticketNumber + " " + outcome + ": " + remarks.trim(), ticketNumber);
        audit.record(currentUser, "REQUEST_" + target, "Request", ticketNumber);
        return OperationResult.ok(ticketNumber, Map.of("status", target));
    }

    private boolean validateRemarks(String remarks) {
        return remarks != null && remarks.trim().length() >= 5;
    }

    public Request getCurrent() {
        return current;
    }
}
