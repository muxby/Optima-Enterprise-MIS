package optima.model;

import optima.model.enums.RequestStatus;

public class ClaimStatusHistory extends StatusHistoryEntry {
    public ClaimStatusHistory(RequestStatus oldStatus, RequestStatus newStatus, UserAccount by) {
        super(oldStatus, newStatus, by);
    }
}
