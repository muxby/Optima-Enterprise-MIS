package optima.model;

import optima.model.enums.RequestStatus;

public class RequestStatusHistory extends StatusHistoryEntry {
    public RequestStatusHistory(RequestStatus oldStatus, RequestStatus newStatus, UserAccount by) {
        super(oldStatus, newStatus, by);
    }
}
