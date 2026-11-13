package optima.ui;

import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import optima.controller.BackupController;
import optima.model.BackupCatalog;
import optima.model.UserAccount;
import optima.service.OperationResult;

/** Boundary of UC-03 Maintain Data Backup. */
public class BackupView extends BaseView {
    private BackupController controller;
    private final Label last = Ui.details("");
    private final TextField description = new TextField();
    private final TableView<BackupCatalog> catalogue = new Ui.Cols<BackupCatalog>()
            .add("Created", BackupCatalog::getCreatedAt)
            .add("File", BackupCatalog::getFileName)
            .add("Size (KB)", b -> Math.max(1, b.getFileSize() / 1024))
            .add("Status", b -> Ui.fmt(b.getVerificationStatus()).substring(0, 1)
                    + b.getVerificationStatus().substring(1).toLowerCase())
            .add("By", b -> b.getCreatedBy())
            .add("Description", BackupCatalog::getDescription).build("No backups have been created yet");

    public BackupView(UserAccount user) {
        super("Backup", user);
    }

    @Override
    protected void bindController() {
        controller = new BackupController(currentUser);
    }

    @Override
    public void show() {
        description.setPromptText("Description, for example: Before month-end closing");
        description.setPrefWidth(420);
        catalogue.setPrefHeight(340);
        setContent(Ui.section("Create backup", last,
                        Ui.note("A backup is an SQL export of all Optima tables, saved on this computer in:\n"
                                + controller.getLocation()),
                        Ui.bar(description, primary("Create backup", () -> createBackup(description.getText())))),
                Ui.section("Backup catalogue", catalogue,
                        Ui.bar(button("Restore selected backup", this::restore), button("Refresh", this::openBackupRestore))));
        openBackupRestore();
    }

    public void openBackupRestore() {
        attempt(() -> {
            catalogue.getItems().setAll(controller.openBackupRestore());
            BackupCatalog ok = controller.getLastSuccessful();
            last.setText("Last successful backup: " + (ok == null ? "none yet"
                    : Ui.fmt(ok.getCreatedAt()) + "  (" + ok.getFileName() + ")"));
        });
    }

    public void createBackup(String description) {
        attempt(() -> {
            OperationResult result = controller.createBackup(description);
            openBackupRestore();
            displayResult(result);
            if (result.isSuccess()) {
                this.description.clear();
                ok("Backup " + result.get("fileName") + " created and verified ("
                        + Math.max(1, ((Long) result.get("size")) / 1024) + " KB).");
            }
        });
    }

    private void restore() {
        BackupCatalog selected = catalogue.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Select a backup in the catalogue first.");
            return;
        }
        if (!confirm("Restore the backup of " + Ui.fmt(selected.getCreatedAt()) + "?",
                "Everything recorded after this backup will be replaced by the backup's contents. "
                        + "This cannot be undone. Create a new backup first if you are not sure.")) {
            return;
        }
        OperationResult result = controller.restoreBackup(selected.getBackupId());
        if (result.isSuccess()) {
            openBackupRestore();
            ok("The database was restored from " + result.getReference() + ". Sign out and in again to reload your session.");
        } else {
            displayResult(result);
        }
    }
}
