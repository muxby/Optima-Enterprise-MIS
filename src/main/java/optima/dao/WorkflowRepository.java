package optima.dao;

import java.util.List;

import optima.model.RequestAttachment;
import optima.model.StatusHistoryEntry;
import optima.model.UserAccount;
import optima.model.WorkflowRequest;
import optima.model.enums.RequestStatus;

/** Shared persistence of the parts every WorkflowRequest composes: status history and attachments. */
public abstract class WorkflowRepository<T extends WorkflowRequest> extends JdbcRepository<T, String> {
    private final String historyTable;
    private final String historyKey;

    protected WorkflowRepository(String tableName, String idColumn, String historyTable) {
        super(tableName, idColumn);
        this.historyTable = historyTable;
        this.historyKey = idColumn;
    }

    protected abstract StatusHistoryEntry newHistory(RequestStatus oldStatus, RequestStatus newStatus, UserAccount by);

    public void saveHistory(StatusHistoryEntry h) {
        h.setHistoryId(insertReturningId("insert into " + historyTable + " (" + historyKey + ", old_status, new_status, "
                + "changed_at, remarks, changed_by) values (?, ?, ?, ?, ?, ?) returning history_id",
                h.getItemNumber(), h.getOldStatus(), h.getNewStatus(), h.getChangedAt(), h.getRemarks(),
                username(h.getChangedBy())));
    }

    /** Stores the history entries that were created in memory but not written yet. */
    protected void saveUnsavedHistory(T item) {
        for (StatusHistoryEntry h : item.getStatusTimeline()) {
            if (h.getHistoryId() == 0) {
                h.setItemNumber(item.getNumber());
                saveHistory(h);
            }
        }
    }

    protected void loadHistory(T item) {
        List<StatusHistoryEntry> entries = query("select * from " + historyTable + " where " + historyKey
                + " = ? order by changed_at, history_id", rs -> {
                    StatusHistoryEntry h = newHistory(enumOf(RequestStatus.class, rs.getString("old_status")),
                            RequestStatus.valueOf(rs.getString("new_status")), userRef(rs.getString("changed_by")));
                    h.setHistoryId(rs.getLong("history_id"));
                    h.setItemNumber(item.getNumber());
                    h.setChangedAt(dateTime(rs, "changed_at"));
                    h.setRemarks(rs.getString("remarks"));
                    return h;
                }, item.getNumber());
        item.getStatusTimeline().clear();
        item.getStatusTimeline().addAll(entries);
    }

    protected void saveAttachments(T item) {
        for (RequestAttachment a : item.getAttachments()) {
            execute("insert into request_attachment (attachment_id, owner_number, file_name, file_type, file_size, "
                    + "storage_reference, uploaded_at) values (?, ?, ?, ?, ?, ?, ?) on conflict (attachment_id) do nothing",
                    a.getAttachmentId(), item.getNumber(), a.getFileName(), a.getFileType(), a.getFileSize(),
                    a.getStorageReference(), a.getUploadedAt());
        }
    }

    protected void loadAttachments(T item) {
        List<RequestAttachment> list = query("select * from request_attachment where owner_number = ? order by uploaded_at",
                rs -> {
                    RequestAttachment a = new RequestAttachment(rs.getString("file_name"), rs.getString("file_type"),
                            rs.getLong("file_size"));
                    a.setAttachmentId(rs.getString("attachment_id"));
                    a.setStorageReference(rs.getString("storage_reference"));
                    a.setUploadedAt(dateTime(rs, "uploaded_at"));
                    return a;
                }, item.getNumber());
        item.getAttachments().clear();
        item.getAttachments().addAll(list);
    }
}
